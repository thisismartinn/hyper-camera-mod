#!/usr/bin/env python3
"""Light-base patch 100: call essentialmoments.probe.ExtProbe.runLight(Context) (probes only when a persist.em.probe* property is set) right after super.onCreate() in the app's Application class.

The Application class is found by the manifest's android:name; its onCreate must contain exactly one `invoke-super {v1}, L...;->onCreate()V`
(the port's CameraAppImpl.onCreate copies `this` into v1 first). Fails otherwise.

Usage: 10_probe_light.py <decoded-dir>
"""
import os, re, sys

root = sys.argv[1]
man = open(os.path.join(root, "AndroidManifest.xml"), encoding="utf-8").read()
m = re.search(r"<application\b[^>]*?android:name=\"([^\"]+)\"", man, re.S)
if not m:
    sys.exit("probe_light: no application class in the manifest")
rel = m.group(1).replace(".", "/") + ".smali"
path = None
for d in sorted(os.listdir(root)):
    if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel)):
        path = os.path.join(root, d, rel)
        break
if not path:
    sys.exit("probe_light: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
ms = re.search(r"\.method public (?:final )?onCreate\(\)V.*?\.end method", t, re.S)
if not ms:
    sys.exit("probe_light: onCreate not found in " + rel)
body = ms.group(0)
hits = list(re.finditer(r"(?P<l> *)invoke-super \{v1\}, L[\w/$]+;->onCreate\(\)V\n", body))
if len(hits) != 1 or "move-object/from16 v1, p0" not in body:
    sys.exit("probe_light: expected exactly 1 anchor in onCreate, found %d" % len(hits))
h = hits[0]
new = body[:h.end()] + h.group("l") + "invoke-static {v1}, Lessentialmoments/probe/ExtProbe;->runLight(Landroid/content/Context;)V\n" + body[h.end():]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t[:ms.start()] + new + t[ms.end():])
print("probe_light: patched " + rel)
