#!/usr/bin/env python3
"""P1: copy the files listed in keep-list.txt from the port APK into the decoded app.
Usage: add_payload.py <port.apk> <decoded-dir> <keep-list.txt>
A line starting with "?" is optional (copied only if present).
Fails if any other listed file is missing from the port APK or would overwrite an existing file."""
import os, sys, zipfile

apk, root, lst = sys.argv[1:4]
lines = [l.strip() for l in open(lst) if l.strip() and not l.startswith("#")]
optional = {l[1:] for l in lines if l.startswith("?")}
want = [l[1:] if l.startswith("?") else l for l in lines]
z = zipfile.ZipFile(apk)
names = set(z.namelist())
missing = [w for w in want if w not in names and w not in optional]
want = [w for w in want if w in names]
if missing:
    sys.exit("add_payload: not in port APK: %s" % missing)
total = 0
for w in want:
    dest = os.path.join(root, w)
    if os.path.exists(dest):
        sys.exit("add_payload: refusing to overwrite %s" % w)
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with z.open(w) as s, open(dest, "wb") as d:
        while True:
            b = s.read(1 << 20)
            if not b:
                break
            d.write(b)
            total += len(b)
print("added %d files, %.1f MB" % (len(want), total / 1e6))
