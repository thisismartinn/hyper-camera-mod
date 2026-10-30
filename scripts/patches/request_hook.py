#!/usr/bin/env python3
"""P13: route every `CaptureRequest.Builder.build()` through `essentialmoments.compat.Compat.build`.

The camera builds its requests in ~70 places. Replacing the call by a static call with the same single register keeps every site valid and gives us one place to
log, filter or adjust what is sent to the camera HAL. `Compat.build` currently only logs (tag "EMCompat") and returns the original request.
Also adds the compiled Compat class (smali made by java_to_smali.sh) as a new smali directory.

Usage: request_hook.py <decoded-dir> <compat-smali-dir>   Fails if no call site is found.
"""
import os, re, shutil, sys

root, src = sys.argv[1], sys.argv[2]
call = re.compile(r"invoke-virtual \{(v\d+|p\d+)\}, Landroid/hardware/camera2/CaptureRequest\$Builder;->build\(\)Landroid/hardware/camera2/CaptureRequest;")
new = r"invoke-static {\1}, Lessentialmoments/compat/Compat;->build(Landroid/hardware/camera2/CaptureRequest$Builder;)Landroid/hardware/camera2/CaptureRequest;"

total = 0
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        for f in fs:
            if f.endswith(".smali"):
                p = os.path.join(dp, f)
                t = open(p, encoding="utf-8", errors="surrogateescape").read()
                t2, n = call.subn(new, t)
                if n:
                    open(p, "w", encoding="utf-8", errors="surrogateescape").write(t2)
                    total += n
if total < 1:
    sys.exit("request_hook: no Builder.build() call site found")

nums = [int(m.group(1)) for d in os.listdir(root) if (m := re.fullmatch(r"smali_classes(\d+)", d))]
dest = os.path.join(root, "smali_classes%d" % (max(nums + [1]) + 1))
shutil.copytree(src, dest)
print("request_hook: %d call sites hooked; Compat added in %s" % (total, os.path.basename(dest)))
