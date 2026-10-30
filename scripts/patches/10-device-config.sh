#!/usr/bin/env bash
# P8: stop the "Camera version isn't compatible with your device model" exit (see device_config.py)
set -euo pipefail
python3 -I "$(dirname "$0")/device_config.py" "$1" "${DEVICE_CONFIG:-madrid}"
