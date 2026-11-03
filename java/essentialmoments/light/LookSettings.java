package essentialmoments.light;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Settings of the "M10R look" screen, kept in a small file (m10r_look.properties) in the app's files folder. The photo processing can run in another process of the same app, so it
 * reads the file again when it changes. Only values that differ from the defaults are stored. persist.em.m10r.* system properties still override the file.
 */
public final class LookSettings {
    private static final String TAG = "EMLight";
    private static final String NAME = "m10r_look.properties";
    private static long loadedStamp = -2;
    private static Map<String, String> cache = new HashMap<String, String>();

    private LookSettings() {
    }

    private static Context context() throws Exception {
        Class<?> thread = Class.forName("android.app.ActivityThread");
        Method current = thread.getMethod("currentApplication");
        return (Application) current.invoke(null);
    }

    private static File file(Context c) {
        return new File(c.getFilesDir(), NAME);
    }

    /** Value stored for the key (without the persist.em.m10r. prefix), or null. */
    public static synchronized String get(String key) {
        try {
            Context c = context();
            if (c == null) {
                return null;
            }
            File f = file(c);
            long stamp = f.exists() ? f.lastModified() * 31 + f.length() : -1;
            if (stamp != loadedStamp) {
                cache = read(f);
                loadedStamp = stamp;
            }
            return cache.get(key);
        } catch (Throwable e) {
            return null;
        }
    }

    public static Map<String, String> readAll(Context c) {
        return read(file(c));
    }

    private static Map<String, String> read(File f) {
        Map<String, String> m = new HashMap<String, String>();
        if (!f.exists()) {
            return m;
        }
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            try {
                String line;
                while ((line = r.readLine()) != null) {
                    int i = line.indexOf('=');
                    if (i > 0) {
                        m.put(line.substring(0, i).trim(), line.substring(i + 1).trim());
                    }
                }
            } finally {
                r.close();
            }
        } catch (Throwable e) {
            Log.w(TAG, "look settings unreadable, defaults used", e);
            m.clear();
        }
        return m;
    }

    public static void write(Context c, Map<String, String> values) {
        try {
            StringBuilder b = new StringBuilder();
            for (Map.Entry<String, String> e : values.entrySet()) {
                b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
            }
            File f = file(c);
            File tmp = new File(f.getParentFile(), NAME + ".tmp");
            FileOutputStream os = new FileOutputStream(tmp);
            try {
                os.write(b.toString().getBytes("UTF-8"));
            } finally {
                os.close();
            }
            if (values.isEmpty()) {
                f.delete();
                tmp.delete();
            } else if (!tmp.renameTo(f)) {
                Log.w(TAG, "look settings not saved (rename failed)");
            }
        } catch (Throwable e) {
            Log.w(TAG, "look settings not saved", e);
        }
    }
}
