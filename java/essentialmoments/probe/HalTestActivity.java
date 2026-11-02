package essentialmoments.probe;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Array;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Diagnostic, started by hand: adb shell am start -n &lt;package&gt;/essentialmoments.probe.HalTestActivity
 * Opens the rear camera by itself (the camera app must be closed) and runs a matrix of plain capture sessions on the main and the tele lens, with and without the vendor bokeh tags
 * (xiaomi.bokeh.*, com.xiaomi.sessionparams.*), and takes one JPEG per case. Writes em_haltest.txt and the JPEGs to getExternalFilesDir("em_haltest"), logs to tag EMHalTest.
 * For every tag it says whether the key exists for this app, whether the value was accepted, and whether the result carries bokeh keys; it also reports the active physical camera
 * and a sharpness number for the centre and the border of the picture (a blurred background gives a lower border number).
 */
public final class HalTestActivity extends Activity {
    private static final String TAG = "EMHalTest";
    private static final String[] WORDS = {"bokeh", "legend", "cvlens", "cv_lens", "depth", "portrait", "fnumber", "aperture"};

    private TextView view;
    private File dir;
    private StringBuilder text = new StringBuilder();
    private HandlerThread thread;
    private Handler handler;
    private CameraManager cm;
    private boolean keysMode;
    private boolean dumpAllResult;

    private static final class Case {
        String name, camera, physical;
        float zoom = 1f;
        boolean req, sess;
        String fnum = "1.4";
        int md = 3;
        Case(String name, String camera, String physical, float zoom, boolean req, boolean sess, String fnum, int md) {
            this.name = name; this.camera = camera; this.physical = physical; this.zoom = zoom; this.req = req; this.sess = sess; this.fnum = fnum; this.md = md;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new TextView(this);
        view.setTextSize(11f);
        view.setPadding(16, 16, 16, 16);
        ScrollView sv = new ScrollView(this);
        sv.addView(view);
        setContentView(sv);
        dir = getExternalFilesDir("em_haltest");
        if (dir != null) {
            dir.mkdirs();
        }
        if (checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {"android.permission.CAMERA"}, 1);
            say("Camera permission requested - allow it, then start this test again.");
            return;
        }
        thread = new HandlerThread("EMHalTestCam");
        thread.start();
        handler = new Handler(thread.getLooper());
        cm = (CameraManager) getSystemService(CAMERA_SERVICE);
        keysMode = getIntent().getBooleanExtra("keys", false);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    runAll();
                } catch (Throwable e) {
                    say("test aborted: " + e);
                    Log.w(TAG, "aborted", e);
                }
            }
        }, "EMHalTest").start();
    }

    private void say(final String s) {
        Log.i(TAG, s);
        synchronized (text) {
            text.append(s).append('\n');
            if (dir != null) {
                try {
                    FileOutputStream os = new FileOutputStream(new File(dir, keysMode ? "em_haltest_keys.txt" : "em_haltest.txt"));
                    os.write(text.toString().getBytes("UTF-8"));
                    os.close();
                } catch (Throwable ignored) {
                }
            }
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                view.setText(text.toString());
            }
        });
    }

    private void runAll() throws Exception {
        say("EM HAL test. Point the camera at a subject 1-2 m away with a far background, keep it still.");
        String[] ids = cm.getCameraIdList();
        say("camera ids " + java.util.Arrays.toString(ids));
        for (String id : ids) {
            CameraCharacteristics c = cm.getCameraCharacteristics(id);
            say("camera " + id + " physical=" + c.getPhysicalCameraIds() + " facing=" + c.get(CameraCharacteristics.LENS_FACING));
        }
        List<Case> cases = new ArrayList<Case>();
        if (keysMode) {
            dumpKeys();
            dumpAllResult = true;
            cases.add(new Case("keys_tele_3.4x", "0", null, 3.4f, false, false, "1.4", 3));
        } else {
        cases.add(new Case("01_main_1x_base", "0", null, 1f, false, false, "1.4", 3));
        cases.add(new Case("02_main_1x_reqtags_f1.4", "0", null, 1f, true, false, "1.4", 3));
        cases.add(new Case("03_main_1x_sess_req_f1.4", "0", null, 1f, true, true, "1.4", 3));
        cases.add(new Case("04_tele_3.4x_base", "0", null, 3.4f, false, false, "1.4", 3));
        cases.add(new Case("05_tele_3.4x_reqtags_f1.4", "0", null, 3.4f, true, false, "1.4", 3));
        cases.add(new Case("06_tele_3.4x_reqtags_f16", "0", null, 3.4f, true, false, "16", 3));
        cases.add(new Case("07_tele_3.4x_sess_req_f1.4", "0", null, 3.4f, true, true, "1.4", 3));
        cases.add(new Case("08_tele_3.4x_sess_req_f16", "0", null, 3.4f, true, true, "16", 3));
        cases.add(new Case("09_tele_3.4x_sess_req_f1.4_md1", "0", null, 3.4f, true, true, "1.4", 1));
        cases.add(new Case("10_tele_3.4x_sess_req_f1.4_md2", "0", null, 3.4f, true, true, "1.4", 2));
        cases.add(new Case("11_phys4_base", "0", "4", 1f, false, false, "1.4", 3));
        cases.add(new Case("12_phys4_sess_req_f1.4", "0", "4", 1f, true, true, "1.4", 3));
        cases.add(new Case("13_phys4_sess_req_f16", "0", "4", 1f, true, true, "16", 3));
        cases.add(new Case("14_direct_id4_base", "4", null, 1f, false, false, "1.4", 3));
        }
        for (Case c : cases) {
            say("");
            say("===== " + c.name + " (camera " + c.camera + (c.physical != null ? " physical stream " + c.physical : "") + ", zoom " + c.zoom + ", req tags " + c.req + ", session tags " + c.sess + ", f/" + c.fnum + ", MD " + c.md + ")");
            try {
                runCase(c);
            } catch (Throwable e) {
                say("  CASE FAILED: " + e);
                Log.w(TAG, c.name, e);
            }
            Thread.sleep(400);
        }
        say("");
        say("===== DONE. Files: " + (dir != null ? dir.getAbsolutePath() : "?"));
    }

    /** keys mode (am start ... --ez keys true): every static, request, session key name of the cameras, plus every result key of one capture. */
    private void dumpKeys() {
        String[] ids = {"0", "1", "2", "3", "4"};
        for (String id : ids) {
            try {
                CameraCharacteristics c = cm.getCameraCharacteristics(id);
                say("");
                say("######## camera " + id + " static keys");
                for (CameraCharacteristics.Key<?> k : c.getKeys()) {
                    String n = k.getName();
                    if (!n.startsWith("android.")) {
                        say("static " + n + " = " + show(c.get(k)));
                    }
                }
                List<CaptureRequest.Key<?>> rk = c.getAvailableCaptureRequestKeys();
                say("camera " + id + " request keys (" + rk.size() + "), vendor ones:");
                for (CaptureRequest.Key<?> k : rk) {
                    if (!k.getName().startsWith("android.")) {
                        say("request " + k.getName());
                    }
                }
                List<CaptureRequest.Key<?>> sk = c.getAvailableSessionKeys();
                say("camera " + id + " session keys (" + (sk == null ? 0 : sk.size()) + ")");
                if (sk != null) {
                    for (CaptureRequest.Key<?> k : sk) {
                        say("session " + k.getName());
                    }
                }
                List<CaptureResult.Key<?>> resk = c.getAvailableCaptureResultKeys();
                say("camera " + id + " result keys (" + resk.size() + "), vendor ones:");
                for (CaptureResult.Key<?> k : resk) {
                    if (!k.getName().startsWith("android.")) {
                        say("result " + k.getName());
                    }
                }
            } catch (Throwable e) {
                say("camera " + id + " not readable: " + e);
            }
        }
    }

    // ---- tag helpers ----
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static CaptureRequest.Key findKey(CameraCharacteristics cc, String name, boolean session) {
        try {
            List<CaptureRequest.Key<?>> keys = session ? cc.getAvailableSessionKeys() : cc.getAvailableCaptureRequestKeys();
            if (keys != null) {
                for (CaptureRequest.Key<?> k : keys) {
                    if (k.getName().equals(name)) {
                        return k;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private String setTag(CaptureRequest.Builder b, CameraCharacteristics cc, String name, boolean session, Object... candidates) {
        CaptureRequest.Key key = findKey(cc, name, session);
        String how = "listed";
        if (key == null) {
            // not advertised: try creating the key by name with each candidate type
            how = "NOT listed for this app";
            for (Object cand : candidates) {
                try {
                    CaptureRequest.Key k = new CaptureRequest.Key(name, cand.getClass());
                    b.set(k, cand);
                    return "  " + name + ": " + how + ", accepted as " + cand.getClass().getSimpleName() + " = " + show(b.get(k));
                } catch (Throwable e) {
                    how = "NOT listed for this app (" + e.getClass().getSimpleName() + ")";
                }
            }
            return "  " + name + ": " + how + ", not set";
        }
        for (Object cand : candidates) {
            try {
                b.set(key, cand);
                Object back = b.get(key);
                return "  " + name + ": " + how + ", set " + cand.getClass().getSimpleName() + " " + show(cand) + " -> reads back " + show(back);
            } catch (Throwable e) {
                // wrong type, try the next
            }
        }
        return "  " + name + ": " + how + ", no candidate type accepted";
    }

    private void applyRequestTags(CaptureRequest.Builder b, CameraCharacteristics cc, Case c) {
        say(setTag(b, cc, "xiaomi.bokeh.enabled", false, Byte.valueOf((byte) 1), Integer.valueOf(1), Boolean.TRUE));
        say(setTag(b, cc, "xiaomi.bokehrear.enabled", false, Byte.valueOf((byte) 1), Integer.valueOf(1), Boolean.TRUE));
        say(setTag(b, cc, "xiaomi.bokeh.fNumberApplied", false, c.fnum, Float.valueOf(Float.parseFloat(c.fnum))));
        say(setTag(b, cc, "xiaomi.bokeh.MDMode", false, Byte.valueOf((byte) c.md), Integer.valueOf(c.md)));
    }

    private void applySessionTags(CaptureRequest.Builder b, CameraCharacteristics cc, Case c) {
        say(setTag(b, cc, "com.xiaomi.sessionparams.BokehMode", true, Integer.valueOf(1), Byte.valueOf((byte) 1), Boolean.TRUE));
        say(setTag(b, cc, "com.xiaomi.sessionparams.legendMode", true, Integer.valueOf(1), Byte.valueOf((byte) 1), Boolean.TRUE));
        say(setTag(b, cc, "com.xiaomi.sessionparams.bokehMDmode", true, Byte.valueOf((byte) c.md), Integer.valueOf(c.md)));
    }

    // ---- one case ----
    private void runCase(final Case c) throws Exception {
        final CameraCharacteristics cc = cm.getCameraCharacteristics(c.camera);
        StreamConfigurationMap map = cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        Size jpegSize = pick(map.getOutputSizes(android.graphics.ImageFormat.JPEG), 12500000L, true);
        Size prevSize = pick(map.getOutputSizes(android.graphics.ImageFormat.YUV_420_888), 1300000L, false);
        say("  jpeg " + jpegSize + " preview stream " + prevSize);

        final CameraDevice[] dev = new CameraDevice[1];
        final CountDownLatch opened = new CountDownLatch(1);
        final String[] openErr = new String[1];
        cm.openCamera(c.camera, new CameraDevice.StateCallback() {
            @Override
            public void onOpened(CameraDevice d) { dev[0] = d; opened.countDown(); }
            @Override
            public void onDisconnected(CameraDevice d) { openErr[0] = "disconnected"; d.close(); opened.countDown(); }
            @Override
            public void onError(CameraDevice d, int e) { openErr[0] = "error " + e; d.close(); opened.countDown(); }
        }, handler);
        if (!opened.await(8, TimeUnit.SECONDS) || dev[0] == null) {
            say("  open failed: " + (openErr[0] != null ? openErr[0] : "timeout"));
            return;
        }
        CameraCaptureSession session = null;
        ImageReader jpeg = ImageReader.newInstance(jpegSize.getWidth(), jpegSize.getHeight(), android.graphics.ImageFormat.JPEG, 2);
        ImageReader prev = ImageReader.newInstance(prevSize.getWidth(), prevSize.getHeight(), android.graphics.ImageFormat.YUV_420_888, 3);
        try {
            final CountDownLatch gotJpeg = new CountDownLatch(1);
            final byte[][] bytes = new byte[1][];
            jpeg.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
                @Override
                public void onImageAvailable(ImageReader r) {
                    Image im = r.acquireLatestImage();
                    if (im != null) {
                        ByteBuffer bb = im.getPlanes()[0].getBuffer();
                        byte[] a = new byte[bb.remaining()];
                        bb.get(a);
                        im.close();
                        bytes[0] = a;
                        gotJpeg.countDown();
                    }
                }
            }, handler);
            prev.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
                @Override
                public void onImageAvailable(ImageReader r) {
                    Image im = r.acquireLatestImage();
                    if (im != null) {
                        im.close();
                    }
                }
            }, handler);

            OutputConfiguration oj = new OutputConfiguration(jpeg.getSurface());
            OutputConfiguration op = new OutputConfiguration(prev.getSurface());
            if (c.physical != null) {
                oj.setPhysicalCameraId(c.physical);
                op.setPhysicalCameraId(c.physical);
            }
            List<OutputConfiguration> outs = new ArrayList<OutputConfiguration>();
            outs.add(op);
            outs.add(oj);

            final CaptureRequest.Builder preview = dev[0].createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            preview.addTarget(prev.getSurface());
            preview.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            if (c.zoom != 1f) {
                preview.set(CaptureRequest.CONTROL_ZOOM_RATIO, Float.valueOf(c.zoom));
            }
            if (c.sess) {
                applySessionTags(preview, cc, c);
            }

            final CountDownLatch configured = new CountDownLatch(1);
            final CameraCaptureSession[] sess = new CameraCaptureSession[1];
            final String[] cfgErr = new String[1];
            SessionConfiguration sc = new SessionConfiguration(SessionConfiguration.SESSION_REGULAR, outs, new Executor() {
                @Override
                public void execute(Runnable r) { handler.post(r); }
            }, new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession s) { sess[0] = s; configured.countDown(); }
                @Override
                public void onConfigureFailed(CameraCaptureSession s) { cfgErr[0] = "configure failed"; configured.countDown(); }
            });
            if (c.sess) {
                sc.setSessionParameters(preview.build());
            }
            dev[0].createCaptureSession(sc);
            if (!configured.await(10, TimeUnit.SECONDS) || sess[0] == null) {
                say("  session: " + (cfgErr[0] != null ? cfgErr[0] : "timeout"));
                return;
            }
            session = sess[0];
            say("  session configured");
            if (c.req) {
                applyRequestTags(preview, cc, c);
            }
            final int[] frames = new int[1];
            final CountDownLatch warm = new CountDownLatch(1);
            session.setRepeatingRequest(preview.build(), new CameraCaptureSession.CaptureCallback() {
                @Override
                public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest r, TotalCaptureResult res) {
                    if (++frames[0] == 20) {
                        warm.countDown();
                    }
                }
            }, handler);
            if (!warm.await(10, TimeUnit.SECONDS)) {
                say("  no preview frames");
                return;
            }
            final CaptureRequest.Builder still = dev[0].createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            still.addTarget(jpeg.getSurface());
            still.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            still.set(CaptureRequest.JPEG_QUALITY, Byte.valueOf((byte) 95));
            if (c.zoom != 1f) {
                still.set(CaptureRequest.CONTROL_ZOOM_RATIO, Float.valueOf(c.zoom));
            }
            if (c.req) {
                applyRequestTags(still, cc, c);
            }
            final CountDownLatch done = new CountDownLatch(1);
            final String[] summary = new String[1];
            session.capture(still.build(), new CameraCaptureSession.CaptureCallback() {
                @Override
                public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest r, TotalCaptureResult res) {
                    summary[0] = describe(res);
                    done.countDown();
                }
                @Override
                public void onCaptureFailed(CameraCaptureSession s, CaptureRequest r, android.hardware.camera2.CaptureFailure f) {
                    summary[0] = "capture failed, reason " + f.getReason();
                    done.countDown();
                }
            }, handler);
            boolean ok = done.await(12, TimeUnit.SECONDS) & gotJpeg.await(12, TimeUnit.SECONDS);
            say("  result: " + (summary[0] != null ? summary[0] : "none"));
            if (!ok || bytes[0] == null) {
                say("  no JPEG");
                return;
            }
            if (dir != null) {
                FileOutputStream os = new FileOutputStream(new File(dir, c.name + ".jpg"));
                os.write(bytes[0]);
                os.close();
            }
            say("  jpeg " + bytes[0].length + " bytes -> " + c.name + ".jpg   " + sharpness(bytes[0]));
        } finally {
            try { if (session != null) { session.close(); } } catch (Throwable ignored) { }
            try { dev[0].close(); } catch (Throwable ignored) { }
            jpeg.close();
            prev.close();
        }
    }

    private static Size pick(Size[] sizes, long maxArea, boolean largest) {
        Size best = null;
        for (Size s : sizes) {
            long a = (long) s.getWidth() * s.getHeight();
            if (a > maxArea) {
                continue;
            }
            if (best == null || (largest ? a > (long) best.getWidth() * best.getHeight() : Math.abs(a - 1000000L) < Math.abs((long) best.getWidth() * best.getHeight() - 1000000L))) {
                // prefer 4:3
                if (best == null || s.getWidth() * 3 == s.getHeight() * 4 || best.getWidth() * 3 != best.getHeight() * 4) {
                    best = s;
                }
            }
        }
        return best != null ? best : sizes[sizes.length - 1];
    }

    private String describe(TotalCaptureResult res) {
        StringBuilder b = new StringBuilder();
        try {
            b.append("activePhysical=").append(res.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID));
        } catch (Throwable e) {
            b.append("activePhysical=?");
        }
        b.append(" zoom=").append(res.get(CaptureResult.CONTROL_ZOOM_RATIO));
        b.append(" focal=").append(res.get(CaptureResult.LENS_FOCAL_LENGTH));
        b.append(" crop=").append(res.get(CaptureResult.SCALER_CROP_REGION));
        int n = 0;
        if (dumpAllResult) {
            for (CaptureResult.Key<?> k : res.getKeys()) {
                b.append("\n    all result key ").append(k.getName()).append(" = ").append(show(res.get(k)));
            }
        }
        for (CaptureResult.Key<?> k : res.getKeys()) {
            String name = k.getName().toLowerCase(Locale.US);
            for (String w : WORDS) {
                if (name.contains(w)) {
                    b.append("\n    result key ").append(k.getName()).append(" = ").append(show(res.get(k)));
                    n++;
                    break;
                }
            }
        }
        if (n == 0) {
            b.append("\n    no bokeh/legend keys in the result");
        }
        return b.toString();
    }

    private static String show(Object v) {
        if (v == null) {
            return "null";
        }
        if (v.getClass().isArray()) {
            int n = Array.getLength(v);
            StringBuilder b = new StringBuilder("[" + n + "] ");
            for (int i = 0; i < Math.min(n, 48); i++) {
                Object e = Array.get(v, i);
                b.append(e instanceof Byte ? String.format(Locale.US, "%02x", (Byte) e) : String.valueOf(e)).append(' ');
            }
            return b.toString();
        }
        return String.valueOf(v);
    }

    /** Laplacian variance of the grey picture: centre half vs the outer border (a blurred background lowers the border number). */
    private static String sharpness(byte[] jpeg) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            Bitmap bm = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, o);
            if (bm == null) {
                return "sharpness: undecodable";
            }
            int w = bm.getWidth(), h = bm.getHeight();
            int[] px = new int[w * h];
            bm.getPixels(px, 0, w, 0, 0, w, h);
            float[] g = new float[w * h];
            for (int i = 0; i < px.length; i++) {
                int p = px[i];
                g[i] = 0.299f * ((p >> 16) & 255) + 0.587f * ((p >> 8) & 255) + 0.114f * (p & 255);
            }
            double cs = 0, bs = 0; long cn = 0, bn = 0;
            for (int y = 1; y < h - 1; y++) {
                for (int x = 1; x < w - 1; x++) {
                    float l = g[(y - 1) * w + x] + g[(y + 1) * w + x] + g[y * w + x - 1] + g[y * w + x + 1] - 4 * g[y * w + x];
                    boolean centre = x > w / 4 && x < w * 3 / 4 && y > h / 4 && y < h * 3 / 4;
                    if (centre) { cs += l * l; cn++; } else { bs += l * l; bn++; }
                }
            }
            bm.recycle();
            return String.format(Locale.US, "sharpness centre %.1f border %.1f (ratio border/centre %.2f)", cs / Math.max(1, cn), bs / Math.max(1, bn), (bs / Math.max(1, bn)) / Math.max(1e-6, cs / Math.max(1, cn)));
        } catch (Throwable e) {
            return "sharpness failed " + e;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (thread != null) {
            thread.quitSafely();
        }
    }
}
