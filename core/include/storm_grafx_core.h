#ifndef STORM_GRAFX_CORE_H
#define STORM_GRAFX_CORE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#if defined(_WIN32)
  #if defined(STORM_GRAFX_STATIC)
    #define STORM_GRAFX_API
  #elif defined(STORM_GRAFX_EXPORTS)
    #define STORM_GRAFX_API __declspec(dllexport)
  #else
    #define STORM_GRAFX_API __declspec(dllimport)
  #endif
#else
  #define STORM_GRAFX_API __attribute__((visibility("default")))
#endif

#define STORM_GRAFX_VERSION_STRING "1.10.16"

/* Structured error codes */
#define STORM_OK                   0
#define STORM_ERR_INVALID_ARG     (-1)
#define STORM_ERR_LOAD_FAILED     (-2)
#define STORM_ERR_NOT_LOADED      (-3)
#define STORM_ERR_BIOS_MISSING    (-10)
#define STORM_ERR_HARDCORE_BLOCKED (-11)

/* Gamepad key bitmask (NEC 2-button / 6-button Avenue Pad / PC-FX FX-PAD) */
enum {
    STORM_KEY_UP       = 1u << 0,
    STORM_KEY_DOWN     = 1u << 1,
    STORM_KEY_LEFT     = 1u << 2,
    STORM_KEY_RIGHT    = 1u << 3,
    STORM_KEY_I        = 1u << 4,
    STORM_KEY_II       = 1u << 5,
    STORM_KEY_III      = 1u << 6,
    STORM_KEY_IV       = 1u << 7,
    STORM_KEY_V        = 1u << 8,
    STORM_KEY_VI       = 1u << 9,
    STORM_KEY_RUN      = 1u << 10,
    STORM_KEY_SELECT   = 1u << 11,
    STORM_KEY_MODE_A   = 1u << 12,
    STORM_KEY_MODE_B   = 1u << 13,
    STORM_KEY_TURBO_I      = 1u << 14,
    STORM_KEY_TURBO_II     = 1u << 15,
    STORM_KEY_TURBO_I_MED  = 1u << 16, /* 3-pos turbo switch: Medium (~7.5Hz) */
    STORM_KEY_TURBO_II_MED = 1u << 17, /* 3-pos turbo switch: Medium (~7.5Hz) */
};

/* 3-position NEC Turbo switch levels */
enum {
    STORM_TURBO_OFF  = 0,
    STORM_TURBO_MED  = 1, /* ~7.5 Hz */
    STORM_TURBO_HIGH = 2, /* ~15 Hz */
};

/* All 13 supported NEC platform IDs */
enum {
    STORM_PLATFORM_NONE         = 0,
    STORM_PLATFORM_TG16         = 1,  /* NEC TurboGrafx-16 */
    STORM_PLATFORM_TGCD         = 2,  /* NEC TurboGrafx-CD */
    STORM_PLATFORM_SGX          = 3,  /* NEC SuperGrafx */
    STORM_PLATFORM_TURBOEXPRESS = 4,  /* NEC TurboExpress / PC Engine GT */
    STORM_PLATFORM_PCFX         = 5,  /* NEC PC-FX */
    STORM_PLATFORM_PC6001       = 6,  /* NEC PC-6001 / mkII / mkIISR */
    STORM_PLATFORM_PC6601       = 7,  /* NEC PC-6601 / 6601SR */
    STORM_PLATFORM_PC8001       = 8,  /* NEC PC-8001 / mkII */
    STORM_PLATFORM_PC8801       = 9,  /* NEC PC-8801 / mkIISR / VA */
    STORM_PLATFORM_PC9801       = 10, /* NEC PC-9801 */
    STORM_PLATFORM_PC9821       = 11, /* NEC PC-9821 */
    STORM_PLATFORM_PC_ENGINE    = 12, /* NEC PC Engine (JP) */
    STORM_PLATFORM_PC_ENGINE_CD = 13, /* NEC PC Engine CD-ROM2 (JP) */
};

/* Unified STORM CORE architecture (internal backend modules are routed automatically) */
enum {
    STORM_CORE_AUTO        = 0,
    STORM_CORE_UNIFIED     = 0,
    STORM_CORE_GEARGRAFX   = 1, /* Internal HuC6280/HuC6270/HuC6202 pipeline (TG-16/SGX/TE/CD) */
    STORM_CORE_BEETLE_PCE  = 2, /* Internal CD-ROM2 pipeline (TG-CD) */
    STORM_CORE_BEETLE_PCFX = 3, /* Internal V810 + KING + RAINBOW pipeline (PC-FX) */
    STORM_CORE_PC6001VX    = 4, /* Internal Z80 P6 pipeline (PC-6001 / PC-6601) */
    STORM_CORE_QUASI88     = 5, /* Internal Z80 + OPNA pipeline (PC-8001 / PC-8801) */
    STORM_CORE_NP2KAI      = 6, /* Internal IA32 + PEGC pipeline (PC-9801 / PC-9821) */
};

/* Unified STORM COMPILER 5-profile execution modes (aligned with STORM DS) */
enum {
    STORM_COMPILER_COMPATIBILITY = 0, /* Pure cycle-safe interpreter */
    STORM_COMPILER_BALANCED      = 1, /* 2-Way FastDispatch */
    STORM_COMPILER_PERFORMANCE   = 2, /* STORM TURBO SuperBlock JIT */
    STORM_COMPILER_ULTRA         = 3, /* Full Native JIT + IdleSkip */
    STORM_COMPILER_AUTO          = 4, /* Auto-select optimal profile per device/platform */
};
/* Legacy aliases */
#define STORM_COMPILER_INTERPRETER STORM_COMPILER_COMPATIBILITY
#define STORM_COMPILER_TURBO       STORM_COMPILER_PERFORMANCE
#define STORM_COMPILER_MAX         STORM_COMPILER_ULTRA

/* Pixel output formats for storm_grafx_copy_frame */
enum {
    STORM_PIXEL_FORMAT_RGBA8888 = 0,
    STORM_PIXEL_FORMAT_BGRA8888 = 1,
};

/* NEC Display Color Profiles */
enum {
    STORM_COLOR_CORRECTION_DISABLED          = 0,
    STORM_COLOR_CORRECTION_PCE_RGB           = 1,
    STORM_COLOR_CORRECTION_TG16_COMPOSITE    = 2,
    STORM_COLOR_CORRECTION_TURBOEXPRESS_LCD  = 3,
    STORM_COLOR_CORRECTION_PC98_CRT          = 4,
    STORM_COLOR_CORRECTION_PC6001_GREEN      = 5,
    STORM_COLOR_CORRECTION_MODERN_BOOST      = 6,
    STORM_COLOR_CORRECTION_PC98_AMBER        = 7,
};

/* Video filter modes */
enum {
    STORM_VIDEO_FILTER_NEAREST        = 0,
    STORM_VIDEO_FILTER_BILINEAR       = 1,
    STORM_VIDEO_FILTER_CRT_SCANLINES  = 2,
    STORM_VIDEO_FILTER_LCD_GRID       = 3,
    STORM_VIDEO_FILTER_RGB_SUBPIXEL   = 4,
    STORM_VIDEO_FILTER_XBRZ_LITE      = 5,
    STORM_VIDEO_FILTER_SHARP_BILINEAR = 6,
    STORM_VIDEO_FILTER_FSR1           = 7,
    STORM_VIDEO_FILTER_FSR3           = 8,
};

/* Resolution upscale algorithms (0..5 ABI preserved + 6..11 aligned with Android NativeCore) */
enum {
    STORM_UPSCALE_NONE       = 0,
    STORM_UPSCALE_XBRZ       = 1,
    STORM_UPSCALE_SCALE_EPX  = 2,
    STORM_UPSCALE_MMPX       = 3,
    STORM_UPSCALE_LCD_HD     = 4,
    STORM_UPSCALE_CRT_HD     = 5,
    STORM_UPSCALE_SCALE3X    = 6,
    STORM_UPSCALE_XBRZ_2X    = 7,
    STORM_UPSCALE_XBRZ_3X    = 8,
    STORM_UPSCALE_XBRZ_4X    = 9,
    STORM_UPSCALE_FSR1_EASU  = 10,
    STORM_UPSCALE_FSR3_SHARP = 11,
};

/* Audio high-pass & interpolation modes */
enum {
    STORM_AUDIO_HIGHPASS_OFF       = 0,
    STORM_AUDIO_HIGHPASS_ACCURATE  = 1,
    STORM_AUDIO_HIGHPASS_REMOVE_DC = 2,
};

enum {
    STORM_AUDIO_INTERP_NEAREST = 0,
    STORM_AUDIO_INTERP_LINEAR  = 1,
    STORM_AUDIO_INTERP_HERMITE = 2,
};

/* Memory regions */
enum {
    STORM_MEM_CART_ROM    = 0,
    STORM_MEM_CART_RAM    = 1,
    STORM_MEM_WRAM        = 2,
    STORM_MEM_VRAM        = 3,
    STORM_MEM_IO          = 4,
    STORM_MEM_SYSTEM_BUS  = 5,
    STORM_MEM_CD_RAM      = 6, /* PCE-CD 64 KB CD-ROM2 RAM */
    STORM_MEM_SYSCARD_RAM = 7, /* PCE-CD 192 KB Super System Card RAM */
    STORM_MEM_ARCADE_RAM  = 8, /* PCE-CD 2 MB Arcade Card RAM */
    STORM_MEM_BRAM        = 9, /* Backup RAM (2 KB PCE / 64 KB PC-FX) */
};

/* RAM Cheat Finder operators */
enum {
    STORM_SEARCH_EQ        = 0,
    STORM_SEARCH_NEQ       = 1,
    STORM_SEARCH_GT        = 2,
    STORM_SEARCH_LT        = 3,
    STORM_SEARCH_CHANGED   = 4,
    STORM_SEARCH_UNCHANGED = 5,
    STORM_SEARCH_INCREASED = 6,
    STORM_SEARCH_DECREASED = 7,
};

/* Device optimization profiles */
enum {
    STORM_OPT_LITE          = 0,
    STORM_OPT_BALANCED      = 1,
    STORM_OPT_PERFORMANCE   = 2,
    STORM_OPT_HIGH_ACCURACY = 3,
};

/* Hardware capability flags */
enum {
    STORM_HW_CDROM      = 1u << 0,
    STORM_HW_SUPERGRAFX = 1u << 1,
    STORM_HW_SIX_BUTTON = 1u << 2,
    STORM_HW_ARCADE_CARD= 1u << 3,
    STORM_HW_KEYBOARD   = 1u << 4,
    STORM_HW_MOUSE      = 1u << 5,
    STORM_HW_FLOPPY     = 1u << 6,
    STORM_HW_TAPE       = 1u << 7,
    STORM_HW_BIOS_REQ   = 1u << 8,
};

/* RetroAchievements runtime events */
enum {
    STORM_RA_EVENT_NONE             = 0,
    STORM_RA_EVENT_ACH_TRIGGERED    = 1,
    STORM_RA_EVENT_ACH_PRIMED       = 2,
    STORM_RA_EVENT_ACH_UNPRIMED     = 3,
    STORM_RA_EVENT_ACH_MEASURED     = 4,
    STORM_RA_EVENT_LBOARD_STARTED   = 5,
    STORM_RA_EVENT_LBOARD_UPDATED   = 6,
    STORM_RA_EVENT_LBOARD_CANCELED  = 7,
    STORM_RA_EVENT_LBOARD_TRIGGERED = 8,
    STORM_RA_EVENT_ACH_RESET        = 9,
};

/* Unified NEC virtual scancodes (for PC-6001 / PC-6601 / PC-8001 / PC-8801 / PC-9801 / PC-9821) */
enum {
    STORM_NEC_KEY_NONE = 0,
    STORM_NEC_KEY_ESC = 1,
    STORM_NEC_KEY_RETURN = 2,
    STORM_NEC_KEY_SPACE = 3,
    STORM_NEC_KEY_BACKSPACE = 4,
    STORM_NEC_KEY_TAB = 5,
    STORM_NEC_KEY_SHIFT = 6,
    STORM_NEC_KEY_CTRL = 7,
    STORM_NEC_KEY_GRAPH = 8,
    STORM_NEC_KEY_STOP = 9,
    STORM_NEC_KEY_HELP = 10,
    STORM_NEC_KEY_KANA = 11,
    STORM_NEC_KEY_UP = 12,
    STORM_NEC_KEY_DOWN = 13,
    STORM_NEC_KEY_LEFT = 14,
    STORM_NEC_KEY_RIGHT = 15,
    STORM_NEC_KEY_F1 = 20,
    STORM_NEC_KEY_F2 = 21,
    STORM_NEC_KEY_F3 = 22,
    STORM_NEC_KEY_F4 = 23,
    STORM_NEC_KEY_F5 = 24,
    STORM_NEC_KEY_F6 = 25,
    STORM_NEC_KEY_F7 = 26,
    STORM_NEC_KEY_F8 = 27,
    STORM_NEC_KEY_F9 = 28,
    STORM_NEC_KEY_F10 = 29,
    STORM_NEC_KEY_DEL = 30,
    STORM_NEC_KEY_INS = 31,
    STORM_NEC_KEY_HOME_CLR = 32,
    STORM_NEC_KEY_ROLL_UP = 33,
    STORM_NEC_KEY_ROLL_DOWN = 34,
    STORM_NEC_KEY_COPY = 35,
    STORM_NEC_KEY_XFER = 36,
    STORM_NEC_KEY_NFER = 37,
    STORM_NEC_KEY_CAPS = 38,
    STORM_NEC_KEY_XF1 = 39,
    STORM_NEC_KEY_XF2 = 40,
    STORM_NEC_KEY_XF3 = 41,
    STORM_NEC_KEY_XF4 = 42,
    STORM_NEC_KEY_XF5 = 43,
    STORM_NEC_KEY_KP_0 = 44,
    STORM_NEC_KEY_KP_1 = 45,
    STORM_NEC_KEY_KP_2 = 46,
    STORM_NEC_KEY_KP_3 = 47,
    STORM_NEC_KEY_KP_4 = 48,
    STORM_NEC_KEY_KP_5 = 49,
    STORM_NEC_KEY_KP_6 = 50,
    STORM_NEC_KEY_KP_7 = 51,
    STORM_NEC_KEY_KP_8 = 52,
    STORM_NEC_KEY_KP_9 = 53,
    STORM_NEC_KEY_KP_ENTER = 54,
    STORM_NEC_KEY_KP_PLUS = 55,
    STORM_NEC_KEY_KP_MINUS = 56,
    STORM_NEC_KEY_KP_MUL = 57,
    STORM_NEC_KEY_KP_DIV = 58,
    STORM_NEC_KEY_KP_DOT = 59,
    /* ASCII 0x20..0x7E map directly via (0x100 + ascii) */
    STORM_NEC_KEY_ASCII_BASE = 0x100,
};

typedef struct StormGrafxContext StormGrafxContext;

typedef struct StormGrafxRomInfo {
    int      platform;
    char     title[64];
    char     game_code[24];
    char     maker[16];
    char     region[16];
    uint32_t crc32;
    char     md5[33];
    uint64_t rom_size;
    uint32_t hw_flags;
    char     active_core[32];
} StormGrafxRomInfo;

typedef struct StormGrafxAudioConfig {
    int   highpass_mode;
    int   interp_mode;
    float master_volume;
    int   dynamic_rate_control;
    float drc_max_skew;
    int   target_sample_rate; /* default 48000 */
} StormGrafxAudioConfig;

typedef struct StormCompilerStats {
    uint64_t compiled_blocks;
    uint64_t cache_hits;
    uint64_t cache_misses;
    double   fast_dispatch_hit_rate;
    uint64_t idle_skips;
    uint64_t native_jit_blocks;
    uint64_t smc_invalidations;
    uint64_t cache_used_bytes;
    int      active_mode;
    int      native_jit_active;
    char     backend_name[64];
} StormCompilerStats;

typedef struct StormGrafxConfig {
    int      preferred_core_pce;       /* GEARGRAFX (1) or BEETLE_PCE (2) for TG16/CD/SGX/TE */
    int      preferred_platform_hint;  /* Optional explicit platform override (0 = auto) */
    int      enable_storm_compiler;    /* 1 = enabled (default) */
    int      storm_compiler_mode;      /* 0..4 (default 4 = STORM_COMPILER_AUTO) */
    int      storm_compiler_cache_mb;  /* 64..256 (default 128/256) */
    int      six_button_pad;           /* 0 = 2-btn, 1 = 6-btn Avenue Pad / FX-PAD */
    int      arcade_card_enabled;      /* 1 = enabled */
    int      color_correction_mode;    /* STORM_COLOR_CORRECTION_* */
    int      lcd_ghosting;             /* 0..100 (for TurboExpress) */
    int      video_filter;             /* STORM_VIDEO_FILTER_* */
    int      audio_highpass_mode;      /* 0..2 */
    int      audio_interp_mode;        /* 0..2 */
    float    master_volume;            /* 0.0..2.0 */
    int      run_ahead_frames;         /* 0..2 */
    int      rewind_enabled;           /* 0 or 1 */
    int      rewind_buffer_mb;         /* default 16 */
    int      rewind_interval;          /* default 1 */
    int      dynamic_rate_control;     /* 1 = enabled */
    float    drc_max_skew;             /* default 0.015 */
    int      pc88_model;               /* 0=V2 (8MHz), 1=V1H, 2=V1S, 3=N-BASIC */
    int      pc98_cpu_clock_mhz;       /* 0=auto, else e.g. 66/100 */
    char     bios_dir[512];            /* Root BIOS directory containing system BIOS files */
    char     save_dir[512];            /* Save directory for BRAM/SRAM/memory cards */
} StormGrafxConfig;

typedef struct StormGrafxRaEvent {
    int      type;
    uint32_t id;
    int32_t  value;
    int32_t  target;
    char     formatted[64];
} StormGrafxRaEvent;

/* Lifecycle */
STORM_GRAFX_API const char* storm_grafx_version(void);
STORM_GRAFX_API StormGrafxContext* storm_grafx_create(void);
STORM_GRAFX_API void storm_grafx_destroy(StormGrafxContext* ctx);
STORM_GRAFX_API void storm_grafx_reset(StormGrafxContext* ctx);

/* Configuration */
STORM_GRAFX_API void storm_grafx_get_default_config(StormGrafxConfig* out_cfg);
STORM_GRAFX_API int storm_grafx_set_config(StormGrafxContext* ctx, const StormGrafxConfig* cfg);
STORM_GRAFX_API int storm_grafx_set_audio_config(StormGrafxContext* ctx, const StormGrafxAudioConfig* cfg);

/* BIOS verification & reporting */
STORM_GRAFX_API int storm_grafx_check_bios(int platform, const char* bios_dir, char* out_report_json, int cap);
STORM_GRAFX_API int storm_grafx_get_last_error(const StormGrafxContext* ctx, char* out_msg, int cap);

/* ROM / Media loading & inspection */
STORM_GRAFX_API int storm_grafx_load_rom_file(StormGrafxContext* ctx, const char* rom_path);
STORM_GRAFX_API int storm_grafx_load_rom_buffer(StormGrafxContext* ctx, const void* data, size_t size, const char* virtual_name);
STORM_GRAFX_API void storm_grafx_unload_rom(StormGrafxContext* ctx);
STORM_GRAFX_API int storm_grafx_inspect_rom_file(const char* rom_path, int platform_hint, StormGrafxRomInfo* out_info);
STORM_GRAFX_API int storm_grafx_inspect_rom_buffer(const void* data, size_t size, const char* virtual_name, int platform_hint, StormGrafxRomInfo* out_info);
STORM_GRAFX_API int storm_grafx_get_rom_info(const StormGrafxContext* ctx, StormGrafxRomInfo* out_info);
STORM_GRAFX_API int storm_grafx_swap_media(StormGrafxContext* ctx, int slot, const char* path);

/* IPS/UPS/BPS soft patching */
STORM_GRAFX_API int storm_grafx_apply_patch_file(StormGrafxContext* ctx, const char* patch_path);
STORM_GRAFX_API int storm_grafx_apply_patch_buffer(const void* rom_data, size_t rom_size,
                                                   const void* patch_data, size_t patch_size,
                                                   uint8_t** out_patched, size_t* out_size);
STORM_GRAFX_API void storm_grafx_free_buffer(void* ptr);

/* Execution & Input (Gamepad, Analog, NEC Keyboard, NEC Mouse) */
STORM_GRAFX_API void storm_grafx_set_keys(StormGrafxContext* ctx, uint32_t mask);
STORM_GRAFX_API void storm_grafx_set_keys_port(StormGrafxContext* ctx, int port, uint32_t mask);
STORM_GRAFX_API void storm_grafx_set_turbo_speed(StormGrafxContext* ctx, int port, int speed_i, int speed_ii);
STORM_GRAFX_API void storm_grafx_set_pc98_keyboard_layout(StormGrafxContext* ctx, int layout_us);
STORM_GRAFX_API size_t storm_grafx_get_memory_size(const StormGrafxContext* ctx, int region);
STORM_GRAFX_API void storm_grafx_set_analog(StormGrafxContext* ctx, int16_t lx, int16_t ly, int16_t rx, int16_t ry);
STORM_GRAFX_API void storm_grafx_set_mouse_enabled(StormGrafxContext* ctx, int enabled);
STORM_GRAFX_API void storm_grafx_send_key(StormGrafxContext* ctx, int nec_scancode, int pressed);
STORM_GRAFX_API void storm_grafx_send_mouse(StormGrafxContext* ctx, int dx, int dy, uint32_t buttons_mask);
STORM_GRAFX_API int storm_grafx_run_frame(StormGrafxContext* ctx);
STORM_GRAFX_API void storm_grafx_set_fast_forward(StormGrafxContext* ctx, float mult);
STORM_GRAFX_API void storm_grafx_set_fast_forward_mute(StormGrafxContext* ctx, int mute);
STORM_GRAFX_API void storm_grafx_set_rewind_active(StormGrafxContext* ctx, int active);

/* STORM Compiler telemetry */
STORM_GRAFX_API int storm_grafx_get_compiler_stats(const StormGrafxContext* ctx, StormCompilerStats* out_stats);

/* Video */
STORM_GRAFX_API int storm_grafx_get_video_info(const StormGrafxContext* ctx, int* out_w, int* out_h, float* out_fps);
STORM_GRAFX_API float storm_grafx_get_target_fps(const StormGrafxContext* ctx);
STORM_GRAFX_API int storm_grafx_copy_frame(StormGrafxContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format);
STORM_GRAFX_API int storm_grafx_get_raw_frame_rgba(const StormGrafxContext* ctx, const uint32_t** out_ptr, int* out_w, int* out_h);

/* Audio */
STORM_GRAFX_API int storm_grafx_read_audio(StormGrafxContext* ctx, int16_t* dst_interleaved, int max_frames);
STORM_GRAFX_API int storm_grafx_get_audio_queued_frames(const StormGrafxContext* ctx);
STORM_GRAFX_API void storm_grafx_set_audio_buffer_level(StormGrafxContext* ctx, float fill_ratio);
STORM_GRAFX_API void storm_grafx_set_audio_stereo_panorama(StormGrafxContext* ctx, int level_0_to_12);

/* Savestates & BRAM/SRAM */
STORM_GRAFX_API int storm_grafx_save_state_file(StormGrafxContext* ctx, const char* path);
STORM_GRAFX_API int storm_grafx_load_state_file(StormGrafxContext* ctx, const char* path);
STORM_GRAFX_API int storm_grafx_save_state_buffer(StormGrafxContext* ctx, void* dst, size_t capacity, size_t* out_size);
STORM_GRAFX_API int storm_grafx_load_state_buffer(StormGrafxContext* ctx, const void* src, size_t size);
STORM_GRAFX_API int storm_grafx_save_sram_file(StormGrafxContext* ctx, const char* path);
STORM_GRAFX_API int storm_grafx_load_sram_file(StormGrafxContext* ctx, const char* path);
STORM_GRAFX_API int storm_grafx_is_sram_dirty(const StormGrafxContext* ctx);

/* Rewind */
STORM_GRAFX_API int storm_grafx_rewind_step(StormGrafxContext* ctx);
STORM_GRAFX_API int storm_grafx_rewind_available_frames(const StormGrafxContext* ctx);

/* Cheats */
STORM_GRAFX_API void storm_grafx_cheats_clear(StormGrafxContext* ctx);
STORM_GRAFX_API int storm_grafx_cheat_add(StormGrafxContext* ctx, const char* name, const char* code, int enabled);

/* Memory & RetroAchievements */
STORM_GRAFX_API size_t storm_grafx_read_memory(const StormGrafxContext* ctx, int region, uint32_t addr, uint8_t* dst, size_t len);
STORM_GRAFX_API int storm_grafx_write_memory(StormGrafxContext* ctx, int region, uint32_t addr, const uint8_t* src, size_t len);
STORM_GRAFX_API int storm_grafx_compute_ra_hash(const char* rom_path, int platform, char* out_hash_33);
STORM_GRAFX_API int storm_grafx_compute_ra_hash_buffer(const void* data, size_t size, int platform, char* out_hash_33);
STORM_GRAFX_API int storm_grafx_get_loaded_ra_hash(const StormGrafxContext* ctx, char* out_hash_33);

/* Resolution Upscaling & Performance */
STORM_GRAFX_API void storm_grafx_set_upscale(StormGrafxContext* ctx, int scale_1_to_4, int upscale_mode);
STORM_GRAFX_API int storm_grafx_get_upscaled_size(const StormGrafxContext* ctx, int* out_w, int* out_h);
STORM_GRAFX_API int storm_grafx_copy_upscaled_frame(StormGrafxContext* ctx, uint32_t* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h);
STORM_GRAFX_API void storm_grafx_set_performance(StormGrafxContext* ctx, int cpu_overclock_pct, int frame_skip);
STORM_GRAFX_API void storm_grafx_set_optimization_profile(StormGrafxContext* ctx, int profile);
STORM_GRAFX_API int  storm_grafx_resolve_compiler_mode(int requested_mode, int platform);

/* RAM Cheat Finder */
STORM_GRAFX_API int storm_grafx_mem_search_reset(StormGrafxContext* ctx, int region, int value_size_bytes);
STORM_GRAFX_API int storm_grafx_mem_search_filter(StormGrafxContext* ctx, int cmp_op, uint32_t target_value);
STORM_GRAFX_API int storm_grafx_mem_search_get_results(const StormGrafxContext* ctx, uint32_t* out_addrs, uint32_t* out_vals, int max_count);

/* RetroAchievements Hardcore & Live Runtime */
STORM_GRAFX_API int storm_grafx_set_hardcore_mode(StormGrafxContext* ctx, int enabled);
STORM_GRAFX_API int storm_grafx_get_hardcore_mode(const StormGrafxContext* ctx);
STORM_GRAFX_API void storm_grafx_ra_reset(StormGrafxContext* ctx);
STORM_GRAFX_API void storm_grafx_ra_clear_all(StormGrafxContext* ctx);
STORM_GRAFX_API int  storm_grafx_ra_activate_achievement(StormGrafxContext* ctx, uint32_t id, const char* memaddr);
STORM_GRAFX_API void storm_grafx_ra_deactivate_achievement(StormGrafxContext* ctx, uint32_t id);
STORM_GRAFX_API int  storm_grafx_ra_activate_leaderboard(StormGrafxContext* ctx, uint32_t id, const char* memaddr, const char* format);
STORM_GRAFX_API void storm_grafx_ra_deactivate_leaderboard(StormGrafxContext* ctx, uint32_t id);
STORM_GRAFX_API int  storm_grafx_ra_activate_rich_presence(StormGrafxContext* ctx, const char* script);
STORM_GRAFX_API int  storm_grafx_ra_poll_event(StormGrafxContext* ctx, StormGrafxRaEvent* out_event);
STORM_GRAFX_API int  storm_grafx_ra_get_rich_presence(StormGrafxContext* ctx, char* out_buf, int buf_size);
STORM_GRAFX_API int  storm_grafx_ra_get_achievement_measured(const StormGrafxContext* ctx, uint32_t id, uint32_t* out_val, uint32_t* out_target);
STORM_GRAFX_API int  storm_grafx_ra_get_achievement_state(const StormGrafxContext* ctx, uint32_t id);
STORM_GRAFX_API int  storm_grafx_ra_serialize_progress(const StormGrafxContext* ctx, uint8_t* dst, int capacity);
STORM_GRAFX_API int  storm_grafx_ra_deserialize_progress(StormGrafxContext* ctx, const uint8_t* src, int size);
STORM_GRAFX_API int  storm_grafx_ra_build_login_request(const char* username, const char* password, const char* api_token,
                                                        char* out_url, int url_cap, char* out_post, int post_cap);
STORM_GRAFX_API int  storm_grafx_ra_build_start_session_request(const char* username, const char* api_token, uint32_t game_id,
                                                                const char* game_hash, int hardcore,
                                                                char* out_url, int url_cap, char* out_post, int post_cap);
STORM_GRAFX_API int  storm_grafx_ra_build_award_request(const char* username, const char* api_token, uint32_t achievement_id,
                                                        int hardcore, const char* game_hash,
                                                        char* out_url, int url_cap, char* out_post, int post_cap);
STORM_GRAFX_API int  storm_grafx_ra_build_lboard_request(const char* username, const char* api_token, uint32_t lboard_id,
                                                         int32_t score, const char* game_hash,
                                                         char* out_url, int url_cap, char* out_post, int post_cap);
STORM_GRAFX_API int  storm_grafx_ra_build_ping_request(const char* username, const char* api_token, uint32_t game_id,
                                                       const char* rich_presence, const char* game_hash, int hardcore,
                                                       char* out_url, int url_cap, char* out_post, int post_cap);


/* Step B2 Unified Netplay (Local / LAN / Internet / Local-over-Internet) & SIMD */
enum {
    STORM_NETPLAY_MODE_NONE             = 0,
    STORM_NETPLAY_MODE_LOCAL            = 1,
    STORM_NETPLAY_MODE_LAN_HOST         = 2,
    STORM_NETPLAY_MODE_LAN_CLIENT       = 3,
    STORM_NETPLAY_MODE_INTERNET_HOST    = 4,
    STORM_NETPLAY_MODE_INTERNET_CLIENT  = 5,
    STORM_NETPLAY_MODE_LOCAL_NET_HOST   = 6,
    STORM_NETPLAY_MODE_LOCAL_NET_CLIENT = 7,
};

typedef struct StormNetplayStatus {
    int32_t  mode;
    int32_t  active;
    int32_t  connected;
    int32_t  player_slot;
    int32_t  player_count;
    int32_t  ping_ms;
    uint64_t tx_packets;
    uint64_t rx_packets;
    char     room_code[64];
    char     status_text[64];
} StormNetplayStatus;

typedef struct StormNetplayLanRoom {
    char     host_ip[64];
    uint16_t port;
    char     room_name[64];
    char     emulator[32];
    char     game_title[128];
    int32_t  player_count;
} StormNetplayLanRoom;

typedef int (*StormNetplayRelaySendCallback)(const char* room_code,
                                             uint32_t frame,
                                             uint16_t channel,
                                             uint8_t player_slot,
                                             uint8_t flags,
                                             const uint8_t* payload,
                                             uint16_t payload_len,
                                             void* user_data);

STORM_GRAFX_API int  storm_grafx_netplay_start_local(StormGrafxContext* ctx, const char* game_title);
STORM_GRAFX_API int  storm_grafx_netplay_start_lan_host(StormGrafxContext* ctx, const char* game_title, const char* room_name, uint16_t tcp_port);
STORM_GRAFX_API int  storm_grafx_netplay_start_lan_client(StormGrafxContext* ctx, const char* host_ip, uint16_t tcp_port);
STORM_GRAFX_API int  storm_grafx_netplay_start_internet(StormGrafxContext* ctx, int mode, const char* room_code, int player_slot,
                                        const char* game_title, StormNetplayRelaySendCallback relay_cb, void* user_data);
STORM_GRAFX_API int  storm_grafx_netplay_discover_lan(StormNetplayLanRoom* out_rooms, int max_rooms, int timeout_ms);
STORM_GRAFX_API int  storm_grafx_netplay_push_relay_packet(StormGrafxContext* ctx, uint32_t frame, uint16_t channel, uint8_t player_slot,
                                           uint8_t flags, const uint8_t* payload, uint16_t payload_len);
STORM_GRAFX_API int  storm_grafx_netplay_get_status(const StormGrafxContext* ctx, StormNetplayStatus* out_status);
STORM_GRAFX_API void storm_grafx_netplay_stop(StormGrafxContext* ctx);
STORM_GRAFX_API int  storm_grafx_netplay_send_input(StormGrafxContext* ctx, uint32_t frame, uint8_t player_slot, uint32_t pad_mask);
STORM_GRAFX_API int  storm_grafx_netplay_poll_input(StormGrafxContext* ctx, uint32_t* out_frame, uint8_t* out_player_slot, uint32_t* out_pad_mask);
STORM_GRAFX_API int  storm_grafx_netplay_set_relay_info(StormGrafxContext* ctx, int player_count, int ping_ms);
STORM_GRAFX_API int  storm_grafx_netplay_drain_outbound(StormGrafxContext* ctx, uint32_t* out_frames, uint16_t* out_channels,
                                            uint8_t* out_slots, uint8_t* out_flags, uint32_t* out_masks, int max_count);

STORM_GRAFX_API const char* storm_grafx_b2_detect_simd(int* out_hw_simd);
STORM_GRAFX_API void storm_grafx_b2_swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, int use_simd);
STORM_GRAFX_API void storm_grafx_b2_upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, int use_simd);

#ifdef __cplusplus
}
#endif

#endif /* STORM_GRAFX_CORE_H */
