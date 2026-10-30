#!/usr/bin/env python3
"""Port patch 20: the Legend mode zoom strip of the 17 Ultra (0.6, 1, 2, 3.2, 4.3, 8.6).

The port treats Legendary (256) and Pro (167) as "adaptive" modes (`AdaptiveLens.mode`), so `CameraZoomCalibration.stockOptical()` is false for them and
its device config `d1()` (the zoom strip source) returns the generic list [0.7, 1, 2, 5, 10] instead of `NezhaLensConfig.d1()`. This patch
  1. removes the `stockOptical()` gate in the device config's `d1()` (the class that calls `NezhaLensConfig.d1()`), and
  2. gives `NezhaLensConfig.d1()` the stock nezha list for mode 0x100 (0.6, 1, 2, 3.2, 4.3, 8.6; the 17 Ultra's own camera app shows exactly this strip in Leica Essential).

Usage: 20_zoom_strip.py <decoded-dir>   Fails unless each anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]


def smali_files():
    for d in sorted(os.listdir(root)):
        if d.startswith("smali"):
            for dp, _, fs in os.walk(os.path.join(root, d)):
                for f in fs:
                    if f.endswith(".smali"):
                        yield os.path.join(dp, f)


# 1. gate in the device config d1()
gate = re.compile(
    r"(\.method public final d1\(\)Landroid/util/SparseArray;.*?)"
    r"invoke-static \{\}, Lcom/codex/leicaapp/CameraZoomCalibration;->stockOptical\(\)Z\s+move-result v0\s+if-eqz v0, (:cond_\d+)",
    re.S)
hits = []
for p in smali_files():
    t = open(p, encoding="utf-8", errors="surrogateescape").read()
    if "NezhaLensConfig;->d1()" in t:
        hits += [(p, t, m) for m in gate.finditer(t)]
if len(hits) != 1:
    sys.exit("zoom_strip: expected 1 gate, found %d" % len(hits))
p, t, m = hits[0]
new = m.group(1) + "const/4 v0, 0x1\n    if-eqz v0, " + m.group(2)
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("zoom_strip: gate removed in " + os.path.relpath(p, root))

# 2. stock list for mode 0x100
p = os.path.join(root, [d for d in sorted(os.listdir(root)) if os.path.exists(os.path.join(root, d, "com/codex/leicaapp/NezhaLensConfig.smali"))][0],
                 "com/codex/leicaapp/NezhaLensConfig.smali")
t = open(p, encoding="utf-8", errors="surrogateescape").read()
md = re.search(r"\.method public static d1\(\)Landroid/util/SparseArray;.*?\.end method", t, re.S)
body = md.group(0)
arr = re.compile(r"filled-new-array \{v2, v3, v4, v5, v6\}, \[Ljava/lang/Float;\s+move-result-object v1\n")
if len(arr.findall(body)) != 1 or ".locals 9" not in body:
    sys.exit("zoom_strip: NezhaLensConfig.d1 anchor not found exactly once")
# six values need new-array/aput-object (filled-new-array takes at most five registers)
put = ["    const/high16 v10, 0x40000000    # 2.0f\n    invoke-static {v10}, Ljava/lang/Float;->valueOf(F)Ljava/lang/Float;\n    move-result-object v9\n",
       "    const/4 v10, 0x6\n    new-array v1, v10, [Ljava/lang/Float;\n"]
for i, r in enumerate(["v2", "v3", "v9", "v4", "v5", "v6"]):
    put.append("    const/4 v10, 0x%d\n    aput-object %s, v1, v10\n" % (i, r))
body = body.replace(".locals 9", ".locals 11")
# the tele button sits at 3.4x (where the camera hands over to the tele lens on this device) instead of the stock 3.2x
if body.count("const v1, 0x404ccccd    # 3.2f") != 1:
    sys.exit("zoom_strip: expected one 3.2f constant in NezhaLensConfig.d1")
body = body.replace("const v1, 0x404ccccd    # 3.2f", "const v1, 0x4059999a    # 3.4f")
nb = arr.sub("".join(put), body)
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:md.start()] + nb + t[md.end():])
print("zoom_strip: NezhaLensConfig.d1 mode 0x100 -> 0.6, 1, 2, 3.4, 4.3, 8.6")
