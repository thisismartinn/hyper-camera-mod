#!/usr/bin/env bash
# Package the built app as a systemless Magisk module that installs it as a privileged system app (/system/priv-app).
# Usage: make-module.sh <nolib-signed.apk> <apk-with-libs> <decoded AndroidManifest.xml> <package id> <out.zip>
#   nolib-signed.apk : the app signed after its lib/ folder was removed (system apps load libraries from a lib folder next to the APK)
#   apk-with-libs    : an APK that still has lib/arm64-v8a, the libraries are extracted from it
# The module also carries /system/etc/permissions/privapp-permissions-<package>.xml listing EVERY permission the manifest requests: with
# ro.control_privapp_permissions=enforce a privileged permission missing there stops the system from booting, and extra entries are harmless.
# Private use only: the module contains Xiaomi's libraries and models like the APK does.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
apk="$(realpath "$1")"; libs="$(realpath "$2")"; manifest="$(realpath "$3")"; pkg="$4"; out="$(realpath -m "$5")"
name=EssentialCamera
tmp="$(mktemp -d)"; mod="$tmp/mod"
cp -r "$here/../module-template" "$mod"
dir="$mod/system/priv-app/$name"
mkdir -p "$dir/lib/arm64" "$mod/system/etc/permissions"
cp "$apk" "$dir/$name.apk"
unzip -q -j "$libs" 'lib/arm64-v8a/*.so' -d "$dir/lib/arm64"
python3 -I - "$manifest" "$pkg" > "$mod/system/etc/permissions/privapp-permissions-$pkg.xml" <<'PY'
import re, sys
text = open(sys.argv[1], encoding="utf-8").read()
names = sorted(set(re.findall(r'<uses-permission(?:-sdk-23|-sdk-m)?\s[^>]*android:name="([^"]+)"', text)))
print('<?xml version="1.0" encoding="utf-8"?>')
print("<permissions>")
print('    <privapp-permissions package="%s">' % sys.argv[2])
for n in names:
    print('        <permission name="%s"/>' % n)
print("    </privapp-permissions>")
print("</permissions>")
PY
cat > "$mod/module.prop" <<P
id=essentialmoments_priv
name=Essential Camera (privileged app)
version=$(date +%Y.%m.%d)
versionCode=$(date +%y%m%d)
author=private
description=Installs com.martin.essentialmoments as a privileged system app. Private use only (contains Xiaomi files).
P
chmod 755 "$mod/META-INF/com/google/android/update-binary"
( cd "$mod" && zip -q -r -9 "$out" . )
echo "module $out ($(stat -c%s "$out") bytes), $(grep -c '<permission ' "$mod/system/etc/permissions/privapp-permissions-$pkg.xml") permissions, $(ls "$dir/lib/arm64" | wc -l) libraries"
rm -rf "$tmp"
