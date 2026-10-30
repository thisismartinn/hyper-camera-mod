#!/usr/bin/env bash
# P12: remove direct calls to the hidden setupGlobalVendorTagDescriptor() (see vendor_tag.py)
set -euo pipefail
python3 -I "$(dirname "$0")/vendor_tag.py" "$1"
