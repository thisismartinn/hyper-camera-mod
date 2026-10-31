#!/usr/bin/env python3
"""Port patch 77: no first-use feature guides (colour palette intro, original style intro).

`S5.O` (new feature guide manager) keeps the list of guide types it may show in a static list built in its <clinit> from three `Le2/f` enum values; `S5.O.c(...)` filters that
list by what the device supports and passes the result to `S5.O.d(...)`, which shows the guides one after the other and, for an empty list, just runs the finishing callbacks.
The static list is now empty, so none of the three guides is shown and the camera continues as if they were already seen. Other guides (not in that list) are untouched.

Usage: 77_no_feature_guides.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "S5/O.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("no_feature_guides: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"    filled-new-array \{(v\d+), (v\d+), (v\d+)\}, \[Le2/f;\n\n    move-result-object (v\d+)\n")
ms = pat.findall(t)
if len(ms) != 1:
    sys.exit("no_feature_guides: expected exactly 1 anchor in S5/O, found %d" % len(ms))
t = pat.sub(lambda m: "    const/4 %s, 0x0\n\n    new-array %s, %s, [Le2/f;\n" % (m.group(4), m.group(4), m.group(4)), t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("no_feature_guides: S5.O guide list is empty")
