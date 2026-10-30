#!/usr/bin/env python3
"""Port patch 75: switch for the Leica-edition UI (java: essentialmoments.stock.Theme).

`Sa.b.<clinit>` reads the debug property camera.debug.theme_customize.disabled into `Sa.b.r`; `Pe.b.Y()` (the Leica customized edition check: ro.theme_customize == "LCC" and not r)
is used in about 125 places of the UI. The read now goes through `Theme.disabled()`, which is also true when the system property persist.em.stdui is "1".
Default stays as it was (the Leica UI), so nothing changes until the property is set.

Usage: 75_theme_switch.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "Sa/b.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("theme_switch: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r'(    const-string v0, "camera\.debug\.theme_customize\.disabled"\n\n)    invoke-static \{v0, v\d+\}, LKr/g;->c\(Ljava/lang/String;Z\)Z\n')
if len(pat.findall(t)) != 1:
    sys.exit("theme_switch: expected exactly 1 anchor, found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {}, Lessentialmoments/stock/Theme;->disabled()Z\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("theme_switch: Sa.b.r now comes from Theme.disabled()")
