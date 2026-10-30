#!/usr/bin/env python3
"""Port patch 74: run the port's `MomentBridge.attach(Activity)` from the real camera activity.

The port calls `MomentBridge.attach` from `com.xiaomi.camera.CameraActivity.onResume`, but the activity that is actually launched is `com.android.camera.Camera`, which extends
`com.android.camera.a` and never reaches that class. So attach never ran: the saved style was not applied to the live preview at start (the M3 look was lost on reopening),
and the lens effect chip was never added. `com.android.camera.a.onResume` now calls it as well (it is idempotent).

Usage: 74_attach_on_resume.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/android/camera/a.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("attach_on_resume: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public final onResume\(\)V\n    \.locals \d+\n)")
if len(pat.findall(t)) != 1:
    sys.exit("attach_on_resume: expected exactly 1 onResume(), found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {p0}, Lcom/codex/lmport/MomentBridge;->attach(Landroid/app/Activity;)V\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("attach_on_resume: MomentBridge.attach called from com.android.camera.a.onResume")
