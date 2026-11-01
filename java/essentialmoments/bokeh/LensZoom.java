package essentialmoments.bokeh;

import android.graphics.Rect;
import android.hardware.camera2.CaptureRequest;
import android.util.Log;

import essentialmoments.probe.LensLog;

/**
 * Framing and blur of the lens effects in a BOKEH session (tag EMZoom).
 *
 * The system bokeh ignores zoom and crop requests and stays at 1.0x, so the 35mm / 75mm framing (1.5x / 3.4x) is made by the preview stage and by Crop35 on the photo; here
 * only the blur strength is sent. persist.em.zoommode = crop or ratio still sends a crop region or zoom ratio; persist.em.zoom35 / persist.em.zoom75 change the factors. The blur amount is the extension strength
 * (0-100) chosen with a long press on the chip.
 */
public final class LensZoom {
    private static final String TAG = "EMZoom";
    private static float lastFactor;
    private static int lastStrength = -1;

    private static java.lang.ref.WeakReference<Object> session;
    private static long lastRefresh;

    private LensZoom() {}

    /** Called by the session when the app starts its repeating request: keeps the session so a new blur strength can be applied at once. */
    public static void remember(Object extensionSession) {
        session = new java.lang.ref.WeakReference<>(extensionSession);
    }

    /** Sends the current repeating request again, so request() applies the blur strength chosen on the slider without reopening the camera. */
    public static void refresh() {
        try {
            long now = System.currentTimeMillis();
            if (now - lastRefresh < 120) {
                return;
            }
            lastRefresh = now;
            Object s = session == null ? null : session.get();
            if (s == null) {
                return;
            }
            java.lang.reflect.Field request = s.getClass().getDeclaredField("repeating");
            java.lang.reflect.Field executor = s.getClass().getDeclaredField("repeatingExecutor");
            java.lang.reflect.Field callback = s.getClass().getDeclaredField("repeatingCallback");
            request.setAccessible(true);
            executor.setAccessible(true);
            callback.setAccessible(true);
            Object r = request.get(s);
            if (r == null) {
                return;
            }
            s.getClass().getMethod("setSingleRepeatingRequest", android.hardware.camera2.CaptureRequest.class, java.util.concurrent.Executor.class,
                    android.hardware.camera2.CameraCaptureSession.CaptureCallback.class).invoke(s, r, executor.get(s), callback.get(s));
        } catch (Throwable e) {
            Log.w(TAG, "blur not refreshed", e);
        }
    }

    /** Framing factor of the current lens effect: 1.0 when no effect or no BOKEH session, else 1.5 (35mm) / 3.4 (75mm). */
    public static float factor() {
        try {
            if (ExtType.type() != 2) {
                return 1.0f;
            }
            int effect = LensChip.effect();
            if (effect == 0) {
                return 1.0f;
            }
            return effect == 2 ? read("persist.em.zoom75", 3.4f) : read("persist.em.zoom35", 1.5f);
        } catch (Throwable e) {
            return 1.0f;
        }
    }

    /** Test switch persist.em.test = 1: sends persist.em.testzoom (default 3.4) as zoom ratio and persist.em.teststrength (default 100) to a session of any extension type. */
    private static void test(CaptureRequest.Builder builder) {
        float zoom = read("persist.em.testzoom", 3.4f);
        int strength = (int) read("persist.em.teststrength", 100f);
        builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
        builder.set(CaptureRequest.EXTENSION_STRENGTH, strength);
        if (zoom != lastFactor || strength != lastStrength) {
            lastFactor = zoom;
            lastStrength = strength;
            Log.i(TAG, "test: extension type " + ExtType.type() + " zoom " + zoom + " strength " + strength);
        }
    }

    public static void apply(CaptureRequest.Builder builder) {
        try {
            if ("1".equals(text("persist.em.test", "0"))) {
                test(builder);
                return;
            }
            if (ExtType.type() == 0 && LensChip.effect() == 2 && !"1".equals(text("persist.em.bokeh75", "0"))) {
                float tele = read("persist.em.zoom75", 3.4f);
                builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, tele);
                if (tele != lastFactor) {
                    lastFactor = tele;
                    Log.i(TAG, "75mm lens effect: tele zoom ratio " + tele + " in the AUTOMATIC session");
                }
                return;
            }
            if (ExtType.type() != 2) {
                return;
            }
            int effect = LensChip.effect();
            float factor = effect == 2 ? read("persist.em.zoom75", 3.4f) : read("persist.em.zoom35", 1.5f);
            String mode = text("persist.em.zoommode", "none");
            if ("none".equals(mode)) {
                // the extension ignores zoom and crop: the framing is made by the preview stage and the photo crop
            } else if ("ratio".equals(mode)) {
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
