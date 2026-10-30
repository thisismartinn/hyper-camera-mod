#!/usr/bin/env bash
# Build the essential-moments camera from the 18 Pro APK plus files from the port APK.
# Usage: build.sh <base.apk> <port.apk> <out.apk>
# Needs: java, python3, tools/apktool.jar, tools/uber-apk-signer.jar (fetch-tools.sh).
# Signing: uses $SIGNING_KEYSTORE_B64 (+ $KEYSTORE_PASS, $KEY_ALIAS) when set, else an ephemeral key.
# An ephemeral key means every build has a different signature, so you must uninstall before installing the next one.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
base="$1"; port="$2"; out="$3"
pkg="${PACKAGE_ID:-com.martin.essentialmoments}"
label="${APP_LABEL:-Essential Moments}"
work="${WORK_DIR:-$(mktemp -d)}"
tools="${TOOLS_DIR:-$here/../tools}"

java -jar "$tools/apktool.jar" d -f -o "$work/app" "$base"
export JAVA_SMALI_DIR="$work/compat_smali"
TOOLS_DIR="$tools" "$here/java_to_smali.sh" "$JAVA_SMALI_DIR"
python3 -I "$here/rename_package.py" "$work/app" "$pkg" "$label"          # P0
python3 -I "$here/add_payload.py" "$port" "$work/app" "$here/keep-list.txt"   # P1
for p in "$here"/patches/*.sh; do [ -e "$p" ] && bash "$p" "$work/app"; done   # P2+ (added later)

java -jar "$tools/apktool.jar" b -o "$work/unsigned.apk" "$work/app"

ks="$work/key.jks"; pass="${KEYSTORE_PASS:-android}"; alias="${KEY_ALIAS:-key}"
if [ -n "${SIGNING_KEYSTORE_B64:-}" ]; then
  echo "$SIGNING_KEYSTORE_B64" | base64 -d > "$ks"
else
  keytool -genkeypair -keystore "$ks" -storepass "$pass" -keypass "$pass" -alias "$alias" \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=essential-moments" >/dev/null 2>&1
fi
java -jar "$tools/uber-apk-signer.jar" --apks "$work/unsigned.apk" --ks "$ks" --ksPass "$pass" \
  --ksAlias "$alias" --ksKeyPass "$pass" --out "$work/signed" --allowResign >/dev/null
cp "$work"/signed/*-aligned-signed.apk "$out"
echo "built $out ($(stat -c%s "$out") bytes)"
