#!/usr/bin/env bash
#
# Builds libVozNode.so, the native library behind the Voz ASR model, from the unmodified Desert Ant SDK.
# The SDK has no prebuilt version for Linux, so we compile it in a Swift container (requires Docker).
#
# Usage: scripts/build-voz.sh [destination directory]
#
# The default destination is where the application looks for the library. Use SOS_VOZ_LIBRARY to load it from
# somewhere else. The result needs glibc 2.35 or later, and libcurl.so.4 at run time.
#
# Desert Ant has no instructions for this build. We adapted it from these files of the SDK:
#
# - Build steps and flags:
#   https://github.com/Desert-Ant-Labs/desert-ant-core/blob/cb998d68bc34e3449d5fa2f10bfe367c471ef2f0/mise-tasks/build/node-native#L114-L173
# - Building in a container:
#   https://github.com/Desert-Ant-Labs/desert-ant-core/blob/cb998d68bc34e3449d5fa2f10bfe367c471ef2f0/mise-tasks/build/node-native-linux
# - Kernels download (we call this function):
#   https://github.com/Desert-Ant-Labs/desert-ant-core/blob/cb998d68bc34e3449d5fa2f10bfe367c471ef2f0/Tools/dal.sh#L585-L655
# - The VozNode library:
#   https://github.com/Desert-Ant-Labs/desert-ant-core/blob/cb998d68bc34e3449d5fa2f10bfe367c471ef2f0/Package.swift#L901
#
# Differences from the original: it skips Voz, builds in an Amazon Linux 2 image to support an older glibc, sets an
# rpath, and checks the glibc, libstdc++, and libcurl requirements of the result.
#
# To upgrade the SDK, see what changed in those files, then update the versions below, the links above, and the model
# revision in VozAsrModels.kt:
#   https://github.com/Desert-Ant-Labs/desert-ant-core/compare/v7.1.1...main

set -euo pipefail

SDK_URL="https://github.com/Desert-Ant-Labs/desert-ant-core.git"
SDK_TAG="v7.1.1" # Expects model revision v0.7.0 (see VozAsrModels.kt)
SDK_COMMIT="cb998d68bc34e3449d5fa2f10bfe367c471ef2f0"
SWIFT_IMAGE="swift:6.2-jammy"

case "$(uname -m)" in
    x86_64) TARGET="linux-x86_64" ;;
    aarch64) TARGET="linux-arm64" ;;
    *) echo "Unsupported architecture: $(uname -m)" >&2; exit 1 ;;
esac

DESTINATION="${1:-${XDG_DATA_HOME:-$HOME/.local/share}/speedofsound/lib}"
WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

echo "Fetching the Desert Ant SDK $SDK_TAG..."
git -c advice.detachedHead=false clone --quiet --depth 1 --branch "$SDK_TAG" "$SDK_URL" "$WORK_DIR/sdk"
cd "$WORK_DIR/sdk"
if [ "$(git rev-parse HEAD)" != "$SDK_COMMIT" ]; then
    echo "Tag $SDK_TAG does not point to the expected commit $SDK_COMMIT" >&2
    exit 1
fi

# The SDK's own helper downloads the prebuilt kernels and verifies their checksum
echo "Fetching the kernels..."
MISE_PROJECT_ROOT="$PWD" bash -c "source Tools/dal.sh && dal_vendor_antkernels $TARGET"

# Adapted from the SDK's mise-tasks/build/node-native (see the top of this file). The Swift runtime is linked
# statically, and libcurl is opened at run time through the SDK's shim.
cat > "$WORK_DIR/build.sh" <<'BUILD'
set -euo pipefail
stub=$(mktemp -d)
for soname in libxml2.so.2 libz.so.1; do
    src=$(/sbin/ldconfig -p | awk -v n="$soname" '$1 == n { print $NF; exit }')
    ln -s "$src" "$stub/${soname%%.so*}.so"
done
echo "/* libcurl is opened at run time */" > "$stub/libcurl.so"
clang -c -fPIC -O2 -o "$stub/dal_curl_compat.o" Tools/curlcompat/dal_curl_compat.c
swift build --scratch-path .build-voz -c release --product VozNode --disable-default-traits \
    -Xswiftc -static-stdlib -Xlinker "-L$stub" -Xlinker -z -Xlinker nodelete -Xlinker "$stub/dal_curl_compat.o"
strip --strip-unneeded -o libVozNode.so .build-voz/release/libVozNode.so
BUILD

echo "Building the library, this takes a few minutes..."
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD:/sdk" -v "$WORK_DIR/build.sh:/build.sh:ro" -w /sdk \
    "$SWIFT_IMAGE" bash /build.sh

mkdir -p "$DESTINATION"
install -m 755 libVozNode.so "$DESTINATION/libVozNode.so"
echo "Installed $DESTINATION/libVozNode.so"
