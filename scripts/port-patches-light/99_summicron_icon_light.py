#!/usr/bin/env python3
"""Light-base patch 99: the Summicron (35mm) item of the stock lens list gets its own "SUM CRON" icon.

The stock item builder (`wd.i5.d(int, String[])`, the one with the "cvLensList" parameter) gives the "7" (Summicron) and "3" (Summilux) items the same icon, the "SUM LUX" vector
`ic_cv_lens_cat_eyes_lc`, so both read Summilux. This adds a vector drawable `ic_summicron_text_lc` (two paths on one canvas: the translucent-black outline rim, then the white LG1050 letters; traced from the official glyph sheet and emboldened to the stock SUM LUX metrics; 240 units = 36 dp like the stock vector) with an explicit resource id and
uses it for the "7" item only.

Usage: 99_summicron_icon_light.py <decoded-dir>   Fails unless every anchor matches exactly once.
"""
import os, re, shutil, sys

root = sys.argv[1]
here = os.path.dirname(os.path.abspath(__file__))
NAME = "ic_summicron_text_lc"

# 1. the drawable and its resource id (one past the highest drawable id)
pub = os.path.join(root, "res", "values", "public.xml")
t = open(pub, encoding="utf-8").read()
ids = [int(x, 16) for x in re.findall(r'type="drawable" name="[^"]*" id="(0x7f08[0-9a-f]{4})"', t)]
if not ids or NAME in t:
    sys.exit("summicron_icon: no drawable ids found or %s already declared" % NAME)
new_id = max(ids) + 1
if new_id > 0x7f08ffff:
    sys.exit("summicron_icon: no free drawable id")
last = max(re.finditer(r'<public type="drawable" name="[^"]*" id="0x7f08[0-9a-f]{4}" />', t), key=lambda m: int(re.search(r'id="(0x[0-9a-f]+)"', m.group(0)).group(1), 16))
t = t[:last.end()] + '\n    <public type="drawable" name="%s" id="0x%08x" />' % (NAME, new_id) + t[last.end():]
open(pub, "w", encoding="utf-8").write(t)
os.makedirs(os.path.join(root, "res", "drawable"), exist_ok=True)
shutil.copyfile(os.path.join(here, NAME + ".xml"), os.path.join(root, "res", "drawable", NAME + ".xml"))

# 2. the item builder
hits = []
for d in sorted(os.listdir(root)):
    if d.startswith("smali"):
        for dp, _, fs in os.walk(os.path.join(root, d)):
            for f in fs:
                if f.endswith(".smali"):
                    p = os.path.join(dp, f)
                    s = open(p, encoding="utf-8", errors="surrogateescape").read()
                    if '"cvLensList"' in s and "ic_cv_lens_cat_eyes_lc" in s and "legendary_summicron_35mm" in s:
                        hits.append((p, s))
if len(hits) != 1:
    sys.exit("summicron_icon: expected exactly 1 item builder, found %d" % len(hits))
p, s = hits[0]
pat = re.compile(r"(    iput-object v4, v8, Lcom/android/camera/data/data/d;->r:Ljava/lang/String;\n\n)    sget v9, LRh/b;->ic_cv_lens_cat_eyes_lc:I\n(?=\n    iput v9, v8, Lcom/android/camera/data/data/d;->c:I\n\n    sget v9, LRh/b;->legendary_summicron_35mm:I\n)")
if len(pat.findall(s)) != 1:
    sys.exit("summicron_icon: expected exactly 1 Summicron icon load, found %d" % len(pat.findall(s)))
s = pat.sub(lambda m: m.group(1) + "    const v9, 0x%08x\n" % new_id, s)
open(p, "w", encoding="utf-8", errors="surrogateescape").write(s)
print("summicron_icon: %s = 0x%08x used for the Summicron item in %s" % (NAME, new_id, os.path.relpath(p, root)))
