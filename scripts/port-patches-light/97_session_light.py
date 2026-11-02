#!/usr/bin/env python3
"""Light-base patch 97: the Legend session is made by the port's session code (java: essentialmoments.light.Session).

The stock camera calls `CameraDevice.createCaptureSession(SessionConfiguration)` in two places (the session creator of the camera thread and the helper with the `setSessionParameters` call).
Nothing in this port redirects them to `SoftwareRaw.createSession`, so the Legend extension session (BOKEH lens effects, viewfinder look stage, result logs) is never used. Both calls now go to
`Session.create(device, config)`: in Legend mode the port's session, otherwise (or with persist.em.session=stock) the stock call. Calls inside com/codex and the image codec reprocessors are left alone.

Usage: 97_session_light.py <decoded-dir>   Fails unless exactly 2 stock call sites are found.
"""
import os, re, sys

root = sys.argv[1]
CALL = re.compile(r"invoke-virtual \{(?P<dev>[vp]\d+), (?P<cfg>[vp]\d+)\}, Landroid/hardware/camera2/CameraDevice;->createCaptureSession\(Landroid/hardware/camera2/params/SessionConfiguration;\)V")
found = []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        rel = os.path.relpath(dp, os.path.join(root, d)).replace(os.sep, "/")
        if rel.startswith("com/codex") or rel.startswith("com/xiaomi/camera/imagecodec") or rel.startswith("essentialmoments"):
            continue
        for f in fs:
            if f.endswith(".smali"):
                p = os.path.join(dp, f)
                t = open(p, encoding="utf-8", errors="surrogateescape").read()
                n = len(CALL.findall(t))
                if n:
                    found.append((p, t, n))
if sum(n for _, _, n in found) != 2 or any(n != 1 for _, _, n in found):
    sys.exit("session_light: expected exactly 2 stock call sites (one per file), found %s" % [(os.path.basename(p), n) for p, _, n in found])
for p, t, _ in found:
    t = CALL.sub(lambda m: "invoke-static {%s, %s}, Lessentialmoments/light/Session;->create(Landroid/hardware/camera2/CameraDevice;Landroid/hardware/camera2/params/SessionConfiguration;)V" % (m.group("dev"), m.group("cfg")), t)
    open(p, "w", encoding="utf-8", errors="surrogateescape").write(t)
    print("session_light: stock createCaptureSession redirected in " + os.path.relpath(p, root))
