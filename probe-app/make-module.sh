#!/usr/bin/env bash
# Package the probe app as a systemless Magisk module that installs it as a privileged system app (/system/priv-app), to test whether
# the camera service gives vendor tags (xiaomi.bokeh.*) to a privileged app. Usage: make-module.sh <signed.apk> <out.zip>
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
apk="$(realpath "$1")"; out="$(realpath -m "$2")"
tmp="$(mktemp -d)"; mod="$tmp/mod"
cp -r "$here/../module-template" "$mod"
mkdir -p "$mod/system/priv-app/EMProbe" "$mod/system/etc/permissions"
cp "$apk" "$mod/system/priv-app/EMProbe/EMProbe.apk"
cat > "$mod/system/etc/permissions/privapp-permissions-com.martin.emprobe.xml" <<'X'
<?xml version="1.0" encoding="utf-8"?>
<permissions>
    <privapp-permissions package="com.martin.emprobe">
        <permission name="android.permission.CAMERA"/>
    </privapp-permissions>
</permissions>
X
cat > "$mod/module.prop" <<P
id=emprobe_priv
name=EM Probe (privileged app)
version=$(date +%Y.%m.%d)
versionCode=$(date +%y%m%d)
author=private
description=Installs com.martin.emprobe as a privileged system app for camera tests.
P
chmod 755 "$mod/META-INF/com/google/android/update-binary"
( cd "$mod" && zip -q -r -9 "$out" . )
rm -rf "$tmp"
echo "module $out ($(stat -c%s "$out") bytes)"
