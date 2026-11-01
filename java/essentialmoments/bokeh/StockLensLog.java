package essentialmoments.bokeh;

import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Diagnostic only (tag EMStock): what the stock Lens effects components hold while Legend mode is on, logged when it changes (at most every 2 s).
 *
 * v2.z (lens options): e = CvLens version (the Legend list is built only when it is 4), b = option strings, c = option -> zoom, items from getItems(). v2.L (aperture): b = aperture strings,
 * c = default aperture. v2.l0 holds the capability data (sh.a) with the lens list.
 */
public final class StockLensLog {
    private static final String TAG = "EMStock";
    private static String last = "";
    private static long lastTime;

    private StockLensLog() {}

    public static void log() {
        long now = System.currentTimeMillis();
        if (now - lastTime < 2000) {
            return;
        }
        lastTime = now;
        try {
            Object repository = Class.forName("g2.a").getMethod("j").invoke(null);
            Method x = repository.getClass().getMethod("x", Class.class);
            Object z = x.invoke(repository, Class.forName("v2.z"));
            Object l = x.invoke(repository, Class.forName("v2.L"));
            StringBuilder sb = new StringBuilder();
            if (z != null) {
                sb.append("z.version=").append(field(z, "e")).append(" options=").append(text(field(z, "b"))).append(" zoom=").append(field(z, "c")).append(" value=")
                        .append(z.getClass().getMethod("getComponentValue", int.class).invoke(z, 0x100));
                Object items = z.getClass().getMethod("getItems").invoke(z);
                sb.append(" items=").append(items instanceof List ? ((List<?>) items).size() : String.valueOf(items));
                if (items instanceof List) {
                    for (Object item : (List<?>) items) {
                        sb.append(" [").append(field(item, "r")).append("]");
                    }
                }
            } else {
                sb.append("z=null");
            }
            if (l != null) {
                sb.append(" | L.apertures=").append(text(field(l, "b"))).append(" default=").append(field(l, "c")).append(" value=").append(l.getClass().getMethod("getComponentValue", int.class).invoke(l, 0x100));
            } else {
                sb.append(" | L=null");
            }
            String s = sb.toString();
            if (!s.equals(last)) {
                last = s;
                Log.i(TAG, s);
            }
        } catch (Throwable e) {
            String s = "failed: " + e;
            if (!s.equals(last)) {
                last = s;
                Log.w(TAG, s);
            }
        }
    }

    private static Object field(Object o, String name) {
        try {
            Field f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (Throwable e) {
            return "?";
        }
    }

    private static String text(Object o) {
        if (o instanceof Object[]) {
            return Arrays.toString((Object[]) o);
        }
        if (o instanceof Map) {
            return o.toString();
        }
        return String.valueOf(o);
    }
}
