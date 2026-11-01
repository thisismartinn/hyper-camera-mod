package essentialmoments.probe;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CaptureResult;
import android.hardware.camera2.DngCreator;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Surface;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Diagnostic only (tag EMRaw): can this app get a RAW frame from a normal (not extension) camera session, and what does it contain.
 *
 * Switched on by persist.em.proberaw = a camera id (0 = the logical main camera). With persist.em.rawphys = a physical id (4 = the 75mm lens) the RAW stream is taken from that
 * physical camera of the logical camera. It opens its own camera session, so the camera app's own preview on that id is interrupted: start the camera app, wait for this to run
 * (12 seconds after the app starts, persist.em.rawdelay in milliseconds), read the log and restart the app. It logs the RAW sizes, the sensor description, one frame (sizes, value statistics) and writes
 * a DNG into the app's external files folder (the path is logged). Nothing is shown.
 */
public final class RawTest {
    private static final String TAG = "EMRaw";

    private RawTest() {}

    public static void run(final Context context, final String id) {
        final String phys = ExtTest.text("persist.em.rawphys", "");
        final HandlerThread thread = new HandlerThread("EMRaw");
        thread.start();
        final Handler handler = new Handler(thread.getLooper());
        final Executor executor = new Executor() {
            @Override
            public void execute(Runnable r) {
                handler.post(r);
            }
        };
        try {
            final CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            final CameraCharacteristics cc = cm.getCameraCharacteristics(id);
            StreamConfigurationMap map = cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            int[] caps = cc.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
            Log.i(TAG, "camera " + id + " capabilities=" + Arrays.toString(caps) + " physical=" + phys);
            Size raw = null;
            if (map != null) {
                Log.i(TAG, "RAW_SENSOR sizes " + Arrays.toString(map.getOutputSizes(ImageFormat.RAW_SENSOR)) + " RAW10 " + Arrays.toString(map.getOutputSizes(ImageFormat.RAW10))
                        + " RAW_PRIVATE " + Arrays.toString(map.getOutputSizes(ImageFormat.RAW_PRIVATE)));
                Size[] sizes = map.getOutputSizes(ImageFormat.RAW_SENSOR);
                if (sizes != null) {
                    for (Size s : sizes) {
                        if ((long) s.getWidth() * s.getHeight() <= 16000000L && (raw == null || (long) s.getWidth() * s.getHeight() > (long) raw.getWidth() * raw.getHeight())) {
                            raw = s;
                        }
                    }
                }
            }
            if (raw == null) {
                Log.w(TAG, "camera " + id + " offers no RAW_SENSOR size up to 16 MP: stop");
                thread.quitSafely();
                return;
            }
            Log.i(TAG, "sensor cfa=" + cc.get(CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT) + " white=" + cc.get(CameraCharacteristics.SENSOR_INFO_WHITE_LEVEL) + " black="
                    + cc.get(CameraCharacteristics.SENSOR_BLACK_LEVEL_PATTERN) + " active=" + cc.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE));
            final Size rawSize = raw;
            cm.openCamera(id, executor, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice device) {
                    Log.i(TAG, "camera " + id + " opened, RAW size " + rawSize);
                    session(context, device, cc, rawSize, phys, executor, handler, thread);
                }

                @Override
                public void onDisconnected(CameraDevice device) {
                    Log.w(TAG, "disconnected");
                    device.close();
                    thread.quitSafely();
                }

                @Override
                public void onError(CameraDevice device, int error) {
                    Log.w(TAG, "open error " + error);
                    device.close();
                    thread.quitSafely();
                }
            });
        } catch (Throwable e) {
            Log.w(TAG, "cannot start: " + e);
            thread.quitSafely();
        }
    }

    private static void session(final Context context, final CameraDevice device, final CameraCharacteristics cc, final Size rawSize, final String phys, final Executor executor,
            final Handler handler, final HandlerThread thread) {
        try {
            final SurfaceTexture texture = new SurfaceTexture(0);
            texture.setDefaultBufferSize(1440, 1080);
            final Surface preview = new Surface(texture);
            final ImageReader reader = ImageReader.newInstance(rawSize.getWidth(), rawSize.getHeight(), ImageFormat.RAW_SENSOR, 2);
            final Object lock = new Object();
            final TotalCaptureResult[] result = new TotalCaptureResult[1];
            final Image[] image = new Image[1];
            final boolean[] done = new boolean[1];
            final Runnable finish = new Runnable() {
                @Override
                public void run() {
                    synchronized (lock) {
                        if (done[0] || result[0] == null || image[0] == null) {
                            return;
                        }
                        done[0] = true;
                        try {
                            report(context, cc, result[0], image[0]);
                        } catch (Throwable e) {
                            Log.w(TAG, "report failed: " + e);
                        }
                    }
                }
            };
            reader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
                @Override
                public void onImageAvailable(ImageReader r) {
                    Image im = r.acquireNextImage();
                    if (im == null) {
                        return;
                    }
                    synchronized (lock) {
                        if (image[0] == null) {
                            image[0] = im;
                        } else {
                            im.close();
                        }
                    }
                    finish.run();
                }
            }, handler);
            OutputConfiguration rawOut = new OutputConfiguration(reader.getSurface());
            if (phys != null && !phys.isEmpty()) {
                rawOut.setPhysicalCameraId(phys);
            }
            List<OutputConfiguration> outputs = new ArrayList<>();
            outputs.add(new OutputConfiguration(preview));
            outputs.add(rawOut);
            final Runnable cleanup = new Runnable() {
                @Override
                public void run() {
                    synchronized (lock) {
                        if (image[0] != null) {
                            image[0].close();
                            image[0] = null;
                        }
                    }
                    try {
                        device.close();
                    } catch (Throwable ignored) {
                        // closed already
                    }
                    reader.close();
                    preview.release();
                    texture.release();
                    thread.quitSafely();
                    Log.i(TAG, "closed");
                }
            };
            device.createCaptureSession(new SessionConfiguration(SessionConfiguration.SESSION_REGULAR, outputs, executor, new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(final CameraCaptureSession s) {
                    Log.i(TAG, "session configured");
                    try {
                        CaptureRequest.Builder b = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        b.addTarget(preview);
                        s.setRepeatingRequest(b.build(), null, handler);
                        handler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    CaptureRequest.Builder c = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
                                    c.addTarget(reader.getSurface());
                                    s.capture(c.build(), new CameraCaptureSession.CaptureCallback() {
                                        @Override
                                        public void onCaptureCompleted(CameraCaptureSession session, CaptureRequest request, TotalCaptureResult r) {
                                            Log.i(TAG, "capture completed iso=" + r.get(CaptureResult.SENSOR_SENSITIVITY) + " exposureNs=" + r.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                                                    + " physical=" + r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID) + " focal=" + r.get(CaptureResult.LENS_FOCAL_LENGTH));
                                            synchronized (lock) {
                                                result[0] = r;
                                            }
                                            finish.run();
                                        }

                                        @Override
                                        public void onCaptureFailed(CameraCaptureSession session, CaptureRequest request, android.hardware.camera2.CaptureFailure f) {
                                            Log.w(TAG, "capture failed reason=" + f.getReason());
                                        }
                                    }, handler);
                                } catch (Throwable e) {
                                    Log.w(TAG, "still capture failed: " + e);
                                }
                            }
                        }, 1500);
                    } catch (Throwable e) {
                        Log.w(TAG, "request failed: " + e);
                    }
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession s) {
                    Log.w(TAG, "session configuration failed (a RAW stream next to the preview is not accepted)");
                    cleanup.run();
                }
            }));
            handler.postDelayed(cleanup, 8000);
        } catch (Throwable e) {
            Log.w(TAG, "session failed: " + e);
            try {
                device.close();
            } catch (Throwable ignored) {
                // closed already
            }
            thread.quitSafely();
        }
    }

    private static void report(Context context, CameraCharacteristics cc, TotalCaptureResult r, Image im) throws Exception {
        Image.Plane plane = im.getPlanes()[0];
        ByteBuffer buf = plane.getBuffer().order(ByteOrder.LITTLE_ENDIAN);
        int w = im.getWidth();
        int h = im.getHeight();
        int stride = plane.getRowStride();
        int min = 65535;
        int max = 0;
        long sum = 0;
        long n = 0;
        for (int y = 0; y < h; y += 16) {
            for (int x = 0; x < w; x += 16) {
                int v = buf.getShort(y * stride + x * 2) & 0xffff;
                min = Math.min(min, v);
                max = Math.max(max, v);
                sum += v;
                n++;
            }
        }
        Log.i(TAG, "RAW frame " + w + "x" + h + " rowStride=" + stride + " pixelStride=" + plane.getPixelStride() + " bytes=" + buf.capacity() + " min=" + min + " max=" + max + " mean="
                + (n == 0 ? 0 : sum / n) + " dynamicBlack=" + Arrays.toString(r.get(CaptureResult.SENSOR_DYNAMIC_BLACK_LEVEL)) + " dynamicWhite=" + r.get(CaptureResult.SENSOR_DYNAMIC_WHITE_LEVEL));
        File dir = context.getExternalFilesDir(null);
        if (dir == null) {
            dir = context.getFilesDir();
        }
        File out = new File(dir, "em_raw.dng");
        FileOutputStream os = new FileOutputStream(out);
        try {
            new DngCreator(cc, r).writeImage(os, im);
        } finally {
            os.close();
        }
        Log.i(TAG, "DNG written: " + out.getAbsolutePath() + " (" + out.length() + " bytes)");
    }
}
