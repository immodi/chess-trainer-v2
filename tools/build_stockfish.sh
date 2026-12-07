#!/usr/bin/env bash
# Build the bundled Stockfish binaries for the emulator and ARM devices.
# Requires: NDK r27+, make, curl, and network access for the NNUE nets.
set -euo pipefail

SF_VERSION="${SF_VERSION:-sf_17.1}"
NDK_ROOT="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -z "${NDK_ROOT}" ]]; then
  echo "Set ANDROID_NDK_HOME to an installed NDK (r21+)." >&2
  exit 1
fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORK="${WORK:-/tmp/chess-trainer-stockfish}"
mkdir -p "$WORK"
cd "$WORK"

if [[ ! -d "Stockfish-${SF_VERSION}" ]]; then
  curl -sSL -o stockfish.tar.gz \
    "https://github.com/official-stockfish/Stockfish/archive/refs/tags/${SF_VERSION}.tar.gz"
  tar xzf stockfish.tar.gz
fi

TOOLCHAIN="$NDK_ROOT/toolchains/llvm/prebuilt/linux-x86_64/bin"
export PATH="$TOOLCHAIN:$PATH"
cd "Stockfish-${SF_VERSION}/src"
make -j"$(nproc)" net

make clean >/dev/null 2>&1 || true
make -j"$(nproc)" build ARCH=x86-64 COMP=ndk
mkdir -p "$ROOT/app/src/main/jniLibs/x86_64"
cp stockfish "$ROOT/app/src/main/jniLibs/x86_64/libstockfish.so"

make clean >/dev/null 2>&1 || true
make -j"$(nproc)" build ARCH=armv8 COMP=ndk
mkdir -p "$ROOT/app/src/main/jniLibs/arm64-v8a"
cp stockfish "$ROOT/app/src/main/jniLibs/arm64-v8a/libstockfish.so"

chmod 755 "$ROOT/app/src/main/jniLibs"/*/libstockfish.so
echo "Stockfish binaries installed in app/src/main/jniLibs"
