# JNI layer over the prebuilt PDFium (decision 0012). PDFIUM_ROOT is set by pdf/build.gradle.kts and holds one
# extracted pdfium-binaries archive per ABI.
cmake_minimum_required(VERSION 3.22)
project(bnpdf CXX)

set(PDFIUM_ABI_DIR "${PDFIUM_ROOT}/${ANDROID_ABI}")
if(NOT EXISTS "${PDFIUM_ABI_DIR}/lib/libpdfium.so")
    message(FATAL_ERROR "PDFium for ${ANDROID_ABI} not found in ${PDFIUM_ABI_DIR}; run ./gradlew :pdf:extractPdfium")
endif()

add_library(pdfium SHARED IMPORTED)
set_target_properties(pdfium PROPERTIES
    IMPORTED_LOCATION "${PDFIUM_ABI_DIR}/lib/libpdfium.so"
    INTERFACE_INCLUDE_DIRECTORIES "${PDFIUM_ABI_DIR}/include")

add_library(bnpdf SHARED pdfium_jni.cpp)
target_compile_features(bnpdf PRIVATE cxx_std_17)
target_compile_options(bnpdf PRIVATE -Wall -Wextra -Werror -fvisibility=hidden)
# 16 KB pages (required for new Play apps on Android 15+ devices).
target_link_options(bnpdf PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(bnpdf PRIVATE pdfium jnigraphics log)
