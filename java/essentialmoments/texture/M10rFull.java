package essentialmoments.texture;

import android.content.Context;
import android.util.Log;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Optional full M9 processing for M10R photos (tag EMFull), switch persist.em.m10rfull = 1 (default off, nothing changes).
 *
 * The M10R render normally goes through LegacyQuality, which runs the distilled style models of the port. The full M9 chain (FullM9Engine.render: input noise reduction, the M9 style
 * and colour-fix ONNX graphs, M9 lookup table and vignette, texture recovery, HDR and JPEG encoding) is what the M9 style used; it takes the JPEG of the shot directly and ignores the style
 * array, so M10R can use it as it is. Patch 90 asks enabled(style) at the start of MomentBridge.render and hands the call to render() here; when the full chain throws or returns nothing
 * the M10R style models run instead, so a photo is never lost.
 */
public final class M10rFull {
    private static final String TAG = "EMFull";

    private M10rFull() {}

    /** True for the M10R style (4) when the switch is on. */
    public static boolean enabled(int style) {
        if (style != 4) {
            return false;
        }
        boolean on = "1".equals(property("persist.em.m10rfull"));
        if (on) {
            Log.i(TAG, "M10R render goes through the full M9 chain (persist.em.m10rfull=1)");
        }
        return on;
    }

    public static byte[] render(Context context, byte[] jpeg, Object shot, int[] choice) throws Exception {
        long start = System.nanoTime();
        try {
            Method full = Class.forName("com.codex.fullm9.FullM9Engine").getMethod("render", Context.class, byte[].class, Object.class, int[].class);
            byte[] out = (byte[]) full.invoke(null, context, jpeg, shot, choice);
            if (out != null && out.length > 0) {
                Log.i(TAG, "full M9 chain done in " + (System.nanoTime() - start) / 1000000 + " ms, " + jpeg.length + " -> " + out.length + " bytes");
                return out;
            }
            Log.w(TAG, "full M9 chain returned nothing, using the M10R style models");
        } catch (InvocationTargetException e) {
            Log.w(TAG, "full M9 chain failed after " + (System.nanoTime() - start) / 1000000 + " ms, using the M10R style models", e.getCause());
        } catch (Throwable e) {
            Log.w(TAG, "full M9 chain unavailable, using the M10R style models", e);
        }
        try {
            Method legacy = Class.forName("com.codex.fullm9.LegacyQuality").getMethod("render", Context.class, byte[].class, Object.class, int[].class);
            return (byte[]) legacy.invoke(null, context, jpeg, shot, choice);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw e;
        }
    }

    private static String property(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
        } catch (Throwable e) {
            return "";
        }
    }
}
