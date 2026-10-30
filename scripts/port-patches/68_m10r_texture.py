#!/usr/bin/env python3
"""Port patch 68: texture recovery for M10R photos (java: essentialmoments.texture.TextureStep).

`MomentBridge.renderLegacy` decodes the styled model JPEG (v7), runs the output denoise on it, then decodes the unstyled source (v8) for the HDR gain map transfer. Between
those two steps this inserts `TextureStep.apply(v8, v7, style)` (style = p3[0]); the step only acts for style 4 (M10R) and is switched by `persist.em.texture`.
It runs before the HDR transfer so the gain map is computed from the final pixels.

Usage: 68_m10r_texture.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/lmport/MomentBridge.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("m10r_texture: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(    move-result-object v8\n\n    if-eqz v8, :cond_\w+\n\n)(    const/4 v1, 0x0\n\n    :try_start_\d+\n    aget v1, p3, v1\n)")
body = re.search(r"\.method public static renderLegacy\(.*?\.end method", t, re.S)
if not body or len(pat.findall(body.group(0))) != 1:
    sys.exit("m10r_texture: expected exactly 1 anchor in renderLegacy, found %d" % (len(pat.findall(body.group(0))) if body else -1))
ins = ("    const/4 v1, 0x0\n\n    aget v1, p3, v1\n\n"
       "    invoke-static {v8, v7, v1}, Lessentialmoments/texture/TextureStep;->apply(Landroid/graphics/Bitmap;Landroid/graphics/Bitmap;I)V\n\n")
t = t[:body.start()] + pat.sub(lambda m: m.group(1) + ins + m.group(2), body.group(0)) + t[body.end():]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("m10r_texture: TextureStep inserted into MomentBridge.renderLegacy")
