#!/usr/bin/env python3
"""Port patch 73: the photo's legendmode value follows the style (M9 = 1, M3 = 2, M10R = 3) instead of always 1 (java: essentialmoments.stock.LegendTag).

`LeicaMark` (com/codex/lmoments) writes EXIF tag 0x88b0 in three places that all use the constant 1:
  1. minimalExifPayload: putEntry(..., 0x88b0, type 1, count 1, value 1L),
  2. writeLegend: the value byte of the IFD entry,
  3. markCustomize: the "88b0":"1" entry of the customize JSON template.
JpegMetadata.writeMomentEntry (the EXIF copy of the source) writes the same entry.
The stock camera sends the Legend session parameter as M9 = 1, M3 = 2, otherwise 3 (M10R).

Usage: 73_legendmode_tag.py <decoded-dir>   Fails unless every anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/lmoments/LeicaMark.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("legendmode_tag: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
TAG = "Lessentialmoments/stock/LegendTag;"

def once(pat, repl, what):
    global t
    if len(pat.findall(t)) != 1:
        sys.exit("legendmode_tag: expected exactly 1 anchor for %s, found %d" % (what, len(pat.findall(t))))
    t = pat.sub(repl, t)

once(re.compile(r"(    const v15, 0x88b0\n\n    const/16 v16, 0x1\n\n    const/16 v17, 0x1\n\n)    const-wide/16 v18, 0x1\n"),
     lambda m: m.group(1) + "    invoke-static {}, " + TAG + "->value()J\n\n    move-result-wide v18\n", "minimalExifPayload")
once(re.compile(r"(    add-int/lit8 v0, p1, 0x8\n\n)    const/4 v1, 0x1\n\n(    aput-byte v1, p0, v0\n)"),
     lambda m: m.group(1) + "    invoke-static {}, " + TAG + "->value()J\n\n    move-result-wide v1\n\n    long-to-int v1, v1\n\n" + m.group(2), "writeLegend")
once(re.compile(r'(    const-string v1, "\{\\"8895\\".*?\\"88b0\\":\\"1\\".*?"\n)'),
     lambda m: m.group(1) + "\n    invoke-static {v1}, " + TAG + "->json(Ljava/lang/String;)Ljava/lang/String;\n\n    move-result-object v1\n", "markCustomize")
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)

# the copy of the source EXIF (JpegMetadata.copyExif) adds the same entry through writeMomentEntry
rel = "com/codex/leicaapp/JpegMetadata.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("legendmode_tag: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
once(re.compile(r"(    add-int/lit8 p1, p1, 0x8\n\n)    const/4 p2, 0x1\n\n(    aput-byte p2, p0, p1\n)"),
     lambda m: m.group(1) + "    invoke-static {}, " + TAG + "->value()J\n\n    move-result-wide v1\n\n    long-to-int p2, v1\n\n" + m.group(2), "writeMomentEntry")
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("legendmode_tag: LeicaMark and JpegMetadata write legendmode from LegendTag (4 places)")
