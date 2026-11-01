#!/usr/bin/env python3
"""Port patch 80: no start-up "Software notice" dialog of the port (title 软件说明; author, Coolapk update note, "free software, do not pay").

The text is not in every copy of the port, so this finds it in the decoded smali instead of using fixed class names: every method that contains one of the dialog's literals
(软件说明, 切勿付费, 更新请到酷安) and returns void gets an immediate `return-void`. A method with another return type is reported and left alone. Nothing found is not an error.

Usage: 80_no_author_notice.py <decoded-dir>
"""
import os, re, sys

root = sys.argv[1]
KEYS = ["软件说明", "切勿付费", "更新请到酷安"]
LIT = re.compile(r'"((?:[^"\\\n]|\\.)*)"')

def decode(s):
    return re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), s)

METHOD = re.compile(r"(\.method [^\n]*\(([^)]*)\)([^\n]*)\n)(    \.(?:locals|registers) \d+\n)(.*?)(\.end method)", re.S)
patched, skipped = [], []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for base, _, files in os.walk(os.path.join(root, d)):
        if "/essentialmoments" in base.replace(os.sep, "/") + "/":
            continue  # our own classes hold the notice phrases as data (NoticeGuard); they must not be emptied
        for f in files:
            if not f.endswith(".smali"):
                continue
            p = os.path.join(base, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            if "u8f6f" not in t and not any(k in t for k in KEYS):
                continue
            hits = [m for m in METHOD.finditer(t) if any(any(k in decode(l.group(1)) for k in KEYS) for l in LIT.finditer(m.group(5)))]
            if not hits:
                continue
            out, last = [], 0
            for m in hits:
                head = m.group(1)
                if "abstract" in head or "native" in head:
                    continue
                if m.group(3).strip() != "V":
                    skipped.append("%s %s" % (os.path.relpath(p, root), head.strip()))
                    continue
                out.append(t[last:m.start(4)] + m.group(4) + "    return-void\n")
                last = m.end(4)
                patched.append("%s %s" % (os.path.relpath(p, root), head.strip()))
            out.append(t[last:])
            open(p, "w", encoding="utf-8", errors="surrogateescape").write("".join(out))
print("author_notice: %d method(s) made empty" % len(patched))
for x in patched:
    print("  patched: " + x)
for x in skipped:
    print("  WARNING not void, left alone: " + x)
if not patched and not skipped:
    print("author_notice: the notice text was not found in this port (nothing changed)")
