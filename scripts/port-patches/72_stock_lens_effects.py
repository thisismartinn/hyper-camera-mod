#!/usr/bin/env python3
"""Port patch 72: the stock Lens effects component (v2/z, ComponentRunningCvLens) gets its options for Legend mode.

`j()` builds the option values from camera capability data that a third-party app does not get. For mode 0x100 it now returns the list from
`essentialmoments.bokeh.LensEffects.list` (1000 none, 7 35mm, 3 75mm); other modes run the stock code.

Usage: 72_stock_lens_effects.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "v2/z.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("stock_lens_effects: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
if "ComponentRunningCvLens" not in t:
    sys.exit("stock_lens_effects: v2/z is not the lens component")
pat = re.compile(r"(\.method public final j\(\)\[Ljava/lang/String;\n    \.locals )(\d+)(\n)")
ms = pat.findall(t)
if len(ms) != 1 or int(ms[0][1]) < 1:
    sys.exit("stock_lens_effects: expected exactly 1 j() with a free register, found %r" % (ms,))
ins = ("    invoke-static {p0}, Lessentialmoments/bokeh/LensEffects;->list(Ljava/lang/Object;)[Ljava/lang/String;\n\n    move-result-object v0\n\n    if-eqz v0, :em_stock\n\n"
       "    iput-object v0, p0, Lv2/z;->b:[Ljava/lang/String;\n\n    return-object v0\n\n    :em_stock\n")
t = pat.sub(lambda m: m.group(1) + m.group(2) + m.group(3) + ins, t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("stock_lens_effects: v2/z.j() supplies the Legend lens options")
