#include "storm_compiler.hpp"
#if defined(__AVX2__)
#include <immintrin.h>
#define STORM_HAS_AVX2 1
#elif defined(__ARM_NEON) || defined(__aarch64__)
#include <arm_neon.h>
#define STORM_HAS_NEON 1
#elif defined(_M_X64) || defined(__x86_64__) || defined(__SSE2__)
#include <emmintrin.h>
#define STORM_HAS_SSE2 1
#endif
#include <algorithm>
#include <cstdio>

namespace storm {

#if defined(__ARM_NEON) || defined(__aarch64__) || defined(_M_ARM64)
static bool neon_diff_64_bytes(const uint8_t* a, const uint8_t* b) {
    uint8x16_t d0 = veorq_u8(vld1q_u8(a + 0),  vld1q_u8(b + 0));
    uint8x16_t d1 = veorq_u8(vld1q_u8(a + 16), vld1q_u8(b + 16));
    uint8x16_t d2 = veorq_u8(vld1q_u8(a + 32), vld1q_u8(b + 32));
    uint8x16_t d3 = veorq_u8(vld1q_u8(a + 48), vld1q_u8(b + 48));
    uint8x16_t acc = vorrq_u8(vorrq_u8(d0, d1), vorrq_u8(d2, d3));
  #if defined(__aarch64__) || defined(_M_ARM64)
    return vmaxvq_u32(vreinterpretq_u32_u8(acc)) != 0u;
  #else
    uint64x2_t q = vreinterpretq_u64_u8(acc);
    return (vgetq_lane_u64(q, 0) | vgetq_lane_u64(q, 1)) != 0u;
  #endif
}
static inline void neon_swizzle_4px_tbl(const uint8_t* src, uint8_t* dst) {
#if defined(__aarch64__) || defined(_M_ARM64)
    static const uint8_t kIdx[16] = {2,1,0,3, 6,5,4,7, 10,9,8,11, 14,13,12,15};
    vst1q_u8(dst, vqtbl1q_u8(vld1q_u8(src), vld1q_u8(kIdx)));
#else
    for (int i = 0; i < 16; i += 4) { dst[i]=src[i+2]; dst[i+1]=src[i+1]; dst[i+2]=src[i]; dst[i+3]=0xFFu; }
#endif
}
#endif

int resolve_compiler_mode(int requested_mode, int platform) {
    const int clamped = std::clamp<int>(requested_mode, STORM_COMPILER_COMPATIBILITY, STORM_COMPILER_AUTO);
    if (clamped != STORM_COMPILER_AUTO) {
        return clamped;
    }
#if defined(__aarch64__) || defined(_M_ARM64) || defined(__x86_64__) || defined(_M_X64)
    (void)platform;
    return STORM_COMPILER_ULTRA;
#else
    if (platform == STORM_PLATFORM_PCFX || platform == STORM_PLATFORM_PC9821 || platform == STORM_PLATFORM_PC9801) {
        return STORM_COMPILER_PERFORMANCE;
    }
    return STORM_COMPILER_BALANCED;
#endif
}

void StormCompilerEngine::configure(int enabled, int mode, int cache_mb, const char* backend_name, int platform) {
    enabled_ = enabled ? 1 : 0;
    requested_mode_ = std::clamp<int>(mode, STORM_COMPILER_COMPATIBILITY, STORM_COMPILER_AUTO);
    mode_ = resolve_compiler_mode(requested_mode_, platform);
    cache_mb_ = std::clamp<int>(cache_mb, 32, 512);
    if (fast_buckets_.size() != kFastDispatchSize) {
        fast_buckets_.resize(kFastDispatchSize);
    }
    stats_.active_mode = enabled_ ? mode_ : STORM_COMPILER_COMPATIBILITY;
    if (backend_name && backend_name[0]) {
        std::snprintf(stats_.backend_name, sizeof(stats_.backend_name), "%s", backend_name);
    } else {
        std::snprintf(stats_.backend_name, sizeof(stats_.backend_name), "STORM COMPILER");
    }
}

void StormCompilerEngine::reset() {
    ++generation_;
    vma_cache_.invalidate_all();
    if (fast_buckets_.size() != kFastDispatchSize) {
        fast_buckets_.resize(kFastDispatchSize);
    }
    for (auto& b : fast_buckets_) {
        b.ways[0].pc_tag = 0xFFFFFFFFu;
        b.ways[1].pc_tag = 0xFFFFFFFFu;
        b.lru_way = 0;
    }
    std::memset(smc_bitmap_, 0, sizeof(smc_bitmap_));
    last_idle_pc_ = 0xFFFFFFFFu;
    last_idle_bank_ = 0xFFFFFFFFu;
    idle_streak_ = 0;

    uint32_t mode_keep = static_cast<uint32_t>(stats_.active_mode);
    int jit_keep = stats_.native_jit_active;
    char name_keep[64];
    std::memcpy(name_keep, stats_.backend_name, sizeof(name_keep));
    stats_ = {};
    stats_.active_mode = static_cast<int>(mode_keep);
    stats_.native_jit_active = jit_keep;
    if (name_keep[0]) {
        std::memcpy(stats_.backend_name, name_keep, sizeof(name_keep));
    } else {
        std::snprintf(stats_.backend_name, sizeof(stats_.backend_name), "STORM COMPILER");
    }
}

void StormCompilerEngine::on_block_compile(uint64_t code_bytes) {
    ++stats_.compiled_blocks;
    const uint64_t budget = static_cast<uint64_t>(cache_budget_bytes());
    if (stats_.cache_used_bytes + code_bytes <= budget) {
        stats_.cache_used_bytes += code_bytes;
    } else {
        /* Rolling cache pressure clamp */
        stats_.cache_used_bytes = budget / 2u + code_bytes;
    }
}

void StormCompilerEngine::on_native_jit_block(uint64_t code_bytes) {
    ++stats_.native_jit_blocks;
    stats_.native_jit_active = 1;
    on_block_compile(code_bytes);
}

void StormCompilerEngine::on_smc_invalidation(uint32_t addr) {
    ++stats_.smc_invalidations;
    const uint32_t page = (addr >> 12) & 0xFFFFu;
    smc_bitmap_[page >> 6] |= (1ull << (page & 63u));

    if (!fast_buckets_.empty()) {
        /* Targeted invalidation for the written page's low PC hashes */
        const size_t idx = (addr >> 1) & kFastDispatchMask;
        fast_buckets_[idx].ways[0].pc_tag = 0xFFFFFFFFu;
        fast_buckets_[idx].ways[1].pc_tag = 0xFFFFFFFFu;
    }
    vma_cache_.invalidate_all();
}

void StormCompilerEngine::get_stats(StormCompilerStats* out) const {
    if (!out) return;
    *out = stats_;
    const uint64_t total = stats_.cache_hits + stats_.cache_misses;
    out->fast_dispatch_hit_rate = (total > 0)
        ? (static_cast<double>(stats_.cache_hits) / static_cast<double>(total))
        : 0.0;
}

const char* detect_simd_backend(bool* out_hw_simd) {
#if defined(__AVX2__)
    if (out_hw_simd) *out_hw_simd = true;
    return "x86_64 AVX2";
#elif defined(__aarch64__)
    if (out_hw_simd) *out_hw_simd = true;
    return "ARM64 NEON";
#elif defined(STORM_HAS_NEON)
    if (out_hw_simd) *out_hw_simd = true;
    return "ARM NEON";
#elif defined(STORM_HAS_SSE2)
    if (out_hw_simd) *out_hw_simd = true;
    return "x86_64 SSE2";
#else
    if (out_hw_simd) *out_hw_simd = false;
    return "Scalar";
#endif
}

void swizzle_rgba_to_bgra_scalar(const uint32_t* src, uint32_t* dst, int count) {
    for (int x = 0; x < count; ++x) {
        const uint32_t c = src[x];
        dst[x] = 0xFF000000u | ((c & 0x00FF0000u) >> 16) | (c & 0x0000FF00u) | ((c & 0x000000FFu) << 16);
    }
}

void swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, bool use_simd) {
    if (!src || !dst || count <= 0) return;
    int x = 0;
    if (use_simd) {
#if defined(__ARM_NEON) || defined(__aarch64__) || defined(_M_ARM64)
        (void)&neon_diff_64_bytes;
        (void)&neon_swizzle_4px_tbl;
#endif
#if defined(__AVX2__)
        const __m256i shuf = _mm256_setr_epi8(
            2, 1, 0, 3,  6, 5, 4, 7,  10, 9, 8, 11,  14, 13, 12, 15,
            2, 1, 0, 3,  6, 5, 4, 7,  10, 9, 8, 11,  14, 13, 12, 15);
        const __m256i mask_a = _mm256_set1_epi32(static_cast<int>(0xFF000000u));
        for (; x + 8 <= count; x += 8) {
            const __m256i v = _mm256_loadu_si256(reinterpret_cast<const __m256i*>(src + x));
            _mm256_storeu_si256(reinterpret_cast<__m256i*>(dst + x), _mm256_or_si256(_mm256_shuffle_epi8(v, shuf), mask_a));
        }
#elif defined(__ARM_NEON) || defined(__aarch64__)
        const uint8x16_t opaque = vdupq_n_u8(0xFFu);
        for (; x + 16 <= count; x += 16) {
            uint8x16x4_t px = vld4q_u8(reinterpret_cast<const uint8_t*>(src + x));
            uint8x16_t tmp = px.val[0];
            px.val[0] = px.val[2];
            px.val[2] = tmp;
            px.val[3] = opaque;
            vst4q_u8(reinterpret_cast<uint8_t*>(dst + x), px);
        }
#elif defined(STORM_HAS_SSE2)
        const __m128i mask_r = _mm_set1_epi32(0x000000FF);
        const __m128i mask_g = _mm_set1_epi32(0x0000FF00);
        const __m128i mask_b = _mm_set1_epi32(0x00FF0000);
        const __m128i mask_a = _mm_set1_epi32(static_cast<int>(0xFF000000u));
        for (; x + 4 <= count; x += 4) {
            const __m128i v = _mm_loadu_si128(reinterpret_cast<const __m128i*>(src + x));
            const __m128i r_to_b = _mm_slli_epi32(_mm_and_si128(v, mask_r), 16);
            const __m128i b_to_r = _mm_srli_epi32(_mm_and_si128(v, mask_b), 16);
            const __m128i g_keep = _mm_and_si128(v, mask_g);
            _mm_storeu_si128(reinterpret_cast<__m128i*>(dst + x),
                             _mm_or_si128(_mm_or_si128(mask_a, g_keep), _mm_or_si128(r_to_b, b_to_r)));
        }
#endif
    }
    if (x < count) {
        swizzle_rgba_to_bgra_scalar(src + x, dst + x, count - x);
    }
}

void blit_xrgb8888_to_rgba_scalar(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h) {
    if (!src || !dst || w <= 0 || h <= 0) return;
    for (int y = 0; y < h; ++y) {
        swizzle_rgba_to_bgra_scalar(reinterpret_cast<const uint32_t*>(src + static_cast<size_t>(y) * pitch),
                                    dst + static_cast<size_t>(y) * w, w);
    }
}

void blit_xrgb8888_to_rgba(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h, bool use_simd) {
    if (!src || !dst || w <= 0 || h <= 0) return;
    if (!use_simd) {
        blit_xrgb8888_to_rgba_scalar(src, pitch, dst, w, h);
        return;
    }
    for (int y = 0; y < h; ++y) {
        swizzle_rgba_to_bgra(reinterpret_cast<const uint32_t*>(src + static_cast<size_t>(y) * pitch),
                             dst + static_cast<size_t>(y) * w, w, true);
    }
}

} // namespace storm
