package essentialmoments.bokeh;

import android.graphics.Rect;
import android.hardware.camera2.CaptureRequest;
import android.util.Log;

import essentialmoments.probe.LensLog;

/**
 * Framing and blur of the lens effects in a BOKEH session (tag EMZoom).
 *
 * The system bokeh stays on its own lens at zoom 1.0 and the 35mm / 75mm framing is made with a centered crop region (1.5x for 35mm, 3.4x for 75mm), so the extension "thinks"
 * it is at 1.0x. persist.em.zoommode = ratio sends a zoom ratio instead; persist.em.zoom35 / persist.em.zoom75 change the factors. The blur amount is the extension strength
 * (0-100) chosen with a long press on the chip.
 */
public final class LensZoom {
    private static final String TAG = "EMZoom";
    private static float lastFactor;
    private static int lastStrength = -1;

    private LensZoom() {}

    public static void apply(CaptureRequest.Builder builder) {
        try {
            if (ExtType.type() != 2) {
                return;
            }
            int effect = LensChip.effect();
            float factor = effect == 2 ? read("persist.em.zoom75", 3.4f) : read("persist.em.zoom35", 1.5f);
            String mode = text("persist.em.zoommode", "crop");
            if ("ratio".equals(mode)) {
                builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, factor);
            } else {
                Rect base = LensLog.lastCrop != null ? LensLog.lastCrop : new Rect(0, 0, 4096, 3072);
                int w = Math.round(base.width() / factor);
                int h = Math.round(base.height() / factor);
                int cx = base.centerX();
                int cy = base.centerY();
                builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, 1.0f);
                builder.set(CaptureRequest.SCALER_CROP_REGION, new Rect(cx - w / 2, cy - h / 2, cx - w / 2 + w, cy - h / 2 + h));
            }
            int strength = LensChip.strength();
            builder.set(CaptureRequest.EXTENSION_STRENGTH, strength);
            if (factor != lastFactor || strength != lastStrength) {
                lastFactor = factor;
                lastStrength = strength;
                Log.i(TAG, "lens effect " + (effect == 2 ? "75mm" : "35mm") + " factor " + factor + " mode " + mode + " blur strength " + strength);
            }
        } catch (Throwable e) {
            Log.w(TAG, "framing not set", e);
        }
    }

    private static float read(String name, float fallback) {
        try {
            String v = text(name, "");
            return v.isEmpty() ? fallback : Float.parseFloat(v);
        } catch (Throwable e) {
            return fallback;
        }
    }

    private static String text(String name, String fallback) {
        try {
            String v = (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
            return v == null || v.isEmpty() ? fallback : v;
        } catch (Throwable e) {
            return fallback;
        }
    }
}
