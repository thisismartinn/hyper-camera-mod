#!/usr/bin/env bash
# P11: accept the camera id list a normal app gets (see camera_ids.py)
set -euo pipefail
python3 -I "$(dirname "$0")/camera_ids.py" "$1"
