package essentialmoments.stock;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

/**
 * The Xiaomi EXIF entries of an official M3 photo, added to the EXIF block of ours (used by LegendContainer).
 *
 * The Gallery's Leica frames read the phone model and the Xiaomi tags of the photo; the official file has them in both the main IFD and the Exif IFD, and the model reads exactly
 * "Xiaomi 17 Ultra by Leica" (the camera's own JPEG adds a "/25128PNA1C" suffix). The block is edited without moving anything that is already in it: the two IFDs are copied to the end
 * of the TIFF data with the new entries and the pointers are updated, so offsets into the MakerNote and the GPS block stay valid. Pure Java, no Android classes.
 */
public final class LegendExif {
    private static final String MODEL = "Xiaomi 17 Ultra by Leica";
    private static final String SHOT = "{\"mirror\":false,\"sensorType\":\"rear\",\"Hdr\":\"off\",\"OpMode\":36866,\"smallPicture\":false,\"AIScene\":0,\"filterId\":66048,\"zoomMultiple\":%ZOOM%}";
    private static final String DEVICE = "{\"buildDevice\":\"nezha\",\"customize\":\"P1_Leica\",\"cvLensName\":\"\",\"deviceType\":1,\"filterName\":\"Standard\",\"livephotoInfo\":\"\",\"series\":\"\",\"variant\":\"\","
            + "\"version\":4,\"waterLogo\":\"XIAOMI\",\"waterName\":\"17 Ultra by Leica\"}";
    private static final byte[] HEADER = {'E', 'x', 'i', 'f', 0, 0};
    /** MakerNote of an official M10R photo (identical in the 35mm and 75mm originals): "Xiaomi" 00 01, "MM", 4 entries: 0x30 version (2 in the first half of the value), 0x31 type 0, 0x32 sub mode 3 (M10R), 0x33 pro 0. */
    private static final byte[] M10R_MAKERNOTE = {
            'X', 'i', 'a', 'o', 'm', 'i', 0, 1, 'M', 'M', 0, 4,
            0, 0x30, 0, 4, 0, 0, 0, 1, 0, 2, 0, 0,
            0, 0x31, 0, 4, 0, 0, 0, 1, 0, 0, 0, 0,
            0, 0x32, 0, 4, 0, 0, 0, 1, 0, 0, 0, 3,
            0, 0x33, 0, 4, 0, 0, 0, 1, 0, 0, 0, 0};

    private LegendExif() {}

    private static final class Entry {
        final int tag;
        final int type;
        final int count;
        final byte[] value;

        Entry(int tag, int type, int count, byte[] value) {
            this.tag = tag;
            this.type = type;
            this.count = count;
            this.value = value;
        }
    }

    private static Entry ascii(int tag, String s) {
        byte[] b = s.getBytes(StandardCharsets.ISO_8859_1);
        byte[] v = Arrays.copyOf(b, b.length + 1);
        return new Entry(tag, 2, v.length, v);
    }

    private static Entry zeroByte(int tag) {
        return new Entry(tag, 1, 1, new byte[] {0});
    }

    private static Entry zeroShort(int tag) {
        return new Entry(tag, 3, 1, new byte[] {0, 0});
    }

    private static Entry shortValue(int tag, int v, boolean big) {
        return new Entry(tag, 3, 1, big ? new byte[] {(byte) (v >> 8), (byte) v} : new byte[] {(byte) v, (byte) (v >> 8)});
    }

    /**
     * @param app1 payload of an Exif APP1 segment ("Exif\0\0" + TIFF)
     * @param zoom zoom of the photo for the "zoomMultiple" field (1.2 in the official M3 photo)
     * @return the edited payload, or null when it could not be edited (the caller keeps the original)
     */
    public static byte[] apply(byte[] app1, double zoom) {
        return apply(app1, zoom, false);
    }

    /**
     * @param m10r true for an M10R photo: the tags of an official M10R original (OpMode 36864, 0x8898 = 4, 0xa661, 0xa217, the V2 MakerNote with sub mode 3) and no 0x88b0 "legendmode"
     */
    public static byte[] apply(byte[] app1, double zoom, boolean m10r) {
        try {
            if (app1 == null || app1.length < 14) {
                return null;
            }
            for (int i = 0; i < HEADER.length; i++) {
                if (app1[i] != HEADER[i]) {
                    return null;
                }
            }
            byte[] tiff = Arrays.copyOfRange(app1, HEADER.length, app1.length);
            String shot = SHOT.replace("%ZOOM%", String.valueOf(zoom));
            if (m10r) {
                shot = shot.replace("\"OpMode\":36866", "\"OpMode\":36864");
            }
            boolean big = tiff[0] == 'M';
            List<Entry> ifd0 = new ArrayList<>();
            ifd0.add(ascii(0x0110, MODEL));
            ifd0.add(zeroByte(0x889A));
            ifd0.add(ascii(0x889D, "Madrid"));
            ifd0.add(ascii(0x88A3, "{}"));
            ifd0.add(ascii(0x9999, shot));
            ifd0.add(ascii(0x9A00, MODEL));
            List<Entry> exif = new ArrayList<>();
            exif.add(ascii(0x8889, "portrait"));
            exif.add(zeroShort(0x8895));
            exif.add(zeroByte(0x889A));
            exif.add(ascii(0x889D, "Madrid"));
            exif.add(ascii(0x889E, DEVICE));
            exif.add(ascii(0x9999, shot));
            exif.add(ascii(0x9A00, MODEL));
            java.util.Set<Integer> remove = new java.util.HashSet<>();
            if (m10r) {
                exif.add(shortValue(0x8898, 4, big));
                exif.add(ascii(0xA661, "256"));
                exif.add(shortValue(0xA217, 1, big));
                exif.add(new Entry(0x927C, 7, M10R_MAKERNOTE.length, M10R_MAKERNOTE.clone()));
                remove.add(0x88B0);
            }
            byte[] edited = new Editor(tiff).edit(ifd0, exif, remove);
            if (edited == null || edited.length + HEADER.length + 2 > 65535) {
                return null;
            }
            byte[] out = new byte[HEADER.length + edited.length];
            System.arraycopy(HEADER, 0, out, 0, HEADER.length);
            System.arraycopy(edited, 0, out, HEADER.length, edited.length);
            return out;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static final class Editor {
        private byte[] buf;
        private int len;
        private final boolean big;

        Editor(byte[] tiff) {
            buf = Arrays.copyOf(tiff, tiff.length + 4096);
            len = tiff.length;
            big = tiff[0] == 'M';
        }

        private int u16(int o) {
            return big ? ((buf[o] & 0xFF) << 8) | (buf[o + 1] & 0xFF) : ((buf[o + 1] & 0xFF) << 8) | (buf[o] & 0xFF);
        }

        private int u32(int o) {
            return big ? ((buf[o] & 0xFF) << 24) | ((buf[o + 1] & 0xFF) << 16) | ((buf[o + 2] & 0xFF) << 8) | (buf[o + 3] & 0xFF)
                    : ((buf[o + 3] & 0xFF) << 24) | ((buf[o + 2] & 0xFF) << 16) | ((buf[o + 1] & 0xFF) << 8) | (buf[o] & 0xFF);
        }

        private void put16(int o, int v) {
            if (big) {
                buf[o] = (byte) (v >> 8);
                buf[o + 1] = (byte) v;
            } else {
                buf[o + 1] = (byte) (v >> 8);
                buf[o] = (byte) v;
            }
        }

        private void put32(int o, int v) {
            if (big) {
                buf[o] = (byte) (v >> 24);
                buf[o + 1] = (byte) (v >> 16);
                buf[o + 2] = (byte) (v >> 8);
                buf[o + 3] = (byte) v;
            } else {
                buf[o + 3] = (byte) (v >> 24);
                buf[o + 2] = (byte) (v >> 16);
                buf[o + 1] = (byte) (v >> 8);
                buf[o] = (byte) v;
            }
        }

        private void ensure(int extra) {
            if (len + extra > buf.length) {
                buf = Arrays.copyOf(buf, Math.max(buf.length * 2, len + extra + 1024));
            }
        }

        byte[] edit(List<Entry> ifd0Adds, List<Entry> exifAdds, java.util.Set<Integer> removes) {
            if (!((buf[0] == 'M' && buf[1] == 'M') || (buf[0] == 'I' && buf[1] == 'I')) || u16(2) != 42) {
                return null;
            }
            int ifd0 = u32(4);
            int n0 = u16(ifd0);
            int pointer = -1;
            for (int i = 0; i < n0; i++) {
                int e = ifd0 + 2 + i * 12;
                if (u16(e) == 0x8769) {
                    pointer = e + 8;
                }
            }
            if (pointer < 0) {
                return null;
            }
            // the Exif IFD first: its new place is stored in the old IFD0 entry, then IFD0 itself is copied
            int newExif = rebuild(u32(pointer), exifAdds, removes);
            put32(pointer, newExif);
            int newIfd0 = rebuild(ifd0, ifd0Adds, removes);
            put32(4, newIfd0);
            return Arrays.copyOf(buf, len);
        }

        private int rebuild(int off, List<Entry> adds, java.util.Set<Integer> removes) {
            int n = u16(off);
            int next = u32(off + 2 + 12 * n);
            TreeMap<Integer, byte[]> entries = new TreeMap<>();
            for (int i = 0; i < n; i++) {
                int e = off + 2 + i * 12;
                entries.put(u16(e), Arrays.copyOfRange(buf, e, e + 12));
            }
            for (Entry a : adds) {
                entries.remove(a.tag);
            }
            for (int tag : removes) {
                entries.remove(tag);
            }
            // new entries: value data goes to the end, the entry points to it
            int total = entries.size() + adds.size();
            int block = 2 + 12 * total + 4;
            ensure(block + 8);
            if ((len & 1) == 1) {
                len++;
            }
            int newOff = len;
            len += block;
            for (Entry a : adds) {
                byte[] raw = new byte[12];
                put16Raw(raw, 0, a.tag);
                put16Raw(raw, 2, a.type);
                put32Raw(raw, 4, a.count);
                if (a.value.length <= 4) {
                    System.arraycopy(a.value, 0, raw, 8, a.value.length);
                } else {
                    ensure(a.value.length + 2);
                    if ((len & 1) == 1) {
                        len++;
                    }
                    System.arraycopy(a.value, 0, buf, len, a.value.length);
                    put32Raw(raw, 8, len);
                    len += a.value.length;
                }
                entries.put(a.tag, raw);
            }
            put16(newOff, total);
            int p = newOff + 2;
            for (byte[] raw : entries.values()) {
                System.arraycopy(raw, 0, buf, p, 12);
                p += 12;
            }
            put32(p, next);
            return newOff;
        }

        private void put16Raw(byte[] b, int o, int v) {
            if (big) {
                b[o] = (byte) (v >> 8);
                b[o + 1] = (byte) v;
            } else {
                b[o + 1] = (byte) (v >> 8);
                b[o] = (byte) v;
            }
        }

        private void put32Raw(byte[] b, int o, int v) {
            if (big) {
                b[o] = (byte) (v >> 24);
                b[o + 1] = (byte) (v >> 16);
                b[o + 2] = (byte) (v >> 8);
                b[o + 3] = (byte) v;
            } else {
                b[o + 3] = (byte) (v >> 24);
                b[o + 2] = (byte) (v >> 16);
                b[o + 1] = (byte) (v >> 8);
                b[o] = (byte) v;
            }
        }
    }
}
