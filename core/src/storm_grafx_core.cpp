#include "storm_grafx_core.h"
#include "storm_internal.hpp"
#include "storm_bios.hpp"
#include "storm_compiler.hpp"
#include "bridges/storm_engine_api.h"

extern "C" {
#include "rc_hash.h"
#include "rc_consoles.h"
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

static bool read_file_bytes(const char* path, std::vector<uint8_t>& out) {
    if (!path || !path[0]) return false;
    FILE* f = storm_fopen_utf8(path, "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long sz = std::ftell(f);
    if (sz <= 0) {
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

static bool write_file_bytes(const char* path, const void* data, size_t size) {
    if (!path || !path[0] || !data) return false;
    FILE* f = storm_fopen_utf8(path, "wb");
    if (!f) return false;
    size_t wr = std::fwrite(data, 1, size, f);
    std::fclose(f);
    return wr == size;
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

static bool extract_zip_media(const char* zip_path, const char* save_dir, std::vector<uint8_t>& out_buf,
                              std::string& out_inner_name, std::string& out_temp_path) {
    std::vector<uint8_t> raw;
    if (!read_file_bytes(zip_path, raw)) return false;

    mz_zip_archive zip{};
    if (!mz_zip_reader_init_mem(&zip, raw.data(), raw.size(), 0)) return false;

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
        return false;
    }

    bool found = false;
    std::string best_ext = to_lower_ext(best_fn.c_str());
    const bool is_cue_bundle = (best_ext == ".cue" || best_ext == ".ccd" || best_ext == ".m3u");
    if (is_cue_bundle) {
        std::error_code ec;
        fs::create_directories(batch_dir, ec);
        for (mz_uint i = 0; i < count; ++i) {
            mz_zip_archive_file_stat st{};
            if (!mz_zip_reader_file_stat(&zip, i, &st) || st.m_is_directory) continue;
            std::string clean_base = fs::u8path(st.m_filename).filename().u8string();
            if (clean_base.empty()) continue;
            size_t usz = 0;
            void* mem = mz_zip_reader_extract_to_heap(&zip, i, &usz, 0);
            if (mem && usz > 0) {
                fs::path dst = batch_dir / clean_base;
                write_file_bytes(dst.u8string().c_str(), static_cast<const uint8_t*>(mem), usz);
                if (i == best_idx) {
                    out_inner_name = best_fn;
                    out_temp_path = dst.u8string();
                    found = true;
                }
            }
            if (mem) mz_free(mem);
        }
    } else {
        size_t uncomp_sz = 0;
        void* mem = mz_zip_reader_extract_to_heap(&zip, best_idx, &uncomp_sz, 0);
        if (mem && uncomp_sz > 0) {
            out_buf.resize(uncomp_sz);
            std::memcpy(out_buf.data(), mem, uncomp_sz);
            mz_free(mem);
            out_inner_name = best_fn;

            /* Materialize to writable cache file so path-based cores (PC6001VX/QUASI88/NP2kai) can open it */
            std::error_code ec;
            fs::create_directories(batch_dir, ec);
            std::string clean_base = fs::u8path(best_fn).filename().u8string();
            fs::path tp = batch_dir / clean_base;
            if (write_file_bytes(tp.u8string().c_str(), out_buf.data(), out_buf.size())) {
                out_temp_path = tp.u8string();
            }
            found = true;
        } else if (mem) {
            mz_free(mem);
        }
    }
    mz_zip_reader_end(&zip);
    return found;
}

static bool supports_auto_rewind_platform(int platform) {
    switch (platform) {
        case STORM_PLATFORM_TG16:
        case STORM_PLATFORM_TGCD:
        case STORM_PLATFORM_SGX:
        case STORM_PLATFORM_TURBOEXPRESS:
        case STORM_PLATFORM_PCFX:
        case STORM_PLATFORM_PC8001:
        case STORM_PLATFORM_PC8801:
            return true;
        case STORM_PLATFORM_PC6001:
        case STORM_PLATFORM_PC6601:
        case STORM_PLATFORM_PC9801:
        case STORM_PLATFORM_PC9821:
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

    if (hint >= STORM_PLATFORM_TG16 && hint <= STORM_PLATFORM_PC9821) {
        if (hint == STORM_PLATFORM_PC6001 && has_pc66_marker) {
            return STORM_PLATFORM_PC6601;
        }
        if (is_cd_ext &&
            (hint == STORM_PLATFORM_TG16 || hint == STORM_PLATFORM_SGX || hint == STORM_PLATFORM_TURBOEXPRESS)) {
            if (low.find("pc-fx") != std::string::npos || low.find("pcfx") != std::string::npos) {
                return STORM_PLATFORM_PCFX;
            }
            if (low.find("pc-9821") != std::string::npos || low.find("pc9821") != std::string::npos) {
                return STORM_PLATFORM_PC9821;
            }
            return STORM_PLATFORM_TGCD;
        }
        return hint;
    }

    if (ext == ".pcfx") return STORM_PLATFORM_PCFX;
    if (ext == ".sgx") return STORM_PLATFORM_SGX;
    if (ext == ".hes") return STORM_PLATFORM_TG16;
    if (ext == ".pce") {
        if (low.find("supergrafx") != std::string::npos || low.find("[sgx]") != std::string::npos) return STORM_PLATFORM_SGX;
        if (low.find("turboexpress") != std::string::npos || low.find("pc engine gt") != std::string::npos) return STORM_PLATFORM_TG16;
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
        return STORM_PLATFORM_TGCD;
    }
    return STORM_PLATFORM_TG16;
}

static uint32_t platform_hw_flags(int platform) {
    switch (platform) {
        case STORM_PLATFORM_TG16:         return STORM_HW_SIX_BUTTON;
        case STORM_PLATFORM_TGCD:         return STORM_HW_CDROM | STORM_HW_ARCADE_CARD | STORM_HW_SIX_BUTTON | STORM_HW_BIOS_REQ;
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
        case STORM_PLATFORM_SGX:
        case STORM_PLATFORM_TURBOEXPRESS:
            if (cfg.preferred_core_pce == STORM_CORE_BEETLE_PCE) return STORM_CORE_BEETLE_PCE;
            return STORM_CORE_GEARGRAFX;
        case STORM_PLATFORM_TGCD:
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
    /* Try direct dlopen first (handles Android extractNativeLibs="false") */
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
        case STORM_PLATFORM_SGX:
        case STORM_PLATFORM_TURBOEXPRESS: return RC_CONSOLE_PC_ENGINE;
        case STORM_PLATFORM_TGCD:         return RC_CONSOLE_PC_ENGINE_CD;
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
    mutable std::mutex audio_mtx;
    StormGrafxConfig cfg{};
    StormGrafxAudioConfig audio_cfg{};
    StormGrafxRomInfo rom_info{};

    DynamicEngineModule active_mod{};
    StormEngineInstance* engine_inst = nullptr;

    std::vector<uint32_t> raw_frame_rgba;
    int raw_w = 256;
    int raw_h = 224;
    float fps = 59.94f;
    bool loaded = false;
    bool sram_dirty = false;
    bool suppress_video_this_frame = false;
    bool suppress_audio_this_frame = false;
    std::string temp_extracted_path;
    std::string last_error;
    std::string ra_hash;

    uint32_t pad_masks[2] = {0, 0};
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
    int frame_skip = 0;
    int frame_skip_counter = 0;
    int frame_counter = 0;
    int hardcore_mode = 0;

    storm::VideoPostProcessor video_pp;
    storm::AudioDsp audio_dsp;
    storm::RewindRingBuffer rewind;
    storm::MemSearchSession mem_search;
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
uint32_t ra_peek_core_memory(const StormGrafxContext* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return 0;
    return static_cast<uint32_t>(
        ctx->active_mod.vtable->read_memory(ctx->engine_inst, STORM_MEM_WRAM, address, buffer, num_bytes));
}
} // namespace storm

static void on_engine_video(void* user, const uint32_t* rgba, int w, int h, float fps) {
    auto* ctx = static_cast<StormGrafxContext*>(user);
    if (!ctx || !rgba || w <= 0 || h <= 0) return;
    ctx->raw_w = w;
    ctx->raw_h = h;
    if (fps > 1.0f) ctx->fps = fps;
    if (ctx->suppress_video_this_frame) return;
    const size_t px_count = static_cast<size_t>(w) * static_cast<size_t>(h);
    ctx->raw_frame_rgba.resize(px_count);
    std::memcpy(ctx->raw_frame_rgba.data(), rgba, px_count * sizeof(uint32_t));
}

static void on_engine_audio(void* user, const int16_t* stereo_pcm, int frames, double sample_rate) {
    auto* ctx = static_cast<StormGrafxContext*>(user);
    if (!ctx || !stereo_pcm || frames <= 0 || ctx->suppress_audio_this_frame) return;
    std::lock_guard<std::mutex> alk(ctx->audio_mtx);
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
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    storm_grafx_unload_rom(ctx);
    ctx->last_error.clear();

    std::string effective_path = file_path ? file_path : "";
    std::vector<uint8_t> loaded_buf;
    std::string effective_name = name_hint ? name_hint : effective_path;

    std::string ext = to_lower_ext(effective_name.c_str());
    if (ext == ".zip" && file_path && file_path[0]) {
        std::string inner, tmp_p;
        if (extract_zip_media(file_path, ctx->cfg.save_dir, loaded_buf, inner, tmp_p)) {
            effective_name = inner;
            if (!tmp_p.empty()) {
                effective_path = tmp_p;
                ctx->temp_extracted_path = tmp_p;
            }
        } else {
            ctx->last_error = "No supported NEC media found inside ZIP archive.";
            return STORM_ERR_LOAD_FAILED;
        }
    } else if (mem_buf && mem_sz > 0) {
        loaded_buf.assign(mem_buf, mem_buf + mem_sz);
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

    /* Compute RetroAchievements hash when possible */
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
        if (active_eng == STORM_CORE_NP2KAI) ctx->fps = 56.4f;
        else if (active_eng == STORM_CORE_QUASI88) ctx->fps = 55.4f;
        else if (active_eng == STORM_CORE_BEETLE_PCE || active_eng == STORM_CORE_GEARGRAFX) ctx->fps = 59.826f;
        else ctx->fps = 60.0f;
    }
    ctx->rewind.reset();
    {
        std::lock_guard<std::mutex> alk(ctx->audio_mtx);
        ctx->audio_dsp.reset();
        ctx->audio_dsp.set_ff_multiplier(ctx->ff_mult);
        ctx->audio_dsp.set_ff_mute(ctx->ff_mute);
    }
    ctx->video_pp.reset();
    if (ctx->active_mod.vtable->set_analog) {
        ctx->active_mod.vtable->set_analog(ctx->engine_inst, ctx->analog_lx, ctx->analog_ly, ctx->analog_rx, ctx->analog_ry);
    }
    if (ctx->active_mod.vtable->set_mouse_enabled) {
        ctx->active_mod.vtable->set_mouse_enabled(ctx->engine_inst, ctx->mouse_enabled ? 1 : 0);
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
    if (!ctx->temp_extracted_path.empty()) {
        std::error_code ec;
        fs::remove(fs::u8path(ctx->temp_extracted_path), ec);
        ctx->temp_extracted_path.clear();
    }
    ctx->loaded = false;
    ctx->sram_shadow.clear();
}

STORM_GRAFX_API int storm_grafx_inspect_rom_file(const char* rom_path, int platform_hint, StormGrafxRomInfo* out_info) {
    if (!rom_path || !out_info) return STORM_ERR_INVALID_ARG;
    std::memset(out_info, 0, sizeof(*out_info));
    int plat = detect_platform(rom_path, platform_hint);
    if (has_chd_magic(rom_path) && plat != STORM_PLATFORM_PCFX && plat != STORM_PLATFORM_PC9821) {
        plat = (platform_hint >= STORM_PLATFORM_TG16 && platform_hint <= STORM_PLATFORM_PC9821)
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
    if (!ctx || !out_info || !ctx->loaded) return STORM_ERR_NOT_LOADED;
    *out_info = ctx->rom_info;
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_swap_media(StormGrafxContext* ctx, int slot, const char* path) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    return ctx->active_mod.vtable->swap_media(ctx->engine_inst, slot, path);
}

STORM_GRAFX_API int storm_grafx_apply_patch_file(StormGrafxContext*, const char*) {
    return STORM_OK;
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

STORM_GRAFX_API void storm_grafx_set_keys_port(StormGrafxContext* ctx, int port, uint32_t mask) {
    if (!ctx || port < 0 || port > 1) return;
    ctx->pad_masks[port] = mask;
    if (ctx->loaded && ctx->active_mod.vtable && ctx->engine_inst) {
        ctx->active_mod.vtable->set_keys(ctx->engine_inst, port, mask);
    }
}

STORM_GRAFX_API void storm_grafx_set_analog(StormGrafxContext* ctx, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    if (!ctx) return;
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
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return;
    ctx->active_mod.vtable->send_key(ctx->engine_inst, nec_scancode, pressed);
}

STORM_GRAFX_API void storm_grafx_send_mouse(StormGrafxContext* ctx, int dx, int dy, uint32_t buttons_mask) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return;
    ctx->active_mod.vtable->send_mouse(ctx->engine_inst, dx, dy, buttons_mask);
}

STORM_GRAFX_API int storm_grafx_run_frame(StormGrafxContext* ctx) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);

    ++ctx->frame_counter;
    int steps = 1;
    if (ctx->ff_mult > 1.01f) {
        ctx->ff_step_accum += ctx->ff_mult;
        steps = std::clamp(static_cast<int>(ctx->ff_step_accum), 1, 8);
        ctx->ff_step_accum -= static_cast<float>(steps);
    } else {
        ctx->ff_step_accum = 0.0f;
    }
    const bool skip_video = (ctx->frame_skip > 0) && ((++ctx->frame_skip_counter % (ctx->frame_skip + 1)) != 0);

    int rc = STORM_OK;
    for (int s = 0; s < steps; ++s) {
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
        if (ssz > 0 && ssz <= 2u * 1024u * 1024u) {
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

    if (rc == STORM_OK && !skip_video && fast_in_memory_rewind && ctx->rewind.should_capture_frame()) {
        size_t ssz = ctx->active_mod.vtable->serialize_size(ctx->engine_inst);
        if (ssz > 0 && ssz <= 4u * 1024u * 1024u) {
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

    if (!ctx->sram_dirty && ((ctx->frame_counter % 30) == 0)) {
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
    ctx->ff_mult = std::clamp(mult, 0.25f, 8.0f);
    if (ctx->ff_mult <= 1.01f) ctx->ff_step_accum = 0.0f;
    std::lock_guard<std::mutex> alk(ctx->audio_mtx);
    ctx->audio_dsp.set_ff_multiplier(ctx->ff_mult);
}

STORM_GRAFX_API void storm_grafx_set_fast_forward_mute(StormGrafxContext* ctx, int mute) {
    if (!ctx) return;
    ctx->ff_mute = (mute != 0);
    std::lock_guard<std::mutex> alk(ctx->audio_mtx);
    ctx->audio_dsp.set_ff_mute(ctx->ff_mute);
}

STORM_GRAFX_API void storm_grafx_set_rewind_active(StormGrafxContext* ctx, int active) {
    if (!ctx) return;
    std::lock_guard<std::mutex> alk(ctx->audio_mtx);
    ctx->audio_dsp.set_rewind_active(active != 0);
}

STORM_GRAFX_API int storm_grafx_get_compiler_stats(const StormGrafxContext* ctx, StormCompilerStats* out_stats) {
    if (!ctx || !out_stats) return STORM_ERR_INVALID_ARG;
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
    if (out_w) *out_w = ctx->raw_w;
    if (out_h) *out_h = ctx->raw_h;
    if (out_fps) *out_fps = ctx->fps;
    return STORM_OK;
}

STORM_GRAFX_API float storm_grafx_get_target_fps(const StormGrafxContext* ctx) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable) return 60.0f;
    const int eng_id = ctx->active_mod.vtable->engine_id;
    if (eng_id == STORM_CORE_NP2KAI) {
        return 56.4f;
    }
    if (eng_id == STORM_CORE_QUASI88) {
        return (ctx->fps > 40.0f && ctx->fps < 75.0f) ? ctx->fps : 55.4f;
    }
    if (eng_id == STORM_CORE_BEETLE_PCE || eng_id == STORM_CORE_GEARGRAFX) {
        return (ctx->fps > 40.0f && ctx->fps < 75.0f) ? ctx->fps : 59.826f;
    }
    return (ctx->fps > 40.0f && ctx->fps < 75.0f) ? ctx->fps : 60.0f;
}

STORM_GRAFX_API int storm_grafx_copy_frame(StormGrafxContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!ctx || !dst || ctx->raw_frame_rgba.empty()) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->video_pp.process_frame(ctx->raw_frame_rgba.data(), ctx->raw_w, ctx->raw_h,
                                ctx->cfg.color_correction_mode, ctx->cfg.lcd_ghosting,
                                ctx->cfg.video_filter, ctx->rom_info.platform,
                                dst, dst_stride_px, pixel_format);
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_get_raw_frame_rgba(const StormGrafxContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h) {
    if (!ctx || !out_ptr || ctx->raw_frame_rgba.empty()) return STORM_ERR_NOT_LOADED;
    *out_ptr = ctx->raw_frame_rgba.data();
    if (out_w) *out_w = ctx->raw_w;
    if (out_h) *out_h = ctx->raw_h;
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_read_audio(StormGrafxContext* ctx, int16_t* dst_interleaved, int max_frames) {
    if (!ctx || !dst_interleaved || max_frames <= 0) return 0;
    std::lock_guard<std::mutex> alk(ctx->audio_mtx);
    return ctx->audio_dsp.read_frames(dst_interleaved, max_frames);
}

STORM_GRAFX_API int storm_grafx_get_audio_queued_frames(const StormGrafxContext* ctx) {
    if (!ctx) return 0;
    std::lock_guard<std::mutex> alk(ctx->audio_mtx);
    return static_cast<int>(ctx->audio_dsp.ring_count);
}

STORM_GRAFX_API void storm_grafx_set_audio_buffer_level(StormGrafxContext* ctx, float fill_ratio) {
    if (!ctx) return;
    std::lock_guard<std::mutex> alk(ctx->audio_mtx);
    ctx->audio_dsp.buffer_fill_ratio = std::clamp(fill_ratio, 0.0f, 1.0f);
}

STORM_GRAFX_API int storm_grafx_save_state_file(StormGrafxContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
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
    if (!ctx || !path || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return STORM_ERR_LOAD_FAILED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    return ctx->active_mod.vtable->unserialize(ctx->engine_inst, buf.data(), buf.size());
}

STORM_GRAFX_API int storm_grafx_save_state_buffer(StormGrafxContext* ctx, void* dst, size_t capacity, size_t* out_size) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    return ctx->active_mod.vtable->serialize(ctx->engine_inst, dst, capacity, out_size);
}

STORM_GRAFX_API int storm_grafx_load_state_buffer(StormGrafxContext* ctx, const void* src, size_t size) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    return ctx->active_mod.vtable->unserialize(ctx->engine_inst, src, size);
}

STORM_GRAFX_API int storm_grafx_save_sram_file(StormGrafxContext* ctx, const char* path) {
    if (!ctx || !path || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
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
    if (!ctx || !path || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::vector<uint8_t> buf;
    if (!read_file_bytes(path, buf)) return STORM_ERR_LOAD_FAILED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    int rc = ctx->active_mod.vtable->set_sram(ctx->engine_inst, buf.data(), buf.size());
    if (rc == STORM_OK) ctx->sram_dirty = false;
    return rc;
}

STORM_GRAFX_API int storm_grafx_is_sram_dirty(const StormGrafxContext* ctx) {
    if (!ctx) return 0;
    if (ctx->sram_dirty) return 1;
    if (!ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return 0;
    auto* mut_ctx = const_cast<StormGrafxContext*>(ctx);
    std::lock_guard<std::recursive_mutex> lk(mut_ctx->mutex);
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
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    {
        std::lock_guard<std::mutex> alk(ctx->audio_mtx);
        ctx->audio_dsp.clear_ring();
    }
    std::vector<uint8_t> state;
    if (!ctx->rewind.pop_state(state)) return STORM_ERR_NOT_LOADED;
    return ctx->active_mod.vtable->unserialize(ctx->engine_inst, state.data(), state.size());
}

STORM_GRAFX_API int storm_grafx_rewind_available_frames(const StormGrafxContext* ctx) {
    return ctx ? ctx->rewind.available_frames() : 0;
}

STORM_GRAFX_API void storm_grafx_cheats_clear(StormGrafxContext* ctx) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    ctx->active_mod.vtable->clear_cheats(ctx->engine_inst);
}

STORM_GRAFX_API int storm_grafx_cheat_add(StormGrafxContext* ctx, const char* /*name*/, const char* code, int enabled) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx || !code || !enabled || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_INVALID_ARG;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    auto lines = storm::parse_and_normalize_cheat_lines(code, ctx->rom_info.platform);
    int added = 0;
    for (const auto& l : lines) {
        if (ctx->active_mod.vtable->add_cheat(ctx->engine_inst, l.addr, l.val, l.code.c_str()) == STORM_OK) {
            ++added;
        }
    }
    return added > 0 ? STORM_OK : STORM_ERR_INVALID_ARG;
}

STORM_GRAFX_API size_t storm_grafx_read_memory(const StormGrafxContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len) {
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return 0;
    return ctx->active_mod.vtable->read_memory(ctx->engine_inst, region, addr, dst, len);
}

STORM_GRAFX_API int storm_grafx_write_memory(StormGrafxContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len) {
    if (ctx && ctx->hardcore_mode) return STORM_ERR_HARDCORE_BLOCKED;
    if (!ctx || !ctx->loaded || !ctx->active_mod.vtable || !ctx->engine_inst) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    return ctx->active_mod.vtable->write_memory(ctx->engine_inst, region, addr, src, len);
}

STORM_GRAFX_API int storm_grafx_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33) {
    if (!rom_path || !out_hash_33) return STORM_ERR_INVALID_ARG;
    return rc_hash_generate_from_file(out_hash_33, map_ra_console_id(platform), rom_path) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

STORM_GRAFX_API int storm_grafx_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33) {
    if (!data || size == 0 || !out_hash_33) return STORM_ERR_INVALID_ARG;
    return rc_hash_generate_from_buffer(out_hash_33, map_ra_console_id(platform),
                                        static_cast<const uint8_t*>(data), size) ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

STORM_GRAFX_API int storm_grafx_get_loaded_ra_hash(const StormGrafxContext* ctx, char* out_hash_33) {
    if (!ctx || !out_hash_33 || ctx->ra_hash.empty()) return STORM_ERR_NOT_LOADED;
    std::snprintf(out_hash_33, 33, "%s", ctx->ra_hash.c_str());
    return STORM_OK;
}

STORM_GRAFX_API void storm_grafx_set_upscale(StormGrafxContext* ctx, int scale_1_to_4, int upscale_mode) {
    if (!ctx) return;
    ctx->upscale_scale = std::clamp(scale_1_to_4, 1, 4);
    ctx->upscale_mode = upscale_mode;
}

STORM_GRAFX_API int storm_grafx_get_upscaled_size(const StormGrafxContext* ctx, int* out_w, int* out_h) {
    if (!ctx) return STORM_ERR_INVALID_ARG;
    int s = std::clamp(ctx->upscale_scale, 1, 4);
    if (out_w) *out_w = ctx->raw_w * s;
    if (out_h) *out_h = ctx->raw_h * s;
    return STORM_OK;
}

STORM_GRAFX_API int storm_grafx_copy_upscaled_frame(StormGrafxContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h) {
    if (!ctx || !dst || ctx->raw_frame_rgba.empty()) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    if (ctx->upscale_scale <= 1) {
        if (out_w) *out_w = ctx->raw_w;
        if (out_h) *out_h = ctx->raw_h;
        return storm_grafx_copy_frame(ctx, dst, dst_stride_px, pixel_format);
    }
    int uw = 0, uh = 0;
    storm::upscale_rgba_frame(ctx->raw_frame_rgba.data(), ctx->raw_w, ctx->raw_h,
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

STORM_GRAFX_API void storm_grafx_set_performance(StormGrafxContext* ctx, int /*cpu_overclock_pct*/, int frame_skip) {
    if (ctx) ctx->frame_skip = std::clamp(frame_skip, 0, 8);
}

STORM_GRAFX_API void storm_grafx_set_optimization_profile(StormGrafxContext* ctx, int profile) {
    if (!ctx) return;
    if (profile == STORM_OPT_LITE) ctx->cfg.storm_compiler_mode = STORM_COMPILER_BALANCED;
    else if (profile == STORM_OPT_BALANCED) ctx->cfg.storm_compiler_mode = STORM_COMPILER_AUTO;
    else if (profile == STORM_OPT_PERFORMANCE || profile == STORM_OPT_HIGH_ACCURACY) ctx->cfg.storm_compiler_mode = STORM_COMPILER_ULTRA;
}

STORM_GRAFX_API int storm_grafx_resolve_compiler_mode(int requested_mode, int platform) {
    return storm::resolve_compiler_mode(requested_mode, platform);
}

STORM_GRAFX_API int storm_grafx_mem_search_reset(StormGrafxContext* ctx, int region, int value_size_bytes) {
    if (!ctx || !ctx->loaded) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    std::vector<uint8_t> mem(65536, 0);
    size_t got = storm_grafx_read_memory(ctx, region, 0, mem.data(), mem.size());
    ctx->mem_search.reset(region, value_size_bytes, mem.data(), got);
    return ctx->mem_search.count();
}

STORM_GRAFX_API int storm_grafx_mem_search_filter(StormGrafxContext* ctx, int cmp_op, uint32_t target_value) {
    if (!ctx || !ctx->loaded) return STORM_ERR_NOT_LOADED;
    std::lock_guard<std::recursive_mutex> lk(ctx->mutex);
    std::vector<uint8_t> mem(65536, 0);
    size_t got = storm_grafx_read_memory(ctx, ctx->mem_search.region(), 0, mem.data(), mem.size());
    return ctx->mem_search.filter(cmp_op, target_value, mem.data(), got);
}

STORM_GRAFX_API int storm_grafx_mem_search_get_results(const StormGrafxContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count) {
    if (!ctx || !ctx->loaded) return 0;
    std::vector<uint8_t> mem(65536, 0);
    size_t got = storm_grafx_read_memory(ctx, ctx->mem_search.region(), 0, mem.data(), mem.size());
    return ctx->mem_search.get_results(out_addrs, out_vals, max_count, mem.data(), got);
}

STORM_GRAFX_API int storm_grafx_set_hardcore_mode(StormGrafxContext* ctx, int enabled) {
    if (!ctx) return STORM_ERR_INVALID_ARG;
    ctx->hardcore_mode = enabled ? 1 : 0;
    if (ctx->hardcore_mode) {
        ctx->rewind.reset();
        storm_grafx_cheats_clear(ctx);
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
