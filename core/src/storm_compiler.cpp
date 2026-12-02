#include "storm_compiler.hpp"
#include <algorithm>
#include <cstdio>

namespace storm {

void StormCompilerEngine::configure(int enabled, int mode, int cache_mb, const char* backend_name) {
    enabled_ = enabled ? 1 : 0;
    mode_ = std::clamp<int>(mode, 0, STORM_COMPILER_MAX);
    cache_mb_ = std::clamp<int>(cache_mb, 32, 512);
    if (fast_buckets_.size() != kFastDispatchSize) {
        fast_buckets_.resize(kFastDispatchSize);
    }
    stats_.active_mode = enabled_ ? mode_ : STORM_COMPILER_INTERPRETER;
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

} // namespace storm
