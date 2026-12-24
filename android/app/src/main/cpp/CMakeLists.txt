# Builds llama.cpp and our small bridge into one library, libsafety_llama.so.
cmake_minimum_required(VERSION 3.22.1)
project(safety_llama LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(LLAMA_DIR "${CMAKE_CURRENT_LIST_DIR}/../../../../llama.cpp" CACHE PATH "llama.cpp checkout")
if(NOT EXISTS "${LLAMA_DIR}/include/llama.h")
    message(FATAL_ERROR "llama.cpp not found at ${LLAMA_DIR}. Run: git submodule update --init --depth 1 android/llama.cpp.")
endif()

# Only the core libraries and standalone libmtmd for optional on-device screenshot vision.
set(BUILD_SHARED_LIBS    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON   OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_APP      OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER   OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_MTMD     ON  CACHE BOOL "" FORCE)
set(LLAMA_SUBPROCESS     OFF CACHE BOOL "" FORCE)
set(MTMD_VIDEO           OFF CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL        OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE          OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP          OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE       OFF CACHE BOOL "" FORCE)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    # Dot-product instructions make 4-bit models several times faster. Phones from about 2019 on have
    # them. LlamaCppClassifier checks for them and falls back to the rules on older phones.
    set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod+fp16" CACHE STRING "" FORCE)
endif()

add_subdirectory("${LLAMA_DIR}" llama EXCLUDE_FROM_ALL)

add_library(safety_llama SHARED safety_llama.cpp vision_llama.cpp)
target_link_libraries(safety_llama PRIVATE llama mtmd)
if(ANDROID)
    target_link_libraries(safety_llama PRIVATE log)
endif()
