#!/usr/bin/env python3
"""Light-base patch 96: framing of the 35mm lens effect, Xiaomi Legend container for M3 photos and the M9 EXIF tags for M10R photos (java: essentialmoments.bokeh.Crop35, essentialmoments.stock.LegendContainer).

The new `process` returns the camera's JPEG untouched when persist.em.process=0 (diagnostic), otherwise first passes the camera JPEG to `Crop35.apply` (centered crop for the 35mm effect in a BOKEH session, scaled back to the full photo size; unchanged otherwise).

`LegendaryPostProcessor.process(byte[], Object)` returns the finished JPEG. It is renamed to `processStyled` and a new `process` calls it and passes the result to
`LegendContainer.finish`, so the container is written after every re-encoding step of the port. M3 gets the container (the Gallery names the style and offers its processing from it),
M10R gets the official M9 EXIF tags and the customize segment; the style comes from StyleSync.

Usage: 96_legend_container_light.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/LegendaryPostProcessor.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("legend_container_light: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
head = ".method public static process([BLjava/lang/Object;)[B\n"
if t.count(head) != 1:
    sys.exit("legend_container_light: expected exactly 1 process(), found %d" % t.count(head))
t = t.replace(head, ".method public static processStyled([BLjava/lang/Object;)[B\n")
t = t.rstrip("\n") + ("\n\n.method public static process([BLjava/lang/Object;)[B\n    .locals 1\n\n"
                      "    invoke-static {}, Lessentialmoments/light/Bypass;->skip()Z\n\n    move-result v0\n\n    if-eqz v0, :em_process\n\n    return-object p0\n\n    :em_process\n\n"
                      "    invoke-static {p0}, Lessentialmoments/bokeh/Crop35;->apply([B)[B\n\n    move-result-object p0\n\n"
                      "    invoke-static {p0, p1}, Lcom/codex/leicaapp/LegendaryPostProcessor;->processStyled([BLjava/lang/Object;)[B\n\n    move-result-object v0\n\n"
                      "    invoke-static {v0}, Lessentialmoments/stock/LegendContainer;->finish([B)[B\n\n    move-result-object v0\n\n    return-object v0\n.end method\n")
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("legend_container_light: LegendaryPostProcessor.process wrapped by LegendContainer.finish")
