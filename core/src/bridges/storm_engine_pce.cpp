#include "storm_engine_api.h"
#include "storm_libretro_host.hpp"
#include "../storm_compiler.hpp"
#include "../storm_bios.hpp"
#include "mednafen/mednafen.h"
#include "mednafen/pce/pce.h"
#include "mednafen/pce/huc.h"
#include "mednafen/hw_misc/arcade_card/arcade_card.h"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <string>

#ifdef __ANDROID__
#include <android/log.h>
#define BPCE_LOG(...) __android_log_print(ANDROID_LOG_INFO, "StormGrafxCore", __VA_ARGS__)
#else
#define BPCE_LOG(...) ((void)0)
#endif

namespace fs = std::filesystem;

namespace {

static std::string to_lower_str(std::string s) {
    for (char& c : s) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return s;
}

static bool has_cd_ext(const char* path) {
    if (!path) return false;
    std::string s = to_lower_str(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return false;
    std::string ext = s.substr(dot);
    return ext == ".cue" || ext == ".chd" || ext == ".ccd" || ext == ".toc" || ext == ".m3u";
}

struct BeetlePceInstance {
    storm_lr::HostState host;
    storm::StormCompilerEngine compiler;
    unsigned cheat_slot = 0;
    int overclock_pct = 100;
    bool initialized = false;
};

static StormEngineInstance* bpce_create(const StormEngineCallbacks* cb, void* user) {
    auto* inst = new BeetlePceInstance();
    if (cb) inst->host.cb = *cb;
    inst->host.user = user;
    inst->host.cfg = {};
    inst->host.swap_xy_for_pce = true; /* Beetle PCE: Y=III, X=IV */
    inst->host.options["pce_nospritelimit"] = "enabled";
    inst->host.options["pce_arcadecard"] = "enabled";
    inst->host.options["pce_multitap"] = "enabled";
    inst->host.options["pce_cddavolume"] = "100";
    inst->host.options["pce_adpcmvolume"] = "100";
    inst->host.options["pce_cdpsgvolume"] = "100";
    inst->host.options["pce_ocmultiplier"] = "1";
    inst->compiler.configure(1, STORM_COMPILER_COMPATIBILITY, 64, "STORM COMPILER (HuC6280 Interpreter)");
    return reinterpret_cast<StormEngineInstance*>(inst);
}

static void bpce_destroy(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return;
    storm_lr::active_host() = &inst->host;
    if (inst->host.loaded) retro_unload_game();
    if (inst->initialized) retro_deinit();
    storm_lr::active_host() = nullptr;
    delete inst;
}

static void bpce_configure(StormEngineInstance* h, const StormGrafxConfig* cfg, int platform) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !cfg) return;
    inst->host.cfg = *cfg;
    inst->host.platform = platform;
    inst->host.options["pce_arcadecard"] = cfg->arcade_card_enabled ? "enabled" : "disabled";
    inst->host.options["pce_multitap"] = "enabled";
    const char* pad_type = cfg->six_button_pad ? "6 Buttons" : "2 Buttons";
    inst->host.options["pce_default_joypad_type_p1"] = pad_type;
    inst->host.options["pce_default_joypad_type_p2"] = pad_type;
    inst->host.options["pce_default_joypad_type_p3"] = pad_type;
    inst->host.options["pce_default_joypad_type_p4"] = pad_type;
    inst->host.options["pce_default_joypad_type_p5"] = pad_type;
    inst->host.options_dirty = true;
    /* Honest interpreter telemetry: HuC6280 runs via Beetle PCE cycle-accurate interpreter */
    inst->compiler.configure(cfg->enable_storm_compiler, STORM_COMPILER_COMPATIBILITY,
                             cfg->storm_compiler_cache_mb, "STORM COMPILER (HuC6280 Interpreter)", platform);
}

static int bpce_load_media(StormEngineInstance* h, int platform, const char* file_path,
                           const uint8_t* buffer, size_t buffer_size, const char* bios_dir,
                           char* out_err, int err_cap) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return STORM_ERR_INVALID_ARG;

    storm_lr::active_host() = &inst->host;
    if (inst->host.loaded) {
        retro_unload_game();
        inst->host.loaded = false;
    }

    inst->host.platform = platform;
    inst->host.save_dir = inst->host.cfg.save_dir;
    inst->cheat_slot = 0;
    inst->compiler.reset();

    const bool is_cd_platform =
        (platform == STORM_PLATFORM_TGCD || platform == STORM_PLATFORM_PC_ENGINE_CD ||
         (file_path && has_cd_ext(file_path)));

    if (is_cd_platform) {
        std::string syscard = storm::resolve_bios_file(
            bios_dir, {"tgcd", "pcecd", "pce"},
            {"syscard3.pce", "syscard3u.pce", "syscard3j.pce", "syscard2.pce", "syscard2u.pce", "syscard1.pce", "gexpress.pce", "gecard.pce"});
        BPCE_LOG("bpce_load_media: platform=%d file='%s' syscard='%s'",
                 platform, file_path ? file_path : "(null)", syscard.c_str());
        if (syscard.empty()) {
            if (out_err && err_cap > 0) std::snprintf(out_err, err_cap, "Missing required BIOS: syscard3.pce");
            storm_lr::active_host() = nullptr;
            return STORM_ERR_BIOS_MISSING;
        }
        inst->host.system_dir = fs::u8path(syscard).parent_path().u8string();
        std::string fn = to_lower_str(fs::u8path(syscard).filename().u8string());
        if (fn.find("gexpress") != std::string::npos || fn.find("gecard") != std::string::npos) {
            inst->host.options["pce_cdbios"] = "Games Express";
        } else if (fn.find("syscard2") != std::string::npos) {
            inst->host.options["pce_cdbios"] = "System Card 2";
        } else if (fn.find("syscard1") != std::string::npos) {
            inst->host.options["pce_cdbios"] = "System Card 1";
        } else {
            inst->host.options["pce_cdbios"] = "System Card 3";
        }
    } else if (bios_dir && bios_dir[0]) {
        inst->host.system_dir = bios_dir;
        BPCE_LOG("bpce_load_media: hucard platform=%d file='%s' buf_size=%zu",
                 platform, file_path ? file_path : "(null)", buffer_size);
    }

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
    gi.path = file_path;
    gi.data = (buffer && buffer_size > 0 && !(file_path && has_cd_ext(file_path))) ? buffer : nullptr;
    gi.size = gi.data ? buffer_size : 0;

    if (!retro_load_game(&gi)) {
        BPCE_LOG("bpce_load_media: retro_load_game FAILED for '%s'", file_path ? file_path : "(null)");
        if (out_err && err_cap > 0) std::snprintf(out_err, err_cap, "STORM CORE failed to load PC Engine media.");
        storm_lr::active_host() = nullptr;
        return STORM_ERR_LOAD_FAILED;
    }
    BPCE_LOG("bpce_load_media: retro_load_game OK for '%s'", file_path ? file_path : "(null)");

    struct retro_system_av_info av{};
    retro_get_system_av_info(&av);
    if (av.timing.fps > 1.0) inst->host.fps = static_cast<float>(av.timing.fps);
    if (av.timing.sample_rate > 1000.0) inst->host.sample_rate = av.timing.sample_rate;

    inst->host.loaded = true;
    retro_set_controller_port_device(0, inst->host.mouse_enabled ? RETRO_DEVICE_MOUSE : RETRO_DEVICE_JOYPAD);
    for (unsigned p = 1; p < 5; ++p) {
        retro_set_controller_port_device(p, RETRO_DEVICE_JOYPAD);
    }
    storm_lr::active_host() = nullptr;
    return STORM_OK;
}

static void bpce_unload_media(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_unload_game();
    inst->host.loaded = false;
    storm_lr::active_host() = nullptr;
}

static void bpce_reset(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_reset();
    inst->compiler.reset();
    storm_lr::active_host() = nullptr;
}

static int bpce_run_frame(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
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

static void bpce_set_keys(StormEngineInstance* h, int port, uint32_t mask) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (inst && port >= 0 && port < storm_lr::HostState::kMaxPorts) {
        inst->host.joy_masks[port] = mask;
    }
}

static void bpce_set_analog(StormEngineInstance* h, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return;
    inst->host.analog_lx = lx;
    inst->host.analog_ly = ly;
    inst->host.analog_rx = rx;
    inst->host.analog_ry = ry;
}

static void bpce_set_mouse_enabled(StormEngineInstance* h, int enabled) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return;
    bool en = (enabled != 0);
    if (inst->host.mouse_enabled == en) return;
    inst->host.mouse_enabled = en;
    if (inst->host.loaded) {
        storm_lr::active_host() = &inst->host;
        retro_set_controller_port_device(0, en ? RETRO_DEVICE_MOUSE : RETRO_DEVICE_JOYPAD);
        storm_lr::active_host() = nullptr;
    }
}

static void bpce_send_key(StormEngineInstance* h, int nec_scancode, int pressed) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return;
    storm_lr::send_nec_key(&inst->host, nec_scancode, pressed);
}

static void bpce_send_mouse(StormEngineInstance* h, int dx, int dy, uint32_t buttons) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return;
    inst->host.mouse_dx += dx;
    inst->host.mouse_dy += dy;
    inst->host.mouse_buttons = buttons;
}

static int bpce_swap_media(StormEngineInstance* h, int slot, const char* path) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    int rc = storm_lr::swap_disc_media(&inst->host, slot, path);
    storm_lr::active_host() = nullptr;
    return rc;
}

static size_t bpce_serialize_size(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded) return 0;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    storm_lr::active_host() = nullptr;
    return sz;
}

static int bpce_serialize(StormEngineInstance* h, void* dst, size_t cap, size_t* out_size) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded || !out_size) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    bool ok = (sz > 0 && sz <= cap && retro_serialize(dst, sz));
    storm_lr::active_host() = nullptr;
    if (!ok) return STORM_ERR_INVALID_ARG;
    *out_size = sz;
    return STORM_OK;
}

static int bpce_unserialize(StormEngineInstance* h, const void* src, size_t size) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded || !src || size == 0) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    bool ok = retro_unserialize(src, size);
    storm_lr::active_host() = nullptr;
    return ok ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t bpce_get_memory_size(StormEngineInstance* h, int region) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded) return 0;
    if (region == STORM_MEM_CD_RAM) return CDRAM ? (8u * 8192u) : 0u;
    if (region == STORM_MEM_SYSCARD_RAM) return SysCardRAM ? (24u * 8192u) : 0u;
    if (region == STORM_MEM_ARCADE_RAM) return arcade_card ? 0x200000u : 0u;
    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_CART_RAM || region == STORM_MEM_BRAM)
        ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    return cap;
}

static size_t bpce_read_memory(StormEngineInstance* h, int region, uint32_t addr, uint8_t* dst, size_t len) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded || !dst || len == 0) return 0;

    if (region == STORM_MEM_CD_RAM) {
        constexpr size_t cap = 8u * 8192u;
        if (!CDRAM || addr >= cap) return 0;
        size_t avail = std::min(len, cap - addr);
        std::memcpy(dst, CDRAM + addr, avail);
        return avail;
    }
    if (region == STORM_MEM_SYSCARD_RAM) {
        constexpr size_t cap = 24u * 8192u;
        if (!SysCardRAM || addr >= cap) return 0;
        size_t avail = std::min(len, cap - addr);
        std::memcpy(dst, SysCardRAM + addr, avail);
        return avail;
    }
    if (region == STORM_MEM_ARCADE_RAM) {
        constexpr size_t cap = 0x200000u;
        if (!arcade_card || addr >= cap) return 0;
        size_t avail = std::min(len, cap - addr);
        arcade_card->PeekRAM(addr, static_cast<uint32_t>(avail), dst);
        return avail;
    }

    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_CART_RAM || region == STORM_MEM_BRAM)
        ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    auto* base = static_cast<const uint8_t*>(retro_get_memory_data(rtype));
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    if (!base || addr >= cap) return 0;
    size_t avail = std::min(len, cap - addr);
    std::memcpy(dst, base + addr, avail);
    return avail;
}

static int bpce_write_memory(StormEngineInstance* h, int region, uint32_t addr, const uint8_t* src, size_t len) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded || !src || len == 0) return STORM_ERR_INVALID_ARG;

    if (region == STORM_MEM_CD_RAM) {
        constexpr size_t cap = 8u * 8192u;
        if (!CDRAM || addr >= cap) return STORM_ERR_INVALID_ARG;
        std::memcpy(CDRAM + addr, src, std::min(len, cap - addr));
        return STORM_OK;
    }
    if (region == STORM_MEM_SYSCARD_RAM) {
        constexpr size_t cap = 24u * 8192u;
        if (!SysCardRAM || addr >= cap) return STORM_ERR_INVALID_ARG;
        std::memcpy(SysCardRAM + addr, src, std::min(len, cap - addr));
        return STORM_OK;
    }
    if (region == STORM_MEM_ARCADE_RAM) {
        constexpr size_t cap = 0x200000u;
        if (!arcade_card || addr >= cap) return STORM_ERR_INVALID_ARG;
        size_t avail = std::min(len, cap - addr);
        arcade_card->PokeRAM(addr, static_cast<uint32_t>(avail), src);
        return STORM_OK;
    }

    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_CART_RAM || region == STORM_MEM_BRAM)
        ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    auto* base = static_cast<uint8_t*>(retro_get_memory_data(rtype));
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    if (!base || addr >= cap) return STORM_ERR_INVALID_ARG;
    std::memcpy(base + addr, src, std::min(len, cap - addr));
    return STORM_OK;
}

static int bpce_get_sram(StormEngineInstance* h, const uint8_t** out_ptr, size_t* out_size) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded || !out_ptr || !out_size) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    *out_ptr = static_cast<const uint8_t*>(retro_get_memory_data(RETRO_MEMORY_SAVE_RAM));
    *out_size = retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    storm_lr::active_host() = nullptr;
    return (*out_ptr && *out_size > 0) ? STORM_OK : STORM_ERR_NOT_LOADED;
}

static int bpce_set_sram(StormEngineInstance* h, const uint8_t* data, size_t size) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded || !data) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    auto* dst = static_cast<uint8_t*>(retro_get_memory_data(RETRO_MEMORY_SAVE_RAM));
    size_t cap = retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    storm_lr::active_host() = nullptr;
    if (!dst || cap == 0) return STORM_ERR_NOT_LOADED;
    std::memcpy(dst, data, std::min(cap, size));
    return STORM_OK;
}

static void bpce_clear_cheats(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return;
    inst->cheat_slot = 0;
    if (!inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_cheat_reset();
    storm_lr::active_host() = nullptr;
}

static int bpce_add_cheat(StormEngineInstance* h, uint32_t, uint32_t, const char* code) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || !inst->host.loaded || !code) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    retro_cheat_set(inst->cheat_slot++, true, code);
    storm_lr::active_host() = nullptr;
    return STORM_OK;
}

static void bpce_get_compiler_stats(StormEngineInstance* h, StormCompilerStats* out_stats) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (inst && out_stats) {
        inst->compiler.get_stats(out_stats);
        out_stats->native_jit_active = 0;
    }
}

static void bpce_set_overclock(StormEngineInstance* h, int cpu_overclock_pct) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst) return;
    inst->overclock_pct = std::clamp(cpu_overclock_pct, 100, 400);
    int mult = std::clamp((inst->overclock_pct + 50) / 100, 1, 4);
    inst->host.options["pce_ocmultiplier"] = std::to_string(mult);
    inst->host.options_dirty = true;
}

static void bpce_set_turbo_speed(StormEngineInstance* h, int port, int speed_i, int speed_ii) {
    auto* inst = reinterpret_cast<BeetlePceInstance*>(h);
    if (!inst || port < 0 || port >= storm_lr::HostState::kMaxPorts) return;
    inst->host.turbo_speed_i[port] = std::clamp<int>(speed_i, STORM_TURBO_OFF, STORM_TURBO_HIGH);
    inst->host.turbo_speed_ii[port] = std::clamp<int>(speed_ii, STORM_TURBO_OFF, STORM_TURBO_HIGH);
}

static void bpce_set_keyboard_layout(StormEngineInstance*, int) {}

static const StormEngineVTable kBeetlePceVTable = {
    STORM_CORE_BEETLE_PCE,
    "STORM CORE",
    bpce_create, bpce_destroy, bpce_configure, bpce_load_media, bpce_unload_media,
    bpce_reset, bpce_run_frame, bpce_set_keys, bpce_set_analog, bpce_set_mouse_enabled, bpce_send_key, bpce_send_mouse,
    bpce_swap_media, bpce_serialize_size, bpce_serialize, bpce_unserialize,
    bpce_read_memory, bpce_write_memory, bpce_get_sram, bpce_set_sram,
    bpce_clear_cheats, bpce_add_cheat, bpce_get_compiler_stats,
    bpce_get_memory_size, bpce_set_overclock, bpce_set_turbo_speed, bpce_set_keyboard_layout,
};

} // namespace

extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_pce_entry(void) {
    return &kBeetlePceVTable;
}

#ifndef STORM_GRAFX_STATIC_ENGINES
extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_entry(void) {
    return storm_engine_pce_entry();
}
#endif
