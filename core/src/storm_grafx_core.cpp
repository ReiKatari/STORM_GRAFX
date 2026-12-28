#include "storm_grafx_core.h"
#include "storm_internal.hpp"
#include "storm_bios.hpp"
#include "storm_compiler.hpp"
#include "bridges/storm_engine_api.h"

extern "C" {
#include "rc_hash.h"
#include "rc_consoles.h"
#include <libchdr/chd.h>
#include <libchdr/cdrom.h>
}

#define MINIZ_NO_ZLIB_COMPATIBLE_NAMES
#include <miniz.h>
#undef MINIZ_NO_ZLIB_COMPATIBLE_NAMES

#include <algorithm>
#include <atomic>
#include <cctype>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <mutex>
#include <string>
#include <vector>

#ifdef _WIN32
  #ifndef WIN32_LEAN_AND_MEAN
  #define WIN32_LEAN_AND_MEAN
  #endif
  #include <windows.h>
#else
  #include <dlfcn.h>
#endif

#ifdef __ANDROID__
  #include <android/log.h>
  #define CORE_LOG(...) __android_log_print(ANDROID_LOG_INFO, "StormGrafxCore", __VA_ARGS__)
#else
  #define CORE_LOG(...) ((void)0)
#endif

namespace fs = std::filesystem;

namespace {

static constexpr int kMaxPorts = 5;

static std::string to_lower_str(std::string s) {
    for (char& c : s) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
    return s;
}

static std::string to_lower_ext(const char* path) {
    if (!path) return {};
    std::string s(path);
    auto dot = s.rfind('.');
    if (dot == std::string::npos) return {};
    return to_lower_str(s.substr(dot));
}

static FILE* storm_fopen_utf8(const char* path, const char* mode) {
    if (!path || !path[0] || !mode) return nullptr;
#ifdef _WIN32
    int wlen = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    int mlen = MultiByteToWideChar(CP_UTF8, 0, mode, -1, nullptr, 0);
    if (wlen > 0 && mlen > 0) {
        std::wstring wp(static_cast<size_t>(wlen), L'\0');
        std::wstring wm(static_cast<size_t>(mlen), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wp[0], wlen);
        MultiByteToWideChar(CP_UTF8, 0, mode, -1, &wm[0], mlen);
        FILE* f = _wfopen(wp.c_str(), wm.c_str());
        if (f) return f;
    }
#endif
    return std::fopen(path, mode);
}

static bool read_file_bytes(const char* path, std::vector<uint8_t>& out, size_t max_bytes = 256u * 1024u * 1024u) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    if (sz <= 0 || static_cast<size_t>(sz) > max_bytes) {
        std::fclose(f);
        return false;
    }
    std::fseek(f, 0, SEEK_SET);
    out.resize(static_cast<size_t>(sz));
    size_t rd = std::fread(out.data(), 1, out.size(), f);
    std::fclose(f);
    out.resize(rd);
    return rd > 0;
}

/* Atomic .tmp + replace write for crash-safe saves and savestates */
static bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data) return false;
    std::error_code ec;
    fs::path dst = fs::u8path(path);
    if (dst.has_parent_path()) {
        fs::create_directories(dst.parent_path(), ec);
    }
    std::string tmp_path = std::string(path) + ".tmp";
    FILE* f = storm_fopen_utf8(tmp_path.c_str(), "wb");
    if (!f) return false;
    size_t wr = std::fwrite(data, 1, size, f);
    int flush_rc = std::fflush(f);
    int close_rc = std::fclose(f);
    if (wr != size || flush_rc != 0 || close_rc != 0) {
        fs::remove(fs::u8path(tmp_path), ec);
        return false;
    }
#ifdef _WIN32
    int wtmp_len = MultiByteToWideChar(CP_UTF8, 0, tmp_path.c_str(), -1, nullptr, 0);
    int wdst_len = MultiByteToWideChar(CP_UTF8, 0, path, -1, nullptr, 0);
    if (wtmp_len > 0 && wdst_len > 0) {
        std::wstring wtmp(static_cast<size_t>(wtmp_len), L'\0');
        std::wstring wdst(static_cast<size_t>(wdst_len), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, tmp_path.c_str(), -1, &wtmp[0], wtmp_len);
        MultiByteToWideChar(CP_UTF8, 0, path, -1, &wdst[0], wdst_len);
        if (MoveFileExW(wtmp.c_str(), wdst.c_str(), MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH)) {
            return true;
        }
    }
    fs::rename(fs::u8path(tmp_path), dst, ec);
    if (ec) {
        fs::remove(dst, ec);
        ec.clear();
        fs::rename(fs::u8path(tmp_path), dst, ec);
    }
    return !ec;
#else
    if (std::rename(tmp_path.c_str(), path) == 0) {
        return true;
    }
    fs::remove(fs::u8path(tmp_path), ec);
    return false;
#endif
}

static bool has_chd_magic(const char* path) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    char hdr[8] = {};
    size_t rd = std::fread(hdr, 1, sizeof(hdr), f);
    std::fclose(f);
    return rd == 8 && std::memcmp(hdr, "MComprHD", 8) == 0;
}

/* ==================== RetroAchievements CHD + CUE/ISO Disc Reader (GRAFX-045) ==================== */

#ifndef RC_HASH_NO_DISC
static rc_hash_cdreader_t g_default_cdreader{};
static std::once_flag g_ra_cdreader_once;

struct StormChdTrackInfo {
    int track_num = 0;
    bool is_audio = false;
    uint32_t start_lba = 0;
    uint32_t sector_count = 0;
    uint32_t chd_frame_offset = 0;
    uint32_t user_data_offset = 0; /* 0 (MODE1/2048), 16 (MODE1_RAW/MODE2_RAW), 24 (MODE2_FORM1 raw) */
};

struct StormRaCdHandle {
    bool is_chd = false;
    void* default_handle = nullptr;
    chd_file* chd = nullptr;
    uint32_t hunk_bytes = 0;
    uint32_t sectors_per_hunk = 0;
    StormChdTrackInfo track{};
    std::vector<uint8_t> hunk_buf;
    uint32_t cached_hunk = 0xFFFFFFFFu;
};

static bool parse_chd_tracks(chd_file* chd, std::vector<StormChdTrackInfo>& out_tracks) {
    out_tracks.clear();
    uint32_t current_lba = 0;
    uint32_t file_offset = 0;
    char meta[512];

    for (int i = 0; i < 99; ++i) {
        int track = 0, frames = 0, pregap = 0, postgap = 0;
        char type[64] = {}, subtype[32] = {}, pgtype[32] = {}, pgsub[32] = {};
        std::memset(meta, 0, sizeof(meta));

        bool found = false;
        if (chd_get_metadata(chd, CDROM_TRACK_METADATA2_TAG, static_cast<uint32_t>(i),
                             meta, sizeof(meta) - 1, nullptr, nullptr, nullptr) == CHDERR_NONE) {
            if (std::sscanf(meta, "TRACK:%d TYPE:%63s SUBTYPE:%31s FRAMES:%d PREGAP:%d PGTYPE:%31s PGSUB:%31s POSTGAP:%d",
                            &track, type, subtype, &frames, &pregap, pgtype, pgsub, &postgap) == 8) {
                found = true;
            }
        } else if (chd_get_metadata(chd, CDROM_TRACK_METADATA_TAG, static_cast<uint32_t>(i),
                                    meta, sizeof(meta) - 1, nullptr, nullptr, nullptr) == CHDERR_NONE) {
            if (std::sscanf(meta, "TRACK:%d TYPE:%63s SUBTYPE:%31s FRAMES:%d",
                            &track, type, subtype, &frames) == 4) {
                found = true;
            }
        }
        if (!found) break;
        if (frames <= 0 || pregap < 0 || postgap < 0) return false;

        const uint32_t pregap_real = (pgtype[0] == 'V') ? 0u : static_cast<uint32_t>(pregap);
        const uint32_t pregap_dv = (pgtype[0] == 'V') ? static_cast<uint32_t>(pregap) : 0u;
        if (static_cast<uint32_t>(frames) <= pregap_dv) return false;

        current_lba += pregap_real + pregap_dv;
        const uint32_t data_frames = static_cast<uint32_t>(frames) - pregap_dv;

        StormChdTrackInfo ti{};
        ti.track_num = track;
        ti.is_audio = (std::strcmp(type, "AUDIO") == 0);
        ti.start_lba = current_lba;
        ti.sector_count = data_frames;
        ti.chd_frame_offset = file_offset + pregap_dv;
        if (std::strcmp(type, "MODE1_RAW") == 0) {
            ti.user_data_offset = 16u;
        } else if (std::strcmp(type, "MODE2_RAW") == 0) {
            ti.user_data_offset = 24u;
        } else if (std::strcmp(type, "MODE2_FORM1") == 0 || std::strcmp(type, "MODE2_FORM_MIX") == 0) {
            ti.user_data_offset = 8u;
        } else {
            ti.user_data_offset = 0u;
        }
        out_tracks.push_back(ti);

        current_lba += data_frames + static_cast<uint32_t>(postgap);
        /* CHD pads each track to 4-frame boundary */
        file_offset += ((static_cast<uint32_t>(frames) + 3u) / 4u) * 4u;
    }
    return !out_tracks.empty();
}

static void* RC_CCONV storm_ra_cd_open_track_impl(const char* path, uint32_t track, const struct rc_hash_iterator* iterator) {
    if (!path || !path[0]) return nullptr;
    const std::string ext = to_lower_ext(path);
    if (ext != ".chd" && !has_chd_magic(path)) {
        void* dh = nullptr;
        if (g_default_cdreader.open_track_iterator && iterator) {
            dh = g_default_cdreader.open_track_iterator(path, track, iterator);
        } else if (g_default_cdreader.open_track) {
            dh = g_default_cdreader.open_track(path, track);
        }
        if (!dh) return nullptr;
        auto* h = new StormRaCdHandle();
        h->is_chd = false;
        h->default_handle = dh;
        return h;
    }

    chd_file* chd = nullptr;
    if (chd_open(path, CHD_OPEN_READ, nullptr, &chd) != CHDERR_NONE || !chd) {
        return nullptr;
    }
    const chd_header* hdr = chd_get_header(chd);
    if (!hdr || hdr->hunkbytes == 0 || (hdr->hunkbytes % CD_FRAME_SIZE) != 0) {
        chd_close(chd);
        return nullptr;
    }
    std::vector<StormChdTrackInfo> tracks;
    if (!parse_chd_tracks(chd, tracks)) {
        chd_close(chd);
        return nullptr;
    }

    const StormChdTrackInfo* chosen = nullptr;
    if (track == RC_HASH_CDTRACK_FIRST_DATA) {
        for (const auto& t : tracks) {
            if (!t.is_audio) { chosen = &t; break; }
        }
    } else if (track == RC_HASH_CDTRACK_LAST) {
        chosen = &tracks.back();
    } else if (track == RC_HASH_CDTRACK_LARGEST) {
        for (const auto& t : tracks) {
            if (!chosen || t.sector_count > chosen->sector_count) chosen = &t;
        }
    } else if (track == RC_HASH_CDTRACK_FIRST_OF_SECOND_SESSION) {
        chosen = &tracks.back();
    } else {
        for (const auto& t : tracks) {
            if (static_cast<uint32_t>(t.track_num) == track) { chosen = &t; break; }
        }
    }

    if (!chosen) {
        chd_close(chd);
        return nullptr;
    }

    auto* h = new StormRaCdHandle();
    h->is_chd = true;
    h->chd = chd;
    h->hunk_bytes = hdr->hunkbytes;
    h->sectors_per_hunk = hdr->hunkbytes / CD_FRAME_SIZE;
    h->track = *chosen;
    h->hunk_buf.resize(h->hunk_bytes);
    h->cached_hunk = 0xFFFFFFFFu;
    return h;
}

static void* RC_CCONV storm_ra_cd_open_track(const char* path, uint32_t track) {
    return storm_ra_cd_open_track_impl(path, track, nullptr);
}

static void* RC_CCONV storm_ra_cd_open_track_iterator(const char* path, uint32_t track, const struct rc_hash_iterator* iterator) {
    return storm_ra_cd_open_track_impl(path, track, iterator);
}

static size_t RC_CCONV storm_ra_cd_read_sector(void* track_handle, uint32_t sector, void* buffer, size_t requested_bytes) {
    auto* h = static_cast<StormRaCdHandle*>(track_handle);
    if (!h || !buffer || requested_bytes == 0) return 0;
    if (!h->is_chd) {
        return g_default_cdreader.read_sector
            ? g_default_cdreader.read_sector(h->default_handle, sector, buffer, requested_bytes)
            : 0u;
    }
    if (!h->chd || h->sectors_per_hunk == 0) return 0;
    if (sector < h->track.start_lba || sector >= h->track.start_lba + h->track.sector_count) return 0;

    uint8_t* dst = static_cast<uint8_t*>(buffer);
    size_t total_read = 0;
    uint32_t cur_lba = sector;
    while (total_read < requested_bytes) {
        if (cur_lba < h->track.start_lba || cur_lba >= h->track.start_lba + h->track.sector_count) break;
        const uint32_t chd_frame = h->track.chd_frame_offset + (cur_lba - h->track.start_lba);
        const uint32_t hunk_idx = chd_frame / h->sectors_per_hunk;
        const uint32_t frame_in_hunk = chd_frame % h->sectors_per_hunk;
        if (h->cached_hunk != hunk_idx) {
            if (chd_read(h->chd, hunk_idx, h->hunk_buf.data()) != CHDERR_NONE) break;
            h->cached_hunk = hunk_idx;
        }
        const uint32_t byte_off = frame_in_hunk * CD_FRAME_SIZE + h->track.user_data_offset;
        if (byte_off + 2048u > h->hunk_bytes) break;
        const size_t chunk = std::min<size_t>(2048u, requested_bytes - total_read);
        std::memcpy(dst + total_read, h->hunk_buf.data() + byte_off, chunk);
        total_read += chunk;
        ++cur_lba;
    }
    return total_read;
}

static void RC_CCONV storm_ra_cd_close_track(void* track_handle) {
    auto* h = static_cast<StormRaCdHandle*>(track_handle);
    if (!h) return;
    if (!h->is_chd) {
        if (g_default_cdreader.close_track && h->default_handle) {
            g_default_cdreader.close_track(h->default_handle);
        }
    } else if (h->chd) {
        chd_close(h->chd);
    }
    delete h;
}

static uint32_t RC_CCONV storm_ra_cd_first_track_sector(void* track_handle) {
    auto* h = static_cast<StormRaCdHandle*>(track_handle);
    if (!h) return 0;
    if (!h->is_chd) {
        return g_default_cdreader.first_track_sector
            ? g_default_cdreader.first_track_sector(h->default_handle)
            : 0u;
    }
    return h->track.start_lba;
}

static void init_ra_cdreader_once() {
    std::call_once(g_ra_cdreader_once, []() {
        rc_hash_get_default_cdreader(&g_default_cdreader);
        rc_hash_cdreader_t custom{};
        custom.open_track = storm_ra_cd_open_track;
        custom.read_sector = storm_ra_cd_read_sector;
        custom.close_track = storm_ra_cd_close_track;
        custom.first_track_sector = storm_ra_cd_first_track_sector;
        custom.open_track_iterator = storm_ra_cd_open_track_iterator;
        rc_hash_init_custom_cdreader(&custom);
    });
}
#else
static void init_ra_cdreader_once() {}
#endif

static bool is_nec_media_ext(const std::string& ext) {
    static const char* kExts[] = {
        ".pce", ".sgx", ".hes", ".pcfx", ".cue", ".chd", ".ccd", ".toc", ".m3u",
        ".p6", ".p6t", ".cas", ".wav", ".d88", ".88d", ".t88", ".n88", ".cmt", ".n80",
        ".fdi", ".hdi", ".nhd", ".vhd", ".d98", ".thd", ".fdd", ".2hd", ".xdf", ".nfd", ".nfdi",
        ".iso", ".rom", ".bin"
    };
    for (const char* k : kExts) {
        if (ext == k) return true;
    }
    return false;
}

static fs::path resolve_zip_extract_dir(const char* save_dir) {
    std::error_code ec;
    if (save_dir && save_dir[0]) {
        fs::path sdir = fs::u8path(save_dir);
        fs::path candidate = sdir.has_parent_path() ? (sdir.parent_path() / "cache" / "storm_grafx_zip") : (sdir / "storm_grafx_zip");
        fs::create_directories(candidate, ec);
        if (!ec) return candidate;
    }
    fs::path fallback = fs::temp_directory_path(ec) / "storm_grafx_zip";
    fs::create_directories(fallback, ec);
    return fallback;
}

/* Sanitize a ZIP member relative path: prevent path traversal while preserving valid subfolders */
static fs::path sanitize_zip_rel_path(const char* raw_name) {
    if (!raw_name || !raw_name[0]) return {};
    fs::path rel;
    std::string cur;
    auto flush_seg = [&]() -> bool {
        if (cur.empty() || cur == ".") {
            cur.clear();
            return true;
        }
        if (cur == ".." || cur.find(':') != std::string::npos) {
            cur.clear();
            return false;
        }
        rel /= fs::u8path(cur);
        cur.clear();
        return true;
    };
    for (const char* p = raw_name; *p; ++p) {
        if (*p == '/' || *p == '\\') {
            if (!flush_seg()) return {};
        } else {
            cur.push_back(*p);
        }
    }
    if (!flush_seg()) return {};
    return rel;
}

/* GRAFX-012: Streaming ZIP extraction via FILE* (no full-archive RAM load), safe relative paths, full batch_dir cleanup */
static bool extract_zip_media(const char* zip_path, const char* save_dir, std::vector<uint8_t>& out_buf,
                              std::string& out_inner_name, std::string& out_temp_path, std::string& out_batch_dir) {
    FILE* zf = storm_fopen_utf8(zip_path, "rb");
    if (!zf) return false;

    mz_zip_archive zip{};
    if (!mz_zip_reader_init_cfile(&zip, zf, 0, 0)) {
        std::fclose(zf);
        return false;
    }

    const fs::path tdir = resolve_zip_extract_dir(save_dir);
    static std::atomic<uint32_t> seq{0};
    const fs::path batch_dir = tdir / ("z_" + std::to_string(seq.fetch_add(1)));

    int best_score = -1;
    mz_uint best_idx = 0;
    std::string best_fn;
    mz_uint count = mz_zip_reader_get_num_files(&zip);
    for (mz_uint i = 0; i < count; ++i) {
        mz_zip_archive_file_stat st{};
        if (!mz_zip_reader_file_stat(&zip, i, &st)) continue;
        if (st.m_is_directory) continue;
        std::string fn = st.m_filename;
        std::string ext = to_lower_ext(fn.c_str());
        if (!is_nec_media_ext(ext)) continue;
        int score = (ext == ".cue" || ext == ".chd" || ext == ".ccd" || ext == ".m3u") ? 10 : 5;
        if (score > best_score) {
            best_score = score;
            best_idx = i;
            best_fn = fn;
        }
    }
    if (best_score < 0) {
        mz_zip_reader_end(&zip);
        std::fclose(zf);
        return false;
    }

    std::error_code ec;
    fs::create_directories(batch_dir, ec);
    bool found = false;
    std::string best_ext = to_lower_ext(best_fn.c_str());
    const bool is_cue_bundle = (best_ext == ".cue" || best_ext == ".ccd" || best_ext == ".m3u");

    auto stream_extract_one = [&](mz_uint idx, const fs::path& dst) -> bool {
        if (dst.has_parent_path()) fs::create_directories(dst.parent_path(), ec);
        FILE* outf = storm_fopen_utf8(dst.u8string().c_str(), "wb");
        if (!outf) return false;
        mz_bool ok = mz_zip_reader_extract_to_cfile(&zip, idx, outf, 0);
        std::fclose(outf);
        return ok != 0;
    };

    if (is_cue_bundle) {
        for (mz_uint i = 0; i < count; ++i) {
            mz_zip_archive_file_stat st{};
            if (!mz_zip_reader_file_stat(&zip, i, &st) || st.m_is_directory) continue;
            fs::path rel = sanitize_zip_rel_path(st.m_filename);
            if (rel.empty()) continue;
            fs::path dst = batch_dir / rel;
            if (stream_extract_one(i, dst) && i == best_idx) {
                out_inner_name = best_fn;
                out_temp_path = dst.u8string();
                out_batch_dir = batch_dir.u8string();
                found = true;
            }
        }
    } else {
        fs::path rel = sanitize_zip_rel_path(best_fn.c_str());
        if (rel.empty()) rel = fs::u8path(best_fn).filename();
        fs::path tp = batch_dir / rel;
        if (stream_extract_one(best_idx, tp)) {
            out_inner_name = best_fn;
            out_temp_path = tp.u8string();
            out_batch_dir = batch_dir.u8string();
            /* Only pull small ROMs (<= 32 MB) into memory buffer; large CDs stream directly from extracted path */
            auto fsz = fs::file_size(tp, ec);
            if (!ec && fsz > 0 && fsz <= 32u * 1024u * 1024u && best_ext != ".chd" && best_ext != ".iso") {
                read_file_bytes(out_temp_path.c_str(), out_buf, 32u * 1024u * 1024u);
            }
            found = true;
        }
    }

    mz_zip_reader_end(&zip);
    std::fclose(zf);
    if (!found) {
        fs::remove_all(batch_dir, ec);
    }
    return found;
}

static bool supports_auto_rewind_platform(int platform) {
    switch (platform) {
        case STORM_PLATFORM_TG16:
        case STORM_PLATFORM_TGCD:
        case STORM_PLATFORM_SGX:
        case STORM_PLATFORM_TURBOEXPRESS:
        case STORM_PLATFORM_PCFX:
        case STORM_PLATFORM_PC6001:
        case STORM_PLATFORM_PC6601:
        case STORM_PLATFORM_PC8001:
        case STORM_PLATFORM_PC8801:
        case STORM_PLATFORM_PC9801:
        case STORM_PLATFORM_PC9821:
        case STORM_PLATFORM_PC_ENGINE:
        case STORM_PLATFORM_PC_ENGINE_CD:
            return true;
        default:
            return false;
    }
}

static int detect_platform(const char* path_or_name, int hint) {
    std::string low = path_or_name ? to_lower_str(path_or_name) : "";
    std::string ext = to_lower_ext(path_or_name);
    const bool is_cd_ext = (ext == ".chd" || ext == ".cue" || ext == ".ccd" || ext == ".toc" || ext == ".m3u");
    const bool has_pc66_marker = (low.find("6601") != std::string::npos ||
                                  low.find("pc-66") != std::string::npos ||
                                  low.find("pc66") != std::string::npos);

    if (hint >= STORM_PLATFORM_TG16 && hint <= STORM_PLATFORM_PC_ENGINE_CD) {
        if (hint == STORM_PLATFORM_PC6001 && has_pc66_marker) {
            return STORM_PLATFORM_PC6601;
        }
        if (is_cd_ext &&
            (hint == STORM_PLATFORM_TG16 || hint == STORM_PLATFORM_PC_ENGINE ||
             hint == STORM_PLATFORM_SGX || hint == STORM_PLATFORM_TURBOEXPRESS)) {
            if (low.find("pc-fx") != std::string::npos || low.find("pcfx") != std::string::npos) {
                return STORM_PLATFORM_PCFX;
            }
            if (low.find("pc-9821") != std::string::npos || low.find("pc9821") != std::string::npos) {
                return STORM_PLATFORM_PC9821;
            }
            return (hint == STORM_PLATFORM_PC_ENGINE) ? STORM_PLATFORM_PC_ENGINE_CD : STORM_PLATFORM_TGCD;
        }
        return hint;
    }

    if (ext == ".pcfx") return STORM_PLATFORM_PCFX;
    if (ext == ".sgx") return STORM_PLATFORM_SGX;
    if (ext == ".hes") return STORM_PLATFORM_TG16;
    if (ext == ".pce") {
        if (low.find("supergrafx") != std::string::npos || low.find("[sgx]") != std::string::npos) return STORM_PLATFORM_SGX;
        if (low.find("turboexpress") != std::string::npos || low.find("pc engine gt") != std::string::npos) return STORM_PLATFORM_TURBOEXPRESS;
        if (low.find("pc engine") != std::string::npos || low.find("(japan)") != std::string::npos) return STORM_PLATFORM_PC_ENGINE;
        return STORM_PLATFORM_TG16;
    }
    if (ext == ".p6" || ext == ".p6t" || ext == ".cas") {
        if (has_pc66_marker) return STORM_PLATFORM_PC6601;
        return STORM_PLATFORM_PC6001;
    }
    if (ext == ".n80") return STORM_PLATFORM_PC8001;
    if (ext == ".t88" || ext == ".cmt" || ext == ".88d" || ext == ".n88") {
        if (low.find("8001") != std::string::npos || low.find("pc-80") != std::string::npos) return STORM_PLATFORM_PC8001;
        return STORM_PLATFORM_PC8801;
    }
    if (ext == ".wav") {
        if (low.find("8801") != std::string::npos || low.find("pc-88") != std::string::npos) return STORM_PLATFORM_PC8801;
        if (low.find("8001") != std::string::npos || low.find("pc-80") != std::string::npos) return STORM_PLATFORM_PC8001;
        if (has_pc66_marker) return STORM_PLATFORM_PC6601;
        return STORM_PLATFORM_PC6001;
    }
    if (ext == ".d88") {
        if (has_pc66_marker) return STORM_PLATFORM_PC6601;
        if (low.find("6001") != std::string::npos || low.find("pc-60") != std::string::npos) return STORM_PLATFORM_PC6001;
        if (low.find("8001") != std::string::npos || low.find("pc-80") != std::string::npos) return STORM_PLATFORM_PC8001;
        if (low.find("9821") != std::string::npos) return STORM_PLATFORM_PC9821;
        if (low.find("9801") != std::string::npos || low.find("pc-98") != std::string::npos || low.find("pc98") != std::string::npos) return STORM_PLATFORM_PC9801;
        return STORM_PLATFORM_PC8801;
    }
    if (ext == ".fdi" || ext == ".hdi" || ext == ".nhd" || ext == ".vhd" || ext == ".d98" || ext == ".thd" ||
        ext == ".fdd" || ext == ".2hd" || ext == ".xdf" || ext == ".nfd" || ext == ".nfdi") {
        if (low.find("9821") != std::string::npos || low.find("pegc") != std::string::npos) return STORM_PLATFORM_PC9821;
        return STORM_PLATFORM_PC9801;
    }
    if (ext == ".iso") return STORM_PLATFORM_PC9821;
    if (ext == ".cue" || ext == ".chd" || ext == ".ccd" || ext == ".toc" || ext == ".m3u") {
        if (low.find("pc-fx") != std::string::npos || low.find("pcfx") != std::string::npos) return STORM_PLATFORM_PCFX;
        if (low.find("pc-9821") != std::string::npos || low.find("pc9821") != std::string::npos) return STORM_PLATFORM_PC9821;
        if (low.find("pc engine cd") != std::string::npos || low.find("pcecd") != std::string::npos) return STORM_PLATFORM_PC_ENGINE_CD;
        return STORM_PLATFORM_TGCD;
    }
    return STORM_PLATFORM_TG16;
}

static uint32_t platform_hw_flags(int platform) {
    switch (platform) {
        case STORM_PLATFORM_TG16:
        case STORM_PLATFORM_PC_ENGINE:    return STORM_HW_SIX_BUTTON;
        case STORM_PLATFORM_TGCD:
        case STORM_PLATFORM_PC_ENGINE_CD: return STORM_HW_CDROM | STORM_HW_ARCADE_CARD | STORM_HW_SIX_BUTTON | STORM_HW_BIOS_REQ;
        case STORM_PLATFORM_SGX:          return STORM_HW_SUPERGRAFX | STORM_HW_SIX_BUTTON;
        case STORM_PLATFORM_TURBOEXPRESS: return 0;
        case STORM_PLATFORM_PCFX:         return STORM_HW_CDROM | STORM_HW_SIX_BUTTON | STORM_HW_MOUSE | STORM_HW_BIOS_REQ;
        case STORM_PLATFORM_PC6001:       return STORM_HW_KEYBOARD | STORM_HW_TAPE;
        case STORM_PLATFORM_PC6601:       return STORM_HW_KEYBOARD | STORM_HW_FLOPPY | STORM_HW_TAPE;
        case STORM_PLATFORM_PC8001:       return STORM_HW_KEYBOARD | STORM_HW_TAPE | STORM_HW_FLOPPY | STORM_HW_BIOS_REQ;
        case STORM_PLATFORM_PC8801:       return STORM_HW_KEYBOARD | STORM_HW_FLOPPY | STORM_HW_TAPE | STORM_HW_BIOS_REQ;
        case STORM_PLATFORM_PC9801:       return STORM_HW_KEYBOARD | STORM_HW_MOUSE | STORM_HW_FLOPPY;
        case STORM_PLATFORM_PC9821:       return STORM_HW_KEYBOARD | STORM_HW_MOUSE | STORM_HW_FLOPPY | STORM_HW_CDROM;
        default:                          return 0;
    }
}

static int resolve_engine_id(int platform, const StormGrafxConfig& cfg) {
    switch (platform) {
        case STORM_PLATFORM_TG16:
        case STORM_PLATFORM_PC_ENGINE:
        case STORM_PLATFORM_SGX:
        case STORM_PLATFORM_TURBOEXPRESS:
            if (cfg.preferred_core_pce == STORM_CORE_BEETLE_PCE) return STORM_CORE_BEETLE_PCE;
            return STORM_CORE_GEARGRAFX;
        case STORM_PLATFORM_TGCD:
        case STORM_PLATFORM_PC_ENGINE_CD:
            if (cfg.preferred_core_pce == STORM_CORE_GEARGRAFX) return STORM_CORE_GEARGRAFX;
            return STORM_CORE_BEETLE_PCE;
        case STORM_PLATFORM_PCFX:
            return STORM_CORE_BEETLE_PCFX;
        case STORM_PLATFORM_PC6001:
        case STORM_PLATFORM_PC6601:
            return STORM_CORE_PC6001VX;
        case STORM_PLATFORM_PC8001:
        case STORM_PLATFORM_PC8801:
            return STORM_CORE_QUASI88;
        case STORM_PLATFORM_PC9801:
        case STORM_PLATFORM_PC9821:
            return STORM_CORE_NP2KAI;
        default:
            return STORM_CORE_GEARGRAFX;
    }
}

static int effective_upscale_factor(int requested_scale, int upscale_mode) {
    switch (upscale_mode) {
        case STORM_UPSCALE_SCALE3X:    return 3;
        case STORM_UPSCALE_XBRZ_2X:    return 2;
        case STORM_UPSCALE_XBRZ_3X:    return 3;
        case STORM_UPSCALE_XBRZ_4X:    return 4;
        case STORM_UPSCALE_FSR1_EASU:
        case STORM_UPSCALE_FSR3_SHARP: return 1;
        default:                       return std::clamp(requested_scale, 1, 4);
    }
}

/* Dynamic loader for the 4 isolated internal engine modules */
struct DynamicEngineModule {
#ifdef _WIN32
    HMODULE handle = nullptr;
#else
    void* handle = nullptr;
#endif
    const StormEngineVTable* vtable = nullptr;
};

static DynamicEngineModule load_engine_module(int engine_id) {
    DynamicEngineModule mod{};
    if (engine_id == STORM_CORE_GEARGRAFX) {
        mod.vtable = storm_get_geargrafx_engine();
        return mod;
    }
    if (engine_id == STORM_CORE_PC6001VX) {
        mod.vtable = storm_get_pc6001_engine();
        return mod;
    }

#ifdef STORM_GRAFX_STATIC_ENGINES
    switch (engine_id) {
        case STORM_CORE_BEETLE_PCE:  mod.vtable = storm_engine_pce_entry(); break;
        case STORM_CORE_BEETLE_PCFX: mod.vtable = storm_engine_pcfx_entry(); break;
        case STORM_CORE_QUASI88:     mod.vtable = storm_engine_q88_entry(); break;
        case STORM_CORE_NP2KAI:      mod.vtable = storm_engine_np2_entry(); break;
        default: break;
    }
    return mod;
#else
    const char* base_name = nullptr;
    switch (engine_id) {
        case STORM_CORE_BEETLE_PCE:  base_name = "storm_engine_pce"; break;
        case STORM_CORE_BEETLE_PCFX: base_name = "storm_engine_pcfx"; break;
        case STORM_CORE_QUASI88:     base_name = "storm_engine_q88"; break;
        case STORM_CORE_NP2KAI:      base_name = "storm_engine_np2"; break;
        default: return mod;
    }

#ifdef _WIN32
    std::string dll_name = std::string(base_name) + ".dll";
    HMODULE self_mod = nullptr;
    GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
                       reinterpret_cast<LPCWSTR>(&storm_grafx_version), &self_mod);
    wchar_t self_path[MAX_PATH] = {};
    if (self_mod && GetModuleFileNameW(self_mod, self_path, MAX_PATH) > 0) {
        fs::path dir = fs::path(self_path).parent_path();
        fs::path full = dir / dll_name;
        mod.handle = LoadLibraryW(full.c_str());
    }
    if (!mod.handle) {
        mod.handle = LoadLibraryA(dll_name.c_str());
    }
    if (mod.handle) {
        auto fn = reinterpret_cast<StormEngineEntryFn>(GetProcAddress(mod.handle, "storm_engine_entry"));
        if (fn) mod.vtable = fn();
    }
#else
    std::string so_name = std::string("lib") + base_name + ".so";
    mod.handle = dlopen(so_name.c_str(), RTLD_LOCAL | RTLD_NOW);
    if (!mod.handle) {
        Dl_info dli{};
        if (dladdr(reinterpret_cast<const void*>(&storm_grafx_version), &dli) && dli.dli_fname) {
            fs::path dir = fs::path(dli.dli_fname).parent_path();
            fs::path full = dir / so_name;
            mod.handle = dlopen(full.c_str(), RTLD_LOCAL | RTLD_NOW);
        }
    }
    if (mod.handle) {
        auto fn = reinterpret_cast<StormEngineEntryFn>(dlsym(mod.handle, "storm_engine_entry"));
        if (fn) mod.vtable = fn();
    }
#endif
    return mod;
#endif
}

static void unload_engine_module(DynamicEngineModule& mod) {
    if (mod.handle) {
#ifdef _WIN32
        FreeLibrary(mod.handle);
#else
        dlclose(mod.handle);
#endif
        mod.handle = nullptr;
    }
    mod.vtable = nullptr;
}

static uint32_t map_ra_console_id(int platform) {
    switch (platform) {
        case STORM_PLATFORM_TG16:
        case STORM_PLATFORM_PC_ENGINE:
        case STORM_PLATFORM_SGX:
        case STORM_PLATFORM_TURBOEXPRESS: return RC_CONSOLE_PC_ENGINE;
        case STORM_PLATFORM_TGCD:
        case STORM_PLATFORM_PC_ENGINE_CD: return RC_CONSOLE_PC_ENGINE_CD;
        case STORM_PLATFORM_PCFX:         return RC_CONSOLE_PCFX;
        case STORM_PLATFORM_PC8001:
        case STORM_PLATFORM_PC8801:       return RC_CONSOLE_PC8800;
        case STORM_PLATFORM_PC9801:
        case STORM_PLATFORM_PC9821:       return RC_CONSOLE_PC9800;
        default:                          return RC_CONSOLE_PC_ENGINE;
    }
}

} // namespace

struct StormGrafxContext {
    std::recursive_mutex mutex;
    StormGrafxConfig cfg{};
    StormGrafxAudioConfig audio_cfg{};
    StormGrafxRomInfo rom_info{};

    DynamicEngineModule active_mod{};
    StormEngineInstance* engine_inst = nullptr;

    std::vector<uint32_t> raw_frame_rgba;
    std::atomic<int> raw_w{256};
    std::atomic<int> raw_h{224};
    std::atomic<float> fps{59.826f};
    bool loaded = false;
    bool sram_dirty = false;
    bool suppress_video_this_frame = false;
    bool suppress_audio_this_frame = false;
    std::string temp_extracted_path;
    std::string temp_extracted_dir;
    std::string loaded_rom_path;
    std::string loaded_rom_name;
    std::vector<uint8_t> loaded_rom_bytes;
    std::string pending_patch_path;
    std::string last_error;
    std::string ra_hash;

    /* 5-player Multitap + 3-position Turbo switches */
    uint32_t pad_masks[kMaxPorts] = {0, 0, 0, 0, 0};
    uint32_t local_pad_masks[kMaxPorts] = {0, 0, 0, 0, 0};
    int turbo_speed_i[kMaxPorts] = {0, 0, 0, 0, 0};
    int turbo_speed_ii[kMaxPorts] = {0, 0, 0, 0, 0};
    int pc98_keyboard_us = 1;
    int16_t analog_lx = 0;
    int16_t analog_ly = 0;
    int16_t analog_rx = 0;
    int16_t analog_ry = 0;
    bool mouse_enabled = false;
    float ff_mult = 1.0f;
    float ff_step_accum = 0.0f;
    bool ff_mute = false;
    int upscale_scale = 1;
    int upscale_mode = STORM_UPSCALE_NONE;
    int cpu_overclock_pct = 100;
    int frame_skip = 0;
    int frame_skip_counter = 0;
    uint32_t frame_counter = 0;
    int hardcore_mode = 0;

    storm::VideoPostProcessor video_pp;
    storm::AudioDsp audio_dsp;
    storm::RewindRingBuffer rewind;
    storm::MemSearchSession mem_search;
    std::vector<storm::NormalizedCheatLine> active_cheats;
    storm::StormRaState* ra_state = nullptr;
    std::vector<uint32_t> upscaled_buf;
    std::vector<uint8_t> sram_shadow;
    std::vector<uint8_t> state_scratch;
    std::vector<uint8_t> run_ahead_state_buf;
    storm::StormNetplayTransport netplay{};
    storm::StormTripleBuffer<std::vector<uint32_t>> b2_triple_buf{};
};

namespace storm {
StormRaState* ra_state_from_ctx(const StormGrafxContext* ctx) {
    return ctx ? ctx->ra_state : nullptr;
}
std::recursive_mutex& core_mutex_from_ctx(const StormGrafxContext* ctx) {
    return const_cast<StormGrafxContext*>(ctx)->mutex;
}
bool is_hardcore_from_ctx(const StormGrafxContext* ctx) {
    return ctx && ctx->hardcore_mode != 0;
}
void sync_audio_sample_rate(StormGrafxContext* ctx, int actual_sample_rate) {
    if (!ctx || actual_sample_rate <= 0) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->audio_cfg.target_sample_rate = std::clamp(actual_sample_rate, 22050, 96000);
}

/* GRAFX-046: Full RetroAchievements memory mapping for PCE-CD (WRAM + 64KB CD RAM + 192KB SysCard RAM + 2KB BRAM + 2MB Arcade Card RAM),
   PC-FX (2MB Work RAM + 64KB SaveRAM), and PC-88 (64KB Main RAM + 4KB Text VRAM). */
uint32_t ra_peek_core_memory(const StormGrafxContext* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst || !buffer || num_bytes == 0) return 0;
    const auto* vt = ctx->active_mod.vtable;
    StormEngineInstance* inst = ctx->engine_inst;
    const int plat = ctx->rom_info.platform;

    struct Segment { uint32_t base; uint32_t size; int region; };
    const Segment* segs = nullptr;
    size_t seg_count = 0;

    static const Segment kPceCdSegs[] = {
        {0x000000u, 0x002000u, STORM_MEM_WRAM},         /* 8 KB Main RAM */
        {0x002000u, 0x010000u, STORM_MEM_CD_RAM},       /* 64 KB CD-ROM2 RAM */
        {0x012000u, 0x030000u, STORM_MEM_SYSCARD_RAM},  /* 192 KB Super System Card RAM */
        {0x042000u, 0x000800u, STORM_MEM_BRAM},         /* 2 KB BRAM */
        {0x042800u, 0x200000u, STORM_MEM_ARCADE_RAM},   /* 2 MB Arcade Card RAM */
    };
    static const Segment kPcfxSegs[] = {
        {0x000000u, 0x200000u, STORM_MEM_WRAM},         /* 2 MB System RAM */
        {0x200000u, 0x010000u, STORM_MEM_BRAM},         /* 64 KB Internal + External Backup RAM */
    };
    static const Segment kPc88Segs[] = {
        {0x000000u, 0x010000u, STORM_MEM_WRAM},         /* 64 KB Main RAM */
        {0x010000u, 0x001000u, STORM_MEM_VRAM},         /* 4 KB Text VRAM */
    };

    if (plat == STORM_PLATFORM_TGCD || plat == STORM_PLATFORM_PC_ENGINE_CD) {
        segs = kPceCdSegs;
        seg_count = sizeof(kPceCdSegs) / sizeof(kPceCdSegs[0]);
    } else if (plat == STORM_PLATFORM_PCFX) {
        segs = kPcfxSegs;
        seg_count = sizeof(kPcfxSegs) / sizeof(kPcfxSegs[0]);
    } else if (plat == STORM_PLATFORM_PC8001 || plat == STORM_PLATFORM_PC8801) {
        segs = kPc88Segs;
        seg_count = sizeof(kPc88Segs) / sizeof(kPc88Segs[0]);
    }

    if (!segs) {
        return static_cast<uint32_t>(vt->read_memory(inst, STORM_MEM_WRAM, address, buffer, num_bytes));
    }

    uint32_t done = 0;
    while (done < num_bytes) {
        const uint32_t cur = address + done;
        bool matched = false;
        for (size_t i = 0; i < seg_count; ++i) {
            if (cur >= segs[i].base && cur < segs[i].base + segs[i].size) {
                const uint32_t off = cur - segs[i].base;
                const uint32_t avail = std::min(num_bytes - done, segs[i].size - off);
                const size_t got = vt->read_memory(inst, segs[i].region, off, buffer + done, avail);
                if (got < avail) {
                    std::memset(buffer + done + got, 0, avail - got);
                }
                done += avail;
                matched = true;
                break;
            }
        }
        if (!matched) break;
    }
    return done;
}
} // namespace storm

static void on_engine_video(void* user, const uint32_t* rgba, int w, int h, float fps) {
    auto* ctx = static_cast<StormGrafxContext*>(user);
    if (!ctx || !rgba || w <= 0 || h <= 0) return;
    ctx->raw_w.store(w, std::memory_order_relaxed);
    ctx->raw_h.store(h, std::memory_order_relaxed);
    if (fps > 1.0f) ctx->fps.store(fps, std::memory_order_relaxed);
    if (ctx->suppress_video_this_frame) return;
    const size_t px_count = static_cast<size_t>(w) * static_cast<size_t>(h);
    /* GRAFX-022: Publish directly via lock-free triple buffer slot */
    auto& slot = ctx->b2_triple_buf.begin_write();
    slot.resize(px_count);
    std::memcpy(slot.data(), rgba, px_count * sizeof(uint32_t));
    ctx->b2_triple_buf.publish_write();
    /* Keep legacy raw_frame_rgba mirror in sync for callers expecting contiguous vector */
    ctx->raw_frame_rgba.resize(px_count);
    std::memcpy(ctx->raw_frame_rgba.data(), rgba, px_count * sizeof(uint32_t));
}

static void on_engine_audio(void* user, const int16_t* stereo_pcm, int frames, double sample_rate) {
    auto* ctx = static_cast<StormGrafxContext*>(user);
    if (!ctx || !stereo_pcm || frames <= 0 || ctx->suppress_audio_this_frame) return;
    /* Lock-free SPSC producer push (GRAFX-020) */
    ctx->audio_dsp.push_source_frames(stereo_pcm, frames, sample_rate, ctx->audio_cfg);
}

extern "C" {

STORM_GRAFX_API const char* storm_grafx_version(void) {
    return STORM_GRAFX_VERSION_STRING;
}

STORM_GRAFX_API void storm_grafx_get_default_config(StormGrafxConfig* out_cfg) {
    if (!out_cfg) return;
    std::memset(out_cfg, 0, sizeof(*out_cfg));
    out_cfg->preferred_core_pce = STORM_CORE_AUTO;
    out_cfg->preferred_platform_hint = STORM_PLATFORM_NONE;
    out_cfg->enable_storm_compiler = 1;
    out_cfg->storm_compiler_mode = STORM_COMPILER_AUTO;
    out_cfg->storm_compiler_cache_mb = 128;
    out_cfg->six_button_pad = 0;
    out_cfg->arcade_card_enabled = 1;
    out_cfg->color_correction_mode = STORM_COLOR_CORRECTION_DISABLED;
    out_cfg->lcd_ghosting = 0;
    out_cfg->video_filter = STORM_VIDEO_FILTER_NEAREST;
    out_cfg->audio_highpass_mode = STORM_AUDIO_HIGHPASS_REMOVE_DC;
    out_cfg->audio_interp_mode = STORM_AUDIO_INTERP_HERMITE;
    out_cfg->master_volume = 1.0f;
    out_cfg->run_ahead_frames = 0;
    out_cfg->rewind_enabled = 1;
    out_cfg->rewind_buffer_mb = 16;
    out_cfg->rewind_interval = 1;
    out_cfg->dynamic_rate_control = 1;
    out_cfg->drc_max_skew = 0.015f;
}

STORM_GRAFX_API StormGrafxContext* storm_grafx_create(void) {
    init_ra_cdreader_once();
    auto* ctx = new StormGrafxContext();
    storm_grafx_get_default_config(&ctx->cfg);
    ctx->audio_cfg.highpass_mode = ctx->cfg.audio_highpass_mode;
    ctx->audio_cfg.interp_mode = ctx->cfg.audio_interp_mode;
    ctx->audio_cfg.master_volume = ctx->cfg.master_volume;
    ctx->audio_cfg.dynamic_rate_control = ctx->cfg.dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = ctx->cfg.drc_max_skew;
    ctx->audio_cfg.target_sample_rate = 48000;
    ctx->rewind.configure(ctx->cfg.rewind_enabled != 0, ctx->cfg.rewind_buffer_mb, ctx->cfg.rewind_interval);
    ctx->ra_state = storm::ra_create();
    ctx->raw_frame_rgba.reserve(1024u * 512u);
    ctx->raw_frame_rgba.resize(256u * 224u, 0xFF000000u);
    auto& pslot = ctx->b2_triple_buf.begin_write();
    pslot.assign(256u * 224u, 0xFF000000u);
    ctx->b2_triple_buf.publish_write();
    return ctx;
}

STORM_GRAFX_API void storm_grafx_destroy(StormGrafxContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
    storm_grafx_unload_rom(ctx);
    storm::ra_destroy(ctx->ra_state);
    ctx->ra_state = nullptr;
    delete ctx;
}

STORM_GRAFX_API void storm_grafx_reset(StormGrafxContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (ctx->loaded && ctx->active_mod.vtable && ctx->engine_inst) {
        ctx->active_mod.vtable->reset(ctx->engine_inst);
    }
    ctx->rewind.reset();
    ctx->audio_dsp.reset();
    ctx->video_pp.reset();
}

STORM_GRAFX_API int storm_grafx_set_config(StormGrafxContext* ctx, const StormGrafxConfig* cfg) {
    if (!ctx || !cfg) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->cfg = *cfg;
    ctx->audio_cfg.highpass_mode = cfg->audio_highpass_mode;
    ctx->audio_cfg.interp_mode = cfg->audio_interp_mode;
    ctx->audio_cfg.master_volume = cfg->master_volume;
    ctx->audio_cfg.dynamic_rate_control = cfg->dynamic_rate_control;
    ctx->audio_cfg.drc_max_skew = cfg->drc_max_skew;
    ctx->rewind.configure(cfg->rewind_enabled != 0, cfg->rewind_buffer_mb, cfg->rewind_interval);
    if (ctx->engine_inst && ctx->active_mod.vtable) {
        ctx->active_mod.vtable->configure(ctx->engine_inst, &ctx->cfg, ctx->rom_info.platform);
    }
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_set_audio_config(StormGrafxContext* ctx, const StormGrafxAudioConfig* cfg) {
    if (!ctx || !cfg) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->audio_cfg = *cfg;
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_check_bios(int platform, const char* bios_dir, char* out_report_json, int cap) {
    storm::PlatformBiosCheck chk = storm::inspect_platform_bios(platform, bios_dir);
    if (out_report_json && cap > 0) {
        std::string js = storm::format_bios_report_json(chk);
        std::snprintf(out_report_json, cap, "%s", js.c_str());
    }
    return chk.launch_blocked ? STORM_ERR_BIOS_MISSING : STORM_OK;
}

STORM_GRAFX_API int storm_grafx_get_last_error(const StormGrafxContext* ctx, char* out_msg, int cap) {
    if (!ctx || !out_msg || cap <= 0) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    std::snprintf(out_msg, cap, "%s", ctx->last_error.c_str());
    return STORM_OK;
}

static int load_internal(StormGrafxContext* ctx, const char* file_path, const uint8_t* mem_buf, size_t mem_sz, const char* name_hint) {
    init_ra_cdreader_once();
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    std::string pending_patch = ctx->pending_patch_path;
    storm_grafx_unload_rom(ctx);
    ctx->last_error.clear();

    std::string effective_path = file_path ? file_path : "";
    std::vector<uint8_t> loaded_buf;
    std::string effective_name = name_hint ? name_hint : effective_path;

    std::string ext = to_lower_ext(effective_name.c_str());
    if (ext == ".zip" && file_path && file_path[0]) {
        std::string inner, tmp_p, batch_d;
        if (extract_zip_media(file_path, ctx->cfg.save_dir, loaded_buf, inner, tmp_p, batch_d)) {
            effective_name = inner;
            if (!tmp_p.empty()) {
                effective_path = tmp_p;
                ctx->temp_extracted_path = tmp_p;
            }
            if (!batch_d.empty()) {
                ctx->temp_extracted_dir = batch_d;
            }
        } else {
            ctx->last_error = "No supported NEC media found inside ZIP archive.";
            return STORM_ERR_LOAD_FAILED;
        }
    } else if (mem_buf && mem_sz > 0) {
        loaded_buf.assign(mem_buf, mem_buf + mem_sz);
    }

    /* Apply queued soft patch if set before load (GRAFX-056) */
    if (!pending_patch.empty()) {
        std::vector<uint8_t> patch_bytes;
        if (read_file_bytes(pending_patch.c_str(), patch_bytes, 32u * 1024u * 1024u)) {
            if (loaded_buf.empty() && !effective_path.empty()) {
                read_file_bytes(effective_path.c_str(), loaded_buf, 32u * 1024u * 1024u);
            }
            if (!loaded_buf.empty()) {
                std::vector<uint8_t> patched;
                if (storm::apply_soft_patch(loaded_buf.data(), loaded_buf.size(),
                                            patch_bytes.data(), patch_bytes.size(), patched)) {
                    loaded_buf = std::move(patched);
                    effective_path.clear(); /* Boot patched buffer directly */
                }
            }
        }
        ctx->pending_patch_path.clear();
    }

    int platform = detect_platform(effective_name.c_str(), ctx->cfg.preferred_platform_hint);
    int eng_id = resolve_engine_id(platform, ctx->cfg);
    CORE_LOG("load_internal: name='%s' path='%s' hint=%d detected_platform=%d eng_id=%d bios_dir='%s'",
             effective_name.c_str(), effective_path.c_str(),
             ctx->cfg.preferred_platform_hint, platform, eng_id, ctx->cfg.bios_dir);

    /* Inspect BIOS readiness before booting */
    storm::PlatformBiosCheck bios_chk = storm::inspect_platform_bios(platform, ctx->cfg.bios_dir);
    if (bios_chk.launch_blocked) {
        CORE_LOG("load_internal: BIOS launch blocked: %s", bios_chk.summary_message.c_str());
        ctx->last_error = bios_chk.summary_message;
        return STORM_ERR_BIOS_MISSING;
    }

    auto try_boot_engine = [&](int target_eng_id, char* err_buf, size_t err_cap) -> int {
        CORE_LOG("try_boot_engine: target_eng_id=%d platform=%d path='%s'",
                 target_eng_id, platform, effective_path.c_str());
        ctx->active_mod = load_engine_module(target_eng_id);
        if (!ctx->active_mod.vtable) {
            CORE_LOG("try_boot_engine: load_engine_module failed for eng_id=%d", target_eng_id);
            return STORM_ERR_LOAD_FAILED;
        }
        StormEngineCallbacks cb{on_engine_video, on_engine_audio};
        ctx->engine_inst = ctx->active_mod.vtable->create(&cb, ctx);
        if (!ctx->engine_inst) {
            CORE_LOG("try_boot_engine: vtable->create failed for eng_id=%d", target_eng_id);
            unload_engine_module(ctx->active_mod);
            return STORM_ERR_LOAD_FAILED;
        }
        ctx->active_mod.vtable->configure(ctx->engine_inst, &ctx->cfg, platform);
        const char* path_arg = !effective_path.empty() ? effective_path.c_str()
                                                       : (!effective_name.empty() ? effective_name.c_str() : nullptr);
        int rc = ctx->active_mod.vtable->load_media(
            ctx->engine_inst, platform,
            path_arg,
            loaded_buf.empty() ? nullptr : loaded_buf.data(), loaded_buf.size(),
            ctx->cfg.bios_dir, err_buf, static_cast<int>(err_cap));
        CORE_LOG("try_boot_engine: eng_id=%d load_media rc=%d err='%s'",
                 target_eng_id, rc, err_buf ? err_buf : "");
        if (rc != STORM_OK) {
            ctx->active_mod.vtable->destroy(ctx->engine_inst);
            ctx->engine_inst = nullptr;
            unload_engine_module(ctx->active_mod);
        }
        return rc;
    };

    char err_buf[512] = {};
    int rc = try_boot_engine(eng_id, err_buf, sizeof(err_buf));
    if (rc != STORM_OK && rc != STORM_ERR_BIOS_MISSING) {
        int fallback_eng = -1;
        if (eng_id == STORM_CORE_BEETLE_PCE) fallback_eng = STORM_CORE_GEARGRAFX;
        else if (eng_id == STORM_CORE_GEARGRAFX) fallback_eng = STORM_CORE_BEETLE_PCE;
        if (fallback_eng >= 0) {
            /* GRAFX-017: Log backend fallback explicitly so BRAM/state transitions are traceable */
            CORE_LOG("load_internal: PCE backend %d failed (rc=%d), falling back to backend %d",
                     eng_id, rc, fallback_eng);
            char fb_err[512] = {};
            int fb_rc = try_boot_engine(fallback_eng, fb_err, sizeof(fb_err));
            if (fb_rc == STORM_OK) {
                rc = STORM_OK;
            }
        }
    }

    if (rc != STORM_OK) {
        ctx->last_error = err_buf[0] ? err_buf : "Failed to load NEC media.";
        return rc;
    }

    ctx->loaded_rom_path = effective_path;
    ctx->loaded_rom_name = effective_name;
    if (!loaded_buf.empty() && loaded_buf.size() <= 32u * 1024u * 1024u) {
        ctx->loaded_rom_bytes = loaded_buf;
    } else {
        ctx->loaded_rom_bytes.clear();
    }

    std::memset(&ctx->rom_info, 0, sizeof(ctx->rom_info));
    ctx->rom_info.platform = platform;
    ctx->rom_info.hw_flags = platform_hw_flags(platform);
    std::string fname = fs::u8path(effective_name).stem().u8string();
    std::snprintf(ctx->rom_info.title, sizeof(ctx->rom_info.title), "%s", fname.empty() ? "NEC Software" : fname.c_str());
    std::snprintf(ctx->rom_info.active_core, sizeof(ctx->rom_info.active_core), "STORM CORE");
    if (!loaded_buf.empty()) {
        ctx->rom_info.rom_size = loaded_buf.size();
        ctx->rom_info.crc32 = storm::calc_crc32(loaded_buf.data(), loaded_buf.size());
        std::string md5 = storm::compute_md5_hex(loaded_buf.data(), loaded_buf.size());
        std::snprintf(ctx->rom_info.md5, sizeof(ctx->rom_info.md5), "%s", md5.c_str());
    } else if (!effective_path.empty()) {
        std::error_code ec;
        auto fsz = fs::file_size(fs::u8path(effective_path), ec);
        if (!ec) ctx->rom_info.rom_size = fsz;
    }

    /* Compute RetroAchievements hash (supports HuCards, .cue/.bin/.iso, and .chd via custom cdreader) */
    char rah[33] = {};
    if (!loaded_buf.empty() && rc_hash_generate_from_buffer(rah, map_ra_console_id(platform), loaded_buf.data(), loaded_buf.size())) {
        ctx->ra_hash = rah;
    } else if (!effective_path.empty() && rc_hash_generate_from_file(rah, map_ra_console_id(platform), effective_path.c_str())) {
        ctx->ra_hash = rah;
    } else {
        ctx->ra_hash.clear();
    }

    ctx->loaded = true;
    ctx->sram_dirty = false;
    ctx->ff_step_accum = 0.0f;
    {
        const int active_eng = ctx->active_mod.vtable ? ctx->active_mod.vtable->engine_id : eng_id;
        if (active_eng == STORM_CORE_NP2KAI) ctx->fps.store(56.4f, std::memory_order_relaxed);
        else if (active_eng == STORM_CORE_QUASI88) ctx->fps.store(55.4f, std::memory_order_relaxed);
        else if (active_eng == STORM_CORE_BEETLE_PCE || active_eng == STORM_CORE_GEARGRAFX) ctx->fps.store(59.826f, std::memory_order_relaxed);
        else ctx->fps.store(60.0f, std::memory_order_relaxed);
    }
    ctx->rewind.reset();
    ctx->audio_dsp.reset();
    ctx->audio_dsp.set_ff_multiplier(ctx->ff_mult);
    ctx->audio_dsp.set_ff_mute(ctx->ff_mute);
    ctx->video_pp.reset();

    if (ctx->active_mod.vtable->set_analog) {
        ctx->active_mod.vtable->set_analog(ctx->engine_inst, ctx->analog_lx, ctx->analog_ly, ctx->analog_rx, ctx->analog_ry);
    }
    if (ctx->active_mod.vtable->set_mouse_enabled) {
        ctx->active_mod.vtable->set_mouse_enabled(ctx->engine_inst, ctx->mouse_enabled ? 1 : 0);
    }
    if (ctx->active_mod.vtable->set_overclock) {
        const int eff_oc = ctx->hardcore_mode ? 100 : ctx->cpu_overclock_pct;
        ctx->active_mod.vtable->set_overclock(ctx->engine_inst, eff_oc);
    }
    if (ctx->active_mod.vtable->set_turbo_speed) {
        for (int p = 0; p < kMaxPorts; ++p) {
            ctx->active_mod.vtable->set_turbo_speed(ctx->engine_inst, p, ctx->turbo_speed_i[p], ctx->turbo_speed_ii[p]);
        }
    }
    if (ctx->active_mod.vtable->set_keyboard_layout) {
        ctx->active_mod.vtable->set_keyboard_layout(ctx->engine_inst, ctx->pc98_keyboard_us);
    }
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_load_rom_file(StormGrafxContext* ctx, const char* rom_path) {
    if (!ctx || !rom_path || !rom_path[0]) return STORM_ERR_INVALID_ARG;
    return load_internal(ctx, rom_path, nullptr, 0, rom_path);
}

STORM_GRAFX_API int storm_grafx_load_rom_buffer(StormGrafxContext* ctx, const void* data, size_t size, const char* virtual_name) {
    if (!ctx || !data || size == 0) return STORM_ERR_INVALID_ARG;
    return load_internal(ctx, nullptr, static_cast<const uint8_t*>(data), size, virtual_name ? virtual_name : "rom.pce");
}

STORM_GRAFX_API void storm_grafx_unload_rom(StormGrafxContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (ctx->engine_inst && ctx->active_mod.vtable) {
        if (ctx->loaded) ctx->active_mod.vtable->unload_media(ctx->engine_inst);
        ctx->active_mod.vtable->destroy(ctx->engine_inst);
        ctx->engine_inst = nullptr;
    }
    unload_engine_module(ctx->active_mod);
    if (!ctx->temp_extracted_dir.empty()) {
        std::error_code ec;
        fs::remove_all(fs::u8path(ctx->temp_extracted_dir), ec);
        ctx->temp_extracted_dir.clear();
        ctx->temp_extracted_path.clear();
    } else if (!ctx->temp_extracted_path.empty()) {
        std::error_code ec;
        fs::remove(fs::u8path(ctx->temp_extracted_path), ec);
        ctx->temp_extracted_path.clear();
    }
    ctx->loaded = false;
    ctx->loaded_rom_path.clear();
    ctx->loaded_rom_name.clear();
    ctx->loaded_rom_bytes.clear();
    ctx->active_cheats.clear();
    ctx->sram_shadow.clear();
}

STORM_GRAFX_API int storm_grafx_inspect_rom_file(const char* rom_path, int platform_hint, StormGrafxRomInfo* out_info) {
    init_ra_cdreader_once();
    if (!rom_path || !out_info) return STORM_ERR_INVALID_ARG;
    std::memset(out_info, 0, sizeof(*out_info));
    int plat = detect_platform(rom_path, platform_hint);
    if (has_chd_magic(rom_path) && plat != STORM_PLATFORM_PCFX && plat != STORM_PLATFORM_PC9821) {
        plat = (platform_hint >= STORM_PLATFORM_TG16 && platform_hint <= STORM_PLATFORM_PC_ENGINE_CD)
                   ? platform_hint
                   : STORM_PLATFORM_TGCD;
    }
    out_info->platform = plat;
    out_info->hw_flags = platform_hw_flags(plat);
    std::string stem = fs::u8path(rom_path).stem().u8string();
    std::snprintf(out_info->title, sizeof(out_info->title), "%s", stem.c_str());
    std::error_code ec;
    auto fsz = fs::file_size(fs::u8path(rom_path), ec);
    if (!ec) out_info->rom_size = fsz;
    const std::string ext = to_lower_ext(rom_path);
    const bool small_or_meta = (!ec && fsz > 0 && fsz <= 16u * 1024u * 1024u) ||
                               (ext == ".cue" || ext == ".chd" || ext == ".ccd" || ext == ".toc" || ext == ".m3u");
    if (small_or_meta) {
        char rah[33] = {};
        if (rc_hash_generate_from_file(rah, map_ra_console_id(plat), rom_path)) {
            std::snprintf(out_info->md5, sizeof(out_info->md5), "%s", rah);
        }
        if (!ec && fsz > 0 && fsz <= 16u * 1024u * 1024u) {
            std::vector<uint8_t> buf;
            if (read_file_bytes(rom_path, buf) && !buf.empty()) {
                out_info->crc32 = storm::calc_crc32(buf.data(), buf.size());
                if (!out_info->md5[0]) {
                    std::string md5 = storm::compute_md5_hex(buf.data(), buf.size());
                    std::snprintf(out_info->md5, sizeof(out_info->md5), "%s", md5.c_str());
                }
            }
        }
    }
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, int platform_hint, StormGrafxRomInfo* out_info) {
    if (!data || size == 0 || !out_info) return STORM_ERR_INVALID_ARG;
    std::memset(out_info, 0, sizeof(*out_info));
    int plat = detect_platform(virtual_name ? virtual_name : "rom.pce", platform_hint);
    out_info->platform = plat;
    out_info->hw_flags = platform_hw_flags(plat);
    out_info->rom_size = size;
    out_info->crc32 = storm::calc_crc32(static_cast<const uint8_t*>(data), size);
    std::string md5 = storm::compute_md5_hex(static_cast<const uint8_t*>(data), size);
    std::snprintf(out_info->md5, sizeof(out_info->md5), "%s", md5.c_str());
    std::string stem = fs::u8path(virtual_name ? virtual_name : "NEC Software").stem().u8string();
    std::snprintf(out_info->title, sizeof(out_info->title), "%s", stem.c_str());
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_get_rom_info(const StormGrafxContext* ctx, StormGrafxRomInfo* out_info) {
    if (!ctx || !out_info) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    if (!ctx->loaded) return STORM_ERR_NOT_LOADED;
    *out_info = ctx->rom_info;
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_swap_media(StormGrafxContext* ctx, int slot, const char* path) {
    if (!ctx) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    return ctx->active_mod.vtable->swap_media(ctx->engine_inst, slot, path);
}

/* GRAFX-056: Real soft-patch loader (works both before load_rom and on an already-loaded ROM) */
STORM_GRAFX_API int storm_grafx_apply_patch_file(StormGrafxContext* ctx, const char* patch_path) {
    if (!ctx || !patch_path || !patch_path[0]) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);

    std::vector<uint8_t> patch_bytes;
    if (!read_file_bytes(patch_path, patch_bytes, 32u * 1024u * 1024u) || patch_bytes.empty()) {
        ctx->last_error = "Failed to read soft-patch file.";
        return STORM_ERR_LOAD_FAILED;
    }

    if (!ctx->loaded) {
        ctx->pending_patch_path = patch_path;
        return STORM_OK;
    }

    std::vector<uint8_t> src_rom = ctx->loaded_rom_bytes;
    if (src_rom.empty() && !ctx->loaded_rom_path.empty()) {
        read_file_bytes(ctx->loaded_rom_path.c_str(), src_rom, 32u * 1024u * 1024u);
    }
    if (src_rom.empty()) {
        ctx->last_error = "Loaded media is not soft-patchable in memory (disc image).";
        return STORM_ERR_LOAD_FAILED;
    }

    std::vector<uint8_t> patched;
    if (!storm::apply_soft_patch(src_rom.data(), src_rom.size(),
                                 patch_bytes.data(), patch_bytes.size(), patched) || patched.empty()) {
        ctx->last_error = "Soft patch (IPS/UPS/BPS) failed to apply.";
        return STORM_ERR_LOAD_FAILED;
    }

    std::string keep_name = ctx->loaded_rom_name.empty() ? "patched.pce" : ctx->loaded_rom_name;
    return load_internal(ctx, nullptr, patched.data(), patched.size(), keep_name.c_str());
}

STORM_GRAFX_API int storm_grafx_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                   const void* patch_data, size_t patch_size,
                                                   uint8_t** out_patched, size_t* out_size) {
    if (!rom_data || !patch_data || !out_patched || !out_size) return STORM_ERR_INVALID_ARG;
    std::vector<uint8_t> out;
    if (!storm::apply_soft_patch(static_cast<const uint8_t*>(rom_data), rom_size,
                                 static_cast<const uint8_t*>(patch_data), patch_size, out)) {
        return STORM_ERR_LOAD_FAILED;
    }
    auto* mem = static_cast<uint8_t*>(std::malloc(out.size()));
    if (!mem) return STORM_ERR_LOAD_FAILED;
    std::memcpy(mem, out.data(), out.size());
    *out_patched = mem;
    *out_size = out.size();
    return STORM_OK;
}

STORM_GRAFX_API void storm_grafx_free_buffer(void* ptr) {
    std::free(ptr);
}

STORM_GRAFX_API void storm_grafx_set_keys(StormGrafxContext* ctx, uint32_t mask) {
    storm_grafx_set_keys_port(ctx, 0, mask);
}

/* GRAFX-050: Full 5-player Multitap support (ports 0..4) + clean LAN/Internet 2P slot mapping */
STORM_GRAFX_API void storm_grafx_set_keys_port(StormGrafxContext* ctx, int port, uint32_t mask) {
    if (!ctx || port < 0 || port >= kMaxPorts) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->local_pad_masks[port] = mask;
    const storm::StormMpStatus np = ctx->netplay.get_status();
    if (np.active && np.connected && np.mode != STORM_NETPLAY_MODE_LOCAL) {
        const int local_slot = std::clamp(np.player_slot, 0, kMaxPorts - 1);
        if (port == 0 || port == local_slot) {
            const uint32_t local_mask = ctx->local_pad_masks[0] | ctx->local_pad_masks[local_slot];
            ctx->pad_masks[local_slot] = local_mask;
            if (ctx->loaded && ctx->active_mod.vtable && ctx->engine_inst) {
                ctx->active_mod.vtable->set_keys(ctx->engine_inst, local_slot, local_mask);
            }
        }
        return;
    }
    ctx->pad_masks[port] = mask;
    if (ctx->loaded && ctx->active_mod.vtable && ctx->engine_inst) {
        ctx->active_mod.vtable->set_keys(ctx->engine_inst, port, mask);
    }
}

/* GRAFX-061: 3-position Turbo switch (OFF / MED ~7.5Hz / HIGH ~15Hz) */
STORM_GRAFX_API void storm_grafx_set_turbo_speed(StormGrafxContext* ctx, int port, int speed_i, int speed_ii) {
    if (!ctx || port < 0 || port >= kMaxPorts) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->turbo_speed_i[port] = std::clamp<int>(speed_i, STORM_TURBO_OFF, STORM_TURBO_HIGH);
    ctx->turbo_speed_ii[port] = std::clamp<int>(speed_ii, STORM_TURBO_OFF, STORM_TURBO_HIGH);
    if (ctx->loaded && ctx->active_mod.vtable && ctx->active_mod.vtable->set_turbo_speed && ctx->engine_inst) {
        ctx->active_mod.vtable->set_turbo_speed(ctx->engine_inst, port, ctx->turbo_speed_i[port], ctx->turbo_speed_ii[port]);
    }
}

/* GRAFX-054: PC-98 JP/US keyboard layout switch */
STORM_GRAFX_API void storm_grafx_set_pc98_keyboard_layout(StormGrafxContext* ctx, int layout_us) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->pc98_keyboard_us = (layout_us != 0) ? 1 : 0;
    if (ctx->loaded && ctx->active_mod.vtable && ctx->active_mod.vtable->set_keyboard_layout && ctx->engine_inst) {
        ctx->active_mod.vtable->set_keyboard_layout(ctx->engine_inst, ctx->pc98_keyboard_us);
    }
}

STORM_GRAFX_API size_t storm_grafx_get_memory_size(const StormGrafxContext* ctx, int region) {
    if (!ctx) return 0;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return 0;
    if (ctx->active_mod.vtable->get_memory_size) {
        return ctx->active_mod.vtable->get_memory_size(ctx->engine_inst, region);
    }
    return 65536u;
}

STORM_GRAFX_API void storm_grafx_set_analog(StormGrafxContext* ctx, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->analog_lx = lx;
    ctx->analog_ly = ly;
    ctx->analog_rx = rx;
    ctx->analog_ry = ry;
    if (ctx->loaded && ctx->active_mod.vtable && ctx->active_mod.vtable->set_analog && ctx->engine_inst) {
        ctx->active_mod.vtable->set_analog(ctx->engine_inst, lx, ly, rx, ry);
    }
}

STORM_GRAFX_API void storm_grafx_set_mouse_enabled(StormGrafxContext* ctx, int enabled) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->mouse_enabled = (enabled != 0);
    if (ctx->loaded && ctx->active_mod.vtable && ctx->active_mod.vtable->set_mouse_enabled && ctx->engine_inst) {
        ctx->active_mod.vtable->set_mouse_enabled(ctx->engine_inst, ctx->mouse_enabled ? 1 : 0);
    }
}

STORM_GRAFX_API void storm_grafx_send_key(StormGrafxContext* ctx, int nec_scancode, int pressed) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return;
    ctx->active_mod.vtable->send_key(ctx->engine_inst, nec_scancode, pressed);
}

STORM_GRAFX_API void storm_grafx_send_mouse(StormGrafxContext* ctx, int dx, int dy, uint32_t buttons_mask) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return;
    ctx->active_mod.vtable->send_mouse(ctx->engine_inst, dx, dy, buttons_mask);
}

static void apply_core_ram_cheats(StormGrafxContext* ctx) {
    if (!ctx || ctx->hardcore_mode || ctx->active_cheats.empty()) return;
    if (!ctx->active_mod.vtable || !ctx->engine_inst) return;
    for (const auto& ch : ctx->active_cheats) {
        if (ch.has_cmp) {
            uint8_t cur = 0;
            if (ctx->active_mod.vtable->read_memory(ctx->engine_inst, STORM_MEM_WRAM, ch.addr, &cur, 1) == 1) {
                if (cur != ch.cmp) continue;
            }
        }
        const uint8_t b = static_cast<uint8_t>(ch.val & 0xFFu);
        ctx->active_mod.vtable->write_memory(ctx->engine_inst, STORM_MEM_WRAM, ch.addr, &b, 1);
    }
}

STORM_GRAFX_API int storm_grafx_run_frame(StormGrafxContext* ctx) {
    if (!ctx) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;

    ++ctx->frame_counter;

    /* GRAFX-047: Live Netplay input exchange inside run_frame (32-bit frame counter) */
    {
        const storm::StormMpStatus np = ctx->netplay.get_status();
        if (np.active && np.connected) {
            const int local_slot = std::clamp(np.player_slot, 0, kMaxPorts - 1);
            const uint32_t local_mask = (np.mode == STORM_NETPLAY_MODE_LOCAL)
                ? ctx->local_pad_masks[local_slot]
                : (ctx->local_pad_masks[0] | ctx->local_pad_masks[local_slot]);
            ctx->pad_masks[local_slot] = local_mask;
            ctx->active_mod.vtable->set_keys(ctx->engine_inst, local_slot, local_mask);
            ctx->netplay.send_input_state(ctx->frame_counter, static_cast<uint8_t>(local_slot), local_mask);
            uint32_t rf = 0;
            uint8_t rslot = 0;
            uint32_t rmask = 0;
            int drained = 0;
            while (drained < 32 && ctx->netplay.poll_remote_input(rf, rslot, rmask)) {
                ++drained;
                if (rslot < static_cast<uint8_t>(kMaxPorts)) {
                    int target_port = static_cast<int>(rslot);
                    if (np.mode == STORM_NETPLAY_MODE_LOCAL && target_port == local_slot) {
                        target_port = (local_slot + 1) % kMaxPorts;
                    }
                    if (target_port != local_slot) {
                        ctx->pad_masks[target_port] = rmask;
                        ctx->active_mod.vtable->set_keys(ctx->engine_inst, target_port, rmask);
                    }
                }
            }
        }
    }

    int steps = 1;
    if (ctx->ff_mult > 1.01f) {
        ctx->ff_step_accum += ctx->ff_mult;
        steps = std::clamp(static_cast<int>(ctx->ff_step_accum), 1, 16);
        ctx->ff_step_accum -= static_cast<float>(steps);
    } else {
        ctx->ff_step_accum = 0.0f;
    }
    const bool skip_video = (ctx->frame_skip > 0) && ((++ctx->frame_skip_counter % (ctx->frame_skip + 1)) != 0);

    int rc = STORM_OK;
    for (int s = 0; s < steps; ++s) {
        /* Apply core-level RAM cheats before each emulated frame (GRAFX-051) */
        apply_core_ram_cheats(ctx);
        /* Only present the final frame when fast-forwarding and not frameskipped */
        ctx->suppress_video_this_frame = skip_video || (s + 1 < steps);
        rc = ctx->active_mod.vtable->run_frame(ctx->engine_inst);
        if (rc != STORM_OK) break;
    }
    ctx->suppress_video_this_frame = false;

    const bool fast_in_memory_rewind = supports_auto_rewind_platform(ctx->rom_info.platform);

    /* Run-Ahead input latency reduction (only at 1x speed outside Hardcore and outside skip_video) */
    const int ra_frames = (!ctx->hardcore_mode && fast_in_memory_rewind && steps == 1 && !skip_video)
        ? std::clamp(ctx->cfg.run_ahead_frames, 0, 2)
        : 0;
    if (rc == STORM_OK && ra_frames > 0) {
        const size_t ssz = ctx->active_mod.vtable->serialize_size(ctx->engine_inst);
        if (ssz > 0 && ssz <= 6u * 1024u * 1024u) {
            ctx->run_ahead_state_buf.resize(ssz);
            size_t got = 0;
            if (ctx->active_mod.vtable->serialize(ctx->engine_inst, ctx->run_ahead_state_buf.data(), ssz, &got) == STORM_OK && got > 0) {
                ctx->suppress_audio_this_frame = true;
                for (int r = 0; r < ra_frames; ++r) {
                    ctx->suppress_video_this_frame = (r + 1 < ra_frames);
                    ctx->active_mod.vtable->run_frame(ctx->engine_inst);
                }
                ctx->suppress_video_this_frame = false;
                ctx->suppress_audio_this_frame = false;
                ctx->active_mod.vtable->unserialize(ctx->engine_inst, ctx->run_ahead_state_buf.data(), got);
            }
        }
    }

    /* GRAFX-027: Rewind state size limit raised to 12 MB (supports PC-FX / PC-98 / PC-6001) */
    if (rc == STORM_OK && !skip_video && fast_in_memory_rewind && ctx->rewind.should_capture_frame()) {
        size_t ssz = ctx->active_mod.vtable->serialize_size(ctx->engine_inst);
        if (ssz > 0 && ssz <= 12u * 1024u * 1024u) {
            ctx->state_scratch.resize(ssz);
            size_t got = 0;
            if (ctx->active_mod.vtable->serialize(ctx->engine_inst, ctx->state_scratch.data(), ssz, &got) == STORM_OK && got > 0) {
                ctx->rewind.push_state(ctx->state_scratch.data(), got);
            }
        }
    }

    if (ctx->ra_state) {
        storm::ra_do_frame(ctx->ra_state, ctx);
    }

    if (!ctx->sram_dirty && ((ctx->frame_counter % 30u) == 0u)) {
        const uint8_t* sram_p = nullptr;
        size_t sram_sz = 0;
        if (ctx->active_mod.vtable->get_sram(ctx->engine_inst, &sram_p, &sram_sz) == STORM_OK && sram_p && sram_sz > 0) {
            if (ctx->sram_shadow.size() != sram_sz || std::memcmp(ctx->sram_shadow.data(), sram_p, sram_sz) != 0) {
                ctx->sram_shadow.assign(sram_p, sram_p + sram_sz);
                ctx->sram_dirty = true;
            }
        }
    }
    return rc;
}

STORM_GRAFX_API void storm_grafx_set_fast_forward(StormGrafxContext* ctx, float mult) {
    if (!ctx) return;
    if (!std::isfinite(mult)) mult = 1.0f;
    if (mult <= 0.0f) mult = 16.0f;
    if (ctx->hardcore_mode && mult < 1.0f) mult = 1.0f;
    ctx->ff_mult = std::clamp(mult, 0.25f, 16.0f);
    if (ctx->ff_mult <= 1.01f) ctx->ff_step_accum = 0.0f;
    ctx->audio_dsp.set_ff_multiplier(ctx->ff_mult);
}

STORM_GRAFX_API void storm_grafx_set_fast_forward_mute(StormGrafxContext* ctx, int mute) {
    if (!ctx) return;
    ctx->ff_mute = (mute != 0);
    ctx->audio_dsp.set_ff_mute(ctx->ff_mute);
}

STORM_GRAFX_API void storm_grafx_set_rewind_active(StormGrafxContext* ctx, int active) {
    if (!ctx) return;
    ctx->audio_dsp.set_rewind_active(active != 0);
}

STORM_GRAFX_API int storm_grafx_get_compiler_stats(const StormGrafxContext* ctx, StormCompilerStats* out_stats) {
    if (!ctx || !out_stats) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    std::memset(out_stats, 0, sizeof(*out_stats));
    if (ctx->loaded && ctx->active_mod.vtable && ctx->engine_inst) {
        ctx->active_mod.vtable->get_compiler_stats(ctx->engine_inst, out_stats);
        return STORM_OK;
    }
    out_stats->active_mode = ctx->cfg.enable_storm_compiler
        ? storm::resolve_compiler_mode(ctx->cfg.storm_compiler_mode, ctx->rom_info.platform)
        : STORM_COMPILER_COMPATIBILITY;
    std::snprintf(out_stats->backend_name, sizeof(out_stats->backend_name), "STORM COMPILER");
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_get_video_info(const StormGrafxContext* ctx, int* out_w, int* out_h, float* out_fps) {
    if (!ctx) return STORM_ERR_INVALID_ARG;
    if (out_w) *out_w = ctx->raw_w.load(std::memory_order_relaxed);
    if (out_h) *out_h = ctx->raw_h.load(std::memory_order_relaxed);
    if (out_fps) *out_fps = ctx->fps.load(std::memory_order_relaxed);
    return STORM_OK;
}

STORM_GRAFX_API float storm_grafx_get_target_fps(const StormGrafxContext* ctx) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable) return 60.0f;
    const float cur_fps = ctx->fps.load(std::memory_order_relaxed);
    const int eng_id = ctx->active_mod.vtable->engine_id;
    if (eng_id == STORM_CORE_NP2KAI) {
        return 56.4f;
    }
    if (eng_id == STORM_CORE_QUASI88) {
        return (cur_fps > 40.0f && cur_fps < 75.0f) ? cur_fps : 55.4f;
    }
    if (eng_id == STORM_CORE_BEETLE_PCE || eng_id == STORM_CORE_GEARGRAFX) {
        return (cur_fps > 40.0f && cur_fps < 75.0f) ? cur_fps : 59.826f;
    }
    return (cur_fps > 40.0f && cur_fps < 75.0f) ? cur_fps : 60.0f;
}

STORM_GRAFX_API int storm_grafx_copy_frame(StormGrafxContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (ctx->raw_frame_rgba.empty()) return STORM_ERR_NOT_LOADED;
    const int w = ctx->raw_w.load(std::memory_order_relaxed);
    const int h = ctx->raw_h.load(std::memory_order_relaxed);
    ctx->video_pp.process_frame(ctx->raw_frame_rgba.data(), w, h,
                                ctx->cfg.color_correction_mode, ctx->cfg.lcd_ghosting,
                                ctx->cfg.video_filter, ctx->rom_info.platform,
                                dst, dst_stride_px, pixel_format);
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_get_raw_frame_rgba(const StormGrafxContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr) return STORM_ERR_NOT_LOADED;
    auto* mut = const_cast<StormGrafxContext*>(ctx);
    std::vector<uint32_t>* acquired = nullptr;
    mut->b2_triple_buf.try_acquire_read(&acquired);
    const auto& frame = acquired ? *acquired : mut->b2_triple_buf.current_read();
    const int w = ctx->raw_w.load(std::memory_order_relaxed);
    const int h = ctx->raw_h.load(std::memory_order_relaxed);
    if (!frame.empty() && frame.size() >= static_cast<size_t>(w) * static_cast<size_t>(h)) {
        *out_ptr = frame.data();
    } else if (!ctx->raw_frame_rgba.empty()) {
        *out_ptr = ctx->raw_frame_rgba.data();
    } else {
        return STORM_ERR_NOT_LOADED;
    }
    if (out_w) *out_w = w;
    if (out_h) *out_h = h;
    return STORM_OK;
}

/* Lock-free SPSC audio consumer API (GRAFX-020): zero mutexes on audio RT thread */
STORM_GRAFX_API int storm_grafx_read_audio(StormGrafxContext* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    return ctx->audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_GRAFX_API int storm_grafx_get_audio_queued_frames(const StormGrafxContext* ctx) {
    if (!ctx) return 0;
    return ctx->audio_dsp.queued_frames();
}

STORM_GRAFX_API void storm_grafx_set_audio_buffer_level(StormGrafxContext* ctx, float fill_ratio) {
    if (!ctx) return;
    ctx->audio_dsp.set_buffer_fill_ratio(fill_ratio);
}

STORM_GRAFX_API void storm_grafx_set_audio_stereo_panorama(StormGrafxContext* ctx, int level_0_to_12) {
    if (!ctx) return;
    ctx->audio_dsp.set_stereo_panorama(level_0_to_12);
}

STORM_GRAFX_API int storm_grafx_save_state_file(StormGrafxContext* ctx, const char* path) {
    if (!ctx || !path) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    size_t sz = ctx->active_mod.vtable->serialize_size(ctx->engine_inst);
    if (sz == 0) return STORM_ERR_LOAD_FAILED;
    std::vector<uint8_t> buf(sz);
    size_t got = 0;
    int rc = ctx->active_mod.vtable->serialize(ctx->engine_inst, buf.data(), sz, &got);
    if (rc != STORM_OK || got == 0) return STORM_ERR_LOAD_FAILED;
    return write_file_bytes(path, buf.data(), got) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

STORM_GRAFX_API int storm_grafx_load_state_file(StormGrafxContext* ctx, const char* path) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx || !path) return STORM_ERR_NOT_LOADED;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return STORM_ERR_LOAD_FAILED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    return ctx->active_mod.vtable->unserialize(ctx->engine_inst, buf.data(), buf.size());
}

STORM_GRAFX_API int storm_grafx_save_state_buffer(StormGrafxContext* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    return ctx->active_mod.vtable->serialize(ctx->engine_inst, dst, capacity, out_size);
}

STORM_GRAFX_API int storm_grafx_load_state_buffer(StormGrafxContext* ctx, const void* src, size_t size) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    return ctx->active_mod.vtable->unserialize(ctx->engine_inst, src, size);
}

STORM_GRAFX_API int storm_grafx_save_sram_file(StormGrafxContext* ctx, const char* path) {
    if (!ctx || !path) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    const uint8_t* ptr = nullptr;
    size_t sz = 0;
    if (ctx->active_mod.vtable->get_sram(ctx->engine_inst, &ptr, &sz) != STORM_OK || !ptr || sz == 0) {
        return STORM_ERR_NOT_LOADED;
    }
    if (write_file_bytes(path, ptr, sz)) {
        ctx->sram_dirty = false;
        return STORM_OK;
    }
    return STORM_ERR_LOAD_FAILED;
}

STORM_GRAFX_API int storm_grafx_load_sram_file(StormGrafxContext* ctx, const char* path) {
    if (!ctx || !path) return STORM_ERR_NOT_LOADED;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return STORM_ERR_LOAD_FAILED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    /* GRAFX-017: Validate PCE BRAM header signature if migrating across PCE cores */
    const int p = ctx->rom_info.platform;
    if ((p == STORM_PLATFORM_TG16 || p == STORM_PLATFORM_TGCD || p == STORM_PLATFORM_SGX ||
         p == STORM_PLATFORM_TURBOEXPRESS || p == STORM_PLATFORM_PC_ENGINE || p == STORM_PLATFORM_PC_ENGINE_CD) &&
        buf.size() >= 2048u && std::memcmp(buf.data(), "HUBM", 4) != 0) {
        CORE_LOG("load_sram_file: PCE BRAM missing HUBM header (%zu bytes); loading as-is", buf.size());
    }
    int rc = ctx->active_mod.vtable->set_sram(ctx->engine_inst, buf.data(), buf.size());
    if (rc == STORM_OK) ctx->sram_dirty = false;
    return rc;
}

STORM_GRAFX_API int storm_grafx_is_sram_dirty(const StormGrafxContext* ctx) {
    if (!ctx) return 0;
    if (ctx->sram_dirty) return 1;
    auto* mut_ctx = const_cast<StormGrafxContext*>(ctx);
    std::lock_guard<std::recursive_mutex> lk(mut_ctx->mutex);
    if (!mut_ctx->loaded || !mut_ctx->active_mod.vtable || !mut_ctx->engine_inst) return 0;
    const uint8_t* sram_p = nullptr;
    size_t sram_sz = 0;
    if (mut_ctx->active_mod.vtable->get_sram(mut_ctx->engine_inst, &sram_p, &sram_sz) == STORM_OK && sram_p && sram_sz > 0) {
        if (mut_ctx->sram_shadow.size() != sram_sz || std::memcmp(mut_ctx->sram_shadow.data(), sram_p, sram_sz) != 0) {
            mut_ctx->sram_shadow.assign(sram_p, sram_p + sram_sz);
            mut_ctx->sram_dirty = true;
            return 1;
        }
    }
    return 0;
}

STORM_GRAFX_API int storm_grafx_rewind_step(StormGrafxContext* ctx) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    ctx->audio_dsp.clear_ring();
    std::vector<uint8_t> state;
    if (!ctx->rewind.pop_state(state)) return STORM_ERR_NOT_LOADED;
    return ctx->active_mod.vtable->unserialize(ctx->engine_inst, state.data(), state.size());
}

STORM_GRAFX_API int storm_grafx_rewind_available_frames(const StormGrafxContext* ctx) {
    if (!ctx) return 0;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    return ctx->rewind.available_frames();
}

STORM_GRAFX_API void storm_grafx_cheats_clear(StormGrafxContext* ctx) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->active_cheats.clear();
    if (ctx->loaded && ctx->active_mod.vtable && ctx->engine_inst) {
        ctx->active_mod.vtable->clear_cheats(ctx->engine_inst);
    }
}

/* GRAFX-051: Universal core-level RAM cheat support across ALL 6 engines + engine hook */
STORM_GRAFX_API int storm_grafx_cheat_add(StormGrafxContext* ctx, const char* /*name*/, const char* code, int enabled) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx || !code || !enabled) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    auto lines = storm::parse_and_normalize_cheat_lines(code, ctx->rom_info.platform);
    int added = 0;
    for (const auto& l : lines) {
        if (ctx->active_mod.vtable->add_cheat(ctx->engine_inst, l.addr, l.val, l.code.c_str()) == STORM_OK) {
            ++added;
        }
        ctx->active_cheats.push_back(l);
        if (added == 0) ++added;
    }
    if (added > 0) {
        apply_core_ram_cheats(ctx);
        return STORM_OK;
    }
    return STORM_ERR_INVALID_ARG;
}

/* GRAFX-038: Thread-safe memory read under ctx->mutex */
STORM_GRAFX_API size_t storm_grafx_read_memory(const StormGrafxContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !dst || len == 0) return 0;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return 0;
    return ctx->active_mod.vtable->read_memory(ctx->engine_inst, region, addr, dst, len);
}

STORM_GRAFX_API int storm_grafx_write_memory(StormGrafxContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    return ctx->active_mod.vtable->write_memory(ctx->engine_inst, region, addr, src, len);
}

STORM_GRAFX_API int storm_grafx_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33) {
    init_ra_cdreader_once();
    if (!rom_path || !out_hash_33) return STORM_ERR_INVALID_ARG;
    return rc_hash_generate_from_file(out_hash_33, map_ra_console_id(platform), rom_path) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

STORM_GRAFX_API int storm_grafx_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33) {
    if (!data || size == 0 || !out_hash_33) return STORM_ERR_INVALID_ARG;
    return rc_hash_generate_from_buffer(out_hash_33, map_ra_console_id(platform),
                                        static_cast<const uint8_t*>(data), size) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

STORM_GRAFX_API int storm_grafx_get_loaded_ra_hash(const StormGrafxContext* ctx, char* out_hash_33) {
    if (!ctx || !out_hash_33) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    if (ctx->ra_hash.empty()) return STORM_ERR_NOT_LOADED;
    std::snprintf(out_hash_33, 33, "%s", ctx->ra_hash.c_str());
    return STORM_OK;
}

STORM_GRAFX_API void storm_grafx_set_upscale(StormGrafxContext* ctx, int scale_1_to_4, int upscale_mode) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->upscale_scale = std::clamp(scale_1_to_4, 1, 4);
    ctx->upscale_mode = upscale_mode;
}

STORM_GRAFX_API int storm_grafx_get_upscaled_size(const StormGrafxContext* ctx, int* out_w, int* out_h) {
    if (!ctx) return STORM_ERR_INVALID_ARG;
    const int s = effective_upscale_factor(ctx->upscale_scale, ctx->upscale_mode);
    if (out_w) *out_w = ctx->raw_w.load(std::memory_order_relaxed) * s;
    if (out_h) *out_h = ctx->raw_h.load(std::memory_order_relaxed) * s;
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_copy_upscaled_frame(StormGrafxContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h) {
    if (!ctx || !dst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (ctx->raw_frame_rgba.empty()) return STORM_ERR_NOT_LOADED;
    const int rw = ctx->raw_w.load(std::memory_order_relaxed);
    const int rh = ctx->raw_h.load(std::memory_order_relaxed);
    const int eff_s = effective_upscale_factor(ctx->upscale_scale, ctx->upscale_mode);
    if (eff_s <= 1) {
        if (out_w) *out_w = rw;
        if (out_h) *out_h = rh;
        return storm_grafx_copy_frame(ctx, dst, dst_stride_px, pixel_format);
    }
    int uw = 0, uh = 0;
    storm::upscale_rgba_frame(ctx->raw_frame_rgba.data(), rw, rh,
                              ctx->upscale_scale, ctx->upscale_mode,
                              ctx->upscaled_buf, uw, uh);
    if (out_w) *out_w = uw;
    if (out_h) *out_h = uh;
    ctx->video_pp.process_frame(ctx->upscaled_buf.data(), uw, uh,
                                ctx->cfg.color_correction_mode, 0,
                                ctx->cfg.video_filter, ctx->rom_info.platform,
                                dst, dst_stride_px, pixel_format);
    return STORM_OK;
}

/* GRAFX-024: Wire cpu_overclock_pct (50..400, locked to 100 in Hardcore) */
STORM_GRAFX_API void storm_grafx_set_performance(StormGrafxContext* ctx, int cpu_overclock_pct, int frame_skip) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->frame_skip = std::clamp(frame_skip, 0, 8);
    ctx->cpu_overclock_pct = (cpu_overclock_pct > 0) ? std::clamp(cpu_overclock_pct, 50, 400) : 100;
    if (ctx->loaded && ctx->active_mod.vtable && ctx->active_mod.vtable->set_overclock && ctx->engine_inst) {
        const int eff_oc = ctx->hardcore_mode ? 100 : ctx->cpu_overclock_pct;
        ctx->active_mod.vtable->set_overclock(ctx->engine_inst, eff_oc);
    }
}

STORM_GRAFX_API void storm_grafx_set_optimization_profile(StormGrafxContext* ctx, int profile) {
    if (!ctx) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (profile == STORM_OPT_LITE) ctx->cfg.storm_compiler_mode = STORM_COMPILER_BALANCED;
    else if (profile == STORM_OPT_BALANCED) ctx->cfg.storm_compiler_mode = STORM_COMPILER_AUTO;
    else if (profile == STORM_OPT_PERFORMANCE || profile == STORM_OPT_HIGH_ACCURACY) ctx->cfg.storm_compiler_mode = STORM_COMPILER_ULTRA;
}

STORM_GRAFX_API int storm_grafx_resolve_compiler_mode(int requested_mode, int platform) {
    return storm::resolve_compiler_mode(requested_mode, platform);
}

static size_t resolve_search_region_size(const StormGrafxContext* ctx, int region) {
    size_t sz = storm_grafx_get_memory_size(ctx, region);
    if (sz == 0) sz = 65536u;
    return std::min<size_t>(sz, 16u * 1024u * 1024u);
}

/* GRAFX-051: Full-RAM memory search (removes 64 KB cap for 2 MB PC-FX / PC-98 / Arcade Card RAM) */
STORM_GRAFX_API int storm_grafx_mem_search_reset(StormGrafxContext* ctx, int region, int value_size_bytes) {
    if (!ctx) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded) return STORM_ERR_NOT_LOADED;
    const size_t cap = resolve_search_region_size(ctx, region);
    std::vector<uint8_t> mem(cap, 0);
    size_t got = storm_grafx_read_memory(ctx, region, 0, mem.data(), mem.size());
    ctx->mem_search.reset(region, value_size_bytes, mem.data(), got);
    return ctx->mem_search.count();
}

STORM_GRAFX_API int storm_grafx_mem_search_filter(StormGrafxContext* ctx, int cmp_op, uint32_t target_value) {
    if (!ctx) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (!ctx->loaded) return STORM_ERR_NOT_LOADED;
    const size_t cap = resolve_search_region_size(ctx, ctx->mem_search.region());
    std::vector<uint8_t> mem(cap, 0);
    size_t got = storm_grafx_read_memory(ctx, ctx->mem_search.region(), 0, mem.data(), mem.size());
    return ctx->mem_search.filter(cmp_op, target_value, mem.data(), got);
}

/* GRAFX-038: Thread-safe mem_search_get_results under ctx->mutex */
STORM_GRAFX_API int storm_grafx_mem_search_get_results(const StormGrafxContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx) return 0;
    std::lock_guard<std::recursive_mutex> lk(const_cast<StormGrafxContext*>(ctx)->mutex);
    if (!ctx->loaded) return 0;
    const size_t cap = resolve_search_region_size(ctx, ctx->mem_search.region());
    std::vector<uint8_t> mem(cap, 0);
    size_t got = storm_grafx_read_memory(ctx, ctx->mem_search.region(), 0, mem.data(), mem.size());
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, mem.data(), got);
}

STORM_GRAFX_API int storm_grafx_set_hardcore_mode(StormGrafxContext* ctx, int enabled) {
    if (!ctx) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->hardcore_mode = enabled ? 1 : 0;
    if (ctx->hardcore_mode) {
        ctx->rewind.reset();
        storm_grafx_cheats_clear(ctx);
        if (ctx->loaded && ctx->active_mod.vtable && ctx->active_mod.vtable->set_overclock && ctx->engine_inst) {
            ctx->active_mod.vtable->set_overclock(ctx->engine_inst, 100);
        }
    } else if (ctx->loaded && ctx->active_mod.vtable && ctx->active_mod.vtable->set_overclock && ctx->engine_inst) {
        ctx->active_mod.vtable->set_overclock(ctx->engine_inst, ctx->cpu_overclock_pct);
    }
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_get_hardcore_mode(const StormGrafxContext* ctx) {
    return ctx ? ctx->hardcore_mode : 0;
}


/* ==================== Step B2 Netplay & SIMD C API ==================== */

STORM_GRAFX_API int storm_grafx_netplay_start_local(StormGrafxContext* ctx, const char* game_title) {
    if (!ctx) return -1;
    return ctx->netplay.start_local_loopback("STORM GRAFX", game_title ? game_title : "") ? 0 : -1;
}

STORM_GRAFX_API int storm_grafx_netplay_start_lan_host(StormGrafxContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54325 : tcp_port;
    return ctx->netplay.start_lan_host("STORM GRAFX", game_title ? game_title : "", room_name ? room_name : "", port) ? 0 : -1;
}

STORM_GRAFX_API int storm_grafx_netplay_start_lan_client(StormGrafxContext* ctx, const char* host_ip, uint16_t tcp_port) {
    if (!ctx) return -1;
    const uint16_t port = (tcp_port == 0) ? 54325 : tcp_port;
    return ctx->netplay.start_lan_client(host_ip ? host_ip : "127.0.0.1", port) ? 0 : -1;
}

STORM_GRAFX_API int storm_grafx_netplay_start_internet(StormGrafxContext* ctx, int mode, const char* room_code, int player_slot,
                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data) {
    if (!ctx) return -1;
    storm::StormNetplayTransport::RelaySendFn fn = nullptr;
    if (relay_cb) {
        fn = [relay_cb, user_data](const std::string& code, const storm::StormMpPacket& pkt) -> bool {
            const uint8_t* ptr = pkt.payload.empty() ? nullptr : pkt.payload.data();
            const uint16_t len = static_cast<uint16_t>(std::min<size_t>(pkt.payload.size(), 60000u));
            return relay_cb(code.c_str(), pkt.frame, pkt.channel, pkt.player_slot, pkt.flags, ptr, len, user_data) != 0;
        };
    }
    return ctx->netplay.start_internet_room(mode, room_code ? room_code : "", player_slot,
                                            "STORM GRAFX", game_title ? game_title : "", std::move(fn)) ? 0 : -1;
}

STORM_GRAFX_API int storm_grafx_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms) {
    if (!out_rooms || max_rooms <= 0) return 0;
    auto rooms = storm::StormNetplayTransport::discover_lan_rooms(timeout_ms);
    const int n = static_cast<int>(std::min<size_t>(rooms.size(), static_cast<size_t>(max_rooms)));
    for (int i = 0; i < n; ++i) {
        std::memset(&out_rooms[i], 0, sizeof(StormNetplayLanRoom));
        std::snprintf(out_rooms[i].host_ip, sizeof(out_rooms[i].host_ip), "%s", rooms[i].host_ip.c_str());
        out_rooms[i].port = rooms[i].port;
        std::snprintf(out_rooms[i].room_name, sizeof(out_rooms[i].room_name), "%s", rooms[i].room_name.c_str());
        std::snprintf(out_rooms[i].emulator, sizeof(out_rooms[i].emulator), "%s", rooms[i].emulator.c_str());
        std::snprintf(out_rooms[i].game_title, sizeof(out_rooms[i].game_title), "%s", rooms[i].game_title.c_str());
        out_rooms[i].player_count = rooms[i].player_count;
    }
    return n;
}

STORM_GRAFX_API int storm_grafx_netplay_push_relay_packet(StormGrafxContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len) {
    if (!ctx) return -1;
    storm::StormMpPacket pkt{};
    pkt.frame = frame;
    pkt.channel = channel;
    pkt.player_slot = player_slot;
    pkt.flags = flags;
    if (payload && payload_len > 0) {
        pkt.payload.assign(payload, payload + payload_len);
    }
    ctx->netplay.push_incoming_relay_packet(pkt);
    return 0;
}

STORM_GRAFX_API int storm_grafx_netplay_get_status(const StormGrafxContext* ctx, StormNetplayStatus* out_status) {
    if (!ctx || !out_status) return -1;
    storm::StormMpStatus st = ctx->netplay.get_status();
    std::memset(out_status, 0, sizeof(StormNetplayStatus));
    out_status->mode = st.mode;
    out_status->active = st.active ? 1 : 0;
    out_status->connected = st.connected ? 1 : 0;
    out_status->player_slot = st.player_slot;
    out_status->player_count = st.player_count;
    out_status->ping_ms = st.ping_ms;
    out_status->tx_packets = st.tx_packets;
    out_status->rx_packets = st.rx_packets;
    std::snprintf(out_status->room_code, sizeof(out_status->room_code), "%s", st.room_code.c_str());
    std::snprintf(out_status->status_text, sizeof(out_status->status_text), "%s", st.status_text.c_str());
    return 0;
}

STORM_GRAFX_API void storm_grafx_netplay_stop(StormGrafxContext* ctx) {
    if (!ctx) return;
    ctx->netplay.stop();
}

STORM_GRAFX_API int storm_grafx_netplay_send_input(StormGrafxContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask) {
    if (!ctx) return -1;
    return ctx->netplay.send_input_state(frame, player_slot, pad_mask) ? 0 : -1;
}

STORM_GRAFX_API int storm_grafx_netplay_poll_input(StormGrafxContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask) {
    if (!ctx) return 0;
    uint32_t f = 0;
    uint8_t s = 0;
    uint32_t m = 0;
    if (!ctx->netplay.poll_remote_input(f, s, m)) return 0;
    if (out_frame) *out_frame = f;
    if (out_player_slot) *out_player_slot = s;
    if (out_pad_mask) *out_pad_mask = m;
    return 1;
}

STORM_GRAFX_API int storm_grafx_netplay_set_relay_info(StormGrafxContext* ctx, int player_count, int ping_ms) {
    if (!ctx) return -1;
    ctx->netplay.set_relay_player_count(player_count, ping_ms);
    return 0;
}

STORM_GRAFX_API int storm_grafx_netplay_drain_outbound(StormGrafxContext* ctx, uint32_t* out_frames, uint16_t* out_channels,
                                                       uint8_t* out_slots, uint8_t* out_flags, uint32_t* out_masks, int max_count) {
    if (!ctx || !out_frames || !out_channels || !out_slots || !out_flags || !out_masks || max_count <= 0) return 0;
    std::vector<storm::StormMpPacket> pkts;
    ctx->netplay.drain_outbound_relay_packets(pkts, static_cast<size_t>(max_count));
    int n = 0;
    for (const auto& p : pkts) {
        if (n >= max_count) break;
        uint32_t mask = 0;
        if (p.payload.size() >= 4) {
            mask = static_cast<uint32_t>(p.payload[0]) |
                   (static_cast<uint32_t>(p.payload[1]) << 8) |
                   (static_cast<uint32_t>(p.payload[2]) << 16) |
                   (static_cast<uint32_t>(p.payload[3]) << 24);
        }
        out_frames[n] = p.frame;
        out_channels[n] = p.channel;
        out_slots[n] = p.player_slot;
        out_flags[n] = p.flags;
        out_masks[n] = mask;
        ++n;
    }
    return n;
}

STORM_GRAFX_API const char* storm_grafx_b2_detect_simd(int* out_hw_simd) {
    bool hw = false;
    const char* name = storm::detect_simd_backend(&hw);
    if (out_hw_simd) *out_hw_simd = hw ? 1 : 0;
    return name;
}

STORM_GRAFX_API void storm_grafx_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd) {
    storm::swizzle_rgba_to_bgra(src, dst, count, use_simd != 0);
}

STORM_GRAFX_API void storm_grafx_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd) {
    storm::upscale_nearest_rgba(src, sw, sh, scale, dst, dst_stride_px, use_simd != 0);
}

} // extern "C"
