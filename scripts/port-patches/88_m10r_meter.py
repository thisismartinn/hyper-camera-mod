#!/usr/bin/env python3
"""Port patch 88: real lux / colour temperature for the M10R style models (java: essentialmoments.texture.Meter).

`LegendaryPostProcessor.processM9` (com/codex/lmoments, the JPEG chain behind the M9/M10R look) calls `applyStyleOriented(bitmap, orientation, 200, 5500)` with fixed lux and colour temperature.
The full M9 pipeline measures both per shot; `Meter` asks its `FullM9Engine.settings(jpeg, shot)` (EXIF exposure and the capture result) and falls back to the fixed values.
Two edits:
  1. MomentBridge.renderLegacy: `Meter.begin(p1, p2)` (the JPEG and the shot object) before the first instruction,
  2. LegendaryPostProcessor.processM9: `const/16 v12, 0xc8` / `const/16 v13, 0x157c` become `Meter.lux(jpeg)` / `Meter.cct(jpeg)` (jpeg = p1).
Switch it off with persist.em.m10rmeter = 0.

Usage: 88_m10r_meter.py <decoded-dir>   Fails unless every anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]

def find(rel):
    return next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)

# 1. MomentBridge.renderLegacy
path = find("com/codex/lmport/MomentBridge.smali")
if not path:
    sys.exit("m10r_meter: MomentBridge.smali not found")
t = open(path, encoding="utf-8", errors="surrogateescape").read()
ms = re.search(r"\.method public static renderLegacy\(.*?\.end method", t, re.S)
anchor = "    invoke-static/range {p3 .. p3}, Lcom/codex/lmport/DenoiseFlow;->begin([I)V\n"
if not ms or ms.group(0).count(anchor) != 1:
    sys.exit("m10r_meter: expected exactly 1 DenoiseFlow.begin anchor in renderLegacy")
body = ms.group(0).replace(anchor, "    invoke-static/range {p1 .. p2}, Lessentialmoments/texture/Meter;->begin([BLjava/lang/Object;)V\n\n" + anchor)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t[:ms.start()] + body + t[ms.end():])

# 2. LegendaryPostProcessor.processM9
path = find("com/codex/lmoments/LegendaryPostProcessor.smali")
if not path:
    sys.exit("m10r_meter: lmoments/LegendaryPostProcessor.smali not found")
t = open(path, encoding="utf-8", errors="surrogateescape").read()
ms = re.search(r"\.method public static processM9\(.*?\.end method", t, re.S)
LUX = re.compile(r'    const/16 (?P<r>v\d+), 0xc8\n(?P<mid>(?:[ \t]*\n|    \.line \d+\n)*    \.local (?P=r), "lux":I\n)')
CCT = re.compile(r'    const/16 (?P<r>v\d+), 0x157c\n(?P<mid>(?:[ \t]*\n|    \.line \d+\n)*    \.local (?P=r), "cct":I\n)')
if not ms or len(LUX.findall(ms.group(0))) != 1 or len(CCT.findall(ms.group(0))) != 1:
    sys.exit("m10r_meter: expected exactly 1 lux and 1 cct constant in processM9 (found %s)" % (str((len(LUX.findall(ms.group(0))), len(CCT.findall(ms.group(0)))) if ms else None),))
body = LUX.sub(lambda m: "    invoke-static/range {p1 .. p1}, Lessentialmoments/texture/Meter;->lux([B)I\n\n    move-result " + m.group("r") + "\n" + m.group("mid"), ms.group(0))
body = CCT.sub(lambda m: "    invoke-static/range {p1 .. p1}, Lessentialmoments/texture/Meter;->cct([B)I\n\n    move-result " + m.group("r") + "\n" + m.group("mid"), body)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t[:ms.start()] + body + t[ms.end():])
print("m10r_meter: Meter.lux/cct feed processM9, Meter.begin added to renderLegacy")
