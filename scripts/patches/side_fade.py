#!/usr/bin/env python3
"""P10: drop the edge-fade effect that needs a hidden Canvas API.

`SideFadingLayout`, `SideFadingSpringBackLayout` and `SideFadingMiuiRecyclerView` draw a soft fade at their edges. They look up the hidden methods
`Canvas.saveUnclippedLayer(int,int,int,int)` / `restoreUnclippedLayer` by reflection (lazy holders in `ui/b$b`). System apps may use hidden APIs; a normal app
may not, so the lookup throws NoSuchMethodException inside `dispatchDraw` and the camera crashes on the first frame (device test 4).

Each of those classes overrides `dispatchDraw(Canvas)`. This patch rewrites those overrides to only call `super.dispatchDraw`, so children are drawn and the fade is skipped.

Usage: side_fade.py <decoded-dir>   Fails if a method that uses the holder is not `dispatchDraw(Canvas)V`, or nothing is found.
"""
import os, re, sys

root = sys.argv[1]
use = re.compile(r"L[\w/$]+;->[ab]\(\)Ljava/lang/reflect/Method;")
holder = re.compile(r"Lcom/android/camera/ui/b\$b;->[ab]\(\)Ljava/lang/reflect/Method;")
want = "public final dispatchDraw(Landroid/graphics/Canvas;)V"

changed = []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        for f in fs:
            if not f.endswith(".smali"):
                continue
            p = os.path.join(dp, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            if not holder.search(t):
                continue
            sup = re.search(r"^\.super (\S+)", t, re.M).group(1)

            def rewrite(m):
                if not holder.search(m.group(2)):
                    return m.group(0)
                if m.group(1).strip() != want:
                    sys.exit("side_fade: %s uses the holder in unexpected method '%s'" % (p, m.group(1).strip()))
                return (".method %s\n    .locals 0\n\n    invoke-super {p0, p1}, %s->dispatchDraw(Landroid/graphics/Canvas;)V\n\n"
                        "    return-void\n.end method" % (want, sup))

            new = re.sub(r"^\.method ([^\n]*)\n(.*?)^\.end method", rewrite, t, flags=re.S | re.M)
            if new != t:
                open(p, "w", encoding="utf-8", errors="surrogateescape").write(new)
                changed.append(os.path.relpath(p, root))

if not changed:
    sys.exit("side_fade: no user of the hidden-Canvas holder found")
print("side_fade: simplified dispatchDraw in %d classes: %s" % (len(changed), ", ".join(changed)))
