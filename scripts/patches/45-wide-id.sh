#!/usr/bin/env bash
# P14: main back camera id falls back to 0 (see wide_id.py)
set -euo pipefail
python3 -I "$(dirname "$0")/wide_id.py" "$1"
