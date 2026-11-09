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
import android.widget.LinearLayout;
import android.widget.SeekBar;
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
    private static int lastStrength = -1;
    private static long lastRelaunch;

    private static String lastDumpRequest = "";

    private LensChip() {}

    /** 0 off, 1 35mm, 2 75mm. */
    public static int effect() {
        try {
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            return app == null ? 0 : effect((Context) app);
        } catch (Throwable e) {
            return 0;
        }
    }

    private static int effect(Context context) {
        int stock = LensEffects.stockEffect();
        if (stock >= 0) {
            return stock;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.contains("effect")) {
            return prefs.getInt("effect", 0);
        }
        return prefs.getBoolean(KEY, false) ? 1 : 0;
    }

    /** True when the user turned a lens effect on. */
    public static boolean enabled(Context context) {
        try {
            return effect(context) > 0;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Blur amount (extension strength 0-100), default 50. */
    public static int strength() {
        int stock = LensEffects.stockStrength();
        if (stock > 0) {
            return stock;
        }
        try {
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            return app == null ? 50 : ((Context) app).getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("strength", 50);
        } catch (Throwable e) {
            return 50;
        }
    }

    /** Aperture shown for a blur strength (1-100): 100 is f/0.95, 1 is f/16, on a logarithmic scale. */
    static String aperture(int strength) {
        double f = 0.95 * Math.pow(16.0 / 0.95, (100 - Math.max(1, Math.min(100, strength))) / 99.0);
        return f < 10 ? String.format(java.util.Locale.US, "f/%.1f", f) : String.format(java.util.Locale.US, "f/%d", Math.round(f));
    }

    private static String label(int effect) {
        return effect == 2 ? "Lens effect: 75mm" : effect == 1 ? "Lens effect: 35mm" : "Lens effect: Off";
    }

    public static void attach(final Activity activity) {
        essentialmoments.stock.StyleSync.syncFromComponent();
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
                    int next = (effect(activity) + 1) % 3;
                    activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("effect", next).commit();
                    Log.i(TAG, "lens effect " + label(next) + ", relaunching the camera");
                    Intent again = new Intent(activity.getIntent());
                    again.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
                    activity.finish();
                    activity.startActivity(again);
                }
            });
            final int startCount = ExtType.openCount();
            // blur slider (extension strength 1-100, shown as an aperture from f/16 to f/0.95), only while a lens effect is on
            final LinearLayout blur = new LinearLayout(activity);
            blur.setOrientation(LinearLayout.HORIZONTAL);
            blur.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable blurBg = new GradientDrawable();
            blurBg.setColor(0x99000000);
            blurBg.setCornerRadius(dp(activity, 22));
            blur.setBackground(blurBg);
            blur.setPadding(dp(activity, 16), dp(activity, 6), dp(activity, 16), dp(activity, 6));
            final TextView blurLabel = new TextView(activity);
            blurLabel.setTextColor(Color.WHITE);
            blurLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            blurLabel.setMinWidth(dp(activity, 70));
            final SeekBar bar = new SeekBar(activity);
            bar.setMax(99);
            bar.setProgress(strength() - 1);
            blurLabel.setText(aperture(strength()));
            blur.addView(blurLabel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            blur.addView(bar, new LinearLayout.LayoutParams(dp(activity, 230), ViewGroup.LayoutParams.WRAP_CONTENT));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            blp.bottomMargin = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.32f);
            blur.setLayoutParams(blp);
            blur.setElevation(dp(activity, 60));
            blur.setVisibility(View.GONE);
            decor.addView(blur);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    int value = progress + 1;
                    blurLabel.setText(aperture(value));
                    if (fromUser) {
                        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("strength", value).apply();
                        LensZoom.refresh();
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("strength", seekBar.getProgress() + 1).commit();
                    LensZoom.refresh();
                }
            });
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
                        chip.setText(label(effect(activity)));
                        boolean stockUi = essentialmoments.stock.CapsFake.active();
                        StockLensLog.log();
                        // diagnostic: setprop persist.em.viewdump <anything new> lists every visible view with an id (tag EMView), to see which views the open lens panel has
                        String dumpRequest = essentialmoments.probe.ExtTest.text("persist.em.viewdump", "");
                        if (!dumpRequest.isEmpty() && !dumpRequest.equals(lastDumpRequest)) {
                            lastDumpRequest = dumpRequest;
                            ViewDump.dump(activity, "requested " + dumpRequest);
                        }
                        if ((ExtType.openedWith(wanted, startCount) || ExtType.effectChanged(effect(activity), startCount)) && System.currentTimeMillis() - lastRelaunch > 5000) {
                            lastRelaunch = System.currentTimeMillis();
                            Log.i(TAG, "lens effect changed to " + wanted + ", relaunching the camera");
                            Intent again = new Intent(activity.getIntent());
                            again.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
                            activity.finish();
                            activity.startActivity(again);
                            return;
                        }
                        // the stock Lens effects UI replaces the chip and the slider; the ruler's aperture is the blur
                        chip.setVisibility(stockUi ? View.GONE : View.VISIBLE);
                        chip.bringToFront();
                        blur.setVisibility(stockUi || effect(activity) == 0 ? View.GONE : View.VISIBLE);
                        blur.bringToFront();
                        if (stockUi) {
                            int s = strength();
                            if (s != lastStrength) {
                                lastStrength = s;
                                LensZoom.refresh();
                            }
                        }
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
