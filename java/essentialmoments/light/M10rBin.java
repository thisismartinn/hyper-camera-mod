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
