#!/usr/bin/env python3
"""Port patch 65 (diagnostic): log why the live viewfinder look is or is not applied (tag EMPreview).

Calls `essentialmoments.probe.PreviewLog.draw()` at the start of `PreviewTone.draw(III)V` (every preview draw call) and `PreviewLog.shader(original, used)` after
`PreviewTone.uploadShader(ILjava/lang/String;)V` has chosen the shader source.

Usage: 65_preview_log.py <decoded-dir>   Fails unless both anchors match exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/codex/lmport/PreviewTone.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("preview_log: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()

draw = re.compile(r"(\.method public static draw\(III\)V\n    \.locals \d+\n)")
upload = re.compile(r"(\.method public static uploadShader\(ILjava/lang/String;\)V\n    \.locals )3(\n\n    \.prologue\n    const/4 v2, 0x0\n\n    \.line 32\n"
                    r"    invoke-static \{p1\}, Lcom/codex/lmport/PreviewTone;->source\(Ljava/lang/String;\)Ljava/lang/String;\n\n    move-result-object v0\n)")
if len(draw.findall(t)) != 1 or len(upload.findall(t)) != 1:
    sys.exit("preview_log: anchors not found exactly once")
t = draw.sub(lambda m: m.group(1) + "    invoke-static {}, Lessentialmoments/probe/PreviewLog;->draw()V\n", t)
t = upload.sub(lambda m: m.group(1) + "3" + m.group(2) + "\n    invoke-static {p1, v0}, Lessentialmoments/probe/PreviewLog;->shader(Ljava/lang/String;Ljava/lang/String;)V\n", t)
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("preview_log: PreviewTone.draw / uploadShader instrumented")
