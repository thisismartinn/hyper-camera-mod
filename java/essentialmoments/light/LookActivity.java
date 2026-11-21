package essentialmoments.light;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import essentialmoments.probe.ExtTest;

/**
 * "M10R look": sliders for the tuning of the M9 / M10R styles (see M10rBin). Values are saved to LookSettings when a slider is released; only values that differ from the default are stored.
 * persist.em.m10r.* system properties still win over these, and the screen lists the ones that are set.
 */
public final class LookActivity extends Activity {
    private static final class Spec {
        final String key, title, hint, unit;
        final float min, max, step, def;
        Spec(String key, String title, String hint, float min, float max, float step, float def, String unit) {
            this.key = key; this.title = title; this.hint = hint; this.min = min; this.max = max; this.step = step; this.def = def; this.unit = unit;
        }
        int steps() { return Math.round((max - min) / step); }
        float at(int p) { return min + p * step; }
        int progress(float v) { return Math.max(0, Math.min(steps(), Math.round((v - min) / step))); }
    }

    private final Spec[] specs = {
        new Spec("detail", "Detail softening", "Takes fine detail out after the style. 0 = off, higher = less sharp.", 0f, 1f, 0.05f, 0.3f, ""),
        new Spec("dradius", "Detail size", "Size of the detail that is softened: 1 = fine (about 2 px), 3 = coarse.", 1f, 3f, 1f, 1f, ""),
        new Spec("soft", "Softness", "Adds to the filter's own denoise strength.", 0f, 0.6f, 0.05f, 0.15f, ""),
        new Spec("awb", "White balance", "Share of the camera's own white balance restored after the style. 0 = off, 1 = exact.", 0f, 1f, 0.05f, 0.8f, ""),
        new Spec("saturation", "Colour saturation", "Below 1 = muted colours, above 1 = more colour.", 0.5f, 1.3f, 0.05f, 1f, ""),
        new Spec("grain", "Grain", "Fine film grain, stronger in the shadows. 0 = off.", 0f, 1f, 0.05f, 0.3f, ""),
        new Spec("vignette", "Vignette", "Darkens the corners. 0 = off, 1 = corners about 40 % darker.", 0f, 1f, 0.05f, 0.3f, ""),
        new Spec("cct", "Colour temperature", "Fixed colour temperature fed to the filter.", 3000f, 8000f, 100f, 5500f, " K"),
        new Spec("warmth", "Warmth", "Warmth of the filter (port value 0.3).", 0f, 1f, 0.05f, 0.3f, ""),
        new Spec("density", "Density", "Tone density of the filter (port value -0.95). More negative = denser.", -2f, 0f, 0.05f, -0.95f, ""),
        new Spec("lux", "Light level", "Light level fed to the filter (port value 200).", 20f, 600f, 5f, 200f, ""),
        new Spec("blur", "Blur strength", "Background blur of the 75mm lens effect. 0 = off, 1 = normal, higher = stronger.", 0f, 2f, 0.05f, 1f, ""),
        new Spec("blurap", "Fixed aperture", "f-number used for the blur. 0 = follow the camera's aperture ruler. Lower = more blur.", 0f, 8f, 0.5f, 0f, ""),
        new Spec("bluredge", "Subject edge", "How tightly the sharp area hugs the person. Low = soft edge (halo risk), high = tight edge (may cut thin hair).", 0f, 1f, 0.05f, 0.6f, ""),
        new Spec("blurramp", "Build-up near subject", "0 = the whole background is equally blurred. Higher = the blur grows with the distance from the person.", 0f, 1f, 0.05f, 0f, ""),
    };

    private final Map<String, String> values = new HashMap<String, String>();
    private final List<Runnable> refreshers = new ArrayList<Runnable>();
    private boolean building;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("M10R look");
        values.putAll(LookSettings.readAll(this));
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);
        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        setContentView(scroll);

        building = true;
        TextView head = new TextView(this);
        head.setText("M10R look");
        head.setTextSize(26f);
        head.setPadding(0, dp(8), 0, dp(4));
        root.addView(head);
        root.addView(note("Tuning of the M9 and M10R styles. Changes apply to the next photo."));

        Switch master = new Switch(this);
        master.setText("Use the M10R look (off = original M9 numbers and file)");
        master.setChecked(!"0".equals(values.get("enabled")));
        master.setPadding(0, dp(16), 0, dp(8));
        master.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean on) {
                if (!building) {
                    if (on) { values.remove("enabled"); } else { values.put("enabled", "0"); }
                    save();
                }
            }
        });
        root.addView(master);

        final Switch lut = new Switch(this);
        lut.setText("Extra LUT pass before the style (as in the Leica A port)");
        lut.setChecked("1".equals(values.get("lut1")));
        lut.setPadding(0, dp(8), 0, dp(8));
        lut.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean on) {
                if (!building) {
                    if (on) { values.put("lut1", "1"); } else { values.remove("lut1"); }
                    save();
                }
            }
        });
        root.addView(lut);
        refreshers.add(new Runnable() {
            @Override
            public void run() {
                lut.setChecked(false);
            }
        });

        for (Spec s : specs) {
            if (s.key.equals("blur")) {
                root.addView(note("75mm lens effect: background blur around people"));
            }
            addSlider(root, s);
        }

        Button reset = new Button(this);
        reset.setText("Reset to defaults");
        reset.setAllCaps(false);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                values.clear();
                save();
                building = true;
                for (Runnable r : refreshers) {
                    r.run();
                }
                building = false;
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(24);
        root.addView(reset, lp);

        String over = overrides();
        if (!over.isEmpty()) {
            TextView o = note("adb properties are set and win over this screen: " + over);
            o.setTextColor(Color.parseColor("#C0392B"));
            o.setPadding(0, dp(16), 0, 0);
            root.addView(o);
        }
        building = false;
    }

    private void addSlider(LinearLayout root, final Spec s) {
        final TextView label = new TextView(this);
        label.setTextSize(16f);
        label.setPadding(0, dp(20), 0, 0);
        root.addView(label);
        root.addView(note(s.hint));

        final Switch auto;
        if ("cct".equals(s.key)) {
            auto = new Switch(this);
            auto.setText("Automatic (use the scene's measured colour temperature)");
            root.addView(auto);
        } else {
            auto = null;
        }
        final SeekBar bar = new SeekBar(this);
        bar.setMax(s.steps());
        root.addView(bar);

        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                String v = values.get(s.key);
                boolean isAuto = auto != null && "auto".equals(v);
                float f = s.def;
                if (v != null && !isAuto) {
                    try { f = Float.parseFloat(v); } catch (NumberFormatException e) { f = s.def; }
                }
                bar.setProgress(s.progress(f));
                if (auto != null) {
                    auto.setChecked(isAuto);
                    bar.setEnabled(!isAuto);
                }
                label.setText(s.title + ": " + (isAuto ? "auto" : show(s, f)) + (v == null ? "  (default)" : ""));
            }
        };
        refreshers.add(refresh);
        refresh.run();
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser) {
                    label.setText(s.title + ": " + show(s, s.at(p)));
                }
            }
            @Override
            public void onStartTrackingTouch(SeekBar sb) {
            }
            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                float f = s.at(sb.getProgress());
                if (Math.abs(f - s.def) < s.step / 4f) {
                    values.remove(s.key);
                } else {
                    values.put(s.key, trim(f));
                }
                save();
                refresh.run();
            }
        });
        if (auto != null) {
            auto.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton v, boolean on) {
                    if (building) {
                        return;
                    }
                    if (on) { values.put(s.key, "auto"); } else { values.remove(s.key); }
                    save();
                    refresh.run();
                }
            });
        }
    }

    private static String trim(float f) {
        return String.format(Locale.US, "%.3f", f).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static String show(Spec s, float f) {
        if (s.step >= 1f) {
            return String.format(Locale.US, "%d%s", Math.round(f), s.unit);
        }
        return String.format(Locale.US, "%.2f%s", f, s.unit);
    }

    private TextView note(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13f);
        t.setAlpha(0.7f);
        t.setGravity(Gravity.START);
        return t;
    }

    private String overrides() {
        StringBuilder b = new StringBuilder();
        String[] names = {"m10r", "m10r.lut1", "m10r.detail", "m10r.dradius", "m10r.soft", "m10r.awb", "m10r.saturation", "m10r.grain", "m10r.vignette", "m10r.cct", "m10r.warmth", "m10r.density", "m10r.lux", "m10r.blur", "m10r.blurap", "m10r.bluredge", "m10r.blurramp"};
        for (String n : names) {
            String v = ExtTest.text("persist.em." + n, "").trim();
            if (!v.isEmpty()) {
                if (b.length() > 0) {
                    b.append(", ");
                }
                b.append(n).append('=').append(v);
            }
        }
        return b.toString();
    }

    private void save() {
        LookSettings.write(this, values);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
