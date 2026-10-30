#!/usr/bin/env python3
"""Port patch 21: the zoom strip of Legendary mode (0x100) is the 17 Ultra's list.

Device test 13: patch 20 did not change the strip. `getSupportedBackZoomOuterValues` (`T(IZ)[F` in the class that logs
"getSupportedBackZoomOuterValues(): supportedZoomRatios = ") starts from `S(I)[F`, the default list per mode; mode 0x100 has no case there and gets the
generic [0.7, 1, 2, 5, 10]. The device config's `d1()` that patch 20 changed is only read by another method. This patch returns
[0.6, 1, 2, 3.2, 4.3, 8.6] from `S(I)[F` for mode 0x100 (the strip of the 17 Ultra's own Leica Essential mode).

Usage: 21_zoom_default.py <decoded-dir>   Fails unless the anchors match exactly once.
"""
import os, re, sys

root = sys.argv[1]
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
            if "getSupportedBackZoomOuterValues(): supportedZoomRatios = " in t:
                hits.append((p, t))
if len(hits) != 1:
    sys.exit("zoom_default: expected 1 class with the strip log, found %d" % len(hits))
p, t = hits[0]
mt = re.search(r"\.method public static T\(IZ\)\[F.*?\.end method", t, re.S)
first = re.search(r"invoke-static \{p0\}, L[\w/$]+;->(\w+)\(I\)\[F", mt.group(0)) if mt else None
if not first:
    sys.exit("zoom_default: T(IZ) does not start from a (I)[F default list")
name = first.group(1)
ms = list(re.finditer(r"(\.method public static %s\(I\)\[F\n    \.locals \d+\n)" % re.escape(name), t))
if len(ms) != 1:
    sys.exit("zoom_default: expected 1 %s(I)[F, found %d" % (name, len(ms)))
m = ms[0]
end = t.index("\n.end method", m.end())
ins = ("    const/16 v0, 0x100\n    if-ne p0, v0, :cond_zs_orig\n    const/4 v0, 0x6\n    new-array v0, v0, [F\n"
       "    fill-array-data v0, :zs_data\n    return-object v0\n    :cond_zs_orig\n")
data = ("\n    :zs_data\n    .array-data 4\n        0.6f\n        1.0f\n        2.0f\n        3.4f\n        4.3f\n        8.6f\n    .end array-data")
new = t[:m.end()] + ins + t[m.end():end] + data + t[end:]
open(p, "w", encoding="utf-8", errors="surrogateescape").write(new)
print("zoom_default: %s -> mode 0x100 returns 0.6, 1, 2, 3.4, 4.3, 8.6 (%s)" % (name, os.path.relpath(p, root)))
