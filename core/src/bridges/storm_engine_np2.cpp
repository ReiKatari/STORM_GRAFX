#include "storm_engine_api.h"
#include "storm_libretro_host.hpp"
#include "../storm_compiler.hpp"
#include "../storm_bios.hpp"

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <string>

namespace fs = std::filesystem;

namespace {

struct Np2kaiInstance {
    storm_lr::HostState host;
    storm::StormCompilerEngine compiler;
    bool initialized = false;
};

static StormEngineInstance* np2_create(const StormEngineCallbacks* cb, void* user) {
    auto* inst = new Np2kaiInstance();
    if (cb) inst->host.cb = *cb;
    inst->host.user = user;
    inst->host.cfg = {};
    inst->host.options["np2kai_model"] = "PC-9801VX";
    inst->host.options["np2kai_keyboard"] = "Us";
    inst->host.options["np2kai_async_cpu"] = "OFF";
    inst->host.options["np2kai_usefmgen"] = "OFF";
    inst->host.options["np2kai_joymode"] = "Arrows";
    inst->host.options["np2kai_joynp2menu"] = "OFF";
    inst->host.options["np2kai_inputmouse"] = "ON";
    inst->host.options["np2kai_stick2mouse"] = "OFF";
    inst->host.options["np2kai_PEGC"] = "OFF";
    inst->host.options["np2kai_SNDboard"] = "PC9801-86";
    inst->host.options["np2kai_cpu_feature"] = "Intel 80386";
    inst->host.options["np2kai_clk_mult"] = "5";
    inst->host.options["np2kai_ExMemory"] = "8";
    inst->host.options["np2kai_usecdecc"] = "OFF";
    inst->host.options["np2kai_FastMC"] = "ON";
    inst->compiler.configure(1, STORM_COMPILER_AUTO, 128, "STORM COMPILER (IA32)");
    return reinterpret_cast<StormEngineInstance*>(inst);
}

static void np2_destroy(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst) return;
    storm_lr::active_host() = &inst->host;
    if (inst->host.loaded) retro_unload_game();
    if (inst->initialized) retro_deinit();
    storm_lr::active_host() = nullptr;
    delete inst;
}

static void np2_configure(StormEngineInstance* h, const StormGrafxConfig* cfg, int platform) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !cfg) return;
    inst->host.cfg = *cfg;
    inst->host.platform = platform;
    std::string clk_mult_86 = "5";
    std::string clk_mult_21 = "6";
    if (cfg->pc98_cpu_clock_mhz > 0 && cfg->pc98_cpu_clock_mhz != 25) {
        int m = std::clamp(cfg->pc98_cpu_clock_mhz / 2, 4, 16);
        clk_mult_86 = std::to_string(m);
        clk_mult_21 = std::to_string(m);
    }
    if (platform == STORM_PLATFORM_PC9821) {
        inst->host.options["np2kai_PEGC"] = "ON";
        inst->host.options["np2kai_cpu_feature"] = "Intel i486DX";
        inst->host.options["np2kai_clk_mult"] = clk_mult_21;
        inst->host.options["np2kai_SNDboard"] = "PC9801-86";
        inst->host.options["np2kai_ExMemory"] = "8";
        inst->host.options["np2kai_usecdecc"] = "OFF";
    } else {
        inst->host.options["np2kai_PEGC"] = "OFF";
        inst->host.options["np2kai_cpu_feature"] = "Intel 80386";
        inst->host.options["np2kai_clk_mult"] = clk_mult_86;
        inst->host.options["np2kai_SNDboard"] = "PC9801-86";
        inst->host.options["np2kai_ExMemory"] = "8";
        inst->host.options["np2kai_usecdecc"] = "OFF";
    }
    inst->host.options["np2kai_keyboard"] = "Us";
    inst->host.options["np2kai_joymode"] = "Arrows";
    inst->host.options["np2kai_joynp2menu"] = "OFF";
    inst->host.options["np2kai_usefmgen"] = "OFF";
    inst->host.options["np2kai_async_cpu"] = "OFF";
    inst->host.options["np2kai_inputmouse"] = "ON";
    inst->host.options["np2kai_stick2mouse"] = "OFF";
    inst->host.options["np2kai_FastMC"] = "ON";
    inst->host.options_dirty = true;
    inst->compiler.configure(cfg->enable_storm_compiler, cfg->storm_compiler_mode,
                             cfg->storm_compiler_cache_mb,
                             (platform == STORM_PLATFORM_PC9821)
                                 ? "STORM COMPILER (IA32 PEGC)"
                                 : "STORM COMPILER (IA32)",
                             platform);
}

static int np2_load_media(StormEngineInstance* h, int platform, const char* file_path,
                          const uint8_t* /*buffer*/, size_t /*buffer_size*/, const char* bios_dir,
                          char* out_err, int err_cap) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst) return STORM_ERR_INVALID_ARG;

    storm_lr::active_host() = &inst->host;
    if (inst->host.loaded) {
        retro_unload_game();
        inst->host.loaded = false;
    }

    inst->host.platform = platform;
    inst->host.save_dir = inst->host.cfg.save_dir;
    inst->compiler.reset();

    /* Point system_dir so <system_dir>/np2kai exists for HLE/temp state & optional real BIOS. */
    std::string sys_base;
    if (bios_dir && bios_dir[0]) {
        sys_base = bios_dir;
    } else if (!inst->host.save_dir.empty()) {
        sys_base = (fs::u8path(inst->host.save_dir) / "storm_grafx_np2_sys").u8string();
    } else {
        std::error_code ec;
        fs::path tmp = fs::temp_directory_path(ec);
        if (!ec && !tmp.empty()) {
            sys_base = (tmp / "storm_grafx_np2_sys").u8string();
        } else {
            sys_base = (fs::current_path(ec) / "storm_grafx_np2_sys").u8string();
        }
    }
    {
        std::error_code ec;
        fs::create_directories(fs::u8path(sys_base), ec);
        if (!inst->host.save_dir.empty()) {
            fs::create_directories(fs::u8path(inst->host.save_dir), ec);
        }
        fs::path np2_sub = fs::u8path(sys_base) / "np2kai";
        fs::create_directories(np2_sub, ec);
        /* Mirror user BIOS files from pc98/pc9801/pc9821 into np2kai/ in both lowercase & uppercase */
        struct BiosPair { const char* lower; const char* upper; };
        static const BiosPair kBiosPairs[] = {
            {"bios.rom", "BIOS.ROM"},
            {"bios9821.rom", "BIOS9821.ROM"},
            {"font.bmp", "FONT.BMP"},
            {"font.rom", "FONT.ROM"},
            {"sound.rom", "SOUND.ROM"},
            {"itf.rom", "ITF.ROM"},
        };
        for (const auto& pair : kBiosPairs) {
            std::string found = storm::resolve_bios_file(bios_dir, {"pc98", "pc9801", "pc9821", "np2kai"}, {pair.lower, pair.upper});
            if (!found.empty()) {
                fs::path src = fs::u8path(found);
                fs::path dst_low = np2_sub / pair.lower;
                fs::path dst_up = np2_sub / pair.upper;
                if (src != dst_low) {
                    fs::copy_file(src, dst_low, fs::copy_options::overwrite_existing, ec);
                }
                if (src != dst_up) {
                    fs::copy_file(src, dst_up, fs::copy_options::overwrite_existing, ec);
                }
            }
        }
    }
    inst->host.system_dir = sys_base;

    np2_configure(h, &inst->host.cfg, platform);

    if (!inst->initialized) {
        retro_set_environment(storm_lr::lr_environment);
        retro_set_video_refresh(storm_lr::lr_video_refresh);
        retro_set_audio_sample(storm_lr::lr_audio_sample);
        retro_set_audio_sample_batch(storm_lr::lr_audio_sample_batch);
        retro_set_input_poll(storm_lr::lr_input_poll);
        retro_set_input_state(storm_lr::lr_input_state);
        retro_init();
        inst->initialized = true;
    }

    struct retro_game_info gi{};
    gi.path = (file_path && file_path[0]) ? file_path : nullptr;
    if (!retro_load_game(gi.path ? &gi : nullptr)) {
        if (out_err && err_cap > 0) std::snprintf(out_err, err_cap, "STORM CORE failed to load PC-98 media.");
        storm_lr::active_host() = nullptr;
        return STORM_ERR_LOAD_FAILED;
    }

    struct retro_system_av_info av{};
    retro_get_system_av_info(&av);
    if (av.timing.fps > 1.0) inst->host.fps = static_cast<float>(av.timing.fps);
    if (av.timing.sample_rate > 1000.0) inst->host.sample_rate = av.timing.sample_rate;

    inst->host.loaded = true;
    storm_lr::active_host() = nullptr;
    return STORM_OK;
}

static void np2_unload_media(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_unload_game();
    inst->host.loaded = false;
    storm_lr::active_host() = nullptr;
}

static void np2_reset(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_reset();
    inst->compiler.reset();
    storm_lr::active_host() = nullptr;
}

static int np2_run_frame(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    inst->host.audio_pcm.clear();
    if (inst->compiler.is_enabled()) {
        inst->compiler.lookup_fast_pc(static_cast<uint32_t>(inst->host.joy_masks[0]),
                                      static_cast<uint32_t>(inst->host.platform));
    }
    retro_run();
    if (inst->host.cb.on_video_frame && !inst->host.frame_rgba.empty()) {
        inst->host.cb.on_video_frame(inst->host.user, inst->host.frame_rgba.data(),
                                     inst->host.frame_w, inst->host.frame_h, inst->host.fps);
    }
    if (inst->host.cb.on_audio_frames && !inst->host.audio_pcm.empty()) {
        inst->host.cb.on_audio_frames(inst->host.user, inst->host.audio_pcm.data(),
                                      static_cast<int>(inst->host.audio_pcm.size() / 2),
                                      inst->host.sample_rate);
    }
    storm_lr::active_host() = nullptr;
    return STORM_OK;
}

static void np2_set_keys(StormEngineInstance* h, int port, uint32_t mask) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (inst && port >= 0 && port < 2) inst->host.joy_masks[port] = mask;
}

static void np2_set_analog(StormEngineInstance* h, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst) return;
    inst->host.analog_lx = lx;
    inst->host.analog_ly = ly;
    inst->host.analog_rx = rx;
    inst->host.analog_ry = ry;
}

static void np2_set_mouse_enabled(StormEngineInstance* h, int enabled) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (inst) inst->host.mouse_enabled = (enabled != 0);
}

static void np2_send_key(StormEngineInstance* h, int nec_scancode, int pressed) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst) return;
    unsigned rk = storm_lr::map_nec_to_retro_key(nec_scancode);
    if (rk < RETROK_LAST) inst->host.key_state[rk] = (pressed != 0);
}

static void np2_send_mouse(StormEngineInstance* h, int dx, int dy, uint32_t buttons) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst) return;
    inst->host.mouse_dx += dx;
    inst->host.mouse_dy += dy;
    inst->host.mouse_buttons = buttons;
}

static int np2_swap_media(StormEngineInstance* h, int slot, const char*) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.has_disk_cb || !inst->host.disk_cb.set_image_index) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    inst->host.disk_cb.set_eject_state(true);
    bool ok = inst->host.disk_cb.set_image_index(static_cast<unsigned>(std::max(0, slot)));
    inst->host.disk_cb.set_eject_state(false);
    storm_lr::active_host() = nullptr;
    return ok ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t np2_serialize_size(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded) return 0;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    storm_lr::active_host() = nullptr;
    return sz;
}

static int np2_serialize(StormEngineInstance* h, void* dst, size_t cap, size_t* out_size) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded || !out_size) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    bool ok = (sz > 0 && sz <= cap && retro_serialize(dst, sz));
    storm_lr::active_host() = nullptr;
    if (!ok) return STORM_ERR_INVALID_ARG;
    *out_size = sz;
    return STORM_OK;
}

static int np2_unserialize(StormEngineInstance* h, const void* src, size_t size) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded || !src || size == 0) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    bool ok = retro_unserialize(src, size);
    storm_lr::active_host() = nullptr;
    return ok ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t np2_read_memory(StormEngineInstance* h, int region, uint32_t addr, uint8_t* dst, size_t len) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded || !dst || len == 0) return 0;
    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_VRAM) ? RETRO_MEMORY_VIDEO_RAM : RETRO_MEMORY_SYSTEM_RAM;
    auto* base = static_cast<const uint8_t*>(retro_get_memory_data(rtype));
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    if (!base || addr >= cap) return 0;
    size_t avail = std::min(len, cap - addr);
    std::memcpy(dst, base + addr, avail);
    return avail;
}

static int np2_write_memory(StormEngineInstance* h, int region, uint32_t addr, const uint8_t* src, size_t len) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (!inst || !inst->host.loaded || !src || len == 0) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_VRAM) ? RETRO_MEMORY_VIDEO_RAM : RETRO_MEMORY_SYSTEM_RAM;
    auto* base = static_cast<uint8_t*>(retro_get_memory_data(rtype));
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    if (!base || addr >= cap) return STORM_ERR_INVALID_ARG;
    std::memcpy(base + addr, src, std::min(len, cap - addr));
    return STORM_OK;
}

static int np2_get_sram(StormEngineInstance*, const uint8_t**, size_t*) { return STORM_ERR_NOT_LOADED; }
static int np2_set_sram(StormEngineInstance*, const uint8_t*, size_t) { return STORM_ERR_NOT_LOADED; }
static void np2_clear_cheats(StormEngineInstance*) {}
static int np2_add_cheat(StormEngineInstance*, uint32_t, uint32_t, const char*) { return STORM_ERR_NOT_LOADED; }

static void np2_get_compiler_stats(StormEngineInstance* h, StormCompilerStats* out_stats) {
    auto* inst = reinterpret_cast<Np2kaiInstance*>(h);
    if (inst && out_stats) inst->compiler.get_stats(out_stats);
}

static const StormEngineVTable kNp2kaiVTable = {
    STORM_CORE_NP2KAI,
    "STORM CORE",
    np2_create, np2_destroy, np2_configure, np2_load_media, np2_unload_media,
    np2_reset, np2_run_frame, np2_set_keys, np2_set_analog, np2_set_mouse_enabled, np2_send_key, np2_send_mouse,
    np2_swap_media, np2_serialize_size, np2_serialize, np2_unserialize,
    np2_read_memory, np2_write_memory, np2_get_sram, np2_set_sram,
    np2_clear_cheats, np2_add_cheat, np2_get_compiler_stats,
};

} // namespace

extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_np2_entry(void) {
    return &kNp2kaiVTable;
}

#ifndef STORM_GRAFX_STATIC_ENGINES
extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_entry(void) {
    return storm_engine_np2_entry();
}
#endif
