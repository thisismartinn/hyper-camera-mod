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

    /**
     * At start: makes the port's saved style follow the style the stock carousel shows. The carousel keeps its own value ("M3" / "M10R", default "M10R") while the port
     * kept a style number from earlier use (often 2 = M9), so a photo could be processed as M9 while the UI said M10R.
     */
    public static void syncFromComponent() {
        try {
            Object repository = Class.forName("g2.a").getMethod("a").invoke(null);
            Object component = repository.getClass().getMethod("x", Class.class).invoke(repository, Class.forName("r2.C"));
            Object value = component.getClass().getMethod("getComponentValue", int.class).invoke(component, 0x100);
            int style = "M3".equals(value) ? 1 : "M10R".equals(value) ? 4 : -1;
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            if (style < 0 || app == null) {
                Log.w(TAG, "style not synced at start: value=" + value);
                return;
            }
            publish((Context) app, style);
            Log.i(TAG, "start: carousel shows " + value + " -> style " + style);
        } catch (Throwable e) {
            Log.w(TAG, "style sync at start failed", e);
        }
    }

    /**
     * Stores the style (1 M3, 4 M10R) where the rest of the build reads it: the preferences "lmoment_v101" (Gallery container, legendmode tag), PreviewStyle (live look), the compat
     * port's PreviewTone when it exists, and in the lighter port the port's own mode flag (LegendaryPostProcessor.setMode: M3, or M9 for the M10R look).
     */
    static void publish(Context context, int style) {
        context.getSharedPreferences("lmoment_v101", Context.MODE_PRIVATE).edit().putInt("style", style).commit();
        PreviewStyle.selected = style;
        try {
            Class.forName("com.codex.lmport.PreviewTone").getMethod("select", int.class).invoke(null, style);
        } catch (Throwable compatOnly) {
            try {
                Class.forName("com.codex.leicaapp.LegendaryPostProcessor").getMethod("setMode", String.class).invoke(null, style == 1 ? "M3" : "M9");
            } catch (Throwable e) {
                Log.w(TAG, "port mode not set", e);
            }
        }
    }

    public static void apply(Object fragment, Object item) {
        try {
            String value = (String) item.getClass().getField("r").get(item);
            int style = "M3".equals(value) ? 1 : "M10R".equals(value) ? 4 : -1;
            Context context = (Context) fragment.getClass().getMethod("getContext").invoke(fragment);
            if (style < 0 || context == null) {
                Log.w(TAG, "style not synced: value=" + value + " context=" + context);
                return;
            }
            publish(context, style);
            Log.i(TAG, "style " + value + " -> " + style);
        } catch (Throwable e) {
            Log.w(TAG, "style sync failed", e);
        }
    }
}
