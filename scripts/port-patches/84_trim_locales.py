#!/usr/bin/env python3
"""Port patch 84 (size trim): remove the translated resources (res/values-<language>), keeping the default and English ones.

About 200 language folders, 24 MB of string tables. Other qualifiers (night, land, sw*dp, v*, density) are not touched. The default `values` folder stays, so every string still resolves.

Usage: 84_trim_locales.py <decoded-dir>
"""
import os, re, shutil, sys

root = sys.argv[1]
res = os.path.join(root, "res")
LANG = re.compile(r"^values-(?:([a-z]{2,3})(?:-r[A-Z]{2})?|b\+.+)$")
removed, size = 0, 0
for d in sorted(os.listdir(res)):
    m = LANG.match(d)
    if not m:
        continue
    lang = m.group(1)
    if lang == "en" or d.startswith("values-b+en"):
        continue
    p = os.path.join(res, d)
    size += sum(os.path.getsize(os.path.join(b, f)) for b, _, fs in os.walk(p) for f in fs)
    shutil.rmtree(p)
    removed += 1
print("trim_locales: %d language folders removed (%.1f MB of XML)" % (removed, size / 1048576))
