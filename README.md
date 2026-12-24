# Upscayl Android

An Android (Kotlin + Jetpack Compose + Material 3) image upscaling app built around [Upscayl](https://github.com/upscayl/upscayl)'s models, workflows, and NCNN Vulkan architecture.

## Features

- **Single Image Upscaling & Before/After Slider**: Pick an image via Android Photo Picker, upscale it, and inspect the result with an interactive draggable split-screen comparison slider. Save directly to `Pictures/Upscayl` or share.
- **Batch Image Upscaling**: Queue up to 50 images, monitor per-item progress and output dimensions, cancel anytime, and auto-save all results to `Pictures/Upscayl`.
- **Model & Scale Factor Selection**:
  - Bundled models in `app/src/main/assets/models/`: `upscayl-lite-4x`, `realesr-animevideov3-x2`, `realesr-animevideov3-x3`, `realesr-animevideov3-x4`.
  - Full Upscayl model catalog (`upscayl-standard-4x`, `high-fidelity-4x`, `remacri-4x`, `ultramix-balanced-4x`, `ultrasharp-4x`, `digital-art-4x`).
  - `2x`, `3x`, `4x` scale factors + **Double Upscayl** (2-pass upscaling).
- **Custom Output Format & Quality Settings**:
  - Output formats: `PNG` (lossless), `JPG`, `WEBP`.
  - Compression quality slider (`10%–100%`), custom output width override, NCNN tile size (`Auto`, `64`, `128`, `256`, `512`), and **TTA Mode**.
- **Hybrid Engine**:
  - Native NCNN Vulkan JNI bridge (`app/src/main/cpp/upscayl_jni.cpp`) for GPU-accelerated Real-ESRGAN inference when `ncnn-android-vulkan` is enabled.
  - On-device progressive bicubic + edge-aware unsharp-mask fallback so the app runs out of the box without native setup.

## Building

1. Open `/home/antigravity/upscayl-android` in **Android Studio** (or run `gradle assembleDebug` with Maven/Google repository access).
2. *(Optional)* To enable native Vulkan AI inference with NCNN:
   ```bash
   chmod +x setup_ncnn.sh && ./setup_ncnn.sh
   ```
   Then uncomment the `externalNativeBuild` block in `app/build.gradle.kts`.
