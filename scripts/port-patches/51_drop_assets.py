#!/usr/bin/env python3
"""Port patch 51: delete assets that only belong to removed features.

  * assets/cacnet.onnx, assets/nima-aesthetic.onnx: only `AiVisualReference` (AI composition, hooks removed by patch 50) reads them,
  * assets/legend85-experiment/: only `LegendExperimentActivity` (a diagnostic screen nothing launches) reads it.

Kept on purpose: assets/leica-v4 (`ModelAssetCheck` verifies and repairs it, the style path needs it), assets/lm_leica-v4, assets/fullm9 (M9 path until the style list is cut), assets/leica-v43-ui (the port's style dialog).

Usage: 51_drop_assets.py <decoded-dir>   Fails when a listed asset is missing.
"""
import os, shutil, sys

root = sys.argv[1]
total = 0
for rel in ["assets/cacnet.onnx", "assets/nima-aesthetic.onnx", "assets/legend85-experiment"]:
    p = os.path.join(root, rel)
    if not os.path.exists(p):
        sys.exit("drop_assets: %s not found" % rel)
    if os.path.isdir(p):
        total += sum(os.path.getsize(os.path.join(dp, f)) for dp, _, fs in os.walk(p) for f in fs)
        shutil.rmtree(p)
    else:
        total += os.path.getsize(p)
        os.remove(p)
print("drop_assets: removed %.1f MB" % (total / 1e6))
