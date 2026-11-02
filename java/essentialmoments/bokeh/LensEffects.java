package essentialmoments.bokeh;

import android.util.Log;

import java.lang.reflect.Field;
import java.util.HashMap;

/**
 * Stock Lens effects (35mm / 75mm) for Legend mode (tag EMLens3).
 *
 * The stock component ComponentRunningCvLens (class v2.z, preference "pref_portrait_cv_lens_") builds its list of options from camera capability data that this app does not
 * receive, so the list stays empty. list() gives it the options for Legend mode: "1000" none, "7" 35mm, "3" 75mm, with the zoom of each. selected() tells whether the saved
 * value is a lens effect, which ExtType turns into the BOKEH extension.
 */
public final class LensEffects {
    private static final String TAG = "EMLens3";
    private static final int LEGEND = 0x100;

    private LensEffects() {}

    /** Called at the start of the component's j(); returns the values for Legend mode, or null to let the stock code run. */
    public static String[] list(Object component) {
        try {
            logCaps(component);
            if (component == null || mode(component) != LEGEND) {
                return null;
            }
            Field zoom = component.getClass().getDeclaredField("c");
            zoom.setAccessible(true);
            @SuppressWarnings("unchecked")
            HashMap<String, Float> map = (HashMap<String, Float>) zoom.get(component);
            if (map != null) {
                map.put("7", 1.5f);
                map.put("3", 3.4f);
            }
            return new String[]{"1000", "7", "3"};
        } catch (Throwable e) {
            Log.w(TAG, "lens list not supplied", e);
            return null;
        }
    }

    private static long lastCapsLog;

    /** Diagnostic: whether the camera capability data (v2.l0 -> sh.a) reached the app, at most every 3 s. */
    private static void logCaps(Object component) {
        long now = System.currentTimeMillis();
        if (now - lastCapsLog < 3000) {
            return;
        }
        lastCapsLog = now;
        try {
            Object repository = Class.forName("g2.a").getMethod("j").invoke(null);
            Object caps = repository.getClass().getMethod("x", Class.class).invoke(repository, Class.forName("v2.l0"));
            Object data = null;
            if (caps != null) {
                Field a = caps.getClass().getDeclaredField("a");
                a.setAccessible(true);
                data = a.get(caps);
            }
            Log.i(TAG, "list() called, mode=0x" + Integer.toHexString(mode(component)) + " lens component v2.l0=" + (caps != null) + " capability data (sh.a)=" + (data != null));
        } catch (Throwable e) {
            Log.w(TAG, "capability probe failed: " + e);
        }
    }

    private static int lastStock = -2;

    /** The lens effect chosen in the stock panel: 0 none, 1 35mm, 2 75mm, or -1 when the stock UI is not in use or its value cannot be read. */
    public static int stockEffect() {
        try {
            if (!essentialmoments.stock.CapsFake.active()) {
                return -1;
            }
            Object value = component("v2.z");
            int effect = "7".equals(value) ? 1 : "3".equals(value) ? 2 : ("1000".equals(value) || "0".equals(value)) ? 0 : -1;
            if (effect != lastStock) {
                lastStock = effect;
                Log.i(TAG, "stock lens effect value " + value + " -> effect " + effect);
            }
            return effect;
        } catch (Throwable e) {
            return -1;
        }
    }

    private static int lastStockStrength = -2;

    /** Blur strength (1-100) from the stock aperture ruler (component v2.L, a value such as "2.8"), or -1 when it cannot be read. */
    public static int stockStrength() {
        try {
            if (!essentialmoments.stock.CapsFake.active() && !essentialmoments.stock.CapsFake.lighterPort()) {
                return -1;
            }
            Object value = component("v2.L");
            if (value == null) {
                return -1;
            }
            double f = Double.parseDouble(String.valueOf(value).trim());
            if (f <= 0) {
                return -1;
            }
            // inverse of LensChip.aperture(): f/0.95 is 100, f/16 is 1, logarithmic
            double s = 100 - 99 * Math.log(Math.max(0.95, Math.min(16.0, f)) / 0.95) / Math.log(16.0 / 0.95);
            int strength = (int) Math.round(Math.max(1, Math.min(100, s)));
            if (strength != lastStockStrength) {
                lastStockStrength = strength;
                Log.i(TAG, "stock aperture " + value + " -> blur strength " + strength);
            }
            return strength;
        } catch (Throwable e) {
            return -1;
        }
    }

    private static Object component(String className) throws Exception {
        Object repository = Class.forName("g2.a").getMethod("j").invoke(null);
        Object component = repository.getClass().getMethod("x", Class.class).invoke(repository, Class.forName(className));
        return component == null ? null : component.getClass().getMethod("getComponentValue", int.class).invoke(component, LEGEND);
    }

    /** True when the saved Legend lens effect is 35mm or 75mm. */
    public static boolean selected() {
        try {
            Object repository = Class.forName("g2.a").getMethod("j").invoke(null);
            Object component = repository.getClass().getMethod("x", Class.class).invoke(repository, Class.forName("v2.z"));
            Object value = component.getClass().getMethod("getComponentValue", int.class).invoke(component, LEGEND);
            return value != null && !"1000".equals(value) && !"0".equals(value);
        } catch (Throwable e) {
            return false;
        }
    }

    private static int mode(Object component) throws Exception {
        Class<?> c = component.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField("mCurrentMode");
                f.setAccessible(true);
                return f.getInt(component);
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            }
        }
        return -1;
    }
}
