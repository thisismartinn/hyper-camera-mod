#!/usr/bin/env python3
"""Light-base patch 95: the stock carousel drives the style the rest of the build reads (java: essentialmoments.stock.StyleSync).

At the start of the carousel's item selection (the static method of the style fragment that logs "ItemSelected = "), `StyleSync.apply(fragment, item)` stores 1 (M3) or 4 (M10R) in the
preferences "lmoment_v101", in PreviewStyle (live black and white look for M3) and as the port's mode flag (LegendaryPostProcessor.setMode).

Usage: 95_style_sync_light.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
hits = []
for d in sorted(os.listdir(root)):
    if d.startswith("smali"):
        for dp, _, fs in os.walk(os.path.join(root, d)):
            for f in fs:
                if f.endswith(".smali"):
                    p = os.path.join(dp, f)
                    t = open(p, encoding="utf-8", errors="surrogateescape").read()
                    if "FragmentLegendarySelected" in t and ".field public v43Dialog:" in t:
                        hits.append((p, t))
if len(hits) != 1:
    sys.exit("style_sync_light: expected exactly 1 style fragment, found %d" % len(hits))
p, t = hits[0]
ms = [m for m in re.finditer(r"\.method public static \w+\(L[\w/$]+;Lcom/android/camera/data/data/d;\)V\n    \.locals \d+\n.*?\.end method", t, re.S) if '"ItemSelected = "' in m.group(0)]
if len(ms) != 1:
    sys.exit("style_sync_light: expected exactly 1 item selection method, found %d" % len(ms))
m = ms[0]
head = re.match(r"\.method public static \w+\(L[\w/$]+;Lcom/android/camera/data/data/d;\)V\n    \.locals \d+\n", m.group(0)).group(0)
new = head + "    invoke-static {p0, p1}, Lessentialmoments/stock/StyleSync;->apply(Ljava/lang/Object;Ljava/lang/Object;)V\n" + m.group(0)[len(head):]
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("style_sync_light: StyleSync.apply hooked into the carousel item selection")
