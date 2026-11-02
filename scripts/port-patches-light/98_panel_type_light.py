#!/usr/bin/env python3
"""Light-base patch 98: the type of the stock lens panel can be set for Legend mode (java: essentialmoments.light.PanelType).

`v2.M.n()` computes the panel type that `L4.o` (the f-number panel) uses to decide which helpers it builds (aperture ruler, lens list with the 35/75mm items, ...). It is renamed to `nStock` and a new
`n()` passes its result through `PanelType.pick`, which returns the persist.em.panel override in Legend mode and logs the stock value (EMPanel).

Usage: 98_panel_type_light.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "v2/M.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("panel_type_light: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
head = ".method public final n()I\n"
if t.count(head) != 1 or "iput v0, p0, Lv2/M;->a:I" not in t:
    sys.exit("panel_type_light: expected exactly 1 n()I in v2.M, found %d" % t.count(head))
t = t.replace(head, ".method public final nStock()I\n")
t = t.rstrip("\n") + ("\n\n.method public final n()I\n    .locals 1\n\n"
                      "    invoke-virtual {p0}, Lv2/M;->nStock()I\n\n    move-result v0\n\n"
                      "    invoke-static {v0}, Lessentialmoments/light/PanelType;->pick(I)I\n\n    move-result v0\n\n"
                      "    iput v0, p0, Lv2/M;->a:I\n\n    return v0\n.end method\n")
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("panel_type_light: v2.M.n() passes through PanelType.pick")
