package essentialmoments.bokeh;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ExifInterface;
import android.util.Log;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.file.Files;

/**
 * Framing of the lens effects for photos (tag EMCrop). The BOKEH extension ignores zoom and crop requests, so the 35mm / 75mm framing is a centered crop of its photo,
 * made before the style is applied; the preview shows the same area (LookStage). The standard EXIF fields of the original are copied to the cropped JPEG.
 */
public final class Crop35 {
    private static final String TAG = "EMCrop";
    private static final String[] TAGS = {
            ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED, ExifInterface.TAG_SUBSEC_TIME, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
            ExifInterface.TAG_SUBSEC_TIME_DIGITIZED, ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_SOFTWARE, ExifInterface.TAG_ORIENTATION,
            ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER, "PhotographicSensitivity", ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
            ExifInterface.TAG_EXPOSURE_PROGRAM, ExifInterface.TAG_METERING_MODE, ExifInterface.TAG_FLASH, ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_WHITE_BALANCE,
            "LensMake", "LensModel", "ISOSpeedRatings", "ISOSpeed", "SensitivityType", "ShutterSpeedValue", "ApertureValue", "BrightnessValue", "MaxApertureValue", "LightSource",
            ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF, ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF, ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP};

    private Crop35() {}

    public static byte[] apply(byte[] jpeg) {
        try {
            int lens = LensChip.effect();
            Log.i(TAG, "photo: lens effect " + lens + ", extension type " + ExtType.type() + (jpeg == null ? ", no data" : ", " + jpeg.length + " bytes"));
            if (jpeg != null && lens == 2 && ExtType.type() != 2) {
                // 75mm lens effect: the real tele lens (no crop), background blurred around people by PersonBlur
                return PersonBlur.apply(jpeg);
            }
            if (jpeg == null || ExtType.type() != 2) {
                return jpeg;
            }
            int effect = LensChip.effect();
            if (effect == 0) {
                return jpeg;
            }
            float factor = LensZoom.factor();
            long start = System.nanoTime();
            Bitmap source = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
            if (source == null) {
                return jpeg;
            }
            int w = Math.round(source.getWidth() / factor);
            int h = Math.round(source.getHeight() / factor);
            Bitmap cropped = Bitmap.createBitmap(source, (source.getWidth() - w) / 2, (source.getHeight() - h) / 2, w, h);
            int outW = w;
            int outH = h;
            // the crop of a 12 MP photo has 5.6 MP: bring it back to the size of the camera's photo (Lanczos) so the later steps and the file keep the usual resolution;
            // persist.em.cropsize = native keeps the crop at its own size
            if (!"native".equals(property("persist.em.cropsize"))) {
                Bitmap scaled = Resample.lanczos(cropped, source.getWidth(), source.getHeight());
                cropped.recycle();
                cropped = scaled;
                outW = scaled.getWidth();
                outH = scaled.getHeight();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream(jpeg.length);
            cropped.compress(Bitmap.CompressFormat.JPEG, 100, out);
            byte[] bytes = withExif(jpeg, out.toByteArray(), outW, outH, effect == 2 ? "75" : "35", factor, false);
            Log.i(TAG, "cropped " + source.getWidth() + "x" + source.getHeight() + " -> " + w + "x" + h + " (" + factor + "x), file " + outW + "x" + outH + " in " + (System.nanoTime() - start) / 1000000 + " ms");
            source.recycle();
            cropped.recycle();
            return bytes;
        } catch (Throwable e) {
            Log.w(TAG, "crop failed, photo kept as is", e);
            return jpeg;
        }
    }

    private static String property(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
        } catch (Throwable e) {
            return "";
        }
    }

    static byte[] withExif(byte[] original, byte[] cropped, int w, int h, String equivalent, float factor, boolean upright) {
        File file = null;
        try {
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            File dir = ((android.content.Context) app).getCacheDir();
            file = File.createTempFile("crop", ".jpg", dir);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(cropped);
            }
            ExifInterface from;
            try (InputStream in = new ByteArrayInputStream(original)) {
                from = new ExifInterface(in);
            }
            ExifInterface to = new ExifInterface(file.getAbsolutePath());
            for (String tag : TAGS) {
                String value = from.getAttribute(tag);
                if (value != null) {
                    to.setAttribute(tag, value);
                }
            }
            if (upright) {
                to.setAttribute(ExifInterface.TAG_ORIENTATION, String.valueOf(ExifInterface.ORIENTATION_NORMAL));
            }
            to.setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, String.valueOf(w));
            to.setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, String.valueOf(h));
            to.setAttribute(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, equivalent);
            to.setAttribute(ExifInterface.TAG_DIGITAL_ZOOM_RATIO, String.valueOf(factor));
            to.saveAttributes();
            return Files.readAllBytes(file.toPath());
        } catch (Throwable e) {
            Log.w(TAG, "EXIF not copied, cropped photo without it", e);
            return cropped;
        } finally {
            if (file != null) {
                file.delete();
            }
        }
    }
}
