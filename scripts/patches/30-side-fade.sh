#!/usr/bin/env bash
# P10: skip the edge-fade effect that needs hidden Canvas APIs (see side_fade.py)
set -euo pipefail
python3 -I "$(dirname "$0")/side_fade.py" "$1"
