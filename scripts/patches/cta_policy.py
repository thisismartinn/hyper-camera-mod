#!/usr/bin/env python3
"""P9: skip the MIUI system-app privacy dialog (CTA) and use the generic permission flow.

On a Xiaomi/HyperOS phone the camera asks `com.miui.securitycenter` to show `SystemAppPermissionDialogActivity`
(`miui.intent.action.SYSTEM_PERMISSION_DECLARE_NEW`) and exits when the answer is not "agree". That dialog is made for system apps;
for a normal app it returns straight away and the camera re-launches it in a loop (about 175 launches in 6 s in the first device log).
The camera has a second CTA implementation for non-Xiaomi phones whose intent builder returns null, so the app goes on to the normal
Android runtime permission requests. This patch makes the CTA policy selector (`Th.c.a()`) choose that implementation by forcing the
`I0()` flag to false at that one call. Other callers of `I0()` (settings screens) are left alone.

Usage: cta_policy.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
anchor = re.compile(
    r"(?P<call>invoke-virtual \{v0\}, L[\w/$]+;->I0\(\)Z\s+move-result v0)"
    r"(?P<tail>\s+if-eqz v0, :cond_\d+\s+sget-object v0, L[\w/$]+;->a:L[\w/$]+;\s+return-object v0)")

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
            if '"KR"' in t and "->I0()Z" in t:
                for m in anchor.finditer(t):
                    hits.append((p, t, m))

if len(hits) != 1:
    sys.exit("cta_policy: expected exactly 1 anchor, found %d" % len(hits))
p, t, m = hits[0]
new = m.group("call") + "\n\n    const/4 v0, 0x0" + m.group("tail")
open(p, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + new + t[m.end():])
print("cta_policy: patched %s" % os.path.relpath(p, root))
