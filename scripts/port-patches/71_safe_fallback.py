#!/usr/bin/env python3
"""Port patch 71: the fallback after a failed extension configuration must not crash the camera thread.

`OemExtensionSession$1.onConfigureFailed` runs the JPEG-route fallback; when the camera device has already closed, that opens a session on a closed device and throws
IllegalStateException on CameraHandlerThread, which kills the app. The call now goes through `essentialmoments.bokeh.Safe.run`, which logs the exception.

Usage: 71_safe_fallback.py <decoded-dir>   Fails unless the anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/leicaapp/OemExtensionSession$1.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("safe_fallback: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
m = re.search(r"\.method public onConfigureFailed\(.*?\.end method", t, re.S)
pat = re.compile(r"    invoke-interface \{(p1|v\d+)\}, Ljava/lang/Runnable;->run\(\)V\n")
if not m or len(pat.findall(m.group(0))) != 1:
    sys.exit("safe_fallback: expected exactly 1 Runnable.run() in onConfigureFailed")
nb = pat.sub(lambda r: "    invoke-static {%s}, Lessentialmoments/bokeh/Safe;->run(Ljava/lang/Runnable;)V\n" % r.group(1), m.group(0))
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t[:m.start()] + nb + t[m.end():])
print("safe_fallback: onConfigureFailed fallback wrapped")
