#!/usr/bin/env python3
"""Port patch 66 (experiment): open the Legend extension session as BOKEH when the system property persist.em.bokeh is 1.

`OemExtensionSession.open()` hard-codes extension type 0 (AUTOMATIC) twice: for `getAvailableCaptureRequestKeys(I)` and for `ExtensionSessionConfiguration(I, ...)`.
Both now take the type from `essentialmoments.bokeh.ExtType.pick(CameraExtensionCharacteristics, CameraCharacteristics)` (which also remembers both for the preview stage), which returns 2 (BOKEH) only when the property is "1" and the camera lists it.

Usage: 66_bokeh_extension.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/OemExtensionSession.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("bokeh_extension: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(    invoke-direct \{v0\}, Lcom/codex/leicaapp/OemExtensionSession;-><init>[^\n]*\n)?"
                 r"(    new-instance v0, Lcom/codex/leicaapp/OemExtensionSession;\n\n)    const/4 v1, 0x0\n\n"
                 r"(    invoke-virtual \{p2, v1\}, Landroid/hardware/camera2/CameraExtensionCharacteristics;->getAvailableCaptureRequestKeys\(I\)Ljava/util/Set;\n)")
ms = pat.findall(t)
if len(ms) != 1:
    sys.exit("bokeh_extension: expected exactly 1 anchor, found %d" % len(ms))
t = pat.sub(lambda m: (m.group(1) or "") + m.group(2) + "    invoke-static {p2, p3}, Lessentialmoments/bokeh/ExtType;->pick(Landroid/hardware/camera2/CameraExtensionCharacteristics;Landroid/hardware/camera2/CameraCharacteristics;)I\n\n    move-result v1\n\n" + m.group(3), t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("bokeh_extension: extension type is now chosen by ExtType.pick")
