#include "storm_internal.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace storm {

namespace {

inline uint8_t clamp_u8(float v) {
    if (v <= 0.0f) return 0;
    if (v >= 255.0f) return 255;
    return static_cast<uint8_t>(v + 0.5f);
}

inline uint32_t pack_px(uint8_t r, uint8_t g, uint8_t b, int pixel_format) {
    if (pixel_format == STORM_PIXEL_FORMAT_BGRA8888) {
        return (0xFFu << 24) | (static_cast<uint32_t>(r) << 16) |
               (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(b);
    }
    return (0xFFu << 24) | (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
}

inline void unpack_rgba(uint32_t px, uint8_t& r, uint8_t& g, uint8_t& b) {
    r = static_cast<uint8_t>(px & 0xFFu);
    g = static_cast<uint8_t>((px >> 8) & 0xFFu);
    b = static_cast<uint8_t>((px >> 16) & 0xFFu);
}

void apply_nec_color_profile(uint8_t& r, uint8_t& g, uint8_t& b, int mode, int platform) {
    if (mode == STORM_COLOR_CORRECTION_DISABLED) return;

    float fr = static_cast<float>(r);
    float fg = static_cast<float>(g);
    float fb = static_cast<float>(b);

    switch (mode) {
        case STORM_COLOR_CORRECTION_PCE_RGB: {
            /* Rich HuC6260 RGB monitor curve */
            fr = std::min(255.0f, fr * 1.03f);
            fg = std::min(255.0f, fg * 1.02f);
            fb = std::min(255.0f, fb * 1.01f);
            break;
        }
        case STORM_COLOR_CORRECTION_TG16_COMPOSITE: {
            /* Warm NTSC composite phosphor matrix */
            float nr = 1.04f * fr + 0.02f * fg - 0.01f * fb;
            float ng = 0.01f * fr + 0.99f * fg + 0.01f * fb;
            float nb = -0.02f * fr + 0.03f * fg + 0.96f * fb;
            fr = nr; fg = ng; fb = nb;
            break;
        }
        case STORM_COLOR_CORRECTION_TURBOEXPRESS_LCD: {
            /* TurboExpress / PC Engine GT passive TFT LCD response */
            float nr = 0.88f * fr + 0.08f * fg + 0.04f * fb;
            float ng = 0.06f * fr + 0.86f * fg + 0.06f * fb;
            float nb = 0.04f * fr + 0.10f * fg + 0.84f * fb;
            fr = nr + 6.0f; fg = ng + 6.0f; fb = nb + 4.0f;
            break;
        }
        case STORM_COLOR_CORRECTION_PC98_CRT: {
            /* NEC PC-KD854 / PC-98 CRT phosphor warmth & crisp contrast */
            fr = (fr - 128.0f) * 1.06f + 128.0f;
            fg = (fg - 128.0f) * 1.06f + 129.0f;
            fb = (fb - 128.0f) * 1.04f + 127.0f;
            break;
        }
        case STORM_COLOR_CORRECTION_PC6001_GREEN: {
            /* Classic NEC PC-6001 green monochrome CRT simulation */
            float luma = 0.299f * fr + 0.587f * fg + 0.114f * fb;
            fr = luma * 0.18f;
            fg = std::min(255.0f, luma * 1.05f + 4.0f);
            fb = luma * 0.24f;
            break;
        }
        case STORM_COLOR_CORRECTION_MODERN_BOOST:
        default: {
            float boost = (platform == STORM_PLATFORM_TURBOEXPRESS) ? 1.08f : 1.05f;
            fr = (fr - 128.0f) * boost + 128.0f;
            fg = (fg - 128.0f) * boost + 128.0f;
            fb = (fb - 128.0f) * boost + 128.0f;
            break;
        }
    }

    r = clamp_u8(fr);
    g = clamp_u8(fg);
    b = clamp_u8(fb);
}

inline uint8_t blend_u8(uint8_t a, uint8_t b, float w) {
    return clamp_u8(static_cast<float>(a) * (1.0f - w) + static_cast<float>(b) * w);
}

} // namespace

void VideoPostProcessor::reset() {
    prev_frame.clear();
    work_frame.clear();
    prev_w = 0;
    prev_h = 0;
}

void VideoPostProcessor::process_frame(const uint32_t* src_rgba, int w, int h,
                                       int color_correction_mode,
                                       int ghosting_pct,
                                       int video_filter,
                                       int platform,
                                       uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!src_rgba || !dst || w <= 0 || h <= 0 || dst_stride_px < w) return;

    const size_t total = static_cast<size_t>(w) * static_cast<size_t>(h);
    work_frame.resize(total);

    const bool do_ghost = (ghosting_pct > 0) && (prev_w == w && prev_h == h && prev_frame.size() == total);
    const float ghost_w = do_ghost ? std::clamp(static_cast<float>(ghosting_pct) / 100.0f, 0.0f, 0.85f) : 0.0f;

    for (size_t i = 0; i < total; ++i) {
        uint8_t r, g, b;
        unpack_rgba(src_rgba[i], r, g, b);
        apply_nec_color_profile(r, g, b, color_correction_mode, platform);
        if (do_ghost) {
            uint8_t pr, pg, pb;
            unpack_rgba(prev_frame[i], pr, pg, pb);
            r = blend_u8(r, pr, ghost_w);
            g = blend_u8(g, pg, ghost_w);
            b = blend_u8(b, pb, ghost_w);
        }
        work_frame[i] = (0xFFu << 24) | (static_cast<uint32_t>(b) << 16) |
                        (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
    }

    prev_frame = work_frame;
    prev_w = w;
    prev_h = h;

    for (int y = 0; y < h; ++y) {
        uint32_t* row = dst + static_cast<size_t>(y) * static_cast<size_t>(dst_stride_px);
        const uint32_t* srow = work_frame.data() + static_cast<size_t>(y) * static_cast<size_t>(w);
        const bool scan_dark = (video_filter == STORM_VIDEO_FILTER_CRT_SCANLINES) && ((y & 1) == 1);
        for (int x = 0; x < w; ++x) {
            uint8_t r, g, b;
            unpack_rgba(srow[x], r, g, b);
            if (scan_dark) {
                r = static_cast<uint8_t>((r * 3) / 4);
                g = static_cast<uint8_t>((g * 3) / 4);
                b = static_cast<uint8_t>((b * 3) / 4);
            } else if (video_filter == STORM_VIDEO_FILTER_LCD_GRID && ((x & 1) == 1 && (y & 1) == 1)) {
                r = static_cast<uint8_t>((r * 4) / 5);
                g = static_cast<uint8_t>((g * 4) / 5);
                b = static_cast<uint8_t>((b * 4) / 5);
            }
            row[x] = pack_px(r, g, b, pixel_format);
        }
    }
}

} // namespace storm
