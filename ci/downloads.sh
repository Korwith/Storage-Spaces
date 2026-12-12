#!/usr/bin/env bash
# Writes the downloads table (see ci/downloads.py), as Kirmod's ci/downloads.sh does for Kirmod and Kirmod Extras.
#   ci/downloads.sh [OUT]    (default: DOWNLOADS.md in this repo; KIRMOD_DIR defaults to ./kirmod, then ../Kirmod)
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${1:-$ROOT/DOWNLOADS.md}"

if [[ -z "${GITHUB_TOKEN:-}${GH_TOKEN:-}" ]] && command -v gh >/dev/null 2>&1; then
    GITHUB_TOKEN="$(gh auth token 2>/dev/null || true)"
    export GITHUB_TOKEN
fi

python3 "$ROOT/ci/downloads.py" --repo "${STORAGE_SPACES_REPO:-Korwith/Storage-Spaces}" --out "$OUT"
echo "Storage Spaces downloads -> $OUT"
