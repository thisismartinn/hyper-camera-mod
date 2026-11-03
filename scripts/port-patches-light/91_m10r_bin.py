#!/usr/bin/env python3
"""Light-base patch 91: the M9 style of com.codex.leicaapp.LegendaryPostProcessor.process renders with the M10R filter-parameter file.

In process(), the M9 branch loads `m9ModelPath` right before the native applyWarmOriginalFilter call (constants -0.95 density, 0.3 warmth).
After that load this adds a call to essentialmoments.light.M10rBin.path(String), which returns the M10R file (assets/legend18) or the
original path (persist.em.m10r=0, or any failure). The style models and the rest of the chain stay the port's own.

Usage: 91_m10r_bin.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/LegendaryPostProcessor.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("m10r_bin: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
m = re.search(r"\.method public static process\(\[BLjava/lang/Object;\)\[B.*?\.end method", t, re.S)
if not m:
    sys.exit("m10r_bin: process() not found")
body = m.group(0)
pat = re.compile(
    r"(?P<load>    sget-object v22, Lcom/codex/leicaapp/LegendaryPostProcessor;->m9ModelPath:Ljava/lang/String;\n)"
    r"(?P<rest>\n?    int-to-float v5, v13\n(?:\n)?    const v28, -0x408ccccd[^\n]*\n)")
hits = list(pat.finditer(body))
if len(hits) != 1:
    sys.exit("m10r_bin: expected exactly 1 M9 filter-parameter load before applyWarmOriginalFilter, found %d" % len(hits))
h = hits[0]
add = ("\n    invoke-static/range {v22 .. v22}, Lessentialmoments/light/M10rBin;->path(Ljava/lang/String;)Ljava/lang/String;\n\n"
       "    move-result-object v22\n")
new = body[:h.end("load")] + add + body[h.end("load"):]

# the numbers of the filter call: v23 lux, v24 cct, v25 1.0, v26 time, v27 denoise, v28 density (-0.95), v29 warmth (0.3)
call = re.compile(r"(?P<l> *)invoke-static/range \{v21 \.\. v29\}, Lcom/codex/leicaapp/LegendaryPostProcessor;->applyWarmOriginalFilter\(Landroid/graphics/Bitmap;Ljava/lang/String;FFFFFFF\)Z\n")
calls = list(call.finditer(new))
if len(calls) != 1:
    sys.exit("m10r_bin: expected exactly 1 applyWarmOriginalFilter call in process(), found %d" % len(calls))
c = calls[0]
hook = ""
for reg, name in (("v23", "lux"), ("v24", "cct"), ("v27", "denoise"), ("v28", "density"), ("v29", "warmth")):
    hook += ("    invoke-static/range {%s .. %s}, Lessentialmoments/light/M10rBin;->%s(F)F\n\n    move-result %s\n\n" % (reg, reg, name, reg))
new = new[:c.start()] + hook + new[c.start():]

# automatic white balance: measure the picture before the style stage, restore a share of its balance after the warm filter
style = re.compile(r"(?P<l> *)invoke-static \{v3, v5, v13, v11\}, Lcom/codex/leicaapp/LegendaryPostProcessor;->applyStyleOriented\(Landroid/graphics/Bitmap;III\)Z\n")
styles = list(style.finditer(new))
if len(styles) != 1:
    sys.exit("m10r_bin: expected exactly 1 applyStyleOriented call in process(), found %d" % len(styles))
s = styles[0]
new = (new[:s.start()] + "    invoke-static {v3}, Lessentialmoments/light/M10rBin;->before(Landroid/graphics/Bitmap;)V\n\n"
       + "    invoke-static {v3}, Lessentialmoments/light/M10rBin;->lut1(Landroid/graphics/Bitmap;)V\n\n" + new[s.start():])
warm = re.compile(r"(?P<call> *invoke-static/range \{v21 \.\. v29\}, Lcom/codex/leicaapp/LegendaryPostProcessor;->applyWarmOriginalFilter\(Landroid/graphics/Bitmap;Ljava/lang/String;FFFFFFF\)Z\n\n? *move-result v0\n)")
warms = list(warm.finditer(new))
if len(warms) != 1:
    sys.exit("m10r_bin: expected exactly 1 applyWarmOriginalFilter result in process(), found %d" % len(warms))
w = warms[0]
new = new[:w.end()] + "\n    invoke-static {v3}, Lessentialmoments/light/M10rBin;->after(Landroid/graphics/Bitmap;)V\n" + new[w.end():]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("m10r_bin: M9 style filter parameters go through M10rBin.path, its numbers through M10rBin.lux/cct/denoise/density/warmth in " + rel)
