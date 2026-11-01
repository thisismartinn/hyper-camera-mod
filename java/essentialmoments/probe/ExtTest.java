package essentialmoments.probe;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraExtensionCharacteristics;
import android.hardware.camera2.CameraExtensionSession;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.ExtensionSessionConfiguration;
import android.hardware.camera2.params.OutputConfiguration;
import android.media.ImageReader;
import android.util.Log;
import android.util.Size;
import android.view.Surface;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Diagnostic only (tag EMExtTest): opens one extension session on any camera id the app can open, in its own session next to the camera app's, and logs what the camera applies.
 *
 * Switched on by persist.em.probeopen = a camera id (for example 3), type from persist.em.probetype (default 2 = BOKEH), zoom from persist.em.testzoom (default 3.4), blur from
 * persist.em.teststrength (default 100). It runs six seconds after the app starts and closes itself after five seconds. Everything is logged, nothing is shown.
 */
public final class ExtTest {
    private static final String TAG = "EMExtTest";

    private ExtTest() {}

    public static String text(String name, String fallback) {
        try {
            String v = (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
            return v == null || v.isEmpty() ? fallback : v;
        } catch (Throwable e) {
            return fallback;
        }
    }

    public static void openAndRun(final Context context, final String id) {
        final int type = parse(text("persist.em.probetype", "2"), 2);
        final float zoom = parseF(text("persist.em.testzoom", "3.4"), 3.4f);
        final int strength = parse(text("persist.em.teststrength", "100"), 100);
        final ExecutorService executor = Executors.newSingleThreadExecutor();
        Log.i(TAG, "open camera " + id + " extension type " + type + " zoom " + zoom + " strength " + strength);
        try {
            final CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            final CameraExtensionCharacteristics ec = cm.getCameraExtensionCharacteristics(id);
            Log.i(TAG, "camera " + id + " supported extensions " + ec.getSupportedExtensions());
            if (!ec.getSupportedExtensions().contains(type)) {
                Log.w(TAG, "camera " + id + " does not offer extension type " + type + ": stop");
                executor.shutdown();
                return;
            }
            cm.openCamera(id, executor, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice device) {
                    Log.i(TAG, "camera " + id + " opened");
                    session(device, ec, type, zoom, strength, executor);
                }

                @Override
                public void onDisconnected(CameraDevice device) {
                    Log.w(TAG, "camera " + id + " disconnected");
                    device.close();
                    executor.shutdown();
                }

                @Override
                public void onError(CameraDevice device, int error) {
                    Log.w(TAG, "camera " + id + " open error " + error);
                    device.close();
                    executor.shutdown();
                }
            });
        } catch (Throwable e) {
            Log.w(TAG, "camera " + id + " cannot be opened: " + e);
            executor.shutdown();
        }
    }

    private static void session(final CameraDevice device, CameraExtensionCharacteristics ec, final int type, final float zoom, final int strength, final ExecutorService executor) {
        try {
            List<Size> previews = ec.getExtensionSupportedSizes(type, SurfaceTexture.class);
            List<Size> jpegs = ec.getExtensionSupportedSizes(type, ImageFormat.JPEG);
            Log.i(TAG, "sizes preview=" + previews + " jpeg=" + jpegs);
            if (previews.isEmpty() || jpegs.isEmpty()) {
                Log.w(TAG, "no sizes: stop");
                device.close();
                executor.shutdown();
                return;
            }
            Size p = previews.get(0);
            Size j = jpegs.get(0);
            final SurfaceTexture texture = new SurfaceTexture(0);
            texture.setDefaultBufferSize(p.getWidth(), p.getHeight());
            final Surface preview = new Surface(texture);
            final ImageReader reader = ImageReader.newInstance(j.getWidth(), j.getHeight(), ImageFormat.JPEG, 1);
            List<OutputConfiguration> outputs = new ArrayList<>();
            outputs.add(new OutputConfiguration(preview));
            outputs.add(new OutputConfiguration(reader.getSurface()));
            final Runnable cleanup = new Runnable() {
                @Override
                public void run() {
                    try {
                        device.close();
                    } catch (Throwable ignored) {
                        // already closed
                    }
                    preview.release();
                    texture.release();
                    reader.close();
                    executor.shutdown();
                    Log.i(TAG, "closed");
                }
            };
            ExtensionSessionConfiguration config = new ExtensionSessionConfiguration(type, outputs, executor, new CameraExtensionSession.StateCallback() {
                @Override
                public void onConfigured(CameraExtensionSession s) {
                    Log.i(TAG, "configured");
                    try {
                        CaptureRequest.Builder b = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        b.addTarget(preview);
                        b.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
                        try {
                            b.set(CaptureRequest.EXTENSION_STRENGTH, strength);
                        } catch (Throwable ignored) {
                            // key not supported
                        }
                        s.setRepeatingRequest(b.build(), executor, new CameraExtensionSession.ExtensionCaptureCallback() {
                            private int n;

                            @Override
                            public void onCaptureResultAvailable(CameraExtensionSession session, CaptureRequest request, TotalCaptureResult r) {
                                if (n++ % 10 != 0) {
                                    return;
                                }
                                String physical = null;
                                try {
                                    physical = r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
                                } catch (Throwable ignored) {
                                    // not in extension results
                                }
                                Log.i(TAG, "result zoomRatio=" + r.get(CaptureResult.CONTROL_ZOOM_RATIO) + " focalLength=" + r.get(CaptureResult.LENS_FOCAL_LENGTH) + " crop="
                                        + r.get(CaptureResult.SCALER_CROP_REGION) + " physical=" + physical);
                            }
                        });
                    } catch (Throwable e) {
                        Log.w(TAG, "request failed: " + e);
                    }
                }

                @Override
                public void onConfigureFailed(CameraExtensionSession s) {
                    Log.w(TAG, "configure failed");
                    cleanup.run();
                }

                @Override
                public void onClosed(CameraExtensionSession s) {
                    Log.i(TAG, "session closed");
                }
            });
            device.createExtensionSession(config);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Thread.sleep(5000);
                    } catch (InterruptedException ignored) {
                        // stop waiting
                    }
                    cleanup.run();
                }
            }, "EMExtTestClose").start();
        } catch (CameraAccessException e) {
            Log.w(TAG, "session failed: " + e);
            device.close();
            executor.shutdown();
        } catch (Throwable e) {
            Log.w(TAG, "session failed: " + e);
            device.close();
            executor.shutdown();
        }
    }

    private static int parse(String v, int d) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Throwable e) {
            return d;
        }
    }

    private static float parseF(String v, float d) {
        try {
            return Float.parseFloat(v.trim());
        } catch (Throwable e) {
            return d;
        }
    }
}
