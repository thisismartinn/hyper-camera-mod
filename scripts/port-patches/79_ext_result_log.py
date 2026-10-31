#!/usr/bin/env python3
"""Port patch 79 (diagnostic): log the zoom ratio, crop region and focal length of the extension session's capture results (tag EMLens).

`OemExtensionSession$2.onCaptureResultAvailable` receives every result of the Legend session; `LensLog.log(result)` (two lines a second at most) shows what the camera applied,
for example whether a BOKEH session follows the zoom requested by the lens effect chip.

Usage: 79_ext_result_log.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/OemExtensionSession$2.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("ext_result_log: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public onCaptureResultAvailable\(Landroid/hardware/camera2/CameraExtensionSession;Landroid/hardware/camera2/CaptureRequest;Landroid/hardware/camera2/TotalCaptureResult;\)V\n    \.locals \d+\n)")
if len(pat.findall(t)) != 1:
    sys.exit("ext_result_log: expected exactly 1 onCaptureResultAvailable, found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {p3}, Lessentialmoments/probe/LensLog;->log(Landroid/hardware/camera2/CaptureResult;)V\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("ext_result_log: LensLog.log added to onCaptureResultAvailable")
