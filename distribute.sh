#!/bin/bash
set -e

VERSION_NAME=$(grep -m1 'versionName' app/build.gradle.kts | sed -E 's/.*"([^"]+)".*/\1/')
RAW_APK_PATH="app/build/outputs/apk/release/app-release.apk"
APK_NAME="YT Auto v${VERSION_NAME}.apk"
APK_PATH="app/build/outputs/apk/release/${APK_NAME}"
LATEST_ALIAS_PATH="app/build/outputs/apk/release/YT-Auto-Latest.apk"

if [ ! -f "$RAW_APK_PATH" ]; then
    echo "Error: $RAW_APK_PATH not found. Run ./gradlew assembleRelease first."
    exit 1
fi

cp -f "$RAW_APK_PATH" "$APK_PATH"
cp -f "$RAW_APK_PATH" "$LATEST_ALIAS_PATH"

echo "================================================="
echo " YT Auto - Release Distribution Pipeline (v${VERSION_NAME})"
echo "================================================="

# 1. Publish or update GitHub Release (powers README 1-click download + in-app updater)
if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
    TAG="v${VERSION_NAME}"
    echo "Publishing GitHub Release ${TAG}..."
    if gh release view "$TAG" >/dev/null 2>&1; then
        gh release upload "$TAG" "$APK_PATH" "$LATEST_ALIAS_PATH" --clobber
    else
        gh release create "$TAG" "$APK_PATH" "$LATEST_ALIAS_PATH" \
            --title "YT Auto ${TAG}" \
            --generate-notes
    fi
    echo "✅ GitHub Release published: https://github.com/naman29nd/YouTube-Auto/releases/tag/${TAG}"
else
    echo "ℹ️ GitHub CLI (gh) not authenticated; skipping GitHub Release upload."
fi

# 2. Optional local Google Drive sync (set GDRIVE_DIR env var if desired)
if [ -n "${GDRIVE_DIR:-}" ] && [ -d "$GDRIVE_DIR" ]; then
    echo "Syncing to Google Drive ($GDRIVE_DIR)..."
    cp -f "$APK_PATH" "$GDRIVE_DIR/$APK_NAME"
    echo "✅ Synced to Google Drive as: $APK_NAME"
fi

echo "================================================="
