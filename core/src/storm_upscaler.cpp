#include "storm_internal.hpp"
#if defined(__AVX2__)
#include <immintrin.h>
#elif defined(__ARM_NEON) || defined(__aarch64__)
#include <arm_neon.h>
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
#include <emmintrin.h>
#endif
#include <algorithm>
#include <cstdint>
#include <cstring>

namespace storm {

namespace {

inline int y_luma(uint32_t c) {
    int r = c & 0xFF;
    int g = (c >> 8) & 0xFF;
    int b = (c >> 16) & 0xFF;
    return (r * 306 + g * 601 + b * 117) >> 10;
}

inline int color_dist(uint32_t a, uint32_t b) {
    if (a == b) return 0;
    int dr = static_cast<int>(a & 0xFF) - static_cast<int>(b & 0xFF);
    int dg = static_cast<int>((a >> 8) & 0xFF) - static_cast<int>((b >> 8) & 0xFF);
    int db = static_cast<int>((a >> 16) & 0xFF) - static_cast<int>((b >> 16) & 0xFF);
    int dy = (dr * 306 + dg * 601 + db * 117) >> 10;
    int dcb = (db - dy) >> 1;
    int dcr = (dr - dy) >> 1;
    return std::abs(dy) * 4 + std::abs(dcb) * 2 + std::abs(dcr) * 2;
}

inline bool similar(uint32_t a, uint32_t b, int thresh = 68) {
    return (a == b) || (color_dist(a, b) <= thresh);
}

inline uint32_t blend_rgba(uint32_t a, uint32_t b, int w_b_256) {
    if (a == b || w_b_256 <= 0) return a;
    if (w_b_256 >= 256) return b;
    int w_a = 256 - w_b_256;
    uint32_t r = (((a & 0xFF) * w_a + (b & 0xFF) * w_b_256) >> 8) & 0xFF;
    uint32_t g = ((((a >> 8) & 0xFF) * w_a + ((b >> 8) & 0xFF) * w_b_256) >> 8) & 0xFF;
    uint32_t bl = ((((a >> 16) & 0xFF) * w_a + ((b >> 16) & 0xFF) * w_b_256) >> 8) & 0xFF;
    return 0xFF000000u | (bl << 16) | (g << 8) | r;
}

inline uint32_t scale_rgb_mul(uint32_t c, int mr, int mg, int mb) {
    int r = std::min(255, ((static_cast<int>(c & 0xFF) * mr) >> 8));
    int g = std::min(255, ((static_cast<int>((c >> 8) & 0xFF) * mg) >> 8));
    int b = std::min(255, ((static_cast<int>((c >> 16) & 0xFF) * mb) >> 8));
    return 0xFF000000u | (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
}

inline uint32_t sample_clamped(const uint32_t* src, int w, int h, int x, int y) {
    x = std::clamp(x, 0, w - 1);
    y = std::clamp(y, 0, h - 1);
    return src[y * w + x];
}

inline void fill_solid_tile(uint32_t* dst, int dw, int dx, int dy, int scale, uint32_t color) {
    for (int sy = 0; sy < scale; ++sy) {
        uint32_t* row = dst + (dy + sy) * dw + dx;
        for (int sx = 0; sx < scale; ++sx) row[sx] = color;
    }
}

void upscale_nearest_scalar_impl(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px) {
    const int dw = sw * scale;
    const size_t row_bytes = static_cast<size_t>(dw) * sizeof(uint32_t);
    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        uint32_t* drow0 = dst + (y * scale) * dst_stride_px;
        for (int x = 0; x < sw; ++x) {
            uint32_t c = srow[x];
            for (int sx = 0; sx < scale; ++sx) {
                drow0[x * scale + sx] = c;
            }
        }
        for (int sy = 1; sy < scale; ++sy) {
            std::memcpy(drow0 + static_cast<size_t>(sy) * dst_stride_px, drow0, row_bytes);
        }
    }
}

void upscale_nearest_simd_impl(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px) {
    const int dw = sw * scale;
    const size_t row_bytes = static_cast<size_t>(dw) * sizeof(uint32_t);
    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        uint32_t* drow0 = dst + (y * scale) * dst_stride_px;
        if (scale == 2) {
            int x = 0;
#if defined(__AVX2__)
            for (; x + 8 <= sw; x += 8) {
                const __m256i v = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(srow + x));
                const __m256i p = _mm256_permute4x64_epi64(v, 0xD8);
                _mm256_storeu_si256(reinterpret_cast<__m256i*>(drow0 + x * 2 + 0), _mm256_unpacklo_epi32(p, p));
                _mm256_storeu_si256(reinterpret_cast<__m256i*>(drow0 + x * 2 + 8), _mm256_unpackhi_epi32(p, p));
            }
#elif defined(__ARM_NEON) || defined(__aarch64__)
            for (; x + 4 <= sw; x += 4) {
                const uint32x4_t v = vld1q_u32(srow + x);
                const uint32x4x2_t z = vzipq_u32(v, v);
                vst1q_u32(drow0 + x * 2 + 0, z.val[0]);
                vst1q_u32(drow0 + x * 2 + 4, z.val[1]);
            }
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
            for (; x + 4 <= sw; x += 4) {
                const __m128i v = _mm_loadu_si128(reinterpret_cast<const __m128i*>(srow + x));
                _mm_storeu_si128(reinterpret_cast<__m128i*>(drow0 + x * 2 + 0), _mm_unpacklo_epi32(v, v));
                _mm_storeu_si128(reinterpret_cast<__m128i*>(drow0 + x * 2 + 4), _mm_unpackhi_epi32(v, v));
            }
#endif
            for (; x < sw; ++x) {
                const uint32_t c = srow[x];
                drow0[x * 2 + 0] = c;
                drow0[x * 2 + 1] = c;
            }
            std::memcpy(drow0 + dst_stride_px, drow0, row_bytes);
        } else if (scale == 4) {
            int x = 0;
#if defined(__AVX2__)
            for (; x + 2 <= sw; x += 2) {
                const __m256i a = _mm256_set1_epi32(static_cast<int>(srow[x]));
                const __m256i b = _mm256_set1_epi32(static_cast<int>(srow[x + 1]));
                _mm256_storeu_si256(reinterpret_cast<__m256i*>(drow0 + x * 4), _mm256_permute2x128_si256(a, b, 0x20));
            }
#elif defined(__ARM_NEON) || defined(__aarch64__)
            for (; x < sw; ++x) vst1q_u32(drow0 + x * 4, vdupq_n_u32(srow[x]));
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
            for (; x < sw; ++x) _mm_storeu_si128(reinterpret_cast<__m128i*>(drow0 + x * 4), _mm_set1_epi32(static_cast<int>(srow[x])));
#endif
            for (; x < sw; ++x) {
                const uint32_t c = srow[x];
                drow0[x * 4 + 0] = c; drow0[x * 4 + 1] = c; drow0[x * 4 + 2] = c; drow0[x * 4 + 3] = c;
            }
            for (int sy = 1; sy < 4; ++sy) std::memcpy(drow0 + static_cast<size_t>(sy) * dst_stride_px, drow0, row_bytes);
        } else {
            for (int x = 0; x < sw; ++x) {
                uint32_t c = srow[x];
                for (int sx = 0; sx < scale; ++sx) drow0[x * scale + sx] = c;
            }
            for (int sy = 1; sy < scale; ++sy) std::memcpy(drow0 + static_cast<size_t>(sy) * dst_stride_px, drow0, row_bytes);
        }
    }
}

void upscale_nearest(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst) {
    upscale_nearest_simd_impl(src, sw, sh, scale, dst, sw * scale);
}

void upscale_epx_scale(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst) {
    const int dw = sw * scale;
    for (int y = 0; y < sh; ++y) {
        const uint32_t* r_up = src + std::max(0, y - 1) * sw;
        const uint32_t* r_mid = src + y * sw;
        const uint32_t* r_dn = src + std::min(sh - 1, y + 1) * sw;
        for (int x = 0; x < sw; ++x) {
            const int xm = std::max(0, x - 1);
            const int xp = std::min(sw - 1, x + 1);
            const uint32_t E = r_mid[x];
            const uint32_t B = r_up[x];
            const uint32_t H = r_dn[x];
            const uint32_t D = r_mid[xm];
            const uint32_t F = r_mid[xp];

            /* Fast flat-block early out for uniform interiors */
            if (B == E && H == E && D == E && F == E) {
                fill_solid_tile(dst, dw, x * scale, y * scale, scale, E);
                continue;
            }

            bool bh_diff = !similar(B, H, 28);
            bool df_diff = !similar(D, F, 28);
            uint32_t tl = (bh_diff && df_diff && similar(D, B, 28)) ? blend_rgba(D, B, 128) : E;
            uint32_t tr = (bh_diff && df_diff && similar(B, F, 28)) ? blend_rgba(B, F, 128) : E;
            uint32_t bl = (bh_diff && df_diff && similar(D, H, 28)) ? blend_rgba(D, H, 128) : E;
            uint32_t br = (bh_diff && df_diff && similar(H, F, 28)) ? blend_rgba(H, F, 128) : E;

            if (scale == 2) {
                dst[(y * 2 + 0) * dw + (x * 2 + 0)] = tl;
                dst[(y * 2 + 0) * dw + (x * 2 + 1)] = tr;
                dst[(y * 2 + 1) * dw + (x * 2 + 0)] = bl;
                dst[(y * 2 + 1) * dw + (x * 2 + 1)] = br;
            } else {
                for (int sy = 0; sy < scale; ++sy) {
                    for (int sx = 0; sx < scale; ++sx) {
                        uint32_t outc = E;
                        if (sy == 0 && sx == 0) outc = tl;
                        else if (sy == 0 && sx == scale - 1) outc = tr;
                        else if (sy == scale - 1 && sx == 0) outc = bl;
                        else if (sy == scale - 1 && sx == scale - 1) outc = br;
                        dst[(y * scale + sy) * dw + (x * scale + sx)] = outc;
                    }
                }
            }
        }
    }
}

void upscale_xbrz_edge(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, bool mmpx_sharp) {
    const int dw = sw * scale;
    const int thresh = mmpx_sharp ? 44 : 84;

    /* Precompute Q8 fixed-point fractional coordinates & corner weights per scale */
    int qcoord[4];
    for (int i = 0; i < scale; ++i) {
        qcoord[i] = ((i * 2 + 1) * 128) / scale; /* 0..256 */
    }
    constexpr int kCutoff = 184; /* 0.72 * 256 */
    constexpr int kSpan = 108;   /* 0.42 * 256 */

    for (int y = 0; y < sh; ++y) {
        const uint32_t* r_up = src + std::max(0, y - 1) * sw;
        const uint32_t* r_mid = src + y * sw;
        const uint32_t* r_dn = src + std::min(sh - 1, y + 1) * sw;

        for (int x = 0; x < sw; ++x) {
            const int xm = std::max(0, x - 1);
            const int xp = std::min(sw - 1, x + 1);
            const uint32_t E = r_mid[x];
            const uint32_t B = r_up[x];
            const uint32_t H = r_dn[x];
            const uint32_t D = r_mid[xm];
            const uint32_t F = r_mid[xp];

            if (B == E && H == E && D == E && F == E) {
                fill_solid_tile(dst, dw, x * scale, y * scale, scale, E);
                continue;
            }

            const uint32_t A = r_up[xm];
            const uint32_t C = r_up[xp];
            const uint32_t G = r_dn[xm];
            const uint32_t I = r_dn[xp];

            bool bh_or_df = !similar(B, H, thresh) || !similar(D, F, thresh);
            bool diagNW = bh_or_df && similar(B, D, thresh) && !similar(B, E, thresh) && !similar(D, E, thresh);
            bool diagNE = bh_or_df && similar(B, F, thresh) && !similar(B, E, thresh) && !similar(F, E, thresh);
            bool diagSW = bh_or_df && similar(H, D, thresh) && !similar(H, E, thresh) && !similar(D, E, thresh);
            bool diagSE = bh_or_df && similar(H, F, thresh) && !similar(H, E, thresh) && !similar(F, E, thresh);

            if (!diagNW && !diagNE && !diagSW && !diagSE) {
                fill_solid_tile(dst, dw, x * scale, y * scale, scale, E);
                continue;
            }

            if (mmpx_sharp) {
                if (similar(A, E, thresh) && similar(C, E, thresh) && similar(G, E, thresh) && similar(I, E, thresh)) {
                    fill_solid_tile(dst, dw, x * scale, y * scale, scale, E);
                    continue;
                }
            }

            uint32_t nwCol = diagNW ? blend_rgba(B, D, 128) : E;
            uint32_t neCol = diagNE ? blend_rgba(B, F, 128) : E;
            uint32_t swCol = diagSW ? blend_rgba(H, D, 128) : E;
            uint32_t seCol = diagSE ? blend_rgba(H, F, 128) : E;

            for (int sy = 0; sy < scale; ++sy) {
                const int fy = qcoord[sy];
                uint32_t* drow = dst + (y * scale + sy) * dw + x * scale;
                for (int sx = 0; sx < scale; ++sx) {
                    const int fx = qcoord[sx];
                    uint32_t outc = E;
                    int d;
                    if (diagNW && (d = fx + fy) < kCutoff) {
                        outc = blend_rgba(E, nwCol, std::min(256, ((kCutoff - d) * 256) / kSpan));
                    } else if (diagNE && (d = (256 - fx) + fy) < kCutoff) {
                        outc = blend_rgba(E, neCol, std::min(256, ((kCutoff - d) * 256) / kSpan));
                    } else if (diagSW && (d = fx + (256 - fy)) < kCutoff) {
                        outc = blend_rgba(E, swCol, std::min(256, ((kCutoff - d) * 256) / kSpan));
                    } else if (diagSE && (d = (256 - fx) + (256 - fy)) < kCutoff) {
                        outc = blend_rgba(E, seCol, std::min(256, ((kCutoff - d) * 256) / kSpan));
                    }
                    drow[sx] = outc;
                }
            }
        }
    }
}

void upscale_lcd_hd(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst) {
    const int dw = sw * scale;
    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        for (int sy = 0; sy < scale; ++sy) {
            bool y_gap = (scale >= 2 && sy == scale - 1);
            int y_mul = y_gap ? 204 : 264;
            uint32_t* drow = dst + (y * scale + sy) * dw;
            for (int x = 0; x < sw; ++x) {
                uint32_t c = srow[x];
                for (int sx = 0; sx < scale; ++sx) {
                    int mr = y_mul, mg = y_mul, mb = y_mul;
                    if (scale == 3) {
                        if (sx == 0) { mr = (y_mul * 276) >> 8; mg = (y_mul * 236) >> 8; mb = (y_mul * 224) >> 8; }
                        else if (sx == 1) { mr = (y_mul * 232) >> 8; mg = (y_mul * 276) >> 8; mb = (y_mul * 232) >> 8; }
                        else { mr = (y_mul * 224) >> 8; mg = (y_mul * 236) >> 8; mb = (y_mul * 276) >> 8; }
                    } else if (scale == 4) {
                        if (sx == 0) { mr = (y_mul * 278) >> 8; mg = (y_mul * 232) >> 8; mb = (y_mul * 220) >> 8; }
                        else if (sx == 1) { mr = (y_mul * 232) >> 8; mg = (y_mul * 278) >> 8; mb = (y_mul * 232) >> 8; }
                        else if (sx == 2) { mr = (y_mul * 220) >> 8; mg = (y_mul * 232) >> 8; mb = (y_mul * 278) >> 8; }
                        else { mr = (y_mul * 196) >> 8; mg = (y_mul * 196) >> 8; mb = (y_mul * 196) >> 8; }
                    } else if (scale == 2 && sx == 1) {
                        mr = (y_mul * 228) >> 8; mg = (y_mul * 228) >> 8; mb = (y_mul * 228) >> 8;
                    }
                    drow[x * scale + sx] = scale_rgb_mul(c, mr, mg, mb);
                }
            }
        }
    }
}

void upscale_crt_hd(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst) {
    const int dw = sw * scale;
    for (int y = 0; y < sh; ++y) {
        const uint32_t* srow = src + y * sw;
        for (int sy = 0; sy < scale; ++sy) {
            int scan_mul = 256;
            if (scale == 2) scan_mul = (sy == 0) ? 276 : 178;
            else if (scale == 3) scan_mul = (sy == 1) ? 280 : (sy == 0 ? 236 : 162);
            else if (scale == 4) scan_mul = (sy == 1 || sy == 2) ? 278 : (sy == 0 ? 210 : 148);
            uint32_t* drow = dst + (y * scale + sy) * dw;
            for (int x = 0; x < sw; ++x) {
                uint32_t c = srow[x];
                int lum = y_luma(c);
                int dyn_mul = scan_mul + ((lum * 24) >> 8);
                uint32_t sc = scale_rgb_mul(c, dyn_mul, dyn_mul, dyn_mul);
                for (int sx = 0; sx < scale; ++sx) {
                    drow[x * scale + sx] = sc;
                }
            }
        }
    }
}

} // namespace

void upscale_rgba_frame(const uint32_t* src, int sw, int sh,
                        int scale, int mode,
                        std::vector<uint32_t>& out, int& out_w, int& out_h) {
    /* Resolve fixed-factor modes aligned 1:1 with Android NativeCore */
    int eff_scale = std::clamp(scale, 1, 4);
    int eff_mode = mode;
    switch (mode) {
        case STORM_UPSCALE_SCALE3X:
            eff_scale = 3;
            eff_mode = STORM_UPSCALE_SCALE_EPX;
            break;
        case STORM_UPSCALE_XBRZ_2X:
            eff_scale = 2;
            eff_mode = STORM_UPSCALE_XBRZ;
            break;
        case STORM_UPSCALE_XBRZ_3X:
            eff_scale = 3;
            eff_mode = STORM_UPSCALE_XBRZ;
            break;
        case STORM_UPSCALE_XBRZ_4X:
            eff_scale = 4;
            eff_mode = STORM_UPSCALE_XBRZ;
            break;
        case STORM_UPSCALE_FSR1_EASU:
        case STORM_UPSCALE_FSR3_SHARP:
            /* Handled on GPU; keep CPU frame 1x raw passthrough */
            eff_scale = 1;
            eff_mode = STORM_UPSCALE_NONE;
            break;
        default:
            break;
    }

    out_w = sw * eff_scale;
    out_h = sh * eff_scale;
    out.resize(static_cast<size_t>(out_w) * static_cast<size_t>(out_h));
    if (eff_scale <= 1) {
        std::memcpy(out.data(), src, out.size() * sizeof(uint32_t));
        return;
    }
    switch (eff_mode) {
        case STORM_UPSCALE_XBRZ:
            upscale_xbrz_edge(src, sw, sh, eff_scale, out.data(), false);
            break;
        case STORM_UPSCALE_SCALE_EPX:
            upscale_epx_scale(src, sw, sh, eff_scale, out.data());
            break;
        case STORM_UPSCALE_MMPX:
            upscale_xbrz_edge(src, sw, sh, eff_scale, out.data(), true);
            break;
        case STORM_UPSCALE_LCD_HD:
            upscale_lcd_hd(src, sw, sh, eff_scale, out.data());
            break;
        case STORM_UPSCALE_CRT_HD:
            upscale_crt_hd(src, sw, sh, eff_scale, out.data());
            break;
        case STORM_UPSCALE_NONE:
        default:
            upscale_nearest(src, sw, sh, eff_scale, out.data());
            break;
    }
}

void upscale_nearest_rgba(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, bool use_simd) {
    if (!src || !dst || sw <= 0 || sh <= 0 || scale <= 0) return;
    if (dst_stride_px < sw * scale) dst_stride_px = sw * scale;
    if (use_simd) {
        upscale_nearest_simd_impl(src, sw, sh, scale, dst, dst_stride_px);
    } else {
        upscale_nearest_scalar_impl(src, sw, sh, scale, dst, dst_stride_px);
    }
}

} // namespace storm
