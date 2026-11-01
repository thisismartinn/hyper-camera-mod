package essentialmoments.probe;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraExtensionCharacteristics;
import android.hardware.camera2.CameraManager;
import android.util.Log;
import android.util.Size;

import java.util.List;
import java.util.Set;

/** Diagnostic only: logs (tag EMProbe) which camera extension types the system offers to this app, once per process. */
public final class ExtProbe {
    private static final String TAG = "EMProbe";
    private static final String[] NAMES = {"AUTOMATIC", "FACE_RETOUCH", "BOKEH", "HDR", "NIGHT"};
    private static boolean started;

    private ExtProbe() {}

    public static synchronized void run(final Context context) {
        if (started) {
            return;
        }
        started = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    probe(context);
                } catch (Throwable e) {
                    Log.w(TAG, "probe failed", e);
                }
            }
        }, "EMProbe");
        t.start();
    }

    private static void probe(Context context) throws Exception {
        CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        String[] ids = cm.getCameraIdList();
        Log.i(TAG, "camera ids=" + java.util.Arrays.toString(ids));
        try {
            probeHidden(cm, ids);
        } catch (Throwable e) {
            Log.w(TAG, "hidden id probe failed", e);
        }
        for (String id : ids) {
            CameraCharacteristics cc = cm.getCameraCharacteristics(id);
            Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
            Set<String> physical = cc.getPhysicalCameraIds();
            Log.i(TAG, "camera " + id + " facing=" + facing + " physical=" + physical);
            CameraExtensionCharacteristics ext = cm.getCameraExtensionCharacteristics(id);
            List<Integer> types = ext.getSupportedExtensions();
            Log.i(TAG, "camera " + id + " supported extensions=" + types);
            for (int type : types) {
                String name = type >= 0 && type < NAMES.length ? NAMES[type] : "type" + type;
                try {
                    List<Size> jpeg = ext.getExtensionSupportedSizes(type, ImageFormat.JPEG);
                    List<Size> preview = ext.getExtensionSupportedSizes(type, SurfaceTexture.class);
                    Log.i(TAG, "camera " + id + " ext " + name + " jpeg=" + sizes(jpeg) + " preview=" + sizes(preview));
                } catch (Throwable e) {
                    Log.w(TAG, "camera " + id + " ext " + name + " sizes failed", e);
                }
                try {
                    Log.i(TAG, "camera " + id + " ext " + name + " requestKeys=" + ext.getAvailableCaptureRequestKeys(type));
                } catch (Throwable e) {
                    Log.w(TAG, "camera " + id + " ext " + name + " keys failed: " + e);
                }
            }
        }
        String openId = ExtTest.text("persist.em.probeopen", "");
        if (!openId.isEmpty()) {
            Thread.sleep(6000);
            ExtTest.openAndRun(context, openId);
        }
    }

    /** Which other camera ids (the physical lenses of the logical camera, and any id 0-63) can this app read, and do they offer extensions. */
    private static void probeHidden(CameraManager cm, String[] listed) {
        java.util.TreeSet<String> candidates = new java.util.TreeSet<>();
        for (int i = 0; i < 64; i++) {
            candidates.add(String.valueOf(i));
        }
        for (String id : listed) {
            try {
                candidates.addAll(cm.getCameraCharacteristics(id).getPhysicalCameraIds());
            } catch (Throwable ignored) {
                // not a logical camera
            }
        }
        java.util.List<String> known = java.util.Arrays.asList(listed);
        for (String id : candidates) {
            try {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                float[] focal = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                android.util.SizeF sensor = cc.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
                android.graphics.Rect active = cc.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                String ext;
                try {
                    ext = String.valueOf(cm.getCameraExtensionCharacteristics(id).getSupportedExtensions());
                } catch (Throwable e) {
                    ext = "failed: " + e;
                }
                Log.i(TAG, "id " + id + (known.contains(id) ? " (listed)" : " (HIDDEN but readable)") + " facing=" + facing + " focal=" + java.util.Arrays.toString(focal)
                        + " sensor=" + sensor + " active=" + active + " extensions=" + ext);
            } catch (Throwable e) {
                // unknown id: nothing to log for 0-63, but say so for the ids the logical camera names as physical
            }
        }
    }

    private static String sizes(List<Size> list) {
        if (list == null) {
            return "null";
        }
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < list.size() && i < 12; i++) {
            b.append(i == 0 ? "" : ", ").append(list.get(i));
        }
        return b.append(list.size() > 12 ? ", ...(" + list.size() + ")" : "").append("]").toString();
    }
}
