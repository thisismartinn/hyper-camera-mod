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
            SharedPreferences prefs = ((Context) app).getSharedPreferences("lmoment_v101", Context.MODE_PRIVATE);
            int before = prefs.getInt("style", -1);
            if (before != style) {
                prefs.edit().putInt("style", style).commit();
            }
            Class.forName("com.codex.lmport.PreviewTone").getMethod("select", int.class).invoke(null, style);
            Log.i(TAG, "start: carousel shows " + value + " -> style " + style + " (was " + before + ")");
        } catch (Throwable e) {
            Log.w(TAG, "style sync at start failed", e);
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
            SharedPreferences prefs = context.getSharedPreferences("lmoment_v101", Context.MODE_PRIVATE);
            prefs.edit().putInt("style", style).commit();
            Class.forName("com.codex.lmport.PreviewTone").getMethod("select", int.class).invoke(null, style);
            Log.i(TAG, "style " + value + " -> " + style);
        } catch (Throwable e) {
            Log.w(TAG, "style sync failed", e);
        }
    }
}
