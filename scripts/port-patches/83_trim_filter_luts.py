#!/usr/bin/env python3
"""Port patch 83 (size trim): replace the stock photo / video filter LUT images in res/raw (lut_*.png, about 31 MB) with a 1x1 PNG.

They belong to the stock camera's filter list (normal, AI scene, portrait star, makeup, video, ...), which this app does not offer. The resources stay defined, so the build does not
change; only code that loads one of these filters would get a blank image. Names that could belong to the black-and-white / Leica styles are kept.

Usage: 83_trim_filter_luts.py <decoded-dir>
"""
import base64, os, sys

root = sys.argv[1]
raw = os.path.join(root, "res", "raw")
PNG = base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==")
KEEP = ("bw", "leica", "legend", "m9", "m3", "m10", "cmos", "ccd", "mono")
if not os.path.isdir(raw):
    print("trim_filter_luts: res/raw not found (nothing changed)")
    sys.exit(0)
count, saved = 0, 0
for f in sorted(os.listdir(raw)):
    if not (f.startswith("lut_") and f.endswith(".png")) or any(k in f.lower() for k in KEEP):
        continue
    p = os.path.join(raw, f)
    saved += os.path.getsize(p) - len(PNG)
    tmp = p + ".tmp"
    with open(tmp, "wb") as fh:  # a new file, so hard-linked copies of the tree stay intact
        fh.write(PNG)
    os.replace(tmp, p)
    count += 1
print("trim_filter_luts: %d filter LUT images replaced by a 1x1 PNG (%.1f MB less)" % (count, saved / 1048576))
