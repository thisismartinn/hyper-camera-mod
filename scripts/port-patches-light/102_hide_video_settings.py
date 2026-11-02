#!/usr/bin/env python3
"""Light-base patch 102: hide the "Video" tab of the camera's Settings screen.

CameraPreferenceActivity builds the settings tab list (Photo, Video, General, Experimental features) as ArrayList entries of Lg0/b;(titleResId, fragmentClass).
This leaves out the entry whose fragment is CameraCamcorderPreferenceFragment (only the add to the list; its const-class register is read again later in the method), so the Video settings page is not offered. The settings search index (CameraSettingsSearchProvider.query) also lists
a "Video" result that opens that page; its availability test result is forced to false, so the search does not offer it either.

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
# keep the const-class (its register is read again further down in the same method); only the add to the tab list goes
block = h.group(0)
add = re.search(r"    invoke-virtual \{v\d+, " + re.escape(h.group("o")) + r"\}, Ljava/util/ArrayList;->add\(Ljava/lang/Object;\)Z\n\n", block)
block2 = block[:add.start()] + block[add.end():]
t = t[:h.start()] + block2 + t[h.end():]
# the same method opens the tab of the requested mode by class name; for a video mode that was the Video class, now it is the Photo class (v7)
tail = re.compile(r"(    :cond_6\n    invoke-virtual \{)(v\d+)(\}, Ljava/lang/Class;->getName\(\)Ljava/lang/String;\n)")
th = list(tail.finditer(t))
if len(th) != 1 or th[0].group(2) != h.group("c"):
    sys.exit("hide_video_settings: expected exactly 1 Video class name read in the tab selection, found %d" % len(th))
t = t[:th[0].start(2)] + "v7" + t[th[0].end(2):]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(t)
print("hide_video_settings: Video tab not added to the list in " + rel)

# the search index entry for the Video page
rel2 = "com/android/camera/settings/CameraSettingsSearchProvider.smali"
path2 = next((os.path.join(root, d, rel2) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel2))), None)
if not path2:
    sys.exit("hide_video_settings: %s not found" % rel2)
s = open(path2, encoding="utf-8", errors="surrogateescape").read()
pat2 = re.compile(r"(    invoke-static \{\}, Lcom/android/camera/data/data/y;->L0\(\)Z\n\n    move-result v1\n\n)"
                  r"(    const-string/jumbo v3, \"target_tag:com\.android\.camera\.fragment\.settings\.CameraCamcorderPreferenceFragment\"\n)")
h2 = list(pat2.finditer(s))
if len(h2) != 1:
    sys.exit("hide_video_settings: expected exactly 1 Video search entry, found %d" % len(h2))
m = h2[0]
open(path2, "w", encoding="utf-8", errors="surrogateescape").write(s[:m.end(1)] + "    const/4 v1, 0x0\n\n" + s[m.start(2):])
print("hide_video_settings: Video search entry disabled in " + rel2)
