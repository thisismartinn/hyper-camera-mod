package essentialmoments.stock;

import android.util.Log;

/**
 * Switch for the Leica-edition camera UI (tag EMTheme).
 *
 * The camera treats the phone as the Leica customized edition when the read-only property ro.theme_customize is "LCC" and the debug property
 * camera.debug.theme_customize.disabled is not true (Pe.b.Y()). That check decides about 125 places of the UI. disabled() is that debug flag: true when the stock property is true
 * or when persist.em.stdui is "1" (an app may not be allowed to read the camera.debug property, so this one is ours).
 */
public final class Theme {
    private static final String TAG = "EMTheme";

    private Theme() {}

    public static boolean disabled() {
        boolean stock = "true".equals(property("camera.debug.theme_customize.disabled")) || "1".equals(property("camera.debug.theme_customize.disabled"));
        boolean ours = "1".equals(property("persist.em.stdui"));
        Log.i(TAG, "stock flag=" + stock + " persist.em.stdui=" + ours + " ro.theme_customize=" + property("ro.theme_customize"));
        return stock || ours;
    }

    private static String property(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
        } catch (Throwable e) {
            return "";
        }
    }
}
