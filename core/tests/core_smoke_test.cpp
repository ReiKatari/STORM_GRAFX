#include "storm_grafx_core.h"
#include "StormAudioStereoPanorama.hpp"
#include <cmath>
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


// ==================== Step B2 SIMD + TripleBuffer + Netplay Suite ====================
#include "storm_netplay_transport.hpp"
#include <atomic>
#include <chrono>
#include <thread>

namespace {

struct B2RelayCapture {
    std::string room_code;
    uint32_t frame = 0;
    uint16_t channel = 0;
    uint8_t player_slot = 0;
    uint8_t flags = 0;
    std::vector<uint8_t> payload;
    int calls = 0;
};

static int b2_relay_cb(const char* room_code, uint32_t frame, uint16_t channel,
                       uint8_t player_slot, uint8_t flags,
                       const uint8_t* payload, uint16_t payload_len, void* user_data) {
    auto* cap = static_cast<B2RelayCapture*>(user_data);
    if (!cap) return 0;
    cap->room_code = room_code ? room_code : "";
    cap->frame = frame;
    cap->channel = channel;
    cap->player_slot = player_slot;
    cap->flags = flags;
    cap->payload.assign(payload ? payload : nullptr, payload ? (payload + payload_len) : nullptr);
    ++cap->calls;
    return 1;
}

static bool test_b2_optimizations_and_netplay() {
    // 1. SIMD (AVX2 / ARM64 NEON / SSE2) vs Scalar bit-exact parity + throughput
    int hw_simd = 0;
    const char* simd_name = storm_grafx_b2_detect_simd(&hw_simd);
    const int sw = 643;
    const int sh = 479;
    const int px_count = sw * sh;
    std::vector<uint32_t> src(static_cast<size_t>(px_count));
    for (int i = 0; i < px_count; ++i) {
        const uint32_t v = static_cast<uint32_t>(i) * 2654435761u;
        src[static_cast<size_t>(i)] = (v & 0x00FFFFFFu) | ((static_cast<uint32_t>((i * 17) & 0xFF)) << 24);
    }

    std::vector<uint32_t> dst_simd(static_cast<size_t>(px_count), 0);
    std::vector<uint32_t> dst_scalar(static_cast<size_t>(px_count), 0);
    storm_grafx_b2_swizzle_rgba_to_bgra(src.data(), dst_simd.data(), px_count, 1);
    storm_grafx_b2_swizzle_rgba_to_bgra(src.data(), dst_scalar.data(), px_count, 0);
    if (std::memcmp(dst_simd.data(), dst_scalar.data(), static_cast<size_t>(px_count) * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD swizzle bit-exact parity mismatch\n");
        return false;
    }

    // 2x & 4x Nearest scale bit-exact parity
    std::vector<uint32_t> up2_simd(static_cast<size_t>(sw * 2) * (sh * 2), 0);
    std::vector<uint32_t> up2_scalar(static_cast<size_t>(sw * 2) * (sh * 2), 0);
    storm_grafx_b2_upscale_nearest(src.data(), sw, sh, 2, up2_simd.data(), sw * 2, 1);
    storm_grafx_b2_upscale_nearest(src.data(), sw, sh, 2, up2_scalar.data(), sw * 2, 0);
    if (std::memcmp(up2_simd.data(), up2_scalar.data(), up2_simd.size() * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD 2x upscale bit-exact parity mismatch\n");
        return false;
    }

    std::vector<uint32_t> up4_simd(static_cast<size_t>(sw * 4) * (sh * 4), 0);
    std::vector<uint32_t> up4_scalar(static_cast<size_t>(sw * 4) * (sh * 4), 0);
    storm_grafx_b2_upscale_nearest(src.data(), sw, sh, 4, up4_simd.data(), sw * 4, 1);
    storm_grafx_b2_upscale_nearest(src.data(), sw, sh, 4, up4_scalar.data(), sw * 4, 0);
    if (std::memcmp(up4_simd.data(), up4_scalar.data(), up4_simd.size() * sizeof(uint32_t)) != 0) {
        std::printf("[FAIL] B2 SIMD 4x upscale bit-exact parity mismatch\n");
        return false;
    }

    auto t0 = std::chrono::steady_clock::now();
    for (int it = 0; it < 40; ++it) {
        storm_grafx_b2_swizzle_rgba_to_bgra(src.data(), dst_simd.data(), px_count, 1);
    }
    auto t1 = std::chrono::steady_clock::now();
    for (int it = 0; it < 40; ++it) {
        storm_grafx_b2_swizzle_rgba_to_bgra(src.data(), dst_scalar.data(), px_count, 0);
    }
    auto t2 = std::chrono::steady_clock::now();
    const double simd_ms = std::chrono::duration<double, std::milli>(t1 - t0).count();
    const double scal_ms = std::chrono::duration<double, std::milli>(t2 - t1).count();
    std::printf("[PASS] B2 SIMD (%s, hw=%d): 40x %dx%d swizzle simd=%.2fms scalar=%.2fms, 2x/4x bit-exact\n",
                simd_name ? simd_name : "?", hw_simd, sw, sh, simd_ms, scal_ms);

    // 2. StormTripleBuffer lock-free producer/consumer integrity
    struct TestFrame {
        uint32_t seq = 0;
        uint32_t data[64]{};
    };
    storm::StormTripleBuffer<TestFrame> tb;
    tb.reset();
    TestFrame* out_ptr = nullptr;
    if (tb.try_acquire_read(&out_ptr)) {
        std::printf("[FAIL] B2 StormTripleBuffer: expected empty after reset\n");
        return false;
    }
    std::atomic<bool> prod_done{false};
    std::atomic<bool> tb_ok{true};
    std::thread producer([&]() {
        for (uint32_t s = 1; s <= 4000; ++s) {
            TestFrame& wslot = tb.begin_write();
            wslot.seq = s;
            for (int k = 0; k < 64; ++k) wslot.data[k] = s ^ static_cast<uint32_t>(k * 131);
            tb.publish_write();
        }
        prod_done.store(true, std::memory_order_release);
    });
    uint32_t last_seq = 0;
    uint32_t reads = 0;
    while (true) {
        TestFrame* f = nullptr;
        if (tb.try_acquire_read(&f)) {
            if (!f || f->seq <= last_seq) {
                tb_ok.store(false, std::memory_order_release);
                break;
            }
            for (int k = 0; k < 64; ++k) {
                if (f->data[k] != (f->seq ^ static_cast<uint32_t>(k * 131))) {
                    tb_ok.store(false, std::memory_order_release);
                    break;
                }
            }
            last_seq = f->seq;
            ++reads;
        } else if (prod_done.load(std::memory_order_acquire)) {
            break;
        } else {
            std::this_thread::yield();
        }
    }
    producer.join();
    if (!tb_ok.load() || last_seq == 0 || reads == 0) {
        std::printf("[FAIL] B2 StormTripleBuffer integrity failed (last_seq=%u, reads=%u)\n", last_seq, reads);
        return false;
    }
    std::printf("[PASS] B2 StormTripleBuffer: 4000 frames published, %u torn-free reads (last_seq=%u)\n", reads, last_seq);

    // 3. StormNetplayTransport 3-mode + Local-over-Internet C API tests
    StormGrafxContext* host = storm_grafx_create();
    StormGrafxContext* cli = storm_grafx_create();
    if (!host || !cli) {
        if (host) storm_grafx_destroy(host);
        if (cli) storm_grafx_destroy(cli);
        std::printf("[FAIL] B2 Netplay context creation failed\n");
        return false;
    }

    // 3a. Local loopback
    if (storm_grafx_netplay_start_local(host, "B2 Loopback") != 0) {
        std::printf("[FAIL] B2 Netplay local start failed\n");
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    StormNetplayStatus st{};
    if (storm_grafx_netplay_get_status(host, &st) != 0 || st.mode != STORM_NETPLAY_MODE_LOCAL || !st.connected) {
        std::printf("[FAIL] B2 Netplay local status invalid\n");
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    storm_grafx_netplay_send_input(host, 42u, 0u, 0x00A5u);
    uint32_t rf = 0, rm = 0;
    uint8_t rs = 0;
    if (storm_grafx_netplay_poll_input(host, &rf, &rs, &rm) != 1 || rf != 42u || rs != 0u || rm != 0x00A5u) {
        std::printf("[FAIL] B2 Netplay local loopback input mismatch\n");
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    storm_grafx_netplay_stop(host);

    // 3b. Real TCP LAN host <-> client on 127.0.0.1
    const uint16_t tcp_port = 54385;
    if (storm_grafx_netplay_start_lan_host(host, "B2 LAN Game", "TestRoom", tcp_port) != 0) {
        std::printf("[FAIL] B2 Netplay LAN host start failed on port %u\n", tcp_port);
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    if (storm_grafx_netplay_start_lan_client(cli, "127.0.0.1", tcp_port) != 0) {
        std::printf("[FAIL] B2 Netplay LAN client connect failed on port %u\n", tcp_port);
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    bool lan_connected = false;
    for (int w = 0; w < 100; ++w) {
        storm_grafx_netplay_get_status(host, &st);
        if (st.connected && st.player_count >= 2) { lan_connected = true; break; }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    if (!lan_connected) {
        std::printf("[FAIL] B2 Netplay LAN host did not observe client connection\n");
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    storm_grafx_netplay_send_input(host, 0x00123456u, 0u, 0x1234u);
    storm_grafx_netplay_send_input(cli, 0x00234567u, 1u, 0x5678u);
    bool got_cli_rx = false, got_host_rx = false;
    for (int w = 0; w < 100 && (!got_cli_rx || !got_host_rx); ++w) {
        if (!got_cli_rx && storm_grafx_netplay_poll_input(cli, &rf, &rs, &rm) == 1) {
            if (rf == 0x00123456u && rs == 0u && rm == 0x1234u) got_cli_rx = true;
        }
        if (!got_host_rx && storm_grafx_netplay_poll_input(host, &rf, &rs, &rm) == 1) {
            if (rf == 0x00234567u && rs == 1u && rm == 0x5678u) got_host_rx = true;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(5));
    }
    storm_grafx_netplay_stop(cli);
    storm_grafx_netplay_stop(host);
    if (!got_cli_rx || !got_host_rx) {
        std::printf("[FAIL] B2 Netplay LAN TCP exchange failed (cli_rx=%d host_rx=%d)\n", got_cli_rx ? 1 : 0, got_host_rx ? 1 : 0);
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }

    // 3c. Local-over-Internet relay callback + push_relay_packet roundtrip
    B2RelayCapture cap{};
    if (storm_grafx_netplay_start_internet(host, STORM_NETPLAY_MODE_LOCAL_NET_HOST, "STORM99", 0, "B2 Tunnel", b2_relay_cb, &cap) != 0 ||
        storm_grafx_netplay_start_internet(cli, STORM_NETPLAY_MODE_LOCAL_NET_CLIENT, "STORM99", 1, "B2 Tunnel", nullptr, nullptr) != 0) {
        std::printf("[FAIL] B2 Netplay Internet/Local-over-Internet start failed\n");
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    storm_grafx_netplay_set_relay_info(host, 2, 18);
    storm_grafx_netplay_send_input(host, 777u, 0u, 0xCAFEu);
    if (cap.calls != 1 || cap.room_code != "STORM99" || cap.frame != 777u || cap.payload.size() != 4) {
        std::printf("[FAIL] B2 Netplay relay callback capture invalid\n");
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    storm_grafx_netplay_push_relay_packet(cli, cap.frame, cap.channel, cap.player_slot, cap.flags,
                                     cap.payload.data(), static_cast<uint16_t>(cap.payload.size()));
    if (storm_grafx_netplay_poll_input(cli, &rf, &rs, &rm) != 1 || rf != 777u || rs != 0u || rm != 0xCAFEu) {
        std::printf("[FAIL] B2 Netplay relay push/poll roundtrip failed\n");
        storm_grafx_destroy(host); storm_grafx_destroy(cli);
        return false;
    }
    storm_grafx_netplay_stop(cli);
    storm_grafx_netplay_stop(host);
    storm_grafx_destroy(cli);
    storm_grafx_destroy(host);
    std::printf("[PASS] B2 Netplay (Local loopback + 32-bit frame TCP LAN 127.0.0.1:%u + Local-over-Internet relay)\n", tcp_port);
    return true;
}

static bool test_wave1_regressions(const fs::path& media_dir,
                                   const fs::path& bios_dir,
                                   const fs::path& roms_dir) {
    /* 1. WSOLA > 2x Fast-Forward Stress + Lock-Free SPSC Audio Consumer */
    {
        StormGrafxContext* ctx = storm_grafx_create();
        if (!ctx) return false;
        StormGrafxConfig cfg{};
        storm_grafx_get_default_config(&cfg);
        cfg.preferred_platform_hint = STORM_PLATFORM_TG16;
        std::snprintf(cfg.bios_dir, sizeof(cfg.bios_dir), "%s", bios_dir.string().c_str());
        storm_grafx_set_config(ctx, &cfg);
        if (storm_grafx_load_rom_file(ctx, (roms_dir / "test_tg16.pce").string().c_str()) != STORM_OK) {
            std::printf("[FAIL] Wave1 WSOLA: failed to load test_tg16.pce\n");
            storm_grafx_destroy(ctx);
            return false;
        }

        std::atomic<bool> stop_audio{false};
        std::atomic<uint64_t> total_consumed{0};
        std::thread audio_consumer([&]() {
            int16_t buf[1024]{};
            while (!stop_audio.load(std::memory_order_acquire)) {
                int got = storm_grafx_read_audio(ctx, buf, 512);
                if (got > 0) total_consumed.fetch_add(static_cast<uint64_t>(got), std::memory_order_relaxed);
                int q = storm_grafx_get_audio_queued_frames(ctx);
                storm_grafx_set_audio_buffer_level(ctx, static_cast<float>(q) / 4096.0f);
                std::this_thread::yield();
            }
        });

        const float speeds[] = {1.0f, 1.5f, 2.0f, 3.0f, 4.0f, 8.0f, 16.0f, 1.0f};
        for (float spd : speeds) {
            storm_grafx_set_fast_forward(ctx, spd);
            for (int f = 0; f < 12; ++f) {
                if (storm_grafx_run_frame(ctx) != STORM_OK) {
                    stop_audio.store(true, std::memory_order_release);
                    audio_consumer.join();
                    std::printf("[FAIL] Wave1 WSOLA: run_frame failed at %.1fx\n", spd);
                    storm_grafx_destroy(ctx);
                    return false;
                }
            }
        }
        stop_audio.store(true, std::memory_order_release);
        audio_consumer.join();
        if (total_consumed.load() == 0) {
            std::printf("[FAIL] Wave1 WSOLA/SPSC: consumer read 0 audio frames\n");
            storm_grafx_destroy(ctx);
            return false;
        }
        storm_grafx_destroy(ctx);
        std::printf("[PASS] Wave1 WSOLA 1x..16x + Lock-Free SPSC Audio (%llu frames consumed, 0 crashes)\n",
                    static_cast<unsigned long long>(total_consumed.load()));
    }

    /* 2. Platform 12 (PC Engine) & Platform 13 (PC Engine CD) BIOS Guard + Boot */
    {
        char rep[1024] = {};
        if (storm_grafx_check_bios(STORM_PLATFORM_PC_ENGINE, "Z:/nonexistent_bios_dir_storm", rep, sizeof(rep)) != STORM_OK) {
            std::printf("[FAIL] Wave1 Platform 12 (PC_ENGINE) unexpectedly required BIOS\n");
            return false;
        }
        if (storm_grafx_check_bios(STORM_PLATFORM_PC_ENGINE_CD, "Z:/nonexistent_bios_dir_storm", rep, sizeof(rep)) != STORM_ERR_BIOS_MISSING) {
            std::printf("[FAIL] Wave1 Platform 13 (PC_ENGINE_CD) did not fail on missing BIOS\n");
            return false;
        }
        if (storm_grafx_check_bios(STORM_PLATFORM_PC_ENGINE_CD, bios_dir.string().c_str(), rep, sizeof(rep)) != STORM_OK) {
            std::printf("[FAIL] Wave1 Platform 13 (PC_ENGINE_CD) failed with valid bios_dir\n");
            return false;
        }
        if (!test_system_boot("PC Engine (Plat 12)", STORM_PLATFORM_PC_ENGINE,
                              (roms_dir / "test_tg16.pce").string(), bios_dir.string(), 60, true, true, 3)) {
            return false;
        }
        if (!test_system_boot("PC Engine CD (Plat 13)", STORM_PLATFORM_PC_ENGINE_CD,
                              (roms_dir / "test_tgcd.cue").string(), bios_dir.string(), 60, false, true, 3)) {
            return false;
        }
    }

    /* 3. 5P Multitap, Held-Only 3-Pos Turbo, Core Cheats, Full RAM Search, Atomic Saves, IPS Patch, Enums */
    {
        StormGrafxContext* ctx = storm_grafx_create();
        if (!ctx) return false;
        StormGrafxConfig cfg{};
        storm_grafx_get_default_config(&cfg);
        cfg.preferred_platform_hint = STORM_PLATFORM_TG16;
        cfg.color_correction_mode = STORM_COLOR_CORRECTION_PC98_AMBER;
        std::snprintf(cfg.bios_dir, sizeof(cfg.bios_dir), "%s", bios_dir.string().c_str());
        storm_grafx_set_config(ctx, &cfg);

        if (storm_grafx_load_rom_file(ctx, (roms_dir / "test_tg16.pce").string().c_str()) != STORM_OK) {
            storm_grafx_destroy(ctx);
            return false;
        }
        StormGrafxRomInfo info_before{};
        storm_grafx_get_rom_info(ctx, &info_before);

        /* 5-player multitap + 3-position held-only turbo + overclock */
        storm_grafx_set_performance(ctx, 150, 0);
        for (int p = 0; p < 5; ++p) {
            storm_grafx_set_turbo_speed(ctx, p, STORM_TURBO_MED, STORM_TURBO_HIGH);
            storm_grafx_set_keys_port(ctx, p, STORM_KEY_I | STORM_KEY_TURBO_I | STORM_KEY_TURBO_II);
        }
        storm_grafx_run_frame(ctx);
        for (int p = 0; p < 5; ++p) storm_grafx_set_keys_port(ctx, p, 0);

        /* Core RAM Cheat + Full RAM Search */
        storm_grafx_cheats_clear(ctx);
        if (storm_grafx_cheat_add(ctx, "TestWRAM", "00000010:5A", 1) != STORM_OK) {
            std::printf("[FAIL] Wave1 Cheat add failed\n");
            storm_grafx_destroy(ctx);
            return false;
        }
        storm_grafx_run_frame(ctx);
        uint8_t val = 0;
        storm_grafx_read_memory(ctx, STORM_MEM_WRAM, 0x10, &val, 1);
        if (val != 0x5Au) {
            std::printf("[FAIL] Wave1 Core RAM cheat expected 0x5A at WRAM[0x10], got 0x%02X\n", val);
            storm_grafx_destroy(ctx);
            return false;
        }
        if (storm_grafx_mem_search_reset(ctx, STORM_MEM_WRAM, 1) <= 0) {
            std::printf("[FAIL] Wave1 mem_search_reset failed\n");
            storm_grafx_destroy(ctx);
            return false;
        }
        int matches = storm_grafx_mem_search_filter(ctx, STORM_SEARCH_EQ, 0x5Au);
        uint32_t addrs[64]{}, vals[64]{};
        int got_res = storm_grafx_mem_search_get_results(ctx, addrs, vals, 64);
        bool found_10 = false;
        for (int i = 0; i < got_res; ++i) {
            if (addrs[i] == 0x10u && vals[i] == 0x5Au) { found_10 = true; break; }
        }
        if (matches <= 0 || !found_10) {
            std::printf("[FAIL] Wave1 mem_search failed to locate cheated WRAM[0x10]=0x5A (matches=%d)\n", matches);
            storm_grafx_destroy(ctx);
            return false;
        }
        storm_grafx_cheats_clear(ctx);

        /* UpscaleMode 0..11 alignment sweep */
        const int modes[] = {
            STORM_UPSCALE_NONE, STORM_UPSCALE_XBRZ, STORM_UPSCALE_SCALE_EPX, STORM_UPSCALE_MMPX,
            STORM_UPSCALE_LCD_HD, STORM_UPSCALE_CRT_HD, STORM_UPSCALE_SCALE3X,
            STORM_UPSCALE_XBRZ_2X, STORM_UPSCALE_XBRZ_3X, STORM_UPSCALE_XBRZ_4X,
            STORM_UPSCALE_FSR1_EASU, STORM_UPSCALE_FSR3_SHARP
        };
        for (int m : modes) {
            storm_grafx_set_upscale(ctx, 2, m);
            int uw = 0, uh = 0;
            storm_grafx_get_upscaled_size(ctx, &uw, &uh);
            if (uw <= 0 || uh <= 0) {
                std::printf("[FAIL] Wave1 UpscaleMode %d invalid size %dx%d\n", m, uw, uh);
                storm_grafx_destroy(ctx);
                return false;
            }
            std::vector<uint32_t> upbuf(static_cast<size_t>(uw) * static_cast<size_t>(uh), 0);
            int ow = 0, oh = 0;
            if (storm_grafx_copy_upscaled_frame(ctx, upbuf.data(), uw, STORM_PIXEL_FORMAT_RGBA8888, &ow, &oh) != STORM_OK) {
                std::printf("[FAIL] Wave1 copy_upscaled_frame failed for mode %d\n", m);
                storm_grafx_destroy(ctx);
                return false;
            }
        }
        storm_grafx_set_upscale(ctx, 1, STORM_UPSCALE_NONE);

        /* Atomic .tmp SaveState & SRAM write check */
        fs::path tmp_dir = media_dir / "wave1_tmp";
        std::error_code ec;
        fs::create_directories(tmp_dir, ec);
        fs::path st_path = tmp_dir / "atomic_test.st0";
        fs::path sr_path = tmp_dir / "atomic_test.srm";
        if (storm_grafx_save_state_file(ctx, st_path.string().c_str()) != STORM_OK || !fs::exists(st_path)) {
            std::printf("[FAIL] Wave1 atomic save_state_file failed\n");
            storm_grafx_destroy(ctx);
            return false;
        }
        if (fs::exists(st_path.string() + ".tmp")) {
            std::printf("[FAIL] Wave1 atomic save left .tmp file behind\n");
            storm_grafx_destroy(ctx);
            return false;
        }
        storm_grafx_save_sram_file(ctx, sr_path.string().c_str());

        /* IPS Soft Patch File Test (GRAFX-056) */
        fs::path ips_path = tmp_dir / "test_patch.ips";
        {
            const uint8_t ips_bytes[] = {
                'P','A','T','C','H',
                0x00, 0x00, 0x20, /* offset 0x20 */
                0x00, 0x04,       /* length 4 */
                0xDE, 0xAD, 0xBE, 0xEF,
                'E','O','F'
            };
            if (FILE* f = std::fopen(ips_path.string().c_str(), "wb")) {
                std::fwrite(ips_bytes, 1, sizeof(ips_bytes), f);
                std::fclose(f);
            }
        }
        if (storm_grafx_apply_patch_file(ctx, ips_path.string().c_str()) != STORM_OK) {
            std::printf("[FAIL] Wave1 storm_grafx_apply_patch_file failed\n");
            storm_grafx_destroy(ctx);
            return false;
        }
        StormGrafxRomInfo info_after{};
        storm_grafx_get_rom_info(ctx, &info_after);
        if (info_after.crc32 == info_before.crc32) {
            std::printf("[FAIL] Wave1 IPS patch did not change ROM CRC32 (0x%08X)\n", info_after.crc32);
            storm_grafx_destroy(ctx);
            return false;
        }
        if (storm_grafx_run_frame(ctx) != STORM_OK) {
            std::printf("[FAIL] Wave1 run_frame after IPS patch failed\n");
            storm_grafx_destroy(ctx);
            return false;
        }
        storm_grafx_destroy(ctx);

        /* RetroAchievements PCE-CD Disc Hashing (rcheevos without RC_HASH_NO_DISC) */
        fs::path ra_bin = tmp_dir / "ra_pcecd_test.bin";
        fs::path ra_cue = tmp_dir / "ra_pcecd_test.cue";
        {
            std::vector<uint8_t> disc(4u * 2048u, 0);
            /* Sector 1 header for rc_hash_pce_cd */
            uint8_t* s1 = disc.data() + 2048u;
            s1[0] = 0; s1[1] = 0; s1[2] = 2; /* boot program starts at sector 2 */
            s1[3] = 2;                       /* 2 sectors to hash */
            std::memcpy(s1 + 32, "PC Engine CD-ROM SYSTEM", 23);
            std::memcpy(s1 + 106, "STORM GRAFX TEST DISC ", 22);
            for (size_t i = 0; i < 4096; ++i) disc[4096u + i] = static_cast<uint8_t>((i * 37u) ^ 0x5Au);
            if (FILE* f = std::fopen(ra_bin.string().c_str(), "wb")) {
                std::fwrite(disc.data(), 1, disc.size(), f);
                std::fclose(f);
            }
            if (FILE* f = std::fopen(ra_cue.string().c_str(), "wb")) {
                const char* cue_txt = "FILE \"ra_pcecd_test.bin\" BINARY\n  TRACK 01 MODE1/2048\n    INDEX 01 00:00:00\n";
                std::fwrite(cue_txt, 1, std::strlen(cue_txt), f);
                std::fclose(f);
            }
        }
        char ra_hash[33] = {};
        int ra_rc = storm_grafx_compute_ra_hash(ra_cue.string().c_str(), STORM_PLATFORM_PC_ENGINE_CD, ra_hash);
        fs::remove_all(tmp_dir, ec);
        if (ra_rc != STORM_OK || std::strlen(ra_hash) != 32) {
            std::printf("[FAIL] Wave1 RA PCE-CD disc hash failed (rc=%d hash='%s')\n", ra_rc, ra_hash);
            return false;
        }
        std::printf("[PASS] Wave1 5P Multitap + Turbo + Cheats + MemSearch + AtomicSave + Enums(0..11) + IPS(0x%08X->0x%08X) + RA-CD(%s)\n",
                    info_before.crc32, info_after.crc32, ra_hash);
    }

    return true;
}

} // namespace

int main(int argc, char** argv) {
    std::setvbuf(stdout, nullptr, _IONBF, 0);
    fs::path exe_dir = (argc > 0 && argv[0]) ? fs::path(argv[0]).parent_path() : fs::current_path();
    fs::path media_dir = exe_dir / "test_media";
    fs::path bios_dir = media_dir / "bios";
    fs::path roms_dir = media_dir / "roms";

    std::printf("=== STORM GRAFX %s | Unified STORM CORE + STORM COMPILER Verification ===\n", storm_grafx_version());

    int fails = 0;

    if (std::strcmp(storm_grafx_version(), "1.10.15") != 0 ||
        std::strcmp(storm_grafx_version(), STORM_GRAFX_VERSION_STRING) != 0) {
        std::printf("[FAIL] Expected version '1.10.15', got '%s'\n", storm_grafx_version());
        ++fails;
    } else {
        std::printf("[PASS] Core version == %s\n", storm_grafx_version());
    }

    // E319 Stereo Panorama DSP: L0 bit-exact + monotonic separation L1 < L3 < L6 < L12
    {
        auto measure_sep = [](int level) -> double {
            std::vector<int16_t> buf(2048 * 2);
            for (size_t i = 0; i < 2048; ++i) {
                const float s = 0.4f * std::sin(6.2831853f * 440.0f * static_cast<float>(i) / 48000.0f);
                const int16_t v = static_cast<int16_t>(s * 32767.0f);
                buf[i * 2] = v;
                buf[i * 2 + 1] = v;
            }
            const auto orig = buf;
            storm::audio::storm_apply_stereo_panorama_s16(buf.data(), 2048, level);
            if (level == 0) return (buf == orig) ? 0.0 : 999.0;
            double acc = 0.0;
            for (size_t i = 512; i < 2048; ++i) {
                acc += std::fabs(static_cast<double>(buf[i * 2]) - static_cast<double>(buf[i * 2 + 1]));
            }
            return acc / 1536.0;
        };
        const double l0 = measure_sep(0), l1 = measure_sep(1), l3 = measure_sep(3), l6 = measure_sep(6), l12 = measure_sep(12);
        if (l0 != 0.0 || !(l1 > 0.0 && l1 < l3 && l3 < l6 && l6 < l12)) {
            std::printf("[FAIL] E319 StereoPanorama check failed: L0=%.2f L1=%.2f L3=%.2f L6=%.2f L12=%.2f\n", l0, l1, l3, l6, l12);
            ++fails;
        } else {
            std::printf("[PASS] E319 StereoPanorama monotonic (L0=0, L1=%.1f < L3=%.1f < L6=%.1f < L12=%.1f)\n", l1, l3, l6, l12);
        }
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

    if (!test_b2_optimizations_and_netplay()) ++fails;
    if (!test_wave1_regressions(media_dir, bios_dir, roms_dir)) ++fails;
    std::printf("=== Summary: %d failures ===\n", fails);
    return fails == 0 ? 0 : 1;
}
