#!/usr/bin/env bash
# Rebuild the port APK under another package id (stage A: rename only, no stripping yet).
# Usage: build-port.sh <port.apk> <out.apk>
# Needs: java, python3, tools/apktool.jar, tools/uber-apk-signer.jar (fetch-tools.sh).
# Signing: uses $SIGNING_KEYSTORE_B64 (+ $KEYSTORE_PASS, $KEY_ALIAS) when set, else an ephemeral key.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
port="$1"; out="$2"
old="${PORT_PACKAGE:-com.kobbin.leica.compatccc}"
pkg="${PACKAGE_ID:-com.martin.essentialmoments}"
work="${WORK_DIR:-$(mktemp -d)}"
tools="${TOOLS_DIR:-$here/../tools}"

java -jar "$tools/apktool.jar" d -f -o "$work/app" "$port"
python3 -I "$here/rename_port.py" "$work/app" "$old" "$pkg"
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
