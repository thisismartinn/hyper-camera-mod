package essentialmoments.bokeh;

import android.content.Context;
import android.graphics.Rect;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.util.Log;
import android.util.Range;
import android.util.SizeF;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import essentialmoments.probe.LensLog;

/**
 * Framing and blur of the lens effects in a BOKEH session, plus native hardware zoom strip detection (tag EMZoom).
 *
 * The system bokeh ignores zoom and crop requests and stays at 1.0x, so the 35mm / 75mm framing (1.5x / 3.4x) is made by the preview stage and by Crop35 on the photo; here
 * only the blur strength is sent. persist.em.zoommode = crop or ratio still sends a crop region or zoom ratio; persist.em.zoom35 / persist.em.zoom75 change the factors. The blur amount is the extension strength
 * (0-100) chosen with a long press on the chip.
 */
public final class LensZoom {
    private static final String TAG = "EMZoom";
    private static float lastFactor;
    private static int lastStrength = -1;
    private static float[] cachedNativeStops;

    private static java.lang.ref.WeakReference<Object> session;
    private static long lastRefresh;

    private LensZoom() {}

    /**
     * Automatically detects the zoom stops of the physical rear hardware cameras only (no in-sensor or digital crop stops like 2x, 4.3x, 8.6x).
     * Override with persist.em.zoomstops (comma-separated, e.g. "0.6,1.0,3.4").
     */
    public static synchronized float[] nativeStops() {
        String override = text("persist.em.zoomstops", "");
        if (!override.isEmpty()) {
            try {
                String[] parts = override.split(",");
                float[] custom = new float[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    custom[i] = Float.parseFloat(parts[i].trim());
                }
                if (custom.length > 0) {
                    return custom;
                }
            } catch (Throwable e) {
                Log.w(TAG, "invalid persist.em.zoomstops=" + override, e);
            }
        }
        if (cachedNativeStops != null) {
            return cachedNativeStops.clone();
        }
        try {
            Context ctx = (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            if (ctx == null) {
                return new float[]{0.6f, 1.0f, read("persist.em.zoom75", 3.4f)};
            }
            CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) {
                return new float[]{0.6f, 1.0f, read("persist.em.zoom75", 3.4f)};
            }
            String logicalId = null;
            CameraCharacteristics logicalChars = null;
            Set<String> physIds = Collections.emptySet();
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    Set<String> p = cc.getPhysicalCameraIds();
                    if (logicalId == null || (p != null && p.size() > physIds.size())) {
                        logicalId = id;
                        logicalChars = cc;
                        physIds = p != null ? p : Collections.<String>emptySet();
                    }
                }
            }
            List<String> targetIds = new ArrayList<>(physIds);
            if (targetIds.isEmpty() && logicalId != null) {
                targetIds.add(logicalId);
            }
            List<Double> eqFocals = new ArrayList<>();
            List<String> validIds = new ArrayList<>();
            double mainEq = 0;
            for (String id : targetIds) {
                try {
                    CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                    double eq = equivFocal(cc);
                    if (eq > 0) {
                        eqFocals.add(eq);
                        validIds.add(id);
                        if (mainEq == 0 || Math.abs(eq - 24.0) < Math.abs(mainEq - 24.0)) {
                            mainEq = eq;
                        }
                    }
                } catch (Throwable e) {
                    Log.w(TAG, "physical camera " + id + " characteristics unreadable: " + e);
                }
            }
            if (mainEq <= 0 || eqFocals.size() < 2) {
                float[] fallback = new float[]{0.6f, 1.0f, read("persist.em.zoom75", 3.4f)};
                cachedNativeStops = fallback;
                Log.i(TAG, "native zoom stops fallback (physical cameras unreadable): " + formatStops(fallback));
                return fallback.clone();
            }
            float minZoom = 0.6f;
            if (logicalChars != null) {
                Range<Float> range = logicalChars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
                if (range != null && range.getLower() != null && range.getLower() > 0f && range.getLower() < 1.0f) {
                    minZoom = Math.round(range.getLower() * 10f) / 10f;
                }
            }
            float satTeleThreshold = readSatTeleLowThreshold();
            List<Float> stops = new ArrayList<>();
            StringBuilder detail = new StringBuilder();
            for (int i = 0; i < eqFocals.size(); i++) {
                double eq = eqFocals.get(i);
                float ratio = (float) (eq / mainEq);
                float stop;
                if (Math.abs(eq - mainEq) < 1.5) {
                    stop = 1.0f;
                } else if (ratio < 1.0f) {
                    stop = Math.max(minZoom, Math.round(ratio * 10f) / 10f);
                } else {
                    stop = Math.round(ratio * 10f) / 10f;
                    // On Xiaomi SAT, a ~75mm (3.2x optical) tele sensor engages only at the SAT lowThreshold (3.4x); below that it crops the 1x main sensor.
                    float teleOverride = read("persist.em.zoom75", satTeleThreshold > 0f ? satTeleThreshold : 3.4f);
                    if (stop >= 3.0f && stop <= 3.5f && teleOverride >= stop && teleOverride <= stop + 0.4f) {
                        stop = teleOverride;
                    }
                }
                stops.add(stop);
                if (detail.length() > 0) {
                    detail.append(", ");
                }
                detail.append("id=").append(validIds.get(i))
                        .append(String.format(Locale.US, "(%.1fmm->%.1fx)", eq, stop));
            }
            Collections.sort(stops);
            List<Float> unique = new ArrayList<>();
            for (Float s : stops) {
                if (unique.isEmpty() || Math.abs(s - unique.get(unique.size() - 1)) >= 0.05f) {
                    unique.add(s);
                }
            }
            float[] result = new float[unique.size()];
            for (int i = 0; i < unique.size(); i++) {
                result[i] = unique.get(i);
            }
            cachedNativeStops = result;
            Log.i(TAG, "detected native hardware zoom stops " + formatStops(result) + " from logical=" + logicalId + " [" + detail + "]");
            return result.clone();
        } catch (Throwable e) {
            Log.w(TAG, "native zoom detection failed, using defaults", e);
            return new float[]{0.6f, 1.0f, read("persist.em.zoom75", 3.4f)};
        }
    }

    /** Boxed Float[] version of nativeStops() for NezhaLensConfig.d1(). */
    public static Float[] nativeStopsBoxed() {
        float[] raw = nativeStops();
        Float[] boxed = new Float[raw.length];
        for (int i = 0; i < raw.length; i++) {
            boxed[i] = Float.valueOf(raw[i]);
        }
        return boxed;
    }

    private static double equivFocal(CameraCharacteristics c) {
        float[] fl = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
        SizeF ss = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
        if (fl == null || fl.length == 0 || fl[0] <= 0 || ss == null || ss.getWidth() <= 0 || ss.getHeight() <= 0) {
            return 0;
        }
        return fl[0] * 43.2666 / Math.hypot(ss.getWidth(), ss.getHeight());
    }

    /** Reads Optical3rdZoomInfo / SingleOpticalZoomInfo lowThreshold from Xiaomi's satsettings.json if accessible. */
    private static float readSatTeleLowThreshold() {
        String[] paths = {"/odm/etc/camera/xiaomi/satsettings.json", "/vendor/etc/camera/xiaomi/satsettings.json"};
        for (String p : paths) {
            try {
                File f = new File(p);
                if (!f.isFile() || !f.canRead()) {
                    continue;
                }
                String json = new String(Files.readAllBytes(f.toPath()), "UTF-8");
                Matcher m = Pattern.compile("(?:Optical3rdZoomInfo|SingleOpticalZoomInfo)[\\s\\S]{0,400}?\"lowThreshold\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").matcher(json);
                if (m.find()) {
                    float val = Float.parseFloat(m.group(1));
                    if (val >= 2.5f && val <= 6.0f) {
                        return val;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return -1f;
    }

    private static String formatStops(float[] stops) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < stops.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(stops[i]);
        }
        return sb.append("]").toString();
    }

    /** Called by the session when the app starts its repeating request: keeps the session so a new blur strength can be applied at once. */
    public static void remember(Object extensionSession) {
        session = new java.lang.ref.WeakReference<>(extensionSession);
    }

    /** Sends the current repeating request again, so request() applies the blur strength chosen on the slider without reopening the camera. */
    public static void refresh() {
        try {
            long now = System.currentTimeMillis();
            if (now - lastRefresh < 120) {
                return;
            }
            lastRefresh = now;
            Object s = session == null ? null : session.get();
            if (s == null) {
                return;
            }
            java.lang.reflect.Field request = s.getClass().getDeclaredField("repeating");
            java.lang.reflect.Field executor = s.getClass().getDeclaredField("repeatingExecutor");
            java.lang.reflect.Field callback = s.getClass().getDeclaredField("repeatingCallback");
            request.setAccessible(true);
            executor.setAccessible(true);
            callback.setAccessible(true);
            Object r = request.get(s);
            if (r == null) {
                return;
            }
            s.getClass().getMethod("setSingleRepeatingRequest", android.hardware.camera2.CaptureRequest.class, java.util.concurrent.Executor.class,
                    android.hardware.camera2.CameraCaptureSession.CaptureCallback.class).invoke(s, r, executor.get(s), callback.get(s));
        } catch (Throwable e) {
            Log.w(TAG, "blur not refreshed", e);
        }
    }

    /** Framing factor of the current lens effect: 1.0 when no effect or no BOKEH session, else 1.5 (35mm) / 3.4 (75mm). */
    public static float factor() {
        try {
            if (ExtType.type() != 2) {
                return 1.0f;
            }
            int effect = LensChip.effect();
            if (effect == 0) {
                return 1.0f;
            }
            return effect == 2 ? read("persist.em.zoom75", 3.4f) : read("persist.em.zoom35", 1.5f);
        } catch (Throwable e) {
            return 1.0f;
        }
    }

    /** Test switch persist.em.test = 1: sends persist.em.testzoom (default 3.4) as zoom ratio and persist.em.teststrength (default 100) to a session of any extension type. */
    private static void test(CaptureRequest.Builder builder) {
        float zoom = read("persist.em.testzoom", 3.4f);
        int strength = (int) read("persist.em.teststrength", 100f);
        builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
        builder.set(CaptureRequest.EXTENSION_STRENGTH, strength);
        if (zoom != lastFactor || strength != lastStrength) {
            lastFactor = zoom;
            lastStrength = strength;
            Log.i(TAG, "test: extension type " + ExtType.type() + " zoom " + zoom + " strength " + strength);
        }
    }

    public static void apply(CaptureRequest.Builder builder) {
        try {
            if ("1".equals(text("persist.em.test", "0"))) {
                test(builder);
                return;
            }
            if (ExtType.type() == 0 && LensChip.effect() == 2) {
                float tele = read("persist.em.zoom75", 3.4f);
                builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, tele);
                if (tele != lastFactor) {
                    lastFactor = tele;
                    Log.i(TAG, "75mm lens effect: tele zoom ratio " + tele + " in the AUTOMATIC session");
                }
                return;
            }
            if (ExtType.type() != 2) {
                return;
            }
            int effect = LensChip.effect();
            float factor = effect == 2 ? read("persist.em.zoom75", 3.4f) : read("persist.em.zoom35", 1.5f);
            String mode = text("persist.em.zoommode", "none");
            if ("none".equals(mode)) {
                // the extension ignores zoom and crop: the framing is made by the preview stage and the photo crop
            } else if ("ratio".equals(mode)) {
                builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, factor);
            } else {
                Rect base = LensLog.lastCrop != null ? LensLog.lastCrop : new Rect(0, 0, 4096, 3072);
                int w = Math.round(base.width() / factor);
                int h = Math.round(base.height() / factor);
                int cx = base.centerX();
                int cy = base.centerY();
                builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, 1.0f);
                builder.set(CaptureRequest.SCALER_CROP_REGION, new Rect(cx - w / 2, cy - h / 2, cx - w / 2 + w, cy - h / 2 + h));
            }
            int strength = LensChip.strength();
            builder.set(CaptureRequest.EXTENSION_STRENGTH, strength);
            if (factor != lastFactor || strength != lastStrength) {
                lastFactor = factor;
                lastStrength = strength;
                Log.i(TAG, "lens effect " + (effect == 2 ? "75mm" : "35mm") + " factor " + factor + " mode " + mode + " blur strength " + strength);
            }
        } catch (Throwable e) {
            Log.w(TAG, "framing not set", e);
        }
    }

    private static float read(String name, float fallback) {
        try {
            String v = text(name, "");
            return v.isEmpty() ? fallback : Float.parseFloat(v);
        } catch (Throwable e) {
            return fallback;
        }
    }

    private static String text(String name, String fallback) {
        try {
            String v = (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
            return v == null || v.isEmpty() ? fallback : v;
        } catch (Throwable e) {
            return fallback;
        }
    }
}
