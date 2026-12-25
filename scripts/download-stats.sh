#!/usr/bin/env bash
# Query GitHub Release APK download counts (requires gh CLI, logged in)
# Usage: bash scripts/download-stats.sh [owner/repo]
set -euo pipefail

REPO="${1:-js0935/HeliOBD}"

echo "== Downloads per release ($REPO) =="
gh api "repos/$REPO/releases" --paginate \
  --jq '[.[] | {tag: .tag_name, dl: ([.assets[].download_count] | add // 0)}]
        | sort_by(.dl) | reverse | .[] | "\(.tag)\t\(.dl)"'

echo
echo "== Total downloads =="
gh api "repos/$REPO/releases" --paginate \
  --jq '[.[].assets[].download_count] | add // 0'
