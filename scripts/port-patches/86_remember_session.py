#!/usr/bin/env python3
"""Port patch 86: lets the blur slider apply a new strength at once.

`OemExtensionSession.setSingleRepeatingRequest` is where the app starts the repeating request of the Legend session. `LensZoom.remember(this)` keeps the session so that
`LensZoom.refresh()` can send the same repeating request again (request() adds the current blur strength every time).

Usage: 86_remember_session.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/OemExtensionSession.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("remember_session: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public declared-synchronized setSingleRepeatingRequest\(Landroid/hardware/camera2/CaptureRequest;Ljava/util/concurrent/Executor;Landroid/hardware/camera2/CameraCaptureSession\$CaptureCallback;\)I\n    \.locals \d+\n)")
if len(pat.findall(t)) != 1:
    sys.exit("remember_session: expected exactly 1 anchor, found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {p0}, Lessentialmoments/bokeh/LensZoom;->remember(Ljava/lang/Object;)V\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("remember_session: LensZoom.remember added to setSingleRepeatingRequest")
