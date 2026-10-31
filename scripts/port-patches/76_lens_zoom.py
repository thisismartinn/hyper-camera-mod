#!/usr/bin/env python3
"""Port patch 76: zoom of the lens effects (java: essentialmoments.bokeh.LensZoom).

`OemExtensionSession.request(CaptureRequest, boolean)` rebuilds every repeating and capture request through `CameraCompat.build(builder)`. Right before it, `LensZoom.apply(builder)`
sets the zoom ratio when the session is BOKEH: 1.5x for the 35mm effect, 3.4x for the 75mm effect.

Usage: 76_lens_zoom.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/OemExtensionSession.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("lens_zoom: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(    invoke-static \{(v\d+)\}, Lcom/codex/leicaapp/CameraCompat;->build\(Landroid/hardware/camera2/CaptureRequest\$Builder;\)Landroid/hardware/camera2/CaptureRequest;\n)")
if len(pat.findall(t)) != 1:
    sys.exit("lens_zoom: expected exactly 1 CameraCompat.build call, found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: "    invoke-static {%s}, Lessentialmoments/bokeh/LensZoom;->apply(Landroid/hardware/camera2/CaptureRequest$Builder;)V\n\n%s" % (m.group(2), m.group(1)), t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("lens_zoom: LensZoom.apply before CameraCompat.build in OemExtensionSession.request")
