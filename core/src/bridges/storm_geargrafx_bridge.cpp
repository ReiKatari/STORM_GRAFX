#include "storm_engine_api.h"
#include "../storm_compiler.hpp"
#include "../storm_bios.hpp"

#include "geargrafx_core.h"
#include "common.h"
#include "media.h"
#include "memory.h"
#include "huc6260.h"
#include "huc6280.h"
#include "input.h"
#include "cdrom.h"
#include "cdrom_media.h"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <cstring>
#include <memory>
#include <string>
#include <vector>

#ifdef __ANDROID__
#include <android/log.h>
#define GG_LOG(...) __android_log_print(ANDROID_LOG_INFO, "StormGrafxCore", __VA_ARGS__)
#else
#define GG_LOG(...) ((void)0)
#endif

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

struct GeargrafxInstance {
    StormEngineCallbacks cb{};
    void* user = nullptr;
    StormGrafxConfig cfg{};
    int platform = STORM_PLATFORM_TG16;
    std::unique_ptr<GeargrafxCore> core;
    storm::StormCompilerEngine compiler;

    std::vector<uint32_t> frame_rgba;
    std::vector<int16_t> audio_buf;
    uint32_t last_keys[2] = {0, 0};
    int16_t analog_lx = 0;
    int16_t analog_ly = 0;
    int16_t analog_rx = 0;
    int16_t analog_ry = 0;
    bool mouse_enabled = false;
    uint32_t mouse_buttons = 0;
    bool loaded = false;
    uint64_t frame_count = 0;

    void apply_keys_port(int port, uint32_t mask) {
        if (!core || port < 0 || port > 1) return;
        GG_Controllers ctrl = (port == 0) ? GG_CONTROLLER_1 : GG_CONTROLLER_2;
        struct Map { uint32_t storm; GG_Keys gg; };
        static const Map kMaps[] = {
            {STORM_KEY_UP, GG_KEY_UP},
            {STORM_KEY_DOWN, GG_KEY_DOWN},
            {STORM_KEY_LEFT, GG_KEY_LEFT},
            {STORM_KEY_RIGHT, GG_KEY_RIGHT},
            {STORM_KEY_I, GG_KEY_I},
            {STORM_KEY_II, GG_KEY_II},
            {STORM_KEY_III, GG_KEY_III},
            {STORM_KEY_IV, GG_KEY_IV},
            {STORM_KEY_V, GG_KEY_V},
            {STORM_KEY_VI, GG_KEY_VI},
            {STORM_KEY_RUN, GG_KEY_RUN},
            {STORM_KEY_SELECT, GG_KEY_SELECT},
        };
        /* Turbo toggles alternate I / II at 15 Hz */
        uint32_t eff = mask;
        if (port == 0 && mouse_enabled) {
            if (mouse_buttons & 1u) eff |= STORM_KEY_I;
            if (mouse_buttons & 2u) eff |= STORM_KEY_II;
        }
        if ((eff & STORM_KEY_TURBO_I) && ((frame_count & 2u) == 0)) eff |= STORM_KEY_I;
        if ((eff & STORM_KEY_TURBO_II) && ((frame_count & 2u) == 0)) eff |= STORM_KEY_II;

        for (const auto& m : kMaps) {
            if (eff & m.storm) core->KeyPressed(ctrl, m.gg);
            else core->KeyReleased(ctrl, m.gg);
        }
        last_keys[port] = mask;
    }
};

static StormEngineInstance* gg_create(const StormEngineCallbacks* cb, void* user) {
    auto* inst = new GeargrafxInstance();
    if (cb) inst->cb = *cb;
    inst->user = user;
    storm_grafx_get_default_config(&inst->cfg);
    inst->core = std::make_unique<GeargrafxCore>();
    inst->core->Init(nullptr, GG_PIXEL_RGBA8888);
    inst->frame_rgba.resize(1024 * 512, 0xFF000000u);
    inst->audio_buf.resize(8192 * 2, 0);
    inst->compiler.configure(1, STORM_COMPILER_AUTO, 128, "STORM COMPILER (HuC6280)");
    return reinterpret_cast<StormEngineInstance*>(inst);
}

static void gg_destroy(StormEngineInstance* h) {
    delete reinterpret_cast<GeargrafxInstance*>(h);
}

static void gg_configure(StormEngineInstance* h, const StormGrafxConfig* cfg, int platform) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !cfg) return;
    inst->cfg = *cfg;
    inst->platform = platform;
    inst->compiler.configure(cfg->enable_storm_compiler, cfg->storm_compiler_mode,
                             cfg->storm_compiler_cache_mb, "STORM COMPILER (HuC6280)", platform);
    if (inst->core && inst->core->GetInput()) {
        auto base_ctype = cfg->six_button_pad ? GG_CONTROLLER_AVENUE_PAD_6 : GG_CONTROLLER_STANDARD;
        inst->core->GetInput()->SetControllerType(GG_CONTROLLER_1, inst->mouse_enabled ? GG_CONTROLLER_MOUSE : base_ctype);
        inst->core->GetInput()->SetControllerType(GG_CONTROLLER_2, base_ctype);
    }
}

static int gg_load_media(StormEngineInstance* h, int platform, const char* file_path,
                         const uint8_t* buffer, size_t buffer_size, const char* bios_dir,
                         char* out_err, int err_cap) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core) return STORM_ERR_INVALID_ARG;
    inst->platform = platform;
    inst->compiler.reset();

    if (platform == STORM_PLATFORM_SGX) {
        inst->core->GetMedia()->SetConsoleType(GG_CONSOLE_SGX);
    } else if (platform == STORM_PLATFORM_TG16 || platform == STORM_PLATFORM_TURBOEXPRESS) {
        std::string low_name = file_path ? to_lower_str(file_path) : "";
        if (low_name.find("(usa)") != std::string::npos ||
            low_name.find("(u)") != std::string::npos ||
            low_name.find("[u]") != std::string::npos ||
            low_name.find("turbografx") != std::string::npos ||
            low_name.find("tg16") != std::string::npos) {
            inst->core->GetMedia()->SetConsoleType(GG_CONSOLE_TG16);
        } else if (low_name.find("(japan)") != std::string::npos ||
                   low_name.find("(j)") != std::string::npos ||
                   low_name.find("[j]") != std::string::npos ||
                   low_name.find("pc engine") != std::string::npos) {
            inst->core->GetMedia()->SetConsoleType(GG_CONSOLE_PCE);
        } else {
            inst->core->GetMedia()->SetConsoleType(GG_CONSOLE_AUTO);
        }
    } else {
        inst->core->GetMedia()->SetConsoleType(GG_CONSOLE_AUTO);
    }

    if (platform == STORM_PLATFORM_TGCD || (file_path && has_cd_ext(file_path))) {
        std::string syscard = storm::resolve_bios_file(
            bios_dir, {"tgcd", "pcecd", "pce"},
            {"syscard3.pce", "syscard3u.pce", "syscard3j.pce", "syscard2.pce", "syscard1.pce", "gexpress.pce"});
        GG_LOG("gg_load_media: CD platform=%d file='%s' syscard='%s'",
               platform, file_path ? file_path : "(null)", syscard.c_str());
        if (syscard.empty()) {
            if (out_err && err_cap > 0) {
                std::snprintf(out_err, err_cap, "Missing required BIOS: syscard3.pce");
            }
            return STORM_ERR_BIOS_MISSING;
        }
        if (!inst->core->LoadBios(syscard.c_str(), true)) {
            GG_LOG("gg_load_media: LoadBios FAILED for '%s'", syscard.c_str());
            if (out_err && err_cap > 0) {
                std::snprintf(out_err, err_cap, "Failed to load System Card BIOS: %s", syscard.c_str());
            }
            return STORM_ERR_BIOS_MISSING;
        }
        inst->core->GetMedia()->SetCDROMType(inst->cfg.arcade_card_enabled ? GG_CDROM_ARCADE_CARD : GG_CDROM_SUPER_CDROM);
    } else {
        GG_LOG("gg_load_media: HuCard platform=%d file='%s' buf_size=%zu",
               platform, file_path ? file_path : "(null)", buffer_size);
    }

    bool ok = false;
    if (buffer && buffer_size > 0 && !(file_path && has_cd_ext(file_path))) {
        ok = inst->core->LoadHuCardFromBuffer(buffer, static_cast<int>(buffer_size), file_path ? file_path : "rom.pce");
    } else if (file_path && file_path[0]) {
        ok = inst->core->LoadMedia(file_path, false);
    }

    if (!ok) {
        GG_LOG("gg_load_media: load FAILED for '%s'", file_path ? file_path : "(null)");
        if (out_err && err_cap > 0) {
            std::snprintf(out_err, err_cap, "STORM CORE failed to load media.");
        }
        return STORM_ERR_LOAD_FAILED;
    }
    GG_LOG("gg_load_media: load OK for '%s'", file_path ? file_path : "(null)");

    auto base_ctype = inst->cfg.six_button_pad ? GG_CONTROLLER_AVENUE_PAD_6 : GG_CONTROLLER_STANDARD;
    inst->core->GetInput()->SetControllerType(GG_CONTROLLER_1, inst->mouse_enabled ? GG_CONTROLLER_MOUSE : base_ctype);
    inst->core->GetInput()->SetControllerType(GG_CONTROLLER_2, base_ctype);
    inst->core->Pause(false);
    inst->loaded = true;
    inst->frame_count = 0;
    return STORM_OK;
}

static void gg_unload_media(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst) return;
    inst->loaded = false;
}

static void gg_reset(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->loaded) return;
    inst->core->ResetMedia(true);
    inst->compiler.reset();
}

static int gg_run_frame(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->loaded) return STORM_ERR_NOT_LOADED;

    ++inst->frame_count;
    inst->apply_keys_port(0, inst->last_keys[0]);
    inst->apply_keys_port(1, inst->last_keys[1]);

    if (inst->compiler.is_enabled() && inst->core->GetHuC6280() && inst->core->GetMemory()) {
        auto* ps = inst->core->GetHuC6280()->GetState();
        if (ps && ps->PC) {
            uint16_t pc = ps->PC->GetValue();
            uint8_t bank = inst->core->GetMemory()->GetBank(pc);
            inst->compiler.lookup_fast_pc(pc, bank);
        }
    }

    int sample_count = 0;
    inst->core->RunToVBlank(reinterpret_cast<u8*>(inst->frame_rgba.data()),
                            inst->audio_buf.data(), &sample_count, nullptr, true);

    GG_Runtime_Info rt{};
    inst->core->GetRuntimeInfo(rt);
    const int w = std::max(1, rt.screen_width);
    const int hpx = std::max(1, rt.screen_height);
    const float fps = (rt.fps > 1.0) ? static_cast<float>(rt.fps) : 59.826f;

    if (inst->cb.on_video_frame) {
        inst->cb.on_video_frame(inst->user, inst->frame_rgba.data(), w, hpx, fps);
    }
    if (inst->cb.on_audio_frames && sample_count > 0) {
        inst->cb.on_audio_frames(inst->user, inst->audio_buf.data(), sample_count / 2, 44100.0);
    }
    return STORM_OK;
}

static void gg_set_keys(StormEngineInstance* h, int port, uint32_t mask) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst) return;
    inst->apply_keys_port(port, mask);
}

static void gg_set_analog(StormEngineInstance* h, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst) return;
    inst->analog_lx = lx;
    inst->analog_ly = ly;
    inst->analog_rx = rx;
    inst->analog_ry = ry;
}

static void gg_set_mouse_enabled(StormEngineInstance* h, int enabled) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst) return;
    bool en = (enabled != 0);
    if (inst->mouse_enabled == en) return;
    inst->mouse_enabled = en;
    if (inst->core && inst->core->GetInput()) {
        auto base_ctype = inst->cfg.six_button_pad ? GG_CONTROLLER_AVENUE_PAD_6 : GG_CONTROLLER_STANDARD;
        inst->core->GetInput()->SetControllerType(GG_CONTROLLER_1, en ? GG_CONTROLLER_MOUSE : base_ctype);
    }
    if (!en) {
        inst->mouse_buttons = 0;
        inst->apply_keys_port(0, inst->last_keys[0]);
    }
}

static void gg_send_key(StormEngineInstance*, int, int) {}

static void gg_send_mouse(StormEngineInstance* h, int dx, int dy, uint32_t buttons) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetInput()) return;
    inst->mouse_buttons = buttons;
    inst->core->GetInput()->SetMouseDelta(dx, dy);
    if (inst->mouse_enabled) {
        inst->apply_keys_port(0, inst->last_keys[0]);
    }
}

static int gg_swap_media(StormEngineInstance* h, int slot, const char* path) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core) return STORM_ERR_NOT_LOADED;
    if (path && path[0]) {
        return inst->core->LoadMedia(path, false) ? STORM_OK : STORM_ERR_LOAD_FAILED;
    }
    return inst->core->SelectLaserDiscMedia(static_cast<u32>(std::max(0, slot))) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t gg_serialize_size(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->loaded) return 0;
    size_t sz = 0;
    inst->core->SaveState(static_cast<u8*>(nullptr), sz, false);
    return sz;
}

static int gg_serialize(StormEngineInstance* h, void* dst, size_t cap, size_t* out_size) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->loaded || !out_size) return STORM_ERR_NOT_LOADED;
    size_t sz = cap;
    if (!inst->core->SaveState(static_cast<u8*>(dst), sz, false)) return STORM_ERR_INVALID_ARG;
    *out_size = sz;
    return STORM_OK;
}

static int gg_unserialize(StormEngineInstance* h, const void* src, size_t size) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->loaded || !src || size == 0) return STORM_ERR_INVALID_ARG;
    return inst->core->LoadState(static_cast<const u8*>(src), size) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t gg_read_memory(StormEngineInstance* h, int region, uint32_t addr, uint8_t* dst, size_t len) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetMemory() || !dst || len == 0) return 0;
    Memory* mem = inst->core->GetMemory();
    uint8_t* base = nullptr;
    size_t cap = 0;
    switch (region) {
        case STORM_MEM_WRAM:
            base = mem->GetWorkingRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetWorkingRAMSize()));
            break;
        case STORM_MEM_CART_RAM:
            base = mem->GetBackupRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetBackupRAMSize()));
            if (cap == 0 || !base) {
                base = mem->GetCardRAM();
                cap = static_cast<size_t>(std::max(0, mem->GetCardRAMSize()));
            }
            break;
        case STORM_MEM_SYSTEM_BUS:
            for (size_t i = 0; i < len; ++i) {
                u8 v = 0;
                mem->TryPeek(static_cast<u16>((addr + i) & 0xFFFFu), &v);
                dst[i] = v;
            }
            return len;
        default:
            break;
    }
    if (!base || addr >= cap) return 0;
    size_t avail = std::min(len, cap - static_cast<size_t>(addr));
    std::memcpy(dst, base + addr, avail);
    return avail;
}

static int gg_write_memory(StormEngineInstance* h, int region, uint32_t addr, const uint8_t* src, size_t len) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetMemory() || !src || len == 0) return STORM_ERR_INVALID_ARG;
    Memory* mem = inst->core->GetMemory();
    if (region == STORM_MEM_WRAM) {
        uint8_t* base = mem->GetWorkingRAM();
        size_t cap = static_cast<size_t>(std::max(0, mem->GetWorkingRAMSize()));
        if (!base || addr >= cap) return STORM_ERR_INVALID_ARG;
        size_t avail = std::min(len, cap - static_cast<size_t>(addr));
        std::memcpy(base + addr, src, avail);
        inst->compiler.mark_smc_page(addr);
        return STORM_OK;
    }
    if (region == STORM_MEM_SYSTEM_BUS) {
        for (size_t i = 0; i < len; ++i) {
            mem->TryPoke(static_cast<u16>((addr + i) & 0xFFFFu), src[i]);
        }
        inst->compiler.mark_smc_page(addr);
        return STORM_OK;
    }
    return STORM_ERR_INVALID_ARG;
}

static int gg_get_sram(StormEngineInstance* h, const uint8_t** out_ptr, size_t* out_size) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetMemory() || !out_ptr || !out_size) return STORM_ERR_NOT_LOADED;
    Memory* mem = inst->core->GetMemory();
    *out_ptr = mem->GetBackupRAM();
    *out_size = static_cast<size_t>(std::max(0, mem->GetBackupRAMSize()));
    return (*out_ptr && *out_size > 0) ? STORM_OK : STORM_ERR_NOT_LOADED;
}

static int gg_set_sram(StormEngineInstance* h, const uint8_t* data, size_t size) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetMemory() || !data) return STORM_ERR_INVALID_ARG;
    Memory* mem = inst->core->GetMemory();
    uint8_t* dst = mem->GetBackupRAM();
    size_t cap = static_cast<size_t>(std::max(0, mem->GetBackupRAMSize()));
    if (!dst || cap == 0) return STORM_ERR_NOT_LOADED;
    std::memcpy(dst, data, std::min(cap, size));
    return STORM_OK;
}

static void gg_clear_cheats(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (inst && inst->core) inst->core->ClearCheats();
}

static int gg_add_cheat(StormEngineInstance* h, uint32_t addr, uint32_t val, const char* code) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core) return STORM_ERR_NOT_LOADED;
    if (code && inst->core->SetCheat(code)) return STORM_OK;
    char buf[32];
    std::snprintf(buf, sizeof(buf), "%06X:%02X", addr & 0xFFFFFFu, val & 0xFFu);
    return inst->core->SetCheat(buf) ? STORM_OK : STORM_ERR_INVALID_ARG;
}

static void gg_get_compiler_stats(StormEngineInstance* h, StormCompilerStats* out_stats) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (inst && out_stats) inst->compiler.get_stats(out_stats);
}

static const StormEngineVTable kGeargrafxVTable = {
    STORM_CORE_GEARGRAFX,
    "STORM CORE",
    gg_create,
    gg_destroy,
    gg_configure,
    gg_load_media,
    gg_unload_media,
    gg_reset,
    gg_run_frame,
    gg_set_keys,
    gg_set_analog,
    gg_set_mouse_enabled,
    gg_send_key,
    gg_send_mouse,
    gg_swap_media,
    gg_serialize_size,
    gg_serialize,
    gg_unserialize,
    gg_read_memory,
    gg_write_memory,
    gg_get_sram,
    gg_set_sram,
    gg_clear_cheats,
    gg_add_cheat,
    gg_get_compiler_stats,
};

} // namespace

extern "C" const StormEngineVTable* storm_get_geargrafx_engine(void) {
    return &kGeargrafxVTable;
}
