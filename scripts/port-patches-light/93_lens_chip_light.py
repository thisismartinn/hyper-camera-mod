#!/usr/bin/env python3
"""Light-base patch 93: the lens effect chip (java: essentialmoments.bokeh.LensChip) is added to the camera activity.

`com.android.camera.a.onResume` (the base class of the launched `com.android.camera.Camera`) calls `LensChip.attach(Activity)`, which is idempotent. The chip is hidden
while the stock lens UI (persist.em.caps = 1) is active. Tapping it cycles Off / 35mm / 75mm and relaunches the camera.

Usage: 93_lens_chip_light.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/android/camera/a.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("lens_chip_light: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public final onResume\(\)V\n    \.locals \d+\n)")
if len(pat.findall(t)) != 1:
    sys.exit("lens_chip_light: expected exactly 1 onResume(), found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {p0}, Lessentialmoments/bokeh/LensChip;->attach(Landroid/app/Activity;)V\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("lens_chip_light: LensChip.attach called from com.android.camera.a.onResume")
