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
