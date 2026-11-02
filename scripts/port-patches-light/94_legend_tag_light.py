#!/usr/bin/env python3
"""Light-base patch 94: the photo's legendmode value follows the style (M3 = 2, M10R = 1) instead of always 1 (java: essentialmoments.stock.LegendTag).

JpegMetadata (com/codex/leicaapp) writes EXIF tag 0x88b0 "legendmode" with the constant 1 (M9): `writeMomentEntry` adds the entry when the source EXIF has none, `markMoment` overwrites
an entry that is already there (`aput-byte <one>, array, index`). Both now store LegendTag.value() / valueInt(). Without it an M3 photo says M9 in the Gallery and cannot be processed.

Usage: 94_legend_tag_light.py <decoded-dir>   Fails unless every anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
TAG = "Lessentialmoments/stock/LegendTag;"
rel = "com/codex/leicaapp/JpegMetadata.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("legend_tag_light: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()

pat = re.compile(r"(    add-int/lit8 p1, p1, 0x8\n\n)    const/4 p2, 0x1\n\n(    aput-byte p2, p0, p1\n)")
if len(pat.findall(t)) != 1:
    sys.exit("legend_tag_light: expected exactly 1 anchor for writeMomentEntry, found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static {}, " + TAG + "->value()J\n\n    move-result-wide v1\n\n    long-to-int p2, v1\n\n" + m.group(2), t)

ms = re.search(r"\.method [^\n]*markMoment\(.*?\.end method", t, re.S)
if not ms:
    sys.exit("legend_tag_light: markMoment not found")
body = ms.group(0)
hits = list(re.finditer(r"(?P<pre>    add-int/lit8 (?P<idx>[vp]\d+), (?P=idx), 0x8\n\n)    aput-byte (?P<val>[vp]\d+), (?P<arr>[vp]\d+), (?P=idx)\n", body))
if len(hits) != 1:
    sys.exit("legend_tag_light: expected exactly 1 anchor for markMoment, found %d" % len(hits))
h = hits[0]
new = body[:h.start()] + h.group("pre") + "    invoke-static {}, " + TAG + "->valueInt()I\n\n    move-result " + h.group("val") + "\n\n    aput-byte " + h.group("val") + ", " + h.group("arr") + ", " + h.group("idx") + "\n" + body[h.end():]
t = t[:ms.start()] + new + t[ms.end():]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("legend_tag_light: JpegMetadata writes legendmode from LegendTag (2 places)")
