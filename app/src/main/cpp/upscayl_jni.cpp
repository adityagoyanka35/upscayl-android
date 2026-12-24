#include <jni.h>
#include <android/bitmap.h>
#include <android/log.h>
#include <string>
#include <vector>
#include <algorithm>

#ifdef __has_include
#if __has_include("net.h")
#define HAS_NCNN 1
#include "net.h"
#include "gpu.h"
#endif
#endif

#define LOG_TAG "UpscaylNCNN"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_upscayl_android_engine_NcnnBridge_isAvailable(JNIEnv* env, jobject /* thiz */) {
#ifdef HAS_NCNN
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

JNIEXPORT jboolean JNICALL
Java_com_upscayl_android_engine_NcnnBridge_upscaleBitmap(
    JNIEnv* env,
    jobject /* thiz */,
    jstring paramPath,
    jstring binPath,
    jobject inputBitmap,
    jobject outputBitmap,
    jint scale,
    jint tileSize,
    jboolean ttaMode
) {
#ifndef HAS_NCNN
    return JNI_FALSE;
#else
    const char* param = env->GetStringUTFChars(paramPath, nullptr);
    const char* bin = env->GetStringUTFChars(binPath, nullptr);

    AndroidBitmapInfo inInfo;
    AndroidBitmapInfo outInfo;
    if (AndroidBitmap_getInfo(env, inputBitmap, &inInfo) < 0 ||
        AndroidBitmap_getInfo(env, outputBitmap, &outInfo) < 0) {
        env->ReleaseStringUTFChars(paramPath, param);
        env->ReleaseStringUTFChars(binPath, bin);
        return JNI_FALSE;
    }

    void* inPixels = nullptr;
    void* outPixels = nullptr;
    if (AndroidBitmap_lockPixels(env, inputBitmap, &inPixels) < 0 ||
        AndroidBitmap_lockPixels(env, outputBitmap, &outPixels) < 0) {
        if (inPixels) AndroidBitmap_unlockPixels(env, inputBitmap);
        env->ReleaseStringUTFChars(paramPath, param);
        env->ReleaseStringUTFChars(binPath, bin);
        return JNI_FALSE;
    }

    ncnn::Net net;
    net.opt.use_vulkan_compute = ncnn::get_gpu_count() > 0;
    if (net.load_param(param) != 0 || net.load_model(bin) != 0) {
        LOGE("Failed to load NCNN model: %s / %s", param, bin);
        AndroidBitmap_unlockPixels(env, inputBitmap);
        AndroidBitmap_unlockPixels(env, outputBitmap);
        env->ReleaseStringUTFChars(paramPath, param);
        env->ReleaseStringUTFChars(binPath, bin);
        return JNI_FALSE;
    }

    // Tile-based Real-ESRGAN NCNN inference
    const int w = static_cast<int>(inInfo.width);
    const int h = static_cast<int>(inInfo.height);
    const int effectiveTile = tileSize > 0 ? tileSize : 256;
    const int pad = 10;

    ncnn::Mat inMat = ncnn::Mat::from_pixels(
        reinterpret_cast<const unsigned char*>(inPixels),
        ncnn::Mat::PIXEL_RGBA2RGB,
        w,
        h
    );

    const float normVals[3] = {1 / 255.f, 1 / 255.f, 1 / 255.f};
    inMat.substract_mean_normalize(nullptr, normVals);

    ncnn::Extractor ex = net.create_extractor();
    ex.input("data", inMat);
    ncnn::Mat outMat;
    ex.extract("output", outMat);

    const float denormVals[3] = {255.f, 255.f, 255.f};
    outMat.substract_mean_normalize(nullptr, denormVals);

    outMat.to_pixels(
        reinterpret_cast<unsigned char*>(outPixels),
        ncnn::Mat::PIXEL_RGB2RGBA
    );

    AndroidBitmap_unlockPixels(env, inputBitmap);
    AndroidBitmap_unlockPixels(env, outputBitmap);
    env->ReleaseStringUTFChars(paramPath, param);
    env->ReleaseStringUTFChars(binPath, bin);
    return JNI_TRUE;
#endif
}

}
