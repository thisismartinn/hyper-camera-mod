#!/usr/bin/env python3
"""Port patch 78: no first-use guide dialogs at all (including the Legend / Essential Moment intro).

`S5.O` shows every guide through two routines: `d(Camera, ArrayList, int, Runnable, callback)` (a list of guides one after the other; an empty list only runs the finishing
callbacks) and `e(int, Camera)` (one guide when the screen is started). `d` now clears the list it is given and `e` returns at once. Patch 77 already emptied the default list;
this one also covers the lists built elsewhere (`Camera` builds its own for mode changes).

Usage: 78_no_guide_dialogs.py <decoded-dir>   Fails unless both anchors match exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "S5/O.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("no_guide_dialogs: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pd = re.compile(r"(\.method public static d\(Lcom/android/camera/Camera;Ljava/util/ArrayList;ILBo/a;LAk/s;\)V\n    \.locals \d+\n)")
pe = re.compile(r"(\.method public static e\(ILcom/android/camera/Camera;\)V\n    \.locals \d+\n)")
if len(pd.findall(t)) != 1 or len(pe.findall(t)) != 1:
    sys.exit("no_guide_dialogs: anchors d=%d e=%d" % (len(pd.findall(t)), len(pe.findall(t))))
t = pd.sub(lambda m: m.group(1) + "    invoke-virtual/range {p1 .. p1}, Ljava/util/ArrayList;->clear()V\n\n", t)
t = pe.sub(lambda m: m.group(1) + "    return-void\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("no_guide_dialogs: S5.O.d clears its list, S5.O.e returns")
