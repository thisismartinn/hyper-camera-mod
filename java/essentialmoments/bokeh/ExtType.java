package essentialmoments.bokeh;

import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraExtensionCharacteristics;
import android.util.Log;
import android.util.Size;

import java.util.List;

/**
 * Test switch for the system camera extension used by the Legend session (tag EMBokeh).
 *
 * The port always opens extension type 0 (AUTOMATIC). With the system property "persist.em.bokeh" set to "1" the session is opened as extension type 2 (BOKEH) when the
 * camera supports it, to find out whether the system's own depth-of-field processing works for a third-party app. The supported sizes of that extension are logged.
 */
public final class ExtType {
    private static final String TAG = "EMBokeh";
    private static final int AUTOMATIC = 0;
    private static final int BOKEH = 2;

    private ExtType() {}

    public static int pick(CameraExtensionCharacteristics characteristics) {
        try {
            String flag = property("persist.em.bokeh");
            List<Integer> supported = characteristics.getSupportedExtensions();
            Log.i(TAG, "persist.em.bokeh=" + flag + " supported extensions=" + supported);
            if (!"1".equals(flag) || !supported.contains(BOKEH)) {
                return AUTOMATIC;
            }
            List<Size> preview = characteristics.getExtensionSupportedSizes(BOKEH, SurfaceTexture.class);
            List<Size> jpeg = characteristics.getExtensionSupportedSizes(BOKEH, ImageFormat.JPEG);
            Log.i(TAG, "BOKEH preview sizes=" + preview + " jpeg sizes=" + jpeg);
            Log.i(TAG, "BOKEH request keys=" + characteristics.getAvailableCaptureRequestKeys(BOKEH));
            return BOKEH;
        } catch (Throwable e) {
            Log.w(TAG, "extension type probe failed", e);
            return AUTOMATIC;
        }
    }

    private static String property(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "0");
        } catch (Throwable e) {
            Log.w(TAG, "property " + name + " unreadable", e);
            return "0";
        }
    }
}
