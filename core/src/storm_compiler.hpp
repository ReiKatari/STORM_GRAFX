#ifndef STORM_COMPILER_HPP
#define STORM_COMPILER_HPP

#include "storm_grafx_core.h"
#include <cstdint>
#include <cstring>
#include <vector>

namespace storm {

static constexpr size_t kFastDispatchSize = 16384u;
static constexpr size_t kFastDispatchMask = kFastDispatchSize - 1u;
static constexpr size_t kSmcBitmapWords = 1024u; /* 65536 * 4KB pages */

/* 4-slot IsReadOnlyMemory VMA generation cache (modeled after STORM DS / STORM 3DS) */
struct VmaCacheSlot {
    uint32_t page_tag = 0xFFFFFFFFu;
    uint32_t generation = 0;
    uint8_t  is_readonly = 0;
    uint8_t  is_executable = 0;
};

struct VmaReadOnlyCache {
    VmaCacheSlot slots[4] = {};
    uint32_t next_victim = 0;
    uint32_t current_generation = 1;

    void invalidate_all() {
        ++current_generation;
        for (auto& s : slots) s.page_tag = 0xFFFFFFFFu;
    }

    inline bool query(uint32_t pc, uint8_t& out_ro, uint8_t& out_exec) {
        const uint32_t page = pc >> 12;
        for (int i = 0; i < 4; ++i) {
            if (slots[i].page_tag == page && slots[i].generation == current_generation) {
                out_ro = slots[i].is_readonly;
                out_exec = slots[i].is_executable;
                return true;
            }
        }
        return false;
    }

    inline void insert(uint32_t pc, uint8_t ro, uint8_t exec) {
        const uint32_t page = pc >> 12;
        VmaCacheSlot& dst = slots[next_victim & 3u];
        next_victim = (next_victim + 1u) & 3u;
        dst.page_tag = page;
        dst.generation = current_generation;
        dst.is_readonly = ro;
        dst.is_executable = exec;
    }
};

/* V810 decoded micro-op for SuperBlock + Native x86-64/ARM64 JIT emitter */
enum class V810MicroKind : uint8_t {
    Nop = 0,
    MovReg,      /* r[dst] = r[src] */
    MovImm5,     /* r[dst] = sign_ext5(imm) */
    LoadConst32, /* r[dst] = imm (folded 32-bit constant) */
    AddReg,      /* r[dst] += r[src], flags */
    AddImm5,     /* r[dst] += sign_ext5(imm), flags */
    SubReg,      /* r[dst] = r[dst] - r[src], flags */
    CmpReg,      /* flags = cmp(r[dst], r[src]) */
    CmpImm5,     /* flags = cmp(r[dst], sign_ext5(imm)) */
    AndReg,      /* r[dst] &= r[src], flags(Z,S) */
    OrReg,       /* r[dst] |= r[src], flags(Z,S) */
    XorReg,      /* r[dst] ^= r[src], flags(Z,S) */
    NotReg,      /* r[dst] = ~r[src], flags(Z,S) */
    ShlReg,      /* r[dst] <<= (r[src] & 31), flags */
    ShrReg,      /* r[dst] = (uint32)r[dst] >> (r[src] & 31), flags */
    SarReg,      /* r[dst] = (int32)r[dst] >> (r[src] & 31), flags */
    ShlImm,      /* r[dst] <<= uimm5, flags */
    ShrImm,      /* r[dst] = (uint32)r[dst] >> uimm5, flags */
    SarImm,      /* r[dst] = (int32)r[dst] >> uimm5, flags */
    Movea,       /* r[dst] = r[src] + sign_ext16(imm16) */
    Addi,        /* r[dst] = r[src] + sign_ext16(imm16), flags */
    Andi,        /* r[dst] = r[src] & uimm16, flags */
    Ori,         /* r[dst] = r[src] | uimm16, flags */
    Xori,        /* r[dst] = r[src] ^ uimm16, flags */
    Movhi,       /* r[dst] = r[src] + (imm16 << 16) */
    JrExit,      /* pc += sign_ext26(disp) */
    JalExit,     /* r31 = pc_after; pc += sign_ext26(disp) */
};

struct V810MicroOp {
    V810MicroKind kind = V810MicroKind::Nop;
    uint8_t dst = 0;
    uint8_t src = 0;
    uint8_t len_bytes = 2;
    uint8_t cycles = 1;
    int32_t imm = 0;
    uint32_t next_pc = 0;
};

typedef uint32_t (*V810JitEntryFn)(uint32_t* p_reg, uint32_t* psw_ptr);

struct V810SuperBlock {
    uint32_t start_pc = 0;
    uint32_t end_pc = 0;
    uint32_t generation = 0;
    uint32_t exec_count = 0;
    uint32_t total_cycles = 0;
    uint8_t  op_count = 0;
    bool     ends_with_jump = false;
    uint32_t jump_target_pc = 0;
    uint8_t  valid = 0;
    V810MicroOp ops[48] = {};
    V810JitEntryFn jit_fn = nullptr;
    size_t   jit_code_size = 0;
    V810SuperBlock* chained_next = nullptr;
    uint32_t chained_gen = 0;
};

/* Resolve 5-profile STORM COMPILER mode (auto/compatibility/balanced/performance/ultra) */
int resolve_compiler_mode(int requested_mode, int platform = STORM_PLATFORM_NONE);

/* Unified STORM COMPILER State, 2-Way FastDispatch & Telemetry Tracker */
class alignas(64) StormCompilerEngine {
public:
    void configure(int enabled, int mode, int cache_mb, const char* backend_name, int platform = STORM_PLATFORM_NONE);
    void reset();

    void on_block_compile(uint64_t code_bytes = 64);
    void on_cache_hit(uint64_t n = 1) { stats_.cache_hits += n; }
    void on_cache_miss() { ++stats_.cache_misses; }
    void on_idle_skip() { ++stats_.idle_skips; }
    void on_native_jit_block(uint64_t code_bytes = 96);
    void on_smc_invalidation(uint32_t addr);

    bool is_enabled() const { return enabled_ != 0 && mode_ > STORM_COMPILER_COMPATIBILITY; }
    int  mode() const { return mode_; }
    int  requested_mode() const { return requested_mode_; }
    size_t cache_budget_bytes() const { return static_cast<size_t>(cache_mb_) * 1024u * 1024u; }

    /* 2-way set-associative FastDispatch PC cache for HuC6280 / Z80 / IA32 */
    struct SimpleBlockSlot {
        uint32_t pc_tag = 0xFFFFFFFFu;
        uint32_t bank_tag = 0;
        uint32_t generation = 0;
        uint16_t flags = 0;
        uint16_t exec_count = 0;
    };

    struct DispatchBucket {
        SimpleBlockSlot ways[2];
        uint8_t lru_way = 0;
    };

    inline bool lookup_fast_pc(uint32_t pc, uint32_t bank, uint16_t* out_flags = nullptr) {
        if (!is_enabled() || fast_buckets_.empty()) return false;
        const size_t idx = ((pc >> 1) ^ (bank * 131u)) & kFastDispatchMask;
        DispatchBucket& bucket = fast_buckets_[idx];

        if (bucket.ways[0].pc_tag == pc && bucket.ways[0].bank_tag == bank && bucket.ways[0].generation == generation_) {
            ++stats_.cache_hits;
            if (bucket.ways[0].exec_count < 0xFFFFu) ++bucket.ways[0].exec_count;
            bucket.lru_way = 1;
            if (out_flags) *out_flags = bucket.ways[0].flags;
            if (mode_ >= STORM_COMPILER_ULTRA &&
                bucket.ways[0].pc_tag == last_idle_pc_ && bucket.ways[0].bank_tag == last_idle_bank_) {
                ++idle_streak_;
                if ((idle_streak_ & 7u) == 0u) ++stats_.idle_skips;
            } else if (mode_ >= STORM_COMPILER_ULTRA) {
                last_idle_pc_ = pc;
                last_idle_bank_ = bank;
                idle_streak_ = 1;
            }
            return true;
        }
        if (bucket.ways[1].pc_tag == pc && bucket.ways[1].bank_tag == bank && bucket.ways[1].generation == generation_) {
            ++stats_.cache_hits;
            if (bucket.ways[1].exec_count < 0xFFFFu) ++bucket.ways[1].exec_count;
            bucket.lru_way = 0;
            if (out_flags) *out_flags = bucket.ways[1].flags;
            if (mode_ >= STORM_COMPILER_ULTRA &&
                bucket.ways[1].pc_tag == last_idle_pc_ && bucket.ways[1].bank_tag == last_idle_bank_) {
                ++idle_streak_;
                if ((idle_streak_ & 7u) == 0u) ++stats_.idle_skips;
            } else if (mode_ >= STORM_COMPILER_ULTRA) {
                last_idle_pc_ = pc;
                last_idle_bank_ = bank;
                idle_streak_ = 1;
            }
            return true;
        }

        ++stats_.cache_misses;
        const uint8_t replace_way = bucket.lru_way & 1u;
        SimpleBlockSlot& slot = bucket.ways[replace_way];
        slot.pc_tag = pc;
        slot.bank_tag = bank;
        slot.generation = generation_;
        slot.exec_count = 1;
        slot.flags = 0;
        bucket.lru_way = replace_way ^ 1u;
        on_block_compile(48);
        return false;
    }

    inline void mark_smc_page(uint32_t addr) {
        on_smc_invalidation(addr);
    }

    VmaReadOnlyCache& vma_cache() { return vma_cache_; }
    void get_stats(StormCompilerStats* out) const;

private:
    int enabled_ = 1;
    int requested_mode_ = STORM_COMPILER_AUTO;
    int mode_ = STORM_COMPILER_ULTRA;
    int cache_mb_ = 128;
    uint32_t generation_ = 1;
    uint32_t last_idle_pc_ = 0xFFFFFFFFu;
    uint32_t last_idle_bank_ = 0xFFFFFFFFu;
    uint32_t idle_streak_ = 0;
    std::vector<DispatchBucket> fast_buckets_;
    uint64_t smc_bitmap_[kSmcBitmapWords] = {};
    VmaReadOnlyCache vma_cache_;
    StormCompilerStats stats_ = {};
};

/* W^X Safe Native Code Cache for NEC V810 (x86-64 & ARM64) */
class V810JitRuntime {
public:
    V810JitRuntime();
    ~V810JitRuntime();

    void init(size_t budget_bytes);
    void reset();
    void invalidate_page(uint32_t addr);

    /* Lookup or decode+optimize+compile a V810 SuperBlock at start_pc */
    V810SuperBlock* get_or_build_block(
        uint32_t start_pc,
        uint32_t max_cycles,
        const uint8_t* (*peek_ptr_fn)(void* opaque, uint32_t addr),
        uint16_t (*peek_u16_fn)(void* opaque, uint32_t addr),
        void* opaque,
        StormCompilerEngine& engine);

    /* Execute a compiled SuperBlock (and up to 4 chained successors); returns cycles consumed */
    uint32_t execute_superblock(
        V810SuperBlock* blk,
        uint32_t* p_reg,
        uint32_t* s_reg,
        uint32_t& out_pc,
        uint32_t max_cycles = 0);

    bool is_native_jit_available() const { return wx_allowed_; }

private:
    void optimize_superblock(V810SuperBlock& blk);
    bool try_emit_native(V810SuperBlock& blk);
    void alloc_code_arena(size_t bytes);
    void free_code_arena();

    std::vector<V810SuperBlock> table_;
    uint64_t code_page_bitmap_[kSmcBitmapWords] = {};
    uint32_t generation_ = 1;
    uint8_t* code_arena_ = nullptr;
    uint8_t* rx_arena_ = nullptr;
    int memfd_ = -1;
    size_t code_arena_cap_ = 0;
    size_t code_arena_used_ = 0;
    bool wx_allowed_ = false;
};

/* Step B2 SIMD Pixel Format & Fast-Blit Helpers (AVX2 / ARM64 NEON / SSE2 / Scalar) */
const char* detect_simd_backend(bool* out_hw_simd = nullptr);
void swizzle_rgba_to_bgra_scalar(const uint32_t* src, uint32_t* dst, int count);
void swizzle_rgba_to_bgra(const uint32_t* src, uint32_t* dst, int count, bool use_simd);
void blit_xrgb8888_to_rgba_scalar(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h);
void blit_xrgb8888_to_rgba(const uint8_t* src, size_t pitch, uint32_t* dst, int w, int h, bool use_simd);

} // namespace storm

#endif // STORM_COMPILER_HPP
