#!/usr/bin/env python3
"""Port patch 61: the Legend style list is M3 and M10R (the 18 Pro's "CMOS" style), M9 is dropped.

The legend component (`ComponentConfigLegendary`, key `pref_legendary_mode_key`) builds its item list in `Q(Object)` with M3 and M9 (the 17 Ultra's stock list). The second item becomes
M10R: name, label `legend_cmos`, and the `legendary_leica_m10r_*` pictures (they exist in the port's resources; the per-device resource mappers already handle "M10R").
The default value and the fallback of `getComponentValue` become M10R.

Usage: 61_legend_styles.py <decoded-dir>   Fails unless every anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
hits = []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        for f in fs:
            if f.endswith(".smali"):
                p = os.path.join(dp, f)
                t = open(p, encoding="utf-8", errors="surrogateescape").read()
                if 'const-string p0, "pref_legendary_mode_key"' in t and 'const-string p0, "ComponentConfigLegendary"' in t:
                    hits.append((p, t))
if len(hits) != 1:
    sys.exit("legend_styles: expected exactly 1 component class, found %d" % len(hits))
p, t = hits[0]


def method(name_sig):
    m = re.search(r"\.method public final %s.*?\.end method" % re.escape(name_sig), t, re.S)
    if not m:
        sys.exit("legend_styles: %s not found" % name_sig)
    return m


q = method("Q(Ljava/lang/Object;)V")
qb = q.group(0)
for old, new in [('const-string v0, "M9"', 'const-string v0, "M10R"'),
                 ("LRh/e;->legend_ccd:I", "LRh/e;->legend_cmos:I"),
                 ("LRh/b;->legendary_leica_m9_template:I", "LRh/b;->legendary_leica_m10r_template:I"),
                 ("LRh/b;->legendary_leica_m9_icon:I", "LRh/b;->legendary_leica_m10r_icon:I"),
                 ("LRh/b;->legendary_leica_m9_text_icon:I", "LRh/b;->legendary_leica_m10r_text_icon:I")]:
    if qb.count(old) != 1:
        sys.exit("legend_styles: Q: expected exactly 1 %r, found %d" % (old, qb.count(old)))
    qb = qb.replace(old, new)
t = t[:q.start()] + qb + t[q.end():]
for sig in ["getComponentValue(I)Ljava/lang/String;", "getDefaultValue(I)Ljava/lang/String;"]:
    m = method(sig)
    body = m.group(0)
    if body.count('"M9"') != 1:
        sys.exit("legend_styles: %s: expected exactly 1 \"M9\"" % sig)
    t = t[:m.start()] + body.replace('"M9"', '"M10R"') + t[m.end():]
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("legend_styles: items M3, M10R; default M10R (%s)" % os.path.relpath(p, root))
