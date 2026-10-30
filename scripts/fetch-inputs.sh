#!/usr/bin/env bash
# Usage: fetch-inputs.sh <url> <output-file>
# Downloads an APK. Accepts a direct URL, a Google Drive "file/d/<id>" share link, or a release asset of a repository
# (https://github.com/<owner>/<repo>/releases/download/<tag>/<asset>), which uses $GH_TOKEN so private repositories work.
set -euo pipefail
url="$1"; out="$2"

if [[ "$url" =~ ^https://github\.com/([^/]+)/([^/]+)/releases/download/([^/]+)/(.+)$ && -n "${GH_TOKEN:-}" ]] && command -v gh >/dev/null; then
  repo="${BASH_REMATCH[1]}/${BASH_REMATCH[2]}"; tag="${BASH_REMATCH[3]}"; asset="${BASH_REMATCH[4]}"
  if gh release download "$tag" -R "$repo" -p "$asset" -O "$out" --clobber 2>/dev/null; then
    echo "fetched $out from release $repo@$tag ($(stat -c%s "$out") bytes)"
    exit 0
  fi
  echo "gh release download failed; trying the plain URL" >&2
fi

if [[ "$url" =~ drive\.google\.com/file/d/([A-Za-z0-9_-]+) ]]; then
  url="https://drive.usercontent.google.com/download?id=${BASH_REMATCH[1]}&export=download&confirm=t"
fi
curl -fsSL --retry 4 --retry-delay 5 -o "$out" "$url"

if ! unzip -tq "$out" >/dev/null 2>&1; then
  if grep -qi "quota exceeded\|too many users" "$out" 2>/dev/null; then
    echo "::error::Google Drive refused the download ('Quota exceeded': too many downloads of this file). Retry in about a day, or put the APK in a release of this repository and pass that URL." >&2
  else
    echo "::error::$out is not a valid APK/zip (the server probably returned a web page)." >&2
  fi
  exit 1
fi
echo "fetched $out ($(stat -c%s "$out") bytes)"
