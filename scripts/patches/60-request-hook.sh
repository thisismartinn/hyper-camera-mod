#!/usr/bin/env bash
# P13: hook CaptureRequest.Builder.build() (see request_hook.py). Needs $JAVA_SMALI_DIR from build.sh.
set -euo pipefail
python3 -I "$(dirname "$0")/request_hook.py" "$1" "${JAVA_SMALI_DIR:?run via build.sh}"
