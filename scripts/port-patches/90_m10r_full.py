#!/usr/bin/env python3
"""Port patch 90: alternative renderers for M10R photos (java: essentialmoments.texture.M10rFull): the original author's native chain (LegendaryPostProcessor.processOriginal, default on, persist.em.native=0 turns it off) and the full M9 chain (persist.em.m10rfull=1).

`MomentBridge.render` picks the renderer by style: tone catalog -> ToneEngine, style 8 -> FullM9Engine (the full M9 chain), everything else (M3, M10R) -> LegacyQuality. Before the style-8
test this adds: if M10rFull.enabled(style) then return M10rFull.render(...). Both renderers fall back to the M10R style models (LegacyQuality) when they fail.

Usage: 90_m10r_full.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/lmport/MomentBridge.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("m10r_full: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
m = re.search(r"\.method private static render\(Landroid/content/Context;\[BLjava/lang/Object;\[I\)\[B.*?\.end method", t, re.S)
if not m:
    sys.exit("m10r_full: render() not found")
body = m.group(0)
pat = re.compile(r"(    aget v0, p3, v0\n\n)(    const/16 v1, 0x8\n\n    if-ne v0, v1, :cond_\d+\n)")
if len(pat.findall(body)) != 1:
    sys.exit("m10r_full: expected exactly 1 style-8 test in MomentBridge.render, found %d" % len(pat.findall(body)))
add = ("    invoke-static {v0}, Lessentialmoments/texture/M10rFull;->enabled(I)Z\n\n"
       "    move-result v1\n\n"
       "    if-eqz v1, :em_m10r_std\n\n"
       "    invoke-static/range {p0 .. p3}, Lessentialmoments/texture/M10rFull;->render(Landroid/content/Context;[BLjava/lang/Object;[I)[B\n\n"
       "    move-result-object v0\n\n"
       "    return-object v0\n\n"
       "    :em_m10r_std\n")
new_body = pat.sub(lambda mm: mm.group(1) + add + mm.group(2), body)
t = t[:m.start()] + new_body + t[m.end():]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("m10r_full: M10rFull hooked into MomentBridge.render (persist.em.m10rfull=1)")
