package essentialmoments.bokeh;

import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraExtensionCharacteristics;
import android.util.Log;
import android.util.Size;

import java.util.List;

/**
 * Test switch for the system camera extension used by the Legend session (tag EMBokeh).
 *
 * The port always opens extension type 0 (AUTOMATIC). With the lens effect chip on (LensChip) or the system property "persist.em.bokeh" set to "1" the session is opened as extension type 2 (BOKEH) when the
 * camera supports it, to find out whether the system's own depth-of-field processing works for a third-party app. The supported sizes of that extension are logged.
 */
public final class ExtType {
    private static final String TAG = "EMBokeh";
    private static final int AUTOMATIC = 0;
    private static final int BOKEH = 2;

    private static CameraExtensionCharacteristics lastCharacteristics;
    private static int lastType;
    private static int lastSensorOrientation;
    private static boolean lastWanted;
    private static boolean opened;

    private static int openCount;
    private static int lastEffect;

    /** True when the lens effect (0 off, 1 35mm, 2 75mm) differs from the one the last session was opened with. */
    public static boolean effectChanged(int now, int sinceCount) {
        return opened && openCount > sinceCount && lastEffect != now;
    }

    /** Number of extension sessions opened so far in this process. */
    public static int openCount() {
        return openCount;
    }

    /**
     * True when the lens effect was asked for differently than when the last session was opened. Only meaningful once a session was opened after the caller started
     * watching (sinceCount = openCount() at that time); before that the value belongs to the previous activity.
     */
    public static boolean openedWith(boolean now, int sinceCount) {
        return opened && openCount > sinceCount && lastWanted != now;
    }

    private ExtType() {}

    /** The characteristics and type of the extension session being opened, and the sensor orientation of its camera, for the preview stage. */
    public static CameraExtensionCharacteristics characteristics() {
        return lastCharacteristics;
    }

    public static int type() {
        return lastType;
    }

    public static int sensorOrientation() {
        return lastSensorOrientation;
    }

    /** Diagnostic: the vendor camera characteristics that mention legend / bokeh and whether the Legend capability record can be read by this app. */
    private static void probeVendorKeys(CameraCharacteristics camera) {
        try {
            if (camera == null) {
                return;
            }
            int total = 0;
            StringBuilder found = new StringBuilder();
            for (CameraCharacteristics.Key<?> key : camera.getKeys()) {
                total++;
                String name = key.getName();
                String lower = name.toLowerCase();
                if (lower.contains("legend") || lower.contains("bokeh") || lower.contains("capsinfo")) {
                    Object value = null;
                    try {
                        value = camera.get(key);
                    } catch (Throwable ignored) {
                        // not readable by this app
                    }
                    String shown = value == null ? "null" : value instanceof byte[] ? "byte[" + ((byte[]) value).length + "]" : String.valueOf(value);
                    found.append("\n    ").append(name).append(" = ").append(shown);
                }
            }
            Log.i(TAG, "vendor keys: " + total + " characteristics keys; legend/bokeh related:" + (found.length() == 0 ? " none" : found.toString()));
        } catch (Throwable e) {
            Log.w(TAG, "vendor key probe failed", e);
        }
    }

    public static int pick(CameraExtensionCharacteristics characteristics, CameraCharacteristics camera) {
        probeVendorKeys(camera);
        lastWanted = wanted();
        lastEffect = LensChip.effect();
        opened = true;
        openCount++;
        int type = choose(characteristics);
        lastCharacteristics = characteristics;
        lastType = type;
        Integer orientation = camera == null ? null : camera.get(CameraCharacteristics.SENSOR_ORIENTATION);
        lastSensorOrientation = orientation == null ? 90 : orientation;
        return type;
    }

    private static int choose(CameraExtensionCharacteristics characteristics) {
        try {
            String flag = property("persist.em.bokeh");
            if (!"1".equals(flag) && wanted()) {
                flag = "1";
            }
            List<Integer> supported = characteristics.getSupportedExtensions();
            Log.i(TAG, "persist.em.bokeh=" + flag + " supported extensions=" + supported);
            if (wanted() && LensChip.effect() == 2 && supported.contains(AUTOMATIC) && !"1".equals(property("persist.em.bokeh75"))) {
                Log.i(TAG, "75mm lens effect: AUTOMATIC session at the tele zoom (real tele lens, no system blur); persist.em.bokeh75=1 brings back BOKEH");
                return AUTOMATIC;
            }
            String forced = property("persist.em.exttype");
            if (!"0".equals(forced) && !forced.isEmpty()) {
                try {
                    int want = Integer.parseInt(forced.trim());
                    if (supported.contains(want)) {
                        Log.i(TAG, "persist.em.exttype=" + want + ": extension type forced");
                        return want;
                    }
                    Log.w(TAG, "persist.em.exttype=" + want + " is not supported here");
                } catch (NumberFormatException e) {
                    Log.w(TAG, "persist.em.exttype is not a number: " + forced);
                }
            }
            if (!"1".equals(flag) || !supported.contains(BOKEH)) {
                return AUTOMATIC;
            }
            List<Size> preview = characteristics.getExtensionSupportedSizes(BOKEH, SurfaceTexture.class);
            List<Size> jpeg = characteristics.getExtensionSupportedSizes(BOKEH, ImageFormat.JPEG);
            Log.i(TAG, "BOKEH preview sizes=" + preview + " jpeg sizes=" + jpeg);
            Log.i(TAG, "BOKEH request keys=" + characteristics.getAvailableCaptureRequestKeys(BOKEH));
            return BOKEH;
        } catch (Throwable e) {
            Log.w(TAG, "extension type probe failed", e);
            return AUTOMATIC;
        }
    }

    /** True when the chip or the stock Lens effects panel asks for the lens effect. */
    public static boolean wanted() {
        return chipEnabled() || LensEffects.selected();
    }

    private static boolean chipEnabled() {
        try {
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            return app != null && LensChip.enabled((android.content.Context) app);
        } catch (Throwable e) {
            return false;
        }
    }

    private static String property(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "0");
        } catch (Throwable e) {
            Log.w(TAG, "property " + name + " unreadable", e);
            return "0";
        }
    }
}
