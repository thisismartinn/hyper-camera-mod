#!/usr/bin/env python3
"""Rename an apktool-decoded port (a normal-app build of the camera) to another package id.

Usage: rename_port.py <decoded-dir> <old-package> <new-package> [app-label]

The port is already a third-party app (own package, own permissions and authorities, all prefixed with its package), so renaming is a plain
replacement of the old package string in the manifest, res/**/*.xml, smali string constants and apktool.yml. Class names (com.android.camera.*,
com.codex.*) are untouched. Exits non-zero when the manifest does not declare the old package or when any occurrence is left behind.
"""
import os, re, sys

root, old, new = sys.argv[1:4]
label = sys.argv[4] if len(sys.argv) > 4 else None
man_path = os.path.join(root, "AndroidManifest.xml")
man = open(man_path, encoding="utf-8").read()
m = re.search(r'<manifest\b[^>]*?\bpackage="([^"]+)"', man, re.S)
if not m or m.group(1) != old:
    sys.exit("rename_port: manifest package is %r, expected %r" % (m and m.group(1), old))

changed = 0
for dp, _, fs in os.walk(root):
    for f in fs:
        if not f.endswith((".xml", ".smali", ".yml")):
            continue
        p = os.path.join(dp, f)
        t = open(p, encoding="utf-8", errors="surrogateescape").read()
        if old in t:
            open(p, "w", encoding="utf-8", errors="surrogateescape").write(t.replace(old, new))
            changed += 1
if label:
    man = open(man_path, encoding="utf-8").read()
    man, n = re.subn(r'(<application\b[^>]*?android:label=")[^"]*(")', r"\g<1>%s\g<2>" % re.escape(label).replace("\\ ", " "), man, count=1, flags=re.S)
    if n != 1:
        print("rename_port: application label is a resource reference; left as is")
    else:
        open(man_path, "w", encoding="utf-8").write(man)
left = []
for dp, _, fs in os.walk(root):
    for f in fs:
        if f.endswith((".xml", ".smali", ".yml")):
            p = os.path.join(dp, f)
            if old in open(p, encoding="utf-8", errors="surrogateescape").read():
                left.append(p)
if left:
    sys.exit("rename_port: %d files still mention %s: %s" % (len(left), old, left[:5]))
print("rename_port: %s -> %s in %d files" % (old, new, changed))
