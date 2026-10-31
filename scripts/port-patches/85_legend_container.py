#!/usr/bin/env python3
"""Port patch 85: Xiaomi Legend container for M3 photos, added to the final bytes of a Legend photo (java: essentialmoments.stock.LegendContainer).

`MomentBridge.process(byte[], Object)` returns the finished JPEG. It is renamed to `processStyled` and a new `process` calls it and passes the result to `LegendContainer.finish`, so the
container is written after every re-encoding step of the port (which would remove it). Only M3 (style 1) is changed, the others come back untouched.

Usage: 85_legend_container.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/lmport/MomentBridge.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("legend_container: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
head = ".method public static process([BLjava/lang/Object;)[B\n"
if t.count(head) != 1:
    sys.exit("legend_container: expected exactly 1 process(), found %d" % t.count(head))
t = t.replace(head, ".method public static processStyled([BLjava/lang/Object;)[B\n")
t = t.rstrip("\n") + ("\n\n.method public static process([BLjava/lang/Object;)[B\n    .locals 1\n\n"
                      "    invoke-static {p0, p1}, Lcom/codex/lmport/MomentBridge;->processStyled([BLjava/lang/Object;)[B\n\n    move-result-object v0\n\n"
                      "    invoke-static {v0}, Lessentialmoments/stock/LegendContainer;->finish([B)[B\n\n    move-result-object v0\n\n    return-object v0\n.end method\n")
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("legend_container: MomentBridge.process wrapped by LegendContainer.finish")
