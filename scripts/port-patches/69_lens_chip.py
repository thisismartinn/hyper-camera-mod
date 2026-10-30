#!/usr/bin/env python3
"""Port patch 69: the lens effect chip (java: essentialmoments.bokeh.LensChip) is added to the camera activity.

`MomentBridge.attach(Activity)` runs when the camera activity attaches; the chip is added there, before the background M9 hook.

Usage: 69_lens_chip.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/lmport/MomentBridge.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("lens_chip: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public static attach\(Landroid/app/Activity;\)V\n    \.locals \d+\n\n    \.prologue\n    \.line 73\n)")
if len(pat.findall(t)) != 1:
    sys.exit("lens_chip: expected exactly 1 attach(), found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {p0}, Lessentialmoments/bokeh/LensChip;->attach(Landroid/app/Activity;)V\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("lens_chip: LensChip.attach added to MomentBridge.attach")
