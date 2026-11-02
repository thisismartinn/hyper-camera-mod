package essentialmoments.light;

import essentialmoments.probe.ExtTest;

/** Diagnostic: persist.em.process = 0 saves the camera's JPEG exactly as the camera delivers it (no style processing, no container work). */
public final class Bypass {
    private Bypass() {}

    public static boolean skip() {
        return "0".equals(ExtTest.text("persist.em.process", "").trim());
    }
}
