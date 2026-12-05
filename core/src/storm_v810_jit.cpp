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
  #include <sys/syscall.h>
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
/* Fast x86-64 machine-code emitter for V810 SuperBlocks (Mov + ALU + Logic + Shifts + Branch Exits).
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
        emit8(0xB8); emit32(return_cycles); /* mov eax, return_cycles */
        emit8(0x41); emit8(0x5D); /* pop r13 */
        emit8(0x41); emit8(0x5C); /* pop r12 */
        emit8(0x5B);              /* pop rbx */
        emit8(0xC3);              /* ret */
    }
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
            /* mov ebx, dword ptr [r12 + idx*4] */
            emit8(0x41); emit8(0x8B); emit8(0x5C); emit8(0x24); emit8(static_cast<uint8_t>(idx * 4));
        }
    }
    void store_eax_reg(uint8_t idx) {
        if (idx == 0) return;
        /* mov dword ptr [r12 + idx*4], eax (does not affect EFLAGS) */
        emit8(0x41); emit8(0x89); emit8(0x44); emit8(0x24); emit8(static_cast<uint8_t>(idx * 4));
    }
    void store_imm32_reg(uint8_t idx, uint32_t imm) {
        if (idx == 0) return;
        /* mov dword ptr [r12 + idx*4], imm32 */
        emit8(0x41); emit8(0xC7); emit8(0x44); emit8(0x24); emit8(static_cast<uint8_t>(idx * 4));
        emit32(imm);
    }
    void emit_update_flags_arith() {
        /* EFLAGS currently holds ZF, SF, OF, CF from ADD/SUB/CMP */
        emit8(0x0F); emit8(0x94); emit8(0xC1); /* setz cl */
        emit8(0x0F); emit8(0x98); emit8(0xC2); /* sets dl */
        emit8(0x0F); emit8(0x90); emit8(0xC3); /* seto bl */
        emit8(0x0F); emit8(0x92); emit8(0xC0); /* setc al */
        emit8(0x83); emit8(0xE0); emit8(0x01); /* and eax, 1 */
        emit8(0xC1); emit8(0xE0); emit8(0x03); /* shl eax, 3 (CY) */
        emit8(0x83); emit8(0xE3); emit8(0x01); /* and ebx, 1 */
        emit8(0xC1); emit8(0xE3); emit8(0x02); /* shl ebx, 2 (OV) */
        emit8(0x09); emit8(0xD8);              /* or eax, ebx */
        emit8(0x83); emit8(0xE2); emit8(0x01); /* and edx, 1 */
        emit8(0xC1); emit8(0xE2); emit8(0x01); /* shl edx, 1 (S) */
        emit8(0x09); emit8(0xD0);              /* or eax, edx */
        emit8(0x83); emit8(0xE1); emit8(0x01); /* and ecx, 1 (Z) */
        emit8(0x09); emit8(0xC8);              /* or eax, ecx */
        emit8(0x41); emit8(0x8B); emit8(0x4D); emit8(0x00); /* mov ecx, [r13] */
        emit8(0x83); emit8(0xE1); emit8(0xF0); /* and ecx, ~0xF */
        emit8(0x09); emit8(0xC1);              /* or ecx, eax */
        emit8(0x41); emit8(0x89); emit8(0x4D); emit8(0x00); /* mov [r13], ecx */
    }
    void emit_update_flags_zs() {
        /* EFLAGS holds ZF, SF from AND/OR/XOR; clear OV, keep CY */
        emit8(0x0F); emit8(0x94); emit8(0xC1); /* setz cl */
        emit8(0x0F); emit8(0x98); emit8(0xC2); /* sets dl */
        emit8(0x41); emit8(0x8B); emit8(0x5D); emit8(0x00); /* mov ebx, [r13] */
        emit8(0x83); emit8(0xE3); emit8(0xF8); /* and ebx, ~0x7 */
        emit8(0x83); emit8(0xE2); emit8(0x01); /* and edx, 1 */
        emit8(0xC1); emit8(0xE2); emit8(0x01); /* shl edx, 1 */
        emit8(0x09); emit8(0xD3);              /* or ebx, edx */
        emit8(0x83); emit8(0xE1); emit8(0x01); /* and ecx, 1 */
        emit8(0x09); emit8(0xCB);              /* or ebx, ecx */
        emit8(0x41); emit8(0x89); emit8(0x5D); emit8(0x00); /* mov [r13], ebx */
    }
    void emit_update_flags_zsc(bool has_cf) {
        emit8(0x0F); emit8(0x94); emit8(0xC1); /* setz cl */
        emit8(0x0F); emit8(0x98); emit8(0xC2); /* sets dl */
        if (has_cf) {
            emit8(0x0F); emit8(0x92); emit8(0xC0); /* setc al */
            emit8(0x83); emit8(0xE0); emit8(0x01);
            emit8(0xC1); emit8(0xE0); emit8(0x03);
        }
        emit8(0x41); emit8(0x8B); emit8(0x5D); emit8(0x00); /* mov ebx, [r13] */
        emit8(0x83); emit8(0xE3); emit8(0xF0); /* and ebx, ~0xF */
        if (has_cf) {
            emit8(0x09); emit8(0xC3); /* or ebx, eax */
        }
        emit8(0x83); emit8(0xE2); emit8(0x01);
        emit8(0xC1); emit8(0xE2); emit8(0x01);
        emit8(0x09); emit8(0xD3); /* or ebx, edx */
        emit8(0x83); emit8(0xE1); emit8(0x01);
        emit8(0x09); emit8(0xCB); /* or ebx, ecx */
        emit8(0x41); emit8(0x89); emit8(0x5D); emit8(0x00); /* mov [r13], ebx */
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
    void load_reg(uint8_t wreg, uint8_t idx) {
        if (idx == 0) {
            emit32(0x52800000u | wreg); /* movz wreg, #0 */
        } else {
            emit32(0xB9400000u | (static_cast<uint32_t>(idx & 0x1Fu) << 10) | wreg);
        }
    }
    void store_w2_reg(uint8_t idx) {
        if (idx == 0) return;
        emit32(0xB9000002u | (static_cast<uint32_t>(idx & 0x1Fu) << 10));
    }
    void emit_mov_wreg_imm32(uint8_t wreg, uint32_t v) {
        emit32(0x52800000u | ((v & 0xFFFFu) << 5) | wreg);
        if (v >> 16) {
            emit32(0x72A00000u | (((v >> 16) & 0xFFFFu) << 5) | wreg);
        }
    }
    void emit_update_flags_arith(bool carry_is_borrow) {
        emit32(0x1A9F17E4u); /* cset w4, eq (Z) */
        emit32(0x1A9F57E5u); /* cset w5, mi (S) */
        emit32(0x1A9F77E6u); /* cset w6, vs (OV) */
        emit32(carry_is_borrow ? 0x1A9F27E7u : 0x1A9F37E7u); /* cset w7, cc/cs (CY) */
        emit32(0x2A050484u); /* orr w4, w4, w5, lsl #1 */
        emit32(0x2A060884u); /* orr w4, w4, w6, lsl #2 */
        emit32(0x2A070C84u); /* orr w4, w4, w7, lsl #3 */
        emit32(0xB9400025u); /* ldr w5, [x1] */
        emit32(0x53047CA5u); /* lsr w5, w5, #4 */
        emit32(0x531C6CA5u); /* lsl w5, w5, #4 */
        emit32(0x2A0400A5u); /* orr w5, w5, w4 */
        emit32(0xB9000025u); /* str w5, [x1] */
    }
    void emit_update_flags_zs() {
        emit32(0x1A9F17E4u); /* cset w4, eq (Z) */
        emit32(0x1A9F57E5u); /* cset w5, mi (S) */
        emit32(0x2A050484u); /* orr w4, w4, w5, lsl #1 */
        emit32(0xB9400025u); /* ldr w5, [x1] */
        emit32(0x53037CA5u); /* lsr w5, w5, #3 (preserve CY bit 3) */
        emit32(0x531D70A5u); /* lsl w5, w5, #3 */
        emit32(0x2A0400A5u); /* orr w5, w5, w4 */
        emit32(0xB9000025u); /* str w5, [x1] */
    }
    void emit_update_flags_zsc(bool carry_from_w7) {
        emit32(0x1A9F17E4u); /* cset w4, eq (Z) */
        emit32(0x1A9F57E5u); /* cset w5, mi (S) */
        emit32(0x2A050484u); /* orr w4, w4, w5, lsl #1 */
        if (carry_from_w7) {
            emit32(0x2A070C84u); /* orr w4, w4, w7, lsl #3 */
        }
        emit32(0xB9400025u); /* ldr w5, [x1] */
        emit32(0x53047CA5u); /* lsr w5, w5, #4 */
        emit32(0x531C6CA5u); /* lsl w5, w5, #4 */
        emit32(0x2A0400A5u); /* orr w5, w5, w4 */
        emit32(0xB9000025u); /* str w5, [x1] */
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
    const size_t arena_size = std::clamp(bytes, static_cast<size_t>(512u * 1024u), static_cast<size_t>(8u * 1024u * 1024u));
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
        rx_arena_ = code_arena_;
        code_arena_cap_ = arena_size;
        code_arena_used_ = 0;
        wx_allowed_ = true;
    } else {
#ifdef __NR_memfd_create
        int fd = static_cast<int>(syscall(__NR_memfd_create, "storm_v810_jit", 1u));
        if (fd >= 0) {
            if (ftruncate(fd, static_cast<off_t>(arena_size)) == 0) {
                void* rw = mmap(nullptr, arena_size, PROT_READ | PROT_WRITE, MAP_SHARED, fd, 0);
                void* rx = mmap(nullptr, arena_size, PROT_READ | PROT_EXEC, MAP_SHARED, fd, 0);
                if (rw != MAP_FAILED && rx != MAP_FAILED) {
                    memfd_ = fd;
                    code_arena_ = static_cast<uint8_t*>(rw);
                    rx_arena_ = static_cast<uint8_t*>(rx);
                    code_arena_cap_ = arena_size;
                    code_arena_used_ = 0;
                    wx_allowed_ = true;
                } else {
                    if (rw != MAP_FAILED) munmap(rw, arena_size);
                    if (rx != MAP_FAILED) munmap(rx, arena_size);
                    close(fd);
                }
            } else {
                close(fd);
            }
        }
#endif
    }
#endif
}

void V810JitRuntime::free_code_arena() {
    if (!code_arena_) return;
#if defined(_WIN32)
    VirtualFree(code_arena_, 0, MEM_RELEASE);
#else
    if (rx_arena_ && rx_arena_ != code_arena_) munmap(rx_arena_, code_arena_cap_);
    munmap(code_arena_, code_arena_cap_);
    if (memfd_ >= 0) { close(memfd_); memfd_ = -1; }
#endif
    rx_arena_ = nullptr;
    code_arena_ = nullptr;
    code_arena_cap_ = 0;
    code_arena_used_ = 0;
    wx_allowed_ = false;
}

void V810JitRuntime::init(size_t budget_bytes) {
    table_.assign(kFastDispatchSize, V810SuperBlock{});
    std::memset(code_page_bitmap_, 0, sizeof(code_page_bitmap_));
    ++generation_;
    if (!code_arena_) {
        alloc_code_arena(budget_bytes / 16u);
    } else {
        code_arena_used_ = 0;
    }
}

void V810JitRuntime::reset() {
    ++generation_;
    for (auto& b : table_) {
        b.valid = 0;
        b.jit_fn = nullptr;
        b.chained_next = nullptr;
    }
    std::memset(code_page_bitmap_, 0, sizeof(code_page_bitmap_));
    code_arena_used_ = 0;
}

void V810JitRuntime::invalidate_page(uint32_t addr) {
    const uint32_t page = (addr >> 12) & 0xFFFFu;
    const uint64_t bit = 1ull << (page & 63u);
    if (code_page_bitmap_[page >> 6] & bit) {
        reset();
    }
}

void V810JitRuntime::optimize_superblock(V810SuperBlock& blk) {
    uint8_t out_n = 0;
    for (uint8_t i = 0; i < blk.op_count; ++i) {
        V810MicroOp op = blk.ops[i];

        /* Eliminate no-op MOV rX, rX and pure non-flag writes to r0 */
        if (op.kind == V810MicroKind::MovReg && (op.dst == op.src || op.dst == 0)) {
            continue;
        }
        if ((op.kind == V810MicroKind::MovImm5 || op.kind == V810MicroKind::Movea ||
             op.kind == V810MicroKind::Movhi || op.kind == V810MicroKind::LoadConst32) &&
            op.dst == 0) {
            continue;
        }

        /* Constant-fold Movea / Movhi from r0 into LoadConst32 */
        if (op.kind == V810MicroKind::Movea && op.src == 0) {
            op.kind = V810MicroKind::LoadConst32;
        } else if (op.kind == V810MicroKind::Movhi && op.src == 0) {
            op.kind = V810MicroKind::LoadConst32;
            op.imm = static_cast<int32_t>(static_cast<uint32_t>(op.imm) << 16);
        }

        /* Peephole fusion: Movhi/LoadConst32 dst + Movea dst, imm16, dst -> single LoadConst32 */
        if (out_n > 0 && blk.ops[out_n - 1].kind == V810MicroKind::LoadConst32 &&
            op.kind == V810MicroKind::Movea && op.dst == op.src && op.dst == blk.ops[out_n - 1].dst) {
            uint32_t combined = static_cast<uint32_t>(blk.ops[out_n - 1].imm) + static_cast<uint32_t>(op.imm);
            blk.ops[out_n - 1].imm = static_cast<int32_t>(combined);
            blk.ops[out_n - 1].cycles += op.cycles;
            continue;
        }

        blk.ops[out_n++] = op;
    }
    blk.op_count = out_n;
}

bool V810JitRuntime::try_emit_native(V810SuperBlock& blk) {
#if defined(_M_X64) || defined(__x86_64__)
    if (!wx_allowed_ || !code_arena_ || blk.op_count == 0) return false;

    for (uint8_t i = 0; i < blk.op_count; ++i) {
        const auto& op = blk.ops[i];
        /* Exclude rare ALU ops targeting r0 (except CMP which ignores dst); keep everything else native */
        if (op.dst == 0 && op.kind != V810MicroKind::CmpReg && op.kind != V810MicroKind::CmpImm5 &&
            op.kind != V810MicroKind::JrExit && op.kind != V810MicroKind::JalExit &&
            op.kind != V810MicroKind::Nop) {
            return false;
        }
    }

    if (code_arena_used_ + 2048 > code_arena_cap_) return false;
    size_t aligned = (code_arena_used_ + 15u) & ~static_cast<size_t>(15u);
    X64Emitter em{code_arena_ + aligned, code_arena_cap_ - aligned, 0, false};
    em.emit_prologue();

    for (uint8_t i = 0; i < blk.op_count; ++i) {
        const auto& op = blk.ops[i];
        switch (op.kind) {
            case V810MicroKind::Nop:
            case V810MicroKind::JrExit:
                break;
            case V810MicroKind::JalExit:
                em.store_imm32_reg(31, op.next_pc);
                break;
            case V810MicroKind::MovReg:
                em.load_reg_eax(op.src);
                em.store_eax_reg(op.dst);
                break;
            case V810MicroKind::MovImm5:
            case V810MicroKind::LoadConst32:
                em.store_imm32_reg(op.dst, static_cast<uint32_t>(op.imm));
                break;
            case V810MicroKind::Movea:
                em.load_reg_eax(op.src);
                em.emit8(0x05); /* add eax, imm32 */
                em.emit32(static_cast<uint32_t>(op.imm));
                em.store_eax_reg(op.dst);
                break;
            case V810MicroKind::Movhi:
                em.load_reg_eax(op.src);
                em.emit8(0x05); /* add eax, imm32 */
                em.emit32(static_cast<uint32_t>(op.imm) << 16);
                em.store_eax_reg(op.dst);
                break;
            case V810MicroKind::AddReg:
                em.load_reg_eax(op.dst);
                em.load_reg_ebx(op.src);
                em.emit8(0x01); em.emit8(0xD8); /* add eax, ebx */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_arith();
                break;
            case V810MicroKind::AddImm5:
                em.load_reg_eax(op.dst);
                em.emit8(0x05); /* add eax, imm32 */
                em.emit32(static_cast<uint32_t>(op.imm));
                em.store_eax_reg(op.dst);
                em.emit_update_flags_arith();
                break;
            case V810MicroKind::Addi:
                em.load_reg_eax(op.src);
                em.emit8(0x05); /* add eax, imm32 */
                em.emit32(static_cast<uint32_t>(op.imm));
                em.store_eax_reg(op.dst);
                em.emit_update_flags_arith();
                break;
            case V810MicroKind::SubReg:
                em.load_reg_eax(op.dst);
                em.load_reg_ebx(op.src);
                em.emit8(0x29); em.emit8(0xD8); /* sub eax, ebx */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_arith();
                break;
            case V810MicroKind::CmpReg:
                em.load_reg_eax(op.dst);
                em.load_reg_ebx(op.src);
                em.emit8(0x39); em.emit8(0xD8); /* cmp eax, ebx */
                em.emit_update_flags_arith();
                break;
            case V810MicroKind::CmpImm5:
                em.load_reg_eax(op.dst);
                em.emit8(0x3D); /* cmp eax, imm32 */
                em.emit32(static_cast<uint32_t>(op.imm));
                em.emit_update_flags_arith();
                break;
            case V810MicroKind::AndReg:
                em.load_reg_eax(op.dst);
                em.load_reg_ebx(op.src);
                em.emit8(0x21); em.emit8(0xD8); /* and eax, ebx */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::OrReg:
                em.load_reg_eax(op.dst);
                em.load_reg_ebx(op.src);
                em.emit8(0x09); em.emit8(0xD8); /* or eax, ebx */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::XorReg:
                em.load_reg_eax(op.dst);
                em.load_reg_ebx(op.src);
                em.emit8(0x31); em.emit8(0xD8); /* xor eax, ebx */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::Andi:
                em.load_reg_eax(op.src);
                em.emit8(0x25); em.emit32(static_cast<uint32_t>(op.imm)); /* and eax, imm32 */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::Ori:
                em.load_reg_eax(op.src);
                em.emit8(0x0D); em.emit32(static_cast<uint32_t>(op.imm)); /* or eax, imm32 */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::Xori:
                em.load_reg_eax(op.src);
                em.emit8(0x35); em.emit32(static_cast<uint32_t>(op.imm)); /* xor eax, imm32 */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::NotReg:
                em.load_reg_eax(op.src);
                em.emit8(0xF7); em.emit8(0xD0); /* not eax */
                em.emit8(0x85); em.emit8(0xC0); /* test eax, eax */
                em.store_eax_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::ShlReg:
            case V810MicroKind::ShrReg:
            case V810MicroKind::SarReg:
                return false;
            case V810MicroKind::ShlImm: {
                const uint8_t sh = static_cast<uint8_t>(op.imm) & 0x1Fu;
                em.load_reg_eax(op.dst);
                if (sh == 0) {
                    em.emit8(0x85); em.emit8(0xC0); /* test eax, eax */
                    em.emit_update_flags_zsc(false);
                } else {
                    em.emit8(0xC1); em.emit8(0xE0); em.emit8(sh);
                    em.store_eax_reg(op.dst);
                    em.emit_update_flags_zsc(true);
                }
                break;
            }
            case V810MicroKind::ShrImm: {
                const uint8_t sh = static_cast<uint8_t>(op.imm) & 0x1Fu;
                em.load_reg_eax(op.dst);
                if (sh == 0) {
                    em.emit8(0x85); em.emit8(0xC0);
                    em.emit_update_flags_zsc(false);
                } else {
                    em.emit8(0xC1); em.emit8(0xE8); em.emit8(sh);
                    em.store_eax_reg(op.dst);
                    em.emit_update_flags_zsc(true);
                }
                break;
            }
            case V810MicroKind::SarImm: {
                const uint8_t sh = static_cast<uint8_t>(op.imm) & 0x1Fu;
                em.load_reg_eax(op.dst);
                if (sh == 0) {
                    em.emit8(0x85); em.emit8(0xC0);
                    em.emit_update_flags_zsc(false);
                } else {
                    em.emit8(0xC1); em.emit8(0xF8); em.emit8(sh);
                    em.store_eax_reg(op.dst);
                    em.emit_update_flags_zsc(true);
                }
                break;
            }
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

    if (code_arena_used_ + 2048 > code_arena_cap_) return false;
    size_t aligned = (code_arena_used_ + 15u) & ~static_cast<size_t>(15u);
    Arm64Emitter em{reinterpret_cast<uint32_t*>(code_arena_ + aligned), (code_arena_cap_ - aligned) / 4u, 0, false};

    for (uint8_t i = 0; i < blk.op_count; ++i) {
        const auto& op = blk.ops[i];
        switch (op.kind) {
            case V810MicroKind::Nop:
            case V810MicroKind::JrExit:
                break;
            case V810MicroKind::JalExit:
                em.emit_mov_wreg_imm32(2, op.next_pc);
                em.store_w2_reg(31);
                break;
            case V810MicroKind::MovReg:
                em.load_reg(2, op.src);
                em.store_w2_reg(op.dst);
                break;
            case V810MicroKind::MovImm5:
            case V810MicroKind::LoadConst32:
                em.emit_mov_wreg_imm32(2, static_cast<uint32_t>(op.imm));
                em.store_w2_reg(op.dst);
                break;
            case V810MicroKind::Movea:
                em.load_reg(2, op.src);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm));
                em.emit32(0x0B030042u); /* add w2, w2, w3 */
                em.store_w2_reg(op.dst);
                break;
            case V810MicroKind::Movhi:
                em.load_reg(2, op.src);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm) << 16);
                em.emit32(0x0B030042u); /* add w2, w2, w3 */
                em.store_w2_reg(op.dst);
                break;
            case V810MicroKind::AddReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x2B030042u); /* adds w2, w2, w3 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_arith(false);
                break;
            case V810MicroKind::AddImm5:
                em.load_reg(2, op.dst);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm));
                em.emit32(0x2B030042u); /* adds w2, w2, w3 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_arith(false);
                break;
            case V810MicroKind::Addi:
                em.load_reg(2, op.src);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm));
                em.emit32(0x2B030042u); /* adds w2, w2, w3 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_arith(false);
                break;
            case V810MicroKind::SubReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x6B030042u); /* subs w2, w2, w3 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_arith(true);
                break;
            case V810MicroKind::CmpReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x6B03005Fu); /* cmp w2, w3 (subs wzr, w2, w3) */
                em.emit_update_flags_arith(true);
                break;
            case V810MicroKind::CmpImm5:
                em.load_reg(2, op.dst);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm));
                em.emit32(0x6B03005Fu); /* cmp w2, w3 */
                em.emit_update_flags_arith(true);
                break;
            case V810MicroKind::AndReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x6A030042u); /* ands w2, w2, w3 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::Andi:
                em.load_reg(2, op.src);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm));
                em.emit32(0x6A030042u); /* ands w2, w2, w3 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::OrReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x2A030042u); /* orr w2, w2, w3 */
                em.emit32(0x6A02005Fu); /* tst w2, w2 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::Ori:
                em.load_reg(2, op.src);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm));
                em.emit32(0x2A030042u);
                em.emit32(0x6A02005Fu);
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::XorReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x4A030042u); /* eor w2, w2, w3 */
                em.emit32(0x6A02005Fu); /* tst w2, w2 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::Xori:
                em.load_reg(2, op.src);
                em.emit_mov_wreg_imm32(3, static_cast<uint32_t>(op.imm));
                em.emit32(0x4A030042u);
                em.emit32(0x6A02005Fu);
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::NotReg:
                em.load_reg(3, op.src);
                em.emit32(0x2A2303E2u); /* mvn w2, w3 */
                em.emit32(0x6A02005Fu); /* tst w2, w2 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zs();
                break;
            case V810MicroKind::ShlReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x72001063u); /* ands w3, w3, #31 */
                em.emit32(0x52800007u); /* mov w7, #0 */
                em.emit32(0x340000A3u); /* cbz w3, +5 */
                em.emit32(0x52800404u); /* mov w4, #32 */
                em.emit32(0x4B030084u); /* sub w4, w4, w3 */
                em.emit32(0x1AC42447u); /* lsrv w7, w2, w4 */
                em.emit32(0x120000E7u); /* and w7, w7, #1 */
                em.emit32(0x1AC32042u); /* lslv w2, w2, w3 */
                em.emit32(0x6A02005Fu); /* tst w2, w2 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zsc(true);
                break;
            case V810MicroKind::ShrReg:
            case V810MicroKind::SarReg:
                em.load_reg(2, op.dst);
                em.load_reg(3, op.src);
                em.emit32(0x72001063u); /* ands w3, w3, #31 */
                em.emit32(0x52800007u); /* mov w7, #0 */
                em.emit32(0x34000083u); /* cbz w3, +4 */
                em.emit32(0x51000464u); /* sub w4, w3, #1 */
                em.emit32(0x1AC42447u); /* lsrv w7, w2, w4 */
                em.emit32(0x120000E7u); /* and w7, w7, #1 */
                em.emit32(op.kind == V810MicroKind::ShrReg ? 0x1AC32442u : 0x1AC32842u); /* lsrv / asrv */
                em.emit32(0x6A02005Fu); /* tst w2, w2 */
                em.store_w2_reg(op.dst);
                em.emit_update_flags_zsc(true);
                break;
            case V810MicroKind::ShlImm: {
                const uint32_t sh = static_cast<uint32_t>(op.imm) & 0x1Fu;
                em.load_reg(2, op.dst);
                if (sh == 0) {
                    em.emit32(0x6A02005Fu); /* tst w2, w2 */
                    em.emit_update_flags_zsc(false);
                } else {
                    const uint32_t bit = 32u - sh;
                    em.emit32(0x53000047u | (bit << 16) | (bit << 10)); /* ubfx w7, w2, #(32-sh), #1 */
                    em.emit32(0x53000042u | (((32u - sh) & 31u) << 16) | ((31u - sh) << 10)); /* lsl w2, w2, #sh */
                    em.emit32(0x6A02005Fu); /* tst w2, w2 */
                    em.store_w2_reg(op.dst);
                    em.emit_update_flags_zsc(true);
                }
                break;
            }
            case V810MicroKind::ShrImm: {
                const uint32_t sh = static_cast<uint32_t>(op.imm) & 0x1Fu;
                em.load_reg(2, op.dst);
                if (sh == 0) {
                    em.emit32(0x6A02005Fu);
                    em.emit_update_flags_zsc(false);
                } else {
                    const uint32_t bit = sh - 1u;
                    em.emit32(0x53000047u | (bit << 16) | (bit << 10)); /* ubfx w7, w2, #(sh-1), #1 */
                    em.emit32(0x53007C42u | (sh << 16)); /* lsr w2, w2, #sh */
                    em.emit32(0x6A02005Fu);
                    em.store_w2_reg(op.dst);
                    em.emit_update_flags_zsc(true);
                }
                break;
            }
            case V810MicroKind::SarImm: {
                const uint32_t sh = static_cast<uint32_t>(op.imm) & 0x1Fu;
                em.load_reg(2, op.dst);
                if (sh == 0) {
                    em.emit32(0x6A02005Fu);
                    em.emit_update_flags_zsc(false);
                } else {
                    const uint32_t bit = sh - 1u;
                    em.emit32(0x53000047u | (bit << 16) | (bit << 10)); /* ubfx w7, w2, #(sh-1), #1 */
                    em.emit32(0x13007C42u | (sh << 16)); /* asr w2, w2, #sh */
                    em.emit32(0x6A02005Fu);
                    em.store_w2_reg(op.dst);
                    em.emit_update_flags_zsc(true);
                }
                break;
            }
        }
    }
    em.emit_epilogue(blk.total_cycles);
    if (em.overflow) return false;
    size_t bytes_written = em.pos * 4u;
    uint8_t* exec_ptr = (rx_arena_ ? rx_arena_ : code_arena_) + aligned;
    __builtin___clear_cache(reinterpret_cast<char*>(exec_ptr),
                            reinterpret_cast<char*>(exec_ptr + bytes_written));
    blk.jit_fn = reinterpret_cast<V810JitEntryFn>(exec_ptr);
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
    if (slot.start_pc == start_pc && slot.generation == generation_) {
        if (slot.valid == 2) {
            return nullptr;
        }
        if (slot.valid == 1) {
            if (slot.total_cycles <= max_cycles) {
                engine.on_cache_hit();
                ++slot.exec_count;
                const uint32_t jit_thresh = (engine.mode() >= STORM_COMPILER_MAX) ? 4u : 8u;
                if (!slot.jit_fn && slot.exec_count >= jit_thresh && engine.mode() >= STORM_COMPILER_TURBO) {
                    if (try_emit_native(slot)) {
                        engine.on_native_jit_block(slot.jit_code_size);
                    }
                }
                /* Opportunistic direct SuperBlock chaining when next PC is already compiled */
                if (!slot.chained_next || slot.chained_gen != generation_) {
                    const size_t next_idx = (slot.end_pc >> 1) & kFastDispatchMask;
                    V810SuperBlock& next_cand = table_[next_idx];
                    if (next_cand.valid == 1 && next_cand.start_pc == slot.end_pc && next_cand.generation == generation_) {
                        slot.chained_next = &next_cand;
                        slot.chained_gen = generation_;
                    }
                }
                return &slot;
            }
            return nullptr;
        }
    }

    /* Decode a contiguous V810 SuperBlock (up to 48 micro-ops) */
    engine.on_cache_miss();
    V810SuperBlock built{};
    built.start_pc = start_pc;
    built.generation = generation_;
    built.exec_count = 1;

    uint32_t pc = start_pc;
    uint32_t cyc = 0;
    bool keep_decoding = true;

    while (keep_decoding && built.op_count < 48 && cyc + 4 <= max_cycles) {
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
            case 0x00: mop.kind = V810MicroKind::MovReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x01: mop.kind = V810MicroKind::AddReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x02: mop.kind = V810MicroKind::SubReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x03: mop.kind = V810MicroKind::CmpReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x04: mop.kind = V810MicroKind::ShlReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x05: mop.kind = V810MicroKind::ShrReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x07: mop.kind = V810MicroKind::SarReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x0C: mop.kind = V810MicroKind::OrReg;   mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x0D: mop.kind = V810MicroKind::AndReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x0E: mop.kind = V810MicroKind::XorReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x0F: mop.kind = V810MicroKind::NotReg;  mop.src = arg1; mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x10: mop.kind = V810MicroKind::MovImm5; mop.imm = sext5(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x11: mop.kind = V810MicroKind::AddImm5; mop.imm = sext5(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x13: mop.kind = V810MicroKind::CmpImm5; mop.imm = sext5(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x14: mop.kind = V810MicroKind::ShlImm;  mop.imm = static_cast<int32_t>(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x15: mop.kind = V810MicroKind::ShrImm;  mop.imm = static_cast<int32_t>(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x17: mop.kind = V810MicroKind::SarImm;  mop.imm = static_cast<int32_t>(arg1); mop.dst = arg2; mop.len_bytes = 2; mop.cycles = 1; break;
            case 0x28:
            case 0x29:
            case 0x2C:
            case 0x2D:
            case 0x2E:
            case 0x2F: {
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
            case 0x2B: /* JAL disp26 */ {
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

    if (built.op_count >= 2) {
        built.end_pc = built.ends_with_jump ? built.jump_target_pc : pc;
        built.total_cycles = cyc;
        optimize_superblock(built);
    }

    if (built.op_count < 2) {
        if (slot.valid != 1 || slot.generation != generation_) {
            slot.start_pc = start_pc;
            slot.generation = generation_;
            slot.valid = 2;
            slot.jit_fn = nullptr;
            slot.chained_next = nullptr;
            const uint32_t page = (start_pc >> 12) & 0xFFFFu;
            code_page_bitmap_[page >> 6] |= (1ull << (page & 63u));
        }
        return nullptr;
    }

    const uint32_t page = (start_pc >> 12) & 0xFFFFu;
    code_page_bitmap_[page >> 6] |= (1ull << (page & 63u));

    built.valid = 1;
    slot = built;
    engine.on_block_compile(built.op_count * 16u);
    return &slot;
}

uint32_t V810JitRuntime::execute_superblock(
    V810SuperBlock* blk,
    uint32_t* p_reg,
    uint32_t* s_reg,
    uint32_t& out_pc,
    uint32_t max_cycles) {
    if (!blk) return 0;

    uint32_t total_cycles = 0;
    V810SuperBlock* cur = blk;
    for (int chain = 0; chain < 4 && cur; ++chain) {
        if (chain > 0 && max_cycles > 0 && (total_cycles + cur->total_cycles) > max_cycles) {
            break;
        }
        p_reg[0] = 0;
        if (cur->jit_fn) {
            total_cycles += cur->jit_fn(p_reg, &s_reg[5]);
            p_reg[0] = 0;
        } else {
            uint32_t& psw = s_reg[5];
            for (uint8_t i = 0; i < cur->op_count; ++i) {
                p_reg[0] = 0;
                const auto& op = cur->ops[i];
                switch (op.kind) {
                    case V810MicroKind::MovReg:
                        if (op.dst) p_reg[op.dst] = p_reg[op.src];
                        break;
                    case V810MicroKind::MovImm5:
                    case V810MicroKind::LoadConst32:
                        if (op.dst) p_reg[op.dst] = static_cast<uint32_t>(op.imm);
                        break;
                    case V810MicroKind::AddReg: {
                        uint32_t a = p_reg[op.dst];
                        uint32_t b = p_reg[op.src];
                        uint32_t r = a + b;
                        update_add_flags(psw, a, b, r);
                        if (op.dst) p_reg[op.dst] = r;
                        else { psw &= ~(V810_PSW_S); psw |= V810_PSW_Z; }
                        break;
                    }
                    case V810MicroKind::AddImm5: {
                        uint32_t a = p_reg[op.dst];
                        uint32_t b = static_cast<uint32_t>(op.imm);
                        uint32_t r = a + b;
                        update_add_flags(psw, a, b, r);
                        if (op.dst) p_reg[op.dst] = r;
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
                    case V810MicroKind::NotReg: {
                        uint32_t r = op.dst ? (~p_reg[op.src]) : (~p_reg[op.src]);
                        update_zs(psw, r);
                        if (op.dst) p_reg[op.dst] = r;
                        break;
                    }
                    case V810MicroKind::ShlReg: {
                        uint32_t v = p_reg[op.dst];
                        uint32_t sh = p_reg[op.src] & 0x1Fu;
                        uint32_t r = op.dst ? (v << sh) : 0u;
                        update_zs(psw, r);
                        if (sh && ((v >> (32u - sh)) & 1u)) psw |= V810_PSW_CY;
                        else psw &= ~V810_PSW_CY;
                        if (op.dst) p_reg[op.dst] = r;
                        break;
                    }
                    case V810MicroKind::ShrReg: {
                        uint32_t v = p_reg[op.dst];
                        uint32_t sh = p_reg[op.src] & 0x1Fu;
                        uint32_t r = op.dst ? (v >> sh) : 0u;
                        update_zs(psw, r);
                        if (sh && ((v >> (sh - 1u)) & 1u)) psw |= V810_PSW_CY;
                        else psw &= ~V810_PSW_CY;
                        if (op.dst) p_reg[op.dst] = r;
                        break;
                    }
                    case V810MicroKind::SarReg: {
                        int32_t v = static_cast<int32_t>(p_reg[op.dst]);
                        uint32_t sh = p_reg[op.src] & 0x1Fu;
                        uint32_t r = op.dst ? static_cast<uint32_t>(v >> sh) : 0u;
                        update_zs(psw, r);
                        if (sh && ((static_cast<uint32_t>(v) >> (sh - 1u)) & 1u)) psw |= V810_PSW_CY;
                        else psw &= ~V810_PSW_CY;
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
            total_cycles += cur->total_cycles;
        }
        out_pc = cur->end_pc;

        if (max_cycles == 0 || !cur->chained_next || cur->chained_gen != generation_ ||
            cur->chained_next->valid != 1 || cur->chained_next->start_pc != out_pc) {
            break;
        }
        cur = cur->chained_next;
    }
    return total_cycles;
}

} // namespace storm
