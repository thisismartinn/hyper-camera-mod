#!/usr/bin/env bash
# Rebuild the port APK under another package id, then apply scripts/port-patches (java added as smali, probes, later the stripping).
# Usage: build-port.sh <port.apk> <out.apk>   Env: PORT_PACKAGE (the port's own package id), PATCH_SET (e.g. light = scripts/port-patches-light/patches.txt; empty = all of port-patches/).
# Needs: java, javac, python3, tools/{apktool,uber-apk-signer,r8}.jar and tools/android.jar (fetch-tools.sh).
# Signing: uses $SIGNING_KEYSTORE_B64 (+ $KEYSTORE_PASS, $KEY_ALIAS) when set, else an ephemeral key.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
port="$1"; out="$2"
old="${PORT_PACKAGE:-com.kobbin.leica.compatccc}"
pkg="${PACKAGE_ID:-com.martin.essentialmoments}"
label="${APP_LABEL:-Essential Camera}"
work="${WORK_DIR:-$(mktemp -d)}"
tools="${TOOLS_DIR:-$here/../tools}"

java -jar "$tools/apktool.jar" d -f -o "$work/app" "$port"
TOOLS_DIR="$tools" "$here/java_to_smali.sh" "$work/java_smali"
python3 -I "$here/rename_port.py" "$work/app" "$old" "$pkg" "$label"
python3 -I "$here/port-patches/00_add_java.py" "$work/app" "$work/java_smali"
if [ -n "${PATCH_SET:-}" ]; then
  # A named patch set (scripts/port-patches-<name>/patches.txt): one script name per line, looked up in that folder first, then in port-patches/.
  dir="$here/port-patches-$PATCH_SET"
  while read -r name; do
    case "$name" in ''|'#'*) continue;; esac
    if [ -e "$dir/$name" ]; then f="$dir/$name"; else f="$here/port-patches/$name"; fi
    [ -e "$f" ] || { echo "build-port: patch $name not found" >&2; exit 1; }
    python3 -I "$f" "$work/app"
  done < "$dir/patches.txt"
else
  for p in "$here"/port-patches/[1-9]*.py; do [ -e "$p" ] && python3 -I "$p" "$work/app"; done
fi
# HALTEST=1: declare the hand-started HAL test activity (test builds only)
[ "${HALTEST:-}" = "1" ] && python3 -I "$here/optional/101_haltest.py" "$work/app"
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

# Optional (MODULE_OUT=<zip>): the same app as a privileged-app Magisk module. The module copy has no lib/ folder (system apps load libraries from a lib folder next to
# the APK), so it is signed again after removing it.
if [ -n "${MODULE_OUT:-}" ]; then
  cp "$work/unsigned.apk" "$work/nolib.apk"
  zip -q -d "$work/nolib.apk" 'lib/*' || true
  java -jar "$tools/uber-apk-signer.jar" --apks "$work/nolib.apk" --ks "$ks" --ksPass "$pass" \
    --ksAlias "$alias" --ksKeyPass "$pass" --out "$work/signed-nolib" --allowResign >/dev/null
  "$here/make-module.sh" "$work"/signed-nolib/*-aligned-signed.apk "$out" "$work/app/AndroidManifest.xml" "$pkg" "$MODULE_OUT"
fi
