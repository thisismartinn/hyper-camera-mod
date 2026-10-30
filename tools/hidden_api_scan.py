#!/usr/bin/env python3
"""List direct references to non-public android.* members in apktool smali, using the public SDK's api-versions.xml.
Usage: hidden_api_scan.py <api-versions.xml> <smali-root>   (prints 'KIND class member count' lines)"""
import collections, os, re, sys
import xml.etree.ElementTree as ET

api = {}
for c in ET.parse(sys.argv[1]).getroot().iter("class"):
    api[c.get("name")] = {"sup": [e.get("name") for e in c.findall("extends")] + [e.get("name") for e in c.findall("implements")],
                          "m": {m.get("name") for m in c.findall("method")}, "f": {f.get("name") for f in c.findall("field")}}

def find(c, key, kind, seen=None):
    seen = seen or set()
    if c in seen or c not in api:
        return False
    seen.add(c)
    return key in api[c][kind] or any(find(s, key, kind, seen) for s in api[c]["sup"])

root = sys.argv[2]
defined, files = set(), []
for d in os.listdir(root):
    if d.startswith("smali"):
        for dp, _, fs in os.walk(os.path.join(root, d)):
            for f in fs:
                if f.endswith(".smali"):
                    files.append(os.path.join(dp, f)); defined.add(os.path.relpath(files[-1], os.path.join(root, d))[:-6])
inv = re.compile(r"invoke-\w+(?:/range)? \{[^}]*\}, L(android/[\w/$]+);->([\w$<>]+)\(([^)]*)\)(\S+)")
cnt = collections.Counter()
for p in files:
    for m in inv.finditer(open(p, errors="ignore").read()):
        c, n, a, r = m.groups()
        if c in defined:
            continue
        if c not in api:
            cnt[("CLASS-HIDDEN", c, f"{n}({a}){r}")] += 1
        elif not find(c, f"{n}({a}){r}", "m"):
            cnt[("METHOD-HIDDEN", c, f"{n}({a}){r}")] += 1
for (k, c, s), n in sorted(cnt.items(), key=lambda kv: -kv[1]):
    print(k, c, s, n)
