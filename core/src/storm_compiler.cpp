#include "storm_compiler.hpp"
#include <algorithm>
#include <cstdio>

namespace storm {

void StormCompilerEngine::configure(int enabled, int mode, int cache_mb, const char* backend_name) {
    enabled_ = enabled ? 1 : 0;
    mode_ = std::clamp<int>(mode, 0, STORM_COMPILER_MAX);
    cache_mb_ = std::clamp<int>(cache_mb, 32, 256);
    if (fast_slots_.size() != kFastDispatchSize) {
        fast_slots_.resize(kFastDispatchSize);
    }
    stats_.active_mode = enabled_ ? mode_ : STORM_COMPILER_INTERPRETER;
    if (backend_name) {
        std::snprintf(stats_.backend_name, sizeof(stats_.backend_name), "%s", backend_name);
    }
}

void StormCompilerEngine::reset() {
    ++generation_;
    vma_cache_.invalidate_all();
    if (fast_slots_.size() != kFastDispatchSize) {
        fast_slots_.resize(kFastDispatchSize);
    }
    for (auto& s : fast_slots_) {
        s.pc_tag = 0xFFFFFFFFu;
    }
    uint32_t mode_keep = static_cast<uint32_t>(stats_.active_mode);
    int jit_keep = stats_.native_jit_active;
    char name_keep[64];
    std::memcpy(name_keep, stats_.backend_name, sizeof(name_keep));
    stats_ = {};
    stats_.active_mode = static_cast<int>(mode_keep);
    stats_.native_jit_active = jit_keep;
    std::memcpy(stats_.backend_name, name_keep, sizeof(name_keep));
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
    const size_t idx = (addr >> 1) & kFastDispatchMask;
    if (!fast_slots_.empty()) {
        fast_slots_[idx].pc_tag = 0xFFFFFFFFu;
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
