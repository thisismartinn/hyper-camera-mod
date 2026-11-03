#!/usr/bin/env python3
"""Light-base patch 103: trim the feature screens of modes this build does not offer.

1. "Feature descriptions" (DescriptionActivity): the tab list comes from com.android.camera.data.data.t.c(); the activity constructor passes it through
   essentialmoments.light.DescTabs.filter, which removes Pro photo, Pro video, Fastshot, Time-lapse, Long exposure, Live cinematography and ID photo (and keeps the list if it would end empty).
2. "Feature layout" (General settings): CameraCommonPreferenceFragment.addCustomizationPreferences adds the "pref_custom_feature_layout" preference; only that add is dropped.
3. The settings search index (CameraSettingsSearchProvider.query) lists "Feature layout" too; its availability test is forced to false.

Every edit is an insertion of a call whose registers are already set, or the removal of an instruction group whose registers are written again before they are read.
Fails unless each anchor matches exactly once.

Usage: 103_hide_feature_ui.py <decoded-dir>
"""
import os, re, sys

root = sys.argv[1]

def find(rel):
    for d in sorted(os.listdir(root)):
        if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel)):
            return os.path.join(root, d, rel)
    sys.exit("hide_feature_ui: %s not found" % rel)

def rw(path, fn):
    t = open(path, encoding="utf-8", errors="surrogateescape").read()
    t2 = fn(t)
    open(path, "w", encoding="utf-8", errors="surrogateescape").write(t2)

# 1. description tabs
rel = "com/android/camera/description/DescriptionActivity.smali"
def tabs(t):
    pat = re.compile(r"(    invoke-static \{\}, Lcom/android/camera/data/data/t;->c\(\)Ljava/util/ArrayList;\n\n    move-result-object v0\n\n)"
                     r"(    iput-object v0, p0, Lcom/android/camera/description/DescriptionActivity;->U:Ljava/util/ArrayList;\n)")
    h = list(pat.finditer(t))
    if len(h) != 1:
        sys.exit("hide_feature_ui: expected exactly 1 description tab list, found %d" % len(h))
    m = h[0]
    return t[:m.end(1)] + "    invoke-static {v0}, Lessentialmoments/light/DescTabs;->filter(Ljava/util/ArrayList;)V\n\n" + t[m.start(2):]
rw(find(rel), tabs)
print("hide_feature_ui: description tabs filtered in " + rel)

# 2. Feature layout preference
rel = "com/android/camera/fragment/settings/CameraCommonPreferenceFragment.smali"
def pref(t):
    pat = re.compile(r"    const-string v2, \"pref_custom_feature_layout\"\n\n"
                     r"    const v3, 0x7f141026\n\n"
                     r"    invoke-virtual \{p0, v0, v2, v3, v1\}, Lcom/android/camera/fragment/settings/b;->addPreference\(Landroidx/preference/PreferenceGroup;Ljava/lang/String;II\)V\n\n"
                     r"(    invoke-static \{\}, LK2/g;->E\(\)Z\n\n    move-result v2\n\n    if-nez v2, :cond_1\n\n    const-string v2, \"pref_custom_more_mode\"\n\n    const v3, 0x7f141096\n)")
    h = list(pat.finditer(t))
    if len(h) != 1:
        sys.exit("hide_feature_ui: expected exactly 1 Feature layout preference, found %d" % len(h))
    m = h[0]
    return t[:m.start()] + t[m.start(1):]
rw(find(rel), pref)
print("hide_feature_ui: Feature layout preference not added in " + rel)

# 3. settings search entry
rel = "com/android/camera/settings/CameraSettingsSearchProvider.smali"
def search(t):
    pat = re.compile(r"(    invoke-virtual \{p4\}, L[^;]+;->S1\(\)Z\n\n    move-result v1\n\n)(    if-eqz v1, :cond_15\n\n    const v1, 0x7f141026\n)")
    h = list(pat.finditer(t))
    if len(h) != 1:
        sys.exit("hide_feature_ui: expected exactly 1 Feature layout search entry, found %d" % len(h))
    m = h[0]
    return t[:m.end(1)] + "    const/4 v1, 0x0\n\n" + t[m.start(2):]
rw(find(rel), search)
print("hide_feature_ui: Feature layout search entry disabled in " + rel)
