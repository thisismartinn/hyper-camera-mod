package essentialmoments.light;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;

import essentialmoments.probe.ExtTest;

/**
 * Lean build (base = the lighter port): the M9 look of the port's own LegendaryPostProcessor.process runs the style models and then
 * applyWarmOriginalFilter with a filter-parameter file. This swaps that file for the M10R one (assets/legend18), so the M9 style
 * gets the M10R look. persist.em.m10r=0 keeps the original M9 file. Any failure keeps the original path.
 */
public final class M10rBin {
    private static final String TAG = "EMLight";
    private static final String ASSET = "legend18/leica_filter_param_m10r_snapshot.bin";
    private static boolean logged;

    private M10rBin() {
    }

    /** Called with the M9 filter-parameter path; returns the path to use for the warm original filter. */
    public static String path(String m9Path) {
        try {
            if (!active()) {
                log("M10R look off, M9 filter parameters: " + m9Path);
                return m9Path;
            }
            Context context = context();
            if (context == null) {
                return m9Path;
            }
            File out = new File(context.getFilesDir(), "leica_filter_param_m10r_snapshot.bin");
            if (!out.exists() || out.length() == 0) {
                InputStream in = context.getAssets().open(ASSET);
                FileOutputStream os = new FileOutputStream(out);
                try {
                    byte[] buffer = new byte[65536];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        os.write(buffer, 0, n);
                    }
                } finally {
                    os.close();
                    in.close();
                }
            }
            Log.i(TAG, "M9 style uses the M10R filter parameters " + out + " (" + out.length() + " bytes) instead of " + m9Path);
            return out.getAbsolutePath();
        } catch (Throwable e) {
            Log.w(TAG, "M10R filter parameters unavailable, M9 parameters stay", e);
            return m9Path;
        }
    }

    // ---- the numbers of the M9 warm original filter for the M10R look (applyWarmOriginalFilter: lux, cct, ..., denoise, density, warmth) ----
    // M10R is a CMOS look with automatic white balance: the scene colour temperature is not fed to the M9 warm filter (persist.em.m10r.cct, default 5500 as in the original M10R recipe;
    // "auto" keeps the measured one), and the filter is a little softer (persist.em.m10r.soft added to the denoise strength, default 0.15). persist.em.m10r.warmth and
    // persist.em.m10r.density replace the M9 constants (0.3 / -0.95); persist.em.m10r.lux replaces the measured lux. persist.em.m10r=0 leaves every number as the port has it.

    /** Value of persist.em.m10r.<x>: the system property if set, else the "M10R look" screen's file, else "". */
    private static String raw(String name) {
        String v = ExtTest.text(name, "").trim();
        if (!v.isEmpty()) {
            return v;
        }
        String prefix = "persist.em.m10r.";
        if (name.startsWith(prefix)) {
            String f = LookSettings.get(name.substring(prefix.length()));
            return f == null ? "" : f.trim();
        }
        return "";
    }

    private static boolean active() {
        String p = ExtTest.text("persist.em.m10r", "").trim();
        if (!p.isEmpty()) {
            return !"0".equals(p);
        }
        return !"0".equals(LookSettings.get("enabled"));
    }

    private static float number(String name, float fallback) {
        try {
            String v = raw(name);
            return v.isEmpty() ? fallback : Float.parseFloat(v);
        } catch (Throwable e) {
            return fallback;
        }
    }

    public static float lux(float measured) {
        lux = measured;
        return active() ? number("persist.em.m10r.lux", measured) : measured;
    }

    public static float cct(float measured) {
        cct = measured;
        cctUsed = measured;
        if (!active()) {
            return measured;
        }
        String v = raw("persist.em.m10r.cct");
        if (!"auto".equals(v)) {
            cctUsed = number("persist.em.m10r.cct", 5500f);
        }
        return cctUsed;
    }

    public static float denoise(float strength) {
        denoise = strength;
        if (!active()) {
            return strength;
        }
        float out = Math.max(0f, Math.min(1f, strength + number("persist.em.m10r.soft", 0.15f)));
        return out;
    }

    public static float density(float value) {
        density = value;
        return active() ? number("persist.em.m10r.density", value) : value;
    }

    public static float warmth(float value) {
        if (active()) {
            float out = number("persist.em.m10r.warmth", value);
            Log.i(TAG, "M10R filter numbers: lux " + lux + " -> " + number("persist.em.m10r.lux", lux) + ", cct " + cct + " -> " + cctUsed
                    + ", denoise " + denoise + " + soft, density " + density + ", warmth " + value + " -> " + out);
            return out;
        }
        return value;
    }

    // ---- automatic white balance for the M10R look ----
    // The M10R filter file adds a yellow cast on top of the camera's own white balance (red/blue of a test scene: camera 1.085, M9 file 1.134, M10R file 1.199). before() measures the
    // balance of the picture that goes into the style stage, after() puts a share of it back (persist.em.m10r.awb, 0 = off, default 0.8, 1 = the camera's balance exactly), so the
    // look keeps its tone and contrast but whites stay as the camera's automatic white balance made them.

    private static float[] inBalance;

    private static float[] balance(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int stepX = Math.max(1, w / 256), stepY = Math.max(1, h / 192);
        double r = 0, g = 0, bl = 0;
        long n = 0;
        for (int y = stepY / 2; y < h; y += stepY) {
            for (int x = stepX / 2; x < w; x += stepX) {
                int p = b.getPixel(x, y);
                r += (p >> 16) & 0xFF;
                g += (p >> 8) & 0xFF;
                bl += p & 0xFF;
                n++;
            }
        }
        if (n == 0 || g <= 0) {
            return null;
        }
        return new float[] {(float) (r / g), (float) (bl / g)};
    }

    // ---- optional first LUT pass (persist.em.m10r.lut1 = 1) ----
    // The Leica A port runs the M10R parameter file twice: first the "original filter" (MadridLegendary.filter, a stub that jumps to LegendaryPostProcessor.applyOriginalFilter in libm9base),
    // then the style models and the warm filter. This calls the same native function on the picture before the style models, with light 200, 5500 K and zoom 1 (the constants of the rest of the chain).
    private static Method originalFilter;

    public static void lut1(Bitmap b) {
        try {
            if (!active() || b == null || !"1".equals(raw("persist.em.m10r.lut1"))) {
                return;
            }
            String file = path(null);
            if (file == null) {
                return;
            }
            if (originalFilter == null) {
                Class<?> c = Class.forName("com.codex.leicaapp.LegendaryPostProcessor");
                originalFilter = c.getDeclaredMethod("applyOriginalFilter", Bitmap.class, String.class, float.class, float.class, float.class, float.class);
                originalFilter.setAccessible(true);
            }
            Object ok = originalFilter.invoke(null, b, file, Float.valueOf(200f), Float.valueOf(5500f), Float.valueOf(1f), Float.valueOf(0f));
            Log.i(TAG, "M10R extra LUT pass (original filter) applied: " + ok);
        } catch (Throwable e) {
            Log.w(TAG, "extra LUT pass skipped", e);
        }
    }

    public static void before(Bitmap b) {
        inBalance = null;
        try {
            if (active() && number("persist.em.m10r.awb", 0.8f) > 0f && b != null) {
                inBalance = balance(b);
            }
        } catch (Throwable e) {
            Log.w(TAG, "white balance measure failed", e);
        }
    }

    /** Called after the warm filter: restores a share of the camera's white balance, then softens fine detail (persist.em.m10r.detail). */
    public static void after(Bitmap b) {
        restoreBalance(b);
        soften(b);
        finish(b);
    }

    // ---- muted colour, vignette and fine grain (the last step of the M10-R chain of the other Leica port: LUT -> style -> vignette and grain) ----
    // persist.em.m10r.saturation (default 1.0, below 1 = muted colours), persist.em.m10r.vignette (default 0.3, 1.0 darkens the corners to about 60 %), persist.em.m10r.grain
    // (default 0.3, noise that is stronger in the shadows). The three are applied together in one pass over the picture, after the detail softening so the grain stays crisp.

    private static float smooth(float e0, float e1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3f - 2f * t);
    }

    public static void finish(Bitmap b) {
        try {
            if (!active() || b == null || !b.isMutable()) {
                return;
            }
            final float sat = Math.max(0f, Math.min(2f, number("persist.em.m10r.saturation", 1f)));
            final float vig = Math.max(0f, Math.min(1f, number("persist.em.m10r.vignette", 0.3f)));
            final float grain = Math.max(0f, Math.min(1f, number("persist.em.m10r.grain", 0.3f)));
            if (Math.abs(sat - 1f) < 0.005f && vig <= 0f && grain <= 0f) {
                return;
            }
            final int w = b.getWidth(), h = b.getHeight();
            // vignette multiplier by squared distance from the centre (aspect-corrected like the other port: x is compressed to 0.75), 1024 steps
            final int N = 1024;
            final float maxD2 = 0.375f * 0.375f + 0.5f * 0.5f;
            final float[] mult = new float[N + 1];
            for (int i = 0; i <= N; i++) {
                float d = (float) Math.sqrt(maxD2 * i / N);
                float v = smooth(1.4f, 0.2f, d);                 // 1 in the middle, 0.5 in the corners
                float m0 = (1f - v) * 0.2f + v;                  // 1.0 .. 0.6
                mult[i] = 1f - vig * (1f - m0);
            }
            final float[] nx2 = new float[w];
            for (int x = 0; x < w; x++) {
                float nx = ((x + 0.5f) / w - 0.5f) * 0.75f;
                nx2[x] = nx * nx;
            }
            final float idx = N / maxD2;
            final int band = 256;
            int[] px = new int[w * band];
            final int seed = (int) (System.nanoTime() & 0x7FFFFFFF) | 1;
            for (int y0 = 0; y0 < h; y0 += band) {
                int bh = Math.min(band, h - y0);
                b.getPixels(px, 0, w, 0, y0, w, bh);
                for (int r = 0; r < bh; r++) {
                    int y = y0 + r;
                    float ny = (y + 0.5f) / h - 0.5f;
                    float ny2 = ny * ny;
                    int s = (y * 0x9E3779B1) ^ seed;
                    if (s == 0) {
                        s = 1;
                    }
                    int o = r * w;
                    for (int x = 0; x < w; x++) {
                        int p = px[o + x];
                        float fr = (p >> 16) & 0xFF, fg = (p >> 8) & 0xFF, fb = p & 0xFF;
                        if (sat != 1f) {
                            float l = 0.299f * fr + 0.587f * fg + 0.114f * fb;
                            fr = l + (fr - l) * sat;
                            fg = l + (fg - l) * sat;
                            fb = l + (fb - l) * sat;
                        }
                        int k = (int) ((nx2[x] + ny2) * idx);
                        float m = mult[k > N ? N : k];
                        if (grain > 0f) {
                            s ^= s << 13; s ^= s >>> 17; s ^= s << 5;                     // xorshift32
                            int n = ((s >>> 24) & 0xFF) + ((s >>> 16) & 0xFF) + ((s >>> 8) & 0xFF) - 382;   // about +-127, bell shaped
                            float lum = (0.299f * fr + 0.587f * fg + 0.114f * fb) * (1f / 255f);
                            m *= 1f + grain * 0.14f * (1f - 0.6f * lum) * (n * (1f / 127f));
                        }
                        int ir = (int) (fr * m + 0.5f), ig = (int) (fg * m + 0.5f), ib = (int) (fb * m + 0.5f);
                        ir = ir < 0 ? 0 : (ir > 255 ? 255 : ir);
                        ig = ig < 0 ? 0 : (ig > 255 ? 255 : ig);
                        ib = ib < 0 ? 0 : (ib > 255 ? 255 : ib);
                        px[o + x] = (p & 0xFF000000) | (ir << 16) | (ig << 8) | ib;
                    }
                }
                b.setPixels(px, 0, w, 0, y0, w, bh);
            }
            Log.i(TAG, "M10R finish: saturation " + sat + ", vignette " + vig + ", grain " + grain);
        } catch (Throwable e) {
            Log.w(TAG, "finish step skipped", e);
        }
    }

    // ---- less sharpened look ----
    // The camera and the native filter leave fine detail crisp. persist.em.m10r.detail (0 = off, default 0.3) takes that share of the fine detail out: the picture is blended with a low-passed
    // copy of itself, (1 - k) * picture + k * blurred, which lowers every detail finer than the blur by exactly the factor (1 - k) and leaves tones and colours as they are.
    // persist.em.m10r.dradius = how many times the copy is halved before it is scaled back up (default 1 = about 2 px detail, 2 = about 4 px, max 3).

    public static void soften(Bitmap b) {
        try {
            float k = Math.max(0f, Math.min(1f, number("persist.em.m10r.detail", 0.3f)));
            if (!active() || k <= 0f || b == null || !b.isMutable()) {
                return;
            }
            int halvings = Math.max(1, Math.min(3, Math.round(number("persist.em.m10r.dradius", 1f))));
            int w = b.getWidth(), h = b.getHeight();
            Bitmap low = b;
            for (int i = 0; i < halvings; i++) {
                Bitmap next = Bitmap.createScaledBitmap(low, Math.max(1, low.getWidth() / 2), Math.max(1, low.getHeight() / 2), true);
                if (low != b) {
                    low.recycle();
                }
                low = next;
            }
            Bitmap up = Bitmap.createScaledBitmap(low, w, h, true);
            low.recycle();
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
            paint.setAlpha(Math.round(k * 255f));
            new Canvas(b).drawBitmap(up, 0, 0, paint);
            up.recycle();
            Log.i(TAG, "M10R detail softening: " + k + ", radius " + halvings + " halving(s)");
        } catch (Throwable e) {
            Log.w(TAG, "detail softening skipped", e);
        }
    }

    private static void restoreBalance(Bitmap b) {
        float[] in = inBalance;
        inBalance = null;
        try {
            float k = number("persist.em.m10r.awb", 0.8f);
            if (!active() || k <= 0f || in == null || b == null || !b.isMutable()) {
                return;
            }
            float[] out = balance(b);
            if (out == null) {
                return;
            }
            float gr = (float) Math.pow(in[0] / out[0], k);
            float gb = (float) Math.pow(in[1] / out[1], k);
            gr = Math.max(0.8f, Math.min(1.2f, gr));
            gb = Math.max(0.8f, Math.min(1.2f, gb));
            ColorMatrix m = new ColorMatrix(new float[] {gr, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, gb, 0, 0, 0, 0, 0, 1, 0});
            Bitmap copy = b.copy(Bitmap.Config.ARGB_8888, false);
            if (copy == null) {
                return;
            }
            Paint paint = new Paint();
            paint.setColorFilter(new ColorMatrixColorFilter(m));
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
            new Canvas(b).drawBitmap(copy, 0, 0, paint);
            copy.recycle();
            Log.i(TAG, "M10R automatic white balance: camera R/G " + in[0] + " B/G " + in[1] + ", after filter R/G " + out[0] + " B/G " + out[1] + " -> gains R " + gr + " B " + gb + " (awb " + k + ")");
        } catch (Throwable e) {
            Log.w(TAG, "automatic white balance skipped", e);
        }
    }

    private static float lux, cct, cctUsed, denoise, density;

    private static Context context() throws Exception {
        Class<?> thread = Class.forName("android.app.ActivityThread");
        Method current = thread.getMethod("currentApplication");
        Application app = (Application) current.invoke(null);
        return app;
    }

    private static void log(String text) {
        if (!logged) {
            logged = true;
            Log.i(TAG, text);
        }
    }
}
