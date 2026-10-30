package essentialmoments.compat;

import android.hardware.camera2.CaptureRequest;
import android.util.Log;

import java.lang.reflect.Array;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Hook for every {@code CaptureRequest.Builder.build()} in the camera (see scripts/patches/request_hook.py).
 * Current behaviour: returns exactly what {@code build()} returns. Diagnostic only: logs the keys and values of each
 * distinct request under the tag "EMCompat", so the requests of a failing mode can be compared with a working one.
 */
public final class Compat {
    private static final String TAG = "EMCompat";
    private static final int MAX_LINES = 3000;
    private static final Set<String> SEEN = new HashSet<>();
    private static int lines;
    private static int requests;

    private Compat() {
    }

    public static CaptureRequest build(CaptureRequest.Builder builder) {
        CaptureRequest request = builder.build();
        try {
            diagnose(request);
        } catch (Throwable t) {
            // diagnostic only; never affect the camera
        }
        return request;
    }

    private static synchronized void diagnose(CaptureRequest request) {
        if (lines >= MAX_LINES) {
            return;
        }
        List<CaptureRequest.Key<?>> keys = request.getKeys();
        StringBuilder names = new StringBuilder();
        for (CaptureRequest.Key<?> key : keys) {
            String name = key.getName();
            names.append(name);
            if (!name.startsWith("android.")) {
                names.append('=').append(value(request, key));
            }
            names.append(';');
        }
        String signature = Integer.toHexString(names.toString().hashCode());
        if (!SEEN.add(signature)) {
            return;
        }
        requests++;
        String camera = "?";
        try {
            Object id = CaptureRequest.class.getMethod("getLogicalCameraId").invoke(request);
            camera = String.valueOf(id);
        } catch (Throwable ignored) {
        }
        Log.i(TAG, "request #" + requests + " sig=" + signature + " camera=" + camera + " keys=" + keys.size()
                + " template=" + templateOf(request));
        lines++;
        for (CaptureRequest.Key<?> key : keys) {
            Log.i(TAG, "  #" + requests + " " + key.getName() + " = " + value(request, key));
            lines++;
        }
    }

    private static String templateOf(CaptureRequest request) {
        try {
            Object intent = request.get(CaptureRequest.CONTROL_CAPTURE_INTENT);
            return String.valueOf(intent);
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String value(CaptureRequest request, CaptureRequest.Key<?> key) {
        try {
            return format(request.get(key));
        } catch (Throwable t) {
            return "<" + t.getClass().getSimpleName() + ">";
        }
    }

    private static String format(Object v) {
        if (v == null) {
            return "null";
        }
        if (v.getClass().isArray()) {
            StringBuilder sb = new StringBuilder("[");
            int n = Array.getLength(v);
            for (int i = 0; i < n && i < 32; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(format(Array.get(v, i)));
            }
            if (n > 32) {
                sb.append(",...(").append(n).append(')');
            }
            return sb.append(']').toString();
        }
        return String.valueOf(v);
    }
}
