# =============================================================================
#  CMakeLists.txt — Android app module build for liblexicon-engine.so
#
#  Compiles the shared C++ engine (from ../../../../../cpp/src) together with
#  the JNI bridge (lexicon_jni.cpp in this directory) into a single shared
#  library that the Kotlin side loads via System.loadLibrary("lexicon-engine").
#
#  Path note: this file lives at
#    <repo>/native/android/app/src/main/cpp/CMakeLists.txt
#  so going up 5 levels reaches <repo>/native/, which contains cpp/src and
#  cpp/include. (The task brief said 4 levels — that resolves to
#  native/android/cpp/, which does not exist; 5 is correct.)
# =============================================================================
cmake_minimum_required(VERSION 3.22.1)

project(lexicon-engine LANGUAGES C CXX VERSION 1.0.0)

# -----------------------------------------------------------------------------
# 1. C++17
# -----------------------------------------------------------------------------
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# -----------------------------------------------------------------------------
# 2. Locate the shared engine sources.
#    5 levels up from this file → <repo>/native/
# -----------------------------------------------------------------------------
set(LEXICON_ENGINE_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../cpp")
set(LEXICON_SRC_DIR    "${LEXICON_ENGINE_ROOT}/src")
set(LEXICON_INCLUDE_DIR "${LEXICON_ENGINE_ROOT}/include")

if(NOT EXISTS "${LEXICON_SRC_DIR}/engine.cpp")
    message(FATAL_ERROR
        "Lexicon engine sources not found at ${LEXICON_SRC_DIR}. "
        "Expected <repo>/native/cpp/src/engine.cpp. Check the relative path "
        "in this CMakeLists.txt.")
endif()

# Engine source manifest (must match the standalone native/cpp/CMakeLists.txt).
set(LEXICON_ENGINE_SOURCES
    "${LEXICON_SRC_DIR}/engine.cpp"
    "${LEXICON_SRC_DIR}/c_api.cpp"
    "${LEXICON_SRC_DIR}/hash_table.cpp"
    "${LEXICON_SRC_DIR}/unicode.cpp"
    "${LEXICON_ENGINE_ROOT}/third_party/utf8proc/utf8proc.c"
    "${LEXICON_SRC_DIR}/dawg.cpp"
    "${LEXICON_SRC_DIR}/levenshtein.cpp"
    "${LEXICON_SRC_DIR}/performance.cpp"
)

# -----------------------------------------------------------------------------
# 3. JNI bridge
# -----------------------------------------------------------------------------
set(LEXICON_JNI_SOURCE "${CMAKE_CURRENT_SOURCE_DIR}/lexicon_jni.cpp")

if(NOT EXISTS "${LEXICON_JNI_SOURCE}")
    message(FATAL_ERROR "JNI bridge not found: ${LEXICON_JNI_SOURCE}")
endif()

# -----------------------------------------------------------------------------
# 4. Shared library target — liblexicon-engine.so
# -----------------------------------------------------------------------------
add_library(lexicon-engine SHARED
    ${LEXICON_ENGINE_SOURCES}
    ${LEXICON_JNI_SOURCE}
)

target_compile_definitions(lexicon-engine PRIVATE UTF8PROC_STATIC)
target_include_directories(lexicon-engine PUBLIC
    ${LEXICON_INCLUDE_DIR}
)

# hash_table.cpp ships a passthrough normalize_nfc that is shadowed by the
# real symbol in unicode.cpp. Suppress it the same way the standalone build
# does (see native/cpp/cmake/Engine.cmake).
set_source_files_properties(
    "${LEXICON_SRC_DIR}/hash_table.cpp"
    PROPERTIES COMPILE_DEFINITIONS LEXICON_UNICODE_EXTERNAL
)

# -----------------------------------------------------------------------------
# 5. Bundled SQLite from a pinned upstream archive, never private Android
# system SQLite symbols and never a no-op stub. Build-time download only.
# Cache the checked archive for offline rebuilds.
# -----------------------------------------------------------------------------
set(SQLITE_VERSION 3530400)
set(SQLITE_SHA3 628a44cfe82c66aed1ccbbe85a562d2e33ebe64b3288981ed76285612227934e)
set(LEXICON_SQLITE_CACHE "${CMAKE_CURRENT_BINARY_DIR}/sqlite-cache" CACHE PATH "Directory for verified SQLite archive")
file(MAKE_DIRECTORY "${LEXICON_SQLITE_CACHE}")
set(SQLITE_ARCHIVE "${LEXICON_SQLITE_CACHE}/sqlite-amalgamation-${SQLITE_VERSION}.zip")
if(NOT EXISTS "${SQLITE_ARCHIVE}")
    file(DOWNLOAD "https://sqlite.org/2026/sqlite-amalgamation-${SQLITE_VERSION}.zip"
         "${SQLITE_ARCHIVE}" EXPECTED_HASH SHA3_256=${SQLITE_SHA3} TLS_VERIFY ON TIMEOUT 180)
endif()
file(SHA3_256 "${SQLITE_ARCHIVE}" actual_hash)
if(NOT actual_hash STREQUAL SQLITE_SHA3)
    message(FATAL_ERROR "SQLite archive checksum mismatch")
endif()
file(ARCHIVE_EXTRACT INPUT "${SQLITE_ARCHIVE}" DESTINATION "${CMAKE_CURRENT_BINARY_DIR}")
set(SQLITE_DIR "${CMAKE_CURRENT_BINARY_DIR}/sqlite-amalgamation-${SQLITE_VERSION}")
target_sources(lexicon-engine PRIVATE "${SQLITE_DIR}/sqlite3.c")
target_include_directories(lexicon-engine PRIVATE "${SQLITE_DIR}")
target_compile_definitions(lexicon-engine PRIVATE SQLITE_ENABLE_FTS4 SQLITE_ENABLE_FTS5 SQLITE_OMIT_LOAD_EXTENSION SQLITE_THREADSAFE=1)
find_library(ANDROID_DL dl)
find_library(ANDROID_M m)
target_link_libraries(lexicon-engine PRIVATE ${ANDROID_DL} ${ANDROID_M})

# -----------------------------------------------------------------------------
# 6. Android runtime deps + hardening flags.
#    - log: __android_log_print used by NDK (and any logging we add later).
#    - visibility hidden: only JNI exports (Java_com_lexicon_engine_*) are
#      left visible thanks to the JNI ABI's extern "C" + default visibility.
# -----------------------------------------------------------------------------
find_library(LOG_LIB log)
target_link_libraries(lexicon-engine PUBLIC ${LOG_LIB})

target_compile_options(lexicon-engine PRIVATE
    -O2
    -Wall -Wextra
    -Wno-unused-parameter
    -fPIC
    -fvisibility=hidden
    -fvisibility-inlines-hidden
    -fexceptions
    -ffunction-sections
    -fdata-sections
)

target_link_options(lexicon-engine PRIVATE
    -Wl,--gc-sections
    -Wl,--exclude-libs,ALL
    -Wl,-z,defs
    -Wl,-z,noexecstack
    -Wl,-z,relro
    -Wl,-z,now
)

# Output name → lib<OUTPUT_NAME>.so → liblexicon-engine.so
set_target_properties(lexicon-engine PROPERTIES
    OUTPUT_NAME "lexicon-engine"
    SUFFIX ".so"
)

add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/../../../../../mt" "${CMAKE_CURRENT_BINARY_DIR}/mt")
