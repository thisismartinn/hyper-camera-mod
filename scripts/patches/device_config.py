#!/usr/bin/env python3
"""P8: use the 18 Pro ("madrid") device config when the camera looks up its per-device class.

The app builds `com.mi.device.<Name>` from the device codename and loads it from a table of known devices. The 18 Pro build only knows
`Madrid`; on a HyperOS phone whose codename is unknown (the 17 Ultra, `nezha`) the lookup fails and the app shows
"The Camera version you're using isn't compatible with your device model" and closes (Camera.es -> message 11 -> Pe.b.O()).
Only that one lookup is changed; other code keeps seeing the real device name.

Usage: device_config.py <decoded-dir> [device]   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
device = sys.argv[2] if len(sys.argv) > 2 else "madrid"

anchor = re.compile(
    r"(?P<indent>[ \t]*)sget-object v0, L[\w/$]+;->c:Lgv/n;\s+"
    r"invoke-virtual \{v0\}, Lgv/n;->getValue\(\)Ljava/lang/Object;\s+"
    r"move-result-object v0\s+"
    r"check-cast v0, Ljava/lang/String;\s+"
    r"(?P<put>sput-object v0, L[\w/$]+;->c:Ljava/lang/String;)\s+"
    r"const v0, -0x2d2555\b")

hits = []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        for f in fs:
            if not f.endswith(".smali"):
                continue
            p = os.path.join(dp, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            if "->getValue()Ljava/lang/Object;" in t and "-0x2d2555" in t:
                for m in anchor.finditer(t):
                    hits.append((p, t, m))

if len(hits) != 1:
    sys.exit("device_config: expected exactly 1 anchor, found %d" % len(hits))
p, t, m = hits[0]
new = '%sconst-string v0, "%s"\n\n    %s\n\n    const v0, -0x2d2555' % (m.group("indent"), device, m.group("put"))
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("device_config: %s -> device '%s' in %s" % ("patched", device, os.path.relpath(p, root)))
