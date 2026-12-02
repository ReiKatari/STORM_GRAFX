#include "storm_engine_api.h"
#include "../storm_compiler.hpp"
#include "../storm_bios.hpp"
#include "../storm_p6_compat_roms.h"

#include "pc6001v.h"
#include "config.h"
#include "graph.h"
#include "keyboard.h"
#include "../../third_party/pc6001vx/src/memory.h"
#include "osd.h"
#include "p6el.h"
#include "p6vm.h"
#include "schedule.h"
#include "sound.h"
#include "vdg.h"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

namespace fs = std::filesystem;

namespace storm_p6_osd {
    extern P6VPATH g_config_path;
    extern std::mutex g_mutex;
    extern std::vector<uint32_t> g_framebuffer;
    extern int g_fb_width;
    extern int g_fb_height;
    extern std::vector<int16_t> g_audio_samples;
}

namespace {

static std::string to_lower_str(std::string s) {
    for (char& c : s) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return s;
}

static void write_bytes_if_missing(const fs::path& dst, const uint8_t* data, size_t len) {
    std::error_code ec;
    if (fs::exists(dst, ec) && fs::file_size(dst, ec) == len) return;
    fs::create_directories(dst.parent_path(), ec);
    std::ofstream f(dst, std::ios::binary | std::ios::trunc);
    if (f) f.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(len));
}

/* Generate crisp 8x8 ASCII bitmap font into CGROM if real NEC CGROM is absent */
static void write_fallback_cgrom(const fs::path& dst, size_t size_bytes) {
    std::error_code ec;
    if (fs::exists(dst, ec) && fs::file_size(dst, ec) >= size_bytes) return;
    std::vector<uint8_t> cg(size_bytes, 0x00);
    /* Minimal readable 8x8 glyph patterns for printable ASCII 0x20..0x7E */
    static const uint8_t glyphs[12][8] = {
        {0x00,0x00,0x00,0x00,0x00,0x00,0x00,0x00}, /* space */
        {0x3C,0x66,0x6E,0x76,0x66,0x66,0x3C,0x00}, /* 0 */
        {0x18,0x38,0x18,0x18,0x18,0x18,0x7E,0x00}, /* 1 */
        {0x3C,0x66,0x06,0x1C,0x30,0x60,0x7E,0x00}, /* 2 */
        {0x7C,0x66,0x66,0x7E,0x66,0x66,0x66,0x00}, /* A */
        {0x7C,0x66,0x66,0x7C,0x66,0x66,0x7C,0x00}, /* B */
        {0x3C,0x66,0x60,0x60,0x60,0x66,0x3C,0x00}, /* C */
        {0x7E,0x60,0x60,0x7C,0x60,0x60,0x7E,0x00}, /* E */
        {0x3C,0x66,0x60,0x6E,0x66,0x66,0x3C,0x00}, /* G */
        {0x66,0x66,0x66,0x7E,0x66,0x66,0x66,0x00}, /* H */
        {0x7C,0x66,0x66,0x7C,0x6C,0x66,0x66,0x00}, /* R */
        {0xFF,0x81,0x81,0x81,0x81,0x81,0xFF,0x00}, /* block */
    };
    for (int ch = 0x20; ch < 0x80; ++ch) {
        int gidx = 11;
        if (ch == ' ') gidx = 0;
        else if (ch >= '0' && ch <= '2') gidx = 1 + (ch - '0');
        else if (ch == 'A' || ch == 'a') gidx = 4;
        else if (ch == 'B' || ch == 'b') gidx = 5;
        else if (ch == 'C' || ch == 'c') gidx = 6;
        else if (ch == 'E' || ch == 'e') gidx = 7;
        else if (ch == 'G' || ch == 'g') gidx = 8;
        else if (ch == 'H' || ch == 'h') gidx = 9;
        else if (ch == 'R' || ch == 'r') gidx = 10;
        size_t off = static_cast<size_t>(ch) * 8u;
        if (off + 8 <= cg.size()) std::memcpy(cg.data() + off, glyphs[gidx], 8);
    }
    fs::create_directories(dst.parent_path(), ec);
    std::ofstream f(dst, std::ios::binary | std::ios::trunc);
    if (f) f.write(reinterpret_cast<const char*>(cg.data()), static_cast<std::streamsize>(cg.size()));
}

} // anonymous namespace

class StormEL6 final : public EL6 {
public:
    bool StepOneFrame() {
        if (!vm || !graph || !snd) return false;
        vm->key->ScanMatrix();
        EmuVSYNC();
        SoundUpdate(0);
        vm->vdg->UpdateBackBuf();
        graph->DrawScreen();
        return true;
    }

    P6KEYsym MapNecKey(int nec_scancode) {
        switch (nec_scancode) {
            case STORM_NEC_KEY_ESC:       return KP6_ESC;
            case STORM_NEC_KEY_RETURN:    return KP6_RETURN;
            case STORM_NEC_KEY_SPACE:     return KP6_SPACE;
            case STORM_NEC_KEY_TAB:       return KP6_TAB;
            case STORM_NEC_KEY_SHIFT:     return KP6_SHIFT;
            case STORM_NEC_KEY_CTRL:      return KP6_CTRL;
            case STORM_NEC_KEY_GRAPH:     return KP6_GRAPH;
            case STORM_NEC_KEY_STOP:      return KP6_STOP;
            case STORM_NEC_KEY_KANA:      return KP6_KANA;
            case STORM_NEC_KEY_UP:        return KP6_UP;
            case STORM_NEC_KEY_DOWN:      return KP6_DOWN;
            case STORM_NEC_KEY_LEFT:      return KP6_LEFT;
            case STORM_NEC_KEY_RIGHT:     return KP6_RIGHT;
            case STORM_NEC_KEY_F1:        return KP6_F1;
            case STORM_NEC_KEY_F2:        return KP6_F2;
            case STORM_NEC_KEY_F3:        return KP6_F3;
            case STORM_NEC_KEY_F4:        return KP6_F4;
            case STORM_NEC_KEY_F5:        return KP6_F5;
            default: break;
        }
        if (nec_scancode >= STORM_NEC_KEY_ASCII_BASE) {
            int ch = std::toupper(nec_scancode - STORM_NEC_KEY_ASCII_BASE);
            if (ch >= '1' && ch <= '9') return static_cast<P6KEYsym>(KP6_1 + (ch - '1'));
            if (ch == '0') return KP6_0;
            if (ch >= 'A' && ch <= 'Z') return static_cast<P6KEYsym>(KP6_A + (ch - 'A'));
            if (ch == ' ') return KP6_SPACE;
            if (ch == '-') return KP6_MINUS;
            if (ch == ',') return KP6_COMMA;
            if (ch == '.') return KP6_PERIOD;
            if (ch == '/') return KP6_SLASH;
        }
        return KP6_UNKNOWN;
    }

    void ApplyGamepad(uint32_t mask) {
        if (!vm || !vm->key) return;
        BYTE joy0 = 0;
        if (mask & STORM_KEY_UP)    joy0 |= 0x01;
        if (mask & STORM_KEY_DOWN)  joy0 |= 0x02;
        if (mask & STORM_KEY_LEFT)  joy0 |= 0x04;
        if (mask & STORM_KEY_RIGHT) joy0 |= 0x08;
        if (mask & STORM_KEY_I)     joy0 |= 0x10;
        if (mask & STORM_KEY_II)    joy0 |= 0x20;
        vm->key->UpdateMatrixJoy(joy0, 0);
        if (mask & STORM_KEY_RUN)    vm->key->UpdateMatrixP6Key(KP6_RETURN, true);
        if (mask & STORM_KEY_SELECT) vm->key->UpdateMatrixP6Key(KP6_SPACE, true);
    }

    void SendKey(int nec_scancode, bool pressed) {
        if (!vm || !vm->key) return;
        P6KEYsym p6k = MapNecKey(nec_scancode);
        if (p6k != KP6_UNKNOWN) {
            vm->key->UpdateMatrixP6Key(p6k, pressed);
        }
    }

    void ResetVm() { UI_Reset(); }
    bool MountTape(const P6VPATH& p) { return TapeMount(p); }
    void UnmountTape() { TapeUnmount(); }
    bool MountDisk(int drv, const P6VPATH& p) { return DiskMount(drv, p); }
    void UnmountDisk(int drv) { DiskUnmount(drv); }

    uint32_t GetPC() const {
        return (vm && vm->cpum) ? vm->cpum->GetPCFast() : 0u;
    }

    uint8_t ReadMem(uint32_t addr) const {
        return (vm && vm->mem) ? vm->mem->Read(static_cast<WORD>(addr & 0xFFFFu)) : 0u;
    }
};

namespace {
struct Pc6001Instance {
    StormEngineCallbacks cb{};
    void* user = nullptr;
    StormGrafxConfig cfg{};
    int platform = STORM_PLATFORM_PC6001;
    std::shared_ptr<CFG6> p6cfg;
    std::unique_ptr<StormEL6> el;
    storm::StormCompilerEngine compiler;
    fs::path temp_rom_dir;
    bool loaded = false;
    uint32_t last_keys = 0;

    void prepare_rom_dir(int plat, const char* bios_dir) {
        std::error_code ec;
        temp_rom_dir = fs::temp_directory_path(ec) / "storm_grafx_p6" / (plat == STORM_PLATFORM_PC6601 ? "roms66" : "roms60");
        storm_p6_osd::g_config_path = fs::temp_directory_path(ec) / "storm_grafx_p6";
        fs::create_directories(temp_rom_dir, ec);

        auto copy_user_or_compat = [&](const char* fname, const uint8_t* fallback, size_t fallback_sz, const std::vector<std::string>& subdirs) {
            std::string found = storm::resolve_bios_file(bios_dir, subdirs, {fname});
            fs::path dst = temp_rom_dir / fname;
            if (!found.empty()) {
                fs::copy_file(fs::u8path(found), dst, fs::copy_options::overwrite_existing, ec);
            } else if (fallback && fallback_sz > 0) {
                write_bytes_if_missing(dst, fallback, fallback_sz);
            }
        };

        if (plat == STORM_PLATFORM_PC6601) {
            std::vector<std::string> dirs = {"pc6601", "pc-6601", "pc6001", "p6"};
            copy_user_or_compat("BASICROM.66", p6_compat_basic66, sizeof(p6_compat_basic66), dirs);
            copy_user_or_compat("SUBCPU.66", p6_compat_subcpu66, sizeof(p6_compat_subcpu66), dirs);
            copy_user_or_compat("VOICEROM.66", p6_compat_voice66, sizeof(p6_compat_voice66), dirs);

            std::string cg1 = storm::resolve_bios_file(bios_dir, dirs, {"CGROM60.66"});
            if (!cg1.empty()) fs::copy_file(fs::u8path(cg1), temp_rom_dir / "CGROM60.66", fs::copy_options::overwrite_existing, ec);
            else write_fallback_cgrom(temp_rom_dir / "CGROM60.66", 8192);

            std::string cg2 = storm::resolve_bios_file(bios_dir, dirs, {"CGROM66.66"});
            if (!cg2.empty()) fs::copy_file(fs::u8path(cg2), temp_rom_dir / "CGROM66.66", fs::copy_options::overwrite_existing, ec);
            else write_fallback_cgrom(temp_rom_dir / "CGROM66.66", 8192);

            std::string kj = storm::resolve_bios_file(bios_dir, dirs, {"KANJIROM.66"});
            if (!kj.empty()) fs::copy_file(fs::u8path(kj), temp_rom_dir / "KANJIROM.66", fs::copy_options::overwrite_existing, ec);
            else {
                std::vector<uint8_t> zeros(32768, 0);
                write_bytes_if_missing(temp_rom_dir / "KANJIROM.66", zeros.data(), zeros.size());
            }
        } else {
            std::vector<std::string> dirs = {"pc6001", "pc-6001", "p6"};
            copy_user_or_compat("BASICROM.60", p6_compat_basic60, sizeof(p6_compat_basic60), dirs);
            copy_user_or_compat("SUBCPU.60", p6_compat_subcpu60, sizeof(p6_compat_subcpu60), dirs);
            std::string cg = storm::resolve_bios_file(bios_dir, dirs, {"CGROM60.60"});
            if (!cg.empty()) fs::copy_file(fs::u8path(cg), temp_rom_dir / "CGROM60.60", fs::copy_options::overwrite_existing, ec);
            else write_fallback_cgrom(temp_rom_dir / "CGROM60.60", 4096);
        }
    }
};

static StormEngineInstance* p6_create(const StormEngineCallbacks* cb, void* user) {
    auto* inst = new Pc6001Instance();
    if (cb) inst->cb = *cb;
    inst->user = user;
    storm_grafx_get_default_config(&inst->cfg);
    inst->compiler.configure(1, STORM_COMPILER_MAX, 128, "STORM COMPILER (Z80 P6)");
    return reinterpret_cast<StormEngineInstance*>(inst);
}

static void p6_destroy(StormEngineInstance* h) {
    delete reinterpret_cast<Pc6001Instance*>(h);
}

static void p6_configure(StormEngineInstance* h, const StormGrafxConfig* cfg, int platform) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !cfg) return;
    inst->cfg = *cfg;
    inst->platform = platform;
    inst->compiler.configure(cfg->enable_storm_compiler, cfg->storm_compiler_mode,
                             cfg->storm_compiler_cache_mb, "STORM COMPILER (Z80 P6)");
}

static int p6_load_media(StormEngineInstance* h, int platform, const char* file_path,
                         const uint8_t* buffer, size_t buffer_size, const char* bios_dir,
                         char* out_err, int err_cap) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst) return STORM_ERR_INVALID_ARG;
    inst->platform = platform;
    inst->compiler.reset();
    inst->prepare_rom_dir(platform, bios_dir);

    inst->p6cfg = std::make_shared<CFG6>();
    inst->p6cfg->SetValue(CV_Model, (platform == STORM_PLATFORM_PC6601) ? 66 : 60);
    inst->p6cfg->SetValue(CV_FDDrive, (platform == STORM_PLATFORM_PC6601) ? 1 : 0);
    inst->p6cfg->SetValue(CV_SampleRate, 44100);
    inst->p6cfg->SetValue(CB_CheckCRC, false); /* Allow open-source compatible_rom */
    inst->p6cfg->SetValue(CB_DispStatus, false);
    inst->p6cfg->SetValue(CF_RomPath, inst->temp_rom_dir);

    std::string media_path;
    if (file_path && file_path[0]) {
        media_path = file_path;
    } else if (buffer && buffer_size > 0) {
        fs::path tmp_media = inst->temp_rom_dir / "boot_media.p6";
        std::ofstream f(tmp_media, std::ios::binary | std::ios::trunc);
        f.write(reinterpret_cast<const char*>(buffer), static_cast<std::streamsize>(buffer_size));
        media_path = tmp_media.u8string();
    }

    if (!media_path.empty()) {
        std::string ext;
        auto dot = media_path.rfind('.');
        if (dot != std::string::npos) ext = to_lower_str(media_path.substr(dot));
        if (ext == ".d88") {
            inst->p6cfg->SetValue(CV_FDDrive, 1);
            inst->p6cfg->SetValue(CF_Disk1, fs::u8path(media_path));
        } else if (ext == ".rom" || ext == ".bin") {
            inst->p6cfg->SetValue(CF_ExtRom, fs::u8path(media_path));
        } else {
            inst->p6cfg->SetValue(CF_Tape, fs::u8path(media_path));
        }
    }

    inst->el = std::make_unique<StormEL6>();
    if (!inst->el->Init(inst->p6cfg)) {
        inst->el.reset();
        if (out_err && err_cap > 0) {
            std::snprintf(out_err, err_cap, "PC6001VX initialization failed.");
        }
        return STORM_ERR_LOAD_FAILED;
    }

    inst->loaded = true;
    return STORM_OK;
}

static void p6_unload_media(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst) return;
    inst->el.reset();
    inst->loaded = false;
}

static void p6_reset(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (inst && inst->el && inst->loaded) {
        inst->el->ResetVm();
        inst->compiler.reset();
    }
}

static int p6_run_frame(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded) return STORM_ERR_NOT_LOADED;

    if (inst->compiler.is_enabled()) {
        inst->compiler.lookup_fast_pc(inst->el->GetPC(), static_cast<uint32_t>(inst->platform));
    }

    {
        std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
        storm_p6_osd::g_audio_samples.clear();
    }
    inst->el->ApplyGamepad(inst->last_keys);
    inst->el->StepOneFrame();

    std::vector<uint32_t> fb_copy;
    std::vector<int16_t> aud_copy;
    int w = 320, hpx = 240;
    {
        std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
        w = storm_p6_osd::g_fb_width;
        hpx = storm_p6_osd::g_fb_height;
        fb_copy = storm_p6_osd::g_framebuffer;
        aud_copy = storm_p6_osd::g_audio_samples;
    }
    if (inst->cb.on_video_frame && !fb_copy.empty()) {
        inst->cb.on_video_frame(inst->user, fb_copy.data(), w, hpx, 59.94f);
    }
    if (inst->cb.on_audio_frames && !aud_copy.empty()) {
        inst->cb.on_audio_frames(inst->user, aud_copy.data(), static_cast<int>(aud_copy.size() / 2), 44100.0);
    }
    return STORM_OK;
}

static void p6_set_keys(StormEngineInstance* h, int port, uint32_t mask) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || port != 0) return;
    inst->last_keys = mask;
    if (inst->el) inst->el->ApplyGamepad(mask);
}

static void p6_set_analog(StormEngineInstance*, int16_t, int16_t, int16_t, int16_t) {}

static void p6_set_mouse_enabled(StormEngineInstance*, int) {}

static void p6_send_key(StormEngineInstance* h, int nec_scancode, int pressed) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (inst && inst->el) inst->el->SendKey(nec_scancode, pressed != 0);
}

static void p6_send_mouse(StormEngineInstance*, int, int, uint32_t) {}

static int p6_swap_media(StormEngineInstance* h, int slot, const char* path) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !path || !path[0]) return STORM_ERR_INVALID_ARG;
    std::string s = to_lower_str(path);
    if (s.size() >= 4 && s.substr(s.size() - 4) == ".d88") {
        return inst->el->MountDisk(std::clamp(slot, 0, 1), fs::u8path(path)) ? STORM_OK : STORM_ERR_LOAD_FAILED;
    }
    return inst->el->MountTape(fs::u8path(path)) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t p6_serialize_size(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded) return 0;
    fs::path tmp = inst->temp_rom_dir / "state_probe.dds";
    if (!inst->el->DokoDemoSave(tmp)) return 0;
    std::error_code ec;
    auto sz = fs::file_size(tmp, ec);
    fs::remove(tmp, ec);
    return ec ? 0 : static_cast<size_t>(sz);
}

static int p6_serialize(StormEngineInstance* h, void* dst, size_t cap, size_t* out_size) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded || !out_size) return STORM_ERR_NOT_LOADED;
    fs::path tmp = inst->temp_rom_dir / "state_tmp.dds";
    if (!inst->el->DokoDemoSave(tmp)) return STORM_ERR_LOAD_FAILED;
    std::ifstream f(tmp, std::ios::binary | std::ios::ate);
    size_t sz = f ? static_cast<size_t>(f.tellg()) : 0;
    if (sz == 0 || sz > cap) {
        std::error_code ec;
        fs::remove(tmp, ec);
        return STORM_ERR_INVALID_ARG;
    }
    f.seekg(0);
    f.read(reinterpret_cast<char*>(dst), static_cast<std::streamsize>(sz));
    f.close();
    std::error_code ec;
    fs::remove(tmp, ec);
    *out_size = sz;
    return STORM_OK;
}

static int p6_unserialize(StormEngineInstance* h, const void* src, size_t size) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded || !src || size == 0) return STORM_ERR_INVALID_ARG;
    fs::path tmp = inst->temp_rom_dir / "state_load.dds";
    {
        std::ofstream f(tmp, std::ios::binary | std::ios::trunc);
        f.write(reinterpret_cast<const char*>(src), static_cast<std::streamsize>(size));
    }
    bool ok = inst->el->DokoDemoLoad(tmp);
    std::error_code ec;
    fs::remove(tmp, ec);
    return ok ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

static size_t p6_read_memory(StormEngineInstance* h, int, uint32_t addr, uint8_t* dst, size_t len) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded || !dst) return 0;
    for (size_t i = 0; i < len; ++i) {
        dst[i] = inst->el->ReadMem(addr + static_cast<uint32_t>(i));
    }
    return len;
}

static int p6_write_memory(StormEngineInstance*, int, uint32_t, const uint8_t*, size_t) { return STORM_ERR_INVALID_ARG; }
static int p6_get_sram(StormEngineInstance*, const uint8_t**, size_t*) { return STORM_ERR_NOT_LOADED; }
static int p6_set_sram(StormEngineInstance*, const uint8_t*, size_t) { return STORM_ERR_NOT_LOADED; }
static void p6_clear_cheats(StormEngineInstance*) {}
static int p6_add_cheat(StormEngineInstance*, uint32_t, uint32_t, const char*) { return STORM_ERR_NOT_LOADED; }

static void p6_get_compiler_stats(StormEngineInstance* h, StormCompilerStats* out_stats) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (inst && out_stats) inst->compiler.get_stats(out_stats);
}

static const StormEngineVTable kPc6001VTable = {
    STORM_CORE_PC6001VX,
    "STORM CORE",
    p6_create,
    p6_destroy,
    p6_configure,
    p6_load_media,
    p6_unload_media,
    p6_reset,
    p6_run_frame,
    p6_set_keys,
    p6_set_analog,
    p6_set_mouse_enabled,
    p6_send_key,
    p6_send_mouse,
    p6_swap_media,
    p6_serialize_size,
    p6_serialize,
    p6_unserialize,
    p6_read_memory,
    p6_write_memory,
    p6_get_sram,
    p6_set_sram,
    p6_clear_cheats,
    p6_add_cheat,
    p6_get_compiler_stats,
};

} // namespace

extern "C" const StormEngineVTable* storm_get_pc6001_engine(void) {
    return &kPc6001VTable;
}
