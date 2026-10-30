package essentialmoments.texture;

import android.graphics.Bitmap;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * Texture recovery for the M10R photo (tag EMTexture).
 *
 * The M10R render ends with an output denoise, which also removes fine texture. The full M9 pipeline of the port follows its denoise with the native step
 * NativeM9.restoreTexture(source, output); this runs the same step on the M10R result, with the photo before styling as the source. Only style 4 (M10R) is touched.
 * Turn it off with the system property persist.em.texture = 0 to compare.
 */
public final class TextureStep {
    private static final String TAG = "EMTexture";

    private TextureStep() {}

    public static void apply(Bitmap source, Bitmap styled, int style) {
        try {
            if (style != 4 || "0".equals(property("persist.em.texture", "1"))) {
                return;
            }
            if (source == null || styled == null || source.isRecycled() || styled.isRecycled() || !styled.isMutable()) {
                Log.w(TAG, "skipped: source=" + source + " styled=" + styled + " mutable=" + (styled != null && styled.isMutable()));
                return;
            }
            if (source.getWidth() != styled.getWidth() || source.getHeight() != styled.getHeight()) {
                Log.w(TAG, "skipped: size differs source=" + source.getWidth() + "x" + source.getHeight() + " styled=" + styled.getWidth() + "x" + styled.getHeight());
                return;
            }
            Method restore = Class.forName("com.codex.fullm9.NativeM9").getDeclaredMethod("restoreTexture", Bitmap.class, Bitmap.class);
            restore.setAccessible(true);
            long start = System.nanoTime();
            restore.invoke(null, source, styled);
            Log.i(TAG, "texture recovered " + styled.getWidth() + "x" + styled.getHeight() + " in " + (System.nanoTime() - start) / 1000000 + " ms");
        } catch (Throwable e) {
            Log.w(TAG, "texture recovery failed, photo kept as is", e);
        }
    }

    private static String property(String name, String fallback) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, fallback);
        } catch (Throwable e) {
            return fallback;
        }
    }
}
