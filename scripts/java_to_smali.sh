#!/usr/bin/env bash
# Compile the Java under java/ and turn it into smali for the decoded app.
# Usage: java_to_smali.sh <out-smali-dir>   Needs: javac, tools/android.jar, tools/r8.jar, tools/apktool.jar (fetch-tools.sh).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
tools="${TOOLS_DIR:-$here/../tools}"
out="$1"
tmp="$(mktemp -d)"
mkdir -p "$tmp/classes" "$tmp/dex"
# HALTEST=1 also compiles the optional HAL test activity (java-optional/haltest); it is not part of normal builds.
extra=""
[ "${HALTEST:-}" = "1" ] && extra="$(find "$here/../java-optional/haltest" -name '*.java')"
javac -nowarn --release 8 -cp "$tools/android.jar" -d "$tmp/classes" $(find "$here/../java" -name '*.java') $extra
java -cp "$tools/r8.jar" com.android.tools.r8.D8 --lib "$tools/android.jar" --min-api 29 --output "$tmp/dex" \
  $(find "$tmp/classes" -name '*.class')
rm -rf "$out"
mkdir -p "$tmp/disasm"
javac -nowarn -cp "$tools/apktool.jar" -d "$tmp/disasm" "$here/tools/Disasm.java"
java -cp "$tools/apktool.jar:$tmp/disasm" Disasm "$tmp/dex/classes.dex" "$out"
echo "java_to_smali: $(find "$out" -name '*.smali' | wc -l) smali files in $out"
