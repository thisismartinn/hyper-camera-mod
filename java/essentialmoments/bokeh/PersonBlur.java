package essentialmoments.bokeh;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.util.Log;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

/**
 * Software background blur for the 75mm lens effect (tag EMPersonBlur): the system bokeh extension does not work for this app, so the 75mm photo is the real tele photo and
 * this blurs everything that is not a person.
 *
 * The person mask comes from the port's own model: the executable libperson_runner.so (run on the phone's NPU, the same call LeicaQuality makes for the M9 person correction),
 * which takes 8-bit RGB and writes one mask byte per pixel (high = person). The blur is a disc-shaped gather (golden-angle samples, bright points count more, so highlights
 * become round discs like a fast lens makes them); it only reads background pixels, so the person's colours do not bleed, and it grows with the distance from the person.
 * Without a person in the picture the photo is left as it is.
 *
 * persist.em.blur = strength (0 = off, default 1.0), persist.em.blur.size = work size in pixels of the long side (default and maximum 768: libperson_runner exits with code 2 for anything larger).
 */
public final class PersonBlur {
    private static final String TAG = "EMPersonBlur";
    private static final int TAPS = 96;

    private PersonBlur() {}

    private static String prop(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
        } catch (Throwable e) {
            return "";
        }
    }

    private static float number(String name, float def) {
        try {
            String s = prop(name);
            return s.isEmpty() ? def : Float.parseFloat(s);
        } catch (Throwable e) {
            return def;
        }
    }

    public static byte[] apply(byte[] jpeg) {
        long t0 = System.nanoTime();
        Bitmap full = null;
        try {
            float strength = number("persist.em.blur", 1.0f);
            Log.i(TAG, "75mm blur requested, strength " + strength + ", " + jpeg.length + " bytes");
            if (strength <= 0f) {
                Log.i(TAG, "blur is switched off (persist.em.blur)");
                return jpeg;
            }
            Context ctx = (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            int orientation = ExifInterface.ORIENTATION_NORMAL;
            try {
                orientation = new ExifInterface(new ByteArrayInputStream(jpeg)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            } catch (Throwable ignored) {
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inMutable = true;
            Bitmap decoded = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, o);
            if (decoded == null) {
                return jpeg;
            }
            full = upright(decoded, orientation);
            int W = full.getWidth(), H = full.getHeight();
            int work = Math.max(64, Math.min(768, Math.round(number("persist.em.blur.size", 768f)))); // the person program accepts at most 768 per side (exit 2 otherwise)
            float sc = Math.min(1f, (float) work / Math.max(W, H));
            int w = Math.max(8, Math.round(W * sc)), h = Math.max(8, Math.round(H * sc));
            Bitmap small = Bitmap.createScaledBitmap(full, w, h, true);
            int n = w * h;
            int[] px = new int[n];
            small.getPixels(px, 0, w, 0, 0, w, h);
            if (small != full) {
                small.recycle();
            }
            long t1 = System.nanoTime();
            byte[] mask = runMask(ctx, px, w, h);
            long t2 = System.nanoTime();
            if (mask == null) {
                full.recycle();
                return jpeg;
            }

            // person alpha: narrow the model's soft edge, then feather a little
            float[] alpha = new float[n];
            int person = 0;
            for (int i = 0; i < n; i++) {
                float a = (mask[i] & 255) / 255f;
                float t = Math.max(0f, Math.min(1f, (a - 0.4f) / 0.2f));
                alpha[i] = t * t * (3f - 2f * t);
                if (alpha[i] > 0.5f) {
                    person++;
                }
            }
            float coverage = person / (float) n;
            if (coverage < 0.004f) {
                Log.i(TAG, "no person found (" + String.format("%.2f", coverage * 100) + "% of the picture), photo kept as is");
                full.recycle();
                return jpeg;
            }
            alpha = box(alpha, w, h, 1);

            // distance from the person (chamfer), in work pixels
            float[] dist = new float[n];
            float inf = 1e9f;
            for (int i = 0; i < n; i++) {
                dist[i] = alpha[i] > 0.5f ? 0f : inf;
            }
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    float d = dist[i];
                    if (x > 0) d = Math.min(d, dist[i - 1] + 1f);
                    if (y > 0) {
                        d = Math.min(d, dist[i - w] + 1f);
                        if (x > 0) d = Math.min(d, dist[i - w - 1] + 1.414f);
                        if (x < w - 1) d = Math.min(d, dist[i - w + 1] + 1.414f);
                    }
                    dist[i] = d;
                }
            }
            for (int y = h - 1; y >= 0; y--) {
                for (int x = w - 1; x >= 0; x--) {
                    int i = y * w + x;
                    float d = dist[i];
                    if (x < w - 1) d = Math.min(d, dist[i + 1] + 1f);
                    if (y < h - 1) {
                        d = Math.min(d, dist[i + w] + 1f);
                        if (x < w - 1) d = Math.min(d, dist[i + w + 1] + 1.414f);
                        if (x > 0) d = Math.min(d, dist[i + w - 1] + 1.414f);
                    }
                    dist[i] = d;
                }
            }

            // gather blur
            int longSide = Math.max(w, h);
            float rmax = strength * 0.022f * longSide;
            float d0 = 0.10f * longSide;
            float[] ox = new float[TAPS], oy = new float[TAPS];
            for (int k = 0; k < TAPS; k++) {
                double r = Math.sqrt((k + 0.5) / TAPS), th = k * 2.399963229728653;
                ox[k] = (float) (r * Math.cos(th));
                oy[k] = (float) (r * Math.sin(th));
            }
            float[] wgt = new float[n];
            for (int i = 0; i < n; i++) {
                int c = px[i];
                float lum = (((c >> 16) & 255) * 77 + ((c >> 8) & 255) * 150 + (c & 255) * 29) / 256f;
                float hi = Math.max(0f, (lum - 200f) / 55f);
                wgt[i] = 1f + 6f * hi * hi;
            }
            int[] blur = new int[n];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (alpha[i] >= 0.999f) {
                        blur[i] = px[i];
                        continue;
                    }
                    float t = Math.min(1f, dist[i] / d0);
                    float rad = rmax * (0.25f + 0.75f * t * t * (3f - 2f * t));
                    if (rad < 0.8f) {
                        blur[i] = px[i];
                        continue;
                    }
                    float sr = 0, sg = 0, sb = 0, sw = 0;
                    for (int k = 0; k < TAPS; k++) {
                        int sx = x + Math.round(ox[k] * rad), sy = y + Math.round(oy[k] * rad);
                        if (sx < 0) sx = 0; else if (sx >= w) sx = w - 1;
                        if (sy < 0) sy = 0; else if (sy >= h) sy = h - 1;
                        int j = sy * w + sx;
                        float wt = (1f - alpha[j]) * wgt[j];
                        if (wt <= 0f) {
                            continue;
                        }
                        int c = px[j];
                        sr += ((c >> 16) & 255) * wt;
                        sg += ((c >> 8) & 255) * wt;
                        sb += (c & 255) * wt;
                        sw += wt;
                    }
                    if (sw <= 0f) {
                        blur[i] = px[i];
                    } else {
                        blur[i] = 0xFF000000 | (clamp(sr / sw) << 16) | (clamp(sg / sw) << 8) | clamp(sb / sw);
                    }
                }
            }
            blur = smooth(blur, alpha, w, h);
            long t3 = System.nanoTime();

            // composite at full size (bilinear upscale of blur and alpha), in bands to keep memory low
            int[] x0 = new int[W], x1 = new int[W];
            float[] fx = new float[W];
            for (int x = 0; x < W; x++) {
                float sx = Math.max(0f, Math.min(w - 1f, (x + 0.5f) * w / W - 0.5f));
                x0[x] = (int) sx;
                x1[x] = Math.min(w - 1, x0[x] + 1);
                fx[x] = sx - x0[x];
            }
            int band = 128;
            int[] row = new int[W * band];
            for (int yb = 0; yb < H; yb += band) {
                int bh = Math.min(band, H - yb);
                full.getPixels(row, 0, W, 0, yb, W, bh);
                for (int by = 0; by < bh; by++) {
                    float sy = Math.max(0f, Math.min(h - 1f, (yb + by + 0.5f) * h / H - 0.5f));
                    int y0 = (int) sy, y1 = Math.min(h - 1, y0 + 1);
                    float fy = sy - y0;
                    for (int x = 0; x < W; x++) {
                        int a00 = y0 * w + x0[x], a01 = y0 * w + x1[x], a10 = y1 * w + x0[x], a11 = y1 * w + x1[x];
                        float f = fx[x];
                        float a = (alpha[a00] * (1 - f) + alpha[a01] * f) * (1 - fy) + (alpha[a10] * (1 - f) + alpha[a11] * f) * fy;
                        if (a >= 0.999f) {
                            continue;
                        }
                        int p = by * W + x;
                        int c = row[p];
                        float inv = 1f - a;
                        int br = bil(blur[a00] >> 16, blur[a01] >> 16, blur[a10] >> 16, blur[a11] >> 16, f, fy);
                        int bg = bil(blur[a00] >> 8, blur[a01] >> 8, blur[a10] >> 8, blur[a11] >> 8, f, fy);
                        int bb = bil(blur[a00], blur[a01], blur[a10], blur[a11], f, fy);
                        int r = clamp(((c >> 16) & 255) * a + br * inv);
                        int g = clamp(((c >> 8) & 255) * a + bg * inv);
                        int b = clamp((c & 255) * a + bb * inv);
                        row[p] = 0xFF000000 | (r << 16) | (g << 8) | b;
                    }
                }
                full.setPixels(row, 0, W, 0, yb, W, bh);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(jpeg.length);
            full.compress(Bitmap.CompressFormat.JPEG, 100, out);
            full.recycle();
            full = null;
            byte[] bytes = Crop35.withExif(jpeg, out.toByteArray(), W, H, "75", 1.0f, true);
            Log.i(TAG, "blurred " + W + "x" + H + ": person " + String.format("%.1f", coverage * 100) + "% of the picture, radius up to " + String.format("%.1f", rmax) + " px at " + w + "x" + h
                    + "; decode " + (t1 - t0) / 1000000 + " ms, mask " + (t2 - t1) / 1000000 + " ms, blur " + (t3 - t2) / 1000000 + " ms, total " + (System.nanoTime() - t0) / 1000000 + " ms");
            return bytes;
        } catch (Throwable e) {
            Log.w(TAG, "person blur failed, photo kept as is", e);
            if (full != null && !full.isRecycled()) {
                full.recycle();
            }
            return jpeg;
        }
    }

    private static int bil(int a, int b, int c, int d, float f, float fy) {
        a &= 255; b &= 255; c &= 255; d &= 255;
        return Math.round((a * (1 - f) + b * f) * (1 - fy) + (c * (1 - f) + d * f) * fy);
    }

    private static int clamp(float v) {
        return v < 0f ? 0 : v > 255f ? 255 : (int) (v + 0.5f);
    }

    private static Bitmap upright(Bitmap b, int orientation) {
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: m.postRotate(90); break;
            case ExifInterface.ORIENTATION_ROTATE_180: m.postRotate(180); break;
            case ExifInterface.ORIENTATION_ROTATE_270: m.postRotate(270); break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.postScale(1, -1); break;
            case ExifInterface.ORIENTATION_TRANSPOSE: m.postRotate(90); m.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_TRANSVERSE: m.postRotate(270); m.postScale(-1, 1); break;
            default: break;
        }
        Bitmap r = b;
        if (!m.isIdentity()) {
            r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            b.recycle();
        }
        if (!r.isMutable() || r.getConfig() != Bitmap.Config.ARGB_8888) {
            Bitmap c = r.copy(Bitmap.Config.ARGB_8888, true);
            r.recycle();
            r = c;
        }
        return r;
    }

    /** Box blur of a float plane (radius in pixels, two passes). */
    private static float[] box(float[] a, int w, int h, int r) {
        float[] t = new float[a.length];
        float[] o = new float[a.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float s = 0;
                int c = 0;
                for (int k = -r; k <= r; k++) {
                    int xx = x + k;
                    if (xx >= 0 && xx < w) {
                        s += a[y * w + xx];
                        c++;
                    }
                }
                t[y * w + x] = s / c;
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float s = 0;
                int c = 0;
                for (int k = -r; k <= r; k++) {
                    int yy = y + k;
                    if (yy >= 0 && yy < h) {
                        s += t[yy * w + x];
                        c++;
                    }
                }
                o[y * w + x] = s / c;
            }
        }
        return o;
    }

    /** 3x3 average of the blurred picture, reading only background neighbours, to calm the sampling noise of the gather. */
    private static int[] smooth(int[] b, float[] alpha, int w, int h) {
        int[] o = new int[b.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (alpha[i] >= 0.999f) {
                    o[i] = b[i];
                    continue;
                }
                int sr = 0, sg = 0, sb = 0, c = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    int yy = y + dy;
                    if (yy < 0 || yy >= h) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= w) continue;
                        int j = yy * w + xx;
                        if (alpha[j] >= 0.5f) continue;
                        int p = b[j];
                        sr += (p >> 16) & 255;
                        sg += (p >> 8) & 255;
                        sb += p & 255;
                        c++;
                    }
                }
                o[i] = c == 0 ? b[i] : 0xFF000000 | ((sr / c) << 16) | ((sg / c) << 8) | (sb / c);
            }
        }
        return o;
    }

    /** Runs the port's person model on the picture; returns one byte per pixel (high = person), or null when it did not work. */
    private static byte[] runMask(Context ctx, int[] px, int w, int h) {
        File rgb = null, mask = null, log = null;
        try {
            File models = new File(ctx.getFilesDir(), "leica-v4");
            File ready = new File(models, ".ready");
            if (!ready.isFile()) {
                Method copy = Class.forName("com.codex.leicaapp.LegendaryPostProcessor").getDeclaredMethod("copyTree", Context.class, String.class, File.class);
                copy.setAccessible(true);
                copy.invoke(null, ctx, "leica-v4", models);
                ready.createNewFile();
            }
            String lib = ctx.getApplicationInfo().nativeLibraryDir;
            byte[] data = new byte[px.length * 3];
            for (int i = 0; i < px.length; i++) {
                int c = px[i];
                data[i * 3] = (byte) (c >> 16);
                data[i * 3 + 1] = (byte) (c >> 8);
                data[i * 3 + 2] = (byte) c;
            }
            File cache = ctx.getCacheDir();
            rgb = File.createTempFile("em-blur-", ".rgb", cache);
            mask = File.createTempFile("em-blur-", ".mask", cache);
            log = File.createTempFile("em-blur-", ".log", cache);
            Files.write(rgb.toPath(), data);
            ProcessBuilder pb = new ProcessBuilder(lib + "/libperson_runner.so", lib, models.getAbsolutePath(), rgb.getAbsolutePath(), mask.getAbsolutePath(), Integer.toString(w), Integer.toString(h));
            pb.redirectErrorStream(true);
            pb.redirectOutput(log);
            pb.environment().clear();
            pb.environment().put("LD_LIBRARY_PATH", lib);
            Process p = pb.start();
            boolean done = p.waitFor(15, TimeUnit.SECONDS);
            if (!done || p.exitValue() != 0 || mask.length() != (long) w * h) {
                String out = "";
                try {
                    out = new String(Files.readAllBytes(log.toPath()));
                } catch (Throwable ignored) {
                }
                Log.w(TAG, "person model failed (exit codes: 2 size over 768, 3 folder, 4 library, 5 symbols, 6 init, 7 input, 8 run, 9 write): finished=" + done + (done ? " exit=" + p.exitValue() : "") + " mask bytes=" + mask.length() + " expected " + (long) w * h + " log: " + out);
                if (p.isAlive()) {
                    p.destroyForcibly();
                }
                return null;
            }
            return Files.readAllBytes(mask.toPath());
        } catch (Throwable e) {
            Log.w(TAG, "person model not run", e);
            return null;
        } finally {
            if (rgb != null) rgb.delete();
            if (mask != null) mask.delete();
            if (log != null) log.delete();
        }
    }
}
