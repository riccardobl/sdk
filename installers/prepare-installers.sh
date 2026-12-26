#!/bin/bash
# Prepare NBPackage in a private directory before publishing it to the build.
set -euo pipefail
cd "$(dirname "$0")"

version=1.0
sha512=585bd2dadb28c4d3e4bfe97f41e058975bd9a95d960bb620fa5b3b907e3c6d40fc63024a5a592739d9e8a510c90dd8a5ec24a170f5153f0a21bf6086596ed5a4
url="https://archive.apache.org/dist/netbeans/netbeans-nbpackage/$version/nbpackage-$version-bin.zip"
archive=downloads/nbpackage.zip
mkdir -p downloads
stage=$(mktemp -d downloads/nbpackage.XXXXXXXX)
trap 'rm -r -- "$stage"' EXIT

verify_archive() {
    if command -v sha512sum >/dev/null; then
        printf '%s  %s\n' "$sha512" "$1" | sha512sum -c -
    else
        printf '%s  %s\n' "$sha512" "$1" | shasum -a 512 -c -
    fi
}

if [[ ! -f $archive ]] || ! verify_archive "$archive"; then
    curl -fsSL --retry 3 "$url" -o "$stage/archive.zip"
    verify_archive "$stage/archive.zip"
    mv "$stage/archive.zip" "$archive"
fi

unzip -q "$archive" -d "$stage"
test -f "$stage/nbpackage-$version/mods/nbpackage-$version.jar"
if [[ -e nbpackage ]]; then
    if [[ ! -f nbpackage/mods/nbpackage-$version.jar || -L nbpackage ]]; then
        echo "Move the existing installers/nbpackage directory aside before preparing NBPackage." >&2
        exit 1
    fi
    mv nbpackage "$stage/previous"
fi
mv "$stage/nbpackage-$version" nbpackage
