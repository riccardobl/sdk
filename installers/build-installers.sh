#!/bin/bash
# Build the native installer from a previously assembled SDK ZIP.
set -euo pipefail
cd "$(dirname "$0")"

version=${1#v}
if [[ ! $version =~ ^[0-9][0-9A-Za-z.+_-]*$ ]]; then
    echo "Expected a numeric release tag, optionally prefixed with v." >&2
    exit 1
fi
case "${3:-}" in
    X64) arch=x64; fx_suffix=; native_suffix= ;;
    ARM64) arch=aarch64; fx_suffix=-aarch64; native_suffix=-arm64 ;;
    *) echo "Unsupported installer architecture ${3:-}" >&2; exit 1 ;;
esac
case "${2:-}" in
    Linux) platform=linux; fx=linux; config=jmonkeyengine-$arch-deb.properties ;;
    macOS) platform=macos; fx=mac; config=jmonkeyengine-macos-$arch.properties ;;
    Windows) platform=windows; fx=win; config=jmonkeyengine-windows-$arch.properties ;;
    *) echo "Unsupported installer platform ${2:-}" >&2; exit 1 ;;
esac
target="$platform-$arch"
config="$target/$config"
bundle=../dist/jmonkeyplatform.zip
if [[ ! -f $config || ! -f $bundle || ! -d nbpackage/mods ]]; then
    echo "Check $config, $bundle and the NBPackage installation." >&2
    exit 1
fi

# A host-only Gradle build can otherwise produce a working IDE with a broken wizard.
entries=$(jar tf "$bundle" | tr -d '\r')
require_entry() {
    if ! grep -Eq "$1" <<< "$entries"; then
        echo "Missing $2 in $bundle for $target. Rebuild with -PportableInitializer." >&2
        exit 1
    fi
}
fx+=$fx_suffix
require_entry '/initializer/bridge[.]jar$' 'Initializer bridge'
for module in base controls graphics media swing web; do
    require_entry "/initializer/$fx/javafx-$module-[^/]+-$fx[.]jar$" "JavaFX $module"
done
require_entry '/modules/ext/jme3-lwjgl3-[^/]+[.]jar$' 'jME LWJGL 3 backend'
for module in lwjgl lwjgl-opengl lwjgl-openal; do
    require_entry "/modules/ext/$module-[0-9][^/]*-natives-$platform$native_suffix[.]jar$" "$module native library"
done

mkdir -p ../dist/installers
args=(--input "$bundle" --config "$config" --output ../dist/installers -v "-Ppackage.version=$version")
if [[ $platform == windows ]]; then
    if [[ -n ${4:-} ]]; then
        mkdir -p downloads
        inno=downloads/innosetup-6.7.3.exe
        curl -fsSL --retry 3 -o "$inno" https://github.com/jrsoftware/issrc/releases/download/is-6_7_3/innosetup-6.7.3.exe
        echo "9c73c3bae7ed48d44112a0f48e66742c00090bdb5bef71d9d3c056c66e97b732  $inno" | sha256sum -c -
        MSYS2_ARG_CONV_EXCL='*' "$inno" /PORTABLE=1 /VERYSILENT /NORESTART "/DIR=$(cygpath -aw downloads/inno)"
        compiler=downloads/inno/ISCC.exe
    else
        compiler=$(command -v ISCC.exe) || { echo "Add ISCC.exe to PATH." >&2; exit 1; }
    fi
    # Keep paths with spaces in a single argument and never edit versioned properties.
    args+=("-Ppackage.innosetup.tool=$(cygpath -am "$compiler")")
fi
java --module-path nbpackage/mods -m org.apache.netbeans.nbpackage/org.apache.netbeans.nbpackage.Main "${args[@]}"
