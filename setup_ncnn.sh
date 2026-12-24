#!/usr/bin/env bash
set -euo pipefail

NCNN_VERSION="20241226"
DEST_DIR="$(cd "$(dirname "$0")/app/src/main/cpp" && pwd)"
ZIP_NAME="ncnn-${NCNN_VERSION}-android-vulkan.zip"
URL="https://github.com/Tencent/ncnn/releases/download/${NCNN_VERSION}/${ZIP_NAME}"

echo "Downloading ${URL}..."
curl -fL "${URL}" -o "/tmp/${ZIP_NAME}"
unzip -q -o "/tmp/${ZIP_NAME}" -d "${DEST_DIR}"
mv "${DEST_DIR}/ncnn-${NCNN_VERSION}-android-vulkan" "${DEST_DIR}/ncnn-android-vulkan"
rm -f "/tmp/${ZIP_NAME}"

echo "Done! Uncomment the externalNativeBuild block in app/build.gradle.kts to compile with NCNN Vulkan."
