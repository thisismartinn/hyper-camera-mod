package essentialmoments.stock;

import android.content.Context;
import android.util.Log;

/**
 * The Legend mode value written into the photo (tag EMTag): EXIF tag 0x88b0 "legendmode" and the "88b0" entry of the Xiaomi customize JSON.
 *
 * The port always writes 1, which the Gallery shows as M9. The stock camera sends the Legend session parameter as M9 = 1, M3 = 2, otherwise (M10R) 3, and the photo carries
 * the same value. The Gallery has no M10R yet, so M10R photos are written as M9 (1). The style comes from the port's saved style number (preferences "lmoment_v101", key "style": 1 M3, 4 M10R, otherwise M9).
 */
public final class LegendTag {
    private static final String TAG = "EMTag";

    private LegendTag() {}

    public static long value() {
        long value = 3;
        try {
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            if (app != null) {
                int style = ((Context) app).getSharedPreferences("lmoment_v101", Context.MODE_PRIVATE).getInt("style", 4);
                value = style == 1 ? 2 : 1;
                Log.i(TAG, "style " + style + " -> legendmode " + value);
            }
        } catch (Throwable e) {
            Log.w(TAG, "style unknown, legendmode 3", e);
        }
        return value;
    }

    /** The same value as an int, for the places that overwrite a legendmode byte that is already in the photo's EXIF. */
    public static int valueInt() {
        return (int) value();
    }

    public static String json(String template) {
        return template.replace("\"88b0\":\"1\"", "\"88b0\":\"" + value() + "\"");
    }
}
