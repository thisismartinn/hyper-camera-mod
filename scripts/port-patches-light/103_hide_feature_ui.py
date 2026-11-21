#!/usr/bin/env python3
"""Light-base patch 103: trim the feature screens and Settings entries of modes/features this build does not offer.

1. "Feature descriptions" (DescriptionActivity): passes com.android.camera.data.data.t.c() through
   essentialmoments.light.DescTabs.filter, which removes Pro photo, Pro video, Fastshot, Time-lapse, Long exposure, Live cinematography and ID photo.
2. General settings (CameraCommonPreferenceFragment):
   - Drops "Camera ring" (addHandleRingPreferences) in addCurrentPreferences.
   - Drops "Feature layout" (pref_custom_feature_layout) and "Camera modes" (pref_custom_more_mode) in addCustomizationPreferences,
     and hides the customization category if empty.
3. Photo settings (CameraCapturePreferenceFragment):
   - Drops Pro photo and Fastshot / Street shot preference sections from addCurrentPreferences.
4. Feature flags (Pe/b.smali & Ck/a.smali):
   - O1()Z (isSupportVideoWatermark) -> false: hides the "Video" tab in Watermark settings and disables VideoWmManager.
   - M0()Z (isSupportDocumentMode) -> false: disables Document mode / AI doc detect and removes "Document scanner" from Smart suggestions.
   - v1()Z (isSupportOCR) -> false: disables OCR and removes "Recognize text" from Smart suggestions.
   - Ck/a.j()Z -> false: disables QR code scanning.
5. Smart suggestions (f5/a.smali):
   - Drops "Scan QR codes" (pref_scan_qrcode_key) while keeping v2 = Boolean.TRUE for the following entry.
6. Settings search index (CameraSettingsSearchProvider.query):
   - Drops "Recognize text" (0x7f14144f), "Camera ring" (0x7f140e66), "Scan QR codes" (0x7f14112e), and "Feature layout" (0x7f141026).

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

def replace_once(t, pat, repl, desc):
    h = list(pat.finditer(t))
    if len(h) != 1:
        sys.exit("hide_feature_ui: expected exactly 1 %s, found %d" % (desc, len(h)))
    m = h[0]
    return t[:m.start()] + (repl(m) if callable(repl) else repl) + t[m.end():]

# 1. Description tabs
rel = "com/android/camera/description/DescriptionActivity.smali"
def patch_tabs(t):
    pat = re.compile(
        r"(    invoke-static \{\}, Lcom/android/camera/data/data/t;->c\(\)Ljava/util/ArrayList;\n\n    move-result-object v0\n\n)"
        r"(    iput-object v0, p0, Lcom/android/camera/description/DescriptionActivity;->U:Ljava/util/ArrayList;\n)"
    )
    return replace_once(
        t, pat,
        lambda m: m.group(1) + "    invoke-static {v0}, Lessentialmoments/light/DescTabs;->filter(Ljava/util/ArrayList;)V\n\n" + m.group(2),
        "description tab list"
    )
rw(find(rel), patch_tabs)
print("hide_feature_ui: description tabs filtered in " + rel)

# 2. CameraCommonPreferenceFragment: Camera ring, Feature layout, Camera modes
rel = "com/android/camera/fragment/settings/CameraCommonPreferenceFragment.smali"
def patch_common_prefs(t):
    # 2a. Drop addHandleRingPreferences() call ("Camera ring")
    pat_ring = re.compile(
        r"    invoke-virtual \{p0\}, Lcom/android/camera/fragment/settings/CameraCommonPreferenceFragment;->addHandleRingPreferences\(\)V\n\n"
    )
    t = replace_once(t, pat_ring, "", "addHandleRingPreferences call")

    # 2b. Drop "pref_custom_feature_layout" and "pref_custom_more_mode" in addCustomizationPreferences
    pat_cust = re.compile(
        r"    const-string v2, \"pref_custom_feature_layout\"\n\n"
        r"    const v3, 0x7f141026\n\n"
        r"    invoke-virtual \{p0, v0, v2, v3, v1\}, Lcom/android/camera/fragment/settings/b;->addPreference\(Landroidx/preference/PreferenceGroup;Ljava/lang/String;II\)V\n\n"
        r"    invoke-static \{\}, LK2/g;->E\(\)Z\n\n"
        r"    move-result v2\n\n"
        r"    if-nez v2, :cond_1\n\n"
        r"    const-string v2, \"pref_custom_more_mode\"\n\n"
        r"    const v3, 0x7f141096\n\n"
        r"    invoke-virtual \{p0, v0, v2, v3, v1\}, Lcom/android/camera/fragment/settings/b;->addPreference\(Landroidx/preference/PreferenceGroup;Ljava/lang/String;II\)V\n\n"
    )
    t = replace_once(t, pat_cust, "", "Feature layout and Camera modes preferences")

    # 2c. Hide customization category if empty at the end of addCustomizationPreferences
    pat_end = re.compile(
        r"(    const-string v2, \"pref_tint_color\"\n\n"
        r"    const v3, 0x7f140f90\n\n"
        r"    invoke-virtual \{p0, v0, v2, v3, v1\}, Lcom/android/camera/fragment/settings/b;->addPreference\(Landroidx/preference/PreferenceGroup;Ljava/lang/String;II\)V\n\n"
        r"    :cond_2\n)"
        r"(    return-void\n\.end method)"
    )
    t = replace_once(
        t, pat_end,
        lambda m: m.group(1) + "    invoke-virtual {p0, v0}, Lcom/android/camera/fragment/settings/CameraPreferenceFragment;->hideCategoryIfGroupEmpty(Landroidx/preference/PreferenceCategory;)V\n\n" + m.group(2),
        "addCustomizationPreferences end"
    )
    return t
rw(find(rel), patch_common_prefs)
print("hide_feature_ui: Camera ring, Feature layout, and Camera modes hidden in " + rel)

# 3. CameraCapturePreferenceFragment: drop Pro photo & Street shot preferences
rel = "com/android/camera/fragment/settings/CameraCapturePreferenceFragment.smali"
def patch_capture_prefs(t):
    pat = re.compile(
        r"    invoke-virtual \{p0\}, Lcom/android/camera/fragment/settings/CameraCapturePreferenceFragment;->addProPhotoPreference\(\)V\n\n"
        r"    invoke-virtual \{p0\}, Lcom/android/camera/fragment/settings/CameraCapturePreferenceFragment;->addStreetShotPreference\(\)V\n\n"
    )
    return replace_once(t, pat, "", "ProPhoto and StreetShot preference calls")
rw(find(rel), patch_capture_prefs)
print("hide_feature_ui: ProPhoto and StreetShot preferences hidden in " + rel)

# 4. Pe/b.smali: disable Video watermark (O1), Document mode (M0), and OCR (v1)
rel = "Pe/b.smali"
def patch_pe_b(t):
    for mname in ("O1", "M0", "v1"):
        pat = re.compile(
            r"(\.method public final " + mname + r"\(\)Z\n)"
            r"[\s\S]*?"
            r"(\.end method)"
        )
        t = replace_once(
            t, pat,
            lambda m: m.group(1) + "    .locals 0\n\n    const/4 p0, 0x0\n\n    return p0\n" + m.group(2),
            "Pe/b->" + mname + "()Z"
        )
    return t
rw(find(rel), patch_pe_b)
print("hide_feature_ui: O1 (VideoWatermark), M0 (DocumentMode), v1 (OCR) disabled in " + rel)

# 5. Ck/a.smali & f5/a.smali: disable QR scanner and remove from Smart suggestions
rel = "Ck/a.smali"
def patch_ck_a(t):
    pat = re.compile(
        r"(\.method public final j\(\)Z\n)"
        r"[\s\S]*?"
        r"(\.end method)"
    )
    return replace_once(
        t, pat,
        lambda m: m.group(1) + "    .locals 0\n\n    const/4 p0, 0x0\n\n    return p0\n" + m.group(2),
        "Ck/a->j()Z"
    )
rw(find(rel), patch_ck_a)
print("hide_feature_ui: QR scanner flag j()Z disabled in " + rel)

rel = "f5/a.smali"
def patch_smart_guide(t):
    pat = re.compile(
        r"    new-instance p0, Lf5/a;\n\n"
        r"    invoke-virtual \{v2\}, Ljava/lang/Object;->getClass\(\)Ljava/lang/Class;\n\n"
        r"    sget-object v2, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;\n\n"
        r"    const v3, 0x7f14112d\n\n"
        r"    invoke-virtual \{v1, v3\}, Landroid/content/Context;->getString\(I\)Ljava/lang/String;\n\n"
        r"    move-result-object v3\n\n"
        r"    const-string v4, \"pref_scan_qrcode_key\"\n\n"
        r"    const v5, 0x7f14112e\n\n"
        r"    invoke-direct \{p0, v4, v2, v5, v3\}, Lf5/a;-><init>\(Ljava/lang/String;Ljava/lang/Boolean;ILjava/lang/String;\)V\n\n"
        r"    invoke-virtual \{v0, p0\}, Ljava/util/ArrayList;->add\(Ljava/lang/Object;\)Z\n\n"
    )
    return replace_once(
        t, pat,
        "    sget-object v2, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;\n\n",
        "pref_scan_qrcode_key in f5/a.smali"
    )
rw(find(rel), patch_smart_guide)
print("hide_feature_ui: Scan QR codes removed from Smart suggestions in " + rel)

# 6. Settings search index (CameraSettingsSearchProvider.query)
rel = "com/android/camera/settings/CameraSettingsSearchProvider.smali"
def patch_search(t):
    # 6a. Drop OCR ("Recognize text" 0x7f14144f) while preserving p5 = SmartGuideFragment target_tag
    pat_ocr = re.compile(
        r"    new-instance p3, Le7/e;\n\n"
        r"    const p4, 0x7f14144f\n\n"
        r"(    const-string/jumbo p5, \"target_tag:com\.android\.camera\.fragment\.settings\.capture\.SmartGuideFragment\"\n\n)"
        r"    invoke-direct \{p3, p4, p5\}, Le7/e;-><init>\(ILjava/lang/String;\)V\n\n"
        r"    invoke-virtual \{p2, p3\}, Ljava/util/ArrayList;->add\(Ljava/lang/Object;\)Z\n\n"
    )
    t = replace_once(t, pat_ocr, lambda m: m.group(1), "OCR search entry (0x7f14144f)")

    # 6b. Disable Camera ring (0x7f140e66)
    pat_ring = re.compile(
        r"(    invoke-interface \{p3\}, Lr9/f;->b\(\)Z\n\n    move-result p3\n\n)"
        r"(    if-eqz p3, :cond_0\n\n    const p3, 0x7f140e66\n)"
    )
    t = replace_once(
        t, pat_ring,
        lambda m: m.group(1) + "    const/4 p3, 0x0\n\n" + m.group(2),
        "Camera ring search entry (0x7f140e66)"
    )

    # 6c. Drop Scan QR codes (0x7f14112e)
    pat_qr = re.compile(
        r"    new-instance v1, Le7/e;\n\n"
        r"    const v6, 0x7f14112e\n\n"
        r"    invoke-direct \{v1, v6, p5\}, Le7/e;-><init>\(ILjava/lang/String;\)V\n\n"
        r"    invoke-virtual \{p2, v1\}, Ljava/util/ArrayList;->add\(Ljava/lang/Object;\)Z\n\n"
    )
    t = replace_once(t, pat_qr, "", "Scan QR codes search entry (0x7f14112e)")

    # 6d. Disable Feature layout (0x7f141026)
    pat_fl = re.compile(
        r"(    invoke-virtual \{p4\}, L[^;]+;->S1\(\)Z\n\n    move-result v1\n\n)"
        r"(    if-eqz v1, :cond_15\n\n    const v1, 0x7f141026\n)"
    )
    t = replace_once(
        t, pat_fl,
        lambda m: m.group(1) + "    const/4 v1, 0x0\n\n" + m.group(2),
        "Feature layout search entry (0x7f141026)"
    )
    return t
rw(find(rel), patch_search)
print("hide_feature_ui: OCR, Camera ring, QR scanner, and Feature layout search entries disabled in " + rel)
