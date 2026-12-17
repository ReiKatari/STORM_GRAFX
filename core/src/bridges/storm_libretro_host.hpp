#ifndef STORM_LIBRETRO_HOST_HPP
#define STORM_LIBRETRO_HOST_HPP

#include "storm_engine_api.h"
#include "../storm_compiler.hpp"
#include "libretro.h"

#include <algorithm>
#include <cstring>
#include <string>
#include <unordered_map>
#include <vector>
#include <cstdarg>
#include <cstdio>
#ifdef __ANDROID__
#include <android/log.h>
#endif

namespace storm_lr {

struct HostState {
    static constexpr int kMaxPorts = 5;

    StormEngineCallbacks cb{};
    void* user = nullptr;
    StormGrafxConfig cfg{};
    int platform = STORM_PLATFORM_NONE;

    std::string system_dir;
    std::string save_dir;
    std::unordered_map<std::string, std::string> options;
    bool options_dirty = true;

    unsigned pixel_format = RETRO_PIXEL_FORMAT_XRGB8888;
    float fps = 59.94f;
    double sample_rate = 44100.0;

    /* 5-player Multitap gamepad state + per-port 3-pos turbo switches */
    uint32_t joy_masks[kMaxPorts] = {0, 0, 0, 0, 0};
    int turbo_speed_i[kMaxPorts] = {0, 0, 0, 0, 0};
    int turbo_speed_ii[kMaxPorts] = {0, 0, 0, 0, 0};
    /* Beetle PCE maps JOYPAD_Y -> III and JOYPAD_X -> IV (opposite of Beetle PC-FX). */
    bool swap_xy_for_pce = false;

    int16_t analog_lx = 0;
    int16_t analog_ly = 0;
    int16_t analog_rx = 0;
    int16_t analog_ry = 0;
    bool mouse_enabled = false;
    bool key_state[RETROK_LAST] = {};
    int mouse_dx = 0;
    int mouse_dy = 0;
    int16_t polled_mouse_dx = 0;
    int16_t polled_mouse_dy = 0;
    uint32_t mouse_buttons = 0;
    uint64_t frame_count = 0;

    std::vector<uint32_t> frame_rgba;
    int frame_w = 256;
    int frame_h = 224;
    std::vector<int16_t> audio_pcm;

    bool supports_no_game = false;
    bool loaded = false;
    struct retro_disk_control_callback disk_cb{};
    bool has_disk_cb = false;
    struct retro_keyboard_callback kbd_cb{};
    bool has_kbd_cb = false;
};

inline HostState*& active_host() {
    static thread_local HostState* g = nullptr;
    return g;
}

inline void convert_video_to_rgba(HostState* st, const void* data, unsigned w, unsigned h, size_t pitch) {
    if (!st || !data || w == 0 || h == 0) return;
    st->frame_w = static_cast<int>(w);
    st->frame_h = static_cast<int>(h);
    st->frame_rgba.resize(static_cast<size_t>(w) * h);
    const auto* src_bytes = static_cast<const uint8_t*>(data);

    if (st->pixel_format == RETRO_PIXEL_FORMAT_XRGB8888) {
        /* SIMD-accelerated XRGB8888 -> RGBA8888 (AVX2 / NEON / SSE2) */
        storm::blit_xrgb8888_to_rgba(src_bytes, pitch, st->frame_rgba.data(),
                                     static_cast<int>(w), static_cast<int>(h), true);
    } else if (st->pixel_format == RETRO_PIXEL_FORMAT_RGB565) {
        for (unsigned y = 0; y < h; ++y) {
            const auto* row = reinterpret_cast<const uint16_t*>(src_bytes + y * pitch);
            uint32_t* dst = st->frame_rgba.data() + static_cast<size_t>(y) * w;
            for (unsigned x = 0; x < w; ++x) {
                uint16_t px = row[x];
                uint8_t r = static_cast<uint8_t>(((px >> 11) & 0x1Fu) * 255u / 31u);
                uint8_t g = static_cast<uint8_t>(((px >> 5) & 0x3Fu) * 255u / 63u);
                uint8_t b = static_cast<uint8_t>((px & 0x1Fu) * 255u / 31u);
                dst[x] = (0xFFu << 24) | (static_cast<uint32_t>(b) << 16) |
                         (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
            }
        }
    } else {
        /* 0RGB1555 */
        for (unsigned y = 0; y < h; ++y) {
            const auto* row = reinterpret_cast<const uint16_t*>(src_bytes + y * pitch);
            uint32_t* dst = st->frame_rgba.data() + static_cast<size_t>(y) * w;
            for (unsigned x = 0; x < w; ++x) {
                uint16_t px = row[x];
                uint8_t r = static_cast<uint8_t>(((px >> 10) & 0x1Fu) * 255u / 31u);
                uint8_t g = static_cast<uint8_t>(((px >> 5) & 0x1Fu) * 255u / 31u);
                uint8_t b = static_cast<uint8_t>((px & 0x1Fu) * 255u / 31u);
                dst[x] = (0xFFu << 24) | (static_cast<uint32_t>(b) << 16) |
                         (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
            }
        }
    }
}

inline void lr_log_printf(enum retro_log_level level, const char* fmt, ...) {
#ifdef __ANDROID__
    if (level >= RETRO_LOG_INFO && fmt) {
        char buf[512];
        va_list ap;
        va_start(ap, fmt);
        std::vsnprintf(buf, sizeof(buf), fmt, ap);
        va_end(ap);
        int prio = (level >= RETRO_LOG_ERROR) ? ANDROID_LOG_ERROR :
                   (level == RETRO_LOG_WARN) ? ANDROID_LOG_WARN : ANDROID_LOG_INFO;
        __android_log_print(prio, "StormGrafxLR", "%s", buf);
    }
#else
    (void)level; (void)fmt;
#endif
}

inline bool lr_environment(unsigned cmd, void* data) {
    HostState* st = active_host();
    if (!st) return false;
    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            if (!data) return false;
            unsigned fmt = *static_cast<unsigned*>(data);
            if (fmt == RETRO_PIXEL_FORMAT_XRGB8888 || fmt == RETRO_PIXEL_FORMAT_RGB565 || fmt == RETRO_PIXEL_FORMAT_0RGB1555) {
                st->pixel_format = fmt;
                return true;
            }
            return false;
        }
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_CORE_ASSETS_DIRECTORY:
            if (data) *static_cast<const char**>(data) = st->system_dir.empty() ? "." : st->system_dir.c_str();
            return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (data) *static_cast<const char**>(data) = st->save_dir.empty() ? "." : st->save_dir.c_str();
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            auto* var = static_cast<struct retro_variable*>(data);
            if (!var || !var->key) return false;
            auto it = st->options.find(var->key);
            if (it != st->options.end()) {
                var->value = it->second.c_str();
                return true;
            }
            var->value = nullptr;
            return false;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            if (data) {
                *static_cast<bool*>(data) = st->options_dirty;
                st->options_dirty = false;
            }
            return true;
        case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
            if (data) st->supports_no_game = *static_cast<bool*>(data);
            return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (data) static_cast<struct retro_log_callback*>(data)->log = lr_log_printf;
            return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) *static_cast<bool*>(data) = true;
            return true;
#ifdef RETRO_ENVIRONMENT_GET_INPUT_BITMASKS
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return true;
#endif
        case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE:
            if (data) *static_cast<int*>(data) = 3;
            return true;
#ifdef RETRO_ENVIRONMENT_GET_DISK_CONTROL_INTERFACE_VERSION
        case RETRO_ENVIRONMENT_GET_DISK_CONTROL_INTERFACE_VERSION:
            if (data) *static_cast<unsigned*>(data) = 1;
            return true;
#endif
#ifdef RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
            if (data) {
                const auto* ext = static_cast<const struct retro_disk_control_ext_callback*>(data);
                st->disk_cb.set_eject_state = ext->set_eject_state;
                st->disk_cb.get_eject_state = ext->get_eject_state;
                st->disk_cb.get_image_index = ext->get_image_index;
                st->disk_cb.set_image_index = ext->set_image_index;
                st->disk_cb.get_num_images = ext->get_num_images;
                st->disk_cb.replace_image_index = ext->replace_image_index;
                st->disk_cb.add_image_index = ext->add_image_index;
                st->has_disk_cb = true;
            }
            return true;
#endif
        case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
            if (data) {
                st->disk_cb = *static_cast<struct retro_disk_control_callback*>(data);
                st->has_disk_cb = true;
            }
            return true;
        case RETRO_ENVIRONMENT_SET_KEYBOARD_CALLBACK:
            if (data) {
                st->kbd_cb = *static_cast<struct retro_keyboard_callback*>(data);
                st->has_kbd_cb = true;
            }
            return true;
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            auto* geom = static_cast<struct retro_game_geometry*>(data);
            if (geom && geom->base_width > 0 && geom->base_height > 0) {
                st->frame_w = static_cast<int>(geom->base_width);
                st->frame_h = static_cast<int>(geom->base_height);
            }
            return true;
        }
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO: {
            auto* av = static_cast<struct retro_system_av_info*>(data);
            if (av) {
                if (av->timing.fps > 1.0) st->fps = static_cast<float>(av->timing.fps);
                if (av->timing.sample_rate > 1000.0) st->sample_rate = av->timing.sample_rate;
                if (av->geometry.base_width > 0) st->frame_w = static_cast<int>(av->geometry.base_width);
                if (av->geometry.base_height > 0) st->frame_h = static_cast<int>(av->geometry.base_height);
            }
            return true;
        }
#ifdef RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            if (data) *static_cast<unsigned*>(data) = 1;
            return true;
#endif
        case RETRO_ENVIRONMENT_SET_VARIABLES:
#ifdef RETRO_ENVIRONMENT_SET_CORE_OPTIONS
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
#endif
#ifdef RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL:
#endif
#ifdef RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
#endif
#ifdef RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL:
#endif
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
#ifdef RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
#endif
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
#ifdef RETRO_ENVIRONMENT_SET_SERIALIZATION_QUIRKS
        case RETRO_ENVIRONMENT_SET_SERIALIZATION_QUIRKS:
#endif
            return true;
        default:
            return false;
    }
}

inline void lr_video_refresh(const void* data, unsigned width, unsigned height, size_t pitch) {
    HostState* st = active_host();
    if (!st || !data) return;
    convert_video_to_rgba(st, data, width, height, pitch);
}

inline void lr_audio_sample(int16_t left, int16_t right) {
    HostState* st = active_host();
    if (!st) return;
    st->audio_pcm.push_back(left);
    st->audio_pcm.push_back(right);
}

inline size_t lr_audio_sample_batch(const int16_t* data, size_t frames) {
    HostState* st = active_host();
    if (!st || !data || frames == 0) return frames;
    st->audio_pcm.insert(st->audio_pcm.end(), data, data + frames * 2);
    return frames;
}

inline void lr_input_poll(void) {
    HostState* st = active_host();
    if (!st) return;
    ++st->frame_count;
    int dx = std::clamp(st->mouse_dx, -32767, 32767);
    int dy = std::clamp(st->mouse_dy, -32767, 32767);
    st->polled_mouse_dx = static_cast<int16_t>(dx);
    st->polled_mouse_dy = static_cast<int16_t>(dy);
    st->mouse_dx -= dx;
    st->mouse_dy -= dy;
}

/* Modulate I/II ONLY when actually held, supporting 3-position OFF / MED (~7.5Hz) / HIGH (~15Hz) */
inline uint32_t apply_nec_turbo_modulation(uint32_t raw_mask, uint64_t frame_count,
                                           int explicit_speed_i, int explicit_speed_ii) {
    uint32_t m = raw_mask;
    int spd_i = explicit_speed_i;
    if (spd_i <= 0) {
        if (m & STORM_KEY_TURBO_I) spd_i = STORM_TURBO_HIGH;
        else if (m & STORM_KEY_TURBO_I_MED) spd_i = STORM_TURBO_MED;
    }
    int spd_ii = explicit_speed_ii;
    if (spd_ii <= 0) {
        if (m & STORM_KEY_TURBO_II) spd_ii = STORM_TURBO_HIGH;
        else if (m & STORM_KEY_TURBO_II_MED) spd_ii = STORM_TURBO_MED;
    }

    if ((m & STORM_KEY_I) && spd_i > STORM_TURBO_OFF) {
        const bool pulse_on = (spd_i >= STORM_TURBO_HIGH)
            ? ((frame_count & 2u) == 0u)   /* ~15 Hz at 60 fps */
            : ((frame_count & 4u) == 0u);  /* ~7.5 Hz at 60 fps */
        if (!pulse_on) m &= ~STORM_KEY_I;
    }
    if ((m & STORM_KEY_II) && spd_ii > STORM_TURBO_OFF) {
        const bool pulse_on = (spd_ii >= STORM_TURBO_HIGH)
            ? ((frame_count & 2u) == 0u)
            : ((frame_count & 4u) == 0u);
        if (!pulse_on) m &= ~STORM_KEY_II;
    }
    return m;
}

inline int16_t lr_input_state(unsigned port, unsigned device, unsigned index, unsigned id) {
    HostState* st = active_host();
    if (!st) return 0;

    if (device == RETRO_DEVICE_KEYBOARD) {
        return (id < RETROK_LAST && st->key_state[id]) ? 1 : 0;
    }

    if (device == RETRO_DEVICE_MOUSE) {
        if (id == RETRO_DEVICE_ID_MOUSE_X) return st->polled_mouse_dx;
        if (id == RETRO_DEVICE_ID_MOUSE_Y) return st->polled_mouse_dy;
        if (id == RETRO_DEVICE_ID_MOUSE_LEFT) return (st->mouse_buttons & 1u) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_RIGHT) return (st->mouse_buttons & 2u) ? 1 : 0;
        if (id == RETRO_DEVICE_ID_MOUSE_MIDDLE) return (st->mouse_buttons & 4u) ? 1 : 0;
        return 0;
    }

    if (device == RETRO_DEVICE_ANALOG && port == 0) {
        if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) {
            if (id == RETRO_DEVICE_ID_ANALOG_X) return st->analog_lx;
            if (id == RETRO_DEVICE_ID_ANALOG_Y) return st->analog_ly;
        } else if (index == RETRO_DEVICE_INDEX_ANALOG_RIGHT) {
            if (id == RETRO_DEVICE_ID_ANALOG_X) return st->analog_rx;
            if (id == RETRO_DEVICE_ID_ANALOG_Y) return st->analog_ry;
        }
        return 0;
    }

    if (device == RETRO_DEVICE_JOYPAD && port < static_cast<unsigned>(HostState::kMaxPorts)) {
        const uint32_t m = apply_nec_turbo_modulation(
            st->joy_masks[port], st->frame_count,
            st->turbo_speed_i[port], st->turbo_speed_ii[port]);
        const unsigned btn_iii_id = st->swap_xy_for_pce ? RETRO_DEVICE_ID_JOYPAD_Y : RETRO_DEVICE_ID_JOYPAD_X;
        const unsigned btn_iv_id  = st->swap_xy_for_pce ? RETRO_DEVICE_ID_JOYPAD_X : RETRO_DEVICE_ID_JOYPAD_Y;

#ifdef RETRO_DEVICE_ID_JOYPAD_MASK
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) {
            int16_t bits = 0;
            if (m & STORM_KEY_UP)     bits |= (1 << RETRO_DEVICE_ID_JOYPAD_UP);
            if (m & STORM_KEY_DOWN)   bits |= (1 << RETRO_DEVICE_ID_JOYPAD_DOWN);
            if (m & STORM_KEY_LEFT)   bits |= (1 << RETRO_DEVICE_ID_JOYPAD_LEFT);
            if (m & STORM_KEY_RIGHT)  bits |= (1 << RETRO_DEVICE_ID_JOYPAD_RIGHT);
            if (m & STORM_KEY_I)      bits |= (1 << RETRO_DEVICE_ID_JOYPAD_A);
            if (m & STORM_KEY_II)     bits |= (1 << RETRO_DEVICE_ID_JOYPAD_B);
            if (m & STORM_KEY_III)    bits |= (1 << btn_iii_id);
            if (m & STORM_KEY_IV)     bits |= (1 << btn_iv_id);
            if (m & STORM_KEY_V)      bits |= (1 << RETRO_DEVICE_ID_JOYPAD_L);
            if (m & STORM_KEY_VI)     bits |= (1 << RETRO_DEVICE_ID_JOYPAD_R);
            if (m & STORM_KEY_RUN)    bits |= (1 << RETRO_DEVICE_ID_JOYPAD_START);
            if (m & STORM_KEY_SELECT) bits |= (1 << RETRO_DEVICE_ID_JOYPAD_SELECT);
            if (m & STORM_KEY_MODE_A) bits |= (1 << RETRO_DEVICE_ID_JOYPAD_L2);
            if (m & STORM_KEY_MODE_B) bits |= (1 << RETRO_DEVICE_ID_JOYPAD_R2);
            return bits;
        }
#endif
        switch (id) {
            case RETRO_DEVICE_ID_JOYPAD_UP:     return (m & STORM_KEY_UP) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_DOWN:   return (m & STORM_KEY_DOWN) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_LEFT:   return (m & STORM_KEY_LEFT) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_RIGHT:  return (m & STORM_KEY_RIGHT) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_A:      return (m & STORM_KEY_I) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_B:      return (m & STORM_KEY_II) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_X:      return (m & (st->swap_xy_for_pce ? STORM_KEY_IV : STORM_KEY_III)) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_Y:      return (m & (st->swap_xy_for_pce ? STORM_KEY_III : STORM_KEY_IV)) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_L:      return (m & STORM_KEY_V) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_R:      return (m & STORM_KEY_VI) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_START:  return (m & STORM_KEY_RUN) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_SELECT: return (m & STORM_KEY_SELECT) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_L2:     return (m & STORM_KEY_MODE_A) ? 1 : 0;
            case RETRO_DEVICE_ID_JOYPAD_R2:     return (m & STORM_KEY_MODE_B) ? 1 : 0;
            default: return 0;
        }
    }
    return 0;
}

inline unsigned map_nec_to_retro_key(int nec_scancode) {
    switch (nec_scancode) {
        case STORM_NEC_KEY_ESC:       return RETROK_ESCAPE;
        case STORM_NEC_KEY_RETURN:    return RETROK_RETURN;
        case STORM_NEC_KEY_SPACE:     return RETROK_SPACE;
        case STORM_NEC_KEY_BACKSPACE: return RETROK_BACKSPACE;
        case STORM_NEC_KEY_TAB:       return RETROK_TAB;
        case STORM_NEC_KEY_SHIFT:     return RETROK_LSHIFT;
        case STORM_NEC_KEY_CTRL:      return RETROK_LCTRL;
        case STORM_NEC_KEY_GRAPH:     return RETROK_LALT;
        case STORM_NEC_KEY_STOP:      return RETROK_BREAK;
        case STORM_NEC_KEY_HELP:      return RETROK_END;
        case STORM_NEC_KEY_KANA:      return RETROK_LSUPER;
        case STORM_NEC_KEY_UP:        return RETROK_UP;
        case STORM_NEC_KEY_DOWN:      return RETROK_DOWN;
        case STORM_NEC_KEY_LEFT:      return RETROK_LEFT;
        case STORM_NEC_KEY_RIGHT:     return RETROK_RIGHT;
        case STORM_NEC_KEY_DEL:       return RETROK_DELETE;
        case STORM_NEC_KEY_INS:       return RETROK_INSERT;
        case STORM_NEC_KEY_HOME_CLR:  return RETROK_HOME;
        case STORM_NEC_KEY_ROLL_UP:   return RETROK_PAGEDOWN;
        case STORM_NEC_KEY_ROLL_DOWN: return RETROK_PAGEUP;
        case STORM_NEC_KEY_COPY:      return RETROK_PRINT;
        case STORM_NEC_KEY_XFER:      return RETROK_RALT;
        case STORM_NEC_KEY_NFER:      return RETROK_RCTRL;
        case STORM_NEC_KEY_CAPS:      return RETROK_CAPSLOCK;
        case STORM_NEC_KEY_XF1:       return RETROK_F11;
        case STORM_NEC_KEY_XF2:       return RETROK_F12;
        case STORM_NEC_KEY_XF3:       return RETROK_F13;
        case STORM_NEC_KEY_XF4:       return RETROK_F14;
        case STORM_NEC_KEY_XF5:       return RETROK_F15;
        case STORM_NEC_KEY_KP_ENTER:  return RETROK_KP_ENTER;
        case STORM_NEC_KEY_KP_PLUS:   return RETROK_KP_PLUS;
        case STORM_NEC_KEY_KP_MINUS:  return RETROK_KP_MINUS;
        case STORM_NEC_KEY_KP_MUL:    return RETROK_KP_MULTIPLY;
        case STORM_NEC_KEY_KP_DIV:    return RETROK_KP_DIVIDE;
        case STORM_NEC_KEY_KP_DOT:    return RETROK_KP_PERIOD;
        default: break;
    }
    if (nec_scancode >= STORM_NEC_KEY_F1 && nec_scancode <= STORM_NEC_KEY_F10) {
        return static_cast<unsigned>(RETROK_F1 + (nec_scancode - STORM_NEC_KEY_F1));
    }
    if (nec_scancode >= STORM_NEC_KEY_KP_0 && nec_scancode <= STORM_NEC_KEY_KP_9) {
        return static_cast<unsigned>(RETROK_KP0 + (nec_scancode - STORM_NEC_KEY_KP_0));
    }
    if (nec_scancode >= STORM_NEC_KEY_ASCII_BASE) {
        int ch = nec_scancode - STORM_NEC_KEY_ASCII_BASE;
        if (ch >= 'A' && ch <= 'Z') ch = ch - 'A' + 'a';
        if (ch >= 32 && ch < 127) return static_cast<unsigned>(ch);
    }
    return RETROK_UNKNOWN;
}

inline void send_nec_key(HostState* st, int nec_scancode, int pressed) {
    if (!st) return;
    unsigned rk = map_nec_to_retro_key(nec_scancode);
    if (rk < RETROK_LAST) {
        st->key_state[rk] = (pressed != 0);
        if (st->has_kbd_cb && st->kbd_cb.callback) {
            uint32_t ch = 0;
            if (nec_scancode >= STORM_NEC_KEY_ASCII_BASE) {
                ch = static_cast<uint32_t>(nec_scancode - STORM_NEC_KEY_ASCII_BASE);
            }
            st->kbd_cb.callback(pressed != 0, rk, ch, 0);
        }
    }
}

inline int swap_disc_media(HostState* st, int slot, const char* path) {
    if (!st || !st->has_disk_cb) return STORM_ERR_NOT_LOADED;
    const unsigned target_idx = static_cast<unsigned>(std::max(0, slot));
    bool ok = false;

    if (st->disk_cb.set_eject_state) st->disk_cb.set_eject_state(true);

    if (path && path[0] && st->disk_cb.replace_image_index) {
        if (st->disk_cb.get_num_images && st->disk_cb.add_image_index) {
            while (st->disk_cb.get_num_images() <= target_idx) {
                if (!st->disk_cb.add_image_index()) break;
            }
        }
        struct retro_game_info gi{};
        gi.path = path;
        ok = st->disk_cb.replace_image_index(target_idx, &gi);
        if (ok && st->disk_cb.set_image_index) {
            st->disk_cb.set_image_index(target_idx);
        }
    } else if (st->disk_cb.set_image_index) {
        ok = st->disk_cb.set_image_index(target_idx);
    }

    if (st->disk_cb.set_eject_state) st->disk_cb.set_eject_state(false);
    return ok ? STORM_OK : STORM_ERR_LOAD_FAILED;
}

} // namespace storm_lr

#endif /* STORM_LIBRETRO_HOST_HPP */
