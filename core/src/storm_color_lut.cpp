#include "storm_internal.hpp"
#include "storm_compiler.hpp"
#include <algorithm>
#include <cstring>

namespace storm {

namespace {

inline uint8_t clamp_i32_u8(int32_t v) {
    if (v <= 0) return 0;
    if (v >= 255) return 255;
    return static_cast<uint8_t>(v);
}

inline uint32_t pack_rgb_fmt(uint8_t r, uint8_t g, uint8_t b, int pixel_format) {
    if (pixel_format == STORM_PIXEL_FORMAT_BGRA8888) {
        return 0xFF000000u | (static_cast<uint32_t>(r) << 16) |
               (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(b);
    }
    return 0xFF000000u | (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
}

inline uint32_t swap_rb_opaque(uint32_t rgba) {
    return 0xFF000000u | ((rgba & 0x00FF0000u) >> 16) | (rgba & 0x0000FF00u) | ((rgba & 0x000000FFu) << 16);
}

} // namespace

void VideoPostProcessor::reset() {
    prev_frame.clear();
    work_frame.clear();
    prev_w = 0;
    prev_h = 0;
    cached_cc_mode = -1;
    cached_platform = -1;
}

void VideoPostProcessor::update_color_cache(int mode, int platform) {
    if (cached_cc_mode == mode && cached_platform == platform) return;
    cached_cc_mode = mode;
    cached_platform = platform;

    if (mode == STORM_COLOR_CORRECTION_DISABLED) {
        color_identity = true;
        return;
    }
    color_identity = false;
    std::memset(mat, 0, sizeof(mat));
    std::memset(bias, 0, sizeof(bias));

    /* Integer Q8 fixed-point 3x3 matrix + Q8 bias */
    switch (mode) {
        case STORM_COLOR_CORRECTION_PCE_RGB:
            mat[0][0] = 264; mat[1][1] = 261; mat[2][2] = 259;
            break;
        case STORM_COLOR_CORRECTION_TG16_COMPOSITE:
            mat[0][0] = 266; mat[0][1] = 5;   mat[0][2] = -3;
            mat[1][0] = 3;   mat[1][1] = 253; mat[1][2] = 3;
            mat[2][0] = -5;  mat[2][1] = 8;   mat[2][2] = 246;
            break;
        case STORM_COLOR_CORRECTION_TURBOEXPRESS_LCD:
            mat[0][0] = 225; mat[0][1] = 20;  mat[0][2] = 10;
            mat[1][0] = 15;  mat[1][1] = 220; mat[1][2] = 15;
            mat[2][0] = 10;  mat[2][1] = 26;  mat[2][2] = 215;
            bias[0] = 6 * 256; bias[1] = 6 * 256; bias[2] = 4 * 256;
            break;
        case STORM_COLOR_CORRECTION_PC98_CRT:
            mat[0][0] = 271; mat[1][1] = 271; mat[2][2] = 266;
            bias[0] = (128 * 256) - (128 * 271);
            bias[1] = (129 * 256) - (128 * 271);
            bias[2] = (127 * 256) - (128 * 266);
            break;
        case STORM_COLOR_CORRECTION_PC6001_GREEN:
            /* luma = (77*r + 150*g + 29*b) >> 8 -> scaled per green P31 phosphor channel */
            mat[0][0] = 14;  mat[0][1] = 27;  mat[0][2] = 5;
            mat[1][0] = 81;  mat[1][1] = 158; mat[1][2] = 30;
            mat[2][0] = 18;  mat[2][1] = 36;  mat[2][2] = 7;
            bias[1] = 4 * 256;
            break;
        case STORM_COLOR_CORRECTION_PC98_AMBER:
            /* Warm P3 amber monochrome CRT phosphor (luma mapped to R=1.05, G=0.68, B=0.14) */
            mat[0][0] = 81;  mat[0][1] = 158; mat[0][2] = 30;
            mat[1][0] = 52;  mat[1][1] = 102; mat[1][2] = 20;
            mat[2][0] = 11;  mat[2][1] = 21;  mat[2][2] = 4;
            bias[0] = 4 * 256;
            bias[1] = 2 * 256;
            break;
        case STORM_COLOR_CORRECTION_MODERN_BOOST:
        default: {
            const int32_t b = (platform == STORM_PLATFORM_TURBOEXPRESS) ? 276 : 269;
            mat[0][0] = b; mat[1][1] = b; mat[2][2] = b;
            const int32_t off = (128 * 256) - (128 * b);
            bias[0] = off; bias[1] = off; bias[2] = off;
            break;
        }
    }
}

void VideoPostProcessor::process_frame(const uint32_t* src_rgba, int w, int h,
                                       int color_correction_mode,
                                       int ghosting_pct,
                                       int video_filter,
                                       int platform,
                                       uint32_t* dst, int dst_stride_px, int pixel_format) {
    if (!src_rgba || !dst || w <= 0 || h <= 0 || dst_stride_px < w) return;

    update_color_cache(color_correction_mode, platform);
    const bool use_scanlines = (video_filter == STORM_VIDEO_FILTER_CRT_SCANLINES);
    const bool use_lcd_grid = (video_filter == STORM_VIDEO_FILTER_LCD_GRID);
    const bool want_ghost = (ghosting_pct > 0);

    /* Fast path: no color correction, no ghosting, no scanlines/LCD grid */
    if (color_identity && !want_ghost && !use_scanlines && !use_lcd_grid) {
        if (pixel_format == STORM_PIXEL_FORMAT_RGBA8888) {
            if (dst_stride_px == w) {
                std::memcpy(dst, src_rgba, static_cast<size_t>(w) * static_cast<size_t>(h) * sizeof(uint32_t));
            } else {
                const size_t row_bytes = static_cast<size_t>(w) * sizeof(uint32_t);
                for (int y = 0; y < h; ++y) {
                    std::memcpy(dst + static_cast<size_t>(y) * dst_stride_px,
                                src_rgba + static_cast<size_t>(y) * w,
                                row_bytes);
                }
            }
        } else {
            if (dst_stride_px == w) {
                swizzle_rgba_to_bgra(src_rgba, dst, w * h, true);
            } else {
                for (int y = 0; y < h; ++y) {
                    swizzle_rgba_to_bgra(src_rgba + static_cast<size_t>(y) * w,
                                         dst + static_cast<size_t>(y) * dst_stride_px, w, true);
                }
            }
        }
        return;
    }

    const size_t total = static_cast<size_t>(w) * static_cast<size_t>(h);
    const bool do_ghost = want_ghost && (prev_w == w && prev_h == h && prev_frame.size() == total);
    const int32_t gw_q8 = do_ghost ? std::clamp((ghosting_pct * 256) / 100, 0, 218) : 0;
    const int32_t inv_gw_q8 = 256 - gw_q8;

    if (want_ghost) {
        work_frame.resize(total);
    }

    /* Single fused pass over rows: color matrix + LCD ghosting + scanline/LCD grid + pack */
    for (int y = 0; y < h; ++y) {
        const uint32_t* srow = src_rgba + static_cast<size_t>(y) * w;
        const uint32_t* prow = do_ghost ? (prev_frame.data() + static_cast<size_t>(y) * w) : nullptr;
        uint32_t* wrow = want_ghost ? (work_frame.data() + static_cast<size_t>(y) * w) : nullptr;
        uint32_t* drow = dst + static_cast<size_t>(y) * dst_stride_px;
        const bool scan_dark = use_scanlines && ((y & 1) == 1);
        const bool lcd_odd_row = use_lcd_grid && ((y & 1) == 1);

        for (int x = 0; x < w; ++x) {
            const uint32_t spx = srow[x];
            int32_t r = static_cast<int32_t>(spx & 0xFFu);
            int32_t g = static_cast<int32_t>((spx >> 8) & 0xFFu);
            int32_t b = static_cast<int32_t>((spx >> 16) & 0xFFu);

            if (!color_identity) {
                int32_t nr = (mat[0][0] * r + mat[0][1] * g + mat[0][2] * b + bias[0]) >> 8;
                int32_t ng = (mat[1][0] * r + mat[1][1] * g + mat[1][2] * b + bias[1]) >> 8;
                int32_t nb = (mat[2][0] * r + mat[2][1] * g + mat[2][2] * b + bias[2]) >> 8;
                r = std::clamp(nr, 0, 255);
                g = std::clamp(ng, 0, 255);
                b = std::clamp(nb, 0, 255);
            }

            if (prow) {
                const uint32_t ppx = prow[x];
                r = (r * inv_gw_q8 + static_cast<int32_t>(ppx & 0xFFu) * gw_q8) >> 8;
                g = (g * inv_gw_q8 + static_cast<int32_t>((ppx >> 8) & 0xFFu) * gw_q8) >> 8;
                b = (b * inv_gw_q8 + static_cast<int32_t>((ppx >> 16) & 0xFFu) * gw_q8) >> 8;
            }

            if (wrow) {
                wrow[x] = 0xFF000000u | (static_cast<uint32_t>(b) << 16) |
                          (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
            }

            if (scan_dark) {
                r = (r * 3) >> 2;
                g = (g * 3) >> 2;
                b = (b * 3) >> 2;
            } else if (lcd_odd_row && ((x & 1) == 1)) {
                r = (r * 4) / 5;
                g = (g * 4) / 5;
                b = (b * 4) / 5;
            }

            drow[x] = pack_rgb_fmt(static_cast<uint8_t>(r), static_cast<uint8_t>(g), static_cast<uint8_t>(b), pixel_format);
        }
    }

    if (want_ghost) {
        std::swap(prev_frame, work_frame);
        prev_w = w;
        prev_h = h;
    } else if (!prev_frame.empty()) {
        prev_w = 0;
        prev_h = 0;
    }
}

} // namespace storm
