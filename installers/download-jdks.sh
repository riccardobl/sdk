#!/bin/bash
# Resolve the target in Adoptium metadata and check the archive before reuse.
set -euo pipefail
cd "$(dirname "$0")"

case "${1:-}/${2:-}" in
    Windows/X64) platform=windows; os=windows; arch=x64; extension=zip ;;
    Linux/X64) platform=linux; os=linux; arch=x64; extension=tar.gz ;;
    Linux/ARM64) platform=linux; os=linux; arch=aarch64; extension=tar.gz ;;
    macOS/X64) platform=macos; os=mac; arch=x64; extension=tar.gz ;;
    macOS/ARM64) platform=macos; os=mac; arch=aarch64; extension=tar.gz ;;
    *) echo "Unsupported installer target $*" >&2; exit 1 ;;
esac
target="$platform-$arch/jdk-${arch}_$platform.$extension"
stage=$(mktemp -d "$platform-$arch/download.XXXXXXXX")
trap 'rm -r -- "$stage"' EXIT
api="https://api.adoptium.net/v3/assets/latest/25/hotspot"
curl -fsSL --retry 3 "$api?os=$os&architecture=$arch&image_type=jdk&vendor=eclipse" -o "$stage/metadata.json"
python=python3
if [[ $platform == windows ]]; then python=python; fi
"$python" - "$stage/metadata.json" "$target" <<'PY'
import hashlib
import json
from pathlib import Path
import subprocess
import sys

metadata, target = map(Path, sys.argv[1:])
package = json.loads(metadata.read_text(encoding="utf-8"))[0]["binary"]["package"]

def verified(path):
    if not path.is_file():
        return False
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest() == package["checksum"]

if not verified(target):
    archive = metadata.parent / "jdk"
    subprocess.run(["curl", "-fsSL", "--retry", "3", "-o", str(archive), package["link"]], check=True)
    if not verified(archive):
        sys.exit("JDK checksum mismatch for " + package["name"])
    archive.replace(target)
print("Verified", package["name"])
PY
