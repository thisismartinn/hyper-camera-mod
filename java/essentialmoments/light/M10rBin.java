package essentialmoments.light;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;

import essentialmoments.probe.ExtTest;

/**
 * Lean build (base = the lighter port): the M9 look of the port's own LegendaryPostProcessor.process runs the style models and then
 * applyWarmOriginalFilter with a filter-parameter file. This swaps that file for the M10R one (assets/legend18), so the M9 style
 * gets the M10R look. persist.em.m10r=0 keeps the original M9 file. Any failure keeps the original path.
 */
public final class M10rBin {
    private static final String TAG = "EMLight";
    private static final String ASSET = "legend18/leica_filter_param_m10r_snapshot.bin";
    private static boolean logged;

    private M10rBin() {
    }

    /** Called with the M9 filter-parameter path; returns the path to use for the warm original filter. */
    public static String path(String m9Path) {
        try {
            if ("0".equals(ExtTest.text("persist.em.m10r", "1").trim())) {
                log("persist.em.m10r=0, M9 filter parameters: " + m9Path);
                return m9Path;
            }
            Context context = context();
            if (context == null) {
                return m9Path;
            }
            File out = new File(context.getFilesDir(), "leica_filter_param_m10r_snapshot.bin");
            if (!out.exists() || out.length() == 0) {
                InputStream in = context.getAssets().open(ASSET);
                FileOutputStream os = new FileOutputStream(out);
                try {
                    byte[] buffer = new byte[65536];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        os.write(buffer, 0, n);
                    }
                } finally {
                    os.close();
                    in.close();
                }
            }
            Log.i(TAG, "M9 style uses the M10R filter parameters " + out + " (" + out.length() + " bytes) instead of " + m9Path);
            return out.getAbsolutePath();
        } catch (Throwable e) {
            Log.w(TAG, "M10R filter parameters unavailable, M9 parameters stay", e);
            return m9Path;
        }
    }

    // ---- the numbers of the M9 warm original filter for the M10R look (applyWarmOriginalFilter: lux, cct, ..., denoise, density, warmth) ----
    // M10R is a CMOS look with automatic white balance: the scene colour temperature is not fed to the M9 warm filter (persist.em.m10r.cct, default 5500 as in the original M10R recipe;
    // "auto" keeps the measured one), and the filter is a little softer (persist.em.m10r.soft added to the denoise strength, default 0.15). persist.em.m10r.warmth and
    // persist.em.m10r.density replace the M9 constants (0.3 / -0.95); persist.em.m10r.lux replaces the measured lux. persist.em.m10r=0 leaves every number as the port has it.

    private static boolean active() {
        return !"0".equals(ExtTest.text("persist.em.m10r", "1").trim());
    }

    private static float number(String name, float fallback) {
        try {
            String v = ExtTest.text(name, "").trim();
            return v.isEmpty() ? fallback : Float.parseFloat(v);
        } catch (Throwable e) {
            return fallback;
        }
    }

    public static float lux(float measured) {
        lux = measured;
        return active() ? number("persist.em.m10r.lux", measured) : measured;
    }

    public static float cct(float measured) {
        cct = measured;
        cctUsed = measured;
        if (!active()) {
            return measured;
        }
        String v = ExtTest.text("persist.em.m10r.cct", "5500").trim();
        if (!"auto".equals(v)) {
            cctUsed = number("persist.em.m10r.cct", 5500f);
        }
        return cctUsed;
    }

    public static float denoise(float strength) {
        denoise = strength;
        if (!active()) {
            return strength;
        }
        float out = Math.max(0f, Math.min(1f, strength + number("persist.em.m10r.soft", 0.15f)));
        return out;
    }

    public static float density(float value) {
        density = value;
        return active() ? number("persist.em.m10r.density", value) : value;
    }

    public static float warmth(float value) {
        if (active()) {
            float out = number("persist.em.m10r.warmth", value);
            Log.i(TAG, "M10R filter numbers: lux " + lux + " -> " + number("persist.em.m10r.lux", lux) + ", cct " + cct + " -> " + cctUsed
                    + ", denoise " + denoise + " + soft, density " + density + ", warmth " + value + " -> " + out);
            return out;
        }
        return value;
    }

    private static float lux, cct, cctUsed, denoise, density;

    private static Context context() throws Exception {
        Class<?> thread = Class.forName("android.app.ActivityThread");
        Method current = thread.getMethod("currentApplication");
        Application app = (Application) current.invoke(null);
        return app;
    }

    private static void log(String text) {
        if (!logged) {
            logged = true;
            Log.i(TAG, text);
        }
    }
}
