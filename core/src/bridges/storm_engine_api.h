#ifndef STORM_ENGINE_API_H
#define STORM_ENGINE_API_H

#include "storm_grafx_core.h"
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct StormEngineInstance StormEngineInstance;

typedef struct StormEngineCallbacks {
    void (*on_video_frame)(void* user, const uint32_t* rgba, int width, int height, float fps);
    void (*on_audio_frames)(void* user, const int16_t* stereo_pcm, int frames, double sample_rate);
} StormEngineCallbacks;

typedef struct StormEngineVTable {
    int engine_id;
    const char* name;

    StormEngineInstance* (*create)(const StormEngineCallbacks* cb, void* user);
    void (*destroy)(StormEngineInstance* inst);
    void (*configure)(StormEngineInstance* inst, const StormGrafxConfig* cfg, int platform);
    int (*load_media)(StormEngineInstance* inst, int platform, const char* file_path,
                      const uint8_t* buffer, size_t buffer_size, const char* bios_dir,
                      char* out_err, int err_cap);
    void (*unload_media)(StormEngineInstance* inst);
    void (*reset)(StormEngineInstance* inst);
    int (*run_frame)(StormEngineInstance* inst);
    void (*set_keys)(StormEngineInstance* inst, int port, uint32_t mask);
    void (*set_analog)(StormEngineInstance* inst, int16_t lx, int16_t ly, int16_t rx, int16_t ry);
    void (*set_mouse_enabled)(StormEngineInstance* inst, int enabled);
    void (*send_key)(StormEngineInstance* inst, int nec_scancode, int pressed);
    void (*send_mouse)(StormEngineInstance* inst, int dx, int dy, uint32_t buttons);
    int (*swap_media)(StormEngineInstance* inst, int slot, const char* path);
    size_t (*serialize_size)(StormEngineInstance* inst);
    int (*serialize)(StormEngineInstance* inst, void* dst, size_t cap, size_t* out_size);
    int (*unserialize)(StormEngineInstance* inst, const void* src, size_t size);
    size_t (*read_memory)(StormEngineInstance* inst, int region, uint32_t addr, uint8_t* dst, size_t len);
    int (*write_memory)(StormEngineInstance* inst, int region, uint32_t addr, const uint8_t* src, size_t len);
    int (*get_sram)(StormEngineInstance* inst, const uint8_t** out_ptr, size_t* out_size);
    int (*set_sram)(StormEngineInstance* inst, const uint8_t* data, size_t size);
    void (*clear_cheats)(StormEngineInstance* inst);
    int (*add_cheat)(StormEngineInstance* inst, uint32_t addr, uint32_t val, const char* code);
    void (*get_compiler_stats)(StormEngineInstance* inst, StormCompilerStats* out_stats);
    size_t (*get_memory_size)(StormEngineInstance* inst, int region);
    void (*set_overclock)(StormEngineInstance* inst, int cpu_overclock_pct);
    void (*set_turbo_speed)(StormEngineInstance* inst, int port, int speed_i, int speed_ii);
    void (*set_keyboard_layout)(StormEngineInstance* inst, int layout_us);
} StormEngineVTable;

typedef const StormEngineVTable* (*StormEngineEntryFn)(void);

#if defined(_WIN32)
  #define STORM_ENGINE_EXPORT __declspec(dllexport)
#else
  #define STORM_ENGINE_EXPORT __attribute__((visibility("default")))
#endif

/* Direct static entrypoints compiled directly inside storm_grafx_core */
const StormEngineVTable* storm_get_geargrafx_engine(void);
const StormEngineVTable* storm_get_pc6001_engine(void);
STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_pce_entry(void);
STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_pcfx_entry(void);
STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_q88_entry(void);
STORM_ENGINE_EXPORT const StormEngineVTable* storm_engine_np2_entry(void);

#ifdef __cplusplus
}
#endif

#endif /* STORM_ENGINE_API_H */
