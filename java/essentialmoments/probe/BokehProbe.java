package essentialmoments.probe;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.util.Log;

import java.lang.reflect.Array;
import java.util.List;
import java.util.Locale;

/**
 * Diagnostic (tag EMBokehProbe, persist.em.probebokeh = 1): the vendor bokeh / Legend information of the cameras. The 18 Pro camera makes the 75mm blur with the HAL's dual-camera
 * bokeh (session parameters BokehMode / bokehRole, request tags xiaomi.bokeh.* and com.xiaomi.camera.bokehConfig.request) in a plain session. This logs, for the logical rear camera and
 * its physical cameras, every static key that mentions bokeh, legend, cv lens, depth or portrait with its value, and which bokeh / legend keys are allowed in a session and in a request.
 */
public final class BokehProbe {
    private static final String TAG = "EMBokehProbe";
    private static final String[] WORDS = {"bokeh", "legend", "cvlens", "cv_lens", "depth", "portrait", "fnumber", "aperture", "master", "slave"};

    private BokehProbe() {}

    public static void run(Context context) {
        try {
            CameraManager manager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            String[] ids = {"0", "2", "3", "4"};
            for (String id : ids) {
                try {
                    CameraCharacteristics c = manager.getCameraCharacteristics(id);
                    Log.i(TAG, "---- camera " + id + " ----");
                    for (CameraCharacteristics.Key<?> key : c.getKeys()) {
                        if (matches(key.getName())) {
                            Log.i(TAG, "static " + key.getName() + " = " + show(c.get(key)));
                        }
                    }
                    for (CaptureRequest.Key<?> key : c.getAvailableSessionKeys()) {
                        if (matches(key.getName())) {
                            Log.i(TAG, "session key allowed: " + key.getName());
                        }
                    }
                    for (CaptureRequest.Key<?> key : c.getAvailableCaptureRequestKeys()) {
                        if (matches(key.getName())) {
                            Log.i(TAG, "request key allowed: " + key.getName());
                        }
                    }
                } catch (Throwable e) {
                    Log.w(TAG, "camera " + id + " not readable: " + e);
                }
            }
            Log.i(TAG, "---- end ----");
        } catch (Throwable e) {
            Log.w(TAG, "bokeh probe failed", e);
        }
    }

    private static boolean matches(String name) {
        String n = name.toLowerCase(Locale.US);
        for (String w : WORDS) {
            if (n.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private static String show(Object v) {
        if (v == null) {
            return "null";
        }
        if (v.getClass().isArray()) {
            int n = Array.getLength(v);
            StringBuilder b = new StringBuilder(v.getClass().getComponentType().getSimpleName()).append('[').append(n).append("] ");
            int limit = Math.min(n, 96);
            for (int i = 0; i < limit; i++) {
                Object e = Array.get(v, i);
                if (e instanceof Byte) {
                    b.append(String.format(Locale.US, "%02x", (Byte) e));
                } else {
                    b.append(e).append(i + 1 < limit ? "," : "");
                }
            }
            if (n > limit) {
                b.append("...");
            }
            return b.toString();
        }
        if (v instanceof List) {
            return v.toString();
        }
        return String.valueOf(v);
    }
}
