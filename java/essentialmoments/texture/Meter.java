package essentialmoments.texture;

import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Real lux and colour temperature for the M10R style models (tag EMMeter).
 *
 * The M10R render hands the style models fixed lighting values (lux 200, cct 5500). The full M9 pipeline measures them for every shot; its own FullM9Engine.settings(jpeg, shot) estimates
 * lux from the photo's EXIF exposure and takes the colour temperature from the capture result. Patch 88 asks this class for both values; when nothing could be measured, or the property
 * persist.em.m10rmeter is 0, the old constants are used.
 */
public final class Meter {
    private static final String TAG = "EMMeter";
    private static volatile Object shot;
    private static byte[] lastJpeg;
    private static Object lastSettings;

    private Meter() {}

    /** The shot object of the render in progress (the capture result is read from it). */
    public static void remember(Object s) {
        shot = s;
    }

    public static int lux(byte[] jpeg) {
        return value(jpeg, true);
    }

    public static int cct(byte[] jpeg) {
        return value(jpeg, false);
    }

    private static synchronized int value(byte[] jpeg, boolean lux) {
        int fallback = lux ? 200 : 5500;
        try {
            if ("0".equals(property("persist.em.m10rmeter", "1")) || jpeg == null) {
                return fallback;
            }
            if (jpeg != lastJpeg || lastSettings == null) {
                Method m = Class.forName("com.codex.fullm9.FullM9Engine").getDeclaredMethod("settings", byte[].class, Object.class);
                m.setAccessible(true);
                lastSettings = m.invoke(null, jpeg, shot);
                lastJpeg = jpeg;
                Log.i(TAG, "settings lux=" + field(lastSettings, "lux") + " cct=" + field(lastSettings, "cct") + " provenance=" + field(lastSettings, "provenance"));
            }
            String provenance = String.valueOf(field(lastSettings, "provenance"));
            boolean measured = lux ? (provenance.contains("EXIF") || provenance.contains("lux")) : provenance.contains("CCT");
            if (!measured) {
                return fallback;
            }
            int v = ((Integer) field(lastSettings, lux ? "lux" : "cct")).intValue();
            int min = lux ? 1 : 1500;
            int max = lux ? 999 : 20000;
            int out = Math.max(min, Math.min(max, v));
            Log.i(TAG, (lux ? "lux " : "cct ") + out + " (was " + fallback + ")");
            return out;
        } catch (Throwable e) {
            Log.w(TAG, "not measured, fixed " + (lux ? "lux" : "cct") + " " + fallback, e);
            return fallback;
        }
    }

    private static Object field(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    private static String property(String name, String fallback) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, fallback);
        } catch (Throwable e) {
            return fallback;
        }
    }
}
