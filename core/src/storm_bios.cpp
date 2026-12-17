#include "storm_bios.hpp"
#include <algorithm>
#include <array>
#include <cctype>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <sstream>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#endif

namespace fs = std::filesystem;

namespace storm {

namespace {

inline uint32_t rotl32(uint32_t x, uint32_t n) {
    return (x << n) | (x >> (32u - n));
}

void md5_transform(uint32_t state[4], const uint8_t block[64]) {
    static const uint32_t k[64] = {
        0xd76aa478u, 0xe8c7b756u, 0x242070dbu, 0xc1bdceeeu, 0xf57c0fafu, 0x4787c62au, 0xa8304613u, 0xfd469501u,
        0x698098d8u, 0x8b44f7afu, 0xffff5bb1u, 0x895cd7beu, 0x6b901122u, 0xfd987193u, 0xa679438eu, 0x49b40821u,
        0xf61e2562u, 0xc040b340u, 0x265e5a51u, 0xe9b6c7aau, 0xd62f105du, 0x02441453u, 0xd8a1e681u, 0xe7d3fbc8u,
        0x21e1cde6u, 0xc33707d6u, 0xf4d50d87u, 0x455a14edu, 0xa9e3e905u, 0xfcefa3f8u, 0x676f02d9u, 0x8d2a4c8au,
        0xfffa3942u, 0x8771f681u, 0x6d9d6122u, 0xfde5380cu, 0xa4beea44u, 0x4bdecfa9u, 0xf6bb4b60u, 0xbebfbc70u,
        0x289b7ec6u, 0xeaa127fau, 0xd4ef3085u, 0x04881d05u, 0xd9d4d039u, 0xe6db99e5u, 0x1fa27cf8u, 0xc4ac5665u,
        0xf4292244u, 0x432aff97u, 0xab9423a7u, 0xfc93a039u, 0x655b59c3u, 0x8f0ccc92u, 0xffeff47du, 0x85845dd1u,
        0x6fa87e4fu, 0xfe2ce6e0u, 0xa3014314u, 0x4e0811a1u, 0xf7537e82u, 0xbd3af235u, 0x2ad7d2bbu, 0xeb86d391u
    };
    static const uint32_t s[64] = {
        7,12,17,22, 7,12,17,22, 7,12,17,22, 7,12,17,22,
        5,9,14,20, 5,9,14,20, 5,9,14,20, 5,9,14,20,
        4,11,16,23, 4,11,16,23, 4,11,16,23, 4,11,16,23,
        6,10,15,21, 6,10,15,21, 6,10,15,21, 6,10,15,21
    };

    uint32_t m[16];
    for (int i = 0; i < 16; ++i) {
        m[i] = static_cast<uint32_t>(block[i * 4]) |
               (static_cast<uint32_t>(block[i * 4 + 1]) << 8) |
               (static_cast<uint32_t>(block[i * 4 + 2]) << 16) |
               (static_cast<uint32_t>(block[i * 4 + 3]) << 24);
    }

    uint32_t a = state[0], b = state[1], c = state[2], d = state[3];
    for (int i = 0; i < 64; ++i) {
        uint32_t f = 0, g = 0;
        if (i < 16) { f = (b & c) | ((~b) & d); g = static_cast<uint32_t>(i); }
        else if (i < 32) { f = (d & b) | ((~d) & c); g = static_cast<uint32_t>((5 * i + 1) % 16); }
        else if (i < 48) { f = b ^ c ^ d; g = static_cast<uint32_t>((3 * i + 5) % 16); }
        else { f = c ^ (b | (~d)); g = static_cast<uint32_t>((7 * i) % 16); }
        uint32_t temp = d;
        d = c;
        c = b;
        b = b + rotl32(a + f + k[i] + m[g], s[i]);
        a = temp;
    }
    state[0] += a; state[1] += b; state[2] += c; state[3] += d;
}

std::string to_lower_str(std::string s) {
    for (char& c : s) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return s;
}

std::string json_escape(const std::string& s) {
    std::string out;
    out.reserve(s.size() + 8);
    for (char c : s) {
        if (c == '\\') out += "\\\\";
        else if (c == '"') out += "\\\"";
        else if (c == '\n') out += "\\n";
        else if (c == '\r') out += "\\r";
        else out.push_back(c);
    }
    return out;
}

const char* status_to_str(BiosStatus st) {
    switch (st) {
        case BiosStatus::NotRequired:       return "NOT_REQUIRED";
        case BiosStatus::VerifiedReal:      return "VERIFIED_REAL";
        case BiosStatus::BuiltinCompatible: return "BUILTIN_COMPATIBLE";
        case BiosStatus::MissingRequired:   return "MISSING_REQUIRED";
        case BiosStatus::OptionalMissing:   return "OPTIONAL_MISSING";
    }
    return "NOT_REQUIRED";
}

const char* platform_display_name(int platform) {
    switch (platform) {
        case STORM_PLATFORM_TG16:         return "NEC TurboGrafx-16";
        case STORM_PLATFORM_TGCD:         return "NEC TurboGrafx-CD";
        case STORM_PLATFORM_SGX:          return "NEC SuperGrafx";
        case STORM_PLATFORM_TURBOEXPRESS: return "NEC TurboExpress";
        case STORM_PLATFORM_PCFX:         return "NEC PC-FX";
        case STORM_PLATFORM_PC6001:       return "NEC PC-6001";
        case STORM_PLATFORM_PC6601:       return "NEC PC-6601";
        case STORM_PLATFORM_PC8001:       return "NEC PC-8001";
        case STORM_PLATFORM_PC8801:       return "NEC PC-8801";
        case STORM_PLATFORM_PC9801:       return "NEC PC-9801";
        case STORM_PLATFORM_PC9821:       return "NEC PC-9821";
        case STORM_PLATFORM_PC_ENGINE:    return "NEC PC Engine";
        case STORM_PLATFORM_PC_ENGINE_CD: return "NEC PC Engine CD-ROM2";
        default:                          return "Unknown NEC System";
    }
}

FILE* open_utf8_rb(const std::string& path) {
#ifdef _WIN32
    int wlen = MultiByteToWideChar(CP_UTF8, 0, path.c_str(), -1, nullptr, 0);
    if (wlen > 0) {
        std::wstring wp(static_cast<size_t>(wlen), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, path.c_str(), -1, &wp[0], wlen);
        FILE* f = _wfopen(wp.c_str(), L"rb");
        if (f) return f;
    }
#endif
    return std::fopen(path.c_str(), "rb");
}

} // namespace

std::string compute_md5_hex(const uint8_t* data, size_t size) {
    uint32_t state[4] = {0x67452301u, 0xefcdab89u, 0x98badcfeu, 0x10325476u};
    size_t i = 0;
    while (i + 64 <= size) {
        md5_transform(state, data + i);
        i += 64;
    }
    uint8_t tail[128] = {};
    size_t rem = size - i;
    if (rem > 0) std::memcpy(tail, data + i, rem);
    tail[rem] = 0x80u;
    size_t total_len = (rem < 56) ? 64 : 128;
    uint64_t bit_len = static_cast<uint64_t>(size) * 8ULL;
    std::memcpy(tail + total_len - 8, &bit_len, 8);
    md5_transform(state, tail);
    if (total_len == 128) md5_transform(state, tail + 64);

    static const char hex[] = "0123456789abcdef";
    std::string out(32, '0');
    for (int w = 0; w < 4; ++w) {
        for (int b = 0; b < 4; ++b) {
            uint8_t byte = static_cast<uint8_t>((state[w] >> (b * 8)) & 0xFFu);
            out[(w * 4 + b) * 2] = hex[(byte >> 4) & 0xF];
            out[(w * 4 + b) * 2 + 1] = hex[byte & 0xF];
        }
    }
    return out;
}

bool compute_file_md5_hex(const std::string& path, std::string& out_md5, uint64_t& out_size) {
    FILE* f = open_utf8_rb(path);
    if (!f) return false;
    std::vector<uint8_t> buf(65536);
    uint32_t state[4] = {0x67452301u, 0xefcdab89u, 0x98badcfeu, 0x10325476u};
    uint8_t carry[64] = {};
    size_t carry_len = 0;
    uint64_t total_bytes = 0;

    for (;;) {
        size_t rd = std::fread(buf.data(), 1, buf.size(), f);
        if (rd == 0) break;
        total_bytes += rd;
        size_t pos = 0;
        if (carry_len > 0) {
            size_t need = std::min(64 - carry_len, rd);
            std::memcpy(carry + carry_len, buf.data(), need);
            carry_len += need;
            pos += need;
            if (carry_len == 64) {
                md5_transform(state, carry);
                carry_len = 0;
            }
        }
        while (pos + 64 <= rd) {
            md5_transform(state, buf.data() + pos);
            pos += 64;
        }
        if (pos < rd) {
            carry_len = rd - pos;
            std::memcpy(carry, buf.data() + pos, carry_len);
        }
    }
    std::fclose(f);

    uint8_t tail[128] = {};
    if (carry_len > 0) std::memcpy(tail, carry, carry_len);
    tail[carry_len] = 0x80u;
    size_t tail_len = (carry_len < 56) ? 64 : 128;
    uint64_t bit_len = total_bytes * 8ULL;
    std::memcpy(tail + tail_len - 8, &bit_len, 8);
    md5_transform(state, tail);
    if (tail_len == 128) md5_transform(state, tail + 64);

    static const char hex[] = "0123456789abcdef";
    out_md5.assign(32, '0');
    for (int w = 0; w < 4; ++w) {
        for (int b = 0; b < 4; ++b) {
            uint8_t byte = static_cast<uint8_t>((state[w] >> (b * 8)) & 0xFFu);
            out_md5[(w * 4 + b) * 2] = hex[(byte >> 4) & 0xF];
            out_md5[(w * 4 + b) * 2 + 1] = hex[byte & 0xF];
        }
    }
    out_size = total_bytes;
    return true;
}

bool is_non_degenerate_rom_file(const std::string& path, uint64_t fsz) {
    if (fsz == 0) return false;
    FILE* f = open_utf8_rb(path);
    if (!f) return false;
    std::array<uint8_t, 512> head{};
    std::array<uint8_t, 512> tail{};
    size_t hr = std::fread(head.data(), 1, head.size(), f);
    if (hr == 0) {
        std::fclose(f);
        return false;
    }
    if (fsz > tail.size()) {
        std::fseek(f, -static_cast<long>(tail.size()), SEEK_END);
    } else {
        std::fseek(f, 0, SEEK_SET);
    }
    size_t tr = std::fread(tail.data(), 1, tail.size(), f);
    std::fclose(f);

    bool all_same = true;
    uint8_t first = head[0];
    for (size_t i = 0; i < hr; ++i) {
        if (head[i] != first) {
            all_same = false;
            break;
        }
    }
    if (all_same && tr > 0) {
        for (size_t i = 0; i < tr; ++i) {
            if (tail[i] != first) {
                all_same = false;
                break;
            }
        }
    }
    return !all_same;
}

bool is_valid_known_bios_candidate(const std::string& path, const std::string& fname_lower, uint64_t* out_size = nullptr) {
    std::error_code ec;
    fs::path p = fs::u8path(path);
    uint64_t fsz = fs::file_size(p, ec);
    if (ec || fsz == 0) return false;

    if (fname_lower == "syscard3.pce" || fname_lower == "syscard3u.pce" ||
        fname_lower == "syscard3j.pce" || fname_lower == "syscard2.pce" ||
        fname_lower == "syscard2u.pce" || fname_lower == "syscard1.pce") {
        if (fsz != 262144ULL && fsz != 262656ULL) return false;
    } else if (fname_lower == "gexpress.pce" || fname_lower == "gecard.pce") {
        if (fsz != 32768ULL && fsz != 33280ULL) return false;
    } else if (fname_lower == "pcfx.rom" || fname_lower == "pcfxbios.bin" ||
               fname_lower == "pcfxv101.bin" || fname_lower == "pcfxga.rom") {
        if (fsz != 1048576ULL) return false;
    } else if (fname_lower == "fx-scsi.rom") {
        if (fsz != 524288ULL) return false;
    }

    if (!is_non_degenerate_rom_file(path, fsz)) return false;
    if (out_size) *out_size = fsz;
    return true;
}

std::string resolve_bios_file(const char* bios_dir,
                              const std::vector<std::string>& subdirs,
                              const std::vector<std::string>& names) {
    if (!bios_dir || !bios_dir[0]) return {};
    std::error_code ec;
    fs::path root = fs::u8path(bios_dir);
    if (!fs::exists(root, ec)) return {};

    std::vector<fs::path> search_dirs;
    for (const auto& sd : subdirs) {
        if (!sd.empty()) search_dirs.push_back(root / fs::u8path(sd));
    }
    search_dirs.push_back(root);

    std::vector<std::string> lower_names;
    for (const auto& n : names) lower_names.push_back(to_lower_str(n));

    for (const auto& dir : search_dirs) {
        if (!fs::exists(dir, ec) || !fs::is_directory(dir, ec)) continue;
        for (const auto& n : names) {
            fs::path cand = dir / fs::u8path(n);
            if (fs::exists(cand, ec) && fs::is_regular_file(cand, ec)) {
                std::string u8 = cand.u8string();
                if (is_valid_known_bios_candidate(u8, to_lower_str(n))) {
                    return u8;
                }
            }
        }
        /* Case-insensitive scan in directory */
        for (const auto& entry : fs::directory_iterator(dir, ec)) {
            if (!entry.is_regular_file(ec)) continue;
            std::string fn = to_lower_str(entry.path().filename().u8string());
            for (const auto& target : lower_names) {
                if (fn == target) {
                    std::string u8 = entry.path().u8string();
                    if (is_valid_known_bios_candidate(u8, fn)) {
                        return u8;
                    }
                }
            }
        }
    }
    return {};
}

PlatformBiosCheck inspect_platform_bios(int platform, const char* bios_dir) {
    PlatformBiosCheck chk;
    chk.platform = platform;
    chk.platform_name = platform_display_name(platform);

    auto add_entry = [&](const char* id, const char* file, std::vector<std::string> aliases,
                         std::vector<std::string> subdirs, const char* md5, uint32_t sz,
                         bool required, bool builtin_fallback, const char* desc) {
        BiosEntryReport e;
        e.platform = platform;
        e.id = id;
        e.expected_file = file;
        e.aliases = std::move(aliases);
        e.subdirs = std::move(subdirs);
        e.expected_md5 = md5 ? md5 : "";
        e.expected_size = sz;
        e.required = required;
        e.has_builtin_fallback = builtin_fallback;
        e.description = desc;

        std::vector<std::string> all_names;
        all_names.push_back(file);
        for (const auto& a : e.aliases) all_names.push_back(a);

        std::string found = resolve_bios_file(bios_dir, e.subdirs, all_names);
        if (!found.empty()) {
            std::string fmd5;
            uint64_t fsz = 0;
            std::string fn_low = to_lower_str(fs::u8path(found).filename().u8string());
            if (compute_file_md5_hex(found, fmd5, fsz) && fsz > 0 && is_non_degenerate_rom_file(found, fsz)) {
                bool size_ok = (e.expected_size == 0) || (fsz == e.expected_size);
                if (e.id == "pcecd_syscard3") {
                    if (fn_low.find("gexpress") != std::string::npos || fn_low.find("gecard") != std::string::npos) {
                        size_ok = (fsz == 32768ULL || fsz == 33280ULL);
                    } else {
                        size_ok = (fsz == 262144ULL || fsz == 262656ULL);
                    }
                }
                if (size_ok) {
                    e.found_path = found;
                    e.found_md5 = fmd5;
                    e.found_size = fsz;
                    e.status = BiosStatus::VerifiedReal;
                }
            }
        }
        if (e.found_path.empty()) {
            if (e.has_builtin_fallback) {
                e.status = BiosStatus::BuiltinCompatible;
            } else if (e.required) {
                e.status = BiosStatus::MissingRequired;
            } else {
                e.status = BiosStatus::OptionalMissing;
            }
        }
        chk.entries.push_back(std::move(e));
    };

    switch (platform) {
        case STORM_PLATFORM_TG16:
        case STORM_PLATFORM_PC_ENGINE:
        case STORM_PLATFORM_SGX:
        case STORM_PLATFORM_TURBOEXPRESS:
            chk.summary_message = "No BIOS required for HuCard software.";
            break;

        case STORM_PLATFORM_TGCD:
        case STORM_PLATFORM_PC_ENGINE_CD:
            add_entry("pcecd_syscard3", "syscard3.pce",
                      {"syscard3u.pce", "syscard3j.pce", "syscard2.pce", "syscard2u.pce", "syscard1.pce", "gexpress.pce", "gecard.pce"},
                      {"tgcd", "pcecd", "pce"},
                      "38179df8f4ac870017db21ebcbf53114", 262144, true, false,
                      "Super System Card 3.0 (syscard3.pce) required for CD-ROM2 / Super CD-ROM2");
            break;

        case STORM_PLATFORM_PCFX:
            add_entry("pcfx_bios", "pcfx.rom",
                      {"pcfxbios.bin", "pcfxv101.bin", "pcfxga.rom"},
                      {"pcfx", "pc-fx"},
                      "08e36edbea28a017f79f8d4f7ff9b6d7", 1048576, true, false,
                      "NEC PC-FX System BIOS (pcfx.rom, 1 MB) required for PC-FX games");
            add_entry("pcfx_scsi", "fx-scsi.rom", {}, {"pcfx", "pc-fx"},
                      "", 524288, false, false,
                      "Optional PC-FX SCSI / FX-BMP ROM");
            break;

        case STORM_PLATFORM_PC6001:
            chk.has_builtin_fallback = true;
            add_entry("pc6001_basic", "BASICROM.60", {"BASICROM.62", "BASICROM.61"},
                      {"pc6001", "pc-6001", "p6"}, "", 16384, false, true,
                      "NEC PC-6001 BASIC ROM (built-in PC6001VX compatible_rom active when absent)");
            add_entry("pc6001_cg", "CGROM60.60", {"CGROM60.62", "CGROM60m.62"},
                      {"pc6001", "pc-6001", "p6"}, "", 4096, false, true,
                      "NEC PC-6001 Character Generator ROM (optional, built-in fallback active)");
            break;

        case STORM_PLATFORM_PC6601:
            chk.has_builtin_fallback = true;
            add_entry("pc6601_basic", "BASICROM.66", {"SYSTEMROM1.64", "SYSTEMROM1.68", "BASICROM.68"},
                      {"pc6601", "pc-6601", "pc6001", "p6"}, "", 32768, false, true,
                      "NEC PC-6601 System ROM (built-in PC6001VX basic66 compatible_rom active when absent)");
            add_entry("pc6601_voice", "VOICEROM.66", {"VOICEROM.62"},
                      {"pc6601", "pc-6601", "pc6001", "p6"}, "", 16384, false, true,
                      "NEC PC-6601 Voice Synthesizer ROM (built-in fallback active)");
            break;

        case STORM_PLATFORM_PC8001:
            add_entry("pc8001_nbasic", "n88n.rom", {"n80.rom", "pc8001.rom", "N88N.ROM", "N80.ROM"},
                      {"pc8001", "pc-8001", "quasi88", "pc88"}, "", 32768, true, false,
                      "NEC PC-8001 N-BASIC ROM (n88n.rom or n80.rom) required for PC-8001 mode");
            add_entry("pc8001_disk", "disk.rom", {"DISK.ROM", "N88SUB.ROM", "n88sub.rom"},
                      {"pc8001", "pc-8001", "quasi88", "pc88", "pc8801"}, "", 2048, false, false,
                      "Optional PC-8001/8801 Disk Controller ROM (disk.rom / N88SUB.ROM)");
            break;

        case STORM_PLATFORM_PC8801:
            add_entry("pc88_n88", "n88.rom", {"N88.ROM"},
                      {"pc8801", "pc-8801", "quasi88", "pc88"}, "", 32768, true, false,
                      "NEC PC-8801 Main BIOS (n88.rom, 32 KB)");
            add_entry("pc88_n88_0", "n88_0.rom", {"N88_0.ROM"},
                      {"pc8801", "pc-8801", "quasi88", "pc88"}, "", 8192, true, false,
                      "NEC PC-8801 4th ROM Bank 0 (n88_0.rom, 8 KB)");
            add_entry("pc88_n88_1", "n88_1.rom", {"N88_1.ROM"},
                      {"pc8801", "pc-8801", "quasi88", "pc88"}, "", 8192, true, false,
                      "NEC PC-8801 4th ROM Bank 1 (n88_1.rom, 8 KB)");
            add_entry("pc88_n88_2", "n88_2.rom", {"N88_2.ROM"},
                      {"pc8801", "pc-8801", "quasi88", "pc88"}, "", 8192, true, false,
                      "NEC PC-8801 4th ROM Bank 2 (n88_2.rom, 8 KB)");
            add_entry("pc88_n88_3", "n88_3.rom", {"N88_3.ROM"},
                      {"pc8801", "pc-8801", "quasi88", "pc88"}, "", 8192, true, false,
                      "NEC PC-8801 4th ROM Bank 3 (n88_3.rom, 8 KB)");
            add_entry("pc88_disk", "disk.rom", {"DISK.ROM", "N88SUB.ROM", "n88sub.rom"},
                      {"pc8801", "pc-8801", "quasi88", "pc88"}, "", 2048, true, false,
                      "NEC PC-8801 Floppy Disk Subsystem ROM (disk.rom / N88SUB.ROM, 2 KB)");
            add_entry("pc88_font", "font.rom", {"FONT.ROM"},
                      {"pc8801", "pc-8801", "quasi88", "pc88", "np2kai", "pc98", "pc9801", "pc9821"}, "", 0, false, true,
                      "Optional PC-8801 Font ROM (deduplicated with np2kai/FONT.ROM)");
            break;

        case STORM_PLATFORM_PC9801:
        case STORM_PLATFORM_PC9821:
            chk.has_builtin_fallback = true;
            add_entry("pc98_bios", (platform == STORM_PLATFORM_PC9821) ? "bios9821.rom" : "bios.rom",
                      {"bios.rom", "BIOS.ROM", "bios9821.rom"},
                      {"pc98", "pc9801", "pc9821", "np2kai"}, "", 98304, false, true,
                      "NEC PC-98xx System BIOS (NP2kai built-in HLE BIOS active when absent)");
            add_entry("pc98_font", "font.bmp", {"font.rom", "FONT.ROM", "FONT.BMP"},
                      {"pc98", "pc9801", "pc9821", "np2kai", "quasi88", "pc88", "pc8801"}, "", 0, false, true,
                      "NEC PC-98 Kanji/ANK Font ROM (built-in NP2kai font active when absent)");
            add_entry("pc98_sound", "sound.rom", {"SOUND.ROM"},
                      {"pc98", "pc9801", "pc9821", "np2kai"}, "", 16384, false, true,
                      "NEC PC-9801-86 / 26K Sound ROM (optional, built-in HLE active)");
            break;

        default:
            break;
    }

    int missing_req = 0;
    int verified = 0;
    int builtin = 0;
    for (const auto& e : chk.entries) {
        if (e.status == BiosStatus::MissingRequired) ++missing_req;
        else if (e.status == BiosStatus::VerifiedReal) ++verified;
        else if (e.status == BiosStatus::BuiltinCompatible) ++builtin;
    }
    chk.launch_blocked = (missing_req > 0);
    if (chk.launch_blocked) {
        chk.summary_message = "Required BIOS missing for " + chk.platform_name + ".";
    } else if (chk.entries.empty()) {
        chk.summary_message = "No BIOS required.";
    } else if (verified == static_cast<int>(chk.entries.size())) {
        chk.summary_message = "All BIOS files verified.";
    } else if (builtin > 0) {
        chk.summary_message = "Built-in compatible/HLE BIOS active (real BIOS optional).";
    } else {
        chk.summary_message = "Required BIOS verified.";
    }
    return chk;
}

std::string format_bios_report_json(const PlatformBiosCheck& check) {
    std::ostringstream ss;
    ss << "{"
       << "\"platform\":" << check.platform << ","
       << "\"platformName\":\"" << json_escape(check.platform_name) << "\","
       << "\"launchBlocked\":" << (check.launch_blocked ? "true" : "false") << ","
       << "\"hasBuiltinFallback\":" << (check.has_builtin_fallback ? "true" : "false") << ","
       << "\"summary\":\"" << json_escape(check.summary_message) << "\","
       << "\"entries\":[";
    for (size_t i = 0; i < check.entries.size(); ++i) {
        const auto& e = check.entries[i];
        if (i > 0) ss << ",";
        ss << "{"
           << "\"id\":\"" << json_escape(e.id) << "\","
           << "\"expectedFile\":\"" << json_escape(e.expected_file) << "\","
           << "\"expectedMd5\":\"" << json_escape(e.expected_md5) << "\","
           << "\"expectedSize\":" << e.expected_size << ","
           << "\"required\":" << (e.required ? "true" : "false") << ","
           << "\"hasBuiltinFallback\":" << (e.has_builtin_fallback ? "true" : "false") << ","
           << "\"status\":\"" << status_to_str(e.status) << "\","
           << "\"foundPath\":\"" << json_escape(e.found_path) << "\","
           << "\"foundMd5\":\"" << json_escape(e.found_md5) << "\","
           << "\"foundSize\":" << e.found_size << ","
           << "\"description\":\"" << json_escape(e.description) << "\""
           << "}";
    }
    ss << "]}";
    return ss.str();
}

} // namespace storm
