#!/usr/bin/env python3
"""Light-base patch 102: hide the "Video" tab of the camera's Settings screen.

CameraPreferenceActivity builds the settings tab list (Photo, Video, General, Experimental features) as ArrayList entries of Lg0/b;(titleResId, fragmentClass).
This removes the entry whose fragment is CameraCamcorderPreferenceFragment, so the Video settings page is not offered.

Usage: 102_hide_video_settings.py <decoded-dir>   Fails unless the entry occurs exactly once.
"""
import os, re, sys

root = sys.argv[1]
rel = "com/android/camera/CameraPreferenceActivity.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("hide_video_settings: %s not found" % rel)
t = open(path, encoding="utf-8", errors="surrogateescape").read()
pat = re.compile(
    r"    new-instance (?P<o>v\d+), Lg0/b;\n\n"
    r"    const (?P<t>v\d+), 0x[0-9a-f]+\n\n"
    r"    invoke-static \{(?P=t)\}, Ljava/lang/Integer;->valueOf\(I\)Ljava/lang/Integer;\n\n"
    r"    move-result-object (?P=t)\n\n"
    r"    const-class (?P<c>v\d+), Lcom/android/camera/fragment/settings/CameraCamcorderPreferenceFragment;\n\n"
    r"    invoke-direct \{(?P=o), (?P=t), (?P=c)\}, Lg0/b;-><init>\(Ljava/lang/Object;Ljava/lang/Object;\)V\n\n"
    r"    invoke-virtual \{v\d+, (?P=o)\}, Ljava/util/ArrayList;->add\(Ljava/lang/Object;\)Z\n\n")
hits = list(pat.finditer(t))
if len(hits) != 1:
    sys.exit("hide_video_settings: expected exactly 1 Video tab entry, found %d" % len(hits))
h = hits[0]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t[:h.start()] + t[h.end():])
print("hide_video_settings: Video tab removed from " + rel)
