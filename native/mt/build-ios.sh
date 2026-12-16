#!/bin/bash
set -euo pipefail
# Xcode build phase. Keep downloads and intermediates in DerivedData.
export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
src="$(cd "$(dirname "$0")" && pwd)"
out="$TARGET_BUILD_DIR/liblexora_mt.a"
archives=()
for arch in $ARCHS; do
  build="$PROJECT_TEMP_DIR/argos-$PLATFORM_NAME-$arch"
  cmake -S "$src" -B "$build" -DCMAKE_BUILD_TYPE=Release -DCMAKE_SYSTEM_NAME=iOS \
    -DCMAKE_OSX_SYSROOT="$PLATFORM_NAME" -DCMAKE_OSX_ARCHITECTURES="$arch" \
    -DCMAKE_OSX_DEPLOYMENT_TARGET=16.0 -DCMAKE_POLICY_VERSION_MINIMUM=3.5
  cmake --build "$build" --target lexora_mt --parallel 3
  find "$build" -type f -name '*.a' ! -path '*/CMakeFiles/*' ! -path '*-src/*' > "$build/archives.txt"
  xcrun libtool -static -o "$build/combined.lib" -filelist "$build/archives.txt"
  archives+=("$build/combined.lib")
done
xcrun lipo -create "${archives[@]}" -output "$out"
