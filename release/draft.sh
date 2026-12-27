#!/usr/bin/env bash
# usage: release/draft.sh v<version>   makes a draft of the GitHub release from build/mods, after ./gradlew build
set -euo pipefail
cd "$(dirname "$0")/.."
tag=$1 version=${1#v}
files=()
while read -r file; do
    if [[ $file != sugartab-"$version"+* || ! -f build/mods/$file ]]; then
        echo "There is no $file for $tag. Set VERSION in SugarTab.java and tag that commit." >&2
        exit 1
    fi
    files+=("$file")
done < <(jq -r '.[].file' build/release.json)
(cd build/mods && sha256sum "${files[@]}" > SHA256SUMS.txt)
{
    printf 'Get the jar for your loader. It has everything for all versions listed here, so there is only one.\n\n| File | Minecraft |\n| --- | --- |\n'
    jq -r '.[] | "| \(.file) | \(.game_versions[0])\(if (.game_versions | length) > 1 then " to " + .game_versions[-1] else "" end)\(if .loader == "bukkit" then ", optional plugin for servers" else "" end) |"' build/release.json
    printf '\nThe exact versions and what was tested are in the [compatibility list](https://github.com/%s/blob/%s/docs/compatibility.md).\n' "${GITHUB_REPOSITORY:-castledking/SugarTab}" "$tag"
    if [[ -f release/$version.md ]]; then
        printf '\n## Changes\n\n'
        cat "release/$version.md"
    fi
} > build/notes.md
if [[ ${DRY_RUN:-} ]]; then
    cat build/notes.md build/mods/SHA256SUMS.txt
    exit
fi
gh release create "$tag" --draft --verify-tag --title "SugarTab $version" --notes-file build/notes.md "${files[@]/#/build/mods/}" build/mods/SHA256SUMS.txt
