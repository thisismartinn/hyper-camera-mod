#!/usr/bin/env python3
"""Port patch 40 (diagnostic): log zoom ratio and focal length of every few capture results (tag EMLens).

`CameraZoomCalibration.observe(CaptureResult)` is called by the port's capture chain for each result. This patch calls
`essentialmoments.probe.LensLog.log(result)` at its start, to see at which zoom ratio the HAL switches to the tele lens (device test 14: tele only from about 3.6x).

Usage: 40_lens_log.py <decoded-dir>
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/CameraZoomCalibration.smali"
path = None
for d in sorted(os.listdir(root)):
    if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel)):
        path = os.path.join(root, d, rel)
        break
if not path:
    sys.exit("lens_log: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public static observe\(Landroid/hardware/camera2/CaptureResult;\)V\n    \.locals \d+\n)")
ms = pat.findall(t)
if len(ms) != 1:
    sys.exit("lens_log: expected exactly 1 observe(), found %d" % len(ms))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {p0}, Lessentialmoments/probe/LensLog;->log(Landroid/hardware/camera2/CaptureResult;)V\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("lens_log: patched observe()")
