package essentialmoments.texture;

import android.content.Context;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Which renderer an M10R photo gets (tag EMFull). Patch 90 asks enabled(style) at the start of MomentBridge.render and hands the call to render() here.
 *
 * The port's own save path (MomentBridge, the "LM" rework) runs the M10R look through LegacyQuality: the distilled style models without the original film-input, tone, quality and
 * dynamic-range stages. The original author's chain is still in the APK as LegendaryPostProcessor.processOriginal (the other published port of the same author calls exactly this as its
 * process()): film input, scene white balance, the native style models (M9 branch), warm original filter, film denoise, B43 tone, Leica quality, dynamic range, watermark.
 *
 *   persist.em.m10rfull = 1   the full M9 chain (FullM9Engine: ONNX style graphs, texture recovery), the heaviest and slowest
 *   persist.em.native   = 0   turns the original native chain off (default on): M10R goes back to LegacyQuality
 *
 * Both fall back to LegacyQuality when they throw or return nothing, so a photo is never lost.
 */
public final class M10rFull {
    private static final String TAG = "EMFull";
    private static final String POST = "com.codex.leicaapp.LegendaryPostProcessor";

    private M10rFull() {}

    /** True for the M10R style (4) when one of the two alternative renderers is on. */
    public static boolean enabled(int style) {
        if (style != 4) {
            return false;
        }
        return full() || nativeChain();
    }

    private static boolean full() {
        return "1".equals(property("persist.em.m10rfull"));
    }

    private static boolean nativeChain() {
        return !"0".equals(property("persist.em.native"));
    }

    public static byte[] render(Context context, byte[] jpeg, Object shot, int[] choice) throws Exception {
        long start = System.nanoTime();
        if (full()) {
            try {
                Method m = Class.forName("com.codex.fullm9.FullM9Engine").getMethod("render", Context.class, byte[].class, Object.class, int[].class);
                byte[] out = (byte[]) m.invoke(null, context, jpeg, shot, choice);
                if (out != null && out.length > 0) {
                    Log.i(TAG, "full M9 chain done in " + ms(start) + " ms, " + jpeg.length + " -> " + out.length + " bytes");
                    return out;
                }
                Log.w(TAG, "full M9 chain returned nothing, using the M10R style models");
            } catch (InvocationTargetException e) {
                Log.w(TAG, "full M9 chain failed after " + ms(start) + " ms, using the M10R style models", e.getCause());
            } catch (Throwable e) {
                Log.w(TAG, "full M9 chain unavailable, using the M10R style models", e);
            }
        } else {
            byte[] out = original(jpeg, shot, start);
            if (out != null) {
                return out;
            }
        }
        return legacy(context, jpeg, shot, choice);
    }

    /** The original chain in M9 mode; the mode flag is put back afterwards because the camera session code reads it too. Returns null when the chain did not produce a new picture. */
    private static byte[] original(byte[] jpeg, Object shot, long start) {
        Class<?> post = null;
        Field mode = null;
        boolean previous = false;
        boolean changed = false;
        try {
            post = Class.forName(POST);
            mode = post.getDeclaredField("useM3");
            mode.setAccessible(true);
            previous = mode.getBoolean(null);
            post.getMethod("setMode", String.class).invoke(null, "M9");
            changed = true;
            Method m = post.getMethod("processOriginal", byte[].class, Object.class);
            byte[] out = (byte[]) m.invoke(null, jpeg, shot);
            if (out != null && out.length > 0 && out != jpeg) {
                Log.i(TAG, "original native chain (M9) done in " + ms(start) + " ms, " + jpeg.length + " -> " + out.length + " bytes");
                return out;
            }
            Log.w(TAG, "original native chain kept the source picture after " + ms(start) + " ms, using the M10R style models");
        } catch (InvocationTargetException e) {
            Log.w(TAG, "original native chain failed after " + ms(start) + " ms, using the M10R style models", e.getCause());
        } catch (Throwable e) {
            Log.w(TAG, "original native chain unavailable, using the M10R style models", e);
        } finally {
            if (changed) {
                try {
                    post.getMethod("setMode", String.class).invoke(null, previous ? "M3" : "M9");
                } catch (Throwable ignored) {
                    // mode stays M9
                }
            }
        }
        return null;
    }

    private static byte[] legacy(Context context, byte[] jpeg, Object shot, int[] choice) throws Exception {
        try {
            Method legacy = Class.forName("com.codex.fullm9.LegacyQuality").getMethod("render", Context.class, byte[].class, Object.class, int[].class);
            return (byte[]) legacy.invoke(null, context, jpeg, shot, choice);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw e;
        }
    }

    private static long ms(long start) {
        return (System.nanoTime() - start) / 1000000;
    }

    private static String property(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
        } catch (Throwable e) {
            return "";
        }
    }
}
