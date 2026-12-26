cmake_minimum_required(VERSION 3.22)
project(storm_grafx_core LANGUAGES C CXX)

# Portable sccache auto-detection for fast incremental rebuilds
if(NOT CMAKE_C_COMPILER_LAUNCHER)
    find_program(STORM_SCCACHE_EXE sccache)
    if(STORM_SCCACHE_EXE)
        set(CMAKE_C_COMPILER_LAUNCHER "${STORM_SCCACHE_EXE}")
        set(CMAKE_CXX_COMPILER_LAUNCHER "${STORM_SCCACHE_EXE}")
    endif()
endif()


set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

if(MSVC)
    add_compile_options(/MP2 /wd4244 /wd4267 /wd4146 /wd4996 /wd4018 /wd4200 /wd4305 /wd4819 $<$<NOT:$<CONFIG:Debug>>:/O2> $<$<NOT:$<CONFIG:Debug>>:/Oi> $<$<NOT:$<CONFIG:Debug>>:/Ot> $<$<NOT:$<CONFIG:Debug>>:/Gy>)
    add_link_options($<$<NOT:$<CONFIG:Debug>>:/OPT:REF> $<$<NOT:$<CONFIG:Debug>>:/OPT:ICF>)
    add_compile_definitions(_CRT_SECURE_NO_WARNINGS NOMINMAX WIN32_LEAN_AND_MEAN)
else()
    add_compile_options(-Wno-unused-parameter -Wno-sign-compare $<$<NOT:$<CONFIG:Debug>>:-O3> $<$<NOT:$<CONFIG:Debug>>:-fomit-frame-pointer>)
endif()

set(STORM_COMPAT_HEADER "${CMAKE_CURRENT_SOURCE_DIR}/src/bridges/storm_msvc_compat.h")

# ------------------------------------------------------------------------------
# 1. Common STORM utility library (BIOS + STORM Compiler)
# ------------------------------------------------------------------------------
add_library(storm_common STATIC
    src/storm_bios.cpp
    src/storm_compiler.cpp
)
target_include_directories(storm_common PUBLIC
    "${CMAKE_CURRENT_SOURCE_DIR}/include"
    "${CMAKE_CURRENT_SOURCE_DIR}/src"
)

# ------------------------------------------------------------------------------
# 2. rcheevos static library
# ------------------------------------------------------------------------------
file(GLOB_RECURSE RCHEEVOS_SRC
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/api/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/hash/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/runtime/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src/util/*.c"
)
add_library(rcheevos STATIC ${RCHEEVOS_SRC})
target_include_directories(rcheevos
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
    PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/src"
)
target_compile_definitions(rcheevos PRIVATE RC_HASH_NO_ENCRYPTED)

# ------------------------------------------------------------------------------
# 3. Geargrafx static library (TG-16 / TG-CD / SuperGrafx / TurboExpress)
# ------------------------------------------------------------------------------
set(GG_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/geargrafx")
set(GG_SRC_DIR "${GG_DIR}/src")
set(GG_DEPS_DIR "${GG_DIR}/platforms/shared/dependencies")

file(GLOB GG_CXX_SRC "${GG_SRC_DIR}/*.cpp")
list(FILTER GG_CXX_SRC EXCLUDE REGEX ".*(cdrom_drive_linux|cdrom_drive_macos|cdrom_drive_win32|media_file_libretro)\\.cpp$")

set(GG_DEP_SRC
    "${GG_DEPS_DIR}/miniz/miniz.c"
    "${GG_DEPS_DIR}/minivorbis/minivorbis.c"
    "${GG_DEPS_DIR}/qon/qon.cpp"
    "${GG_DEPS_DIR}/libchdr/src/libchdr_bitstream.c"
    "${GG_DEPS_DIR}/libchdr/src/libchdr_cdrom.c"
    "${GG_DEPS_DIR}/libchdr/src/libchdr_chd.c"
    "${GG_DEPS_DIR}/libchdr/src/libchdr_flac.c"
    "${GG_DEPS_DIR}/libchdr/src/libchdr_huffman.c"
    "${GG_DEPS_DIR}/lzma/src/LzFind.c"
    "${GG_DEPS_DIR}/lzma/src/LzmaEnc.c"
    "${GG_DEPS_DIR}/lzma/src/LzmaDec.c"
    "${GG_DEPS_DIR}/lzma/src/CpuArch.c"
    "${GG_DEPS_DIR}/lzma/src/Alloc.c"
    "${GG_DEPS_DIR}/lzma/src/Bra86.c"
    "${GG_DEPS_DIR}/lzma/src/BraIA64.c"
    "${GG_DEPS_DIR}/lzma/src/Delta.c"
    "${GG_DEPS_DIR}/lzma/src/Lzma86Dec.c"
    "${GG_DEPS_DIR}/zstd/zstddeclib.c"
)

add_library(geargrafx_core STATIC ${GG_CXX_SRC} ${GG_DEP_SRC})
target_include_directories(geargrafx_core PUBLIC
    "${GG_SRC_DIR}"
    "${GG_DEPS_DIR}"
    "${GG_DEPS_DIR}/json"
    "${GG_DEPS_DIR}/miniz"
    "${GG_DEPS_DIR}/minivorbis"
    "${GG_DEPS_DIR}/qon"
    "${GG_DEPS_DIR}/libchdr/include"
    "${GG_DEPS_DIR}/lzma/include"
    "${GG_DEPS_DIR}/zstd"
    "${GG_DEPS_DIR}/zstd/lib"
)
target_compile_definitions(geargrafx_core PUBLIC
    GG_DISABLE_DISASSEMBLER
    Z7_ST
    _7ZIP_ST
)
if(NOT MSVC)
    target_compile_definitions(geargrafx_core PRIVATE LSB_FIRST=1)
    target_compile_options(geargrafx_core PRIVATE -fsigned-char)
    set_source_files_properties(${GG_DEP_SRC} PROPERTIES COMPILE_OPTIONS "-Wno-unused-function")
endif()

# ------------------------------------------------------------------------------
# 4. PC6001VX headless static library (NEC PC-6001 / PC-6601)
# ------------------------------------------------------------------------------
set(P6_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/pc6001vx/src")
file(GLOB P6_TOP_SRC "${P6_DIR}/*.cpp")
file(GLOB P6_DEV_SRC "${P6_DIR}/device/*.cpp")
file(GLOB P6_FMG_SRC "${P6_DIR}/device/fmgen/*.cpp")
set(P6_ALL_SRC ${P6_TOP_SRC} ${P6_DEV_SRC} ${P6_FMG_SRC})
list(FILTER P6_ALL_SRC EXCLUDE REGEX ".*(movie_ffmpeg4|z80-dbg|fmgen/file)\\.cpp$")

add_library(pc6001vx_core STATIC ${P6_ALL_SRC} src/bridges/osd_storm_p6.cpp)
target_include_directories(pc6001vx_core PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/src/bridges/p6_shim" "${P6_DIR}" "${P6_DIR}/device" "${P6_DIR}/device/fmgen")
if(MSVC)
    target_compile_options(pc6001vx_core PRIVATE /vmg)
else()
    target_compile_definitions(pc6001vx_core PRIVATE LSB_FIRST=1)
    target_compile_options(pc6001vx_core PRIVATE -Wno-format-security -fsigned-char)
endif()
target_compile_definitions(pc6001vx_core PUBLIC
    NOMONITOR
    NOAVI
    NOCALLBACK
    NOJOYSTICK
    NOLIBINTL
    USEFILESYSTEM
)

# ------------------------------------------------------------------------------
# 5. Oboe (Android audio)
# ------------------------------------------------------------------------------
if(ANDROID)
    add_subdirectory(third_party/oboe EXCLUDE_FROM_ALL)
endif()

# ------------------------------------------------------------------------------
# 6. Unified storm_grafx_core shared library
# ------------------------------------------------------------------------------
set(STORM_CORE_SRC
    src/storm_grafx_core.cpp
    src/storm_color_lut.cpp
    src/storm_audio_dsp.cpp
    src/storm_rewind.cpp
    src/storm_patcher.cpp
    src/storm_cheats.cpp
    src/storm_upscaler.cpp
    src/storm_mem_search.cpp
    src/storm_ra_runtime.cpp
    src/storm_netplay_transport.cpp
    src/bridges/storm_geargrafx_bridge.cpp
    src/bridges/storm_pc6001_bridge.cpp
)

if(ANDROID)
    list(APPEND STORM_CORE_SRC
        jni/storm_grafx_jni.cpp
        jni/storm_oboe_audio.cpp
        jni/storm_librashader.cpp
        jni/storm_gles3_renderer.cpp
        jni/storm_vulkan_renderer.cpp
        jni/storm_adpf.cpp
    )
endif()

add_library(storm_grafx_core SHARED ${STORM_CORE_SRC})
target_include_directories(storm_grafx_core
    PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/include"
    PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}/src"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/rcheevos/include"
        "${CMAKE_CURRENT_SOURCE_DIR}/third_party/librashader"
)
target_compile_definitions(storm_grafx_core PRIVATE STORM_GRAFX_EXPORTS)
target_link_libraries(storm_grafx_core PRIVATE storm_common geargrafx_core pc6001vx_core rcheevos)

if(ANDROID)
    target_compile_definitions(storm_grafx_core PRIVATE STORM_GRAFX_STATIC_ENGINES=1)
    target_link_libraries(storm_grafx_core PRIVATE oboe GLESv3 EGL android log z dl)
    if(EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/third_party/libadrenotools/CMakeLists.txt" AND CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
        add_subdirectory(third_party/libadrenotools EXCLUDE_FROM_ALL)
        target_compile_definitions(storm_grafx_core PRIVATE STORM_HAS_ADRENOTOOLS=1)
        target_include_directories(storm_grafx_core PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/third_party/libadrenotools/include")
        target_link_libraries(storm_grafx_core PRIVATE adrenotools)
    endif()
    target_link_options(storm_grafx_core PRIVATE "-Wl,-z,max-page-size=16384")
elseif(WIN32)
    target_link_libraries(storm_grafx_core PRIVATE ws2_32 shlwapi)
    set_target_properties(storm_grafx_core PROPERTIES PREFIX "" OUTPUT_NAME "storm_grafx_core")
endif()

# ------------------------------------------------------------------------------
# 6b. Shared Beetle archive/CHD static library (deduplicated across PCE & PC-FX)
# ------------------------------------------------------------------------------
set(BPCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/beetle-pce")
set(BPCE_MDFN "${BPCE_DIR}/mednafen")
set(BPCE_DEPS "${BPCE_DIR}/deps")
set(BPCE_LR "${BPCE_DIR}/libretro-common")

if(NOT ANDROID)
    set(STORM_BEETLE_CHDR_SRC
        "${BPCE_DEPS}/zlib-1.2.11/adler32.c"
        "${BPCE_DEPS}/zlib-1.2.11/crc32.c"
        "${BPCE_DEPS}/zlib-1.2.11/inffast.c"
        "${BPCE_DEPS}/zlib-1.2.11/inflate.c"
        "${BPCE_DEPS}/zlib-1.2.11/inftrees.c"
        "${BPCE_DEPS}/zlib-1.2.11/zutil.c"
        "${BPCE_DEPS}/lzma-19.00/src/Alloc.c"
        "${BPCE_DEPS}/lzma-19.00/src/Bra86.c"
        "${BPCE_DEPS}/lzma-19.00/src/BraIA64.c"
        "${BPCE_DEPS}/lzma-19.00/src/CpuArch.c"
        "${BPCE_DEPS}/lzma-19.00/src/Delta.c"
        "${BPCE_DEPS}/lzma-19.00/src/LzFind.c"
        "${BPCE_DEPS}/lzma-19.00/src/Lzma86Dec.c"
        "${BPCE_DEPS}/lzma-19.00/src/LzmaDec.c"
        "${BPCE_DEPS}/lzma-19.00/src/LzmaEnc.c"
        "${BPCE_DEPS}/libchdr/src/libchdr_bitstream.c"
        "${BPCE_DEPS}/libchdr/src/libchdr_cdrom.c"
        "${BPCE_DEPS}/libchdr/src/libchdr_chd.c"
        "${BPCE_DEPS}/libchdr/src/libchdr_flac.c"
        "${BPCE_DEPS}/libchdr/src/libchdr_huffman.c"
        "${BPCE_DEPS}/zstd/lib/common/entropy_common.c"
        "${BPCE_DEPS}/zstd/lib/common/error_private.c"
        "${BPCE_DEPS}/zstd/lib/common/fse_decompress.c"
        "${BPCE_DEPS}/zstd/lib/common/zstd_common.c"
        "${BPCE_DEPS}/zstd/lib/common/xxhash.c"
        "${BPCE_DEPS}/zstd/lib/decompress/huf_decompress.c"
        "${BPCE_DEPS}/zstd/lib/decompress/zstd_ddict.c"
        "${BPCE_DEPS}/zstd/lib/decompress/zstd_decompress.c"
        "${BPCE_DEPS}/zstd/lib/decompress/zstd_decompress_block.c"
    )
    add_library(storm_beetle_chdr STATIC ${STORM_BEETLE_CHDR_SRC})
    set_target_properties(storm_beetle_chdr PROPERTIES POSITION_INDEPENDENT_CODE ON)
    target_include_directories(storm_beetle_chdr PUBLIC
        "${BPCE_DEPS}/zlib-1.2.11"
        "${BPCE_DEPS}/lzma-19.00/include"
        "${BPCE_DEPS}/libchdr/include"
        "${BPCE_DEPS}/zstd/lib"
        "${BPCE_LR}/include"
    )
    target_compile_definitions(storm_beetle_chdr PRIVATE
        __LIBRETRO__
        HAVE_CHD
        _7ZIP_ST
        ZSTD_DISABLE_ASM
        INLINE=inline
    )
    if(MSVC)
        target_compile_options(storm_beetle_chdr PRIVATE "/FI${STORM_COMPAT_HEADER}")
    else()
        target_compile_definitions(storm_beetle_chdr PRIVATE LSB_FIRST=1)
        target_compile_options(storm_beetle_chdr PRIVATE -Wno-unused-function)
    endif()
endif()

# ------------------------------------------------------------------------------
# 7. Isolated Engine Module: storm_engine_pce (Beetle PCE)
# ------------------------------------------------------------------------------
file(GLOB BPCE_TREMOR_C "${BPCE_MDFN}/tremor/*.c")
list(FILTER BPCE_TREMOR_C EXCLUDE REGEX ".*ivorbisfile_example\\.c$")

set(BPCE_C_SRC
    ${BPCE_TREMOR_C}
    "${BPCE_MDFN}/file.c"
    "${BPCE_MDFN}/mednafen-endian.c"
    "${BPCE_MDFN}/sound/Blip_Buffer.c"
    "${BPCE_LR}/streams/file_stream.c"
    "${BPCE_LR}/streams/file_stream_transforms.c"
    "${BPCE_LR}/file/file_path.c"
    "${BPCE_LR}/file/retro_dirent.c"
    "${BPCE_LR}/lists/string_list.c"
    "${BPCE_LR}/lists/dir_list.c"
    "${BPCE_LR}/compat/compat_strl.c"
    "${BPCE_LR}/compat/compat_snprintf.c"
    "${BPCE_LR}/compat/compat_posix_string.c"
    "${BPCE_LR}/compat/compat_strcasestr.c"
    "${BPCE_LR}/compat/fopen_utf8.c"
    "${BPCE_LR}/encodings/encoding_utf.c"
    "${BPCE_LR}/encodings/encoding_crc32.c"
    "${BPCE_LR}/vfs/vfs_implementation.c"
    "${BPCE_LR}/memmap/memalign.c"
    "${BPCE_LR}/string/stdstring.c"
    "${BPCE_LR}/time/rtime.c"
    "${BPCE_LR}/file/file_path_io.c"
    "${BPCE_LR}/string/rstrtod.c"
    "${BPCE_LR}/features/features_cpu.c"
    "${BPCE_MDFN}/cputest/cputest.c"
)

set(BPCE_CXX_SRC
    "${BPCE_DIR}/libretro.cpp"
    "${BPCE_MDFN}/general.cpp"
    "${BPCE_MDFN}/FileStream.cpp"
    "${BPCE_MDFN}/MemoryStream.cpp"
    "${BPCE_MDFN}/Stream.cpp"
    "${BPCE_MDFN}/mempatcher.cpp"
    "${BPCE_MDFN}/settings.cpp"
    "${BPCE_MDFN}/state.cpp"
    "${BPCE_MDFN}/sound/OwlResampler.cpp"
    "${BPCE_MDFN}/sound/okiadpcm.cpp"
    "${BPCE_MDFN}/pce/huc6280.cpp"
    "${BPCE_MDFN}/pce/huc.cpp"
    "${BPCE_MDFN}/pce/input.cpp"
    "${BPCE_MDFN}/pce/mcgenjin.cpp"
    "${BPCE_MDFN}/pce/pce.cpp"
    "${BPCE_MDFN}/pce/pcecd.cpp"
    "${BPCE_MDFN}/pce/tsushin.cpp"
    "${BPCE_MDFN}/pce/vce.cpp"
    "${BPCE_MDFN}/pce/input/gamepad.cpp"
    "${BPCE_MDFN}/pce/input/mouse.cpp"
    "${BPCE_MDFN}/pce/input/tsushinkb.cpp"
    "${BPCE_MDFN}/hw_misc/arcade_card/arcade_card.cpp"
    "${BPCE_MDFN}/hw_sound/pce_psg/pce_psg.cpp"
    "${BPCE_MDFN}/hw_video/huc6270/vdc.cpp"
    "${BPCE_MDFN}/cdrom/CDAccess.cpp"
    "${BPCE_MDFN}/cdrom/CDAccess_Image.cpp"
    "${BPCE_MDFN}/cdrom/CDAccess_CCD.cpp"
    "${BPCE_MDFN}/cdrom/CDAccess_CHD.cpp"
    "${BPCE_MDFN}/cdrom/CDAFReader.cpp"
    "${BPCE_MDFN}/cdrom/CDAFReader_Vorbis.cpp"
    "${BPCE_MDFN}/cdrom/cdromif.cpp"
    "${BPCE_MDFN}/cdrom/CDUtility.cpp"
    "${BPCE_MDFN}/cdrom/lec.cpp"
    "${BPCE_MDFN}/cdrom/galois.cpp"
    "${BPCE_MDFN}/cdrom/recover-raw.cpp"
    "${BPCE_MDFN}/cdrom/l-ec.cpp"
    "${BPCE_MDFN}/cdrom/scsicd.cpp"
    "${BPCE_MDFN}/cdrom/edc_crc32.cpp"
)

if(ANDROID)
    add_library(storm_engine_pce OBJECT src/bridges/storm_engine_pce.cpp ${BPCE_C_SRC} ${BPCE_CXX_SRC})
    target_compile_definitions(storm_engine_pce PRIVATE STORM_GRAFX_STATIC_ENGINES=1)
else()
    add_library(storm_engine_pce SHARED src/bridges/storm_engine_pce.cpp ${BPCE_C_SRC} ${BPCE_CXX_SRC})
endif()
target_include_directories(storm_engine_pce PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/include"
    "${CMAKE_CURRENT_SOURCE_DIR}/src"
    "${BPCE_DIR}"
    "${BPCE_MDFN}"
    "${BPCE_MDFN}/include"
    "${BPCE_MDFN}/hw_sound"
    "${BPCE_MDFN}/hw_cpu"
    "${BPCE_MDFN}/hw_misc"
    "${BPCE_LR}/include"
)
if(ANDROID)
    # Reuse geargrafx_core's single libchdr and Android NDK -lz inside unified libstorm_grafx_core.so
    target_include_directories(storm_engine_pce PRIVATE "${GG_DEPS_DIR}/libchdr/include")
endif()
target_compile_definitions(storm_engine_pce PRIVATE
    MEDNAFEN_VERSION_NUMERIC=931
    __LIBRETRO__
    NO_COMPUTED_GOTO
    NEED_CD
    HAVE_CHD
    _7ZIP_ST
    ZSTD_DISABLE_ASM
    NEED_TREMOR
    NEED_BPP=32
    WANT_32BPP
    WANT_STEREO_SOUND
    NEED_BLIP
    SIZEOF_DOUBLE=8
    INLINE=inline
)
if(MSVC)
    target_compile_options(storm_engine_pce PRIVATE "/FI${STORM_COMPAT_HEADER}")
else()
    target_compile_definitions(storm_engine_pce PRIVATE LSB_FIRST=1)
    target_compile_options(storm_engine_pce PRIVATE -Wno-format-security -fsigned-char)
endif()
if(ANDROID)
    # Linked statically into storm_grafx_core below via localized relocatable object
else()
    target_link_libraries(storm_engine_pce PRIVATE storm_common storm_beetle_chdr)
    if(WIN32)
        set_target_properties(storm_engine_pce PROPERTIES PREFIX "" OUTPUT_NAME "storm_engine_pce")
    endif()
endif()

# ------------------------------------------------------------------------------
# 8. Isolated Engine Module: storm_engine_pcfx (Beetle PC-FX + V810 STORM JIT)
# ------------------------------------------------------------------------------
set(BPCFX_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/beetle-pcfx")
set(BPCFX_MDFN "${BPCFX_DIR}/mednafen")
set(BPCFX_DEPS "${BPCFX_DIR}/deps")
set(BPCFX_LR "${BPCFX_DIR}/libretro-common")

file(GLOB BPCFX_TREMOR_C "${BPCFX_MDFN}/tremor/*.c")
list(FILTER BPCFX_TREMOR_C EXCLUDE REGEX ".*ivorbisfile_example\\.c$")

set(BPCFX_C_SRC
    ${BPCFX_TREMOR_C}
    "${BPCFX_MDFN}/file.c"
    "${BPCFX_MDFN}/settings.c"
    "${BPCFX_MDFN}/mednafen-endian.c"
    "${BPCFX_MDFN}/state.c"
    "${BPCFX_MDFN}/mednafen_md5.c"
    "${BPCFX_MDFN}/pcfx/jrevdct.c"
    "${BPCFX_LR}/streams/file_stream.c"
    "${BPCFX_LR}/streams/file_stream_transforms.c"
    "${BPCFX_LR}/file/file_path.c"
    "${BPCFX_LR}/file/retro_dirent.c"
    "${BPCFX_LR}/lists/string_list.c"
    "${BPCFX_LR}/lists/dir_list.c"
    "${BPCFX_LR}/compat/compat_strl.c"
    "${BPCFX_LR}/compat/compat_snprintf.c"
    "${BPCFX_LR}/compat/compat_posix_string.c"
    "${BPCFX_LR}/compat/compat_strcasestr.c"
    "${BPCFX_LR}/compat/fopen_utf8.c"
    "${BPCFX_LR}/encodings/encoding_utf.c"
    "${BPCFX_LR}/encodings/encoding_crc32.c"
    "${BPCFX_LR}/vfs/vfs_implementation.c"
    "${BPCFX_LR}/memmap/memalign.c"
    "${BPCFX_LR}/string/stdstring.c"
    "${BPCFX_LR}/time/rtime.c"
)

set(BPCFX_CXX_SRC
    "${BPCFX_DIR}/libretro.cpp"
    "${BPCFX_MDFN}/general.cpp"
    "${BPCFX_MDFN}/FileStream.cpp"
    "${BPCFX_MDFN}/MemoryStream.cpp"
    "${BPCFX_MDFN}/Stream.cpp"
    "${BPCFX_MDFN}/mempatcher.cpp"
    "${BPCFX_MDFN}/sound/OwlResampler.cpp"
    "${BPCFX_MDFN}/video/Deinterlacer.cpp"
    "${BPCFX_MDFN}/hw_cpu/v810/v810_cpu.cpp"
    "${BPCFX_MDFN}/hw_cpu/v810/v810_fp_ops.cpp"
    "${BPCFX_MDFN}/hw_sound/pce_psg/pce_psg.cpp"
    "${BPCFX_MDFN}/hw_video/huc6270/vdc_video.cpp"
    "${BPCFX_MDFN}/pcfx/huc6273.cpp"
    "${BPCFX_MDFN}/pcfx/input.cpp"
    "${BPCFX_MDFN}/pcfx/input/gamepad.cpp"
    "${BPCFX_MDFN}/pcfx/input/mouse.cpp"
    "${BPCFX_MDFN}/pcfx/interrupt.cpp"
    "${BPCFX_MDFN}/pcfx/king.cpp"
    "${BPCFX_MDFN}/pcfx/rainbow.cpp"
    "${BPCFX_MDFN}/pcfx/soundbox.cpp"
    "${BPCFX_MDFN}/pcfx/timer.cpp"
    "${BPCFX_MDFN}/cdrom/CDAccess.cpp"
    "${BPCFX_MDFN}/cdrom/CDAccess_Image.cpp"
    "${BPCFX_MDFN}/cdrom/CDAccess_CCD.cpp"
    "${BPCFX_MDFN}/cdrom/CDAccess_CHD.cpp"
    "${BPCFX_MDFN}/cdrom/CDAFReader.cpp"
    "${BPCFX_MDFN}/cdrom/CDAFReader_Vorbis.cpp"
    "${BPCFX_MDFN}/cdrom/cdromif.cpp"
    "${BPCFX_MDFN}/cdrom/CDUtility.cpp"
    "${BPCFX_MDFN}/cdrom/lec.cpp"
    "${BPCFX_MDFN}/cdrom/galois.cpp"
    "${BPCFX_MDFN}/cdrom/recover-raw.cpp"
    "${BPCFX_MDFN}/cdrom/l-ec.cpp"
    "${BPCFX_MDFN}/cdrom/scsicd.cpp"
    "${BPCFX_MDFN}/cdrom/edc_crc32.cpp"
)

if(ANDROID)
    add_library(storm_engine_pcfx OBJECT
        src/bridges/storm_engine_pcfx.cpp
        src/storm_v810_jit.cpp
        ${BPCFX_C_SRC}
        ${BPCFX_CXX_SRC}
    )
    target_compile_definitions(storm_engine_pcfx PRIVATE STORM_GRAFX_STATIC_ENGINES=1)
else()
    add_library(storm_engine_pcfx SHARED
        src/bridges/storm_engine_pcfx.cpp
        src/storm_v810_jit.cpp
        ${BPCFX_C_SRC}
        ${BPCFX_CXX_SRC}
    )
endif()
target_include_directories(storm_engine_pcfx PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/include"
    "${CMAKE_CURRENT_SOURCE_DIR}/src"
    "${BPCFX_DIR}"
    "${BPCFX_MDFN}"
    "${BPCFX_MDFN}/include"
    "${BPCFX_MDFN}/hw_sound"
    "${BPCFX_MDFN}/hw_cpu"
    "${BPCFX_MDFN}/hw_misc"
    "${BPCFX_LR}/include"
)
if(ANDROID)
    # Reuse geargrafx_core's single libchdr and Android NDK -lz inside unified libstorm_grafx_core.so
    target_include_directories(storm_engine_pcfx PRIVATE "${GG_DEPS_DIR}/libchdr/include")
endif()
target_compile_definitions(storm_engine_pcfx PRIVATE
    MEDNAFEN_VERSION_NUMERIC=9365
    __LIBRETRO__
    NO_COMPUTED_GOTO
    STORM_V810_COMPILER_HOOK
    NEED_CD
    HAVE_CHD
    _7ZIP_ST
    ZSTD_DISABLE_ASM
    NEED_TREMOR
    NEED_DEINTERLACER
    NEED_BPP=32
    WANT_32BPP
    WANT_STEREO_SOUND
    SIZEOF_DOUBLE=8
    INLINE=inline
)
if(MSVC)
    target_compile_options(storm_engine_pcfx PRIVATE "/FI${STORM_COMPAT_HEADER}")
else()
    target_compile_definitions(storm_engine_pcfx PRIVATE LSB_FIRST=1)
    target_compile_options(storm_engine_pcfx PRIVATE -Wno-format-security -fsigned-char)
endif()
if(ANDROID)
    # Linked statically into storm_grafx_core below via localized relocatable object
else()
    target_link_libraries(storm_engine_pcfx PRIVATE storm_common storm_beetle_chdr)
    if(WIN32)
        set_target_properties(storm_engine_pcfx PROPERTIES PREFIX "" OUTPUT_NAME "storm_engine_pcfx")
    endif()
endif()

# ------------------------------------------------------------------------------
# 9. Isolated Engine Module: storm_engine_q88 (QUASI88: PC-8001 / PC-8801)
# ------------------------------------------------------------------------------
set(Q88_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/quasi88/src")
set(Q88_LR "${Q88_DIR}/LIBRETRO")
set(Q88_LRC "${Q88_LR}/libretro-common")

set(Q88_C_SRC
    "${Q88_DIR}/quasi88.c"
    "${Q88_DIR}/emu.c"
    "${Q88_DIR}/memory.c"
    "${Q88_DIR}/status.c"
    "${Q88_DIR}/getconf.c"
    "${Q88_DIR}/pc88main.c"
    "${Q88_DIR}/pcg8100.c"
    "${Q88_DIR}/crtcdmac.c"
    "${Q88_DIR}/soundbd.c"
    "${Q88_DIR}/pio.c"
    "${Q88_DIR}/screen.c"
    "${Q88_DIR}/intr.c"
    "${Q88_DIR}/pc88sub.c"
    "${Q88_DIR}/fdc.c"
    "${Q88_DIR}/image.c"
    "${Q88_DIR}/monitor.c"
    "${Q88_DIR}/menu.c"
    "${Q88_DIR}/menu-screen.c"
    "${Q88_DIR}/q8tk.c"
    "${Q88_DIR}/q8tk-glib.c"
    "${Q88_DIR}/suspend.c"
    "${Q88_DIR}/keyboard.c"
    "${Q88_DIR}/romaji.c"
    "${Q88_DIR}/pause.c"
    "${Q88_DIR}/z80.c"
    "${Q88_DIR}/z80-debug.c"
    "${Q88_DIR}/snapshot.c"
    "${Q88_DIR}/screen-16bpp.c"
    "${Q88_DIR}/screen-snapshot.c"
    "${Q88_DIR}/utf16.c"
    "${Q88_DIR}/MINI/event.c"
    "${Q88_DIR}/MINI/wait.c"
    "${Q88_DIR}/MINI/audio.c"
    "${Q88_LR}/graph.c"
    "${Q88_LR}/main.c"
    "${Q88_LR}/disks.c"
    "${Q88_LR}/libretro.c"
    "${Q88_LR}/file-op.c"
    "${Q88_DIR}/snddrv/quasi88/mame-quasi88.c"
    "${Q88_DIR}/snddrv/quasi88/beepintf.c"
    "${Q88_DIR}/snddrv/quasi88/beep.c"
    "${Q88_DIR}/snddrv/src/driver.c"
    "${Q88_DIR}/snddrv/src/restrack.c"
    "${Q88_DIR}/snddrv/src/sound.c"
    "${Q88_DIR}/snddrv/src/sndintrf.c"
    "${Q88_DIR}/snddrv/src/streams.c"
    "${Q88_DIR}/snddrv/src/sound/flt_vol.c"
    "${Q88_DIR}/snddrv/src/sound/flt_rc.c"
    "${Q88_DIR}/snddrv/src/sound/wavwrite.c"
    "${Q88_DIR}/snddrv/src/sound/2203intf.c"
    "${Q88_DIR}/snddrv/src/sound/2608intf.c"
    "${Q88_DIR}/snddrv/src/sound/ay8910.c"
    "${Q88_DIR}/snddrv/src/sound/fm.c"
    "${Q88_DIR}/snddrv/src/sound/ymdeltat.c"
    "${Q88_DIR}/snddrv/src/sound/samples.c"
    "${Q88_LRC}/compat/fopen_utf8.c"
    "${Q88_LRC}/compat/compat_strcasestr.c"
    "${Q88_LRC}/compat/compat_snprintf.c"
    "${Q88_LRC}/compat/compat_posix_string.c"
    "${Q88_LRC}/compat/compat_strl.c"
    "${Q88_LRC}/encodings/encoding_utf.c"
    "${Q88_LRC}/file/file_path.c"
    "${Q88_LRC}/streams/file_stream.c"
    "${Q88_LRC}/string/stdstring.c"
    "${Q88_LRC}/vfs/vfs_implementation.c"
)

set(Q88_CXX_SRC
    "${Q88_DIR}/fmgen/fmgen.cpp"
    "${Q88_DIR}/fmgen/fmtimer.cpp"
    "${Q88_DIR}/fmgen/opna.cpp"
    "${Q88_DIR}/fmgen/psg.cpp"
    "${Q88_DIR}/snddrv/quasi88/2203fmgen.cpp"
    "${Q88_DIR}/snddrv/quasi88/2608fmgen.cpp"
)

if(ANDROID)
    add_library(storm_engine_q88 OBJECT src/bridges/storm_engine_q88.cpp ${Q88_C_SRC} ${Q88_CXX_SRC})
    target_compile_definitions(storm_engine_q88 PRIVATE STORM_GRAFX_STATIC_ENGINES=1)
else()
    add_library(storm_engine_q88 SHARED src/bridges/storm_engine_q88.cpp ${Q88_C_SRC} ${Q88_CXX_SRC})
endif()
target_include_directories(storm_engine_q88 PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/include"
    "${CMAKE_CURRENT_SOURCE_DIR}/src"
    "${Q88_DIR}"
    "${Q88_DIR}/snddrv/quasi88"
    "${Q88_DIR}/snddrv/src"
    "${Q88_DIR}/snddrv/src/sound"
    "${Q88_DIR}/fmgen"
    "${Q88_LR}"
    "${Q88_LRC}/include"
    "${Q88_LRC}/include/compat"
    "${Q88_LRC}/include/encodings"
    "${Q88_LRC}/include/file"
    "${Q88_LRC}/include/streams"
    "${Q88_LRC}/include/string"
    "${Q88_LRC}/include/vfs"
)
target_compile_definitions(storm_engine_q88 PRIVATE
    __LIBRETRO__
    QUASI88_MINI
    CLIB_DECL=
    USE_SOUND=1
    USE_FMGEN=1
    ROM_DIR=""
    DISK_DIR=""
    TAPE_DIR=""
)
if(MSVC)
    target_compile_options(storm_engine_q88 PRIVATE "/FI${STORM_COMPAT_HEADER}")
else()
    target_compile_options(storm_engine_q88 PRIVATE -Wno-format-security -fsigned-char $<$<COMPILE_LANGUAGE:C>:-Wno-implicit-function-declaration -Wno-incompatible-pointer-types -Wno-int-conversion>)
endif()
if(ANDROID)
    # Linked statically into storm_grafx_core below via localized relocatable object
else()
    target_link_libraries(storm_engine_q88 PRIVATE storm_common)
    if(WIN32)
        set_target_properties(storm_engine_q88 PROPERTIES PREFIX "" OUTPUT_NAME "storm_engine_q88")
    endif()
endif()

# ------------------------------------------------------------------------------
# 10. Isolated Engine Module: storm_engine_np2 (NP2kai: PC-9801 / PC-9821)
# ------------------------------------------------------------------------------
set(NP2_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/np2kai")
set(NP2_LR "${NP2_DIR}/sdl/libretro")
set(NP2_LRC "${NP2_LR}/libretro-common")

file(GLOB NP2_BIOS_C "${NP2_DIR}/bios/*.c")
file(GLOB NP2_CBUS_C "${NP2_DIR}/cbus/*.c")
file(GLOB NP2_CODECNV_C "${NP2_DIR}/codecnv/*.c")
file(GLOB NP2_COMMON_C "${NP2_DIR}/common/*.c")
file(GLOB NP2_DISKIMG_C "${NP2_DIR}/diskimage/*.c")
file(GLOB NP2_FD_C "${NP2_DIR}/diskimage/fd/*.c")
file(GLOB NP2_EMBED_C "${NP2_DIR}/embed/*.c")
file(GLOB NP2_EMBED_MENU_C "${NP2_DIR}/embed/menu/*.c")
file(GLOB NP2_EMBED_MB_C "${NP2_DIR}/embed/menubase/*.c")
file(GLOB NP2_FDD_C "${NP2_DIR}/fdd/*.c")
file(GLOB NP2_FONT_C "${NP2_DIR}/font/*.c")
file(GLOB NP2_IO_C "${NP2_DIR}/io/*.c")
file(GLOB NP2_IOPCI_C "${NP2_DIR}/io/pci/*.c")
file(GLOB NP2_LIO_C "${NP2_DIR}/lio/*.c")
file(GLOB NP2_MEM_C "${NP2_DIR}/mem/*.c")
file(GLOB NP2_SDL_C "${NP2_DIR}/sdl/*.c")
file(GLOB NP2_GETSND_C "${NP2_DIR}/sound/getsnd/*.c")
file(GLOB NP2_MAME_C "${NP2_DIR}/sound/mame/*.c")
file(GLOB NP2_VERMOUTH_C "${NP2_DIR}/sound/vermouth/*.c")
file(GLOB NP2_TRAP_C "${NP2_DIR}/trap/*.c")
file(GLOB NP2_VRAM_C "${NP2_DIR}/vram/*.c")
file(GLOB NP2_WAB_C "${NP2_DIR}/wab/*.c")
file(GLOB NP2_I386_C "${NP2_DIR}/i386c/*.c")
file(GLOB NP2_IA32_C "${NP2_DIR}/i386c/ia32/*.c")
file(GLOB NP2_IA32_INS_C "${NP2_DIR}/i386c/ia32/instructions/*.c")
file(GLOB NP2_FPU_SF_C "${NP2_DIR}/i386c/ia32/instructions/fpu/softfloat/*.c")
file(GLOB NP2_FPU_SF3_C "${NP2_DIR}/i386c/ia32/instructions/fpu/softfloat3/*.c")
file(GLOB NP2_MMX_C "${NP2_DIR}/i386c/ia32/instructions/mmx/*.c")
file(GLOB NP2_SSE_C "${NP2_DIR}/i386c/ia32/instructions/sse/*.c")
file(GLOB NP2_SSE2_C "${NP2_DIR}/i386c/ia32/instructions/sse2/*.c")
file(GLOB NP2_SSE3_C "${NP2_DIR}/i386c/ia32/instructions/sse3/*.c")
file(GLOB NP2_SSSE3_C "${NP2_DIR}/i386c/ia32/instructions/ssse3/*.c")
file(GLOB NP2_SSE4_C "${NP2_DIR}/i386c/ia32/instructions/sse4/*.c")
file(GLOB NP2_SSE4A_C "${NP2_DIR}/i386c/ia32/instructions/sse4a/*.c")
file(GLOB NP2_FMGEN_CXX "${NP2_DIR}/sound/fmgen/*.cpp")
file(GLOB NP2_MAMEBSD_CXX "${NP2_DIR}/sound/mamebsd/*.cpp")

set(NP2_C_SRC
    "${NP2_DIR}/calendar.c"
    "${NP2_DIR}/keystat.c"
    "${NP2_DIR}/nevent.c"
    "${NP2_DIR}/pccore.c"
    "${NP2_DIR}/statsave.c"
    "${NP2_DIR}/timing.c"
    "${NP2_DIR}/debugsnapshot.c"
    "${NP2_DIR}/debugsub386.c"
    "${NP2_DIR}/np2_thread.c"
    "${NP2_DIR}/np2_tickcount.c"
    ${NP2_BIOS_C} ${NP2_CBUS_C} ${NP2_CODECNV_C} ${NP2_COMMON_C} ${NP2_DISKIMG_C}
    "${NP2_DIR}/diskimage/cd/cdd_ccd.c"
    "${NP2_DIR}/diskimage/cd/cdd_cue.c"
    "${NP2_DIR}/diskimage/cd/cdd_iso.c"
    "${NP2_DIR}/diskimage/cd/cdd_mds.c"
    "${NP2_DIR}/diskimage/cd/cdd_nrg.c"
    ${NP2_FD_C} ${NP2_EMBED_C} ${NP2_EMBED_MENU_C} ${NP2_EMBED_MB_C}
    ${NP2_FDD_C} ${NP2_FONT_C}
    "${NP2_DIR}/generic/cmjasts.c"
    "${NP2_DIR}/generic/cmndraw.c"
    "${NP2_DIR}/generic/cmver.c"
    "${NP2_DIR}/generic/dipswbmp.c"
    "${NP2_DIR}/generic/hostdrv.c"
    "${NP2_DIR}/generic/hostdrvs.c"
    "${NP2_DIR}/generic/keydisp.c"
    "${NP2_DIR}/generic/memdbg32.c"
    "${NP2_DIR}/generic/np2info.c"
    "${NP2_DIR}/generic/softkbd.c"
    "${NP2_DIR}/generic/unasm.c"
    ${NP2_IO_C} ${NP2_IOPCI_C} ${NP2_LIO_C} ${NP2_MEM_C} ${NP2_SDL_C}
    "${NP2_DIR}/sound/adpcmc.c"
    "${NP2_DIR}/sound/adpcmg.c"
    "${NP2_DIR}/sound/beepc.c"
    "${NP2_DIR}/sound/beepg.c"
    "${NP2_DIR}/sound/cs4231c.c"
    "${NP2_DIR}/sound/cs4231g.c"
    "${NP2_DIR}/sound/ct1741c.c"
    "${NP2_DIR}/sound/ct1741g.c"
    "${NP2_DIR}/sound/fmboard.c"
    "${NP2_DIR}/sound/opl3.c"
    "${NP2_DIR}/sound/oplgenc.c"
    "${NP2_DIR}/sound/oplgeng.c"
    "${NP2_DIR}/sound/opngenc.c"
    "${NP2_DIR}/sound/opngeng.c"
    "${NP2_DIR}/sound/opna.c"
    "${NP2_DIR}/sound/opntimer.c"
    "${NP2_DIR}/sound/pcm86c.c"
    "${NP2_DIR}/sound/pcm86g.c"
    "${NP2_DIR}/sound/pcmmix.c"
    "${NP2_DIR}/sound/psggenc.c"
    "${NP2_DIR}/sound/psggeng.c"
    "${NP2_DIR}/sound/rhythmc.c"
    "${NP2_DIR}/sound/s98.c"
    "${NP2_DIR}/sound/sndcsec.c"
    "${NP2_DIR}/sound/sound.c"
    "${NP2_DIR}/sound/soundrom.c"
    "${NP2_DIR}/sound/tms3631c.c"
    "${NP2_DIR}/sound/tms3631g.c"
    ${NP2_GETSND_C} ${NP2_MAME_C} ${NP2_VERMOUTH_C} ${NP2_TRAP_C} ${NP2_VRAM_C} ${NP2_WAB_C}
    ${NP2_I386_C} ${NP2_IA32_C} ${NP2_IA32_INS_C}
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpdummy.c"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpemul_dosbox.c"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpemul_dosbox2.c"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpemul_softfloat.c"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/fpemul_softfloat3.cpp"
    ${NP2_FPU_SF_C} ${NP2_FPU_SF3_C}
    ${NP2_MMX_C} ${NP2_SSE_C} ${NP2_SSE2_C} ${NP2_SSE3_C} ${NP2_SSSE3_C} ${NP2_SSE4_C} ${NP2_SSE4A_C}
    "${NP2_LR}/libretro.c"
    "${NP2_LR}/rsemaphore.c"
    "${NP2_LRC}/compat/compat_strcasestr.c"
    "${NP2_LRC}/compat/compat_fnmatch.c"
    "${NP2_LRC}/compat/compat_getopt.c"
    "${NP2_LRC}/compat/compat_posix_string.c"
    "${NP2_LRC}/compat/compat_snprintf.c"
    "${NP2_LRC}/compat/compat_strl.c"
    "${NP2_LRC}/compat/compat_vscprintf.c"
    "${NP2_LRC}/compat/fopen_utf8.c"
    "${NP2_LRC}/encodings/encoding_crc32.c"
    "${NP2_LRC}/encodings/encoding_utf.c"
    "${NP2_LRC}/features/features_cpu.c"
    "${NP2_LRC}/file/config_file.c"
    "${NP2_LRC}/file/config_file_userdata.c"
    "${NP2_LRC}/file/file_path.c"
    "${NP2_LRC}/file/file_path_io.c"
    "${NP2_LRC}/file/retro_dirent.c"
    "${NP2_LRC}/lists/dir_list.c"
    "${NP2_LRC}/lists/file_list.c"
    "${NP2_LRC}/lists/string_list.c"
    "${NP2_LRC}/lists/vector_list.c"
    "${NP2_LRC}/rthreads/rthreads.c"
    "${NP2_LRC}/streams/file_stream.c"
    "${NP2_LRC}/streams/file_stream_transforms.c"
    "${NP2_LRC}/streams/interface_stream.c"
    "${NP2_LRC}/streams/memory_stream.c"
    "${NP2_LRC}/string/stdstring.c"
    "${NP2_LRC}/vfs/vfs_implementation.c"
)

if(ANDROID)
    add_library(storm_engine_np2 OBJECT
        src/bridges/storm_engine_np2.cpp
        ${NP2_C_SRC}
        ${NP2_FMGEN_CXX}
        ${NP2_MAMEBSD_CXX}
    )
    target_compile_definitions(storm_engine_np2 PRIVATE STORM_GRAFX_STATIC_ENGINES=1)
else()
    add_library(storm_engine_np2 SHARED
        src/bridges/storm_engine_np2.cpp
        ${NP2_C_SRC}
        ${NP2_FMGEN_CXX}
        ${NP2_MAMEBSD_CXX}
    )
endif()
target_include_directories(storm_engine_np2 PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/include"
    "${CMAKE_CURRENT_SOURCE_DIR}/src"
    "${NP2_DIR}"
    "${NP2_DIR}/cbus"
    "${NP2_DIR}/common"
    "${NP2_DIR}/diskimage"
    "${NP2_DIR}/diskimage/cd"
    "${NP2_DIR}/diskimage/fd"
    "${NP2_DIR}/embed"
    "${NP2_DIR}/embed/menu"
    "${NP2_DIR}/embed/menubase"
    "${NP2_DIR}/fdd"
    "${NP2_DIR}/font"
    "${NP2_DIR}/generic"
    "${NP2_DIR}/io"
    "${NP2_DIR}/mem"
    "${NP2_DIR}/sound"
    "${NP2_DIR}/sound/vermouth"
    "${NP2_DIR}/sound/mame"
    "${NP2_DIR}/sound/fmgen"
    "${NP2_DIR}/trap"
    "${NP2_DIR}/vram"
    "${NP2_DIR}/wab"
    "${NP2_DIR}/sdl"
    "${NP2_DIR}/i386c"
    "${NP2_DIR}/i386c/ia32"
    "${NP2_DIR}/i386c/ia32/instructions"
    "${NP2_DIR}/i386c/ia32/instructions/fpu"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/softfloat"
    "${NP2_DIR}/i386c/ia32/instructions/fpu/softfloat3"
    "${NP2_DIR}/i386c/ia32/instructions/mmx"
    "${NP2_DIR}/i386c/ia32/instructions/sse"
    "${NP2_LR}"
    "${NP2_LRC}/include"
    "${NP2_LRC}/include/compat"
    "${NP2_LRC}/include/encodings"
    "${NP2_LRC}/include/features"
    "${NP2_LRC}/include/file"
    "${NP2_LRC}/include/lists"
    "${NP2_LRC}/include/rthreads"
    "${NP2_LRC}/include/streams"
    "${NP2_LRC}/include/string"
    "${NP2_LRC}/include/vfs"
)
target_compile_definitions(storm_engine_np2 PRIVATE
    SUPPORT_DEBUGSS
    __LIBRETRO__
    NST_NO_ZLIB
    NP2KAI_GIT_TAG="1.1.0"
    NP2KAI_GIT_HASH="storm"
    BIOS_IO_EMULATION
    OSLANG_UTF8
    OSLINEBREAK_CRLF
    SUPPORT_8BPP
    SUPPORT_16BPP
    SUPPORT_24BPP
    SUPPORT_32BPP
    SUPPORT_CL_GD5430
    SUPPORT_CRT15KHZ
    SUPPORT_CRT31KHZ
    SUPPORT_PC9801_119
    SUPPORT_PC9821
    SUPPORT_FAST_MEMORYCHECK
    SUPPORT_FMGEN
    SUPPORT_GPIB
    SUPPORT_HRTIMER
    SUPPORT_KAI_IMAGES
    SUPPORT_LARGE_HDD
    SUPPORT_LARGE_MEMORY
    SUPPORT_NORMALDISP
    SUPPORT_PC9861K
    SUPPORT_PX
    SUPPORT_RESUME
    SUPPORT_RS232C_FIFO
    SUPPORT_S98
    SUPPORT_SCSI
    SUPPORT_SMPU98
    SUPPORT_SOFTKBD=0
    SUPPORT_SOUND_SB16
    SUPPORT_STATSAVE=10
    SUPPORT_UTF8
    SUPPORT_V30EXT
    SUPPORT_V30ORIGINAL
    SUPPORT_VIDEOFILTER
    SUPPORT_VPCVHD
    SUPPORT_WAB
    USE_MAME
    USE_MAME_BSD
    VAEG_FIX
    VERMOUTH_LIB
    CPUCORE_IA32
    IA32_PAGING_EACHSIZE
    IA32_REBOOT_ON_PANIC
    SUPPORT_IDEIO
    SUPPORT_IDEIO_48BIT
    SUPPORT_FPU_DOSBOX2_COMPATIBLE
    SUPPORT_FPU_SOFTFLOAT3
    SUPPORT_PEGC
    SUPPORT_VGA_MODEX
    SUPPORT_GAMEPORT
    SUPPORT_PCI
    USE_FPU
    USE_MMX
    USE_3DNOW
    USE_SSE
    USE_SSE2
    USE_SSE3
    USE_SSSE3
    USE_SSE4_1
    USE_SSE4_2
    USE_SSE4A
    USE_TSC
    USE_FASTPAGING
    USE_VME
    SUPPORT_NP2_THREAD
    SUPPORT_NP2_TICKCOUNT
    SUPPORT_ASYNC_CPU
)
target_compile_definitions(storm_engine_np2 PRIVATE USE_CPU_MODRMPREFETCH USE_CPU_INLINEINST USE_CPU_DIRECTREG USE_CPU_EIPMASK)
if(MSVC)
    target_compile_options(storm_engine_np2 PRIVATE "/FI${STORM_COMPAT_HEADER}")
else()
    target_compile_definitions(storm_engine_np2 PRIVATE LSB_FIRST=1)
    target_compile_options(storm_engine_np2 PRIVATE
        -Wno-format-security
        -fsigned-char
        $<$<COMPILE_LANGUAGE:C>:-Wno-implicit-function-declaration -Wno-incompatible-pointer-types -Wno-int-conversion -fno-math-errno -fno-trapping-math -funroll-loops>
    )
    if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a" OR CMAKE_SYSTEM_PROCESSOR MATCHES "aarch64|arm64")
        target_compile_options(storm_engine_np2 PRIVATE
            $<$<COMPILE_LANGUAGE:C>:-march=armv8-a+simd>
        )
    endif()
endif()
if(ANDROID)
    # Partial relocatable merge + symbol localization: statically unify all 4 engines into libstorm_grafx_core.so
    get_filename_component(STORM_NDK_BIN_DIR "${CMAKE_CXX_COMPILER}" DIRECTORY)
    find_program(STORM_LLVM_OBJCOPY NAMES llvm-objcopy HINTS "${STORM_NDK_BIN_DIR}" NO_DEFAULT_PATH REQUIRED)
    find_program(STORM_LD_LLD NAMES ld.lld HINTS "${STORM_NDK_BIN_DIR}" NO_DEFAULT_PATH REQUIRED)

    function(storm_link_static_localized_engine ENG_TARGET ENTRY_SYM)
        set(RAW_RSP "${CMAKE_CURRENT_BINARY_DIR}/${ENG_TARGET}_raw_${CMAKE_ANDROID_ARCH_ABI}.rsp")
        set(QUOTED_RSP "${CMAKE_CURRENT_BINARY_DIR}/${ENG_TARGET}_quoted_${CMAKE_ANDROID_ARCH_ABI}.rsp")
        set(MERGED_O "${CMAKE_CURRENT_BINARY_DIR}/${ENG_TARGET}_merged.o")
        set(LOCAL_O "${CMAKE_CURRENT_BINARY_DIR}/${ENG_TARGET}_localized.o")
        file(GENERATE OUTPUT "${RAW_RSP}" CONTENT "$<JOIN:$<TARGET_OBJECTS:${ENG_TARGET}>,\n>")
        add_custom_command(
            OUTPUT "${LOCAL_O}"
            COMMAND "${CMAKE_COMMAND}"
                "-DRAW_RSP=${RAW_RSP}"
                "-DQUOTED_RSP=${QUOTED_RSP}"
                "-DMERGED_O=${MERGED_O}"
                "-DLOCAL_O=${LOCAL_O}"
                "-DLD_LLD=${STORM_LD_LLD}"
                "-DLLVM_OBJCOPY=${STORM_LLVM_OBJCOPY}"
                "-DENTRY_SYM=${ENTRY_SYM}"
                -P "${CMAKE_CURRENT_SOURCE_DIR}/cmake/localize_engine_obj.cmake"
            DEPENDS "${ENG_TARGET}" $<TARGET_OBJECTS:${ENG_TARGET}> "${RAW_RSP}" "${CMAKE_CURRENT_SOURCE_DIR}/cmake/localize_engine_obj.cmake"
            COMMENT "Merging and localizing ${ENG_TARGET} (${ENTRY_SYM}) into libstorm_grafx_core.so"
            VERBATIM
        )
        set_source_files_properties("${LOCAL_O}" PROPERTIES EXTERNAL_OBJECT TRUE GENERATED TRUE)
        target_sources(storm_grafx_core PRIVATE "${LOCAL_O}")
    endfunction()

    storm_link_static_localized_engine(storm_engine_pce storm_engine_pce_entry)
    storm_link_static_localized_engine(storm_engine_pcfx storm_engine_pcfx_entry)
    storm_link_static_localized_engine(storm_engine_q88 storm_engine_q88_entry)
    storm_link_static_localized_engine(storm_engine_np2 storm_engine_np2_entry)
else()
    target_link_libraries(storm_engine_np2 PRIVATE storm_common)
    if(WIN32)
        target_link_libraries(storm_engine_np2 PRIVATE winmm)
        set_target_properties(storm_engine_np2 PROPERTIES PREFIX "" OUTPUT_NAME "storm_engine_np2")
    endif()
endif()

# ------------------------------------------------------------------------------
# 11. Desktop Smoke Test Executable (All 11 NEC Systems + STORM Compiler)
# ------------------------------------------------------------------------------

if(MSVC AND CMAKE_SIZEOF_VOID_P EQUAL 8 AND NOT CMAKE_SYSTEM_PROCESSOR MATCHES "ARM64|aarch64")
    set_source_files_properties("src/storm_compiler.cpp" "src/storm_upscaler.cpp" "src/storm_color_lut.cpp" PROPERTIES COMPILE_OPTIONS "/arch:AVX2")
endif()

if(NOT ANDROID)
    add_executable(core_smoke_test tests/core_smoke_test.cpp)
    target_include_directories(core_smoke_test PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/include" "${CMAKE_CURRENT_SOURCE_DIR}/src")
    target_link_libraries(core_smoke_test PRIVATE storm_grafx_core)
endif()
