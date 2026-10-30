package essentialmoments.probe;

import android.opengl.GLES20;
import android.util.Log;

/**
 * Diagnostic only (tag EMPreview): why the live viewfinder look is or is not applied.
 *
 * draw() runs on the GL thread at the start of every preview draw call of the port's composite pass and, at most once a second, logs the draw count, the current program,
 * whether that program has the look uniform "lmTone", the bound framebuffer, the camera mode and the selected look.
 * shader() logs, for each shader source the app uploads, whether the port's look was added.
 */
public final class PreviewLog {
    private static final String TAG = "EMPreview";
    private static long last;
    private static int draws;
    private static int programsWithLook;
    private static int shaders;
    private static int shadersWithLook;

    private PreviewLog() {}

    public static void draw() {
        try {
            draws++;
            long now = System.currentTimeMillis();
            if (now - last < 1000) {
                return;
            }
            last = now;
            int[] v = new int[1];
            GLES20.glGetIntegerv(GLES20.GL_CURRENT_PROGRAM, v, 0);
            int program = v[0];
            int uniform = program > 0 ? GLES20.glGetUniformLocation(program, "lmTone") : -1;
            GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, v, 0);
            int fbo = v[0];
            int mode = Class.forName("com.android.camera.module.Z").getField("a").getInt(null);
            java.lang.reflect.Field field = Class.forName("com.codex.lmport.PreviewTone").getDeclaredField("selected");
            field.setAccessible(true);
            int selected = field.getInt(null);
            Log.i(TAG, "draws=" + draws + " program=" + program + " lmToneLocation=" + uniform + " fbo=" + fbo + " mode=0x" + Integer.toHexString(mode)
                    + " selected=" + selected + " shaders=" + shaders + " withLook=" + shadersWithLook);
            draws = 0;
        } catch (Throwable e) {
            Log.w(TAG, "draw log failed", e);
        }
    }

    public static void shader(String original, String used) {
        shaders++;
        boolean changed = used != null && !used.equals(original);
        if (changed) {
            shadersWithLook++;
        }
        Log.i(TAG, "shader #" + shaders + " length=" + (original == null ? -1 : original.length()) + " lookAdded=" + changed);
    }
}
