#!/usr/bin/env python3
"""Port patch 81: centered crop of the photo for the 35mm / 75mm lens effects (java: essentialmoments.bokeh.Crop35).

`MomentBridge.process(byte[] jpeg, Object shot)` is where a Legend photo enters the style processing. The jpeg bytes are replaced by `Crop35.apply(jpeg)`, which returns them
unchanged unless a lens effect is on in a BOKEH session.

Usage: 81_crop_photo.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/lmport/MomentBridge.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("crop_photo: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public static process\(\[BLjava/lang/Object;\)\[B\n    \.locals \d+\n)")
if len(pat.findall(t)) != 1:
    sys.exit("crop_photo: expected exactly 1 process(), found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {p0}, Lessentialmoments/bokeh/Crop35;->apply([B)[B\n\n    move-result-object p0\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("crop_photo: Crop35.apply added to MomentBridge.process")
