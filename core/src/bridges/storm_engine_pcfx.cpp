#include "storm_engine_api.h"
#include "storm_libretro_host.hpp"
#include "../storm_compiler.hpp"
#include "../storm_bios.hpp"

#include <algorithm>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <string>

#ifdef __ANDROID__
#include <android/log.h>
#define PCFX_LOG(...) __android_log_print(ANDROID_LOG_INFO, "StormGrafxCore", __VA_ARGS__)
#else
#define PCFX_LOG(...) ((void)0)
#endif

namespace fs = std::filesystem;

/* Page-granular SMC code-page bitmap for PC-FX 2 MB Work RAM (512 x 4 KB pages).
   Checked on every V810 RAM store in beetle-pcfx/mednafen/pcfx/mem-handler.inc. */
extern "C" uint64_t g_storm_v810_ram_code_pages[8] = {0, 0, 0, 0, 0, 0, 0, 0};

namespace {
    thread_local storm::StormCompilerEngine* tl_v810_compiler = nullptr;
    thread_local storm::V810JitRuntime*      tl_v810_jit = nullptr;
    thread_local uint8_t**                   tl_v810_fast_map = nullptr;

    struct V810Scope {
        storm::StormCompilerEngine* prev_c;
        storm::V810JitRuntime*      prev_j;
        uint8_t**                   prev_m;
        V810Scope(storm::StormCompilerEngine* c, storm::V810JitRuntime* j)
            : prev_c(tl_v810_compiler), prev_j(tl_v810_jit), prev_m(tl_v810_fast_map) {
            tl_v810_compiler = c;
            tl_v810_jit = j;
        }
        ~V810Scope() {
            tl_v810_compiler = prev_c;
            tl_v810_jit = prev_j;
            tl_v810_fast_map = prev_m;
        }
    };

    inline void mark_v810_ram_code_pages(uint32_t start_pc, uint32_t byte_span) {
        if (start_pc >= 0x00200000u) return;
        const uint32_t p_start = (start_pc >> 12) & 511u;
        const uint32_t end_addr = std::min<uint32_t>(start_pc + std::max<uint32_t>(byte_span, 2u) - 1u, 0x001FFFFFu);
        const uint32_t p_end = (end_addr >> 12) & 511u;
        for (uint32_t pg = p_start; pg <= p_end && pg < 512u; ++pg) {
            g_storm_v810_ram_code_pages[pg >> 6] |= (1ULL << (pg & 63u));
        }
    }

    const uint8_t* v810_peek_ptr(void*, uint32_t addr) {
        if (!tl_v810_fast_map) return nullptr;
        /* Allow both PC-FX 2 MB Work RAM (SMC-tracked via g_storm_v810_ram_code_pages)
           and immutable 1 MB BIOS ROM (0xFFF00000..0xFFFFFFFF). */
        const bool in_ram = (addr < 0x001FFFFEu);
        const bool in_bios = (addr >= 0xFFF00000u && addr <= 0xFFFFFFFDu);
        if (!in_ram && !in_bios) return nullptr;
        uint32_t p0 = addr >> 16;
        uint32_t p1 = (addr + 2u) >> 16;
        uint8_t* page = tl_v810_fast_map[p0];
        if (!page) return nullptr;
        if (p1 != p0 && tl_v810_fast_map[p1] != page) return nullptr;
        return &page[addr];
    }

    uint16_t v810_peek_u16(void*, uint32_t addr) {
        const uint8_t* p = v810_peek_ptr(nullptr, addr);
        if (!p) return 0xFFFFu;
        return static_cast<uint16_t>(p[0] | (static_cast<uint16_t>(p[1]) << 8));
    }
}

extern "C" void storm_v810_on_ram_write(uint32_t addr) {
    if (addr >= 0x00200000u) return;
    if (tl_v810_jit) {
        tl_v810_jit->invalidate_page(addr);
    }
    if (tl_v810_compiler) {
        tl_v810_compiler->on_smc_invalidation(addr);
    }
    /* V810JitRuntime::invalidate_page resets the cache on hit, so clear all tracked RAM page bits */
    std::memset(g_storm_v810_ram_code_pages, 0, sizeof(g_storm_v810_ram_code_pages));
}

extern "C" void storm_v810_on_ram_bulk_invalidate(void) {
    std::memset(g_storm_v810_ram_code_pages, 0, sizeof(g_storm_v810_ram_code_pages));
    if (tl_v810_jit) {
        tl_v810_jit->reset();
    }
    if (tl_v810_compiler) {
        tl_v810_compiler->on_smc_invalidation(0u);
    }
}

extern "C" uint32_t storm_v810_try_step(uint32_t pc, uint32_t max_cycles,
                                        uint32_t* p_reg, uint32_t* s_reg,
                                        uint8_t** fast_map, uint32_t* out_next_pc) {
    if (!tl_v810_compiler || !tl_v810_jit || !tl_v810_compiler->is_enabled() || !fast_map) {
        return 0;
    }
    if (!fast_map[pc >> 16]) return 0;

    tl_v810_fast_map = fast_map;
    storm::V810SuperBlock* blk = tl_v810_jit->get_or_build_block(
        pc, max_cycles, v810_peek_ptr, v810_peek_u16, nullptr, *tl_v810_compiler);
    if (!blk) return 0;

    if (pc < 0x00200000u) {
        mark_v810_ram_code_pages(pc, static_cast<uint32_t>(blk->op_count) * 4u + 4u);
    }

    uint32_t next_pc = pc;
    uint32_t cyc = tl_v810_jit->execute_superblock(blk, p_reg, s_reg, next_pc, max_cycles);
    if (out_next_pc) *out_next_pc = next_pc;
    return cyc;
}

namespace {

struct BeetlePcfxInstance {
    storm_lr::HostState host;
    storm::StormCompilerEngine compiler;
    storm::V810JitRuntime jit;
    unsigned cheat_slot = 0;
    bool initialized = false;
};

static StormEngineInstance* pcfx_create(const StormEngineCallbacks* cb, void* user) {
    auto* inst = new BeetlePcfxInstance();
    if (cb) inst->host.cb = *cb;
    inst->host.user = user;
    inst->host.cfg = {};
    inst->host.swap_xy_for_pce = false; /* Beetle PC-FX: X=III, Y=IV */
    inst->host.options["pcfx_nospritelimit"] = "enabled";
    inst->host.options["pcfx_rainbow_chromaip"] = "enabled";
    inst->compiler.configure(1, STORM_COMPILER_AUTO, 128, "STORM COMPILER (V810 Native JIT)");
    inst->jit.init(inst->compiler.cache_budget_bytes());
    return reinterpret_cast<StormEngineInstance*>(inst);
}

static void pcfx_destroy(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst) return;
    std::memset(g_storm_v810_ram_code_pages, 0, sizeof(g_storm_v810_ram_code_pages));
    V810Scope v810_guard(&inst->compiler, &inst->jit);
    storm_lr::active_host() = &inst->host;
    if (inst->host.loaded) retro_unload_game();
    if (inst->initialized) retro_deinit();
    storm_lr::active_host() = nullptr;
    delete inst;
}

static void pcfx_configure(StormEngineInstance* h, const StormGrafxConfig* cfg, int platform) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !cfg) return;
    inst->host.cfg = *cfg;
    inst->host.platform = platform;
    inst->compiler.configure(cfg->enable_storm_compiler, cfg->storm_compiler_mode,
                             cfg->storm_compiler_cache_mb, "STORM COMPILER (V810 Native JIT)", platform);
    inst->jit.init(inst->compiler.cache_budget_bytes());
    std::memset(g_storm_v810_ram_code_pages, 0, sizeof(g_storm_v810_ram_code_pages));
}

static int pcfx_load_media(StormEngineInstance* h, int platform, const char* file_path,
                           const uint8_t* /*buffer*/, size_t /*buffer_size*/, const char* bios_dir,
                           char* out_err, int err_cap) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !file_path || !file_path[0]) return STORM_ERR_INVALID_ARG;

    std::string pcfx_bios = storm::resolve_bios_file(
        bios_dir, {"pcfx", "pc-fx"},
        {"pcfx.rom", "pcfxbios.bin", "pcfxv101.bin", "pcfxga.rom"});
    if (pcfx_bios.empty()) {
        if (out_err && err_cap > 0) std::snprintf(out_err, err_cap, "Missing required BIOS: pcfx.rom");
        return STORM_ERR_BIOS_MISSING;
    }

    storm_lr::active_host() = &inst->host;
    V810Scope v810_guard(&inst->compiler, &inst->jit);

    if (inst->host.loaded) {
        retro_unload_game();
        inst->host.loaded = false;
    }

    inst->host.platform = platform;
    inst->host.system_dir = fs::u8path(pcfx_bios).parent_path().u8string();
    inst->host.options["pcfx_bios"] = fs::u8path(pcfx_bios).filename().u8string();
    inst->host.save_dir = inst->host.cfg.save_dir;
    inst->cheat_slot = 0;
    inst->compiler.reset();
    inst->jit.reset();
    std::memset(g_storm_v810_ram_code_pages, 0, sizeof(g_storm_v810_ram_code_pages));

    PCFX_LOG("pcfx_load_media: file='%s' bios='%s' sys_dir='%s'",
             file_path, pcfx_bios.c_str(), inst->host.system_dir.c_str());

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
    if (!retro_load_game(&gi)) {
        PCFX_LOG("pcfx_load_media: retro_load_game FAILED for '%s'", file_path);
        if (out_err && err_cap > 0) std::snprintf(out_err, err_cap, "STORM CORE failed to load PC-FX disc or BIOS.");
        storm_lr::active_host() = nullptr;
        return STORM_ERR_LOAD_FAILED;
    }

    struct retro_system_av_info av{};
    retro_get_system_av_info(&av);
    if (av.timing.fps > 1.0) inst->host.fps = static_cast<float>(av.timing.fps);
    if (av.timing.sample_rate > 1000.0) inst->host.sample_rate = av.timing.sample_rate;

    inst->host.loaded = true;
    retro_set_controller_port_device(0, inst->host.mouse_enabled ? RETRO_DEVICE_MOUSE : RETRO_DEVICE_JOYPAD);
    retro_set_controller_port_device(1, RETRO_DEVICE_JOYPAD);
    PCFX_LOG("pcfx_load_media: retro_load_game OK fps=%.2f sample_rate=%.1f",
             inst->host.fps, inst->host.sample_rate);
    storm_lr::active_host() = nullptr;
    return STORM_OK;
}

static void pcfx_unload_media(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    V810Scope v810_guard(&inst->compiler, &inst->jit);
    retro_unload_game();
    inst->host.loaded = false;
    std::memset(g_storm_v810_ram_code_pages, 0, sizeof(g_storm_v810_ram_code_pages));
    storm_lr::active_host() = nullptr;
}

static void pcfx_reset(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    V810Scope v810_guard(&inst->compiler, &inst->jit);
    retro_reset();
    inst->compiler.reset();
    inst->jit.reset();
    std::memset(g_storm_v810_ram_code_pages, 0, sizeof(g_storm_v810_ram_code_pages));
    storm_lr::active_host() = nullptr;
}

static int pcfx_run_frame(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    V810Scope v810_guard(&inst->compiler, &inst->jit);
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

static void pcfx_set_keys(StormEngineInstance* h, int port, uint32_t mask) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (inst && port >= 0 && port < storm_lr::HostState::kMaxPorts) {
        inst->host.joy_masks[port] = mask;
    }
}

static void pcfx_set_analog(StormEngineInstance* h, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst) return;
    inst->host.analog_lx = lx;
    inst->host.analog_ly = ly;
    inst->host.analog_rx = rx;
    inst->host.analog_ry = ry;
}

static void pcfx_set_mouse_enabled(StormEngineInstance* h, int enabled) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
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

static void pcfx_send_key(StormEngineInstance*, int, int) {}

static void pcfx_send_mouse(StormEngineInstance* h, int dx, int dy, uint32_t buttons) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst) return;
    inst->host.mouse_dx += dx;
    inst->host.mouse_dy += dy;
    inst->host.mouse_buttons = buttons;
}

static int pcfx_swap_media(StormEngineInstance* h, int slot, const char* path) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    int rc = storm_lr::swap_disc_media(&inst->host, slot, path);
    storm_lr::active_host() = nullptr;
    return rc;
}

static size_t pcfx_serialize_size(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded) return 0;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    storm_lr::active_host() = nullptr;
    return sz;
}

static int pcfx_serialize(StormEngineInstance* h, void* dst, size_t cap, size_t* out_size) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded || !out_size) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    size_t sz = retro_serialize_size();
    bool ok = (sz > 0 && sz <= cap && retro_serialize(dst, sz));
    storm_lr::active_host() = nullptr;
    if (!ok) return STORM_ERR_INVALID_ARG;
    *out_size = sz;
    return STORM_OK;
}

static int pcfx_unserialize(StormEngineInstance* h, const void* src, size_t size) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded || !src || size == 0) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    V810Scope v810_guard(&inst->compiler, &inst->jit);
    bool ok = retro_unserialize(src, size);
    storm_lr::active_host() = nullptr;
    return ok ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t pcfx_get_memory_size(StormEngineInstance* h, int region) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded) return 0;
    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_CART_RAM || region == STORM_MEM_BRAM)
        ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    return cap;
}

static size_t pcfx_read_memory(StormEngineInstance* h, int region, uint32_t addr, uint8_t* dst, size_t len) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded || !dst || len == 0) return 0;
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

static int pcfx_write_memory(StormEngineInstance* h, int region, uint32_t addr, const uint8_t* src, size_t len) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded || !src || len == 0) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    unsigned rtype = (region == STORM_MEM_CART_RAM || region == STORM_MEM_BRAM)
        ? RETRO_MEMORY_SAVE_RAM : RETRO_MEMORY_SYSTEM_RAM;
    auto* base = static_cast<uint8_t*>(retro_get_memory_data(rtype));
    size_t cap = retro_get_memory_size(rtype);
    storm_lr::active_host() = nullptr;
    if (!base || addr >= cap) return STORM_ERR_INVALID_ARG;
    size_t avail = std::min(len, cap - addr);
    std::memcpy(base + addr, src, avail);
    if (rtype == RETRO_MEMORY_SYSTEM_RAM) {
        V810Scope v810_guard(&inst->compiler, &inst->jit);
        storm_v810_on_ram_write(addr);
    }
    return STORM_OK;
}

static int pcfx_get_sram(StormEngineInstance* h, const uint8_t** out_ptr, size_t* out_size) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded || !out_ptr || !out_size) return STORM_ERR_NOT_LOADED;
    storm_lr::active_host() = &inst->host;
    *out_ptr = static_cast<const uint8_t*>(retro_get_memory_data(RETRO_MEMORY_SAVE_RAM));
    *out_size = retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    storm_lr::active_host() = nullptr;
    return (*out_ptr && *out_size > 0) ? STORM_OK : STORM_ERR_NOT_LOADED;
}

static int pcfx_set_sram(StormEngineInstance* h, const uint8_t* data, size_t size) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded || !data) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    auto* dst = static_cast<uint8_t*>(retro_get_memory_data(RETRO_MEMORY_SAVE_RAM));
    size_t cap = retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    storm_lr::active_host() = nullptr;
    if (!dst || cap == 0) return STORM_ERR_NOT_LOADED;
    std::memcpy(dst, data, std::min(cap, size));
    return STORM_OK;
}

static void pcfx_clear_cheats(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst) return;
    inst->cheat_slot = 0;
    if (!inst->host.loaded) return;
    storm_lr::active_host() = &inst->host;
    retro_cheat_reset();
    storm_lr::active_host() = nullptr;
}

static int pcfx_add_cheat(StormEngineInstance* h, uint32_t, uint32_t, const char* code) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || !inst->host.loaded || !code) return STORM_ERR_INVALID_ARG;
    storm_lr::active_host() = &inst->host;
    retro_cheat_set(inst->cheat_slot++, true, code);
    storm_lr::active_host() = nullptr;
    return STORM_OK;
}

static void pcfx_get_compiler_stats(StormEngineInstance* h, StormCompilerStats* out_stats) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (inst && out_stats) inst->compiler.get_stats(out_stats);
}

static void pcfx_set_overclock(StormEngineInstance*, int) {}

static void pcfx_set_turbo_speed(StormEngineInstance* h, int port, int speed_i, int speed_ii) {
    auto* inst = reinterpret_cast<BeetlePcfxInstance*>(h);
    if (!inst || port < 0 || port >= storm_lr::HostState::kMaxPorts) return;
    inst->host.turbo_speed_i[port] = std::clamp<int>(speed_i, STORM_TURBO_OFF, STORM_TURBO_HIGH);
    inst->host.turbo_speed_ii[port] = std::clamp<int>(speed_ii, STORM_TURBO_OFF, STORM_TURBO_HIGH);
}

static void pcfx_set_keyboard_layout(StormEngineInstance*, int) {}

static const StormEngineVTable kBeetlePcfxVTable = {
    STORM_CORE_BEETLE_PCFX,
    "STORM CORE",
    pcfx_create, pcfx_destroy, pcfx_configure, pcfx_load_media, pcfx_unload_media,
    pcfx_reset, pcfx_run_frame, pcfx_set_keys, pcfx_set_analog, pcfx_set_mouse_enabled, pcfx_send_key, pcfx_send_mouse,
    pcfx_swap_media, pcfx_serialize_size, pcfx_serialize, pcfx_unserialize,
    pcfx_read_memory, pcfx_write_memory, pcfx_get_sram, pcfx_set_sram,
    pcfx_clear_cheats, pcfx_add_cheat, pcfx_get_compiler_stats,
    pcfx_get_memory_size, pcfx_set_overclock, pcfx_set_turbo_speed, pcfx_set_keyboard_layout,
};

} // namespace

extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_pcfx_entry(void) {
    return &kBeetlePcfxVTable;
}

#ifndef STORM_GRAFX_STATIC_ENGINES
extern "C" STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_entry(void) {
    return storm_engine_pcfx_entry();
}
#endif
