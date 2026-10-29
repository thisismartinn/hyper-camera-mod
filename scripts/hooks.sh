#!/usr/bin/env bash
# Usage: hooks.sh <jadx-sources-dir>
# Prints the call sites from non-port classes into the port's com.codex / com.leicamoments code.
set -euo pipefail
cd "$1"
grep -rnE "com\.(codex\.(leicaapp|lmport|lmoments)|leicamoments\.app)\.[A-Za-z0-9_]+" --include=*.java . \
  | grep -vE "^\./com/(codex|leicamoments)/" | cut -c1-200
