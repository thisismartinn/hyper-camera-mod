package essentialmoments.look;

import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraExtensionCharacteristics;
import android.hardware.camera2.params.OutputConfiguration;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Surface;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Live viewfinder look for the Legend extension session (tag EMLook).
 *
 * The extension session normally draws the camera picture straight into the app's preview surface. This stage sits in between: the session draws into a SurfaceTexture owned
 * here, and a small OpenGL pass applies the look of the selected style (M3 black and white, M10R) before drawing into the original preview surface.
 *
 * Hooks (see port patch 67): wrap() replaces the preview output of the session configuration, map() swaps the preview surface in capture request targets, release() runs when
 * the session closes or fails. Properties for testing: persist.em.look = 0 turns the stage off; persist.em.look.rot = auto|0|90|180|270 forces the rotation of the picture.
 */
public final class LookStage implements SurfaceTexture.OnFrameAvailableListener {
    private static final String TAG = "EMLook";

    private static final String VERTEX = "attribute vec4 aPos;\nattribute vec2 aTex;\nuniform mat4 uTex;\nuniform mat2 uRot;\nuniform float uZoom;\nvarying vec2 vTex;\nvarying vec2 vPos;\n"
            + "void main(){gl_Position=vec4(uRot*aPos.xy,0.0,1.0);vPos=aTex;vTex=(uTex*vec4((aTex-0.5)/uZoom+0.5,0.0,1.0)).xy;}\n";
    private static final String FRAGMENT = "#extension GL_OES_EGL_image_external : require\nprecision mediump float;\nvarying vec2 vTex;\nvarying vec2 vPos;\n"
            + "uniform samplerExternalOES uImage;\nuniform int uStyle;\n"
            + "vec3 sat(vec3 c,float s){float y=dot(c,vec3(0.2126,0.7152,0.0722));return mix(vec3(y),c,s);}\n"
            + "void main(){vec3 c=texture2D(uImage,vTex).rgb;float y=dot(c,vec3(0.2126,0.7152,0.0722));\n"
            + "if(uStyle==1){float v=clamp((y-0.5)*1.22+0.5,0.0,1.0);c=vec3(v);}\n"
            + "else if(uStyle==4){c=sat(c,0.90);c=(c-0.5)*1.10+0.5;float sh=1.0-smoothstep(0.0,0.45,y);c+=vec3(-0.010,0.004,0.014)*sh;"
            + "c=mix(c,c*c*(3.0-2.0*c),0.35);float v=smoothstep(0.25,0.78,length(vPos-vec2(0.5)));c*=1.0-0.15*v;}\n"
            + "gl_FragColor=vec4(clamp(c,0.0,1.0),1.0);}\n";

    private static LookStage current;

    private final Surface output;
    private final Size size;
    private final int sensorOrientation;
    private final HandlerThread thread = new HandlerThread("EMLook");
    private Handler handler;
    private Surface input;
    private SurfaceTexture texture;
    private EGLDisplay display = EGL14.EGL_NO_DISPLAY;
    private EGLContext context = EGL14.EGL_NO_CONTEXT;
    private EGLSurface window = EGL14.EGL_NO_SURFACE;
    private int program;
    private int oes;
    private int locTex;
    private int locRot;
    private int locStyle;
    private int locZoom;
    private FloatBuffer quad;
    private final float[] matrix = new float[16];
    private Field styleField;
    private volatile boolean released;
    private int frames;
    private long lastLog;

    private LookStage(Surface output, Size size, int sensorOrientation) {
        this.output = output;
        this.size = size;
        this.sensorOrientation = sensorOrientation;
    }

    /** Replaces the first (preview) output of the extension session configuration; returns the list unchanged when the stage cannot be started. */
    public static synchronized List<OutputConfiguration> wrap(List<OutputConfiguration> outputs) {
        release();
        try {
            if ("0".equals(property("persist.em.look", "1")) || outputs == null || outputs.isEmpty()) {
                return outputs;
            }
            Surface real = outputs.get(0).getSurface();
            if (real == null) {
                Log.w(TAG, "preview output has no surface yet; stage not used");
                return outputs;
            }
            Size size = previewSize();
            if (size == null) {
                return outputs;
            }
            LookStage stage = new LookStage(real, size, essentialmoments.bokeh.ExtType.sensorOrientation());
            if (!stage.start()) {
                stage.stop();
                return outputs;
            }
            current = stage;
            List<OutputConfiguration> out = new ArrayList<>(outputs);
            out.set(0, new OutputConfiguration(stage.input));
            Log.i(TAG, "stage on: size=" + size + " sensorOrientation=" + stage.sensorOrientation);
            return out;
        } catch (Throwable e) {
            Log.w(TAG, "stage not started", e);
            return outputs;
        }
    }

    /** The surface a capture request has to target: the stage input instead of the preview surface. */
    public static synchronized Surface map(Surface surface) {
        LookStage stage = current;
        return stage != null && surface == stage.output ? stage.input : surface;
    }

    public static synchronized void release() {
        if (current != null) {
            current.stop();
            current = null;
            Log.i(TAG, "stage released");
        }
    }

    private static Size previewSize() {
        CameraExtensionCharacteristics chars = essentialmoments.bokeh.ExtType.characteristics();
        int type = essentialmoments.bokeh.ExtType.type();
        if (chars == null) {
            return null;
        }
        List<Size> sizes = chars.getExtensionSupportedSizes(type, SurfaceTexture.class);
        Size best = null;
        for (Size s : sizes) {
            if (s.getWidth() * 3 == s.getHeight() * 4 && s.getWidth() <= 1600 && (best == null || s.getWidth() > best.getWidth())) {
                best = s;
            }
        }
        if (best == null && !sizes.isEmpty()) {
            best = sizes.get(0);
        }
        Log.i(TAG, "extension " + type + " preview sizes " + sizes + " -> " + best);
        return best;
    }

    private boolean start() throws InterruptedException {
        thread.start();
        handler = new Handler(thread.getLooper());
        final boolean[] ok = new boolean[1];
        final CountDownLatch ready = new CountDownLatch(1);
        handler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    initGl();
                    ok[0] = true;
                } catch (Throwable e) {
                    Log.w(TAG, "GL setup failed", e);
                } finally {
                    ready.countDown();
                }
            }
        });
        return ready.await(3, TimeUnit.SECONDS) && ok[0];
    }

    private void initGl() throws Exception {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] version = new int[2];
        EGL14.eglInitialize(display, version, 0, version, 1);
        int[] attribs = {EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE};
        EGLConfig[] configs = new EGLConfig[1];
        int[] count = new int[1];
        EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, count, 0);
        context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        window = EGL14.eglCreateWindowSurface(display, configs[0], output, new int[]{EGL14.EGL_NONE}, 0);
        if (window == null || window == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(display, window, window, context)) {
            throw new IllegalStateException("EGL window surface unavailable: 0x" + Integer.toHexString(EGL14.eglGetError()));
        }
        program = link(VERTEX, FRAGMENT);
        locTex = GLES20.glGetUniformLocation(program, "uTex");
        locRot = GLES20.glGetUniformLocation(program, "uRot");
        locStyle = GLES20.glGetUniformLocation(program, "uStyle");
        locZoom = GLES20.glGetUniformLocation(program, "uZoom");
        int[] t = new int[1];
        GLES20.glGenTextures(1, t, 0);
        oes = t[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oes);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        float[] data = {-1, -1, 0, 0, 1, -1, 1, 0, -1, 1, 0, 1, 1, 1, 1, 1};
        quad = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        quad.put(data).position(0);
        texture = new SurfaceTexture(oes);
        texture.setDefaultBufferSize(size.getWidth(), size.getHeight());
        texture.setOnFrameAvailableListener(this, handler);
        input = new Surface(texture);
        try {
            try {
                styleField = Class.forName("com.codex.lmport.PreviewTone").getDeclaredField("selected");
            } catch (Throwable lighterPort) {
                styleField = essentialmoments.stock.PreviewStyle.class.getDeclaredField("selected");
            }
            styleField.setAccessible(true);
        } catch (Throwable e) {
            Log.w(TAG, "style selection unavailable, picture passes through", e);
        }
    }

    @Override
    public void onFrameAvailable(SurfaceTexture st) {
        if (released) {
            return;
        }
        try {
            st.updateTexImage();
            st.getTransformMatrix(matrix);
            int[] w = new int[1];
            int[] h = new int[1];
            EGL14.eglQuerySurface(display, window, EGL14.EGL_WIDTH, w, 0);
            EGL14.eglQuerySurface(display, window, EGL14.EGL_HEIGHT, h, 0);
            GLES20.glViewport(0, 0, w[0], h[0]);
            GLES20.glUseProgram(program);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oes);
            GLES20.glUniformMatrix4fv(locTex, 1, false, matrix, 0);
            int rotation = rotation(w[0], h[0]);
            double a = Math.toRadians(rotation);
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            GLES20.glUniformMatrix2fv(locRot, 1, false, new float[]{c, s, -s, c}, 0);
            int style = 0;
            if (styleField != null) {
                style = styleField.getInt(null);
            }
            GLES20.glUniform1i(locStyle, style);
            GLES20.glUniform1f(locZoom, Math.max(1.0f, essentialmoments.bokeh.LensZoom.factor()));
            int pos = GLES20.glGetAttribLocation(program, "aPos");
            int tex = GLES20.glGetAttribLocation(program, "aTex");
            quad.position(0);
            GLES20.glVertexAttribPointer(pos, 2, GLES20.GL_FLOAT, false, 16, quad);
            GLES20.glEnableVertexAttribArray(pos);
            quad.position(2);
            GLES20.glVertexAttribPointer(tex, 2, GLES20.GL_FLOAT, false, 16, quad);
            GLES20.glEnableVertexAttribArray(tex);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            EGL14.eglSwapBuffers(display, window);
            frames++;
            long now = System.currentTimeMillis();
            if (now - lastLog > 2000) {
                Log.i(TAG, "frames=" + frames + " window=" + w[0] + "x" + h[0] + " buffer=" + size + " rotation=" + rotation + " style=" + style);
                frames = 0;
                lastLog = now;
            }
        } catch (Throwable e) {
            Log.w(TAG, "frame failed", e);
        }
    }

    /** Auto: a portrait window gets the picture rotated by the sensor orientation, a landscape window (the app rotates the view itself) keeps the sensor picture. */
    private int rotation(int w, int h) {
        String forced = property("persist.em.look.rot", "auto");
        if (!"auto".equals(forced)) {
            try {
                return Integer.parseInt(forced);
            } catch (NumberFormatException ignored) {
                // fall through to auto
            }
        }
        return h > w ? 360 - sensorOrientation : 0;
    }

    private void stop() {
        released = true;
        if (handler != null) {
            final CountDownLatch done = new CountDownLatch(1);
            handler.post(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (input != null) {
                            input.release();
                        }
                        if (texture != null) {
                            texture.release();
                        }
                        if (display != EGL14.EGL_NO_DISPLAY) {
                            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                            if (window != EGL14.EGL_NO_SURFACE) {
                                EGL14.eglDestroySurface(display, window);
                            }
                            if (context != EGL14.EGL_NO_CONTEXT) {
                                EGL14.eglDestroyContext(display, context);
                            }
                            EGL14.eglTerminate(display);
                        }
                    } catch (Throwable e) {
                        Log.w(TAG, "release failed", e);
                    } finally {
                        done.countDown();
                    }
                }
            });
            try {
                done.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        thread.quitSafely();
    }

    private static int link(String vertex, String fragment) {
        int vs = compile(GLES20.GL_VERTEX_SHADER, vertex);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, vs);
        GLES20.glAttachShader(p, fs);
        GLES20.glLinkProgram(p);
        int[] status = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0);
        if (status[0] == 0) {
            throw new IllegalStateException("link: " + GLES20.glGetProgramInfoLog(p));
        }
        return p;
    }

    private static int compile(int type, String source) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, source);
        GLES20.glCompileShader(s);
        int[] status = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) {
            throw new IllegalStateException("compile: " + GLES20.glGetShaderInfoLog(s));
        }
        return s;
    }

    private static String property(String name, String fallback) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, fallback);
        } catch (Throwable e) {
            return fallback;
        }
    }
}
