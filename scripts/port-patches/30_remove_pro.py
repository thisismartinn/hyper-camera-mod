#!/usr/bin/env python3
"""Port patch 30: drop the Pro mode (id 0xa7 / 167) from the mode registry.

The registry class (`Lt3/a;`-style, found by its `Lcom/android/camera/module/entry/a;->support()Z` loop) builds a SparseArray of mode entries in `d()`.
This patch skips the entry whose module id is 0xa7, so Pro is not offered in the mode strip. The port registers only Pro and Legendary, so Legendary stays as the
only mode.

Usage: 30_remove_pro.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
anchor = re.compile(
    r"(?P<m>\.method public static d\(\)Landroid/util/SparseArray;\s+\.locals )7(?P<mid>.*?"
    r"invoke-interface \{v5\}, Ly3/u;->getModuleId\(\)I\s+move-result v6\n)(?P<tail>\s+invoke-virtual \{v1, v6, v5\}, Landroid/util/SparseArray;->put\(ILjava/lang/Object;\)V)",
    re.S)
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
            if "Lcom/android/camera/module/entry/a;->support()Z" in t and "->getModuleId()I" in t:
                hits += [(p, t, m) for m in anchor.finditer(t) if "\n.end method" not in m.group("mid")]
if len(hits) != 1:
    sys.exit("remove_pro: expected exactly 1 anchor, found %d" % len(hits))
p, t, m = hits[0]
new = (m.group("m") + "8" + m.group("mid") +
       "    const/16 v7, 0xa7\n    if-eq v6, v7, :cond_0\n" + m.group("tail"))
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("remove_pro: patched " + os.path.relpath(p, root))
