#!/usr/bin/env python3
"""Port patch 50: remove the port's own UI hooks from the stock `com.android.camera.Camera` activity.

  * `AiCompositionController.attach(Activity)` in onCreate and `AiCompositionController.touch(Activity, MotionEvent)` in dispatchTouchEventLegacy
    (the port's AI composition overlay),
  * `ToneTouch.dispatch(Activity, MotionEvent)` in dispatchTouchEvent (the port's tone gesture); its result becomes `false`, so the stock dispatch runs.

Usage: 50_stock_ui_hooks.py <decoded-dir>   Fails unless each anchor matches exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/android/camera/Camera.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("stock_ui_hooks: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()


def sub_once(pattern, repl, label):
    global t
    found = re.findall(pattern, t)
    if len(found) != 1:
        sys.exit("stock_ui_hooks: %s: expected exactly 1 anchor, found %d" % (label, len(found)))
    t = re.sub(pattern, repl, t)


sub_once(r"\n    invoke-static \{p0\}, Lcom/codex/leicaapp/AiCompositionController;->attach\(Landroid/app/Activity;\)V\n", "\n", "AI attach")
sub_once(r"\n    invoke-static \{p0, p1\}, Lcom/codex/leicaapp/AiCompositionController;->touch\(Landroid/app/Activity;Landroid/view/MotionEvent;\)V\n", "\n", "AI touch")
sub_once(r"    invoke-static \{p0, p1\}, Lcom/codex/fullm9/ToneTouch;->dispatch\(Landroid/app/Activity;Landroid/view/MotionEvent;\)Z\n\n    move-result v0\n",
         "    const/4 v0, 0x0\n", "ToneTouch")
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("stock_ui_hooks: AI composition and ToneTouch hooks removed from Camera")
