package essentialmoments.light;

import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.params.SessionConfiguration;
import android.util.Log;

import java.lang.reflect.InvocationTargetException;

import essentialmoments.probe.ExtTest;

/**
 * Lean build (base = the lighter port): the stock camera creates its capture session with CameraDevice.createCaptureSession(SessionConfiguration) and never reaches the port's own
 * session code (SoftwareRaw.createSession, which opens the Legend extension session). The previous base redirected the two stock call sites to it; so does this. In Legend mode
 * (com.android.camera.module.Z.a == 0x100) the session is made by SoftwareRaw.createSession, so the BOKEH extension (lens effects), the viewfinder look stage and the result logs work.
 * persist.em.session = stock keeps the plain stock session. Any failure before the session exists falls back to the stock call.
 */
public final class Session {
    private static final String TAG = "EMSession";

    private Session() {}

    public static void create(CameraDevice device, SessionConfiguration config) throws CameraAccessException {
        if (useExtension()) {
            try {
                Class.forName("com.codex.leicaapp.SoftwareRaw").getMethod("createSession", CameraDevice.class, SessionConfiguration.class).invoke(null, device, config);
                Log.i(TAG, "Legend session made by the port (extension session)");
                return;
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof CameraAccessException) {
                    throw (CameraAccessException) cause;
                }
                Log.w(TAG, "port session failed, stock session", cause);
            } catch (Throwable e) {
                Log.w(TAG, "port session unavailable, stock session", e);
            }
        }
        Log.i(TAG, "stock capture session");
        device.createCaptureSession(config);
    }

    private static boolean useExtension() {
        try {
            if ("stock".equals(ExtTest.text("persist.em.session", "").trim())) {
                return false;
            }
            return Class.forName("com.android.camera.module.Z").getField("a").getInt(null) == 0x100;
        } catch (Throwable e) {
            return false;
        }
    }
}
