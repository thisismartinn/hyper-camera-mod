#!/usr/bin/env python3
"""Port patch 70: English text for the Chinese strings of the port's own code and resources.

- translations_code.json: exact string literal (decoded) -> English; applied to every quoted literal in smali (const-string, field values, annotations).
- translations_res.json: resource name -> English; replaces the text of `<string name="...">` in res/values/strings.xml.
- the component label 徕卡风味版 in AndroidManifest.xml becomes "Essential Camera".
The lists are in docs/translations.md. Chinese text of the stock camera internals is not covered.

Usage: 70_translations.py <decoded-dir>   Reports (does not fail on) list entries that are not found.
"""
import json, os, re, sys

root = sys.argv[1]
here = os.path.dirname(os.path.abspath(__file__))
code = json.load(open(os.path.join(here, "translations_code.json"), encoding="utf-8"))
res = json.load(open(os.path.join(here, "translations_res.json"), encoding="utf-8"))

ESC = {"n": "\n", "t": "\t", "r": "\r", '"': '"', "'": "'", "\\": "\\", "b": "\b", "f": "\f", "0": "\0"}
LIT = re.compile(r'"((?:[^"\\\n]|\\.)*)"')

def decode(s):
    out, i = [], 0
    while i < len(s):
        c = s[i]
        if c != "\\":
            out.append(c); i += 1; continue
        n = s[i + 1]
        if n == "u":
            out.append(chr(int(s[i + 2:i + 6], 16))); i += 6
        else:
            out.append(ESC.get(n, n)); i += 2
    return "".join(out)

def encode(s):
    return s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n").replace("\t", "\\t").replace("\r", "\\r")

used = set()
changed_files = 0
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for base, _, files in os.walk(os.path.join(root, d)):
        for f in files:
            if not f.endswith(".smali"):
                continue
            p = os.path.join(base, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            if not re.search(r"[^\x00-\x7f]", t) and "\\u" not in t:
                continue
            def sub(m):
                key = decode(m.group(1))
                if key in code:
                    used.add(key)
                    return '"' + encode(code[key]) + '"'
                return m.group(0)
            n = LIT.sub(sub, t)
            if n != t:
                open(p, "w", encoding="utf-8", errors="surrogateescape").write(n)
                changed_files += 1
missing = [k for k in code if k not in used]
print("translations: %d/%d code strings replaced in %d smali files" % (len(used), len(code), changed_files))
if missing:
    print("translations: NOT FOUND in smali (%d): %s" % (len(missing), [m[:30] for m in missing]))

def xml_text(s):
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
    if s[:1] in "@?":
        s = "\\" + s
    return s

sp = os.path.join(root, "res", "values", "strings.xml")
t = open(sp, encoding="utf-8").read()
nres = 0
for name, text in res.items():
    pat = re.compile(r'(<string name="%s"[^>]*>)(.*?)(</string>)' % re.escape(name), re.S)
    if len(pat.findall(t)) != 1:
        print("translations: WARNING resource string %r not found exactly once, skipped" % name)
        continue
    t = pat.sub(lambda m: m.group(1) + xml_text(text) + m.group(3), t)
    nres += 1
open(sp, "w", encoding="utf-8").write(t)
print("translations: %d resource strings replaced" % nres)

mp = os.path.join(root, "AndroidManifest.xml")
t = open(mp, encoding="utf-8").read()
n = t.count("徕卡风味版")
open(mp, "w", encoding="utf-8").write(t.replace("徕卡风味版", "Essential Camera"))
print("translations: %d manifest labels replaced" % n)
