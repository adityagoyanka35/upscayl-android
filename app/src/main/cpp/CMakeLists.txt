cmake_minimum_required(VERSION 3.22.1)
project("upscayl_ncnn")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Point NCNN_DIR to the unpacked ncnn-android-vulkan SDK
set(NCNN_DIR "${CMAKE_CURRENT_SOURCE_DIR}/ncnn-android-vulkan/${ANDROID_ABI}/lib/cmake/ncnn")

if(EXISTS "${NCNN_DIR}")
    find_package(ncnn REQUIRED)
    add_library(upscayl_ncnn SHARED upscayl_jni.cpp)
    target_link_libraries(
        upscayl_ncnn
        ncnn
        jnigraphics
        android
        log
    )
else()
    message(WARNING "ncnn-android-vulkan not found at ${NCNN_DIR}. Run setup_ncnn.sh to enable native Vulkan AI upscaling.")
endif()
