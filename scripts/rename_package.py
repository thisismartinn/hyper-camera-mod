#!/usr/bin/env python3
"""P0: rename an apktool-decoded camera app so it can install next to the stock camera.

Usage: rename_package.py <decoded-dir> <new-package> [app-label]

What it changes:
  * manifest `package`, removes <original-package>, sets extractNativeLibs=true (the style runner is executed from the
    native library directory, so libraries must exist on disk), optional app label.
  * every custom permission the manifest declares and every provider authority gets prefixed with the new package, in the
    manifest, res/**/*.xml and smali string constants, so the app and the stock camera do not clash.
Class names are untouched (the manifest uses fully qualified class names).
Exits non-zero when a name that was derived from the manifest is not found where it must be.
"""
import os, re, sys

OLD = "com.android.camera"


def die(msg):
    sys.exit("rename_package: " + msg)


def main(root, new, label=None):
    man_path = os.path.join(root, "AndroidManifest.xml")
    man = open(man_path, encoding="utf-8").read()
    strings_path = os.path.join(root, "res", "values", "strings.xml")
    strings = open(strings_path, encoding="utf-8").read() if os.path.exists(strings_path) else ""

    declared = re.findall(r'<permission\b[^>]*?android:name="([^"]+)"', man, re.S)
    authorities = set(re.findall(r'android:authorities="([^"@][^"]*)"', man))
    for ref in re.findall(r'android:authorities="@string/([^"]+)"', man):
        m = re.search(r'<string name="%s">([^<]+)</string>' % re.escape(ref), strings)
        if not m:
            die("authority @string/%s not found in strings.xml" % ref)
        authorities.add(m.group(1))
    if not declared or not authorities:
        die("found %d permissions and %d authorities; expected both" % (len(declared), len(authorities)))

    mapping = {}
    for name in set(declared) | authorities:
        if name.startswith(OLD + "."):
            mapping[name] = new + name[len(OLD):]
        else:
            mapping[name] = new + "." + name
    # A name can also be a class name (e.g. a provider whose authority equals its class). Those are only renamed where
    # they are used as an authority/URI, never as a component class.
    smali_dirs = [d for d in os.listdir(root) if d.startswith("smali")]
    clash = {n for n in mapping
             if any(os.path.exists(os.path.join(root, d, n.replace(".", "/") + ".smali")) for d in smali_dirs)}
    names = sorted(mapping, key=len, reverse=True)  # longest first
    plain = [n for n in names if n not in clash]
    tail = r"(?![A-Za-z0-9_\-])"
    alts = []
    if plain:
        alts.append(r"(?<![A-Za-z0-9_.\-])(" + "|".join(re.escape(n) for n in plain) + r")" + tail)
    if clash:
        alts.append(r"(?<=://)(" + "|".join(re.escape(n) for n in clash) + r")" + tail)
        alts.append(r'(?<=android:authorities=")(' + "|".join(re.escape(n) for n in clash) + r")" + tail)
    pats = [re.compile(a) for a in alts]
    counts = {n: 0 for n in names}

    def sub(text):
        def r(m):
            counts[m.group(1)] += 1
            return mapping[m.group(1)]
        for pt in pats:
            text = pt.sub(r, text)
        return text

    changed = 0
    for dirpath, _, files in os.walk(root):
        rel = os.path.relpath(dirpath, root)
        top = rel.split(os.sep)[0]
        if top not in (".", "res") and not top.startswith("smali"):
            continue
        for f in files:
            if not (f.endswith(".xml") or f.endswith(".smali")):
                continue
            if top == "." and f != "AndroidManifest.xml":
                continue
            p = os.path.join(dirpath, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            n = sub(t)
            if n != t:
                open(p, "w", encoding="utf-8", errors="surrogateescape").write(n)
                changed += 1

    missing = [n for n in names if counts[n] == 0]
    if missing:
        die("derived names never found: %s" % missing)

    man = open(man_path, encoding="utf-8").read()
    man, k = re.subn(r'(<manifest\b[^>]*?\bpackage=")%s(")' % re.escape(OLD), r"\g<1>%s\g<2>" % new, man, count=1, flags=re.S)
    if k != 1:
        die("manifest package attribute not found")
    man = re.sub(r"\s*<original-package\b[^>]*/>", "", man)
    man, k = re.subn(r'android:extractNativeLibs="false"', 'android:extractNativeLibs="true"', man)
    if k != 1:
        die("extractNativeLibs=\"false\" not found exactly once (%d)" % k)
    if label:
        man, k = re.subn(r'(<application\b[^>]*?android:label=")[^"]*(")', r"\g<1>%s\g<2>" % label, man, count=1, flags=re.S)
        if k != 1:
            die("application label not found")
    open(man_path, "w", encoding="utf-8").write(man)

    comps = re.findall(r'<(?:application|activity|service|receiver|provider)(?![-\w])[^>]*?android:name="([^"@]+)"', man, re.S)
    unresolved = [c for c in comps if (c.startswith(OLD + ".") or c.startswith(new + ".")) and
                  not any(os.path.exists(os.path.join(root, d, c.replace(".", "/") + ".smali")) for d in smali_dirs)]
    if unresolved:
        die("component classes no longer resolve to code: %s" % unresolved)

    print("renamed %d permissions/authorities in %d files; package -> %s" % (len(names), changed, new))
    if clash:
        print("names that are also classes (renamed as authorities only): %s" % sorted(clash))
    for n in names:
        print("  %5d  %s -> %s" % (counts[n], n, mapping[n]))


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        die("usage: rename_package.py <decoded-dir> <new-package> [label]")
    main(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) == 4 else None)
