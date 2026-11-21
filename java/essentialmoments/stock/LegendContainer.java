package essentialmoments.stock;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Xiaomi Legend container for M3 photos (tag EMBox).
 *
 * The Gallery names the Leica style of a photo from an XMP item of the Xiaomi container ("Legend.MONOPAN" for M3) and offers its own processing when that item holds a base image.
 * This adds what the official M3 photo has: the XIAOMI_CUSTOMIZE segment, the container block in the XMP, and the base image appended at the end of the file (a JPEG of the
 * picture itself). Two checks are filled in the way the official file does it: the SHA-256 of the first 1000 bytes of the item, and the SHA-256 of 3,000,000 bytes from the start
 * of the main image data. M10R photos get the tags of an official M10R original (V2 MakerNote with sub mode 3, 0x8898 = 4, OpMode 36864, no legendmode; docs/m10r-official-file-layout.md) and the customize segment only; persist.em.m10rtags = m9 writes the older M9 labelling instead, persist.em.m10rexif = 0 leaves them alone.
 */
public final class LegendContainer {
    private static final String TAG = "EMBox";
    private static final String CUSTOMIZE = "{\"8895\":\"0\",\"10f\":\"Xiaomi\",\"88a3\":\"{}\",\"version\":\"32\",\"110\":\"Xiaomi 17 Ultra by Leica\",\"889d\":\"Madrid\",\"889a\":\"0\",\"9a00\":\"Xiaomi 17 Ultra by Leica\",\"9aaa\":\"[B@2dfc454\",\"88b0\":\"\\u0002\",\"889e\":\"{\\\"buildDevice\\\":\\\"nezha\\\",\\\"customize\\\":\\\"P1_Leica\\\",\\\"cvLensName\\\":\\\"\\\",\\\"deviceType\\\":1,\\\"filterName\\\":\\\"Standard\\\",\\\"livephotoInfo\\\":\\\"\\\",\\\"series\\\":\\\"\\\",\\\"variant\\\":\\\"\\\",\\\"version\\\":4,\\\"waterLogo\\\":\\\"XIAOMI\\\",\\\"waterName\\\":\\\"17 Ultra by Leica\\\"}\",\"9999\":\"{\\\"mirror\\\":false,\\\"sensorType\\\":\\\"rear\\\",\\\"Hdr\\\":\\\"off\\\",\\\"OpMode\\\":36866,\\\"smallPicture\\\":false,\\\"AIScene\\\":0,\\\"filterId\\\":66048,\\\"zoomMultiple\\\":1.2000000476837158}\",\"8889\":\"portrait\",\"a661\":\"256\"}";
    private static final String ZERO = "0000000000000000000000000000000000000000000000000000000000000000";
    private static final String XMP_HEADER = "http://ns.adobe.com/xap/1.0/\0";

    private LegendContainer() {}

    private static final class Segment {
        final int marker;
        byte[] payload;

        Segment(int marker, byte[] payload) {
            this.marker = marker;
            this.payload = payload;
        }
    }

    public static byte[] finish(byte[] jpeg) {
        try {
            int style = style();
            boolean m3 = style == 1;
            if (jpeg == null || jpeg.length < 4 || (!m3 && !((style == 2 || style == 4) && !"0".equals(property("persist.em.m10rexif"))))) {
                return jpeg;
            }
            long start = System.nanoTime();
            // M10R (style 4): the tags of an official M10R original (V2 MakerNote sub mode 3, 0x8898 = 4, OpMode 36864, no legendmode); persist.em.m10rtags = m9 keeps the older M9 labelling
            final boolean official = style == 4 && !"m9".equals(property("persist.em.m10rtags"));
            List<Segment> segments = new ArrayList<>();
            int pos = 2;
            while (pos + 4 <= jpeg.length && (jpeg[pos] & 0xFF) == 0xFF && (jpeg[pos + 1] & 0xFF) != 0xDA) {
                int marker = jpeg[pos + 1] & 0xFF;
                int length = ((jpeg[pos + 2] & 0xFF) << 8) | (jpeg[pos + 3] & 0xFF);
                byte[] payload = new byte[length - 2];
                System.arraycopy(jpeg, pos + 4, payload, 0, length - 2);
                segments.add(new Segment(marker, payload));
                pos += 2 + length;
            }
            byte[] rest = new byte[jpeg.length - pos];
            System.arraycopy(jpeg, pos, rest, 0, rest.length);

            // the official M3 EXIF: model name without the camera's suffix and the Xiaomi tags the Gallery's Leica frames read
            double zoom = essentialmoments.bokeh.LensZoom.factor();
            int exif = -1;
            for (int i = 0; i < segments.size(); i++) {
                Segment s = segments.get(i);
                if (s.marker == 0xE1 && startsWith(s.payload, new byte[] {'E', 'x', 'i', 'f', 0, 0}) && (exif < 0 || s.payload.length > segments.get(exif).payload.length)) {
                    exif = i;
                }
            }
            if (exif >= 0) {
                byte[] edited = LegendExif.apply(segments.get(exif).payload, zoom, official);
                if (edited != null) {
                    segments.get(exif).payload = edited;
                } else {
                    Log.w(TAG, "EXIF block not edited, Leica frames may not recognise the photo");
                }
            }

            if (!m3) {
                // M10R: the tags of an official M10R original (see LegendExif) or, with persist.em.m10rtags = m9, labelled M9 (legendmode 1); the XIAOMI_CUSTOMIZE segment, no container
                // (the official containers hold the raw picture and the encrypted depth data, which we cannot write)
                int at = indexAfterExif(segments);
                String customize = CUSTOMIZE.replace("1.2000000476837158", String.valueOf(zoom));
                if (official) {
                    customize = customize.replace("\"88b0\":\"\\u0002\",", "").replace("\\\"OpMode\\\":36866", "\\\"OpMode\\\":36864");
                    customize = "{\"8898\":\"4\"," + customize.substring(1);
                } else {
                    customize = customize.replace("\"88b0\":\"\\u0002\"", "\"88b0\":\"1\"");
                }
                segments.add(at, new Segment(0xE4, concat("XIAOMI_CUSTOMIZE\u0000\u0001\u0001".getBytes(StandardCharsets.ISO_8859_1), customize.getBytes(StandardCharsets.UTF_8))));
                byte[] result = concat(header(segments), rest);
                Log.i(TAG, (official ? "M10R" : "M9") + " EXIF tags and customize segment added: " + jpeg.length + " -> " + result.length + " bytes in " + (System.nanoTime() - start) / 1000000 + " ms");
                return result;
            }

            // the base image: a JPEG of the picture itself
            Bitmap bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
            if (bitmap == null) {
                return jpeg;
            }
            ByteArrayOutputStream itemStream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, itemStream);
            bitmap.recycle();
            byte[] item = itemStream.toByteArray();

            String block = containerBlock(item);
            int xmp = -1;
            for (int i = 0; i < segments.size(); i++) {
                Segment s = segments.get(i);
                if (s.marker == 0xE1 && startsWith(s.payload, XMP_HEADER.getBytes(StandardCharsets.ISO_8859_1))) {
                    xmp = i;
                }
            }
            if (xmp >= 0) {
                String text = new String(segments.get(xmp).payload, XMP_HEADER.length(), segments.get(xmp).payload.length - XMP_HEADER.length(), StandardCharsets.UTF_8);
                Matcher m = Pattern.compile("<rdf:RDF[^>]*>").matcher(text);
                if (!m.find()) {
                    return jpeg;
                }
                text = text.substring(0, m.end()) + "\n" + block + text.substring(m.end());
                segments.get(xmp).payload = concat(XMP_HEADER.getBytes(StandardCharsets.ISO_8859_1), text.getBytes(StandardCharsets.UTF_8));
            } else {
                String text = "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\" x:xmptk=\"Adobe XMP Core 5.1.2\">\n<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">\n" + block
                        + "</rdf:RDF>\n</x:xmpmeta>\n";
                xmp = indexAfterExif(segments);
                segments.add(xmp, new Segment(0xE1, concat(XMP_HEADER.getBytes(StandardCharsets.ISO_8859_1), text.getBytes(StandardCharsets.UTF_8))));
            }
            if (segments.get(xmp).payload.length + 2 > 65535) {
                return jpeg;
            }
            byte[] customize = concat("XIAOMI_CUSTOMIZE\u0000\u0001\u0001".getBytes(StandardCharsets.ISO_8859_1), CUSTOMIZE.replace("1.2000000476837158", String.valueOf(zoom)).getBytes(StandardCharsets.UTF_8));
            segments.add(xmp + 1, new Segment(0xE4, customize));

            // main image check: fill the placeholder once the position of the image data is known
            byte[] head = header(segments);
            byte[] all = concat(concat(head, rest), item);
            int count = Math.min(3000000, all.length - head.length);
            String primary = sha(all, head.length, count);
            Segment x = segments.get(xmp);
            String xmlText = new String(x.payload, XMP_HEADER.length(), x.payload.length - XMP_HEADER.length(), StandardCharsets.UTF_8).replace(ZERO, primary);
            x.payload = concat(XMP_HEADER.getBytes(StandardCharsets.ISO_8859_1), xmlText.getBytes(StandardCharsets.UTF_8));
            byte[] result = concat(concat(header(segments), rest), item);
            Log.i(TAG, "Legend.MONOPAN container added: " + jpeg.length + " -> " + result.length + " bytes in " + (System.nanoTime() - start) / 1000000 + " ms");
            return result;
        } catch (Throwable e) {
            Log.w(TAG, "container not added, photo kept as is", e);
            return jpeg;
        }
    }

    private static String containerBlock(byte[] item) throws Exception {
        String itemSha = sha(item, 0, Math.min(1000, item.length));
        return "<rdf:Description rdf:about=\"http://xiaomi.com/photos/1.0/MiContainer\" xmlns:MiContainer=\"http://ns.xiaomi.com/photos/1.0/container/\" "
                + "xmlns:MiItem=\"http://ns.xiaomi.com/photos/1.0/container/item/\" MiContainer:Version=\"1.0\">\n<MiContainer:Directory>\n<rdf:Seq>\n"
                + "<rdf:li rdf:parseType=\"Resource\">\n<MiContainer:Item MiItem:name=\"Legend.MONOPAN\" MiItem:length=\"" + item.length + "\" MiItem:Offset=\"" + item.length
                + "\" MiItem:OffsetType=\"EOF\" MiItem:Mime=\"image/jpeg\" MiItem:Orient=\"0\" MiItem:SHA_length=\"1000\" MiItem:SHA=\"" + itemSha + "\"/>\n</rdf:li>\n"
                + "<rdf:li rdf:parseType=\"Resource\">\n<MiContainer:Item MiItem:name=\"Primary\" MiItem:Mime=\"info\" MiItem:SHA_Start=\"SOS\" MiItem:SHA_length=\"3000000\" MiItem:SHA=\""
                + ZERO + "\"/>\n</rdf:li>\n</rdf:Seq>\n</MiContainer:Directory>\n</rdf:Description>\n";
    }

    private static int indexAfterExif(List<Segment> segments) {
        int index = 0;
        for (int i = 0; i < segments.size(); i++) {
            if (segments.get(i).marker == 0xE0 || segments.get(i).marker == 0xE1) {
                index = i + 1;
            }
        }
        return index;
    }

    private static byte[] header(List<Segment> segments) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0xFF);
        out.write(0xD8);
        for (Segment s : segments) {
            out.write(0xFF);
            out.write(s.marker);
            int length = s.payload.length + 2;
            out.write(length >> 8);
            out.write(length & 0xFF);
            out.write(s.payload, 0, s.payload.length);
        }
        return out.toByteArray();
    }

    private static String sha(byte[] data, int offset, int length) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update(data, offset, length);
        StringBuilder sb = new StringBuilder();
        for (byte b : digest.digest()) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] out = new byte[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static String property(String name) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class).invoke(null, name, "");
        } catch (Throwable e) {
            return "";
        }
    }

    private static int style() {
        try {
            Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            return ((Context) app).getSharedPreferences("lmoment_v101", Context.MODE_PRIVATE).getInt("style", 4);
        } catch (Throwable e) {
            return -1;
        }
    }
}
