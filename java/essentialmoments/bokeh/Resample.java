package essentialmoments.bokeh;

import android.graphics.Bitmap;

/** Lanczos-3 resampling of an opaque bitmap, in two separable passes on all processors. Used to bring the 35mm crop back to the size of the camera's photo (tag EMCrop). */
final class Resample {
    private static final int TAPS = 6;

    private Resample() {}

    private static float lanczos(float x) {
        if (x < 0) {
            x = -x;
        }
        if (x < 1e-6f) {
            return 1f;
        }
        if (x >= 3f) {
            return 0f;
        }
        float px = (float) (Math.PI * x);
        return (float) (3.0 * Math.sin(px) * Math.sin(px / 3.0) / ((double) px * px));
    }

    /** Index of the first source pixel and the TAPS weights of every destination pixel along one axis. */
    private static void weights(int srcSize, int dstSize, int[] first, float[] w) {
        float scale = (float) srcSize / dstSize;
        for (int d = 0; d < dstSize; d++) {
            float centre = (d + 0.5f) * scale - 0.5f;
            int left = (int) Math.floor(centre) - 2;
            first[d] = left;
            float sum = 0f;
            for (int k = 0; k < TAPS; k++) {
                float v = lanczos(centre - (left + k));
                w[d * TAPS + k] = v;
                sum += v;
            }
            for (int k = 0; k < TAPS; k++) {
                w[d * TAPS + k] /= sum;
            }
        }
    }

    private static void parallel(int rows, final RowTask task) throws InterruptedException {
        int n = Math.max(1, Math.min(Runtime.getRuntime().availableProcessors(), 8));
        Thread[] threads = new Thread[n];
        final int chunk = (rows + n - 1) / n;
        for (int i = 0; i < n; i++) {
            final int from = i * chunk;
            final int to = Math.min(rows, from + chunk);
            threads[i] = new Thread(new Runnable() {
                @Override
                public void run() {
                    task.run(from, to);
                }
            }, "EMResample" + i);
            threads[i].start();
        }
        for (Thread t : threads) {
            t.join();
        }
    }

    private interface RowTask {
        void run(int from, int to);
    }

    static Bitmap lanczos(Bitmap src, final int dw, final int dh) throws InterruptedException {
        final int sw = src.getWidth();
        final int sh = src.getHeight();
        final int[] in = new int[sw * sh];
        src.getPixels(in, 0, sw, 0, 0, sw, sh);

        final int[] fx = new int[dw];
        final float[] wx = new float[dw * TAPS];
        weights(sw, dw, fx, wx);
        final int[] fy = new int[dh];
        final float[] wy = new float[dh * TAPS];
        weights(sh, dh, fy, wy);

        // horizontal pass: sh rows of dw pixels
        final int[] mid = new int[dw * sh];
        parallel(sh, new RowTask() {
            @Override
            public void run(int from, int to) {
                for (int y = from; y < to; y++) {
                    int row = y * sw;
                    for (int x = 0; x < dw; x++) {
                        float r = 0, g = 0, b = 0;
                        int left = fx[x];
                        for (int k = 0; k < TAPS; k++) {
                            int sx = left + k;
                            sx = sx < 0 ? 0 : (sx >= sw ? sw - 1 : sx);
                            int p = in[row + sx];
                            float wk = wx[x * TAPS + k];
                            r += wk * ((p >> 16) & 0xFF);
                            g += wk * ((p >> 8) & 0xFF);
                            b += wk * (p & 0xFF);
                        }
                        mid[y * dw + x] = 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
                    }
                }
            }
        });

        // vertical pass: dh rows of dw pixels
        final int[] out = new int[dw * dh];
        parallel(dh, new RowTask() {
            @Override
            public void run(int from, int to) {
                for (int y = from; y < to; y++) {
                    int top = fy[y];
                    for (int x = 0; x < dw; x++) {
                        float r = 0, g = 0, b = 0;
                        for (int k = 0; k < TAPS; k++) {
                            int sy = top + k;
                            sy = sy < 0 ? 0 : (sy >= sh ? sh - 1 : sy);
                            int p = mid[sy * dw + x];
                            float wk = wy[y * TAPS + k];
                            r += wk * ((p >> 16) & 0xFF);
                            g += wk * ((p >> 8) & 0xFF);
                            b += wk * (p & 0xFF);
                        }
                        out[y * dw + x] = 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
                    }
                }
            }
        });
        return Bitmap.createBitmap(out, dw, dh, Bitmap.Config.ARGB_8888);
    }

    private static int clamp(float v) {
        int i = (int) (v + 0.5f);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
