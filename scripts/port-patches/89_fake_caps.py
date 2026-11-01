#!/usr/bin/env python3
"""Port patch 89: built-in camera capabilities for the stock Lens effects UI (java: essentialmoments.stock.CapsFake).

The stock Lens effects button, panel and aperture ruler of Legend mode need two vendor capability records that a third-party app does not receive. `Ll9/h.o()` (the parser) returns its
cached result from field W5 and `Ll9/i.m2(Ll9/h;)` (the Legend check) returns its cached answer from field m7, so `CapsFake.install(caps)` is called as the first instruction of both and
fills the two caches with the built-in data (35mm = option 7, 75mm = option 3). persist.em.stdui = 0 switches it off.

Usage: 89_fake_caps.py <decoded-dir>   Fails unless both anchors match exactly once.
"""
import os, re, sys

root = sys.argv[1]

def find(rel):
    return next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)

# 1. Ll9/h.o()Lsh/a;  (p0 is above v15 here, so the range form is needed)
path = find("l9/h.smali")
if not path:
    sys.exit("fake_caps: l9/h.smali not found")
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public final o\(\)Lsh/a;\n    \.locals \d+\n\n)")
if len(pat.findall(t)) != 1:
    sys.exit("fake_caps: expected exactly 1 o()Lsh/a; in l9/h, found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static/range {p0 .. p0}, Lessentialmoments/stock/CapsFake;->install(Ljava/lang/Object;)V\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)

# 2. Ll9/i.m2(Ll9/h;)Z
path = find("l9/i.smali")
if not path:
    sys.exit("fake_caps: l9/i.smali not found")
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(r"(\.method public static m2\(Ll9/h;\)Z\n    \.locals \d+\n\n)")
if len(pat.findall(t)) != 1:
    sys.exit("fake_caps: expected exactly 1 m2(Ll9/h;)Z in l9/i, found %d" % len(pat.findall(t)))
t = pat.sub(lambda m: m.group(1) + "    invoke-static/range {p0 .. p0}, Lessentialmoments/stock/CapsFake;->install(Ljava/lang/Object;)V\n\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("fake_caps: CapsFake.install added to l9.h.o() and l9.i.m2()")
