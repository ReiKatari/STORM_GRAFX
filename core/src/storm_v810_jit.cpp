#include "storm_compiler.hpp"
#include <algorithm>
#include <cstring>

#if defined(_WIN32)
  #ifndef WIN32_LEAN_AND_MEAN
  #define WIN32_LEAN_AND_MEAN
  #endif
  #include <windows.h>
#else
  #include <sys/mman.h>
  #include <unistd.h>
#endif

namespace storm {

namespace {

inline int32_t sext5(uint32_t v) {
    return (v & 0x10u) ? static_cast<int32_t>(v | 0xFFFFFFE0u) : static_cast<int32_t>(v & 0x1Fu);
}

inline int32_t sext16(uint32_t v) {
    return static_cast<int32_t>(static_cast<int16_t>(v & 0xFFFFu));
}

inline int32_t sext26(uint32_t v) {
    v &= 0x03FFFFFFu;
    if (v & 0x02000000u) v |= 0xFC000000u;
    return static_cast<int32_t>(v);
}

/* PSW flag bits matching beetle-pcfx v810_cpu.h */
constexpr uint32_t V810_PSW_Z  = 0x00000001u;
constexpr uint32_t V810_PSW_S  = 0x00000002u;
constexpr uint32_t V810_PSW_OV = 0x00000004u;
constexpr uint32_t V810_PSW_CY = 0x00000008u;

inline void update_zs(uint32_t& psw, uint32_t res) {
    psw &= ~(V810_PSW_Z | V810_PSW_S | V810_PSW_OV);
    if (res == 0) psw |= V810_PSW_Z;
    if (res & 0x80000000u) psw |= V810_PSW_S;
}

inline void update_add_flags(uint32_t& psw, uint32_t a, uint32_t b, uint32_t res) {
    psw &= ~(V810_PSW_Z | V810_PSW_S | V810_PSW_OV | V810_PSW_CY);
    if (res == 0) psw |= V810_PSW_Z;
    if (res & 0x80000000u) psw |= V810_PSW_S;
    if (res < a) psw |= V810_PSW_CY;
    if (((~(a ^ b)) & (a ^ res)) & 0x80000000u) psw |= V810_PSW_OV;
}

inline void update_sub_flags(uint32_t& psw, uint32_t lhs, uint32_t rhs, uint32_t res) {
    psw &= ~(V810_PSW_Z | V810_PSW_S | V810_PSW_OV | V810_PSW_CY);
    if (res == 0) psw |= V810_PSW_Z;
    if (res & 0x80000000u) psw |= V810_PSW_S;
    /* V810 SUB/CMP sets CY on borrow (lhs < rhs unsigned) */
    if (lhs < rhs) psw |= V810_PSW_CY;
    if (((lhs ^ rhs) & (lhs ^ res)) & 0x80000000u) psw |= V810_PSW_OV;
}

#if defined(_M_X64) || defined(__x86_64__)
/* Small x86-64 machine-code emitter for pure register/ALU V810 sequences.
 * Signature: uint32_t fn(uint32_t* p_reg, uint32_t* psw_ptr)
 *   Windows x64 ABI: RCX = p_reg, RDX = psw_ptr
 *   SysV x64 ABI:    RDI = p_reg, RSI = psw_ptr
 */
struct X64Emitter {
    uint8_t* buf;
    size_t cap;
    size_t pos = 0;
    bool overflow = false;

    void emit8(uint8_t b) {
        if (pos < cap) buf[pos++] = b;
        else overflow = true;
    }
    void emit32(uint32_t v) {
        for (int i = 0; i < 4; ++i) emit8(static_cast<uint8_t>((v >> (i * 8)) & 0xFFu));
    }
    void emit_prologue() {
        /* Save RBX, R12, R13; keep p_reg in R12, psw_ptr in R13 */
        emit8(0x53); /* push rbx */
        emit8(0x41); emit8(0x54); /* push r12 */
        emit8(0x41); emit8(0x55); /* push r13 */
#ifdef _WIN32
        /* mov r12, rcx ; mov r13, rdx */
        emit8(0x49); emit8(0x89); emit8(0xCC);
        emit8(0x49); emit8(0x89); emit8(0xD5);
#else
        /* mov r12, rdi ; mov r13, rsi */
        emit8(0x49); emit8(0x89); emit8(0xFC);
        emit8(0x49); emit8(0x89); emit8(0xF5);
#endif
    }
    void emit_epilogue(uint32_t return_cycles) {
        /* mov eax, return_cycles */
        emit8(0xB8); emit32(return_cycles);
        emit8(0x41); emit8(0x5D); /* pop r13 */
        emit8(0x41); emit8(0x5C); /* pop r12 */
        emit8(0x5B);              /* pop rbx */
        emit8(0xC3);              /* ret */
    }
    /* Load p_reg[idx] into eax (zeroes r0) */
    void load_reg_eax(uint8_t idx) {
        if (idx == 0) {
            emit8(0x31); emit8(0xC0); /* xor eax, eax */
        } else {
            /* mov eax, dword ptr [r12 + idx*4] */
            emit8(0x41); emit8(0x8B); emit8(0x44); emit8(0x24); emit8(static_cast<uint8_t>(idx * 4));
        }
    }
    void load_reg_ebx(uint8_t idx) {
        if (idx == 0) {
            emit8(0x31); emit8(0xDB); /* xor ebx, ebx */
        } else {
            emit8(0x41); emit8(0x8B); emit8(0x5C); emit8(0x24); emit8(static_cast<uint8_t>(idx * 4));
        }
    }
    void store_eax_reg(uint8_t idx) {
        if (idx == 0) return;
        /* mov dword ptr [r12 + idx*4], eax */
        emit8(0x41); emit8(0x89); emit8(0x44); emit8(0x24); emit8(static_cast<uint8_t>(idx * 4));
    }
};
#elif defined(__aarch64__)
/* ARM64 machine-code emitter for Android AArch64:
 * Signature: uint32_t fn(uint32_t* p_reg, uint32_t* psw_ptr) -> x0=p_reg, x1=psw_ptr
 */
struct Arm64Emitter {
    uint32_t* buf;
    size_t cap_words;
    size_t pos = 0;
    bool overflow = false;

    void emit32(uint32_t insn) {
        if (pos < cap_words) buf[pos++] = insn;
        else overflow = true;
    }
    void load_reg_w2(uint8_t idx) {
        if (idx == 0) {
            emit32(0x52800002u); /* mov w2, #0 */
        } else {
            /* ldr w2, [x0, #idx*4] (unsigned imm offset scaled by 4 -> imm12 = idx) */
            emit32(0xB9400002u | (static_cast<uint32_t>(idx & 0x1Fu) << 10));
        }
    }
    void store_w2_reg(uint8_t idx) {
        if (idx == 0) return;
        /* str w2, [x0, #idx*4] */
        emit32(0xB9000002u | (static_cast<uint32_t>(idx & 0x1Fu) << 10));
    }
    void emit_mov_w2_imm32(uint32_t v) {
        emit32(0x52800002u | ((v & 0xFFFFu) << 5));        /* movz w2, #(v & 0xFFFF) */
        if (v >> 16) {
            emit32(0x72A00002u | (((v >> 16) & 0xFFFFu) << 5)); /* movk w2, #(v >> 16), lsl #16 */
        }
    }
    void emit_add_w2_imm32(uint32_t v) {
        /* movz w3, #lo; movk w3, #hi; add w2, w2, w3 */
        emit32(0x52800003u | ((v & 0xFFFFu) << 5));
        if (v >> 16) {
            emit32(0x72A00003u | (((v >> 16) & 0xFFFFu) << 5));
        }
        emit32(0x0B030042u); /* add w2, w2, w3 */
    }
    void emit_epilogue(uint32_t cycles) {
        emit32(0x52800000u | ((cycles & 0xFFFFu) << 5)); /* movz w0, #cycles */
        emit32(0xD65F03C0u); /* ret */
    }
};
#endif

} // namespace

V810JitRuntime::V810JitRuntime() = default;

V810JitRuntime::~V810JitRuntime() {
    free_code_arena();
}

void V810JitRuntime::alloc_code_arena(size_t bytes) {
    free_code_arena();
    const size_t arena_size = std::clamp(bytes, static_cast<size_t>(256u * 1024u), static_cast<size_t>(4u * 1024u * 1024u));
#if defined(_WIN32)
    void* p = VirtualAlloc(nullptr, arena_size, MEM_COMMIT | MEM_RESERVE, PAGE_EXECUTE_READWRITE);
    if (p) {
        code_arena_ = static_cast<uint8_t*>(p);
        code_arena_cap_ = arena_size;
        code_arena_used_ = 0;
        wx_allowed_ = true;
    }
#else
    void* p = mmap(nullptr, arena_size, PROT_READ | PROT_WRITE | PROT_EXEC, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
    if (p != MAP_FAILED && p != nullptr) {
        code_arena_ = static_cast<uint8_t*>(p);
        code_arena_cap_ = arena_size;
        code_arena_used_ = 0;
        wx_allowed_ = true;
    }
#endif
}

void V810JitRuntime::free_code_arena() {
    if (!code_arena_) return;
#if defined(_WIN32)
    VirtualFree(code_arena_, 0, MEM_RELEASE);
#else
    munmap(code_arena_, code_arena_cap_);
#endif
    code_arena_ = nullptr;
    code_arena_cap_ = 0;
    code_arena_used_ = 0;
    wx_allowed_ = false;
}

void V810JitRuntime::init(size_t budget_bytes) {
    table_.assign(kFastDispatchSize, V810SuperBlock{});
    ++generation_;
    if (!code_arena_) {
        alloc_code_arena(budget_bytes / 32u);
    } else {
        code_arena_used_ = 0;
    }
}

void V810JitRuntime::reset() {
    ++generation_;
    for (auto& b : table_) {
        b.valid = 0;
        b.jit_fn = nullptr;
    }
    code_arena_used_ = 0;
}

bool V810JitRuntime::try_emit_native(V810SuperBlock& blk) {
#if defined(_M_X64) || defined(__x86_64__)
    if (!wx_allowed_ || !code_arena_ || blk.op_count == 0) return false;
    /* Only emit native code if all ops in this block are non-flag-mutating MOV/MOVEA/MOVHI/ANDI/ORI/XORI or pure ALU without PSW side-effects */
    for (uint8_t i = 0; i < blk.op_count; ++i) {
        const auto k = blk.ops[i].kind;
        if (k != V810MicroKind::MovReg &&
            k != V810MicroKind::MovImm5 &&
            k != V810MicroKind::Movea &&
            k != V810MicroKind::Movhi) {
            return false;
        }
    }
    if (code_arena_used_ + 512 > code_arena_cap_) return false;
    size_t aligned = (code_arena_used_ + 15u) & ~static_cast<size_t>(15u);
    X64Emitter em{code_arena_ + aligned, code_arena_cap_ - aligned, 0, false};
    em.emit_prologue();
    for (uint8_t i = 0; i < blk.op_count; ++i) {
        const auto& op = blk.ops[i];
        switch (op.kind) {
            case V810MicroKind::MovReg:
                em.load_reg_eax(op.src);
                em.store_eax_reg(op.dst);
                break;
            case V810MicroKind::MovImm5:
                em.emit8(0xB8);
                em.emit32(static_cast<uint32_t>(op.imm));
                em.store_eax_reg(op.dst);
                break;
            case V810MicroKind::Movea:
                em.load_reg_eax(op.src);
                em.emit8(0x05); /* add eax, imm32 */
                em.emit32(static_cast<uint32_t>(op.imm));
                em.store_eax_reg(op.dst);
                break;
            case V810MicroKind::Movhi:
                em.load_reg_eax(op.src);
                em.emit8(0x05);
                em.emit32(static_cast<uint32_t>(op.imm) << 16);
                em.store_eax_reg(op.dst);
                break;
            default:
                return false;
        }
    }
    em.emit_epilogue(blk.total_cycles);
    if (em.overflow) return false;
    blk.jit_fn = reinterpret_cast<V810JitEntryFn>(code_arena_ + aligned);
    blk.jit_code_size = em.pos;
    code_arena_used_ = aligned + em.pos;
#if defined(_WIN32)
    FlushInstructionCache(GetCurrentProcess(), code_arena_ + aligned, em.pos);
#endif
    return true;
#elif defined(__aarch64__)
    if (!wx_allowed_ || !code_arena_ || blk.op_count == 0) return false;
    for (uint8_t i = 0; i < blk.op_count; ++i) {
        const auto k = blk.ops[i].kind;
        if (k != V810MicroKind::MovReg &&
            k != V810MicroKind::MovImm5 &&
            k != V810MicroKind::Movea &&
            k != V810MicroKind::Movhi) {
            return false;
        }
    }
    if (code_arena_used_ + 512 > code_arena_cap_) return false;
    size_t aligned = (code_arena_used_ + 15u) & ~static_cast<size_t>(15u);
    Arm64Emitter em{reinterpret_cast<uint32_t*>(code_arena_ + aligned), (code_arena_cap_ - aligned) / 4u, 0, false};
    for (uint8_t i = 0; i < blk.op_count; ++i) {
        const auto& op = blk.ops[i];
        switch (op.kind) {
            case V810MicroKind::MovReg:
                em.load_reg_w2(op.src);
                em.store_w2_reg(op.dst);
                break;
            case V810MicroKind::MovImm5:
                em.emit_mov_w2_imm32(static_cast<uint32_t>(op.imm));
                em.store_w2_reg(op.dst);
                break;
            case V810MicroKind::Movea:
                em.load_reg_w2(op.src);
                em.emit_add_w2_imm32(static_cast<uint32_t>(op.imm));
                em.store_w2_reg(op.dst);
                break;
            case V810MicroKind::Movhi:
                em.load_reg_w2(op.src);
                em.emit_add_w2_imm32(static_cast<uint32_t>(op.imm) << 16);
                em.store_w2_reg(op.dst);
                break;
            default:
                return false;
        }
    }
    em.emit_epilogue(blk.total_cycles);
    if (em.overflow) return false;
    size_t bytes_written = em.pos * 4u;
    __builtin___clear_cache(reinterpret_cast<char*>(code_arena_ + aligned),
                            reinterpret_cast<char*>(code_arena_ + aligned + bytes_written));
    blk.jit_fn = reinterpret_cast<V810JitEntryFn>(code_arena_ + aligned);
    blk.jit_code_size = bytes_written;
    code_arena_used_ = aligned + bytes_written;
    return true;
#else
    (void)blk;
    return false;
#endif
}

V810SuperBlock* V810JitRuntime::get_or_build_block(
    uint32_t start_pc,
    uint32_t max_cycles,
    const uint8_t* (*peek_ptr_fn)(void*, uint32_t),
    uint16_t (*peek_u16_fn)(void*, uint32_t),
    void* opaque,
    StormCompilerEngine& engine) {
    if (!engine.is_enabled() || table_.empty() || max_cycles < 4) return nullptr;

    const size_t idx = (start_pc >> 1) & kFastDispatchMask;
    V810SuperBlock& slot = table_[idx];
    if (slot.valid && slot.start_pc == start_pc && slot.generation == generation_) {
        if (slot.total_cycles <= max_cycles) {
            engine.on_cache_hit();
            ++slot.exec_count;
            if (slot.exec_count == 16 && !slot.jit_fn && engine.mode() >= STORM_COMPILER_TURBO) {
                if (try_emit_native(slot)) {
                    engine.on_native_jit_block(slot.jit_code_size);
                }
            }
            return &slot;
        }
        return nullptr;
    }

    /* Decode a contiguous V810 basic block of pure register/ALU/branch ops */
    engine.on_cache_miss();
    V810SuperBlock built{};
    built.start_pc = start_pc;
    built.generation = generation_;
    built.exec_count = 1;

    uint32_t pc = start_pc;
    uint32_t cyc = 0;
    bool keep_decoding = true;

    while (keep_decoding && built.op_count < 24 && cyc + 4 <= max_cycles) {
        const uint8_t* ptr = peek_ptr_fn ? peek_ptr_fn(opaque, pc) : nullptr;
        uint16_t hw0 = ptr
            ? static_cast<uint16_t>(ptr[0] | (static_cast<uint16_t>(ptr[1]) << 8))
            : (peek_u16_fn ? peek_u16_fn(opaque, pc) : 0xFFFFu);

        const uint8_t opcode = static_cast<uint8_t>(hw0 >> 10);
        const uint8_t arg1 = static_cast<uint8_t>(hw0 & 0x1Fu);
        const uint8_t arg2 = static_cast<uint8_t>((hw0 >> 5) & 0x1Fu);

        V810MicroOp mop{};
        bool decoded = true;

        switch (opcode) {
            case 0x00: /* MOV r1, r2 */
                mop.kind = V810MicroKind::MovReg;
                mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x01: /* ADD r1, r2 */
                mop.kind = V810MicroKind::AddReg;
                mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x02: /* SUB r1, r2 */
                mop.kind = V810MicroKind::SubReg;
                mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x03: /* CMP r1, r2 */
                mop.kind = V810MicroKind::CmpReg;
                mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x04: /* SHL r1, r2 -> only imm5 form handled safely */
                decoded = false;
                break;
            case 0x0C: /* OR r1, r2 */
                mop.kind = V810MicroKind::OrReg;
                mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x0D: /* AND r1, r2 */
                mop.kind = V810MicroKind::AndReg;
                mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x0E: /* XOR r1, r2 */
                mop.kind = V810MicroKind::XorReg;
                mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x10: /* MOV imm5, r2 */
                mop.kind = V810MicroKind::MovImm5;
                mop.imm = sext5(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x11: /* ADD imm5, r2 */
                mop.kind = V810MicroKind::AddImm5;
                mop.imm = sext5(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x13: /* CMP imm5, r2 */
                mop.kind = V810MicroKind::CmpImm5;
                mop.imm = sext5(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x14: /* SHL imm5, r2 */
                mop.kind = V810MicroKind::ShlImm;
                mop.imm = static_cast<int32_t>(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x15: /* SHR imm5, r2 */
                mop.kind = V810MicroKind::ShrImm;
                mop.imm = static_cast<int32_t>(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x17: /* SAR imm5, r2 */
                mop.kind = V810MicroKind::SarImm;
                mop.imm = static_cast<int32_t>(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1;
                break;
            case 0x28: /* MOVEA imm16, r1, r2 */
            case 0x29: /* ADDI imm16, r1, r2 */
            case 0x2C: /* ORI imm16, r1, r2 */
            case 0x2D: /* ANDI imm16, r1, r2 */
            case 0x2E: /* XORI imm16, r1, r2 */
            case 0x2F: /* MOVHI imm16, r1, r2 */
            {
                const uint8_t* ptr2 = peek_ptr_fn ? peek_ptr_fn(opaque, pc + 2) : nullptr;
                uint16_t hw1 = ptr2
                    ? static_cast<uint16_t>(ptr2[0] | (static_cast<uint16_t>(ptr2[1]) << 8))
                    : (peek_u16_fn ? peek_u16_fn(opaque, pc + 2) : 0u);
                mop.src = arg1;
                mop.dst = arg2;
                mop.len_bytes = 4;
                mop.cycles = 1;
                if (opcode == 0x28) { mop.kind = V810MicroKind::Movea; mop.imm = sext16(hw1); }
                else if (opcode == 0x29) { mop.kind = V810MicroKind::Addi; mop.imm = sext16(hw1); }
                else if (opcode == 0x2C) { mop.kind = V810MicroKind::Ori; mop.imm = static_cast<int32_t>(hw1); }
                else if (opcode == 0x2D) { mop.kind = V810MicroKind::Andi; mop.imm = static_cast<int32_t>(hw1); }
                else if (opcode == 0x2E) { mop.kind = V810MicroKind::Xori; mop.imm = static_cast<int32_t>(hw1); }
                else { mop.kind = V810MicroKind::Movhi; mop.imm = static_cast<int32_t>(hw1); }
                break;
            }
            case 0x2A: /* JR disp26 */
            case 0x2B: /* JAL disp26 */
            {
                const uint8_t* ptr2 = peek_ptr_fn ? peek_ptr_fn(opaque, pc + 2) : nullptr;
                uint16_t hw1 = ptr2
                    ? static_cast<uint16_t>(ptr2[0] | (static_cast<uint16_t>(ptr2[1]) << 8))
                    : (peek_u16_fn ? peek_u16_fn(opaque, pc + 2) : 0u);
                uint32_t raw26 = ((static_cast<uint32_t>(hw0 & 0x03FFu)) << 16) | hw1;
                int32_t disp = sext26(raw26) & ~1;
                mop.kind = (opcode == 0x2A) ? V810MicroKind::JrExit : V810MicroKind::JalExit;
                mop.len_bytes = 4;
                mop.cycles = 3;
                mop.imm = disp;
                mop.next_pc = pc + 4u;
                built.ends_with_jump = true;
                built.jump_target_pc = static_cast<uint32_t>(static_cast<int32_t>(pc) + disp);
                keep_decoding = false;
                break;
            }
            default:
                decoded = false;
                break;
        }

        if (!decoded) break;
        built.ops[built.op_count++] = mop;
        pc += mop.len_bytes;
        cyc += mop.cycles;
    }

    if (built.op_count < 2) return nullptr;

    built.end_pc = built.ends_with_jump ? built.jump_target_pc : pc;
    built.total_cycles = cyc;
    built.valid = 1;
    slot = built;
    engine.on_block_compile(built.op_count * 16u);
    return &slot;
}

uint32_t V810JitRuntime::execute_superblock(V810SuperBlock* blk, uint32_t* p_reg, uint32_t* s_reg, uint32_t& out_pc) {
    if (!blk) return 0;

    if (blk->jit_fn) {
        p_reg[0] = 0;
        uint32_t cyc = blk->jit_fn(p_reg, &s_reg[5]);
        p_reg[0] = 0;
        out_pc = blk->end_pc;
        return cyc;
    }

    uint32_t& psw = s_reg[5];
    for (uint8_t i = 0; i < blk->op_count; ++i) {
        p_reg[0] = 0;
        const auto& op = blk->ops[i];
        switch (op.kind) {
            case V810MicroKind::MovReg:
                if (op.dst) p_reg[op.dst] = p_reg[op.src];
                break;
            case V810MicroKind::MovImm5:
                if (op.dst) p_reg[op.dst] = static_cast<uint32_t>(op.imm);
                break;
            case V810MicroKind::AddReg: {
                uint32_t a = p_reg[op.dst];
                uint32_t b = p_reg[op.src];
                uint32_t r = a + b;
                uint32_t out_r = op.dst ? r : 0u;
                update_add_flags(psw, a, b, r);
                if (op.dst) p_reg[op.dst] = out_r;
                else { psw &= ~(V810_PSW_S); psw |= V810_PSW_Z; }
                break;
            }
            case V810MicroKind::AddImm5: {
                uint32_t a = p_reg[op.dst];
                uint32_t b = static_cast<uint32_t>(op.imm);
                uint32_t r = a + b;
                uint32_t out_r = op.dst ? r : 0u;
                update_add_flags(psw, a, b, r);
                if (op.dst) p_reg[op.dst] = out_r;
                else { psw &= ~(V810_PSW_S); psw |= V810_PSW_Z; }
                break;
            }
            case V810MicroKind::SubReg: {
                uint32_t a = p_reg[op.dst];
                uint32_t b = p_reg[op.src];
                uint32_t r = a - b;
                update_sub_flags(psw, a, b, r);
                if (op.dst) p_reg[op.dst] = r;
                else { psw &= ~(V810_PSW_S); psw |= V810_PSW_Z; }
                break;
            }
            case V810MicroKind::CmpReg: {
                uint32_t a = p_reg[op.dst];
                uint32_t b = p_reg[op.src];
                update_sub_flags(psw, a, b, a - b);
                break;
            }
            case V810MicroKind::CmpImm5: {
                uint32_t a = p_reg[op.dst];
                uint32_t b = static_cast<uint32_t>(op.imm);
                update_sub_flags(psw, a, b, a - b);
                break;
            }
            case V810MicroKind::AndReg: {
                uint32_t r = op.dst ? (p_reg[op.dst] & p_reg[op.src]) : 0u;
                update_zs(psw, r);
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::OrReg: {
                uint32_t r = op.dst ? (p_reg[op.dst] | p_reg[op.src]) : 0u;
                update_zs(psw, r);
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::XorReg: {
                uint32_t r = op.dst ? (p_reg[op.dst] ^ p_reg[op.src]) : 0u;
                update_zs(psw, r);
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::ShlImm: {
                uint32_t v = p_reg[op.dst];
                uint32_t sh = static_cast<uint32_t>(op.imm) & 0x1Fu;
                uint32_t r = op.dst ? (v << sh) : 0u;
                update_zs(psw, r);
                if (sh && ((v >> (32u - sh)) & 1u)) psw |= V810_PSW_CY;
                else psw &= ~V810_PSW_CY;
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::ShrImm: {
                uint32_t v = p_reg[op.dst];
                uint32_t sh = static_cast<uint32_t>(op.imm) & 0x1Fu;
                uint32_t r = op.dst ? (v >> sh) : 0u;
                update_zs(psw, r);
                if (sh && ((v >> (sh - 1u)) & 1u)) psw |= V810_PSW_CY;
                else psw &= ~V810_PSW_CY;
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::SarImm: {
                int32_t v = static_cast<int32_t>(p_reg[op.dst]);
                uint32_t sh = static_cast<uint32_t>(op.imm) & 0x1Fu;
                uint32_t r = op.dst ? static_cast<uint32_t>(v >> sh) : 0u;
                update_zs(psw, r);
                if (sh && ((static_cast<uint32_t>(v) >> (sh - 1u)) & 1u)) psw |= V810_PSW_CY;
                else psw &= ~V810_PSW_CY;
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::Movea:
                if (op.dst) p_reg[op.dst] = p_reg[op.src] + static_cast<uint32_t>(op.imm);
                break;
            case V810MicroKind::Addi: {
                uint32_t a = p_reg[op.src];
                uint32_t b = static_cast<uint32_t>(op.imm);
                uint32_t r = a + b;
                update_add_flags(psw, a, b, r);
                if (op.dst) p_reg[op.dst] = r;
                else { psw &= ~(V810_PSW_S); psw |= V810_PSW_Z; }
                break;
            }
            case V810MicroKind::Andi: {
                uint32_t r = op.dst ? (p_reg[op.src] & static_cast<uint32_t>(op.imm)) : 0u;
                update_zs(psw, r);
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::Ori: {
                uint32_t r = op.dst ? (p_reg[op.src] | static_cast<uint32_t>(op.imm)) : 0u;
                update_zs(psw, r);
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::Xori: {
                uint32_t r = op.dst ? (p_reg[op.src] ^ static_cast<uint32_t>(op.imm)) : 0u;
                update_zs(psw, r);
                if (op.dst) p_reg[op.dst] = r;
                break;
            }
            case V810MicroKind::Movhi:
                if (op.dst) p_reg[op.dst] = p_reg[op.src] + (static_cast<uint32_t>(op.imm) << 16);
                break;
            case V810MicroKind::JalExit:
                p_reg[31] = op.next_pc;
                break;
            case V810MicroKind::JrExit:
            case V810MicroKind::Nop:
                break;
        }
    }
    p_reg[0] = 0;
    out_pc = blk->end_pc;
    return blk->total_cycles;
}

} // namespace storm
