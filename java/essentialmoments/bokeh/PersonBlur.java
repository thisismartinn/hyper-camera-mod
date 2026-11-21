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
 * Software background blur for the 75mm lens effect (tag EMPersonBlur): the system bokeh extension is locked to the 1x sensor for this app, so the 75mm photo is
 * captured on the real optical telephoto lens and this blurs the background behind people.
 *
 * Pipeline:
 * 1. Runs libperson_runner.so on the NPU at 768 px (its hard maximum) to obtain a soft coarse person probability mask.
 * 2. Computes a 3-channel RGB Fast Guided Filter (He & Sun 2015) on the 768 px guide image (linear coefficients aR, aG, aB, b), which is later evaluated directly
 *    against the full-resolution (4096x3072) RGB pixels during band compositing for single-pixel hair and edge matting without haloing.
 * 3. Renders a uniform optical disc-gather blur (no 2D silhouette distance ramp / force-field halo) at a higher work resolution (default 1440 px long side),
 *    with background-only prefiltering so 128 golden-angle disc taps tile the bokeh circle with zero gaps and zero foreground color bleed.
 * 4. Scales the circle-of-confusion radius from the user's aperture ruler / slider (LensChip.strength(), 1..100 = f/16..f/0.95) multiplied by persist.em.blur.
 *
 * Properties:
 * - "M10R look" screen (or persist.em.m10r.<key>): blur = strength multiplier (0 = off, default 1.0), blurap = fixed f-number (0 = follow the aperture ruler), bluredge = how tight the matte
 *   hugs the person (0 soft .. 1 tight, default 0.6), blurramp = blur building up with the distance from the person (0 = uniform, default 0), blurdebug = 1 dumps mask and matte PNGs
 * - persist.em.blur = scale multiplier (0 = off, default 1.0), wins over the screen
 * - persist.em.blur.size = NPU mask long side (default and maximum 768)
 * - persist.em.blur.work = bokeh gather long side (default 1440)
 */
public final class PersonBlur {
    private static final String TAG = "EMPersonBlur";
    private static final int TAPS = 128;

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
            String legacy = prop("persist.em.blur").trim();
            float userMult = legacy.isEmpty() ? look("blur", 1.0f) : number("persist.em.blur", 1.0f);
            float fixedAperture = look("blurap", 0f);
            float edge = Math.max(0f, Math.min(1f, look("bluredge", 0.6f)));
            float ramp = Math.max(0f, Math.min(1f, look("blurramp", 0f)));
            int stockStrength = LensEffects.stockStrength();
            int apStrength = Math.max(1, Math.min(100, LensChip.strength()));
            float strength;
            String source;
            if (fixedAperture >= 1f) {
                // fixed aperture from the "M10R look" screen: blur circle grows with 1 / f-number, f/2 = 1.0x
                strength = userMult * (2f / fixedAperture);
                source = "fixed f/" + String.format("%.1f", fixedAperture);
            } else {
                // follow the camera's aperture ruler: apStrength 1..100 corresponds to f/16..f/0.95 (default f/2.0 -> 65, f/2.8 -> 50), f/2.0 is 1.0x
                strength = userMult * (apStrength / 65f);
                source = "ruler " + LensChip.aperture(apStrength);
            }
            Log.i(TAG, "75mm blur requested, " + source + " (stock ruler value " + stockStrength + (stockStrength < 0 ? " = not readable, using the chip/default value" : "") + ", used strength " + apStrength + "), mult=" + userMult
                    + ", effective=" + String.format("%.2f", strength) + ", edge=" + edge + ", ramp=" + ramp + ", " + jpeg.length + " bytes");
            if (userMult <= 0f || strength <= 0.03f) {
                Log.i(TAG, "blur is switched off or minimal (blur=" + userMult + ", strength=" + apStrength + ")");
                return jpeg;
            }
            final float priorLo = 0.08f + 0.22f * edge, priorHi = 0.92f - 0.22f * edge;
            final float matteLo = 0.05f + 0.25f * edge, matteSpan = (0.90f - 0.10f * edge) - matteLo;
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

            // 1. NPU person segmentation at <= 768 px on the long side (libperson_runner exits with code 2 above 768)
            int maskWork = Math.max(64, Math.min(768, Math.round(number("persist.em.blur.size", 768f))));
            float msc = Math.min(1f, (float) maskWork / Math.max(W, H));
            int mw = Math.max(8, Math.round(W * msc)), mh = Math.max(8, Math.round(H * msc));
            Bitmap maskBmp = Bitmap.createScaledBitmap(full, mw, mh, true);
            int mn = mw * mh;
            int[] mpx = new int[mn];
            maskBmp.getPixels(mpx, 0, mw, 0, 0, mw, mh);
            if (maskBmp != full) {
                maskBmp.recycle();
            }
            long t1 = System.nanoTime();
            byte[] rawMask = runMask(ctx, mpx, mw, mh);
            long t2 = System.nanoTime();
            if (rawMask == null) {
                full.recycle();
                return jpeg;
            }

            // Soft prior from NPU output without crushing hair transitions
            float[] pMask = new float[mn];
            int personCount = 0;
            for (int i = 0; i < mn; i++) {
                float a = (rawMask[i] & 255) / 255f;
                if (a > 0.5f) {
                    personCount++;
                }
                pMask[i] = Math.max(0f, Math.min(1f, (a - priorLo) / (priorHi - priorLo)));
            }
            float coverage = personCount / (float) mn;
            if (coverage < 0.004f) {
                Log.i(TAG, "no person found (" + String.format("%.2f", coverage * 100) + "% of the picture), photo kept as is");
                full.recycle();
                return jpeg;
            }

            // 2. Compute 3-channel RGB Fast Guided Filter coefficients (aR, aG, aB, b) at mw x mh.
            // Radius 6 at 768 px (~32 px at 4096 px) spans the boundary uncertainty band and snaps the matte to true RGB edges.
            int gfRadius = Math.max(2, Math.round(6f * Math.max(mw, mh) / 768f));
            float[][] gf = guidedFilterCoeffs(mpx, pMask, mw, mh, gfRadius, 0.0015f);
            float[] aR = gf[0], aG = gf[1], aB = gf[2], bC = gf[3];

            // 3. Bokeh gather on a higher-resolution work grid (default 1440 px long side) with uniform background blur (no 2D distance halo)
            int blurWork = Math.max(384, Math.min(2048, Math.round(number("persist.em.blur.work", 1440f))));
            float bsc = Math.min(1f, (float) blurWork / Math.max(W, H));
            int bw = Math.max(16, Math.round(W * bsc)), bh = Math.max(16, Math.round(H * bsc));
            Bitmap blurBmp = Bitmap.createScaledBitmap(full, bw, bh, true);
            int bn = bw * bh;
            int[] bpx = new int[bn];
            blurBmp.getPixels(bpx, 0, bw, 0, 0, bw, bh);
            if (blurBmp != full) {
                blurBmp.recycle();
            }

            // Evaluate guided alpha on the bw x bh grid so foreground pixels are strictly excluded from background blur
            float[] bAlpha = new float[bn];
            for (int y = 0; y < bh; y++) {
                float sy = Math.max(0f, Math.min(mh - 1f, (y + 0.5f) * mh / bh - 0.5f));
                int y0 = (int) sy, y1 = Math.min(mh - 1, y0 + 1);
                float fy = sy - y0;
                for (int x = 0; x < bw; x++) {
                    float sx = Math.max(0f, Math.min(mw - 1f, (x + 0.5f) * mw / bw - 0.5f));
                    int x0 = (int) sx, x1 = Math.min(mw - 1, x0 + 1);
                    float fx = sx - x0;
                    int i00 = y0 * mw + x0, i01 = y0 * mw + x1, i10 = y1 * mw + x0, i11 = y1 * mw + x1;
                    float ar = bilerp(aR[i00], aR[i01], aR[i10], aR[i11], fx, fy);
                    float ag = bilerp(aG[i00], aG[i01], aG[i10], aG[i11], fx, fy);
                    float ab = bilerp(aB[i00], aB[i01], aB[i10], aB[i11], fx, fy);
                    float bc = bilerp(bC[i00], bC[i01], bC[i10], bC[i11], fx, fy);
                    int c = bpx[y * bw + x];
                    float r = ((c >> 16) & 255) / 255f;
                    float g = ((c >> 8) & 255) / 255f;
                    float b = (c & 255) / 255f;
                    bAlpha[y * bw + x] = refineMatte(ar * r + ag * g + ab * b + bc, matteLo, matteSpan);
                }
            }

            // Dilate the foreground exclusion weight slightly in the background buffer so edge pixels never leak foreground colors into the bokeh
            float[] bgWeight = new float[bn];
            for (int i = 0; i < bn; i++) {
                float bg = Math.max(0f, 1f - bAlpha[i] * 1.15f);
                bgWeight[i] = bg * bg;
            }

            if (look("blurdebug", 0f) > 0f || "1".equals(prop("persist.em.blur.debug").trim())) {
                dumpGray(ctx, "mask", rawMask, mw, mh);
                byte[] ab8 = new byte[bn];
                for (int i = 0; i < bn; i++) {
                    ab8[i] = (byte) Math.round(Math.max(0f, Math.min(1f, bAlpha[i])) * 255f);
                }
                dumpGray(ctx, "matte", ab8, bw, bh);
            }
            int longSide = Math.max(bw, bh);
            float rmax = Math.min(0.045f * longSide, strength * 0.022f * longSide);
            int[] blur;
            if (rmax < 0.8f) {
                blur = bpx;
            } else {
                // Background-only prefilter of radius rmax / 6.5 so the 128 golden-angle taps tile the entire disc with zero gaps or ringing
                int rPre = Math.max(1, Math.round(rmax / 6.5f));
                int[] prePx = prefilterBackground(bpx, bgWeight, bw, bh, rPre);

                // Highlight bokeh weights (bright specular points bloom into clean round discs)
                float[] wgt = new float[bn];
                for (int i = 0; i < bn; i++) {
                    float bg = bgWeight[i];
                    if (bg <= 1e-4f) {
                        wgt[i] = 0f;
                        continue;
                    }
                    int c = prePx[i];
                    float lum = (((c >> 16) & 255) * 77 + ((c >> 8) & 255) * 150 + (c & 255) * 29) / 256f;
                    float hi = Math.max(0f, (lum - 185f) / 70f);
                    wgt[i] = bg * (1f + 7f * hi * hi);
                }

                // 128-tap Vogel spiral disc gather with uniform optical radius rmax across the entire background
                float[] ux = new float[TAPS], uy = new float[TAPS];
                for (int k = 0; k < TAPS; k++) {
                    double r = Math.sqrt((k + 0.5) / TAPS);
                    double th = k * 2.399963229728653;
                    ux[k] = (float) (r * Math.cos(th));
                    uy[k] = (float) (r * Math.sin(th));
                }
                // optional build-up of the blur away from the person (look screen "blurramp"): distance of every pixel from the person in work pixels
                float[] dist = null;
                float rampDist = 0.08f * longSide;
                if (ramp > 0.001f) {
                    dist = new float[bn];
                    for (int i = 0; i < bn; i++) {
                        dist[i] = bAlpha[i] > 0.5f ? 0f : 1e9f;
                    }
                    for (int y = 0; y < bh; y++) {
                        for (int x = 0; x < bw; x++) {
                            int i = y * bw + x;
                            float d = dist[i];
                            if (x > 0) d = Math.min(d, dist[i - 1] + 1f);
                            if (y > 0) {
                                d = Math.min(d, dist[i - bw] + 1f);
                                if (x > 0) d = Math.min(d, dist[i - bw - 1] + 1.414f);
                                if (x < bw - 1) d = Math.min(d, dist[i - bw + 1] + 1.414f);
                            }
                            dist[i] = d;
                        }
                    }
                    for (int y = bh - 1; y >= 0; y--) {
                        for (int x = bw - 1; x >= 0; x--) {
                            int i = y * bw + x;
                            float d = dist[i];
                            if (x < bw - 1) d = Math.min(d, dist[i + 1] + 1f);
                            if (y < bh - 1) {
                                d = Math.min(d, dist[i + bw] + 1f);
                                if (x < bw - 1) d = Math.min(d, dist[i + bw + 1] + 1.414f);
                                if (x > 0) d = Math.min(d, dist[i + bw - 1] + 1.414f);
                            }
                            dist[i] = d;
                        }
                    }
                }

                blur = new int[bn];
                for (int y = 0; y < bh; y++) {
                    int rowOff = y * bw;
                    for (int x = 0; x < bw; x++) {
                        int i = rowOff + x;
                        if (bAlpha[i] >= 0.995f) {
                            blur[i] = bpx[i];
                            continue;
                        }
                        float rad = rmax;
                        if (dist != null) {
                            float q = Math.min(1f, dist[i] / rampDist);
                            rad = rmax * (1f - ramp * (1f - q * q * (3f - 2f * q)));
                            if (rad < 0.8f) {
                                blur[i] = prePx[i];
                                continue;
                            }
                        }
                        // Compute in gamma-2.0 approximated linear light (c * c) so bokeh highlights stay bright and creamy rather than muddy
                        float sr2 = 0f, sg2 = 0f, sb2 = 0f, sw = 0f;
                        for (int k = 0; k < TAPS; k++) {
                            int sx = x + Math.round(ux[k] * rad);
                            int sy = y + Math.round(uy[k] * rad);
                            if (sx < 0) sx = 0; else if (sx >= bw) sx = bw - 1;
                            if (sy < 0) sy = 0; else if (sy >= bh) sy = bh - 1;
                            int j = sy * bw + sx;
                            float wt = wgt[j];
                            if (wt <= 0f) {
                                continue;
                            }
                            int c = prePx[j];
                            int cr = (c >> 16) & 255;
                            int cg = (c >> 8) & 255;
                            int cb = c & 255;
                            sr2 += (cr * cr) * wt;
                            sg2 += (cg * cg) * wt;
                            sb2 += (cb * cb) * wt;
                            sw += wt;
                        }
                        if (sw <= 1e-5f) {
                            blur[i] = prePx[i];
                        } else {
                            int r = clamp((float) Math.sqrt(sr2 / sw));
                            int g = clamp((float) Math.sqrt(sg2 / sw));
                            int b = clamp((float) Math.sqrt(sb2 / sw));
                            blur[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
                        }
                    }
                }
            }
            long t3 = System.nanoTime();

            // 4. Full-resolution (W x H) band composite: evaluate the Fast Guided Filter at full 4096x3072 RGB resolution
            int[] bx0 = new int[W], bx1 = new int[W];
            float[] bfx = new float[W];
            int[] mx0 = new int[W], mx1 = new int[W];
            float[] mfx = new float[W];
            for (int x = 0; x < W; x++) {
                float bsx = Math.max(0f, Math.min(bw - 1f, (x + 0.5f) * bw / W - 0.5f));
                bx0[x] = (int) bsx;
                bx1[x] = Math.min(bw - 1, bx0[x] + 1);
                bfx[x] = bsx - bx0[x];

                float msx = Math.max(0f, Math.min(mw - 1f, (x + 0.5f) * mw / W - 0.5f));
                mx0[x] = (int) msx;
                mx1[x] = Math.min(mw - 1, mx0[x] + 1);
                mfx[x] = msx - mx0[x];
            }

            int band = 128;
            int[] row = new int[W * band];
            for (int yb = 0; yb < H; yb += band) {
                int bhBand = Math.min(band, H - yb);
                full.getPixels(row, 0, W, 0, yb, W, bhBand);
                for (int by = 0; by < bhBand; by++) {
                    int y = yb + by;
                    float bsy = Math.max(0f, Math.min(bh - 1f, (y + 0.5f) * bh / H - 0.5f));
                    int by0 = (int) bsy, by1 = Math.min(bh - 1, by0 + 1);
                    float bfy = bsy - by0;

                    float msy = Math.max(0f, Math.min(mh - 1f, (y + 0.5f) * mh / H - 0.5f));
                    int my0 = (int) msy, my1 = Math.min(mh - 1, my0 + 1);
                    float mfy = msy - my0;

                    int mRow0 = my0 * mw, mRow1 = my1 * mw;
                    int bRow0 = by0 * bw, bRow1 = by1 * bw;
                    int rowOffset = by * W;

                    for (int x = 0; x < W; x++) {
                        int p = rowOffset + x;
                        int c = row[p];
                        int cr = (c >> 16) & 255;
                        int cg = (c >> 8) & 255;
                        int cb = c & 255;

                        int m00 = mRow0 + mx0[x], m01 = mRow0 + mx1[x], m10 = mRow1 + mx0[x], m11 = mRow1 + mx1[x];
                        float mf = mfx[x];
                        float bc = bilerp(bC[m00], bC[m01], bC[m10], bC[m11], mf, mfy);
                        float ar = bilerp(aR[m00], aR[m01], aR[m10], aR[m11], mf, mfy);
                        float ag = bilerp(aG[m00], aG[m01], aG[m10], aG[m11], mf, mfy);
                        float ab = bilerp(aB[m00], aB[m01], aB[m10], aB[m11], mf, mfy);

                        float a = refineMatte((ar * cr + ag * cg + ab * cb) * (1f / 255f) + bc, matteLo, matteSpan);
                        if (a >= 0.998f) {
                            continue;
                        }
                        int b00 = bRow0 + bx0[x], b01 = bRow0 + bx1[x], b10 = bRow1 + bx0[x], b11 = bRow1 + bx1[x];
                        float bf = bfx[x];
                        int br = bil(blur[b00] >> 16, blur[b01] >> 16, blur[b10] >> 16, blur[b11] >> 16, bf, bfy);
                        int bg = bil(blur[b00] >> 8, blur[b01] >> 8, blur[b10] >> 8, blur[b11] >> 8, bf, bfy);
                        int bb = bil(blur[b00], blur[b01], blur[b10], blur[b11], bf, bfy);

                        if (a <= 0.002f) {
                            row[p] = 0xFF000000 | (br << 16) | (bg << 8) | bb;
                        } else {
                            float inv = 1f - a;
                            int r = clamp(cr * a + br * inv);
                            int g = clamp(cg * a + bg * inv);
                            int b = clamp(cb * a + bb * inv);
                            row[p] = 0xFF000000 | (r << 16) | (g << 8) | b;
                        }
                    }
                }
                full.setPixels(row, 0, W, 0, yb, W, bhBand);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(jpeg.length);
            full.compress(Bitmap.CompressFormat.JPEG, 100, out);
            full.recycle();
            full = null;
            byte[] bytes = Crop35.withExif(jpeg, out.toByteArray(), W, H, "75", 1.0f, true);
            Log.i(TAG, "blurred " + W + "x" + H + ": person " + String.format("%.1f", coverage * 100) + "% of the picture, radius " + String.format("%.1f", rmax) + " px at " + bw + "x" + bh
                    + " (mask " + mw + "x" + mh + "); decode " + (t1 - t0) / 1000000 + " ms, mask " + (t2 - t1) / 1000000 + " ms, blur " + (t3 - t2) / 1000000 + " ms, total " + (System.nanoTime() - t0) / 1000000 + " ms");
            return bytes;
        } catch (Throwable e) {
            Log.w(TAG, "person blur failed, photo kept as is", e);
            if (full != null && !full.isRecycled()) {
                full.recycle();
            }
            return jpeg;
        }
    }

    /** persist.em.m10r.<key> if set, else the value of the "M10R look" screen, else the default. */
    private static float look(String key, float def) {
        try {
            String v = prop("persist.em.m10r." + key).trim();
            if (v.isEmpty()) {
                String f = essentialmoments.light.LookSettings.get(key);
                v = f == null ? "" : f.trim();
            }
            return v.isEmpty() ? def : Float.parseFloat(v);
        } catch (Throwable e) {
            return def;
        }
    }

    /** Debug: gray PNG of a mask into the app's external files folder em_blur (adb pull it). */
    private static void dumpGray(Context ctx, String name, byte[] data, int w, int h) {
        try {
            int[] px = new int[w * h];
            for (int i = 0; i < px.length; i++) {
                int v = data[i] & 255;
                px[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
            }
            Bitmap bm = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
            File dir = ctx.getExternalFilesDir("em_blur");
            if (dir != null) {
                dir.mkdirs();
                java.io.FileOutputStream os = new java.io.FileOutputStream(new File(dir, name + ".png"));
                bm.compress(Bitmap.CompressFormat.PNG, 100, os);
                os.close();
            }
            bm.recycle();
        } catch (Throwable e) {
            Log.w(TAG, "debug dump failed: " + e);
        }
    }

    /** Gently snaps near-0 and near-1 matte values while preserving continuous alpha along hair and fine edges. */
    private static float refineMatte(float raw, float lo, float span) {
        float t = Math.max(0f, Math.min(1f, (raw - lo) / span));
        return t * t * (3f - 2f * t);
    }

    private static float bilerp(float a, float b, float c, float d, float fx, float fy) {
        return (a * (1f - fx) + b * fx) * (1f - fy) + (c * (1f - fx) + d * fx) * fy;
    }

    private static int bil(int a, int b, int c, int d, float f, float fy) {
        a &= 255; b &= 255; c &= 255; d &= 255;
        return Math.round((a * (1 - f) + b * f) * (1 - fy) + (c * (1 - f) + d * f) * fy);
    }

    private static int clamp(float v) {
        return v < 0f ? 0 : v > 255f ? 255 : (int) (v + 0.5f);
    }

    /**
     * 3-channel diagonal RGB Guided Filter (He et al.).
     * Fits alpha = aR * R + aG * G + aB * B + b in each (2r+1)x(2r+1) window so the coarse NPU mask conforms to real RGB image edges.
     */
    private static float[][] guidedFilterCoeffs(int[] px, float[] p, int w, int h, int r, float eps) {
        int n = w * h;
        float[] ir = new float[n], ig = new float[n], ib = new float[n];
        float[] ir2 = new float[n], ig2 = new float[n], ib2 = new float[n];
        float[] irp = new float[n], igp = new float[n], ibp = new float[n];
        for (int i = 0; i < n; i++) {
            int c = px[i];
            float rv = ((c >> 16) & 255) * (1f / 255f);
            float gv = ((c >> 8) & 255) * (1f / 255f);
            float bv = (c & 255) * (1f / 255f);
            float pv = p[i];
            ir[i] = rv; ig[i] = gv; ib[i] = bv;
            ir2[i] = rv * rv; ig2[i] = gv * gv; ib2[i] = bv * bv;
            irp[i] = rv * pv; igp[i] = gv * pv; ibp[i] = bv * pv;
        }
        float[] meanR = boxFast(ir, w, h, r);
        float[] meanG = boxFast(ig, w, h, r);
        float[] meanB = boxFast(ib, w, h, r);
        float[] meanP = boxFast(p, w, h, r);
        float[] corrR = boxFast(ir2, w, h, r);
        float[] corrG = boxFast(ig2, w, h, r);
        float[] corrB = boxFast(ib2, w, h, r);
        float[] corrRP = boxFast(irp, w, h, r);
        float[] corrGP = boxFast(igp, w, h, r);
        float[] corrBP = boxFast(ibp, w, h, r);

        float[] aR = new float[n], aG = new float[n], aB = new float[n], b = new float[n];
        for (int i = 0; i < n; i++) {
            float mr = meanR[i], mg = meanG[i], mb = meanB[i], mp = meanP[i];
            float vr = Math.max(0f, corrR[i] - mr * mr);
            float vg = Math.max(0f, corrG[i] - mg * mg);
            float vb = Math.max(0f, corrB[i] - mb * mb);
            float denom = vr + vg + vb + eps;
            float ar = (corrRP[i] - mr * mp) / denom;
            float ag = (corrGP[i] - mg * mp) / denom;
            float ab = (corrBP[i] - mb * mp) / denom;
            aR[i] = ar;
            aG[i] = ag;
            aB[i] = ab;
            b[i] = mp - (ar * mr + ag * mg + ab * mb);
        }
        return new float[][]{
                boxFast(aR, w, h, r),
                boxFast(aG, w, h, r),
                boxFast(aB, w, h, r),
                boxFast(b, w, h, r)
        };
    }

    /** O(N) sliding-window separable box filter of a float plane (radius r). */
    private static float[] boxFast(float[] a, int w, int h, int r) {
        float[] t = new float[a.length];
        float[] o = new float[a.length];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            float sum = 0f;
            int cnt = 0;
            for (int k = 0; k <= Math.min(r, w - 1); k++) {
                sum += a[row + k];
                cnt++;
            }
            for (int x = 0; x < w; x++) {
                t[row + x] = sum / cnt;
                int remove = x - r;
                int add = x + r + 1;
                if (remove >= 0) {
                    sum -= a[row + remove];
                    cnt--;
                }
                if (add < w) {
                    sum += a[row + add];
                    cnt++;
                }
            }
        }
        for (int x = 0; x < w; x++) {
            float sum = 0f;
            int cnt = 0;
            for (int k = 0; k <= Math.min(r, h - 1); k++) {
                sum += t[k * w + x];
                cnt++;
            }
            for (int y = 0; y < h; y++) {
                o[y * w + x] = sum / cnt;
                int remove = y - r;
                int add = y + r + 1;
                if (remove >= 0) {
                    sum -= t[remove * w + x];
                    cnt--;
                }
                if (add < h) {
                    sum += t[add * w + x];
                    cnt++;
                }
            }
        }
        return o;
    }

    /**
     * Background-only weighted separable box prefilter of radius r.
     * Ensures each tap in the 128-tap disc gather represents a local area average without ever bleeding foreground pixels into the background.
     */
    private static int[] prefilterBackground(int[] px, float[] bgWeight, int w, int h, int r) {
        int n = w * h;
        int[] tmp = new int[n];
        float[] tmpW = new float[n];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - r), x1 = Math.min(w - 1, x + r);
                float sr = 0f, sg = 0f, sb = 0f, sw = 0f;
                for (int xx = x0; xx <= x1; xx++) {
                    int j = row + xx;
                    float wt = bgWeight[j];
                    if (wt <= 1e-4f) continue;
                    int c = px[j];
                    sr += ((c >> 16) & 255) * wt;
                    sg += ((c >> 8) & 255) * wt;
                    sb += (c & 255) * wt;
                    sw += wt;
                }
                int i = row + x;
                if (sw <= 1e-4f) {
                    tmp[i] = px[i];
                    tmpW[i] = 0f;
                } else {
                    tmp[i] = 0xFF000000 | (clamp(sr / sw) << 16) | (clamp(sg / sw) << 8) | clamp(sb / sw);
                    tmpW[i] = sw / (x1 - x0 + 1);
                }
            }
        }
        int[] out = new int[n];
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - r), y1 = Math.min(h - 1, y + r);
            int row = y * w;
            for (int x = 0; x < w; x++) {
                float sr = 0f, sg = 0f, sb = 0f, sw = 0f;
                for (int yy = y0; yy <= y1; yy++) {
                    int j = yy * w + x;
                    float wt = tmpW[j];
                    if (wt <= 1e-4f) continue;
                    int c = tmp[j];
                    sr += ((c >> 16) & 255) * wt;
                    sg += ((c >> 8) & 255) * wt;
                    sb += (c & 255) * wt;
                    sw += wt;
                }
                int i = row + x;
                if (sw <= 1e-4f) {
                    out[i] = tmp[i];
                } else {
                    out[i] = 0xFF000000 | (clamp(sr / sw) << 16) | (clamp(sg / sw) << 8) | clamp(sb / sw);
                }
            }
        }
        return out;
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
