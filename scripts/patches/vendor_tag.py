#!/usr/bin/env python3
"""P12: do not call the hidden `CameraMetadataNative.setupGlobalVendorTagDescriptor()`.

The camera calls this hidden static method directly (guarded by the "is Xiaomi/HyperOS" flag) in `v6.b.Q` and `v6.d.a`. It is not part of the public SDK, so for a normal app
the call fails to link and throws NoSuchMethodError in `Camera.onCreate` (device test 6). The Android framework sets up vendor tags itself when it connects to the camera
service, and the port does not make this call. This patch deletes the call instructions.

Usage: vendor_tag.py <decoded-dir> [expected-count=2]
"""
import os, re, sys

root = sys.argv[1]
expected = int(sys.argv[2]) if len(sys.argv) > 2 else 2
call = re.compile(r"^[ \t]*invoke-static \{\}, Landroid/hardware/camera2/impl/CameraMetadataNative;->setupGlobalVendorTagDescriptor\(\)V[ \t]*\n", re.M)

total, files = 0, []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        for f in fs:
            if not f.endswith(".smali"):
                continue
            p = os.path.join(dp, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            n = len(call.findall(t))
            if n:
                total += n
                files.append((p, t, n))
if total != expected:
    sys.exit("vendor_tag: expected %d calls, found %d" % (expected, total))
for p, t, n in files:
    open(p, "w", encoding="utf-8", errors="surrogateescape").write(call.sub("", t))
print("vendor_tag: removed %d calls in %s" % (total, ", ".join(os.path.relpath(p, root) for p, _, _ in files)))
