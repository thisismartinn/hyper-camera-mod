package essentialmoments.light;

import android.util.Log;

import essentialmoments.probe.ExtTest;

/**
 * Lens panel of the stock camera: v2.M.n() returns a type (2, 4, 0xa, 0xc, 0x12, 0x14, 0x20, 0x40) that decides which parts the f-number panel builds (aperture ruler, lens list, ...).
 * In Legend mode (0x100) the type is 0x14 while the built-in lens data is on (default), persist.em.panel = <type> (decimal or 0x..) replaces it, so the types can be tried without a new build (force-stop and reopen the camera after setting it).
 * The stock value is logged under EMPanel.
 */
public final class PanelType {
    private static final String TAG = "EMPanel";
    private static int lastStock = -1;
    private static int lastUsed = -1;

    private PanelType() {}

    public static int pick(int stock) {
        int used = stock;
        try {
            int mode = Class.forName("com.android.camera.module.Z").getField("a").getInt(null);
            String v = ExtTest.text("persist.em.panel", "").trim();
            if (mode == 0x100) {
                if (!v.isEmpty()) {
                    used = v.startsWith("0x") ? Integer.parseInt(v.substring(2), 16) : Integer.parseInt(v);
                } else if (essentialmoments.stock.CapsFake.active()) {
                    used = 0x14;   // the type that builds the lens list (Summicron / Summilux) with the aperture ruler; 20 (0x14) tested best on the 17 Ultra
                }
            }
            if (stock != lastStock || used != lastUsed) {
                lastStock = stock;
                lastUsed = used;
                Log.i(TAG, "panel type: stock 0x" + Integer.toHexString(stock) + (used != stock ? " -> 0x" + Integer.toHexString(used) + " (persist.em.panel)" : "") + ", mode 0x" + Integer.toHexString(mode));
            }
        } catch (Throwable e) {
            Log.w(TAG, "panel type override failed", e);
        }
        return used;
    }
}
