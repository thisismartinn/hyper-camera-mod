package essentialmoments.light;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Settings > Photo row "M10R look": the preference click opens LookActivity. */
public final class LookEntry {
    public static final String KEY = "pref_em_m10r_look";

    private LookEntry() {
    }

    /** Returns true when the key is ours and the screen was started. */
    public static boolean open(Context context, String key) {
        try {
            if (!KEY.equals(key) || context == null) {
                return false;
            }
            Intent intent = new Intent();
            intent.setClassName(context.getPackageName(), "essentialmoments.light.LookActivity");
            context.startActivity(intent);
            return true;
        } catch (Throwable e) {
            Log.w("EMLight", "look screen not opened", e);
            return false;
        }
    }
}
