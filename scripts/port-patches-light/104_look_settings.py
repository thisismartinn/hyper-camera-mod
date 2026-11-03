#!/usr/bin/env python3
"""Light-base patch 104: "M10R look" row in Settings > Photo that opens essentialmoments.light.LookActivity (sliders for the M9 / M10R tuning, see M10rBin / LookSettings).

1. two new string resources (em_look_title, em_look_summary) with explicit ids after the highest string id;
2. LookActivity declared in the manifest (not exported);
3. CameraCapturePreferenceFragment:
   - new method addEmLookPreference() (the same calls as addCaptureMethodPreference), called at the end of addCurrentPreferences();
   - registerPreferenceListener(): the new preference gets the fragment as its click listener (same as the neighbouring entries);
   - onPreferenceClickKeyHandle(): LookEntry.open(activity, key) runs first and consumes the click of our key.
Every anchor must match exactly once.

Usage: 104_look_settings.py <decoded-dir>
"""
import os, re, sys

root = sys.argv[1]

# 1. strings
pub = os.path.join(root, "res", "values", "public.xml")
t = open(pub, encoding="utf-8").read()
ids = [int(x, 16) for x in re.findall(r'type="string" name="[^"]*" id="(0x7f14[0-9a-f]{4})"', t)]
if not ids or "em_look_title" in t:
    sys.exit("look_settings: no string ids found or already declared")
tid, sid = max(ids) + 1, max(ids) + 2
if sid > 0x7f14ffff:
    sys.exit("look_settings: no free string id")
last = max(re.finditer(r'<public type="string" name="[^"]*" id="(0x7f14[0-9a-f]{4})" />', t), key=lambda m: int(m.group(1), 16))
t = t[:last.end()] + ('\n    <public type="string" name="em_look_title" id="0x%08x" />\n    <public type="string" name="em_look_summary" id="0x%08x" />' % (tid, sid)) + t[last.end():]
open(pub, "w", encoding="utf-8").write(t)
sp = os.path.join(root, "res", "values", "strings.xml")
s = open(sp, encoding="utf-8").read()
if s.count("</resources>") != 1:
    sys.exit("look_settings: strings.xml has no single </resources>")
s = s.replace("</resources>", '    <string name="em_look_title">M10R look</string>\n    <string name="em_look_summary">Detail softening, softness, white balance and tone of the M9 / M10R styles</string>\n</resources>')
open(sp, "w", encoding="utf-8").write(s)

# 2. manifest
mp = os.path.join(root, "AndroidManifest.xml")
m = open(mp, encoding="utf-8").read()
if m.count("</application>") != 1 or "LookActivity" in m:
    sys.exit("look_settings: manifest anchor")
m = m.replace("</application>", '<activity android:name="essentialmoments.light.LookActivity" android:exported="false" android:theme="@android:style/Theme.DeviceDefault.DayNight"/></application>')
open(mp, "w", encoding="utf-8").write(m)

# 3. fragment
rel = "com/android/camera/fragment/settings/CameraCapturePreferenceFragment.smali"
path = next((os.path.join(root, d, rel) for d in sorted(os.listdir(root)) if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel))), None)
if not path:
    sys.exit("look_settings: %s not found" % rel)
f = open(path, encoding="utf-8", errors="surrogateescape").read()

def once(pattern, flags=0):
    h = list(re.finditer(pattern, f, flags))
    if len(h) != 1:
        sys.exit("look_settings: expected exactly 1 anchor for %r, found %d" % (pattern[:70], len(h)))
    return h[0]

# 3a. new method + call
m1 = once(r"\.method public addCurrentPreferences\(\)V\n")
new_method = (".method public addEmLookPreference()V\n    .locals 4\n\n"
              "    const-string v0, \"key_category_em_look_setting\"\n\n    const/4 v1, -0x1\n\n"
              "    invoke-virtual {p0, v0, v1}, Lcom/android/camera/fragment/settings/b;->addCategory(Ljava/lang/String;I)Landroidx/preference/PreferenceCategory;\n\n"
              "    move-result-object v0\n\n"
              "    iget-object v1, p0, Lcom/android/camera/fragment/settings/b;->mPreferenceGroup:Landroidx/preference/PreferenceScreen;\n\n"
              "    invoke-virtual {v1, v0}, Landroidx/preference/PreferenceGroup;->j0(Landroidx/preference/Preference;)Z\n\n"
              "    const v1, 0x%08x\n\n    const-string v2, \"pref_em_m10r_look\"\n\n    const v3, 0x%08x\n\n"
              "    invoke-virtual {p0, v0, v2, v3, v1}, Lcom/android/camera/fragment/settings/b;->addPreference(Landroidx/preference/PreferenceGroup;Ljava/lang/String;II)V\n\n"
              "    return-void\n.end method\n\n" % (sid, tid))
f = f[:m1.start()] + new_method + f[m1.start():]
m2 = once(r"(\.method public addCurrentPreferences\(\)V\n    \.locals 0\n.*?)(    return-void\n\.end method)", re.S)
f = f[:m2.start(2)] + "    invoke-virtual {p0}, Lcom/android/camera/fragment/settings/CameraCapturePreferenceFragment;->addEmLookPreference()V\n\n" + f[m2.start(2):]

# 3b. click listener registration
m3 = once(r"(\.method public registerPreferenceListener\(\)V\n    \.locals 2\n.*?    :cond_7\n)(    return-void\n\.end method)", re.S)
block = ("    iget-object v0, p0, Lcom/android/camera/fragment/settings/b;->mPreferenceGroup:Landroidx/preference/PreferenceScreen;\n\n"
         "    const-string v1, \"pref_em_m10r_look\"\n\n"
         "    invoke-virtual {v0, v1}, Landroidx/preference/PreferenceGroup;->k0(Ljava/lang/CharSequence;)Landroidx/preference/Preference;\n\n"
         "    move-result-object v0\n\n    if-eqz v0, :em_look_skip\n\n"
         "    iput-object p0, v0, Landroidx/preference/Preference;->f:Landroidx/preference/Preference$d;\n\n    :em_look_skip\n")
f = f[:m3.start(2)] + block + f[m3.start(2):]

# 3c. click handling
m4 = once(r"(\.method public onPreferenceClickKeyHandle\(Ljava/lang/String;Ljava/lang/Class;\)Z\n    \.locals 17\n.*?    move-object/from16 v0, p0\n\n    move-object/from16 v1, p1\n\n    move-object/from16 v2, p2\n\n)", re.S)
hook = ("    invoke-virtual {v0}, Landroidx/fragment/app/Fragment;->requireActivity()Landroidx/fragment/app/p;\n\n    move-result-object v3\n\n"
        "    invoke-static {v3, v1}, Lessentialmoments/light/LookEntry;->open(Landroid/content/Context;Ljava/lang/String;)Z\n\n    move-result v3\n\n"
        "    if-eqz v3, :em_look_cont\n\n    const/4 v3, 0x1\n\n    return v3\n\n    :em_look_cont\n")
f = f[:m4.end(1)] + hook + f[m4.end(1):]
open(path, "w", encoding="utf-8", errors="surrogateescape").write(f)
print("look_settings: strings 0x%08x / 0x%08x, manifest, Photo settings row and click handling in %s" % (tid, sid, rel))
