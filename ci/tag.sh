#!/usr/bin/env bash
# Tags the most recent commit (HEAD) for release, with the tag the workflow expects:
#
#     ci/tag.sh            -> v1.3, or v1.3-build2, v1.3-build3... if v1.3 is already taken
#
# The version is the plugin's, from new KirPlugin("Storage Spaces", "VERSION", ...) in mod_KirmodStorageSpaces.java.
# Tags on GitHub (origin) count as taken too, so a rebuild never reuses one. The tag is only created locally:
# the release and Modrinth jobs run once it is on GitHub.
set -euo pipefail
cd "$(dirname "$0")/.."

version=$(sed -n 's/.*new KirPlugin("Storage Spaces", "\([^"]*\)".*/\1/p' src/net/minecraft/src/mod_KirmodStorageSpaces.java)
[ -n "$version" ] || { echo "tag: no plugin version in mod_KirmodStorageSpaces.java" >&2; exit 1; }

head=$(git rev-parse --short HEAD)
if existing=$(git tag --points-at HEAD --list 'v*') && [ -n "$existing" ]; then
    echo "tag: $head is already tagged: $existing" >&2
    exit 1
fi
if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
    echo "tag: warning: there are uncommitted changes; the tag is on $head without them" >&2
fi

# Every tag of this version, here and on origin (if it can be reached).
taken=$( { git tag --list "v$version" "v$version-build*"
           git ls-remote --tags --refs origin "v$version" "v$version-build*" 2>/dev/null | sed 's|.*refs/tags/||'
         } | sort -u)

if ! grep -qx "v$version" <<<"$taken"; then
    tag="v$version"
else
    last=$( { grep -o -- "-build[0-9]*$" <<<"$taken" || true; } | tr -dc '0-9\n' | sort -n | tail -n1)
    tag="v$version-build$(( ${last:-1} + 1 ))"
fi

label=$(python3 ci/modrinth.py --tag "$tag" --label)  # the workflow's own check of the tag
git tag -a "$tag" -m "Storage Spaces $label" HEAD
echo "Tagged $head ($(git log -1 --format=%s HEAD)) as $tag: Storage Spaces $label"
