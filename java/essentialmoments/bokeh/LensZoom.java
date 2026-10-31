package essentialmoments.bokeh;

import android.hardware.camera2.CaptureRequest;
import android.util.Log;

/**
 * Zoom of the lens effects (tag EMZoom): while the session is BOKEH, the 35mm effect asks for 1.5x (35mm equivalent of the main camera) and the 75mm effect for 3.4x
 * (the tele camera). The zoom strip of the app cannot change the lens in a BOKEH session, so the chip decides.
 */
public final class LensZoom {
    private static final String TAG = "EMZoom";
    private static float last;

    private LensZoom() {}

    /** Zoom for an effect from a system property (to try other values without a rebuild), else the default. */
    private static float read(String name, float fallback) {
        try {
            String v = (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
            return v == null || v.isEmpty() ? fallback : Float.parseFloat(v);
        } catch (Throwable e) {
            return fallback;
        }
    }

    public static void apply(CaptureRequest.Builder builder) {
        try {
            if (ExtType.type() != 2) {
                return;
            }
            int effect = LensChip.effect();
            float zoom = effect == 2 ? read("persist.em.zoom75", 3.4f) : read("persist.em.zoom35", 1.5f);
            builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
            if (zoom != last) {
                last = zoom;
                Log.i(TAG, "lens effect " + (effect == 2 ? "75mm" : "35mm") + " -> zoom " + zoom);
            }
        } catch (Throwable e) {
            Log.w(TAG, "zoom not set", e);
        }
    }
}
