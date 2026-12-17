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

static constexpr int kGgMaxPorts = 5;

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

static GG_Controllers port_to_gg_controller(int port) {
    switch (port) {
        case 0: return GG_CONTROLLER_1;
        case 1: return GG_CONTROLLER_2;
        case 2: return GG_CONTROLLER_3;
        case 3: return GG_CONTROLLER_4;
        case 4: return GG_CONTROLLER_5;
        default: return GG_CONTROLLER_1;
    }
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
    std::vector<uint8_t> sram_pack_buf;
    uint32_t last_keys[kGgMaxPorts] = {0, 0, 0, 0, 0};
    int turbo_speed_i[kGgMaxPorts] = {0, 0, 0, 0, 0};
    int turbo_speed_ii[kGgMaxPorts] = {0, 0, 0, 0, 0};
    int16_t analog_lx = 0;
    int16_t analog_ly = 0;
    int16_t analog_rx = 0;
    int16_t analog_ry = 0;
    bool mouse_enabled = false;
    uint32_t mouse_buttons = 0;
    bool loaded = false;
    uint64_t frame_count = 0;

    void apply_controller_types() {
        if (!core || !core->GetInput()) return;
        auto base_ctype = cfg.six_button_pad ? GG_CONTROLLER_AVENUE_PAD_6 : GG_CONTROLLER_STANDARD;
        core->GetInput()->EnableTurboTap(true);
        core->GetInput()->SetControllerType(GG_CONTROLLER_1, mouse_enabled ? GG_CONTROLLER_MOUSE : base_ctype);
        for (int p = 1; p < kGgMaxPorts; ++p) {
            core->GetInput()->SetControllerType(port_to_gg_controller(p), base_ctype);
        }
    }

    void apply_keys_port(int port, uint32_t mask) {
        if (!core || port < 0 || port >= kGgMaxPorts) return;
        GG_Controllers ctrl = port_to_gg_controller(port);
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

        uint32_t eff = mask;
        if (port == 0 && mouse_enabled) {
            if (mouse_buttons & 1u) eff |= STORM_KEY_I;
            if (mouse_buttons & 2u) eff |= STORM_KEY_II;
        }

        /* Held-only 3-position Turbo switch (GRAFX-061): OFF / MED ~7.5Hz / HIGH ~15Hz */
        int spd_i = turbo_speed_i[port];
        if (spd_i <= 0) {
            if (eff & STORM_KEY_TURBO_I) spd_i = STORM_TURBO_HIGH;
            else if (eff & STORM_KEY_TURBO_I_MED) spd_i = STORM_TURBO_MED;
        }
        int spd_ii = turbo_speed_ii[port];
        if (spd_ii <= 0) {
            if (eff & STORM_KEY_TURBO_II) spd_ii = STORM_TURBO_HIGH;
            else if (eff & STORM_KEY_TURBO_II_MED) spd_ii = STORM_TURBO_MED;
        }

        if ((eff & STORM_KEY_I) && spd_i > STORM_TURBO_OFF) {
            const bool on = (spd_i >= STORM_TURBO_HIGH)
                ? ((frame_count & 2u) == 0u)
                : ((frame_count & 4u) == 0u);
            if (!on) eff &= ~STORM_KEY_I;
        }
        if ((eff & STORM_KEY_II) && spd_ii > STORM_TURBO_OFF) {
            const bool on = (spd_ii >= STORM_TURBO_HIGH)
                ? ((frame_count & 2u) == 0u)
                : ((frame_count & 4u) == 0u);
            if (!on) eff &= ~STORM_KEY_II;
        }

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
    inst->compiler.configure(1, STORM_COMPILER_COMPATIBILITY, 64, "STORM COMPILER (HuC6280 Interpreter)");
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
    /* Honest interpreter telemetry (GRAFX-019) */
    inst->compiler.configure(cfg->enable_storm_compiler, STORM_COMPILER_COMPATIBILITY,
                             cfg->storm_compiler_cache_mb, "STORM COMPILER (HuC6280 Interpreter)", platform);
    inst->apply_controller_types();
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
    } else if (platform == STORM_PLATFORM_PC_ENGINE) {
        inst->core->GetMedia()->SetConsoleType(GG_CONSOLE_PCE);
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

    const bool is_cd_platform =
        (platform == STORM_PLATFORM_TGCD || platform == STORM_PLATFORM_PC_ENGINE_CD ||
         (file_path && has_cd_ext(file_path)));

    if (is_cd_platform) {
        std::string syscard = storm::resolve_bios_file(
            bios_dir, {"tgcd", "pcecd", "pce"},
            {"syscard3.pce", "syscard3u.pce", "syscard3j.pce", "syscard2.pce", "syscard2u.pce", "syscard1.pce", "gexpress.pce", "gecard.pce"});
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

    inst->apply_controller_types();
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
    for (int p = 0; p < kGgMaxPorts; ++p) {
        inst->apply_keys_port(p, inst->last_keys[p]);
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
    inst->apply_controller_types();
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

static size_t gg_get_memory_size(StormEngineInstance* h, int region) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetMemory()) return 0;
    Memory* mem = inst->core->GetMemory();
    switch (region) {
        case STORM_MEM_WRAM:
            return static_cast<size_t>(std::max(0, mem->GetWorkingRAMSize()));
        case STORM_MEM_CD_RAM:
            return static_cast<size_t>(std::max(0, mem->GetCDROMRAMSize()));
        case STORM_MEM_SYSCARD_RAM:
            return static_cast<size_t>(std::max(0, mem->GetCardRAMSize()));
        case STORM_MEM_ARCADE_RAM:
            return static_cast<size_t>(std::max(0, mem->GetArcadeCardRAMSize()));
        case STORM_MEM_BRAM:
        case STORM_MEM_CART_RAM: {
            size_t b = static_cast<size_t>(std::max(0, mem->GetBackupRAMSize()));
            if (b > 0) return b;
            return static_cast<size_t>(std::max(0, mem->GetCardRAMSize()));
        }
        case STORM_MEM_SYSTEM_BUS:
            return 0x10000u;
        default:
            return 0;
    }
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
        case STORM_MEM_CD_RAM:
            base = mem->GetCDROMRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetCDROMRAMSize()));
            break;
        case STORM_MEM_SYSCARD_RAM:
            base = mem->GetCardRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetCardRAMSize()));
            break;
        case STORM_MEM_ARCADE_RAM:
            base = mem->GetArcadeRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetArcadeCardRAMSize()));
            break;
        case STORM_MEM_BRAM:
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
    uint8_t* base = nullptr;
    size_t cap = 0;
    switch (region) {
        case STORM_MEM_WRAM:
            base = mem->GetWorkingRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetWorkingRAMSize()));
            break;
        case STORM_MEM_CD_RAM:
            base = mem->GetCDROMRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetCDROMRAMSize()));
            break;
        case STORM_MEM_SYSCARD_RAM:
            base = mem->GetCardRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetCardRAMSize()));
            break;
        case STORM_MEM_ARCADE_RAM:
            base = mem->GetArcadeRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetArcadeCardRAMSize()));
            break;
        case STORM_MEM_BRAM:
        case STORM_MEM_CART_RAM:
            base = mem->GetBackupRAM();
            cap = static_cast<size_t>(std::max(0, mem->GetBackupRAMSize()));
            break;
        case STORM_MEM_SYSTEM_BUS:
            for (size_t i = 0; i < len; ++i) {
                mem->TryPoke(static_cast<u16>((addr + i) & 0xFFFFu), src[i]);
            }
            return STORM_OK;
        default:
            return STORM_ERR_INVALID_ARG;
    }
    if (!base || addr >= cap) return STORM_ERR_INVALID_ARG;
    size_t avail = std::min(len, cap - static_cast<size_t>(addr));
    std::memcpy(base + addr, src, avail);
    return STORM_OK;
}

/* GRAFX-049: Persist BackupRAM (standard 2 KB HUBM) AND HuCard CardRAM (e.g. Populous 32 KB) */
static int gg_get_sram(StormEngineInstance* h, const uint8_t** out_ptr, size_t* out_size) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetMemory() || !out_ptr || !out_size) return STORM_ERR_NOT_LOADED;
    Memory* mem = inst->core->GetMemory();
    const uint8_t* bram = mem->GetBackupRAM();
    const size_t bram_sz = static_cast<size_t>(std::max(0, mem->GetBackupRAMSize()));
    const uint8_t* cram = mem->GetCardRAM();
    const size_t cram_sz = static_cast<size_t>(std::max(0, mem->GetCardRAMSize()));
    const bool is_hucard_cram = (cram && cram_sz > 0 && inst->core->GetMedia() && !inst->core->GetMedia()->IsCDROM());

    if (bram && bram_sz > 0 && is_hucard_cram) {
        inst->sram_pack_buf.resize(bram_sz + cram_sz);
        std::memcpy(inst->sram_pack_buf.data(), bram, bram_sz);
        std::memcpy(inst->sram_pack_buf.data() + bram_sz, cram, cram_sz);
        *out_ptr = inst->sram_pack_buf.data();
        *out_size = inst->sram_pack_buf.size();
        return STORM_OK;
    }
    if (bram && bram_sz > 0) {
        *out_ptr = bram;
        *out_size = bram_sz;
        return STORM_OK;
    }
    if (cram && cram_sz > 0) {
        *out_ptr = cram;
        *out_size = cram_sz;
        return STORM_OK;
    }
    return STORM_ERR_NOT_LOADED;
}

static int gg_set_sram(StormEngineInstance* h, const uint8_t* data, size_t size) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || !inst->core || !inst->core->GetMemory() || !data || size == 0) return STORM_ERR_INVALID_ARG;
    Memory* mem = inst->core->GetMemory();
    uint8_t* bram = mem->GetBackupRAM();
    const size_t bram_sz = static_cast<size_t>(std::max(0, mem->GetBackupRAMSize()));
    uint8_t* cram = mem->GetCardRAM();
    const size_t cram_sz = static_cast<size_t>(std::max(0, mem->GetCardRAMSize()));

    if (bram && bram_sz > 0) {
        const size_t n = std::min(bram_sz, size);
        std::memcpy(bram, data, n);
        if (size > bram_sz && cram && cram_sz > 0) {
            std::memcpy(cram, data + bram_sz, std::min(cram_sz, size - bram_sz));
        }
        return STORM_OK;
    }
    if (cram && cram_sz > 0) {
        std::memcpy(cram, data, std::min(cram_sz, size));
        return STORM_OK;
    }
    return STORM_ERR_NOT_LOADED;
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
    if (inst && out_stats) {
        inst->compiler.get_stats(out_stats);
        out_stats->native_jit_active = 0;
    }
}

static void gg_set_overclock(StormEngineInstance*, int) {}

static void gg_set_turbo_speed(StormEngineInstance* h, int port, int speed_i, int speed_ii) {
    auto* inst = reinterpret_cast<GeargrafxInstance*>(h);
    if (!inst || port < 0 || port >= kGgMaxPorts) return;
    inst->turbo_speed_i[port] = std::clamp<int>(speed_i, STORM_TURBO_OFF, STORM_TURBO_HIGH);
    inst->turbo_speed_ii[port] = std::clamp<int>(speed_ii, STORM_TURBO_OFF, STORM_TURBO_HIGH);
}

static void gg_set_keyboard_layout(StormEngineInstance*, int) {}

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
    gg_get_memory_size,
    gg_set_overclock,
    gg_set_turbo_speed,
    gg_set_keyboard_layout,
};

} // namespace

extern "C" const StormEngineVTable* storm_get_geargrafx_engine(void) {
    return &kGeargrafxVTable;
}
