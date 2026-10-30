package essentialmoments.stock;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

/**
 * Keeps the port's own style choice in step with the stock style carousel.
 *
 * The port renders a Legend photo with the style number stored in the preferences file "lmoment_v101" (key "style": 0 original, 1 M3, 2 M9, 3 M9+, 4 M10R, ...),
 * while the stock carousel only changes the legend component value ("M3" / "M10R"). This is called when a carousel item is selected, and also switches the live viewfinder look (PreviewTone) to the same style.
 */
public final class StyleSync {
    private static final String TAG = "EMStyle";

    private StyleSync() {}

    public static void apply(Object fragment, Object item) {
        try {
            String value = (String) item.getClass().getField("r").get(item);
            int style = "M3".equals(value) ? 1 : "M10R".equals(value) ? 4 : -1;
            Context context = (Context) fragment.getClass().getMethod("getContext").invoke(fragment);
            if (style < 0 || context == null) {
                Log.w(TAG, "style not synced: value=" + value + " context=" + context);
                return;
            }
            SharedPreferences prefs = context.getSharedPreferences("lmoment_v101", Context.MODE_PRIVATE);
            prefs.edit().putInt("style", style).commit();
            Class.forName("com.codex.lmport.PreviewTone").getMethod("select", int.class).invoke(null, style);
            Log.i(TAG, "style " + value + " -> " + style);
        } catch (Throwable e) {
            Log.w(TAG, "style sync failed", e);
        }
    }
}
