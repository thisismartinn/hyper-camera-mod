package essentialmoments.bokeh;

import android.app.Activity;
import android.graphics.Rect;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Diagnostic only (tag EMView): lists the visible buttons, images and texts of the camera screen with their resource ids, descriptions and positions, to see which controls the
 * Legend UI actually shows (for example whether a 35/75mm button is present).
 */
public final class ViewDump {
    private static final String TAG = "EMView";
    private static final int LIMIT = 220;
    private static boolean everything;

    private ViewDump() {}

    public static void dump(Activity activity, String why) {
        try {
            Log.i(TAG, "---- view dump (" + why + ") ----");
            everything = why.startsWith("requested");
            int[] count = new int[1];
            walk(activity, activity.getWindow().getDecorView(), count);
            Log.i(TAG, "---- end, " + count[0] + " views listed ----");
        } catch (Throwable e) {
            Log.w(TAG, "dump failed", e);
        }
    }

    private static void walk(Activity activity, View view, int[] count) {
        if (view.getVisibility() != View.VISIBLE || count[0] >= (everything ? 500 : LIMIT)) {
            return;
        }
        boolean interesting = view instanceof TextView || view instanceof ImageView || view.isClickable() || view.getContentDescription() != null
                || (everything && view.getId() != View.NO_ID);
        if (interesting && view.getWidth() > 0 && view.getHeight() > 0) {
            Rect r = new Rect();
            view.getGlobalVisibleRect(r);
            String text = view instanceof TextView ? String.valueOf(((TextView) view).getText()) : "";
            Log.i(TAG, view.getClass().getSimpleName() + " id=" + name(activity, view.getId()) + " cd=" + view.getContentDescription() + " text=" + text
                    + " click=" + view.isClickable() + " at=" + r.flattenToString());
            count[0]++;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                walk(activity, group.getChildAt(i), count);
            }
        }
    }

    private static String name(Activity activity, int id) {
        if (id == View.NO_ID) {
            return "-";
        }
        try {
            return activity.getResources().getResourceEntryName(id);
        } catch (Throwable e) {
            return "0x" + Integer.toHexString(id);
        }
    }
}
