package essentialmoments.probe;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.graphics.YuvImage;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraExtensionCharacteristics;
import android.hardware.camera2.CameraExtensionSession;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureFailure;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.ExtensionSessionConfiguration;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Camera probe, mode from the intent extra "mode":
 *  info - every camera: facing, lens, sensor, equivalent focal length, physical cameras, factory pose and intrinsics, stream formats (DEPTH16?), all request/result/session key names, extensions
 *  dual - logical camera with two physical cameras as two separate output streams (every pair, JPEG; the widest+longest pair also as YUV), plus a direct open of each physical id; saves the pictures
 *  ext  - system camera extensions (AUTOMATIC and BOKEH) at zoom 1.0 and 3.4 (the 75mm lens), saves the pictures
 * Results go to getExternalFilesDir("em_probe"), log tag EMProbe.
 */
public final class DualProbeActivity extends Activity {
    private static final String TAG = "EMProbe";
    private static final String[] WORDS = {"bokeh", "legend", "depth", "portrait", "fnumber", "aperture", "blur", "xiaomi", "mi."};

    private TextView view;
    private File dir;
    private final StringBuilder text = new StringBuilder();
    private String mode;
    private CameraManager cm;
    private HandlerThread thread;
    private Handler handler;
    private Executor exec;
    private TextureView tv;
    private final CountDownLatch surfaceReady = new CountDownLatch(1);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        mode = getIntent().getStringExtra("mode");
        if (mode == null) {
            mode = "info";
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        tv = new TextureView(this);
        tv.setLayoutParams(new LinearLayout.LayoutParams(320, 240));
        tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
                surfaceReady.countDown();
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {
            }

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture s) {
            }
        });
        col.addView(tv);
        view = new TextView(this);
        view.setTextSize(11f);
        view.setPadding(16, 16, 16, 16);
        ScrollView sv = new ScrollView(this);
        sv.addView(view);
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(col);
        dir = getExternalFilesDir("em_probe");
        if (dir != null) {
            dir.mkdirs();
        }
        if (checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {"android.permission.CAMERA"}, 1);
            say("Camera permission requested - allow it, then start this test again.");
            return;
        }
        thread = new HandlerThread("EMProbeCam");
        thread.start();
        handler = new Handler(thread.getLooper());
        exec = new Executor() {
            @Override
            public void execute(Runnable r) {
                handler.post(r);
            }
        };
        cm = (CameraManager) getSystemService(CAMERA_SERVICE);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    say("mode " + mode + ", Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + "), " + Build.MANUFACTURER + " " + Build.MODEL + ", uid " + android.os.Process.myUid());
                    if ("dual".equals(mode)) {
                        dual();
                    } else if ("ext".equals(mode)) {
                        ext();
                    } else {
                        info();
                    }
                    say("DONE");
                } catch (Throwable e) {
                    say("test aborted: " + e);
                    Log.w(TAG, "aborted", e);
                }
            }
        }, "EMProbe").start();
    }

    private void say(final String s) {
        Log.i(TAG, s);
        synchronized (text) {
            text.append(s).append('\n');
            write(mode + ".txt", text.toString().getBytes());
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                synchronized (text) {
                    view.setText(text.toString());
                }
            }
        });
    }

    private void write(String name, byte[] data) {
        if (dir == null) {
            return;
        }
        try {
            FileOutputStream os = new FileOutputStream(new File(dir, name));
            os.write(data);
            os.close();
        } catch (Throwable ignored) {
        }
    }

    // ---------------------------------------------------------------- info

    private static String fmtName(int f) {
        switch (f) {
            case ImageFormat.JPEG: return "JPEG";
            case ImageFormat.YUV_420_888: return "YUV";
            case ImageFormat.RAW_SENSOR: return "RAW";
            case ImageFormat.DEPTH16: return "DEPTH16";
            case ImageFormat.DEPTH_POINT_CLOUD: return "DEPTH_POINT_CLOUD";
            case ImageFormat.PRIVATE: return "PRIVATE";
            case 0x48454946: return "HEIC";
            case 0x1002: return "JPEG_R";
            default: return "0x" + Integer.toHexString(f);
        }
    }

    private static double equivFocal(CameraCharacteristics c) {
        float[] fl = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
        android.util.SizeF ss = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
        if (fl == null || fl.length == 0 || ss == null) {
            return 0;
        }
        return fl[0] * 43.27 / Math.hypot(ss.getWidth(), ss.getHeight());
    }

    private void describe(String id, String indent) throws Exception {
        CameraCharacteristics c = cm.getCameraCharacteristics(id);
        Integer facing = c.get(CameraCharacteristics.LENS_FACING);
        say(indent + "camera " + id + " facing=" + facing + " eq.focal=" + String.format(Locale.US, "%.1f", equivFocal(c)) + "mm focal=" + Arrays.toString(c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS))
                + " aperture=" + Arrays.toString(c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)) + " sensor=" + c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) + " pixels=" + c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                + " minFocus=" + c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE));
        int[] caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
        say(indent + "  capabilities=" + Arrays.toString(caps) + " (11=logical multi camera, 8=depth output, 3=raw)");
        say(indent + "  pose: reference=" + c.get(CameraCharacteristics.LENS_POSE_REFERENCE) + " translation=" + Arrays.toString(c.get(CameraCharacteristics.LENS_POSE_TRANSLATION))
                + " rotation=" + Arrays.toString(c.get(CameraCharacteristics.LENS_POSE_ROTATION)));
        say(indent + "  intrinsics=" + Arrays.toString(c.get(CameraCharacteristics.LENS_INTRINSIC_CALIBRATION)) + " distortion=" + Arrays.toString(c.get(CameraCharacteristics.LENS_DISTORTION))
                + " activeArray=" + c.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE));
        say(indent + "  zoomRange=" + c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE) + " sync=" + c.get(CameraCharacteristics.LOGICAL_MULTI_CAMERA_SENSOR_SYNC_TYPE));
        Set<String> phys = c.getPhysicalCameraIds();
        say(indent + "  physical ids=" + phys);
        StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        if (map != null) {
            StringBuilder sb = new StringBuilder();
            for (int f : map.getOutputFormats()) {
                Size[] sz = map.getOutputSizes(f);
                Size big = null;
                if (sz != null) {
                    for (Size s : sz) {
                        if (big == null || (long) s.getWidth() * s.getHeight() > (long) big.getWidth() * big.getHeight()) {
                            big = s;
                        }
                    }
                }
                sb.append(fmtName(f)).append(' ').append(sz == null ? 0 : sz.length).append(" sizes, max ").append(big).append("; ");
            }
            say(indent + "  formats: " + sb);
        }
        StringBuilder keys = new StringBuilder();
        List<String> hits = new ArrayList<>();
        keys.append("REQUEST KEYS\n");
        for (CaptureRequest.Key<?> k : c.getAvailableCaptureRequestKeys()) {
            keys.append(k.getName()).append('\n');
            hit(hits, "req", k.getName());
        }
        keys.append("\nRESULT KEYS\n");
        for (CaptureResult.Key<?> k : c.getAvailableCaptureResultKeys()) {
            keys.append(k.getName()).append('\n');
            hit(hits, "res", k.getName());
        }
        keys.append("\nSESSION KEYS\n");
        List<CaptureRequest.Key<?>> sk = c.getAvailableSessionKeys();
        if (sk != null) {
            for (CaptureRequest.Key<?> k : sk) {
                keys.append(k.getName()).append('\n');
                hit(hits, "sess", k.getName());
            }
        }
        keys.append("\nALL CHARACTERISTICS KEYS\n");
        for (CameraCharacteristics.Key<?> k : c.getKeys()) {
            keys.append(k.getName()).append('\n');
            hit(hits, "char", k.getName());
        }
        write("keys_" + id + ".txt", keys.toString().getBytes());
        say(indent + "  keys written to keys_" + id + ".txt; vendor/bokeh related: " + hits);
    }

    private static void hit(List<String> hits, String kind, String name) {
        String l = name.toLowerCase(Locale.US);
        for (String w : WORDS) {
            if (l.contains(w)) {
                hits.add(kind + ":" + name);
                return;
            }
        }
    }

    private void info() throws Exception {
        String[] ids = cm.getCameraIdList();
        say("camera ids: " + Arrays.toString(ids));
        Set<String> listed = new HashSet<>(Arrays.asList(ids));
        Set<String> phys = new HashSet<>();
        for (String id : ids) {
            try {
                describe(id, "");
                phys.addAll(cm.getCameraCharacteristics(id).getPhysicalCameraIds());
            } catch (Throwable e) {
                say("camera " + id + " not readable: " + e);
            }
        }
        for (String id : phys) {
            if (!listed.contains(id)) {
                try {
                    say("physical camera " + id + " (not in the id list):");
                    describe(id, "  ");
                } catch (Throwable e) {
                    say("  physical camera " + id + " characteristics: " + e);
                }
            }
        }
        for (int i = 0; i < 12; i++) {
            String id = String.valueOf(i);
            if (!listed.contains(id) && !phys.contains(id)) {
                try {
                    cm.getCameraCharacteristics(id);
                    say("hidden camera id " + id + " is readable");
                    describe(id, "  ");
                } catch (Throwable ignored) {
                }
            }
        }
        for (String id : ids) {
            try {
                CameraExtensionCharacteristics ec = cm.getCameraExtensionCharacteristics(id);
                List<Integer> ex = ec.getSupportedExtensions();
                say("extensions of camera " + id + ": " + ex + " (0 automatic, 1 face retouch, 2 bokeh, 3 hdr, 4 night)");
                for (int e : ex) {
                    List<Size> js = ec.getExtensionSupportedSizes(e, ImageFormat.JPEG);
                    List<Size> ps = ec.getExtensionSupportedSizes(e, SurfaceTexture.class);
                    String keys = "";
                    if (Build.VERSION.SDK_INT >= 34) {
                        try {
                            List<String> names = new ArrayList<>();
                            for (CaptureRequest.Key<?> k : ec.getAvailableCaptureRequestKeys(e)) {
                                names.add(k.getName());
                            }
                            keys = " request keys=" + names;
                        } catch (Throwable t) {
                            keys = " request keys: " + t;
                        }
                    }
                    say("  ext " + e + ": jpeg " + (js == null || js.isEmpty() ? "-" : js.get(0) + " (" + js.size() + ")") + ", preview " + (ps == null || ps.isEmpty() ? "-" : ps.get(0) + " (" + ps.size() + ")") + keys);
                }
            } catch (Throwable t) {
                say("extensions of camera " + id + ": " + t);
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private CameraDevice open(String id) throws Exception {
        final CameraDevice[] dev = new CameraDevice[1];
        final CountDownLatch l = new CountDownLatch(1);
        final String[] err = {null};
        cm.openCamera(id, new CameraDevice.StateCallback() {
            @Override
            public void onOpened(CameraDevice d) {
                dev[0] = d;
                l.countDown();
            }

            @Override
            public void onDisconnected(CameraDevice d) {
                err[0] = "disconnected";
                d.close();
                l.countDown();
            }

            @Override
            public void onError(CameraDevice d, int e) {
                err[0] = "error " + e;
                d.close();
                l.countDown();
            }
        }, handler);
        if (!l.await(10, TimeUnit.SECONDS)) {
            say("  open " + id + ": timeout");
            return null;
        }
        if (dev[0] == null) {
            say("  open " + id + ": " + err[0]);
        }
        return dev[0];
    }

    private Size pick(String phys, String logical, int fmt, long maxPixels) {
        CameraCharacteristics c = null;
        try {
            c = cm.getCameraCharacteristics(phys);
        } catch (Throwable ignored) {
        }
        StreamConfigurationMap map = null;
        try {
            if (c != null) {
                map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            }
            if (map == null) {
                map = cm.getCameraCharacteristics(logical).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            }
        } catch (Throwable ignored) {
        }
        Size best = null;
        if (map != null && map.getOutputSizes(fmt) != null) {
            for (Size s : map.getOutputSizes(fmt)) {
                long px = (long) s.getWidth() * s.getHeight();
                if (px <= maxPixels && (best == null || px > (long) best.getWidth() * best.getHeight())) {
                    best = s;
                }
            }
        }
        return best == null ? new Size(1600, 1200) : best;
    }

    private static byte[] bytes(Image im) {
        if (im.getFormat() == ImageFormat.JPEG) {
            ByteBuffer b = im.getPlanes()[0].getBuffer();
            byte[] d = new byte[b.remaining()];
            b.get(d);
            return d;
        }
        int w = im.getWidth(), h = im.getHeight();
        Image.Plane[] p = im.getPlanes();
        byte[] nv = new byte[w * h * 3 / 2];
        ByteBuffer y = p[0].getBuffer();
        int ys = p[0].getRowStride();
        for (int r = 0; r < h; r++) {
            y.position(r * ys);
            y.get(nv, r * w, w);
        }
        ByteBuffer u = p[1].getBuffer(), v = p[2].getBuffer();
        int rs = p[1].getRowStride(), ps = p[1].getPixelStride();
        int o = w * h;
        for (int r = 0; r < h / 2; r++) {
            for (int cx = 0; cx < w / 2; cx++) {
                nv[o++] = v.get(r * rs + cx * ps);
                nv[o++] = u.get(r * rs + cx * ps);
            }
        }
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        new YuvImage(nv, ImageFormat.NV21, w, h, null).compressToJpeg(new Rect(0, 0, w, h), 95, os);
        return os.toByteArray();
    }

    private static ImageReader reader(Size s, int fmt, final LinkedBlockingQueue<byte[]> q, Handler h) {
        ImageReader r = ImageReader.newInstance(s.getWidth(), s.getHeight(), fmt, 3);
        r.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            @Override
            public void onImageAvailable(ImageReader rd) {
                Image im = rd.acquireNextImage();
                if (im == null) {
                    return;
                }
                try {
                    q.offer(bytes(im));
                } catch (Throwable ignored) {
                } finally {
                    im.close();
                }
            }
        }, h);
        return r;
    }

    // ---------------------------------------------------------------- dual

    private void dual() throws Exception {
        for (String id : cm.getCameraIdList()) {
            CameraCharacteristics c = cm.getCameraCharacteristics(id);
            Integer facing = c.get(CameraCharacteristics.LENS_FACING);
            final List<String> phys = new ArrayList<>(c.getPhysicalCameraIds());
            if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK || phys.size() < 2) {
                continue;
            }
            Collections.sort(phys, new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    try {
                        return Double.compare(equivFocal(cm.getCameraCharacteristics(a)), equivFocal(cm.getCameraCharacteristics(b)));
                    } catch (Throwable e) {
                        return a.compareTo(b);
                    }
                }
            });
            StringBuilder sb = new StringBuilder();
            for (String p : phys) {
                try {
                    sb.append(p).append('=').append(String.format(Locale.US, "%.0f", equivFocal(cm.getCameraCharacteristics(p)))).append("mm ");
                } catch (Throwable e) {
                    sb.append(p).append("=? ");
                }
            }
            say("logical camera " + id + " physical cameras (shortest to longest): " + sb);
            for (int i = 0; i < phys.size(); i++) {
                for (int j = i + 1; j < phys.size(); j++) {
                    tryDual(id, phys.get(i), phys.get(j), ImageFormat.JPEG);
                }
            }
            tryDual(id, phys.get(0), phys.get(phys.size() - 1), ImageFormat.YUV_420_888);
            for (String p : phys) {
                say("== direct open of physical id " + p);
                CameraDevice d = open(p);
                if (d != null) {
                    say("  opened " + p + " directly");
                    d.close();
                    Thread.sleep(500);
                }
            }
        }
    }

    private void tryDual(String logical, String a, String b, int fmt) throws Exception {
        say("== two physical streams: logical " + logical + " + physical " + a + " and " + b + " as " + fmtName(fmt));
        CameraDevice dev = open(logical);
        if (dev == null) {
            return;
        }
        ImageReader ra = null, rb = null;
        try {
            Size sa = pick(a, logical, fmt, 13000000L), sb = pick(b, logical, fmt, 13000000L);
            final LinkedBlockingQueue<byte[]> qa = new LinkedBlockingQueue<>(), qb = new LinkedBlockingQueue<>();
            ra = reader(sa, fmt, qa, handler);
            rb = reader(sb, fmt, qb, handler);
            OutputConfiguration oa = new OutputConfiguration(ra.getSurface());
            oa.setPhysicalCameraId(a);
            OutputConfiguration ob = new OutputConfiguration(rb.getSurface());
            ob.setPhysicalCameraId(b);
            final CameraCaptureSession[] sess = new CameraCaptureSession[1];
            final CountDownLatch cfg = new CountDownLatch(1);
            SessionConfiguration sc = new SessionConfiguration(SessionConfiguration.SESSION_REGULAR, Arrays.asList(oa, ob), exec, new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession s) {
                    sess[0] = s;
                    cfg.countDown();
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession s) {
                    cfg.countDown();
                }
            });
            dev.createCaptureSession(sc);
            if (!cfg.await(10, TimeUnit.SECONDS) || sess[0] == null) {
                say("  RESULT: session could not be configured (sizes " + sa + " + " + sb + ")");
                return;
            }
            say("  session configured (sizes " + sa + " + " + sb + ")");
            CaptureRequest.Builder rq = dev.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            rq.addTarget(ra.getSurface());
            rq.addTarget(rb.getSurface());
            byte[] da = null, db = null;
            for (int n = 0; n < 3; n++) {
                final CountDownLatch done = new CountDownLatch(1);
                final String[] info = {""};
                sess[0].capture(rq.build(), new CameraCaptureSession.CaptureCallback() {
                    @Override
                    public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest r, TotalCaptureResult t) {
                        StringBuilder x = new StringBuilder();
                        x.append("logical ts=").append(t.get(CaptureResult.SENSOR_TIMESTAMP)).append(" active physical=").append(t.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID));
                        Map<String, CaptureResult> m = t.getPhysicalCameraResults();
                        for (Map.Entry<String, CaptureResult> e : m.entrySet()) {
                            x.append("; phys ").append(e.getKey()).append(" ts=").append(e.getValue().get(CaptureResult.SENSOR_TIMESTAMP)).append(" focal=").append(e.getValue().get(CaptureResult.LENS_FOCAL_LENGTH));
                        }
                        info[0] = x.toString();
                        done.countDown();
                    }

                    @Override
                    public void onCaptureFailed(CameraCaptureSession s, CaptureRequest r, CaptureFailure f) {
                        info[0] = "capture failed, reason " + f.getReason();
                        done.countDown();
                    }
                }, handler);
                if (!done.await(10, TimeUnit.SECONDS)) {
                    say("  RESULT: capture timed out");
                    return;
                }
                da = qa.poll(6, TimeUnit.SECONDS);
                db = qb.poll(6, TimeUnit.SECONDS);
                if (n == 2 || da == null || db == null) {
                    say("  capture " + (n + 1) + ": " + info[0]);
                }
                if (da == null || db == null) {
                    break;
                }
            }
            if (da != null && db != null) {
                String base = "dual_" + logical + "_" + a + "_" + b + "_" + fmtName(fmt);
                write(base + "_" + a + ".jpg", da);
                write(base + "_" + b + ".jpg", db);
                say("  RESULT: OK, both pictures received (" + da.length + " and " + db.length + " bytes), saved " + base + "_*.jpg");
            } else {
                say("  RESULT: capture completed but only " + (da != null ? "first" : db != null ? "second" : "no") + " picture arrived");
            }
        } catch (Throwable t) {
            say("  RESULT: failed: " + t);
        } finally {
            try {
                dev.close();
            } catch (Throwable ignored) {
            }
            if (ra != null) {
                ra.close();
            }
            if (rb != null) {
                rb.close();
            }
            Thread.sleep(700);
        }
    }

    // ---------------------------------------------------------------- extensions

    private void ext() throws Exception {
        if (!surfaceReady.await(10, TimeUnit.SECONDS)) {
            say("preview surface did not become available");
            return;
        }
        for (String id : cm.getCameraIdList()) {
            Integer facing = cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
            if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) {
                continue;
            }
            List<Integer> ex;
            try {
                ex = cm.getCameraExtensionCharacteristics(id).getSupportedExtensions();
            } catch (Throwable t) {
                say("camera " + id + ": " + t);
                continue;
            }
            say("camera " + id + " supports extensions " + ex);
            for (int type : new int[] {2, 0}) {
                if (!ex.contains(type)) {
                    say("  extension " + type + " not supported");
                    continue;
                }
                for (float zoom : new float[] {1.0f, 3.4f}) {
                    extCapture(id, type, zoom);
                }
            }
        }
    }

    private void extCapture(String id, int type, float zoom) throws Exception {
        say("== extension " + type + " on camera " + id + " at zoom " + zoom);
        CameraExtensionCharacteristics ec = cm.getCameraExtensionCharacteristics(id);
        List<Size> js = ec.getExtensionSupportedSizes(type, ImageFormat.JPEG);
        List<Size> ps = ec.getExtensionSupportedSizes(type, SurfaceTexture.class);
        if (js.isEmpty() || ps.isEmpty()) {
            say("  no sizes");
            return;
        }
        Size jsz = js.get(0);
        for (Size s : js) {
            if ((long) s.getWidth() * s.getHeight() > (long) jsz.getWidth() * jsz.getHeight()) {
                jsz = s;
            }
        }
        Size psz = ps.get(0);
        for (Size s : ps) {
            long px = (long) s.getWidth() * s.getHeight();
            if (px <= 1920L * 1080 && px > (long) psz.getWidth() * psz.getHeight()) {
                psz = s;
            }
        }
        boolean zoomKey = false;
        String keyNames = "";
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                for (CaptureRequest.Key<?> k : ec.getAvailableCaptureRequestKeys(type)) {
                    keyNames += k.getName() + " ";
                    if (k.equals(CaptureRequest.CONTROL_ZOOM_RATIO)) {
                        zoomKey = true;
                    }
                }
            } catch (Throwable t) {
                say("  request keys: " + t);
            }
        }
        say("  jpeg " + jsz + ", preview " + psz + ", zoom key available=" + zoomKey + (keyNames.isEmpty() ? "" : ", keys: " + keyNames));
        SurfaceTexture st = tv.getSurfaceTexture();
        st.setDefaultBufferSize(psz.getWidth(), psz.getHeight());
        Surface pv = new Surface(st);
        final LinkedBlockingQueue<byte[]> q = new LinkedBlockingQueue<>();
        ImageReader jr = reader(jsz, ImageFormat.JPEG, q, handler);
        CameraDevice dev = open(id);
        if (dev == null) {
            return;
        }
        try {
            final CameraExtensionSession[] sess = new CameraExtensionSession[1];
            final CountDownLatch cfg = new CountDownLatch(1);
            ExtensionSessionConfiguration esc = new ExtensionSessionConfiguration(type, Arrays.asList(new OutputConfiguration(pv), new OutputConfiguration(jr.getSurface())), exec, new CameraExtensionSession.StateCallback() {
                @Override
                public void onConfigured(CameraExtensionSession s) {
                    sess[0] = s;
                    cfg.countDown();
                }

                @Override
                public void onConfigureFailed(CameraExtensionSession s) {
                    cfg.countDown();
                }
            });
            dev.createExtensionSession(esc);
            if (!cfg.await(15, TimeUnit.SECONDS) || sess[0] == null) {
                say("  RESULT: extension session could not be configured");
                return;
            }
            CaptureRequest.Builder pr = dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            pr.addTarget(pv);
            CaptureRequest.Builder sr = dev.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            sr.addTarget(jr.getSurface());
            if (zoomKey) {
                pr.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
                sr.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
            } else if (zoom != 1.0f) {
                say("  zoom cannot be set in this extension; skipping the zoomed shot");
                return;
            }
            final List<String> resKeys = new ArrayList<>();
            sess[0].setRepeatingRequest(pr.build(), exec, new CameraExtensionSession.ExtensionCaptureCallback() {
                @Override
                public void onCaptureResultAvailable(CameraExtensionSession s, CaptureRequest r, TotalCaptureResult t) {
                    if (resKeys.isEmpty()) {
                        for (CaptureResult.Key<?> k : t.getKeys()) {
                            resKeys.add(k.getName());
                        }
                    }
                }
            });
            Thread.sleep(2500);
            final CountDownLatch done = new CountDownLatch(1);
            final String[] info = {""};
            sess[0].capture(sr.build(), exec, new CameraExtensionSession.ExtensionCaptureCallback() {
                @Override
                public void onCaptureProcessStarted(CameraExtensionSession s, CaptureRequest r) {
                    info[0] = "processing started";
                }

                @Override
                public void onCaptureFailed(CameraExtensionSession s, CaptureRequest r) {
                    info[0] = "capture failed";
                    done.countDown();
                }

                @Override
                public void onCaptureSequenceCompleted(CameraExtensionSession s, int id) {
                    done.countDown();
                }

                @Override
                public void onCaptureSequenceAborted(CameraExtensionSession s, int id) {
                    info[0] = "sequence aborted";
                    done.countDown();
                }
            });
            byte[] d = q.poll(25, TimeUnit.SECONDS);
            done.await(2, TimeUnit.SECONDS);
            if (d == null) {
                say("  RESULT: no picture (" + info[0] + ")");
            } else {
                String name = "ext" + type + "_cam" + id + "_zoom" + zoom + ".jpg";
                write(name, d);
                say("  RESULT: OK picture " + d.length + " bytes, saved " + name);
            }
            List<String> hits = new ArrayList<>();
            for (String k : resKeys) {
                hit(hits, "res", k);
            }
            say("  preview result keys: " + resKeys.size() + ", bokeh/vendor related: " + hits);
            try {
                sess[0].stopRepeating();
            } catch (Throwable ignored) {
            }
            sess[0].close();
        } catch (Throwable t) {
            say("  RESULT: failed: " + t);
        } finally {
            try {
                dev.close();
            } catch (Throwable ignored) {
            }
            jr.close();
            pv.release();
            Thread.sleep(1000);
        }
    }
}
