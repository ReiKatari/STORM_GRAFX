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
#include "cpus.h"
#include "tape.h"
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
    if (f.is_open()) {
        f.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(len));
        f.close();
    }
}

/* Generate crisp full ASCII 0x20..0x7E 8x8 bitmap font (16-byte MC6847 stride) if real NEC CGROM is absent */
static const uint8_t kAscii8x8[95][8] = {
    {0x00,0x00,0x00,0x00,0x00,0x00,0x00,0x00}, /* 0x20   */
    {0x18,0x18,0x18,0x18,0x18,0x00,0x18,0x00}, /* 0x21 ! */
    {0x6C,0x6C,0x24,0x00,0x00,0x00,0x00,0x00}, /* 0x22 " */
    {0x24,0x7E,0x24,0x24,0x7E,0x24,0x00,0x00}, /* 0x23 # */
    {0x18,0x3E,0x58,0x3C,0x1A,0x7C,0x18,0x00}, /* 0x24 $ */
    {0x62,0x64,0x08,0x10,0x26,0x46,0x00,0x00}, /* 0x25 % */
    {0x38,0x44,0x30,0x4E,0x44,0x3A,0x00,0x00}, /* 0x26 & */
    {0x18,0x18,0x10,0x00,0x00,0x00,0x00,0x00}, /* 0x27 ' */
    {0x0C,0x18,0x30,0x30,0x18,0x0C,0x00,0x00}, /* 0x28 ( */
    {0x30,0x18,0x0C,0x0C,0x18,0x30,0x00,0x00}, /* 0x29 ) */
    {0x00,0x66,0x3C,0xFF,0x3C,0x66,0x00,0x00}, /* 0x2A * */
    {0x00,0x18,0x18,0x7E,0x18,0x18,0x00,0x00}, /* 0x2B + */
    {0x00,0x00,0x00,0x00,0x00,0x18,0x18,0x30}, /* 0x2C , */
    {0x00,0x00,0x00,0x7E,0x00,0x00,0x00,0x00}, /* 0x2D - */
    {0x00,0x00,0x00,0x00,0x00,0x18,0x18,0x00}, /* 0x2E . */
    {0x02,0x04,0x08,0x10,0x20,0x40,0x00,0x00}, /* 0x2F / */
    {0x3C,0x66,0x6E,0x76,0x66,0x66,0x3C,0x00}, /* 0x30 0 */
    {0x18,0x38,0x18,0x18,0x18,0x18,0x7E,0x00}, /* 0x31 1 */
    {0x3C,0x66,0x06,0x1C,0x30,0x60,0x7E,0x00}, /* 0x32 2 */
    {0x3C,0x66,0x06,0x1C,0x06,0x66,0x3C,0x00}, /* 0x33 3 */
    {0x0C,0x1C,0x3C,0x6C,0x7E,0x0C,0x0C,0x00}, /* 0x34 4 */
    {0x7E,0x60,0x7C,0x06,0x06,0x66,0x3C,0x00}, /* 0x35 5 */
    {0x3C,0x60,0x7C,0x66,0x66,0x66,0x3C,0x00}, /* 0x36 6 */
    {0x7E,0x06,0x0C,0x18,0x30,0x30,0x30,0x00}, /* 0x37 7 */
    {0x3C,0x66,0x66,0x3C,0x66,0x66,0x3C,0x00}, /* 0x38 8 */
    {0x3C,0x66,0x66,0x3E,0x06,0x0C,0x38,0x00}, /* 0x39 9 */
    {0x00,0x18,0x18,0x00,0x18,0x18,0x00,0x00}, /* 0x3A : */
    {0x00,0x18,0x18,0x00,0x18,0x18,0x30,0x00}, /* 0x3B ; */
    {0x0C,0x18,0x30,0x60,0x30,0x18,0x0C,0x00}, /* 0x3C < */
    {0x00,0x00,0x7E,0x00,0x7E,0x00,0x00,0x00}, /* 0x3D = */
    {0x30,0x18,0x0C,0x06,0x0C,0x18,0x30,0x00}, /* 0x3E > */
    {0x3C,0x66,0x06,0x1C,0x18,0x00,0x18,0x00}, /* 0x3F ? */
    {0x3C,0x66,0x6E,0x6E,0x60,0x62,0x3C,0x00}, /* 0x40 @ */
    {0x18,0x3C,0x66,0x66,0x7E,0x66,0x66,0x00}, /* 0x41 A */
    {0x7C,0x66,0x66,0x7C,0x66,0x66,0x7C,0x00}, /* 0x42 B */
    {0x3C,0x66,0x60,0x60,0x60,0x66,0x3C,0x00}, /* 0x43 C */
    {0x78,0x6C,0x66,0x66,0x66,0x6C,0x78,0x00}, /* 0x44 D */
    {0x7E,0x60,0x60,0x7C,0x60,0x60,0x7E,0x00}, /* 0x45 E */
    {0x7E,0x60,0x60,0x7C,0x60,0x60,0x60,0x00}, /* 0x46 F */
    {0x3C,0x66,0x60,0x6E,0x66,0x66,0x3E,0x00}, /* 0x47 G */
    {0x66,0x66,0x66,0x7E,0x66,0x66,0x66,0x00}, /* 0x48 H */
    {0x3C,0x18,0x18,0x18,0x18,0x18,0x3C,0x00}, /* 0x49 I */
    {0x1E,0x0C,0x0C,0x0C,0x6C,0x6C,0x38,0x00}, /* 0x4A J */
    {0x66,0x6C,0x78,0x70,0x78,0x6C,0x66,0x00}, /* 0x4B K */
    {0x60,0x60,0x60,0x60,0x60,0x60,0x7E,0x00}, /* 0x4C L */
    {0x63,0x77,0x7F,0x6B,0x63,0x63,0x63,0x00}, /* 0x4D M */
    {0x66,0x76,0x7E,0x7E,0x6E,0x66,0x66,0x00}, /* 0x4E N */
    {0x3C,0x66,0x66,0x66,0x66,0x66,0x3C,0x00}, /* 0x4F O */
    {0x7C,0x66,0x66,0x7C,0x60,0x60,0x60,0x00}, /* 0x50 P */
    {0x3C,0x66,0x66,0x66,0x6A,0x6C,0x36,0x00}, /* 0x51 Q */
    {0x7C,0x66,0x66,0x7C,0x6C,0x66,0x66,0x00}, /* 0x52 R */
    {0x3C,0x66,0x60,0x3C,0x06,0x66,0x3C,0x00}, /* 0x53 S */
    {0x7E,0x18,0x18,0x18,0x18,0x18,0x18,0x00}, /* 0x54 T */
    {0x66,0x66,0x66,0x66,0x66,0x66,0x3C,0x00}, /* 0x55 U */
    {0x66,0x66,0x66,0x66,0x66,0x3C,0x18,0x00}, /* 0x56 V */
    {0x63,0x63,0x63,0x6B,0x7F,0x77,0x63,0x00}, /* 0x57 W */
    {0x66,0x66,0x3C,0x18,0x3C,0x66,0x66,0x00}, /* 0x58 X */
    {0x66,0x66,0x66,0x3C,0x18,0x18,0x18,0x00}, /* 0x59 Y */
    {0x7E,0x06,0x0C,0x18,0x30,0x60,0x7E,0x00}, /* 0x5A Z */
    {0x3C,0x30,0x30,0x30,0x30,0x30,0x3C,0x00}, /* 0x5B [ */
    {0x40,0x20,0x10,0x08,0x04,0x02,0x00,0x00}, /* 0x5C \ */
    {0x3C,0x0C,0x0C,0x0C,0x0C,0x0C,0x3C,0x00}, /* 0x5D ] */
    {0x18,0x3C,0x66,0x00,0x00,0x00,0x00,0x00}, /* 0x5E ^ */
    {0x00,0x00,0x00,0x00,0x00,0x00,0x7E,0x00}, /* 0x5F _ */
    {0x30,0x18,0x0C,0x00,0x00,0x00,0x00,0x00}, /* 0x60 ` */
    {0x00,0x00,0x3C,0x06,0x3E,0x66,0x3E,0x00}, /* 0x61 a */
    {0x60,0x60,0x7C,0x66,0x66,0x66,0x7C,0x00}, /* 0x62 b */
    {0x00,0x00,0x3C,0x60,0x60,0x60,0x3C,0x00}, /* 0x63 c */
    {0x06,0x06,0x3E,0x66,0x66,0x66,0x3E,0x00}, /* 0x64 d */
    {0x00,0x00,0x3C,0x66,0x7E,0x60,0x3C,0x00}, /* 0x65 e */
    {0x1C,0x30,0x78,0x30,0x30,0x30,0x30,0x00}, /* 0x66 f */
    {0x00,0x00,0x3E,0x66,0x66,0x3E,0x06,0x3C}, /* 0x67 g */
    {0x60,0x60,0x7C,0x66,0x66,0x66,0x66,0x00}, /* 0x68 h */
    {0x18,0x00,0x38,0x18,0x18,0x18,0x3C,0x00}, /* 0x69 i */
    {0x0C,0x00,0x1C,0x0C,0x0C,0x6C,0x38,0x00}, /* 0x6A j */
    {0x60,0x60,0x66,0x6C,0x78,0x6C,0x66,0x00}, /* 0x6B k */
    {0x38,0x18,0x18,0x18,0x18,0x18,0x3C,0x00}, /* 0x6C l */
    {0x00,0x00,0x66,0x7F,0x7F,0x6B,0x63,0x00}, /* 0x6D m */
    {0x00,0x00,0x7C,0x66,0x66,0x66,0x66,0x00}, /* 0x6E n */
    {0x00,0x00,0x3C,0x66,0x66,0x66,0x3C,0x00}, /* 0x6F o */
    {0x00,0x00,0x7C,0x66,0x66,0x7C,0x60,0x60}, /* 0x70 p */
    {0x00,0x00,0x3E,0x66,0x66,0x3E,0x06,0x06}, /* 0x71 q */
    {0x00,0x00,0x7C,0x66,0x60,0x60,0x60,0x00}, /* 0x72 r */
    {0x00,0x00,0x3E,0x60,0x3C,0x06,0x7C,0x00}, /* 0x73 s */
    {0x30,0x30,0x7C,0x30,0x30,0x30,0x1C,0x00}, /* 0x74 t */
    {0x00,0x00,0x66,0x66,0x66,0x66,0x3E,0x00}, /* 0x75 u */
    {0x00,0x00,0x66,0x66,0x66,0x3C,0x18,0x00}, /* 0x76 v */
    {0x00,0x00,0x63,0x6B,0x7F,0x3E,0x36,0x00}, /* 0x77 w */
    {0x00,0x00,0x66,0x3C,0x18,0x3C,0x66,0x00}, /* 0x78 x */
    {0x00,0x00,0x66,0x66,0x66,0x3E,0x06,0x3C}, /* 0x79 y */
    {0x00,0x00,0x7E,0x0C,0x18,0x30,0x7E,0x00}, /* 0x7A z */
    {0x0E,0x18,0x18,0x70,0x18,0x18,0x0E,0x00}, /* 0x7B { */
    {0x18,0x18,0x18,0x18,0x18,0x18,0x18,0x00}, /* 0x7C | */
    {0x70,0x18,0x18,0x0E,0x18,0x18,0x70,0x00}, /* 0x7D } */
    {0x32,0x4C,0x00,0x00,0x00,0x00,0x00,0x00}, /* 0x7E ~ */
};

static void write_fallback_cgrom(const fs::path& dst, size_t size_bytes) {
    std::error_code ec;
    std::vector<uint8_t> cg(size_bytes, 0x00);
    for (int ch = 0x20; ch <= 0x7E; ++ch) {
        size_t base = static_cast<size_t>(ch) * 16u;
        if (base + 12u <= cg.size()) {
            /* MC6847 RowCntA is 0..11; place 8x8 glyph across rows 2..9 for crisp centering */
            for (int r = 0; r < 8; ++r) {
                cg[base + 2u + static_cast<size_t>(r)] = kAscii8x8[ch - 0x20][r];
            }
        }
    }
    fs::create_directories(dst.parent_path(), ec);
    std::ofstream f(dst, std::ios::binary | std::ios::trunc);
    if (f.is_open()) {
        f.write(reinterpret_cast<const char*>(cg.data()), static_cast<std::streamsize>(cg.size()));
        f.close();
    }
}

} // anonymous namespace

class StormEL6 final : public EL6 {
public:
    bool StepOneFrame() {
        if (!vm || !graph || !snd) return false;
        auto pump_autokey = [&]() {
            if (IsAutoKey()) {
                vm->key->UpdateMatrixKeyChrRelease();
                if (IsAutoKey()) {
                    vm->key->UpdateMatrixKeyChr(GetAutoKey());
                } else {
                    vm->key->PopMod();
                }
            }
        };
        pump_autokey();
        vm->key->ScanMatrix();
        EmuVSYNC();
        if (vm->evsc) vm->evsc->ReVSYNC();
        SoundUpdate(0);
        vm->vdg->UpdateBackBuf();
        graph->DrawScreen();
        return true;
    }

    void QueueRawCasBoot() {
        if (!vm || !vm->cmtl) return;
        if (vm->cmtl->IsMount() && !IsAutoKey()) {
            /* Answer "How Many Pages?" -> "2" (32KB RAM with EXC6006), then "CLOAD", then "RUN" */
            std::string seq = "\x17\x1e" "2\x0d\x17\x28" "CLOAD\x0d\x17\x28" "RUN\x0d";
            SetAutoKey(seq, 20, 0);
        }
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

    static BYTE EncodeJoyByte(uint32_t mask) {
        BYTE joy = 0;
        if (mask & STORM_KEY_UP)    joy |= 0x01;
        if (mask & STORM_KEY_DOWN)  joy |= 0x02;
        if (mask & STORM_KEY_LEFT)  joy |= 0x04;
        if (mask & STORM_KEY_RIGHT) joy |= 0x08;
        if (mask & STORM_KEY_I)     joy |= 0x10;
        if (mask & STORM_KEY_II)    joy |= 0x20;
        return joy;
    }

    void ApplyGamepad(uint32_t mask0, uint32_t mask1 = 0u) {
        if (!vm || !vm->key) return;
        vm->key->UpdateMatrixJoy(EncodeJoyByte(mask0), EncodeJoyByte(mask1));
        bool run_now = (mask0 & STORM_KEY_RUN) != 0;
        bool sel_now = (mask0 & STORM_KEY_SELECT) != 0;
        if (run_now != prev_run_) {
            vm->key->UpdateMatrixP6Key(KP6_RETURN, run_now);
            prev_run_ = run_now;
        }
        if (sel_now != prev_sel_) {
            vm->key->UpdateMatrixP6Key(KP6_SPACE, sel_now);
            prev_sel_ = sel_now;
        }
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

    bool prev_run_ = false;
    bool prev_sel_ = false;

    uint8_t ReadMem(uint32_t addr) const {
        return (vm && vm->mem) ? vm->mem->Read(static_cast<WORD>(addr & 0xFFFFu)) : 0u;
    }

    bool WriteMem(uint32_t addr, uint8_t val) {
        if (!vm || !vm->mem) return false;
        vm->mem->Write(static_cast<WORD>(addr & 0xFFFFu), val);
        return true;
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
    uint32_t last_keys_p2 = 0;
    /* GRAFX-026: Cache serialized savestate between serialize_size() and serialize() to avoid double disk write */
    std::vector<uint8_t> cached_state;
    bool cached_state_valid = false;

    void prepare_rom_dir(int plat, const char* bios_dir, const char* save_dir) {
        std::error_code ec;
        fs::path base_dir;
        if (save_dir && save_dir[0]) {
            base_dir = fs::u8path(save_dir) / "storm_p6_tmp";
        } else if (bios_dir && bios_dir[0]) {
            base_dir = fs::u8path(bios_dir) / "storm_p6_tmp";
        } else {
            fs::path sys_tmp = fs::temp_directory_path(ec);
            if (!ec && !sys_tmp.empty()) {
                base_dir = sys_tmp / "storm_grafx_p6";
            } else {
                base_dir = fs::current_path(ec) / "storm_p6_tmp";
            }
        }
        fs::create_directories(base_dir, ec);
        temp_rom_dir = base_dir / (plat == STORM_PLATFORM_PC6601 ? "roms66" : "roms60");
        storm_p6_osd::g_config_path = base_dir;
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
    inst->compiler.configure(1, STORM_COMPILER_COMPATIBILITY, 64, "STORM COMPILER (Z80 P6 Interpreter)");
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
    inst->compiler.configure(cfg->enable_storm_compiler, STORM_COMPILER_COMPATIBILITY,
                             cfg->storm_compiler_cache_mb, "STORM COMPILER (Z80 P6 Interpreter)", platform);
}

static int p6_load_media(StormEngineInstance* h, int platform, const char* file_path,
                         const uint8_t* buffer, size_t buffer_size, const char* bios_dir,
                         char* out_err, int err_cap) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst) return STORM_ERR_INVALID_ARG;
    inst->platform = platform;
    inst->compiler.reset();
    inst->prepare_rom_dir(platform, bios_dir, inst->cfg.save_dir);

    inst->p6cfg = std::make_shared<CFG6>();
    inst->p6cfg->SetValue(CV_Model, (platform == STORM_PLATFORM_PC6601) ? 66 : 60);
    inst->p6cfg->SetValue(CV_FDDrive, (platform == STORM_PLATFORM_PC6601) ? 1 : 0);
    inst->p6cfg->SetValue(CV_ExCartridge, EXC6006);
    inst->p6cfg->SetValue(CV_SampleRate, 44100);
    inst->p6cfg->SetValue(CB_CheckCRC, false); /* Allow open-source compatible_rom */
    inst->p6cfg->SetValue(CB_TurboTAPE, true);
    inst->p6cfg->SetValue(CB_DispStatus, false);
    inst->p6cfg->SetValue(CF_RomPath, inst->temp_rom_dir);

    std::string media_path;
    if (file_path && file_path[0]) {
        media_path = file_path;
    } else if (buffer && buffer_size > 0) {
        std::error_code ec;
        fs::create_directories(inst->temp_rom_dir, ec);
        fs::path tmp_media = inst->temp_rom_dir / "boot_media.p6";
        std::ofstream f(tmp_media, std::ios::binary | std::ios::trunc);
        if (f.is_open()) {
            f.write(reinterpret_cast<const char*>(buffer), static_cast<std::streamsize>(buffer_size));
            f.flush();
            f.close();
            media_path = tmp_media.u8string();
        }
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
            std::snprintf(out_err, err_cap, "STORM CORE PC-6001 initialization failed.");
        }
        return STORM_ERR_LOAD_FAILED;
    }

    inst->el->QueueRawCasBoot();
    inst->loaded = true;
    return STORM_OK;
}

static void p6_unload_media(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst) return;
    inst->el.reset();
    inst->loaded = false;
    inst->cached_state.clear();
    inst->cached_state_valid = false;
}

static void p6_reset(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (inst && inst->el && inst->loaded) {
        inst->el->ResetVm();
        inst->compiler.reset();
        inst->cached_state_valid = false;
    }
}

static int p6_run_frame(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded) return STORM_ERR_NOT_LOADED;
    inst->cached_state_valid = false;

    {
        std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
        storm_p6_osd::g_audio_samples.clear();
    }
    inst->el->ApplyGamepad(inst->last_keys, inst->last_keys_p2);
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
    if (!inst || (port != 0 && port != 1)) return;
    if (port == 0) inst->last_keys = mask;
    else inst->last_keys_p2 = mask;
    if (inst->el) inst->el->ApplyGamepad(inst->last_keys, inst->last_keys_p2);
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

static bool p6_capture_state_cached(Pc6001Instance* inst) {
    if (!inst || !inst->el || !inst->loaded) return false;
    if (inst->cached_state_valid && !inst->cached_state.empty()) return true;
    fs::path tmp = inst->temp_rom_dir / "state_tmp.dds";
    if (!inst->el->DokoDemoSave(tmp)) return false;
    std::ifstream f(tmp, std::ios::binary | std::ios::ate);
    size_t sz = f ? static_cast<size_t>(f.tellg()) : 0;
    if (sz == 0) {
        std::error_code ec;
        fs::remove(tmp, ec);
        return false;
    }
    inst->cached_state.resize(sz);
    f.seekg(0);
    f.read(reinterpret_cast<char*>(inst->cached_state.data()), static_cast<std::streamsize>(sz));
    const bool ok = f.good() || f.eof();
    f.close();
    std::error_code ec;
    fs::remove(tmp, ec);
    inst->cached_state_valid = ok;
    if (!ok) inst->cached_state.clear();
    return ok;
}

static size_t p6_serialize_size(StormEngineInstance* h) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!p6_capture_state_cached(inst)) return 0;
    return inst->cached_state.size();
}

static int p6_serialize(StormEngineInstance* h, void* dst, size_t cap, size_t* out_size) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded || !out_size) return STORM_ERR_NOT_LOADED;
    if (!p6_capture_state_cached(inst)) return STORM_ERR_LOAD_FAILED;
    const size_t sz = inst->cached_state.size();
    if (sz == 0 || sz > cap) return STORM_ERR_INVALID_ARG;
    std::memcpy(dst, inst->cached_state.data(), sz);
    *out_size = sz;
    return STORM_OK;
}

static int p6_unserialize(StormEngineInstance* h, const void* src, size_t size) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded || !src || size == 0) return STORM_ERR_INVALID_ARG;
    inst->cached_state_valid = false;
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

static size_t p6_get_memory_size(StormEngineInstance* h, int) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    return (inst && inst->el && inst->loaded) ? 0x10000u : 0u;
}

static size_t p6_read_memory(StormEngineInstance* h, int, uint32_t addr, uint8_t* dst, size_t len) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded || !dst || addr >= 0x10000u) return 0;
    size_t avail = std::min<size_t>(len, 0x10000u - addr);
    for (size_t i = 0; i < avail; ++i) {
        dst[i] = inst->el->ReadMem(addr + static_cast<uint32_t>(i));
    }
    return avail;
}

static int p6_write_memory(StormEngineInstance* h, int, uint32_t addr, const uint8_t* src, size_t len) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (!inst || !inst->el || !inst->loaded || !src || len == 0 || addr >= 0x10000u) return STORM_ERR_INVALID_ARG;
    size_t avail = std::min<size_t>(len, 0x10000u - addr);
    for (size_t i = 0; i < avail; ++i) {
        if (!inst->el->WriteMem(addr + static_cast<uint32_t>(i), src[i])) return STORM_ERR_INVALID_ARG;
    }
    inst->cached_state_valid = false;
    return STORM_OK;
}
static int p6_get_sram(StormEngineInstance*, const uint8_t**, size_t*) { return STORM_ERR_NOT_LOADED; }
static int p6_set_sram(StormEngineInstance*, const uint8_t*, size_t) { return STORM_ERR_NOT_LOADED; }
static void p6_clear_cheats(StormEngineInstance*) {}
static int p6_add_cheat(StormEngineInstance*, uint32_t, uint32_t, const char*) { return STORM_ERR_NOT_LOADED; }

static void p6_get_compiler_stats(StormEngineInstance* h, StormCompilerStats* out_stats) {
    auto* inst = reinterpret_cast<Pc6001Instance*>(h);
    if (inst && out_stats) {
        inst->compiler.get_stats(out_stats);
        out_stats->native_jit_active = 0;
    }
}

static void p6_set_overclock(StormEngineInstance*, int) {}
static void p6_set_turbo_speed(StormEngineInstance*, int, int, int) {}
static void p6_set_keyboard_layout(StormEngineInstance*, int) {}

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
    p6_get_memory_size,
    p6_set_overclock,
    p6_set_turbo_speed,
    p6_set_keyboard_layout,
};

} // namespace

extern "C" const StormEngineVTable* storm_get_pc6001_engine(void) {
    return &kPc6001VTable;
}
