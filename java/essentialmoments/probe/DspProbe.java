package essentialmoments.probe;

import android.content.Context;
import android.system.Os;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/**
 * Diagnostic only (tag EMDsp): can this app reach the real DSP library (libcdsprpc.so) that the style-model helper process needs.
 *
 * The helper (libstyletrans_runner) crashes with a null function pointer inside the Qualcomm HTP backend while it builds the DSP connection URI, i.e. it only sees the stub libcdsprpc.so of
 * the APK. Switched on by persist.em.probedsp = 1 (read-only checks) and optionally persist.em.dspenv = a library path (for example /vendor/lib64) put in front of LD_LIBRARY_PATH of this app
 * process before the next photo, so the helper started for that photo inherits it. It logs which copies of the library exist, whether this app can read and load them, what the
 * public-library lists and the linker configuration say about it, and which copy is mapped into the process.
 */
public final class DspProbe {
    private static final String TAG = "EMDsp";

    private DspProbe() {}

    public static void run(Context context) {
        try {
            for (String path : new String[] {"/vendor/lib64/libcdsprpc.so", "/system/lib64/libcdsprpc.so", "/system_ext/lib64/libcdsprpc.so", "/odm/lib64/libcdsprpc.so", "/vendor/lib64/libcdsp_default_listener.so",
                    "/vendor/lib64/libadsprpc.so", "/vendor/dsp/cdsp", "/vendor/lib/rfsa/adsp", "/vendor/lib/rfsa/dsp"}) {
                File f = new File(path);
                Log.i(TAG, path + " exists=" + f.exists() + " readable=" + f.canRead() + " length=" + f.length() + (f.isDirectory() ? " entries=" + count(f) : ""));
            }
            for (String list : new String[] {"/vendor/etc/public.libraries.txt", "/vendor/etc/public.libraries-qti.txt", "/vendor/etc/public.libraries-xiaomi.txt", "/system/etc/public.libraries.txt",
                    "/system_ext/etc/public.libraries.txt", "/odm/etc/public.libraries.txt", "/linkerconfig/ld.config.txt", "/linkerconfig/com.android.art/ld.config.txt"}) {
                grep(list, "cdsp|adsp|fastrpc|hexagon");
            }
            Log.i(TAG, "LD_LIBRARY_PATH=" + Os.getenv("LD_LIBRARY_PATH") + " ADSP_LIBRARY_PATH=" + Os.getenv("ADSP_LIBRARY_PATH") + " nativeLibraryDir=" + context.getApplicationInfo().nativeLibraryDir);
            try {
                System.loadLibrary("cdsprpc");
                Log.i(TAG, "System.loadLibrary(cdsprpc) worked in this app process");
            } catch (Throwable e) {
                Log.w(TAG, "System.loadLibrary(cdsprpc) failed: " + e);
            }
            grep("/proc/self/maps", "cdsprpc|QnnHtp|styletrans");
            String env = ExtTest.text("persist.em.dspenv", "");
            if (!env.isEmpty()) {
                String old = Os.getenv("LD_LIBRARY_PATH");
                Os.setenv("LD_LIBRARY_PATH", old == null || old.isEmpty() ? env : env + ":" + old, true);
                Log.i(TAG, "LD_LIBRARY_PATH is now " + Os.getenv("LD_LIBRARY_PATH") + " (the helper started for the next photo inherits it)");
            }
        } catch (Throwable e) {
            Log.w(TAG, "probe failed", e);
        }
    }

    private static int count(File dir) {
        String[] names = dir.list();
        return names == null ? -1 : names.length;
    }

    private static void grep(String path, String pattern) {
        File f = new File(path);
        if (!f.exists() || !f.canRead()) {
            Log.i(TAG, path + ": not readable");
            return;
        }
        int hits = 0;
        try (BufferedReader reader = new BufferedReader(new FileReader(f))) {
            String line;
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            while ((line = reader.readLine()) != null && hits < 40) {
                if (p.matcher(line).find()) {
                    Log.i(TAG, path + ": " + (line.length() > 220 ? line.substring(0, 220) : line));
                    hits++;
                }
            }
        } catch (Throwable e) {
            Log.w(TAG, path + ": " + e);
        }
        if (hits == 0) {
            Log.i(TAG, path + ": no matching lines");
        }
    }
}
