#!/bin/bash
# Builds Nuance.app from the Swift package.
#   scripts/build-app.sh            release build in .build/Nuance.app
#   scripts/build-app.sh debug      debug build in .build/NuanceDev.app, with its own bundle id
set -euo pipefail
cd "$(dirname "$0")/.."

config="${1:-release}"
swift build -c "$config"
binary="$(swift build -c "$config" --show-bin-path)/NuanceApp"

app=".build/Nuance.app"
[ "$config" = debug ] && app=".build/NuanceDev.app"
rm -rf "$app"
mkdir -p "$app/Contents/MacOS" "$app/Contents/Resources"
cp scripts/Info.plist "$app/Contents/Info.plist"
cp Assets/AppIcon.icns "$app/Contents/Resources/AppIcon.icns"

# SwiftPM in Xcode 27 writes the deployment target (15.0) as the SDK version of the binary.
# macOS then treats the app as built for macOS 15 and turns Liquid Glass off.
# So write the real SDK version. With an older Xcode this changes nothing.
xcrun vtool -set-build-version macos 15.0 "$(xcrun --sdk macosx --show-sdk-version)" -replace \
  -output "$app/Contents/MacOS/NuanceApp" "$binary" 2>/dev/null

if [ "$config" = debug ]; then
  plutil -replace CFBundleIdentifier -string com.nuance.app.dev "$app/Contents/Info.plist"
  plutil -replace CFBundleName -string NuanceDev "$app/Contents/Info.plist"
  plutil -replace CFBundleDisplayName -string NuanceDev "$app/Contents/Info.plist"
fi

codesign --force --sign - "$app"
echo "Built macos/$app"
