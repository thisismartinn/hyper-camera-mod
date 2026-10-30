#!/usr/bin/env python3
"""Port patch 63: do not start the port's background M9 service when the camera opens.

`BackgroundCapture.attach(Activity)` (called from the stock Camera activity) attaches the notification-permission prompt and starts `PhotoProcessingService` to resume the
background queue of the full M9 pipeline. With patch 62 no shot is ever handed to that pipeline (style 8 is unreachable), so the method returns immediately.

Usage: 63_no_background_m9.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/fullm9/BackgroundCapture.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("no_background_m9: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public static attach\(Landroid/app/Activity;\)V\n    \.locals \d+\n)")
if len(pat.findall(t)) != 1:
    sys.exit("no_background_m9: expected exactly 1 attach()")
open(path, "w", encoding="utf-8", errors="surrogateescape").write(pat.sub(lambda m: m.group(1) + "    return-void\n", t))
print("no_background_m9: BackgroundCapture.attach is a no-op")
