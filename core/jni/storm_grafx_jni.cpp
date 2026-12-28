#ifdef ANDROID

#include <jni.h>
#include <android/native_window_jni.h>
#include "storm_grafx_core.h"
#include "storm_postprocess.hpp"
#include <algorithm>
#include <cstdio>
#include <cstring>
#include <string>
#include <vector>

namespace storm { std::string vk_last_driver_info(); }

namespace storm {
bool android_audio_start(StormGrafxContext* ctx);
bool android_audio_start_config(StormGrafxContext* ctx, int sample_rate, int latency_ms);
void android_audio_stop();
void android_audio_pause(bool paused);
void android_audio_poll_xrun_recovery();

bool gles_init(const std::string& shader_source);
void gles_resize(int w, int h);
void gles_set_cache_dir(const std::string& cache_dir);
void gles_set_rotation(int deg);
void gles_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
                 int display_mode, float ghosting, float cc_strength, bool is_grayscale, bool integer_scaling);
void gles_destroy();
std::string gles_get_version_string();

bool librashader_is_available();
std::string librashader_status();
void librashader_set_preset(const std::string& path);
void librashader_set_param(const std::string& name, float value);
void librashader_clear_params();
void librashader_force_reload();
void librashader_set_target_fps(float fps);

bool vk_probe_info(std::string& out_device_name, std::string& out_device_api_ver, std::string& out_instance_api_ver);
bool vk_probe_info(std::string& out_device_name, std::string& out_device_api_ver, std::string& out_instance_api_ver,
                   const std::string& custom_driver_path, const std::string& native_lib_dir, const std::string& tmp_dir);
bool vk_probe_telemetry(std::string& out_device_name, std::string& out_device_api_ver, std::string& out_instance_api_ver,
                        uint32_t& out_vendor_id, uint32_t& out_device_id,
                        uint32_t& out_max_samplers, uint32_t& out_max_storage_images);
void vk_set_cache_dir(const std::string& cache_dir);
bool vk_probe_support(std::string& device_name);
bool vk_init(ANativeWindow* window, const std::string& custom_driver_path,
             const std::string& native_lib_dir, const std::string& tmp_dir);
void vk_resize(int w, int h);
bool vk_render(const uint32_t* rgba, int w, int h, int vp_x, int vp_y, int vp_w, int vp_h,
               bool linear_filter, int display_mode, int rotation_deg);
void vk_destroy();
std::string vk_device_name();
}

static jstring safe_new_string_utf(JNIEnv* env, const char* src) {
    if (!src) return env->NewStringUTF("");
    std::string clean;
    const unsigned char* s = reinterpret_cast<const unsigned char*>(src);
    clean.reserve(std::strlen(src));
    while (*s) {
        unsigned char c = *s;
        if (c < 0x80u) {
            clean.push_back(static_cast<char>(c));
            ++s;
        } else if ((c & 0xE0u) == 0xC0u) {
            if (c >= 0xC2u && c <= 0xDFu && (s[1] & 0xC0u) == 0x80u) {
                clean.push_back(static_cast<char>(s[0]));
                clean.push_back(static_cast<char>(s[1]));
                s += 2;
            } else {
                clean.push_back('?');
                ++s;
            }
        } else if ((c & 0xF0u) == 0xE0u) {
            bool ok = (s[1] & 0xC0u) == 0x80u && (s[2] & 0xC0u) == 0x80u;
            if (ok && c == 0xE0u && s[1] < 0xA0u) ok = false;
            if (ok && c == 0xEDu && s[1] > 0x9Fu) ok = false;
            if (ok) {
                clean.push_back(static_cast<char>(s[0]));
                clean.push_back(static_cast<char>(s[1]));
                clean.push_back(static_cast<char>(s[2]));
                s += 3;
            } else {
                clean.push_back('?');
                ++s;
            }
        } else if ((c & 0xF8u) == 0xF0u) {
            bool ok = (c <= 0xF4u) &&
                      (s[1] & 0xC0u) == 0x80u &&
                      (s[2] & 0xC0u) == 0x80u &&
                      (s[3] & 0xC0u) == 0x80u;
            if (ok && c == 0xF0u && s[1] < 0x90u) ok = false;
            if (ok && c == 0xF4u && s[1] > 0x8Fu) ok = false;
            if (ok) {
                clean.push_back(static_cast<char>(s[0]));
                clean.push_back(static_cast<char>(s[1]));
                clean.push_back(static_cast<char>(s[2]));
                clean.push_back(static_cast<char>(s[3]));
                s += 4;
            } else {
                clean.push_back('?');
                ++s;
            }
        } else {
            clean.push_back('?');
            ++s;
        }
    }
    return env->NewStringUTF(clean.c_str());
}

static std::string sanitize_field(const char* src) {
    if (!src) return {};
    std::string out(src);
    for (char& c : out) {
        if (c == '\t' || c == '\n' || c == '\r') c = ' ';
    }
    return out;
}

static jstring format_rom_info(JNIEnv* env, const StormGrafxRomInfo& info) {
    char buf[512];
    std::string title = sanitize_field(info.title);
    std::string code = sanitize_field(info.game_code);
    std::string maker = sanitize_field(info.maker);
    std::string region = sanitize_field(info.region);
    std::string md5 = sanitize_field(info.md5);
    std::string core = sanitize_field(info.active_core);
    std::snprintf(
        buf, sizeof(buf),
        "%d\t%s\t%s\t%s\t%s\t%u\t%s\t%llu\t%u\t%s",
        info.platform,
        title.c_str(),
        code.c_str(),
        maker.c_str(),
        region.c_str(),
        info.crc32,
        md5.c_str(),
        static_cast<unsigned long long>(info.rom_size),
        info.hw_flags,
        core.c_str()
    );
    return safe_new_string_utf(env, buf);
}

static std::string jstr_to_utf8(JNIEnv* env, jstring s) {
    if (!s) return {};
    const char* c = env->GetStringUTFChars(s, nullptr);
    if (!c) return {};
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

extern "C" {

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeVersion(JNIEnv* env, jclass) {
    return env->NewStringUTF(storm_grafx_version());
}

JNIEXPORT jlong JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeCreate(JNIEnv*, jclass) {
    return reinterpret_cast<jlong>(storm_grafx_create());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeDestroy(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_stop();
    storm_grafx_destroy(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeReset(JNIEnv*, jclass, jlong handle) {
    storm_grafx_reset(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeLoadRomFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !path) return -1;
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    if (!cpath) return -1;
    int rc = storm_grafx_load_rom_file(ctx, cpath);
    env->ReleaseStringUTFChars(path, cpath);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeLoadRomBuffer(JNIEnv* env, jclass, jlong handle, jbyteArray data, jstring virtualName) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return -1;
    const char* vname = virtualName ? env->GetStringUTFChars(virtualName, nullptr) : nullptr;
    int rc = storm_grafx_load_rom_buffer(ctx, bytes, static_cast<size_t>(len), vname ? vname : "");
    if (virtualName && vname) env->ReleaseStringUTFChars(virtualName, vname);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeUnloadRom(JNIEnv*, jclass, jlong handle) {
    storm::android_audio_stop();
    storm_grafx_unload_rom(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeInspectRomFile(JNIEnv* env, jclass, jstring path, jint platformHint) {
    if (!path) return nullptr;
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    if (!cpath) return nullptr;
    StormGrafxRomInfo info{};
    int rc = storm_grafx_inspect_rom_file(cpath, platformHint, &info);
    env->ReleaseStringUTFChars(path, cpath);
    if (rc != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeInspectRomBuffer(JNIEnv* env, jclass, jbyteArray data, jstring virtualName, jint platformHint) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return nullptr;
    const char* vname = virtualName ? env->GetStringUTFChars(virtualName, nullptr) : nullptr;
    StormGrafxRomInfo info{};
    int rc = storm_grafx_inspect_rom_buffer(bytes, static_cast<size_t>(len), vname ? vname : "", platformHint, &info);
    if (virtualName && vname) env->ReleaseStringUTFChars(virtualName, vname);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    if (rc != 0) return nullptr;
    return format_rom_info(env, info);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetRomInfo(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return nullptr;
    StormGrafxRomInfo info{};
    if (storm_grafx_get_rom_info(ctx, &info) != 0) return nullptr;
    return format_rom_info(env, info);
}

static bool read_file_bytes_jni(const char* path, std::vector<uint8_t>& out) {
    if (!path) return false;
    FILE* f = std::fopen(path, "rb");
    if (!f) return false;
    if (std::fseek(f, 0, SEEK_END) != 0) {
        std::fclose(f);
        return false;
    }
    long sz = std::ftell(f);
    if (sz <= 0 || std::fseek(f, 0, SEEK_SET) != 0) {
        std::fclose(f);
        return false;
    }
    out.resize(static_cast<size_t>(sz));
    size_t got = std::fread(out.data(), 1, out.size(), f);
    std::fclose(f);
    return got == out.size();
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeApplyPatchFile(
    JNIEnv* env, jclass, jstring romPath, jstring patchPath, jstring outPath
) {
    if (!romPath || !patchPath || !outPath) return -1;
    const char* c_rom = env->GetStringUTFChars(romPath, nullptr);
    const char* c_patch = env->GetStringUTFChars(patchPath, nullptr);
    const char* c_out = env->GetStringUTFChars(outPath, nullptr);
    if (!c_rom || !c_patch || !c_out) {
        if (c_rom) env->ReleaseStringUTFChars(romPath, c_rom);
        if (c_patch) env->ReleaseStringUTFChars(patchPath, c_patch);
        if (c_out) env->ReleaseStringUTFChars(outPath, c_out);
        return -1;
    }
    std::vector<uint8_t> rom_bytes;
    std::vector<uint8_t> patch_bytes;
    int rc = -1;
    if (read_file_bytes_jni(c_rom, rom_bytes) && read_file_bytes_jni(c_patch, patch_bytes)) {
        uint8_t* patched = nullptr;
        size_t patched_size = 0;
        rc = storm_grafx_apply_patch_buffer(
            rom_bytes.data(), rom_bytes.size(),
            patch_bytes.data(), patch_bytes.size(),
            &patched, &patched_size
        );
        if (rc == STORM_OK && patched && patched_size > 0) {
            FILE* out_f = std::fopen(c_out, "wb");
            if (!out_f) {
                rc = -1;
            } else {
                size_t written = std::fwrite(patched, 1, patched_size, out_f);
                std::fclose(out_f);
                if (written != patched_size) rc = -1;
            }
            storm_grafx_free_buffer(patched);
        }
    }
    env->ReleaseStringUTFChars(romPath, c_rom);
    env->ReleaseStringUTFChars(patchPath, c_patch);
    env->ReleaseStringUTFChars(outPath, c_out);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetConfig(
    JNIEnv* env, jclass, jlong handle,
    jint preferredCorePce, jint preferredPlatformHint,
    jboolean enableStormCompiler, jint stormCompilerMode, jint stormCompilerCacheMb,
    jboolean sixButtonPad, jboolean arcadeCardEnabled,
    jint colorCorrectionMode, jint lcdGhosting, jint videoFilter,
    jint audioHighpassMode, jint audioInterpMode, jfloat masterVolume,
    jint runAheadFrames, jboolean rewindEnabled, jint rewindBufferMb, jint rewindInterval,
    jboolean dynamicRateControl, jfloat drcMaxSkew,
    jint pc88Model, jint pc98CpuClockMhz,
    jstring biosDir, jstring saveDir
) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return -1;

    StormGrafxConfig cfg{};
    storm_grafx_get_default_config(&cfg);
    cfg.preferred_core_pce = preferredCorePce;
    cfg.preferred_platform_hint = preferredPlatformHint;
    cfg.enable_storm_compiler = enableStormCompiler ? 1 : 0;
    cfg.storm_compiler_mode = stormCompilerMode;
    cfg.storm_compiler_cache_mb = stormCompilerCacheMb;
    cfg.six_button_pad = sixButtonPad ? 1 : 0;
    cfg.arcade_card_enabled = arcadeCardEnabled ? 1 : 0;
    cfg.color_correction_mode = colorCorrectionMode;
    cfg.lcd_ghosting = lcdGhosting;
    cfg.video_filter = videoFilter;
    cfg.audio_highpass_mode = audioHighpassMode;
    cfg.audio_interp_mode = audioInterpMode;
    cfg.master_volume = masterVolume;
    cfg.run_ahead_frames = runAheadFrames;
    cfg.rewind_enabled = rewindEnabled ? 1 : 0;
    cfg.rewind_buffer_mb = rewindBufferMb;
    cfg.rewind_interval = rewindInterval;
    cfg.dynamic_rate_control = dynamicRateControl ? 1 : 0;
    cfg.drc_max_skew = drcMaxSkew;
    cfg.pc88_model = pc88Model;
    cfg.pc98_cpu_clock_mhz = pc98CpuClockMhz;

    auto copyPath = [&](jstring src, char* dst, size_t cap) {
        if (!src) { dst[0] = '\0'; return; }
        const char* c = env->GetStringUTFChars(src, nullptr);
        std::snprintf(dst, cap, "%s", c ? c : "");
        if (c) env->ReleaseStringUTFChars(src, c);
    };
    copyPath(biosDir, cfg.bios_dir, sizeof(cfg.bios_dir));
    copyPath(saveDir, cfg.save_dir, sizeof(cfg.save_dir));

    return storm_grafx_set_config(ctx, &cfg);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetKeys(JNIEnv*, jclass, jlong handle, jint mask) {
    storm_grafx_set_keys(reinterpret_cast<StormGrafxContext*>(handle), static_cast<uint32_t>(mask));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeRunFrame(JNIEnv*, jclass, jlong handle) {
    int rc = storm_grafx_run_frame(reinterpret_cast<StormGrafxContext*>(handle));
    if (rc == 0) {
        storm::pp_bump_frame_seq();
        storm::android_audio_poll_xrun_recovery();
    }
    return rc;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetFastForward(JNIEnv*, jclass, jlong handle, jfloat mult) {
    storm_grafx_set_fast_forward(reinterpret_cast<StormGrafxContext*>(handle), mult);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetFastForwardMute(JNIEnv*, jclass, jlong handle, jboolean mute) {
    storm_grafx_set_fast_forward_mute(reinterpret_cast<StormGrafxContext*>(handle), mute == JNI_TRUE ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetRewindActive(JNIEnv*, jclass, jlong handle, jboolean active) {
    storm_grafx_set_rewind_active(reinterpret_cast<StormGrafxContext*>(handle), active == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jfloat JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetTargetFps(JNIEnv*, jclass, jlong handle) {
    return storm_grafx_get_target_fps(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT jfloat JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetVideoInfo(JNIEnv* env, jclass, jlong handle, jintArray outWH) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    int w = 0, h = 0;
    float fps = 59.826f;
    if (storm_grafx_get_video_info(ctx, &w, &h, &fps) != 0) return -1.0f;
    if (outWH && env->GetArrayLength(outWH) >= 2) {
        jint buf[2] = {w, h};
        env->SetIntArrayRegion(outWH, 0, 2, buf);
    }
    return fps;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeCopyFrame(JNIEnv* env, jclass, jlong handle, jintArray dstPixels, jint dstStridePx, jint pixelFormat) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !dstPixels) return -1;
    jint* ptr = env->GetIntArrayElements(dstPixels, nullptr);
    if (!ptr) return -1;
    int rc = storm_grafx_copy_frame(ctx, reinterpret_cast<uint32_t*>(ptr), dstStridePx, pixelFormat);
    env->ReleaseIntArrayElements(dstPixels, ptr, 0);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeRewindStep(JNIEnv*, jclass, jlong handle) {
    return storm_grafx_rewind_step(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeRewindAvailableFrames(JNIEnv*, jclass, jlong handle) {
    return storm_grafx_rewind_available_frames(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSaveStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !path) return -1;
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    if (!cpath) return -1;
    int rc = storm_grafx_save_state_file(ctx, cpath);
    env->ReleaseStringUTFChars(path, cpath);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeLoadStateFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !path) return -1;
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    if (!cpath) return -1;
    int rc = storm_grafx_load_state_file(ctx, cpath);
    env->ReleaseStringUTFChars(path, cpath);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSaveSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !path) return -1;
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    if (!cpath) return -1;
    int rc = storm_grafx_save_sram_file(ctx, cpath);
    env->ReleaseStringUTFChars(path, cpath);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeLoadSramFile(JNIEnv* env, jclass, jlong handle, jstring path) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !path) return -1;
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    if (!cpath) return -1;
    int rc = storm_grafx_load_sram_file(ctx, cpath);
    env->ReleaseStringUTFChars(path, cpath);
    return rc;
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeIsSramDirty(JNIEnv*, jclass, jlong handle) {
    return storm_grafx_is_sram_dirty(reinterpret_cast<StormGrafxContext*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeCheatsClear(JNIEnv*, jclass, jlong handle) {
    storm_grafx_cheats_clear(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeCheatAdd(JNIEnv* env, jclass, jlong handle, jstring name, jstring code, jboolean enabled) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !code) return -1;
    const char* cname = name ? env->GetStringUTFChars(name, nullptr) : nullptr;
    const char* ccode = env->GetStringUTFChars(code, nullptr);
    if (!ccode) {
        if (name && cname) env->ReleaseStringUTFChars(name, cname);
        return -1;
    }
    int rc = storm_grafx_cheat_add(ctx, cname ? cname : "Cheat", ccode, enabled ? 1 : 0);
    if (name && cname) env->ReleaseStringUTFChars(name, cname);
    env->ReleaseStringUTFChars(code, ccode);
    return rc;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeReadMemory(JNIEnv* env, jclass, jlong handle, jint region, jint addr, jbyteArray dst) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !dst) return 0;
    jsize len = env->GetArrayLength(dst);
    if (len <= 0) return 0;
    jbyte* buf = env->GetByteArrayElements(dst, nullptr);
    if (!buf) return 0;
    size_t got = storm_grafx_read_memory(ctx, region, static_cast<uint32_t>(addr),
                                        reinterpret_cast<uint8_t*>(buf), static_cast<size_t>(len));
    env->ReleaseByteArrayElements(dst, buf, 0);
    return static_cast<jint>(got);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeComputeRaHash(JNIEnv* env, jclass, jstring path, jint platform) {
    if (!path) return nullptr;
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    if (!cpath) return nullptr;
    char hash[33] = {};
    int rc = storm_grafx_compute_ra_hash(cpath, platform, hash);
    env->ReleaseStringUTFChars(path, cpath);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeComputeRaHashBuffer(JNIEnv* env, jclass, jbyteArray data, jint platform) {
    if (!data) return nullptr;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return nullptr;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return nullptr;
    char hash[33] = {};
    int rc = storm_grafx_compute_ra_hash_buffer(bytes, static_cast<size_t>(len), platform, hash);
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return (rc == 0) ? safe_new_string_utf(env, hash) : nullptr;
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeAudioStart(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return JNI_FALSE;
    return storm::android_audio_start(ctx) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeAudioStop(JNIEnv*, jclass) {
    storm::android_audio_stop();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeAudioPause(JNIEnv*, jclass, jboolean paused) {
    storm::android_audio_pause(paused == JNI_TRUE);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeAudioStartWithConfig(JNIEnv*, jclass, jlong handle, jint sampleRate, jint latencyMs) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    return storm::android_audio_start_config(ctx, static_cast<int>(sampleRate), static_cast<int>(latencyMs)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetAudioStereoPanorama(JNIEnv*, jclass, jlong handle, jint level) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (ctx) storm_grafx_set_audio_stereo_panorama(ctx, static_cast<int>(level));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetTurboSpeed(JNIEnv*, jclass, jlong handle, jint port, jint speedI, jint speedII) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (ctx) storm_grafx_set_turbo_speed(ctx, static_cast<int>(port), static_cast<int>(speedI), static_cast<int>(speedII));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetPc98KeyboardLayout(JNIEnv*, jclass, jlong handle, jint layoutUs) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (ctx) storm_grafx_set_pc98_keyboard_layout(ctx, static_cast<int>(layoutUs));
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGlesInit(JNIEnv* env, jclass, jstring shaderSource) {
    std::string src;
    if (shaderSource) {
        const char* c = env->GetStringUTFChars(shaderSource, nullptr);
        if (c) {
            src = c;
            env->ReleaseStringUTFChars(shaderSource, c);
        }
    }
    return storm::gles_init(src) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGlesResize(JNIEnv*, jclass, jint width, jint height) {
    storm::gles_resize(width, height);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGlesRender(
    JNIEnv*, jclass, jlong handle,
    jint vpX, jint vpY, jint vpW, jint vpH,
    jint displayMode, jfloat ghosting, jfloat ccStrength,
    jboolean isGrayscale, jboolean integerScaling
) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) {
        storm::gles_render(nullptr, 0, 0, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
        return;
    }
    storm::librashader_set_target_fps(storm_grafx_get_target_fps(ctx));
    const bool bypass_cpu_upscale = (storm::pp_get_fsr_mode() != 0) || storm::pp_get_frame_gen() ||
                                    (displayMode == STORM_VIDEO_FILTER_FSR1) || (displayMode == STORM_VIDEO_FILTER_FSR3);
    if (!bypass_cpu_upscale) {
        int uw = 0, uh = 0;
        if (storm_grafx_get_upscaled_size(ctx, &uw, &uh) == 0 && uw > 0 && uh > 0) {
            int raw_w = 0, raw_h = 0;
            storm_grafx_get_video_info(ctx, &raw_w, &raw_h, nullptr);
            if (uw > raw_w || uh > raw_h) {
                static thread_local std::vector<uint32_t> up_buf;
                up_buf.resize(static_cast<size_t>(uw) * static_cast<size_t>(uh));
                int out_w = uw, out_h = uh;
                if (storm_grafx_copy_upscaled_frame(ctx, up_buf.data(), uw, STORM_PIXEL_FORMAT_RGBA8888, &out_w, &out_h) == 0) {
                    storm::gles_render(up_buf.data(), out_w, out_h, vpX, vpY, vpW, vpH,
                                       displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
                    return;
                }
            }
        }
    }
    const uint32_t* raw = nullptr;
    int w = 0, h = 0;
    if (storm_grafx_get_raw_frame_rgba(ctx, &raw, &w, &h) != 0 || !raw) {
        storm::gles_render(nullptr, 0, 0, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
        return;
    }
    storm::gles_render(raw, w, h, vpX, vpY, vpW, vpH, displayMode, ghosting, ccStrength, isGrayscale == JNI_TRUE, integerScaling == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGlesSetRotation(JNIEnv*, jclass, jint rotDeg) {
    storm::gles_set_rotation(rotDeg);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGlesDestroy(JNIEnv*, jclass) {
    storm::gles_destroy();
}

// --- 1.1.0 Upscaling, Performance, RAM Cheat Finder, RetroArch librashader, Vulkan ---

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetUpscale(JNIEnv*, jclass, jlong handle, jint scale, jint mode) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (ctx) storm_grafx_set_upscale(ctx, scale, mode);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetPerformance(JNIEnv*, jclass, jlong handle, jint cpuOverclockPct, jint frameSkip) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (ctx) storm_grafx_set_performance(ctx, cpuOverclockPct, frameSkip);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeWriteMemory(JNIEnv*, jclass, jlong handle, jint region, jint addr, jint value, jint sizeBytes) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return -1;
    uint8_t bytes[4] = {
        static_cast<uint8_t>(value & 0xFF),
        static_cast<uint8_t>((value >> 8) & 0xFF),
        static_cast<uint8_t>((value >> 16) & 0xFF),
        static_cast<uint8_t>((value >> 24) & 0xFF),
    };
    size_t n = (sizeBytes == 2 || sizeBytes == 4) ? static_cast<size_t>(sizeBytes) : 1;
    return storm_grafx_write_memory(ctx, region, static_cast<uint32_t>(addr), bytes, n);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeMemSearchReset(JNIEnv*, jclass, jlong handle, jint region, jint valueSize) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return -1;
    return storm_grafx_mem_search_reset(ctx, region, valueSize);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeMemSearchFilter(JNIEnv*, jclass, jlong handle, jint cmpOp, jint targetValue) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return -1;
    return storm_grafx_mem_search_filter(ctx, cmpOp, static_cast<uint32_t>(targetValue));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeMemSearchGetResults(JNIEnv* env, jclass, jlong handle, jintArray outAddrs, jintArray outVals) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !outAddrs || !outVals) return 0;
    jsize maxN = std::min(env->GetArrayLength(outAddrs), env->GetArrayLength(outVals));
    if (maxN <= 0) return 0;
    std::vector<uint32_t> addrs(static_cast<size_t>(maxN));
    std::vector<uint32_t> vals(static_cast<size_t>(maxN));
    int got = storm_grafx_mem_search_get_results(ctx, addrs.data(), vals.data(), static_cast<int>(maxN));
    if (got > 0) {
        env->SetIntArrayRegion(outAddrs, 0, got, reinterpret_cast<const jint*>(addrs.data()));
        env->SetIntArrayRegion(outVals, 0, got, reinterpret_cast<const jint*>(vals.data()));
    }
    return got;
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeIsLibrashaderAvailable(JNIEnv*, jclass) {
    return storm::librashader_is_available() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetLibrashaderStatus(JNIEnv* env, jclass) {
    return safe_new_string_utf(env, storm::librashader_status().c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetRetroArchShader(JNIEnv* env, jclass, jstring presetPath) {
    std::string p;
    if (presetPath) {
        const char* c = env->GetStringUTFChars(presetPath, nullptr);
        if (c) {
            p = c;
            env->ReleaseStringUTFChars(presetPath, c);
        }
    }
    storm::librashader_set_preset(p);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetRetroArchShaderParam(JNIEnv* env, jclass, jstring name, jfloat value) {
    std::string n;
    if (name) {
        const char* c = env->GetStringUTFChars(name, nullptr);
        if (c) {
            n = c;
            env->ReleaseStringUTFChars(name, c);
        }
    }
    if (!n.empty()) {
        storm::librashader_set_param(n, static_cast<float>(value));
    }
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeClearRetroArchShaderParams(JNIEnv*, jclass) {
    storm::librashader_clear_params();
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeReloadRetroArchShader(JNIEnv*, jclass) {
    storm::librashader_force_reload();
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeIsVulkanSupported(JNIEnv*, jclass) {
    std::string dev;
    return storm::vk_probe_support(dev) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetVulkanDeviceName(JNIEnv* env, jclass) {
    std::string dev;
    storm::vk_probe_support(dev);
    return safe_new_string_utf(env, dev.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetVulkanInfo(JNIEnv* env, jclass) {
    std::string dev, dev_ver, inst_ver;
    if (!storm::vk_probe_info(dev, dev_ver, inst_ver)) {
        return safe_new_string_utf(env, "|||");
    }
    std::string out = dev + "|" + dev_ver + "|" + inst_ver + "|" + storm::vk_last_driver_info();
    return safe_new_string_utf(env, out.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetVulkanInfoWithDriver(
    JNIEnv* env, jclass, jstring customDriverPath, jstring nativeLibDir, jstring tmpDir
) {
    std::string dev, dev_ver, inst_ver;
    if (!storm::vk_probe_info(
            dev, dev_ver, inst_ver,
            jstr_to_utf8(env, customDriverPath),
            jstr_to_utf8(env, nativeLibDir),
            jstr_to_utf8(env, tmpDir))) {
        return safe_new_string_utf(env, "|||");
    }
    std::string out = dev + "|" + dev_ver + "|" + inst_ver + "|" + storm::vk_last_driver_info();
    return safe_new_string_utf(env, out.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetGlesVersion(JNIEnv* env, jclass) {
    return safe_new_string_utf(env, storm::gles_get_version_string().c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetPostProcess(
    JNIEnv*, jclass, jint fsrMode, jfloat rcasSharpness, jint fsrQuality, jboolean frameGenEnabled
) {
    auto& st = storm::post_process_state();
    st.fsr_mode.store(std::clamp(static_cast<int>(fsrMode), 0, 2), std::memory_order_relaxed);
    st.rcas_sharpness.store(std::clamp(static_cast<float>(rcasSharpness), 0.0f, 1.0f), std::memory_order_relaxed);
    st.fsr_quality.store(std::clamp(static_cast<int>(fsrQuality), 0, 5), std::memory_order_relaxed);
    st.frame_gen_enabled.store(frameGenEnabled == JNI_TRUE, std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetFrameGenAlpha(JNIEnv*, jclass, jfloat alpha) {
    auto& st = storm::post_process_state();
    st.frame_gen_alpha.store(std::clamp(static_cast<float>(alpha), 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetDepth3d(JNIEnv*, jclass, jint mode, jfloat strength) {
    auto& st = storm::post_process_state();
    st.depth_3d_mode.store(std::clamp(static_cast<int>(mode), 0, 3), std::memory_order_relaxed);
    st.depth_3d_strength.store(std::clamp(static_cast<float>(strength), 0.0f, 1.0f), std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetDepth3dTilt(JNIEnv*, jclass, jfloat tiltX, jfloat tiltY) {
    auto& st = storm::post_process_state();
    st.depth_tilt_x.store(std::clamp(static_cast<float>(tiltX), -1.0f, 1.0f), std::memory_order_relaxed);
    st.depth_tilt_y.store(std::clamp(static_cast<float>(tiltY), -1.0f, 1.0f), std::memory_order_relaxed);
}

static std::string jstr_to_std_grafx(JNIEnv* env, jstring js) {
    if (!js) return {};
    const char* c = env->GetStringUTFChars(js, nullptr);
    if (!c) return {};
    std::string out(c);
    env->ReleaseStringUTFChars(js, c);
    return out;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGlesSetCacheDir(JNIEnv* env, jclass, jstring cacheDir) {
    storm::gles_set_cache_dir(jstr_to_std_grafx(env, cacheDir));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeVkSetCacheDir(JNIEnv* env, jclass, jstring cacheDir) {
    storm::vk_set_cache_dir(jstr_to_std_grafx(env, cacheDir));
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeVkInit(
    JNIEnv* env, jclass, jobject surface,
    jstring customDriverPath, jstring nativeLibDir, jstring tmpDir
) {
    if (!surface) return JNI_FALSE;
    ANativeWindow* win = ANativeWindow_fromSurface(env, surface);
    if (!win) return JNI_FALSE;
    std::string drv = jstr_to_std_grafx(env, customDriverPath);
    std::string lib_dir = jstr_to_std_grafx(env, nativeLibDir);
    std::string tmp_dir = jstr_to_std_grafx(env, tmpDir);
    bool ok = storm::vk_init(win, drv, lib_dir, tmp_dir);
    ANativeWindow_release(win);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeVkResize(JNIEnv*, jclass, jint width, jint height) {
    storm::vk_resize(width, height);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeVkRender(
    JNIEnv*, jclass, jlong handle,
    jint vpX, jint vpY, jint vpW, jint vpH,
    jboolean linearFilter, jint displayMode, jint rotDeg
) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return JNI_TRUE;
    storm::librashader_set_target_fps(storm_grafx_get_target_fps(ctx));
    const bool bypass_cpu_upscale = (storm::pp_get_fsr_mode() != 0) || storm::pp_get_frame_gen() ||
                                    (displayMode == STORM_VIDEO_FILTER_FSR1) || (displayMode == STORM_VIDEO_FILTER_FSR3);
    if (!bypass_cpu_upscale) {
        int uw = 0, uh = 0;
        if (storm_grafx_get_upscaled_size(ctx, &uw, &uh) == 0 && uw > 0 && uh > 0) {
            int raw_w = 0, raw_h = 0;
            storm_grafx_get_video_info(ctx, &raw_w, &raw_h, nullptr);
            if (uw > raw_w || uh > raw_h) {
                static thread_local std::vector<uint32_t> vk_buf;
                vk_buf.resize(static_cast<size_t>(uw) * static_cast<size_t>(uh));
                int out_w = uw, out_h = uh;
                if (storm_grafx_copy_upscaled_frame(ctx, vk_buf.data(), uw, STORM_PIXEL_FORMAT_RGBA8888, &out_w, &out_h) == 0) {
                    return storm::vk_render(vk_buf.data(), out_w, out_h, vpX, vpY, vpW, vpH,
                                            linearFilter == JNI_TRUE, static_cast<int>(displayMode), rotDeg)
                        ? JNI_TRUE : JNI_FALSE;
                }
            }
        }
    }
    const uint32_t* raw = nullptr;
    int w = 0, h = 0;
    if (storm_grafx_get_raw_frame_rgba(ctx, &raw, &w, &h) == 0 && raw) {
        return storm::vk_render(raw, w, h, vpX, vpY, vpW, vpH,
                                linearFilter == JNI_TRUE, static_cast<int>(displayMode), rotDeg)
            ? JNI_TRUE : JNI_FALSE;
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeVkDestroy(JNIEnv*, jclass) {
    storm::vk_destroy();
}

// --- Device Optimization & NEC Hardware Controls ---

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetOptimizationProfile(JNIEnv*, jclass, jlong handle, jint profile) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (ctx) storm_grafx_set_optimization_profile(ctx, profile);
}

// --- RetroAchievements Hardcore Gatekeeper & Live rcheevos 12.5.0 Runtime ---

namespace {

static jobjectArray make_req_pair(JNIEnv* env, int rc, const char* url, const char* post) {
    if (rc != 0) return nullptr;
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    jobjectArray arr = env->NewObjectArray(2, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    jstring jurl = env->NewStringUTF(url ? url : "");
    jstring jpost = env->NewStringUTF(post ? post : "");
    env->SetObjectArrayElement(arr, 0, jurl);
    env->SetObjectArrayElement(arr, 1, jpost);
    env->DeleteLocalRef(jurl);
    env->DeleteLocalRef(jpost);
    return arr;
}

static jstring poll_event_str(JNIEnv* env, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    StormGrafxRaEvent ev{};
    if (storm_grafx_ra_poll_event(ctx, &ev) != 1) return nullptr;
    std::string fmt = sanitize_field(ev.formatted);
    for (char& c : fmt) {
        if (c == '|') c = '/';
    }
    char buf[256];
    std::snprintf(buf, sizeof(buf), "%d|%u|%d|%d|%s",
                  ev.type, ev.id, ev.value, ev.target, fmt.c_str());
    return safe_new_string_utf(env, buf);
}

static jstring get_rp_str(JNIEnv* env, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    char buf[256] = {};
    int rc = storm_grafx_ra_get_rich_presence(ctx, buf, sizeof(buf));
    return safe_new_string_utf(env, rc < 0 ? "" : buf);
}

static jlongArray get_measured_arr(JNIEnv* env, jlong handle, jint id) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    uint32_t val = 0, target = 0;
    if (storm_grafx_ra_get_achievement_measured(ctx, static_cast<uint32_t>(id), &val, &target) != 0 || target == 0) {
        return nullptr;
    }
    jlongArray arr = env->NewLongArray(2);
    if (!arr) return nullptr;
    jlong vals[2] = { static_cast<jlong>(val), static_cast<jlong>(target) };
    env->SetLongArrayRegion(arr, 0, 2, vals);
    return arr;
}

static jbyteArray serialize_prog_arr(JNIEnv* env, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    int sz = storm_grafx_ra_serialize_progress(ctx, nullptr, 0);
    if (sz <= 0) return nullptr;
    std::vector<uint8_t> buf(static_cast<size_t>(sz));
    int wrote = storm_grafx_ra_serialize_progress(ctx, buf.data(), sz);
    if (wrote <= 0) return nullptr;
    jbyteArray arr = env->NewByteArray(wrote);
    if (!arr) return nullptr;
    env->SetByteArrayRegion(arr, 0, wrote, reinterpret_cast<const jbyte*>(buf.data()));
    return arr;
}

static jint deserialize_prog_arr(JNIEnv* env, jlong handle, jbyteArray data) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx || !data) return -1;
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return -1;
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (!bytes) return -1;
    int rc = storm_grafx_ra_deserialize_progress(ctx, reinterpret_cast<const uint8_t*>(bytes), static_cast<int>(len));
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return rc;
}

} // namespace

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_setHardcoreMode(JNIEnv*, jclass, jlong handle, jboolean enabled) {
    return storm_grafx_set_hardcore_mode(reinterpret_cast<StormGrafxContext*>(handle), enabled == JNI_TRUE ? 1 : 0);
}

JNIEXPORT jboolean JNICALL
Java_ru_stormgames_grafx_NativeCore_isHardcoreMode(JNIEnv*, jclass, jlong handle) {
    return storm_grafx_get_hardcore_mode(reinterpret_cast<StormGrafxContext*>(handle)) != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_raGetLoadedRomHash(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    char hash[33] = {};
    if (storm_grafx_get_loaded_ra_hash(ctx, hash) != 0) return nullptr;
    return env->NewStringUTF(hash);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_raReset(JNIEnv*, jclass, jlong handle) {
    storm_grafx_ra_reset(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_raClearAll(JNIEnv*, jclass, jlong handle) {
    storm_grafx_ra_clear_all(reinterpret_cast<StormGrafxContext*>(handle));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_raActivateAchievement(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr) {
    std::string m = jstr_to_utf8(env, memaddr);
    return storm_grafx_ra_activate_achievement(reinterpret_cast<StormGrafxContext*>(handle), static_cast<uint32_t>(id), m.c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_raDeactivateAchievement(JNIEnv*, jclass, jlong handle, jint id) {
    storm_grafx_ra_deactivate_achievement(reinterpret_cast<StormGrafxContext*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_raActivateLeaderboard(JNIEnv* env, jclass, jlong handle, jint id, jstring memaddr, jstring format) {
    std::string m = jstr_to_utf8(env, memaddr);
    std::string f = jstr_to_utf8(env, format);
    return storm_grafx_ra_activate_leaderboard(reinterpret_cast<StormGrafxContext*>(handle), static_cast<uint32_t>(id), m.c_str(), f.c_str());
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_raDeactivateLeaderboard(JNIEnv*, jclass, jlong handle, jint id) {
    storm_grafx_ra_deactivate_leaderboard(reinterpret_cast<StormGrafxContext*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_raActivateRichPresence(JNIEnv* env, jclass, jlong handle, jstring script) {
    std::string s = jstr_to_utf8(env, script);
    return storm_grafx_ra_activate_rich_presence(reinterpret_cast<StormGrafxContext*>(handle), s.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_raPollEvent(JNIEnv* env, jclass, jlong handle) {
    return poll_event_str(env, handle);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_raGetRichPresence(JNIEnv* env, jclass, jlong handle) {
    return get_rp_str(env, handle);
}

JNIEXPORT jlongArray JNICALL
Java_ru_stormgames_grafx_NativeCore_raGetAchievementMeasured(JNIEnv* env, jclass, jlong handle, jint id) {
    return get_measured_arr(env, handle, id);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_raGetAchievementState(JNIEnv*, jclass, jlong handle, jint id) {
    return storm_grafx_ra_get_achievement_state(reinterpret_cast<StormGrafxContext*>(handle), static_cast<uint32_t>(id));
}

JNIEXPORT jbyteArray JNICALL
Java_ru_stormgames_grafx_NativeCore_raSerializeProgress(JNIEnv* env, jclass, jlong handle) {
    return serialize_prog_arr(env, handle);
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_raDeserializeProgress(JNIEnv* env, jclass, jlong handle, jbyteArray data) {
    return deserialize_prog_arr(env, handle, data);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_grafx_NativeCore_raBuildLoginRequest(JNIEnv* env, jclass, jstring username, jstring password, jstring apiToken) {
    std::string u = jstr_to_utf8(env, username);
    std::string p = jstr_to_utf8(env, password);
    std::string t = jstr_to_utf8(env, apiToken);
    char url[512] = {}, post[1024] = {};
    int rc = storm_grafx_ra_build_login_request(u.c_str(), p.c_str(), t.c_str(), url, sizeof(url), post, sizeof(post));
    return make_req_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_grafx_NativeCore_raBuildStartSessionRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring gameHash, jboolean hardcore) {
    std::string u = jstr_to_utf8(env, username);
    std::string t = jstr_to_utf8(env, apiToken);
    std::string h = jstr_to_utf8(env, gameHash);
    char url[512] = {}, post[1024] = {};
    int rc = storm_grafx_ra_build_start_session_request(u.c_str(), t.c_str(), static_cast<uint32_t>(gameId), h.c_str(),
                                                       hardcore == JNI_TRUE ? 1 : 0, url, sizeof(url), post, sizeof(post));
    return make_req_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_grafx_NativeCore_raBuildAwardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint achievementId, jboolean hardcore, jstring gameHash) {
    std::string u = jstr_to_utf8(env, username);
    std::string t = jstr_to_utf8(env, apiToken);
    std::string h = jstr_to_utf8(env, gameHash);
    char url[512] = {}, post[1024] = {};
    int rc = storm_grafx_ra_build_award_request(u.c_str(), t.c_str(), static_cast<uint32_t>(achievementId),
                                               hardcore == JNI_TRUE ? 1 : 0, h.c_str(), url, sizeof(url), post, sizeof(post));
    return make_req_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_grafx_NativeCore_raBuildLboardRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint lboardId, jint score, jstring gameHash) {
    std::string u = jstr_to_utf8(env, username);
    std::string t = jstr_to_utf8(env, apiToken);
    std::string h = jstr_to_utf8(env, gameHash);
    char url[512] = {}, post[1024] = {};
    int rc = storm_grafx_ra_build_lboard_request(u.c_str(), t.c_str(), static_cast<uint32_t>(lboardId),
                                                static_cast<int32_t>(score), h.c_str(), url, sizeof(url), post, sizeof(post));
    return make_req_pair(env, rc, url, post);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_grafx_NativeCore_raBuildPingRequest(JNIEnv* env, jclass, jstring username, jstring apiToken, jint gameId, jstring richPresence, jstring gameHash, jboolean hardcore) {
    std::string u = jstr_to_utf8(env, username);
    std::string t = jstr_to_utf8(env, apiToken);
    std::string rp = jstr_to_utf8(env, richPresence);
    std::string h = jstr_to_utf8(env, gameHash);
    char url[512] = {}, post[2048] = {};
    int rc = storm_grafx_ra_build_ping_request(u.c_str(), t.c_str(), static_cast<uint32_t>(gameId),
                                              rp.c_str(), h.c_str(), hardcore == JNI_TRUE ? 1 : 0,
                                              url, sizeof(url), post, sizeof(post));
    return make_req_pair(env, rc, url, post);
}


JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetKeysPort(JNIEnv*, jclass, jlong handle, jint port, jint mask) {
    storm_grafx_set_keys_port(reinterpret_cast<StormGrafxContext*>(handle), port, static_cast<uint32_t>(mask));
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetAnalog(JNIEnv*, jclass, jlong handle, jint lx, jint ly, jint rx, jint ry) {
    storm_grafx_set_analog(
        reinterpret_cast<StormGrafxContext*>(handle),
        static_cast<int16_t>(std::clamp<jint>(lx, -32768, 32767)),
        static_cast<int16_t>(std::clamp<jint>(ly, -32768, 32767)),
        static_cast<int16_t>(std::clamp<jint>(rx, -32768, 32767)),
        static_cast<int16_t>(std::clamp<jint>(ry, -32768, 32767))
    );
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSetMouseEnabled(JNIEnv*, jclass, jlong handle, jboolean enabled) {
    storm_grafx_set_mouse_enabled(reinterpret_cast<StormGrafxContext*>(handle), enabled == JNI_TRUE ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSendKey(JNIEnv*, jclass, jlong handle, jint scancode, jboolean pressed) {
    storm_grafx_send_key(reinterpret_cast<StormGrafxContext*>(handle), scancode, pressed == JNI_TRUE ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSendMouse(JNIEnv*, jclass, jlong handle, jint dx, jint dy, jint buttons) {
    storm_grafx_send_mouse(reinterpret_cast<StormGrafxContext*>(handle), dx, dy, static_cast<uint32_t>(buttons));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeSwapMedia(JNIEnv* env, jclass, jlong handle, jint slot, jstring path) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return -1;
    std::string p = jstr_to_utf8(env, path);
    return storm_grafx_swap_media(ctx, slot, p.empty() ? nullptr : p.c_str());
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeCheckBios(JNIEnv* env, jclass, jint platform, jstring biosDir) {
    std::string dir = jstr_to_utf8(env, biosDir);
    char buf[4096] = {};
    storm_grafx_check_bios(platform, dir.c_str(), buf, sizeof(buf));
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetLastError(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return env->NewStringUTF("");
    char buf[512] = {};
    storm_grafx_get_last_error(ctx, buf, sizeof(buf));
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetCompilerStats(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    StormCompilerStats st{};
    storm_grafx_get_compiler_stats(ctx, &st);
    char buf[256];
    std::snprintf(buf, sizeof(buf), "%llu	%llu	%llu	%.4f	%llu	%llu	%d	%d	%s",
                  static_cast<unsigned long long>(st.compiled_blocks),
                  static_cast<unsigned long long>(st.cache_hits),
                  static_cast<unsigned long long>(st.cache_misses),
                  st.fast_dispatch_hit_rate,
                  static_cast<unsigned long long>(st.native_jit_blocks),
                  static_cast<unsigned long long>(st.cache_used_bytes),
                  st.active_mode, st.native_jit_active,
                  sanitize_field(st.backend_name).c_str());
    return safe_new_string_utf(env, buf);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeGetVulkanTelemetry(JNIEnv* env, jclass) {
    std::string dev, dver, iver;
    uint32_t vid = 0, did = 0, msamp = 0, mstor = 0;
    if (!storm::vk_probe_telemetry(dev, dver, iver, vid, did, msamp, mstor)) {
        return env->NewStringUTF("");
    }
    bool is_mali = (vid == 0x13B5u);
    std::string low = dev;
    for (char& c : low) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    bool is_g52 = is_mali && (low.find("g52") != std::string::npos || low.find("g57") != std::string::npos);
    bool is_malisx2 = (low.find("malisx2") != std::string::npos || low.find("panvk") != std::string::npos);
    char buf[512];
    std::snprintf(buf, sizeof(buf), "%s|%s|%s|0x%04X|0x%04X|%d|%d|%d|%u|%u",
                  sanitize_field(dev.c_str()).c_str(), dver.c_str(), iver.c_str(),
                  vid, did, is_mali ? 1 : 0, is_g52 ? 1 : 0, is_malisx2 ? 1 : 0, msamp, mstor);
    return safe_new_string_utf(env, buf);
}


static std::string b2_netplay_jstr(JNIEnv* env, jstring s) {
    if (!s) return "";
    const char* c = env->GetStringUTFChars(s, nullptr);
    if (!c) return "";
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayStartLocal(JNIEnv* env, jclass, jlong handle, jstring gameTitle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    std::string gt = b2_netplay_jstr(env, gameTitle);
    return static_cast<jint>(storm_grafx_netplay_start_local(ctx, gt.c_str()));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayStartLanHost(JNIEnv* env, jclass, jlong handle, jstring gameTitle, jstring roomName, jint tcpPort) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    std::string gt = b2_netplay_jstr(env, gameTitle);
    std::string rn = b2_netplay_jstr(env, roomName);
    return static_cast<jint>(storm_grafx_netplay_start_lan_host(ctx, gt.c_str(), rn.c_str(), static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayStartLanClient(JNIEnv* env, jclass, jlong handle, jstring hostIp, jint tcpPort) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    std::string ip = b2_netplay_jstr(env, hostIp);
    return static_cast<jint>(storm_grafx_netplay_start_lan_client(ctx, ip.c_str(), static_cast<uint16_t>(tcpPort)));
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayStartInternet(JNIEnv* env, jclass, jlong handle, jint mode, jstring roomCode, jint playerSlot, jstring gameTitle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    std::string rc = b2_netplay_jstr(env, roomCode);
    std::string gt = b2_netplay_jstr(env, gameTitle);
    return static_cast<jint>(storm_grafx_netplay_start_internet(ctx, static_cast<int>(mode), rc.c_str(),
                                                            static_cast<int>(playerSlot), gt.c_str(), nullptr, nullptr));
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayDiscoverLan(JNIEnv* env, jclass, jint timeoutMs) {
    StormNetplayLanRoom rooms[16]{};
    int n = storm_grafx_netplay_discover_lan(rooms, 16, static_cast<int>(timeoutMs));
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    jobjectArray arr = env->NewObjectArray(n > 0 ? n : 0, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    for (int i = 0; i < n; ++i) {
        char line[512]{};
        std::snprintf(line, sizeof(line), "%s|%u|%s|%s|%s|%d",
                      rooms[i].host_ip, static_cast<unsigned>(rooms[i].port),
                      rooms[i].room_name, rooms[i].emulator, rooms[i].game_title, rooms[i].player_count);
        env->SetObjectArrayElement(arr, i, safe_new_string_utf(env, line));
    }
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayPushRelayPacket(JNIEnv* env, jclass, jlong handle, jint frame, jint channel,
                               jint playerSlot, jint flags, jbyteArray payload) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    jbyte* ptr = nullptr;
    jsize len = 0;
    if (payload) {
        len = env->GetArrayLength(payload);
        if (len > 0) ptr = env->GetByteArrayElements(payload, nullptr);
    }
    int rc = storm_grafx_netplay_push_relay_packet(ctx, static_cast<uint32_t>(frame), static_cast<uint16_t>(channel),
                                             static_cast<uint8_t>(playerSlot), static_cast<uint8_t>(flags),
                                             reinterpret_cast<const uint8_t*>(ptr),
                                             static_cast<uint16_t>(len > 0 ? len : 0));
    if (ptr) env->ReleaseByteArrayElements(payload, ptr, JNI_ABORT);
    return static_cast<jint>(rc);
}

JNIEXPORT jstring JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayGetStatus(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    StormNetplayStatus st{};
    if (storm_grafx_netplay_get_status(ctx, &st) != 0) return safe_new_string_utf(env, "");
    char buf[384]{};
    std::snprintf(buf, sizeof(buf), "%d|%d|%d|%d|%d|%d|%llu|%llu|%s|%s",
                  st.mode, st.active, st.connected, st.player_slot, st.player_count, st.ping_ms,
                  static_cast<unsigned long long>(st.tx_packets),
                  static_cast<unsigned long long>(st.rx_packets),
                  st.room_code, st.status_text);
    return safe_new_string_utf(env, buf);
}

JNIEXPORT void JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayStop(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    storm_grafx_netplay_stop(ctx);
}

JNIEXPORT jobjectArray JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplayDrainOutbound(JNIEnv* env, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    if (!ctx) return nullptr;
    uint32_t frames[32]{};
    uint16_t channels[32]{};
    uint8_t slots[32]{};
    uint8_t flags[32]{};
    uint32_t masks[32]{};
    int n = storm_grafx_netplay_drain_outbound(ctx, frames, channels, slots, flags, masks, 32);
    if (n <= 0) return nullptr;
    jclass strCls = env->FindClass("java/lang/String");
    if (!strCls || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    jobjectArray arr = env->NewObjectArray(n, strCls, nullptr);
    if (!arr || env->ExceptionCheck()) { env->ExceptionClear(); return nullptr; }
    for (int i = 0; i < n; ++i) {
        char line[96]{};
        std::snprintf(line, sizeof(line), "%u|%u|%u|%u|%u",
                      frames[i], static_cast<unsigned>(channels[i]),
                      static_cast<unsigned>(slots[i]), static_cast<unsigned>(flags[i]), masks[i]);
        env->SetObjectArrayElement(arr, i, safe_new_string_utf(env, line));
    }
    return arr;
}

JNIEXPORT jint JNICALL
Java_ru_stormgames_grafx_NativeCore_nativeNetplaySetRelayInfo(JNIEnv*, jclass, jlong handle, jint playerCount, jint pingMs) {
    auto* ctx = reinterpret_cast<StormGrafxContext*>(handle);
    return static_cast<jint>(storm_grafx_netplay_set_relay_info(ctx, static_cast<int>(playerCount), static_cast<int>(pingMs)));
}

} // extern "C"

#endif // ANDROID
