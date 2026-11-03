package essentialmoments.light;

import android.util.Log;

import java.util.ArrayList;

/**
 * Light build: the "Feature descriptions" screen builds one tab per camera mode (list of mode ids from com.android.camera.data.data.t.c()). This removes the tabs of the modes this build
 * does not offer: Pro photo (0xa7), Pro video (0xb4), Fastshot (0xe1), Time-lapse (0xa9), Long exposure (0xbb / 0xbf), Live cinematography (0xe7), ID photo (0xe8).
 * If that would leave no tab at all the list stays as it is, so the screen never opens empty.
 */
public final class DescTabs {
    private static final int[] REMOVED = {0xa7, 0xb4, 0xe1, 0xa9, 0xbb, 0xbf, 0xe7, 0xe8};

    private DescTabs() {
    }

    public static void filter(ArrayList<Integer> modes) {
        try {
            if (modes == null) {
                return;
            }
            ArrayList<Integer> kept = new ArrayList<Integer>();
            for (Integer m : modes) {
                boolean drop = false;
                for (int r : REMOVED) {
                    if (m != null && m.intValue() == r) {
                        drop = true;
                        break;
                    }
                }
                if (!drop) {
                    kept.add(m);
                }
            }
            if (kept.isEmpty()) {
                Log.w("EMLight", "feature descriptions: every tab would be removed, list kept " + modes);
                return;
            }
            Log.i("EMLight", "feature descriptions: tabs " + modes + " -> " + kept);
            modes.clear();
            modes.addAll(kept);
        } catch (Throwable e) {
            Log.w("EMLight", "feature descriptions filter skipped", e);
        }
    }
}
