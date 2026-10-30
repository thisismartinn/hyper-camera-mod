#!/usr/bin/env python3
"""P14: never report "no wide camera".

`Kr.c.c()` returns the id of the main back camera. It returns -1 when the role map has no role 0 and the `persist.vendor.camera.sensorffrlist`
property cannot be read, which is what a normal app sees (device test 9: "wide camera is lost", zoom item list empty). The 17 Ultra's main back camera
is logical id 0, so this patch turns a final -1 into 0.

Usage: wide_id.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
anchor = re.compile(
    r"(?P<m>\.method public static c\(\)I\s.*?)(?P<t>:cond_(?P<c>\d+)\s+return v0\s+\.end method)", re.S)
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
            if "persist.vendor.camera.sensorffrlist" not in t:
                continue
            for m in anchor.finditer(t):
                body = m.group("m")
                if "Lv6/e;->e()I" in body and "v6/b;->N()" in body.replace("Lv6/b;->N()", "v6/b;->N()") and "const/4 v1, -0x1" in body:
                    hits.append((p, t, m))
if len(hits) != 1:
    sys.exit("wide_id: expected exactly 1 anchor, found %d" % len(hits))
p, t, m = hits[0]
c = m.group("c")
new = (":cond_%s\n    if-ne v0, v1, :cond_wide_ok\n    const/4 v0, 0x0\n    :cond_wide_ok\n    return v0\n.end method" % c)
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start("t")] + new + t[m.end("t"):])
print("wide_id: patched %s" % os.path.relpath(p, root))
