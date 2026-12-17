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

struct Quasi88Instance {
    storm_lr::HostState host;
    storm::StormCompilerEngine compiler;
    int overclock_pct = 100;
    bool initialized = false;
};

static StormEngineInstance* q88_create(const StormEngineCallbacks* cb, void* user) {
    auto* inst = new Quasi88Instance();
    if (cb) inst->host.cb = *cb;
    inst->host.user = user;
    inst->host.cfg = {};
    inst->host.options["q88_basic_mode"] = "N88 V2";
    inst->host.options["q88_cpu_clock"] = "4";
    inst->host.options["q88_sound_board"] = "OPNA";
    inst->host.options["q88_pcg-8100"] = "disabled";
    inst->host.options["q88_screen_size"] = "full";
    inst->compiler.configure(1, STORM_COMPILER_COMPATIBILITY, 64, "STORM COMPILER (Z80 Interpreter)");
    return reinterpret_cast<StormEngineInstance*>(inst);
}

static void q88_destroy(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst) return;
    storm_lr::active_host() = &inst->host;
    if (inst->host.loaded) retro_unload_game();
    if (inst->initialized) retro_deinit();
    storm_lr::active_host() = nullptr;
    delete inst;
}

static const char* q88_clock_from_overclock(int pct) {
    if (pct >= 300) return "16";
    if (pct >= 150) return "8";
    return "4";
}

static void q88_configure(StormEngineInstance* h, const StormGrafxConfig* cfg, int platform) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !cfg) return;
    inst->host.cfg = *cfg;
    inst->host.platform = platform;
    const char* clk = q88_clock_from_overclock(inst->overclock_pct);
    if (platform == STORM_PLATFORM_PC8001 || cfg->pc88_model == 3) {
        inst->host.options["q88_basic_mode"] = "N";
        inst->host.options["q88_cpu_clock"] = clk;
        inst->host.options["q88_pcg-8100"] = "enabled";
    } else if (cfg->pc88_model == 1) {
        inst->host.options["q88_basic_mode"] = "N88 V1H";
        inst->host.options["q88_cpu_clock"] = clk;
        inst->host.options["q88_pcg-8100"] = "disabled";
    } else if (cfg->pc88_model == 2) {
        inst->host.options["q88_basic_mode"] = "N88 V1S";
        inst->host.options["q88_cpu_clock"] = clk;
        inst->host.options["q88_pcg-8100"] = "disabled";
    } else {
        inst->host.options["q88_basic_mode"] = "N88 V2";
        inst->host.options["q88_cpu_clock"] = clk;
        inst->host.options["q88_pcg-8100"] = "disabled";
    }
    inst->host.options_dirty = true;
    inst->compiler.configure(cfg->enable_storm_compiler, STORM_COMPILER_COMPATIBILITY,
                             cfg->storm_compiler_cache_mb, "STORM COMPILER (Z80 Interpreter)", platform);
}

static void copy_if_size_differs(const fs::path& src, const fs::path& dst) {
    std::error_code ec;
    if (src == dst || !fs::exists(src, ec)) return;
    const auto src_sz = fs::file_size(src, ec);
    if (ec || src_sz == 0) return;
    if (fs::exists(dst, ec) && !ec) {
        const auto dst_sz = fs::file_size(dst, ec);
        if (!ec && dst_sz == src_sz) return;
    }
    fs::copy_file(src, dst, fs::copy_options::overwrite_existing, ec);
}

static int q88_load_media(StormEngineInstance* h, int platform, const char* file_path,
                          const uint8_t* /*buffer*/, size_t /*buffer_size*/, const char* bios_dir,
                          char* out_err, int err_cap) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst) return STORM_ERR_INVALID_ARG;

    storm::PlatformBiosCheck chk = storm::inspect_platform_bios(platform, bios_dir);
    if (chk.launch_blocked) {
        if (out_err && err_cap > 0) std::snprintf(out_err, err_cap, "%s", chk.summary_message.c_str());
        return STORM_ERR_BIOS_MISSING;
    }

    storm_lr::active_host() = &inst->host;
    if (inst->host.loaded) {
        retro_unload_game();
        inst->host.loaded = false;
    }

    inst->host.platform = platform;
    inst->host.save_dir = inst->host.cfg.save_dir;
    inst->compiler.reset();

    /* Point system_dir to the folder containing the verified BIOS */
    for (const auto& e : chk.entries) {
        if (!e.found_path.empty()) {
            inst->host.system_dir = fs::u8path(e.found_path).parent_path().u8string();
            break;
        }
    }
    if (inst->host.system_dir.empty() && bios_dir && bios_dir[0]) {
        inst->host.system_dir = bios_dir;
    }

    /* Resolve deduplicated aliases (N88SUB.ROM -> disk.rom, np2kai/FONT.ROM -> font.rom) */
    if (!inst->host.system_dir.empty()) {
        fs::path qdir = fs::u8path(inst->host.system_dir);
        std::string disk_src = storm::resolve_bios_file(
            bios_dir, {"pc8801", "pc-8801", "quasi88", "pc88", "pc8001", "pc-8001"},
            {"disk.rom", "DISK.ROM", "N88SUB.ROM", "n88sub.rom"});
        if (!disk_src.empty()) {
            copy_if_size_differs(fs::u8path(disk_src), qdir / "disk.rom");
        }
        std::string font_src = storm::resolve_bios_file(
            bios_dir, {"pc8801", "pc-8801", "quasi88", "pc88", "np2kai", "pc98", "pc9801", "pc9821"},
            {"font.rom", "FONT.ROM"});
        if (!font_src.empty()) {
            copy_if_size_differs(fs::u8path(font_src), qdir / "font.rom");
        }
    }

    q88_configure(h, &inst->host.cfg, platform);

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
        if (out_err && err_cap > 0) std::snprintf(out_err, err_cap, "STORM CORE failed to load PC-8001/PC-8801 media or BIOS.");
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

static void q88_unload_media(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_unload_game();
    inst->host.loaded = false;
    storm_lr::active_host() = nullptr;
}

static void q88_reset(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_reset();
    inst->compiler.reset();
    storm_lr::active_host() = nullptr;
}

static int q88_run_frame(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    inst->host.audio_pcm.clear();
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

static void q88_set_keys(StormEngineInstance* h, int port, uint32_t mask) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (inst && port >= 0 && port < storm_lr::HostState::kMaxPorts) inst->host.joy_masks[port] = mask;
}

static void q88_set_analog(StormEngineInstance* h, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst) return;
    inst->host.analog_lx = lx;
    inst->host.analog_ly = ly;
    inst->host.analog_rx = rx;
    inst->host.analog_ry = ry;
}

static void q88_set_mouse_enabled(StormEngineInstance* h, int enabled) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (inst) inst->host.mouse_enabled = (enabled != 0);
}

static void q88_send_key(StormEngineInstance* h, int nec_scancode, int pressed) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst) return;
    storm_lr::send_nec_key(&inst->host, nec_scancode, pressed);
}

static void q88_send_mouse(StormEngineInstance* h, int dx, int dy, uint32_t buttons) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst) return;
    inst->host.mouse_dx += dx;
    inst->host.mouse_dy += dy;
    inst->host.mouse_buttons = buttons;
}

static int q88_swap_media(StormEngineInstance* h, int slot, const char* path) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    int rc = storm_lr::swap_disc_media(&inst->host, slot, path);
    storm_lr::active_host() = nullptr;
    return rc;
}

static size_t q88_serialize_size(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded) return 0;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    storm_lr::active_host() = nullptr;
    return sz;
}

static int q88_serialize(StormEngineInstance* h, void* dst, size_t cap, size_t* out_size) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded || !out_size) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    bool ok = (sz > 0 && sz <= cap && retro_serialize(dst, sz));
    storm_lr::active_host() = nullptr;
    if (!ok) return STORM_ERR_INVALID_ARG;
    *out_size = sz;
    return STORM_OK;
}

static int q88_unserialize(StormEngineInstance* h, const void* src, size_t size) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded || !src || size == 0) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    bool ok = retro_unserialize(src, size);
    storm_lr::active_host() = nullptr;
    return ok ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t q88_get_memory_size(StormEngineInstance* h, int region) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || !inst->host.loaded) return 0;
    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_VRAM) ? RETRO_MEMORY_VIDEO_RAM : RETRO_MEMORY_SYSTEM_RAM;
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    return cap;
}

static size_t q88_read_memory(StormEngineInstance* h, int region, uint32_t addr, uint8_t* dst, size_t len) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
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

static int q88_write_memory(StormEngineInstance* h, int region, uint32_t addr, const uint8_t* src, size_t len) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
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

static int q88_get_sram(StormEngineInstance*, const uint8_t**, size_t*) { return STORM_ERR_NOT_LOADED; }
static int q88_set_sram(StormEngineInstance*, const uint8_t*, size_t) { return STORM_ERR_NOT_LOADED; }
static void q88_clear_cheats(StormEngineInstance*) {}
static int q88_add_cheat(StormEngineInstance*, uint32_t, uint32_t, const char*) { return STORM_ERR_NOT_LOADED; }

static void q88_get_compiler_stats(StormEngineInstance* h, StormCompilerStats* out_stats) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (inst && out_stats) {
        inst->compiler.get_stats(out_stats);
        out_stats->native_jit_active = 0;
    }
}

static void q88_set_overclock(StormEngineInstance* h, int cpu_overclock_pct) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst) return;
    inst->overclock_pct = std::clamp(cpu_overclock_pct, 50, 400);
    inst->host.options["q88_cpu_clock"] = q88_clock_from_overclock(inst->overclock_pct);
    inst->host.options_dirty = true;
}

static void q88_set_turbo_speed(StormEngineInstance* h, int port, int speed_i, int speed_ii) {
    auto* inst = reinterpret_cast<Quasi88Instance*>(h);
    if (!inst || port < 0 || port >= storm_lr::HostState::kMaxPorts) return;
    inst->host.turbo_speed_i[port] = std::clamp<int>(speed_i, STORM_TURBO_OFF, STORM_TURBO_HIGH);
    inst->host.turbo_speed_ii[port] = std::clamp<int>(speed_ii, STORM_TURBO_OFF, STORM_TURBO_HIGH);
}

static void q88_set_keyboard_layout(StormEngineInstance*, int) {}

static const StormEngineVTable kQuasi88VTable = {
    STORM_CORE_QUASI88,
    "STORM CORE",
    q88_create, q88_destroy, q88_configure, q88_load_media, q88_unload_media,
    q88_reset, q88_run_frame, q88_set_keys, q88_set_analog, q88_set_mouse_enabled, q88_send_key, q88_send_mouse,
    q88_swap_media, q88_serialize_size, q88_serialize, q88_unserialize,
    q88_read_memory, q88_write_memory, q88_get_sram, q88_set_sram,
    q88_clear_cheats, q88_add_cheat, q88_get_compiler_stats,
    q88_get_memory_size, q88_set_overclock, q88_set_turbo_speed, q88_set_keyboard_layout,
};

} // namespace

extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_q88_entry(void) {
    return &kQuasi88VTable;
}

#ifndef STORM_GRAFX_STATIC_ENGINES
extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_entry(void) {
    return storm_engine_q88_entry();
}
#endif
