#!/usr/bin/env bash
# P9: skip the MIUI system-app privacy dialog loop (see cta_policy.py)
set -euo pipefail
python3 -I "$(dirname "$0")/cta_policy.py" "$1"
