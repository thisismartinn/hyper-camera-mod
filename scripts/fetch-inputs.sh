#!/usr/bin/env bash
# Usage: fetch-inputs.sh <url> <output-file>
# Downloads an APK. Accepts a direct URL or a Google Drive "file/d/<id>" share link.
set -euo pipefail
url="$1"; out="$2"
if [[ "$url" =~ drive\.google\.com/file/d/([A-Za-z0-9_-]+) ]]; then
  url="https://drive.usercontent.google.com/download?id=${BASH_REMATCH[1]}&export=download&confirm=t"
fi
curl -fsSL --retry 4 --retry-delay 5 -o "$out" "$url"
unzip -tq "$out" >/dev/null   # fail early if Drive returned an HTML page
echo "fetched $out ($(stat -c%s "$out") bytes)"
