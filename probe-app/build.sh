#!/usr/bin/env bash
# Builds the EM Probe test app (plain Android app, no Xiaomi files in it).
# Usage: probe-app/build.sh <build-tools dir> <android.jar> <r8.jar> <out.apk>
# Signing: $SIGNING_KEYSTORE_B64 (+ $KEYSTORE_PASS, $KEY_ALIAS) when set, else an ephemeral key.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
bt="$(realpath "$1")"; jar="$(realpath "$2")"; r8="$(realpath "$3")"; out="$(realpath -m "$4")"
w="$(mktemp -d)"
mkdir -p "$w/classes" "$w/dex"
javac --release 17 -Xlint:-options -cp "$jar" -d "$w/classes" "$here"/java/essentialmoments/probe/*.java "$here"/../java-optional/haltest/essentialmoments/probe/HalTestActivity.java
java -cp "$r8" com.android.tools.r8.D8 --release --min-api 31 --lib "$jar" --output "$w/dex" $(find "$w/classes" -name '*.class')
"$bt/aapt2" link -o "$w/base.apk" --manifest "$here/AndroidManifest.xml" -I "$jar" --min-sdk-version 31 --target-sdk-version 34
( cd "$w/dex" && zip -q -j "$w/base.apk" classes.dex )
"$bt/zipalign" -f 4 "$w/base.apk" "$w/aligned.apk"
ks="$w/key.jks"; pass="${KEYSTORE_PASS:-android}"; alias="${KEY_ALIAS:-key}"
if [ -n "${SIGNING_KEYSTORE_B64:-}" ]; then
  echo "$SIGNING_KEYSTORE_B64" | base64 -d > "$ks"
else
  keytool -genkeypair -keystore "$ks" -storepass "$pass" -keypass "$pass" -alias "$alias" -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=EM Probe" >/dev/null
fi
"$bt/apksigner" sign --ks "$ks" --ks-pass "pass:$pass" --key-pass "pass:$pass" --ks-key-alias "$alias" --out "$out" "$w/aligned.apk"
"$bt/apksigner" verify "$out"
rm -rf "$w"
echo "built $out ($(stat -c%s "$out") bytes)"
