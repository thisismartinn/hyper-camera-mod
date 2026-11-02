#!/usr/bin/env python3
"""Light-base patch 92: blur strength and framing of the lens effects (java: essentialmoments.bokeh.LensZoom).

`OemExtensionSession.request(CaptureRequest, boolean)` builds every repeating and capture request with one `CaptureRequest$Builder.build()`. Right before it,
`LensZoom.apply(builder)` sets the extension strength (and, with persist.em.zoommode, the framing) when the session is BOKEH, or the tele zoom for the 75mm effect.
Does nothing unless a lens effect is on.

Usage: 92_lens_zoom_light.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/OemExtensionSession.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("lens_zoom_light: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
m = re.search(r"\.method private request\(Landroid/hardware/camera2/CaptureRequest;Z\)Landroid/hardware/camera2/CaptureRequest;.*?\.end method", t, re.S)
if not m:
    sys.exit("lens_zoom_light: request() not found")
body = m.group(0)
pat = re.compile(r"(?P<l> *)invoke-virtual \{(?P<r>v\d+)\}, Landroid/hardware/camera2/CaptureRequest\$Builder;->build\(\)Landroid/hardware/camera2/CaptureRequest;\n")
hits = list(pat.finditer(body))
if len(hits) != 1:
    sys.exit("lens_zoom_light: expected exactly 1 Builder.build() in request(), found %d" % len(hits))
h = hits[0]
add = "%sinvoke-static {%s}, Lessentialmoments/bokeh/LensZoom;->apply(Landroid/hardware/camera2/CaptureRequest$Builder;)V\n\n" % (h.group("l"), h.group("r"))
new = body[:h.start()] + add + body[h.start():]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("lens_zoom_light: LensZoom.apply added before Builder.build() in OemExtensionSession.request")
