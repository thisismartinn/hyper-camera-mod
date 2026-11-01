package essentialmoments.probe;

import android.hardware.camera2.CaptureResult;
import android.graphics.Rect;
import android.util.Log;

/** Diagnostic only: logs (tag EMLens) zoom ratio, focal length, crop region and active physical camera of capture results, at most twice a second. */
public final class LensLog {
    private static final String TAG = "EMLens";
    private static long last;
    /** Crop region of the latest result: the coordinate space the session works in (used by the lens effect crop). */
    public static volatile Rect lastCrop;

    private LensLog() {}

    public static void log(CaptureResult r) {
        try {
            if (r == null) {
                return;
            }
            essentialmoments.stock.CapsFake.healthy();
            Rect seen = r.get(CaptureResult.SCALER_CROP_REGION);
            if (seen != null && seen.width() > 0) {
                lastCrop = seen;
            }
            long now = System.currentTimeMillis();
            if (now - last < 500) {
                return;
            }
            last = now;
            Float zoom = r.get(CaptureResult.CONTROL_ZOOM_RATIO);
            Float focal = r.get(CaptureResult.LENS_FOCAL_LENGTH);
            Rect crop = r.get(CaptureResult.SCALER_CROP_REGION);
            String physical = null;
            try {
                physical = r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
            } catch (Throwable ignored) {
                // key not present in extension results
            }
            Integer strength = null;
            try {
                strength = r.get(CaptureResult.EXTENSION_STRENGTH);
            } catch (Throwable ignored) {
                // key not present in extension results
            }
            Log.i(TAG, "extType=" + essentialmoments.bokeh.ExtType.type() + " zoomRatio=" + zoom + " focalLength=" + focal + " crop=" + crop + " physical=" + physical + " strength=" + strength);
        } catch (Throwable e) {
            Log.w(TAG, "log failed", e);
        }
    }
}
