#!/usr/bin/env python3
"""Port patch 82 (size trim): delete assets/fullm9, the data of the port's full M9 pipeline (three ONNX networks, M9 filter parameters, tables; about 65 MB raw).

Nothing reaches that pipeline any more (patch 62 removes the M9 style, patch 63 stops the background service). The M10R / M3 styles use assets/legend18, assets/lm_legend18, assets/leica-v4
and assets/lm_leica-v4. Texture recovery for M10R (patch 68) is a native call without assets.

Usage: 82_drop_fullm9.py <decoded-dir>
"""
import os, shutil, sys

root = sys.argv[1]
d = os.path.join(root, "assets", "fullm9")
if not os.path.isdir(d):
    print("drop_fullm9: assets/fullm9 not found (nothing changed)")
    sys.exit(0)
size = sum(os.path.getsize(os.path.join(b, f)) for b, _, fs in os.walk(d) for f in fs)
shutil.rmtree(d)
print("drop_fullm9: removed assets/fullm9 (%.1f MB)" % (size / 1048576))
