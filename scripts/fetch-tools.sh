#!/usr/bin/env bash
# Usage: fetch-tools.sh <dir>   Downloads apktool and uber-apk-signer into <dir>, checking pinned sha256 sums.
set -euo pipefail
d="$1"; mkdir -p "$d"
get() { # url file sha256
  curl -fsSL --retry 4 -o "$d/$2" "$1"
  echo "$3  $d/$2" | sha256sum -c -
}
get https://github.com/iBotPeaches/Apktool/releases/download/v2.10.0/apktool_2.10.0.jar apktool.jar c0350abbab5314248dfe2ee0c907def4edd14f6faef1f5d372d3d4abd28f0431
get https://github.com/patrickfav/uber-apk-signer/releases/download/v1.3.0/uber-apk-signer-1.3.0.jar uber-apk-signer.jar e1299fd6fcf4da527dd53735b56127e8ea922a321128123b9c32d619bba1d835
get https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.9.35/r8-8.9.35.jar r8.jar 204b2fc2b0f4e888dc0ef748b58090def1bf4185068d36abbb94841dbc7107a8
get https://dl.google.com/android/repository/platform-36_r02.zip platform-36.zip 37607369a28c5b640b3a7998868d45898ebcb777565a0e85f9acf36f29631d2e
unzip -p "$d/platform-36.zip" android-36/android.jar > "$d/android.jar"
rm -f "$d/platform-36.zip"
