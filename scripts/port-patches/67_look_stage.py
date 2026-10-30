#!/usr/bin/env python3
"""Port patch 67: live viewfinder look through an OpenGL stage between the Legend extension session and the preview surface (java: essentialmoments.look.LookStage).

In `OemExtensionSession` (smali):
  1. open(): the first output configuration (the preview) is replaced by one for the stage input (`LookStage.wrap`),
  2. request(): the preview surface in request targets is swapped for the stage input (`LookStage.map`),
  3. close() and OemExtensionSession$1.onConfigureFailed: `LookStage.release()` hands the preview surface back (the JPEG fallback route uses it directly).

Usage: 67_look_stage.py <decoded-dir>   Fails unless every anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]

def find(rel):
    for d in sorted(os.listdir(root)):
        p = os.path.join(root, d, rel)
        if d.startswith("smali") and os.path.exists(p):
            return p
    sys.exit("look_stage: %s not found" % rel)

def patch(path, pairs):
    t = open(path, encoding="utf-8", errors="surrogateescape").read()
    for pat, repl in pairs:
        if len(pat.findall(t)) != 1:
            sys.exit("look_stage: anchor not found exactly once in %s: %s" % (os.path.basename(path), pat.pattern[:60]))
        t = pat.sub(repl, t)
    open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)

STAGE = "Lessentialmoments/look/LookStage;"
patch(find("com/codex/leicaapp/OemExtensionSession.smali"), [
    (re.compile(r"(    invoke-virtual \{p1\}, Landroid/hardware/camera2/params/SessionConfiguration;->getOutputConfigurations\(\)Ljava/util/List;\n\n    move-result-object p3\n)"),
     lambda m: m.group(1) + "\n    invoke-static {p3}, " + STAGE + "->wrap(Ljava/util/List;)Ljava/util/List;\n\n    move-result-object p3\n"),
    (re.compile(r"(    invoke-virtual \{v0, v3\}, Landroid/hardware/camera2/CaptureRequest\$Builder;->addTarget\(Landroid/view/Surface;\)V\n)"),
     lambda m: "    invoke-static {v3}, " + STAGE + "->map(Landroid/view/Surface;)Landroid/view/Surface;\n\n    move-result-object v3\n\n" + m.group(1)),
    (re.compile(r"(\.method public declared-synchronized close\(\)V\n    \.locals \d+\n)"),
     lambda m: m.group(1) + "    invoke-static {}, " + STAGE + "->release()V\n"),
])
patch(find("com/codex/leicaapp/OemExtensionSession$1.smali"), [
    (re.compile(r"(\.method public onConfigureFailed\(Landroid/hardware/camera2/CameraExtensionSession;\)V\n    \.locals \d+\n)"),
     lambda m: m.group(1) + "    invoke-static {}, " + STAGE + "->release()V\n"),
])
print("look_stage: preview stage hooked into OemExtensionSession")
