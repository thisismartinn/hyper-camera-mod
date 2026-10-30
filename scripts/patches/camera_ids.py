#!/usr/bin/env python3
"""P11: accept the camera id list a normal app is given.

`v6.b.M(CameraManager, boolean)` calls `CameraManager.getCameraIdList()` and only returns it when its length equals the system property
`persist.vendor.cameraid.totalnum` (9 on the 17 Ultra). A normal app is given only `[0, 1]` (the system camera uses a hidden method), so the app
logs "Some camera id may be lost", returns an empty list and refuses to open a camera (device test 5). This patch returns the list whenever it is non-null.
It does not recreate the other ids; lens switching that depends on them may not work (experiment, step 1 of the lens layer).

Usage: camera_ids.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
anchor = re.compile(
    r"(?P<a>array-length p1, v2\s+if-eq p0, p1, :cond_(?P<c>\d+)\s+)goto :goto_\d+(?P<tail>\s+:cond_(?P=c)\s+return-object v2)")
hits = []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        for f in fs:
            if not f.endswith(".smali"):
                continue
            p = os.path.join(dp, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            if "persist.vendor.cameraid.totalnum" in t and "Some camera id may be lost" in t:
                hits += [(p, t, m) for m in anchor.finditer(t)]
if len(hits) != 1:
    sys.exit("camera_ids: expected exactly 1 anchor, found %d" % len(hits))
p, t, m = hits[0]
new = m.group("a") + "goto :cond_" + m.group("c") + m.group("tail")
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("camera_ids: patched %s" % os.path.relpath(p, root))
