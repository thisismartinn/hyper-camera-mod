#!/usr/bin/env python3
"""Port patch 62: the stock carousel drives the port's style number.

Found by reading the port after the carousel build: a Legend photo is rendered by `MomentBridge.process` with the style number from the preferences file "lmoment_v101"
(key "style"), whose default is 8 = the full M9 pipeline (`FullM9Ui.choice`, `BackgroundCapture.eligible` hands such a shot to the M9 background service). The stock carousel only writes the legend
component value, so M10R/M3 would never be applied. This patch
  1. makes the default (and upper bound) of `FullM9Ui.choice(Context)` 4 (M10R) instead of 8, which also keeps `eligible` (it requires style 8) false for every shot, and
  2. calls `essentialmoments.stock.StyleSync.apply(fragment, item)` at the start of the carousel's item selection `gs(Lc6/d;Item)`, which stores 1 (M3) or 4 (M10R) in the preference.

Usage: 62_style_sync.py <decoded-dir>   Fails unless each anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]


def find(rel_suffix, needle):
    out = []
    for d in sorted(os.listdir(root)):
        if d.startswith("smali"):
            for dp, _, fs in os.walk(os.path.join(root, d)):
                for f in fs:
                    p = os.path.join(dp, f)
                    if p.endswith(rel_suffix):
                        t = open(p, encoding="utf-8", errors="surrogateescape").read()
                        if needle in t:
                            out.append((p, t))
    return out


# 1. default style
hits = find("com/codex/fullm9/FullM9Ui.smali", "choice(Landroid/content/Context;)[I")
if len(hits) != 1:
    sys.exit("style_sync: FullM9Ui not found")
p, t = hits[0]
m = re.search(r"\.method public static choice\(Landroid/content/Context;\)\[I.*?\.end method", t, re.S)
body = m.group(0)
if body.count("const/16 v5, 0x8") != 1 or '"style"' not in body:
    sys.exit("style_sync: FullM9Ui.choice anchor not found exactly once")
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + body.replace("const/16 v5, 0x8", "const/4 v5, 0x4") + t[m.end():])
print("style_sync: default style 8 -> 4 (M10R) in FullM9Ui.choice")

# 2. selection hook
hits = [h for h in find("smali", "FragmentLegendarySelected") if ".field public v43Dialog:" in h[1]]
if len(hits) != 1:
    sys.exit("style_sync: expected exactly 1 style fragment, found %d" % len(hits))
p, t = hits[0]
pat = re.compile(r"(\.method public static (\w+)\(L[\w/$]+;Lcom/android/camera/data/data/d;\)V\n    \.locals \d+\n)(?=.*?\"ItemSelected = \")", re.S)
ms = [m for m in re.finditer(r"\.method public static \w+\(L[\w/$]+;Lcom/android/camera/data/data/d;\)V\n    \.locals \d+\n.*?\.end method", t, re.S) if '"ItemSelected = "' in m.group(0)]
if len(ms) != 1:
    sys.exit("style_sync: expected exactly 1 item selection method, found %d" % len(ms))
m = ms[0]
head = re.match(r"\.method public static \w+\(L[\w/$]+;Lcom/android/camera/data/data/d;\)V\n    \.locals \d+\n", m.group(0)).group(0)
new = head + "    invoke-static {p0, p1}, Lessentialmoments/stock/StyleSync;->apply(Ljava/lang/Object;Ljava/lang/Object;)V\n" + m.group(0)[len(head):]
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("style_sync: StyleSync.apply hooked into the carousel item selection")
