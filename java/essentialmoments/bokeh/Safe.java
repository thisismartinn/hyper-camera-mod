package essentialmoments.bokeh;

import android.util.Log;

/** Runs a callback and logs, instead of crashing the camera thread, when it throws (tag EMSafe). */
public final class Safe {
    private Safe() {}

    public static void run(Runnable runnable) {
        try {
            runnable.run();
        } catch (Throwable e) {
            Log.w("EMSafe", "fallback after extension failure threw: " + e);
        }
    }
}
