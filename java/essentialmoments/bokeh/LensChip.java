package essentialmoments.bokeh;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Lens effect switch for Legend mode (tag EMLens2): a small chip that turns the system depth-of-field (BOKEH camera extension) on or off.
 *
 * Always shown (Legend is the only mode left), on top of the stock views. The choice is saved in the preferences file "em_lens" (key "bokeh") and read by ExtType when a session opens;
 * a change relaunches the camera activity so the session is opened again with the other extension. This is the first version, before a stock-looking panel.
 */
public final class LensChip {
    private static final String TAG = "EMLens2";
    private static final String PREFS = "em_lens";
    private static final String KEY = "bokeh";
    private static final String VIEW_TAG = "em_lens_chip";

    private static int lastMode = -1;
    private static long lastRelaunch;

    private LensChip() {}

    /** True when the user turned the lens effect on. */
    public static boolean enabled(Context context) {
        try {
            return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false);
        } catch (Throwable e) {
            return false;
        }
    }

    public static void attach(final Activity activity) {
        try {
            if (activity == null) {
                return;
            }
            final ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
            if (decor.findViewWithTag(VIEW_TAG) != null) {
                return;
            }
            final TextView chip = new TextView(activity);
            chip.setTag(VIEW_TAG);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            int pad = dp(activity, 10);
            chip.setPadding(pad * 2, pad, pad * 2, pad);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0x99000000);
            bg.setCornerRadius(dp(activity, 20));
            chip.setBackground(bg);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
            lp.topMargin = dp(activity, 150);
            lp.rightMargin = dp(activity, 12);
            chip.setLayoutParams(lp);
            chip.setElevation(dp(activity, 60));
            decor.addView(chip);
            Log.i(TAG, "chip added to " + activity.getClass().getName());
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                    boolean on = !prefs.getBoolean(KEY, false);
                    prefs.edit().putBoolean(KEY, on).commit();
                    Log.i(TAG, "lens effect " + (on ? "on" : "off") + ", relaunching the camera");
                    Intent again = new Intent(activity.getIntent());
                    again.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
                    activity.finish();
                    activity.startActivity(again);
                }
            });
            final int startCount = ExtType.openCount();
            final Handler dumper = new Handler(Looper.getMainLooper());
            dumper.postDelayed(new Runnable() {
                @Override
                public void run() {
                    ViewDump.dump(activity, "4 s after start");
                }
            }, 4000);
            dumper.postDelayed(new Runnable() {
                @Override
                public void run() {
                    ViewDump.dump(activity, "12 s after start");
                }
            }, 12000);
            final Handler handler = new Handler(Looper.getMainLooper());
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    try {
                        // Legend is the only mode left in this build, so the chip is always shown; the mode is only logged
                        int mode = Class.forName("com.android.camera.module.Z").getField("a").getInt(null);
                        boolean wanted = ExtType.wanted();
                        chip.setText(wanted ? "Lens effect: On" : "Lens effect: Off");
                        if (ExtType.openedWith(wanted, startCount) && System.currentTimeMillis() - lastRelaunch > 5000) {
                            lastRelaunch = System.currentTimeMillis();
                            Log.i(TAG, "lens effect changed to " + wanted + ", relaunching the camera");
                            Intent again = new Intent(activity.getIntent());
                            again.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
                            activity.finish();
                            activity.startActivity(again);
                            return;
                        }
                        chip.bringToFront();
                        if (mode != lastMode) {
                            lastMode = mode;
                            Log.i(TAG, "mode=0x" + Integer.toHexString(mode) + " chip visible=" + (chip.getVisibility() == View.VISIBLE) + " size=" + chip.getWidth() + "x" + chip.getHeight());
                        }
                    } catch (Throwable e) {
                        Log.w(TAG, "chip update failed", e);
                    }
                    handler.postDelayed(this, 500);
                }
            });
        } catch (Throwable e) {
            Log.w(TAG, "chip not added", e);
        }
    }

    private static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
