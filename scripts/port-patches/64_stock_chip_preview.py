#!/usr/bin/env python3
"""Port patch 64: keep the stock style chip and make the live preview look follow the carousel.

1. `FullM9Ui.updateBadge(View)` is the single entry the port uses to replace the stock chip icon (view 0x7f0b0c22) with its own sample-photo badge (`ToneBadge`).
   It becomes a no-op so the stock chip code in `z4/K` (which already knows "M3" / "M9" / "M10R") stays in charge.
2. The viewfinder look is one GLSL branch per style in `PreviewTone.LOOK` (uniform `lmTone`: 1 = M3, 4 = M10R). The M3 branch gets a stronger black-and-white contrast and
   the M10R branch becomes visibly closer to the processed result (deeper contrast, slightly lower saturation, cool shadows, vignette). Look values were chosen by eye.

Usage: 64_stock_chip_preview.py <decoded-dir>   Fails unless the look anchors match (the same number of times: the shader text is repeated per variant) and updateBadge exists once.
"""
import os, re, sys

root = sys.argv[1]

def find(rel):
    for d in sorted(os.listdir(root)):
        p = os.path.join(root, d, rel)
        if d.startswith("smali") and os.path.exists(p):
            return p
    sys.exit("stock_chip_preview: %s not found" % rel)

def rw(path, fn):
    t = open(path, encoding="utf-8", errors="surrogateescape").read()
    open(path, "w", encoding="utf-8", errors="surrogateescape").write(fn(t))

def badge(t):
    pat = re.compile(r"(\.method public static updateBadge\(Landroid/view/View;\)V\n    \.locals \d+\n)")
    if len(pat.findall(t)) != 1:
        sys.exit("stock_chip_preview: expected exactly 1 FullM9Ui.updateBadge")
    return pat.sub(lambda m: m.group(1) + "    return-void\n", t)

M3_OLD = "if(m==1){float v=clamp((y-0.5)*1.08+0.5,0.0,1.0);return vec3(v);}"
M3_NEW = "if(m==1){float v=clamp((y-0.5)*1.22+0.5,0.0,1.0);return vec3(v);}"
M10_OLD = "else if(m==4){c=lmSat(c,0.96);c=(c-0.5)*1.03+0.5;float v=smoothstep(0.25,0.78,length(uv-vec2(0.5)));c*=1.0-0.12*v;}"
M10_NEW = ("else if(m==4){c=lmSat(c,0.90);c=(c-0.5)*1.10+0.5;float sh=1.0-smoothstep(0.0,0.45,y);c+=vec3(-0.010,0.004,0.014)*sh;"
           "c=mix(c,c*c*(3.0-2.0*c),0.35);float v=smoothstep(0.25,0.78,length(uv-vec2(0.5)));c*=1.0-0.15*v;}")

def look(t):
    counts = [t.count(M3_OLD), t.count(M10_OLD)]
    if counts[0] < 1 or counts[0] != counts[1]:
        sys.exit("stock_chip_preview: look anchors not found equally often: %s" % counts)
    return t.replace(M3_OLD, M3_NEW).replace(M10_OLD, M10_NEW)

rw(find("com/codex/fullm9/FullM9Ui.smali"), badge)
rw(find("com/codex/lmport/PreviewTone.smali"), look)
print("stock_chip_preview: stock chip kept, preview looks updated")
