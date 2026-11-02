package essentialmoments.stock;

import android.hardware.camera2.CameraCharacteristics;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Built-in camera capability data for the stock Lens effects UI of Legend mode (tag EMCaps).
 *
 * The stock button, panel and aperture ruler appear only when the camera reports two vendor records (portrait bokeh and legendMode.capsInfo) that a third-party app does not
 * receive. Instead of faking the binary records, the parsed result is built directly: the capability object of the camera (class l9.h) caches it in field W5 and the Legend
 * check m2 caches its answer in m7, so install() fills both before either is used (patch 89 calls it at the start of l9.h.o() and l9.i.m2()). The Legend part is two lenses:
 * 35mm (stock option "7") and 75mm (option "3", tele from 3.4x), with the apertures of the ruler and a default aperture per option. Switch off with persist.em.caps = 0.
 *
 * Crash-loop breaker: every start that installs the data counts in the preferences "em_caps" (key starts); the first live preview result (LensLog) resets it. When two starts in a row
 * never reached a preview the data is blocked (key blocked) and the camera runs as before; persist.em.caps = force ignores the block.
 */
public final class CapsFake {
    private static final String TAG = "EMCaps";
    private static volatile boolean active;
    private static boolean logged;
    private static boolean entered;
    private static boolean skipLogged;
    private static Boolean allowed;
    private static boolean healthyMarked;

    private CapsFake() {}

    /** True when the built-in capability data is in use (the stock Lens effects UI replaces the chip and the slider). */
    public static boolean active() {
        return active && !"0".equals(caps());
    }

    private static android.content.SharedPreferences prefs() {
        try {
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            return ((android.content.Context) app).getSharedPreferences("em_caps", android.content.Context.MODE_PRIVATE);
        } catch (Throwable e) {
            return null;
        }
    }

    private static synchronized boolean allowed() {
        if (allowed == null) {
            allowed = Boolean.TRUE;
            android.content.SharedPreferences p = prefs();
            if (p != null && !"force".equals(caps())) {
                if (p.getBoolean("blocked", false)) {
                    allowed = Boolean.FALSE;
                    Log.w(TAG, "built-in capabilities blocked: two starts in a row did not reach a preview (persist.em.caps=force tries again)");
                } else if (p.getInt("starts", 0) >= 2) {
                    p.edit().putBoolean("blocked", true).commit();
                    allowed = Boolean.FALSE;
                    Log.w(TAG, "built-in capabilities switched off: two starts in a row did not reach a preview");
                } else {
                    p.edit().putInt("starts", p.getInt("starts", 0) + 1).commit();
                }
            } else if (p != null) {
                p.edit().putBoolean("blocked", false).putInt("starts", 1).commit();
            }
        }
        return allowed.booleanValue();
    }

    /** Called with the first live preview result of a process: the start worked, so the crash counter is reset. */
    public static synchronized void healthy() {
        if (healthyMarked) {
            return;
        }
        healthyMarked = true;
        android.content.SharedPreferences p = prefs();
        if (p != null && active) {
            p.edit().putInt("starts", 0).commit();
        }
    }

    public static void install(Object caps) {
        try {
            if (!entered) {
                entered = true;
                Log.i(TAG, "install called, persist.em.caps=" + caps());
            }
            if (caps == null || "0".equals(caps()) || !allowed()) {
                return;
            }
            CameraCharacteristics characteristics = (CameraCharacteristics) caps.getClass().getField("d").get(caps);
            Integer facing = characteristics == null ? null : characteristics.get(CameraCharacteristics.LENS_FACING);
            if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) {
                if (!skipLogged) {
                    skipLogged = true;
                    Log.i(TAG, "skipped: lens facing " + facing);
                }
                return;
            }
            Field cache = caps.getClass().getField("W5");
            if (cache.get(caps) == null) {
                cache.set(caps, build());
            }
            // CvLens version (l9.h.t() caches it in J2): the stock lens list is built by the Legend branch only when it is 4; the parser derives 4 from the real record, which is missing here
            Field version = caps.getClass().getField("J2");
            if (version.get(caps) == null) {
                version.set(caps, Byte.valueOf((byte) 4));
            }
            Field legend = caps.getClass().getField("m7");
            if (!Boolean.TRUE.equals(legend.get(caps))) {
                legend.set(caps, Boolean.TRUE);
            }
            active = true;
            if (!logged) {
                logged = true;
                Log.i(TAG, "built-in Legend lens capabilities installed (35mm = option 7, 75mm = option 3)");
            }
        } catch (Throwable e) {
            Log.w(TAG, "capabilities not installed", e);
        }
    }

    private static Object build() throws Exception {
        Class<?> a = Class.forName("sh.a");
        Object caps = allocate(a);
        a.getField("n").setInt(caps, 0x5c);
        a.getField("o").setInt(caps, 0x7e);
        a.getField("g").setFloat(caps, 1.0f);
        a.getField("h").set(caps, new ArrayList<Object>());
        ArrayList<Object> lenses = new ArrayList<>();
        lenses.add(lens(35f, 7, 0f, 0f, 2.0f));
        lenses.add(lens(75f, 3, 3.4f, 4.3f, 2.0f));
        a.getField("i").set(caps, lenses);
        return caps;
    }

    private static Object lens(float focal, int mode, float zoomStart, float zoomEnd, float defaultAperture) throws Exception {
        Class<?> b = Class.forName("sh.b");
        Object lens = b.getDeclaredConstructor().newInstance();
        b.getField("c").setFloat(lens, focal);
        b.getField("e").setInt(lens, 1);
        b.getField("a").setFloat(lens, zoomStart);
        b.getField("b").setFloat(lens, zoomEnd);
        ArrayList<Integer> modes = new ArrayList<>();
        modes.add(mode);
        b.getField("f").set(lens, modes);
        ArrayList<Float> apertures = new ArrayList<>();
        for (float f : new float[] {1.0f, 1.2f, 1.4f, 1.8f, 2.0f, 2.8f, 4.0f, 5.6f, 8.0f, 11.0f, 16.0f}) {
            apertures.add(f);
        }
        b.getField("h").set(lens, apertures);
        // sh.b.i is the default aperture map (option -> f-number): the aperture component looks its default up by the current lens option, 1000 (no lens effect) included
        HashMap<Integer, Float> defaults = new HashMap<>();
        defaults.put(1000, 1.4f);
        defaults.put(mode, defaultAperture);
        b.getField("i").set(lens, defaults);
        return lens;
    }

    /** sh.a has no constructor left after shrinking, so the object is allocated without one. */
    private static Object allocate(Class<?> c) throws Exception {
        try {
            return c.getDeclaredConstructor().newInstance();
        } catch (NoSuchMethodException e) {
            Class<?> unsafe = Class.forName("sun.misc.Unsafe");
            Field the = unsafe.getDeclaredField("theUnsafe");
            the.setAccessible(true);
            Method allocate = unsafe.getMethod("allocateInstance", Class.class);
            return allocate.invoke(the.get(null), c);
        }
    }

    /** persist.em.caps: "0" off, "1" on, "force" ignores the crash-loop block. Unset: on in the compat port (which has com.codex.lmport.MomentBridge), off in the lighter port. */
    /** True in the lighter port (no com.codex.lmport.MomentBridge): the stock aperture ruler drives the blur strength even without the built-in capability data. */
    public static boolean lighterPort() {
        try {
            Class.forName("com.codex.lmport.MomentBridge");
            return false;
        } catch (Throwable e) {
            return true;
        }
    }

    private static String caps() {
        String v = property("persist.em.caps", "");
        if (v != null && !v.isEmpty()) {
            return v;
        }
        try {
            Class.forName("com.codex.lmport.MomentBridge");
            return "1";
        } catch (Throwable e) {
            return "0";
        }
    }

    private static String property(String name, String fallback) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, fallback);
        } catch (Throwable e) {
            return fallback;
        }
    }
}
