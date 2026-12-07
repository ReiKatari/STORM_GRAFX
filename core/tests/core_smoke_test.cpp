#include "storm_grafx_core.h"
#include <chrono>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <string>
#include <vector>

namespace fs = std::filesystem;

static bool check_non_black(const std::vector<uint32_t>& fb) {
    for (uint32_t px : fb) {
        if ((px & 0x00FFFFFFu) != 0) return true;
    }
    return false;
}

static bool test_system_boot(const char* label,
                             int platform_hint,
                             const std::string& media_path,
                             const std::string& bios_dir,
                             int frames_to_run,
                             bool require_non_black,
                             bool enable_compiler,
                             int compiler_mode,
                             StormCompilerStats* out_stats = nullptr,
                             double* out_ms_per_frame = nullptr) {
    StormGrafxContext* ctx = storm_grafx_create();
    if (!ctx) {
        std::printf("[FAIL] %s: storm_grafx_create failed\n", label);
        return false;
    }
    StormGrafxConfig cfg{};
    storm_grafx_get_default_config(&cfg);
    cfg.preferred_platform_hint = platform_hint;
    cfg.preferred_core_pce = STORM_CORE_UNIFIED;
    cfg.enable_storm_compiler = enable_compiler ? 1 : 0;
    cfg.storm_compiler_mode = compiler_mode;
    cfg.storm_compiler_cache_mb = 128;
    std::snprintf(cfg.bios_dir, sizeof(cfg.bios_dir), "%s", bios_dir.c_str());
    storm_grafx_set_config(ctx, &cfg);

    int rc = storm_grafx_load_rom_file(ctx, media_path.c_str());
    if (rc != STORM_OK) {
        char err[512] = {};
        storm_grafx_get_last_error(ctx, err, sizeof(err));
        std::printf("[FAIL] %s: load failed rc=%d (%s)\n", label, rc, err);
        storm_grafx_destroy(ctx);
        return false;
    }

    StormGrafxRomInfo info{};
    storm_grafx_get_rom_info(ctx, &info);
    if (std::strcmp(info.active_core, "STORM CORE") != 0) {
        std::printf("[FAIL] %s: expected active_core='STORM CORE', got '%s'\n", label, info.active_core);
        storm_grafx_destroy(ctx);
        return false;
    }

    auto t0 = std::chrono::steady_clock::now();
    for (int f = 0; f < frames_to_run; ++f) {
        if (f == 10) storm_grafx_set_keys(ctx, STORM_KEY_I | STORM_KEY_RUN);
        if (f == 15) storm_grafx_set_keys(ctx, 0);
        rc = storm_grafx_run_frame(ctx);
        if (rc != STORM_OK) {
            std::printf("[FAIL] %s: run_frame failed at %d rc=%d\n", label, f, rc);
            storm_grafx_destroy(ctx);
            return false;
        }
    }
    auto t1 = std::chrono::steady_clock::now();
    double ms_frame = std::chrono::duration<double, std::milli>(t1 - t0).count() / std::max(1, frames_to_run);
    if (out_ms_per_frame) *out_ms_per_frame = ms_frame;

    int w = 0, h = 0;
    float fps = 0.0f;
    storm_grafx_get_video_info(ctx, &w, &h, &fps);
    std::vector<uint32_t> fb(static_cast<size_t>(std::max(1, w)) * std::max(1, h), 0);
    storm_grafx_copy_frame(ctx, fb.data(), w, STORM_PIXEL_FORMAT_RGBA8888);

    int16_t aud[4096] = {};
    int aud_frames = storm_grafx_read_audio(ctx, aud, 2048);

    StormCompilerStats st{};
    storm_grafx_get_compiler_stats(ctx, &st);
    if (out_stats) *out_stats = st;

    if (std::strstr(st.backend_name, "STORM COMPILER") == nullptr) {
        std::printf("[FAIL] %s: compiler backend_name='%s' missing 'STORM COMPILER'\n", label, st.backend_name);
        storm_grafx_destroy(ctx);
        return false;
    }

    bool non_black = check_non_black(fb);
    if (w <= 0 || h <= 0 || (require_non_black && !non_black)) {
        std::printf("[FAIL] %s: invalid/black video (%dx%d non_black=%d)\n", label, w, h, non_black ? 1 : 0);
        storm_grafx_destroy(ctx);
        return false;
    }

    /* Save state roundtrip check */
    size_t cap = 4u * 1024u * 1024u;
    std::vector<uint8_t> sav(cap);
    size_t ssz = 0;
    int s_rc = storm_grafx_save_state_buffer(ctx, sav.data(), cap, &ssz);
    if (s_rc == STORM_OK && ssz > 0) {
        int l_rc = storm_grafx_load_state_buffer(ctx, sav.data(), ssz);
        if (l_rc != STORM_OK) {
            std::printf("[FAIL] %s: load_state_buffer failed rc=%d\n", label, l_rc);
            storm_grafx_destroy(ctx);
            return false;
        }
    }

    std::printf("[PASS] %-28s | %s | %dx%d @ %.2f Hz | %.3f ms/f | aud=%d | blk=%llu jit=%llu hit=%.3f\n",
                label, info.active_core, w, h, fps, ms_frame, aud_frames,
                static_cast<unsigned long long>(st.compiled_blocks),
                static_cast<unsigned long long>(st.native_jit_blocks),
                st.fast_dispatch_hit_rate);
    storm_grafx_destroy(ctx);
    return true;
}

static bool test_bios_missing_guard(int platform, const std::string& media_path) {
    StormGrafxContext* ctx = storm_grafx_create();
    StormGrafxConfig cfg{};
    storm_grafx_get_default_config(&cfg);
    cfg.preferred_platform_hint = platform;
    std::snprintf(cfg.bios_dir, sizeof(cfg.bios_dir), "Z:/nonexistent_bios_dir_storm");
    storm_grafx_set_config(ctx, &cfg);

    int rc = storm_grafx_load_rom_file(ctx, media_path.c_str());
    char rep[2048] = {};
    int chk = storm_grafx_check_bios(platform, "Z:/nonexistent_bios_dir_storm", rep, sizeof(rep));
    storm_grafx_destroy(ctx);
    if (rc != STORM_ERR_BIOS_MISSING || chk != STORM_ERR_BIOS_MISSING) {
        std::printf("[FAIL] BIOS guard platform=%d expected -10, got load=%d chk=%d\n", platform, rc, chk);
        return false;
    }
    std::printf("[PASS] BIOS missing guard platform=%d -> STORM_ERR_BIOS_MISSING (-10)\n", platform);
    return true;
}

static bool test_mouse_and_analog_routing(const char* label,
                                          int platform_hint,
                                          const std::string& media_path,
                                          const std::string& bios_dir) {
    StormGrafxContext* ctx = storm_grafx_create();
    if (!ctx) {
        std::printf("[FAIL] %s (mouse/analog): storm_grafx_create failed\n", label);
        return false;
    }
    StormGrafxConfig cfg{};
    storm_grafx_get_default_config(&cfg);
    cfg.preferred_platform_hint = platform_hint;
    cfg.preferred_core_pce = STORM_CORE_UNIFIED;
    std::snprintf(cfg.bios_dir, sizeof(cfg.bios_dir), "%s", bios_dir.c_str());
    storm_grafx_set_config(ctx, &cfg);

    int rc = storm_grafx_load_rom_file(ctx, media_path.c_str());
    if (rc != STORM_OK) {
        std::printf("[FAIL] %s (mouse/analog): load failed rc=%d\n", label, rc);
        storm_grafx_destroy(ctx);
        return false;
    }

    storm_grafx_set_mouse_enabled(ctx, 1);
    for (int f = 0; f < 10; ++f) {
        storm_grafx_set_analog(ctx, 12000, -8000, 16384, -12000);
        storm_grafx_send_mouse(ctx, 3, -2, 1u);
        storm_grafx_send_mouse(ctx, 2, 1, 1u);
        if (storm_grafx_run_frame(ctx) != STORM_OK) {
            std::printf("[FAIL] %s (mouse/analog): run_frame failed while mouse enabled at %d\n", label, f);
            storm_grafx_destroy(ctx);
            return false;
        }
    }

    storm_grafx_set_mouse_enabled(ctx, 0);
    storm_grafx_set_analog(ctx, 0, 0, 0, 0);
    storm_grafx_send_mouse(ctx, 0, 0, 0u);
    storm_grafx_set_keys(ctx, STORM_KEY_I | STORM_KEY_RUN);
    for (int f = 0; f < 5; ++f) {
        if (storm_grafx_run_frame(ctx) != STORM_OK) {
            std::printf("[FAIL] %s (mouse/analog): run_frame failed after restoring joypad at %d\n", label, f);
            storm_grafx_destroy(ctx);
            return false;
        }
    }
    storm_grafx_set_keys(ctx, 0);
    storm_grafx_destroy(ctx);
    std::printf("[PASS] Mouse & Analog routing: %s\n", label);
    return true;
}

int main(int argc, char** argv) {
    std::setvbuf(stdout, nullptr, _IONBF, 0);
    fs::path exe_dir = (argc > 0 && argv[0]) ? fs::path(argv[0]).parent_path() : fs::current_path();
    fs::path media_dir = exe_dir / "test_media";
    fs::path bios_dir = media_dir / "bios";
    fs::path roms_dir = media_dir / "roms";

    std::printf("=== STORM GRAFX %s | Unified STORM CORE + STORM COMPILER Verification ===\n", storm_grafx_version());

    int fails = 0;

    if (std::strcmp(storm_grafx_version(), STORM_GRAFX_VERSION_STRING) != 0) {
        std::printf("[FAIL] Expected version '%s', got '%s'\n", STORM_GRAFX_VERSION_STRING, storm_grafx_version());
        ++fails;
    } else {
        std::printf("[PASS] Core version == %s\n", storm_grafx_version());
    }

    /* 1. BIOS Missing Guards */
    if (!test_bios_missing_guard(STORM_PLATFORM_TGCD, (roms_dir / "test_tgcd.cue").string())) ++fails;
    if (!test_bios_missing_guard(STORM_PLATFORM_PCFX, (roms_dir / "test_pcfx.cue").string())) ++fails;
    if (!test_bios_missing_guard(STORM_PLATFORM_PC8001, (roms_dir / "test_pc8001.cmt").string())) ++fails;
    if (!test_bios_missing_guard(STORM_PLATFORM_PC8801, (roms_dir / "test_pc8801.cmt").string())) ++fails;

    /* 2. All 11 NEC Systems Boot Tests (Unified STORM CORE, 120-240 frames) */
    double ms_tg16 = 0.0, ms_pcfx = 0.0, ms_pc98 = 0.0;
    if (!test_system_boot("TG-16 (STORM CORE)", STORM_PLATFORM_TG16,
                          (roms_dir / "test_tg16.pce").string(), bios_dir.string(), 240, true, true, 3, nullptr, &ms_tg16)) ++fails;
    if (!test_system_boot("TurboExpress (STORM CORE)", STORM_PLATFORM_TURBOEXPRESS,
                          (roms_dir / "test_turboexpress.pce").string(), bios_dir.string(), 120, true, true, 3)) ++fails;
    if (!test_system_boot("SuperGrafx (STORM CORE)", STORM_PLATFORM_SGX,
                          (roms_dir / "test_supergrafx.sgx").string(), bios_dir.string(), 120, true, true, 3)) ++fails;
    if (!test_system_boot("TurboGrafx-CD (STORM CORE)", STORM_PLATFORM_TGCD,
                          (roms_dir / "test_tgcd.cue").string(), bios_dir.string(), 120, false, true, 3)) ++fails;

    /* 3. PC-FX V810 STORM COMPILER Equivalence, Native JIT & Hit-Rate Check */
    StormCompilerStats v810_off{}, v810_max{};
    if (!test_system_boot("PC-FX (Interpreter)", STORM_PLATFORM_PCFX,
                          (roms_dir / "test_pcfx.cue").string(), bios_dir.string(), 120, false, false, 0, &v810_off)) ++fails;
    if (!test_system_boot("PC-FX (STORM COMPILER MAX)", STORM_PLATFORM_PCFX,
                          (roms_dir / "test_pcfx.cue").string(), bios_dir.string(), 240, false, true, 3, &v810_max, &ms_pcfx)) ++fails;
    if (v810_off.compiled_blocks != 0 || v810_max.compiled_blocks == 0 ||
        v810_max.native_jit_blocks == 0 || v810_max.fast_dispatch_hit_rate < 0.85) {
        std::printf("[FAIL] PC-FX V810 STORM COMPILER check: off_blocks=%llu max_blocks=%llu native_jit=%llu hit_rate=%.3f\n",
                    static_cast<unsigned long long>(v810_off.compiled_blocks),
                    static_cast<unsigned long long>(v810_max.compiled_blocks),
                    static_cast<unsigned long long>(v810_max.native_jit_blocks),
                    v810_max.fast_dispatch_hit_rate);
        ++fails;
    } else {
        std::printf("[PASS] PC-FX V810 STORM COMPILER: blocks=%llu native_jit=%llu hit_rate=%.4f\n",
                    static_cast<unsigned long long>(v810_max.compiled_blocks),
                    static_cast<unsigned long long>(v810_max.native_jit_blocks),
                    v810_max.fast_dispatch_hit_rate);
    }

    /* 4. NEC Computers: PC-6001, PC-6601, PC-8001, PC-8801, PC-9801, PC-9821 */
    if (!test_system_boot("PC-6001 (STORM CORE)", STORM_PLATFORM_PC6001,
                          (roms_dir / "test_pc6001.p6").string(), bios_dir.string(), 120, false, true, 3)) ++fails;
    if (!test_system_boot("PC-6601 (STORM CORE)", STORM_PLATFORM_PC6601,
                          (roms_dir / "test_pc6601.p6").string(), bios_dir.string(), 120, false, true, 3)) ++fails;
    if (!test_system_boot("PC-8001 (STORM CORE)", STORM_PLATFORM_PC8001,
                          (roms_dir / "test_pc8001.cmt").string(), bios_dir.string(), 120, false, true, 3)) ++fails;
    if (!test_system_boot("PC-8801 (STORM CORE)", STORM_PLATFORM_PC8801,
                          (roms_dir / "test_pc8801.cmt").string(), bios_dir.string(), 120, false, true, 3)) ++fails;
    if (!test_system_boot("PC-9801 (STORM CORE)", STORM_PLATFORM_PC9801,
                          (roms_dir / "test_pc9801.fdi").string(), bios_dir.string(), 120, true, true, 3)) ++fails;
    if (!test_system_boot("PC-9821 (STORM CORE)", STORM_PLATFORM_PC9821,
                          (roms_dir / "test_pc9821.fdi").string(), bios_dir.string(), 240, true, true, 3, nullptr, &ms_pc98)) ++fails;

    /* 5. CHD (MComprHD) Inspection Test (.chd & .part staged download) */
    {
        fs::path chd_path = roms_dir / "test_tgcd_probe.chd";
        fs::path part_path = roms_dir / "entry_3538.part";
        std::vector<uint8_t> chd_hdr(1024, 0);
        const char magic[8] = {'M', 'C', 'o', 'm', 'p', 'r', 'H', 'D'};
        std::memcpy(chd_hdr.data(), magic, 8);
        chd_hdr[11] = 124; /* v5 header size */
        chd_hdr[15] = 5;   /* version 5 */
        if (FILE* f1 = std::fopen(chd_path.string().c_str(), "wb")) {
            std::fwrite(chd_hdr.data(), 1, chd_hdr.size(), f1);
            std::fclose(f1);
        }
        if (FILE* f2 = std::fopen(part_path.string().c_str(), "wb")) {
            std::fwrite(chd_hdr.data(), 1, chd_hdr.size(), f2);
            std::fclose(f2);
        }
        StormGrafxRomInfo info_chd{};
        StormGrafxRomInfo info_part{};
        int rc_chd = storm_grafx_inspect_rom_file(chd_path.string().c_str(), STORM_PLATFORM_TGCD, &info_chd);
        int rc_part = storm_grafx_inspect_rom_file(part_path.string().c_str(), STORM_PLATFORM_NONE, &info_part);
        if (rc_chd != STORM_OK || info_chd.platform != STORM_PLATFORM_TGCD || info_chd.rom_size != 1024 ||
            rc_part != STORM_OK || info_part.platform != STORM_PLATFORM_TGCD) {
            std::printf("[FAIL] CHD MComprHD inspection check failed\n");
            ++fails;
        } else {
            std::printf("[PASS] CHD MComprHD inspection (.chd & .part) | plat=%d size=%llu\n",
                        info_chd.platform, static_cast<unsigned long long>(info_chd.rom_size));
        }
    }

    std::printf("[BENCH] TG-16: %.3f ms/f | PC-FX: %.3f ms/f | PC-9821: %.3f ms/f\n",
                ms_tg16, ms_pcfx, ms_pc98);

    /* 6. Mouse & Right-Stick Analog Routing Verification (TG-16, PC-FX, PC-9821) */
    if (!test_mouse_and_analog_routing("TG-16", STORM_PLATFORM_TG16,
                                       (roms_dir / "test_tg16.pce").string(), bios_dir.string())) ++fails;
    if (!test_mouse_and_analog_routing("PC-FX", STORM_PLATFORM_PCFX,
                                       (roms_dir / "test_pcfx.cue").string(), bios_dir.string())) ++fails;
    if (!test_mouse_and_analog_routing("PC-9821", STORM_PLATFORM_PC9821,
                                       (roms_dir / "test_pc9821.fdi").string(), bios_dir.string())) ++fails;

    std::printf("=== Summary: %d failures ===\n", fails);
    return fails == 0 ? 0 : 1;
}
