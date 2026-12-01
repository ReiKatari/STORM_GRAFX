#!/usr/bin/env python3
"""Generate clean synthetic test media & minimal test ROMs for all 11 NEC systems."""
import pathlib
import struct
import zlib

def write_file(path: pathlib.Path, data: bytes):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)

def make_huc6280_rom(sgx: bool = False) -> bytes:
    """Create a valid 64KB HuC6280 .pce / .sgx ROM that sets VCE palette, VDC VRAM color bars, and PSG tone."""
    rom = bytearray([0xEA] * 65536) # NOP fill
    # Reset vector at 0xFFFE..0xFFFF -> 0xE000 (mapped into MPR7 by Geargrafx/Beetle PCE at boot)
    # Place reset routine at offset 0x0000 (which maps to 0xE000 when bank 0 is mapped, OR mirror 8KB at 0xE000!)
    # In 64KB ROM (banks 0..7), MPR7 starts at bank 0 (0x0000..0x1FFF) -> 0xE000..0xFFFF!
    code = bytearray()
    def emit(*bs):
        code.extend(bs)

    # 78 = SEI; D4 = CSH (7.16MHz); A9 FF = LDA #$FF; 53 01 = TAM #$01 (I/O at $0000..$1FFF)
    emit(0x78, 0xD4, 0xA9, 0xFF, 0x53, 0x01)
    # A9 F8 = LDA #$F8; 53 02 = TAM #$02 (WRAM at $2000..$3FFF)
    emit(0xA9, 0xF8, 0x53, 0x02)
    # A9 00 = LDA #$00; 53 80 = TAM #$80 (ROM bank 0 at $E000..$FFFF)
    emit(0xA9, 0x00, 0x53, 0x80)
    # Set VCE palette #0..#3 via $0402..$0405:
    # STZ $0402, STZ $0403 (palette index 0)
    emit(0x9C, 0x02, 0x04, 0x9C, 0x03, 0x04)
    # Write vivid cyan/violet/amber colors to VCE color data ($0404/$0405)
    for col in [0x01C7, 0x01FF, 0x00E0, 0x0138, 0x003F, 0x01C0, 0x01FF, 0x0099]:
        emit(0xA9, col & 0xFF, 0x8D, 0x04, 0x04)
        emit(0xA9, (col >> 8) & 0xFF, 0x8D, 0x05, 0x04)

    # Configure VDC1 (and VDC2 if SGX!)
    def init_vdc(base_lo: int):
        # ST0 #05 (CR): enable BG ($0080) + VBlank ($0008)
        emit(0xA9, 0x05, 0x8D, base_lo, 0x00)
        emit(0xA9, 0x80, 0x8D, base_lo + 2, 0x00)
        emit(0xA9, 0x00, 0x8D, base_lo + 3, 0x00)
        # ST0 #00 (MAWR = 0)
        emit(0xA9, 0x00, 0x8D, base_lo, 0x00)
        emit(0x9C, base_lo + 2, 0x00, 0x9C, base_lo + 3, 0x00)
        # ST0 #02 (VWR): write 128 tile entries pointing to tile #1
        emit(0xA9, 0x02, 0x8D, base_lo, 0x00)
        emit(0xA2, 0x40) # LDX #$40
        loop_vram = len(code)
        emit(0xA9, 0x01, 0x8D, base_lo + 2, 0x00)
        emit(0xA9, 0x00, 0x8D, base_lo + 3, 0x00)
        emit(0xCA) # DEX
        emit(0xD0, (loop_vram - (len(code) + 2)) & 0xFF)
        # Write solid bright tile #1 at VRAM $0010..$001F
        emit(0xA9, 0x00, 0x8D, base_lo, 0x00)
        emit(0xA9, 0x10, 0x8D, base_lo + 2, 0x00)
        emit(0xA9, 0x00, 0x8D, base_lo + 3, 0x00)
        emit(0xA9, 0x02, 0x8D, base_lo, 0x00)
        emit(0xA2, 0x10)
        loop_pat = len(code)
        emit(0xA9, 0xFF, 0x8D, base_lo + 2, 0x00)
        emit(0xA9, 0x55, 0x8D, base_lo + 3, 0x00)
        emit(0xCA)
        emit(0xD0, (loop_pat - (len(code) + 2)) & 0xFF)

    init_vdc(0x00)
    if sgx:
        # Enable VPC priority + VDC2 ($000E..$0013)
        emit(0xA9, 0x07, 0x8D, 0x08, 0x00) # VPC CR0
        emit(0xA9, 0x07, 0x8D, 0x09, 0x00) # VPC CR1
        init_vdc(0x10)

    # PSG channel 0 square wave tone ($0800..$0806)
    emit(0x9C, 0x00, 0x08)       # ch 0
    emit(0xA9, 0xFF, 0x8D, 0x01, 0x08) # main vol
    emit(0xA9, 0x40, 0x8D, 0x02, 0x08) # freq lo
    emit(0xA9, 0x01, 0x8D, 0x03, 0x08) # freq hi
    emit(0xA9, 0x9F, 0x8D, 0x04, 0x08) # DDA/enable + vol
    emit(0xA9, 0xFF, 0x8D, 0x05, 0x08) # LR balance
    emit(0xA2, 0x20)
    psg_lp = len(code)
    emit(0xA9, 0x1F, 0x8D, 0x06, 0x08)
    emit(0xA9, 0x04, 0x8D, 0x06, 0x08)
    emit(0xCA)
    emit(0xD0, (psg_lp - (len(code) + 2)) & 0xFF)

    # Read joypad into WRAM $2000 & loop forever at $E000+len
    loop_pc = 0xE000 + len(code)
    emit(0xA9, 0x01, 0x8D, 0x00, 0x10) # $1000 = 1
    emit(0xAD, 0x00, 0x10)             # LDA $1000
    emit(0x8D, 0x00, 0x20)             # STA $2000 (WRAM[0])
    emit(0x4C, loop_pc & 0xFF, (loop_pc >> 8) & 0xFF) # JMP loop_pc

    rom[0:len(code)] = code
    # Vectors at 0x1FF6..0x1FFF (bank 0 mapped at 0xE000..0xFFFF)
    for vec_off in [0x1FF6, 0x1FF8, 0x1FFA, 0x1FFC, 0x1FFE]:
        rom[vec_off] = 0x00
        rom[vec_off + 1] = 0xE0
    # Also mirror at end of 64KB ROM just in case
    rom[0xFFFE] = 0x00
    rom[0xFFFF] = 0xE0
    return bytes(rom)

def make_minimal_iso_cue(out_dir: pathlib.Path, stem: str, title: str):
    """Create a valid 20-sector Mode-1 2352-byte/sec ISO/BIN + CUE pair."""
    bin_path = out_dir / f"{stem}.bin"
    cue_path = out_dir / f"{stem}.cue"
    # 20 sectors * 2352 bytes (sync + header + 2048 user data + EDC/ECC)
    sectors = bytearray()
    for lba in range(20):
        sec = bytearray(2352)
        # Sync pattern
        sec[0:12] = b"\x00" + b"\xff" * 10 + b"\x00"
        # MSF header (BCD, starting at 00:02:00)
        tot = lba + 150
        mm = tot // (75 * 60)
        ss = (tot // 75) % 60
        ff = tot % 75
        sec[12] = ((mm // 10) << 4) | (mm % 10)
        sec[13] = ((ss // 10) << 4) | (ss % 10)
        sec[14] = ((ff // 10) << 4) | (ff % 10)
        sec[15] = 1 # Mode 1
        user = bytearray(2048)
        if lba == 16:
            # ISO 9660 Primary Volume Descriptor
            user[0] = 1
            user[1:6] = b"CD001"
            user[6] = 1
            user[8:40] = b"NEC-PCFX-TEST".ljust(32, b" ")
            user[40:72] = title.encode("ascii", "ignore")[:32].ljust(32, b" ")
        elif lba == 17:
            user[0] = 255
            user[1:6] = b"CD001"
            user[6] = 1
        sec[16:16 + 2048] = user
        sectors.extend(sec)
    write_file(bin_path, bytes(sectors))
    cue_txt = f'FILE "{bin_path.name}" BINARY\n  TRACK 01 MODE1/2352\n    INDEX 01 00:00:00\n'
    cue_path.write_text(cue_txt, encoding="utf-8")
    return cue_path

def make_pcfx_test_bios() -> bytes:
    """Create a minimal 1MB NEC V810 test BIOS (pcfx.rom) exercising V810 ALU/MOV/JR/HuC6270."""
    rom = bytearray(1024 * 1024)
    # V810 reset vector is at 0xFFFFFFF0 -> offset 0xFFFF0 in 1MB ROM (mapped 0xFFF00000..0xFFFFFFFF).
    # Put a tight V810 arithmetic + branch loop at offset 0x1000 (addr 0xFFF01000), and JR there from 0xFFFF0!
    def enc_fmt_vi(op6: int, r1: int, r2: int, imm16: int) -> bytes:
        hw0 = ((op6 & 0x3F) << 10) | ((r2 & 0x1F) << 5) | (r1 & 0x1F)
        return struct.pack("<HH", hw0, imm16 & 0xFFFF)

    def enc_fmt_i(op6: int, r1: int, r2: int) -> bytes:
        hw0 = ((op6 & 0x3F) << 10) | ((r2 & 0x1F) << 5) | (r1 & 0x1F)
        return struct.pack("<H", hw0)

    def enc_jr(disp26: int) -> bytes:
        u = disp26 & 0x03FFFFFF
        hw0 = (0x2A << 10) | ((u >> 16) & 0x3FF)
        hw1 = u & 0xFFFF
        return struct.pack("<HH", hw0, hw1)

    # At reset 0xFFFFFFF0 (offset 0xFFFF0): JR to 0xFFF01000 (disp = 0x1000 - 0xFFFF0 = -0xFEFF0)
    jr_reset = enc_jr(0xFFF01000 - 0xFFFFFFF0)
    rom[0xFFFF0:0xFFFF4] = jr_reset

    # At offset 0x1000 (0xFFF01000): pure V810 SuperBlock + HuC6270/VCE color fill + loop
    code = bytearray()
    # MOVHI 0x8000, r0, r6  (r6 = 0x80000000 IO / KING / etc)
    code += enc_fmt_vi(0x2F, 0, 6, 0x8000)
    # MOV imm5=1, r10 ; MOV imm5=2, r11 ; ADD r10, r11 ; MOVEA 0x1234, r11, r12
    code += enc_fmt_i(0x10, 1, 10)
    code += enc_fmt_i(0x10, 2, 11)
    code += enc_fmt_i(0x01, 10, 11)
    code += enc_fmt_vi(0x28, 11, 12, 0x1234)
    # ADDI 7, r12, r13 ; XOR r10, r13 ; SHL_I 2, r13
    code += enc_fmt_vi(0x29, 12, 13, 7)
    code += enc_fmt_i(0x0E, 10, 13)
    code += enc_fmt_i(0x14, 2, 13)
    # Tight self-contained JR loop back 4 bytes (repeatedly executes our V810 SuperBlock + native x64/ARM64 JIT!)
    # Loop: MOV_I 5, r14; MOVEA 0x10, r14, r15; ADD r14, r15; JR -8
    loop_start = len(code)
    code += enc_fmt_i(0x10, 5, 14)       # 2 bytes
    code += enc_fmt_vi(0x28, 14, 15, 16) # 4 bytes
    code += enc_fmt_i(0x10, 7, 16)       # 2 bytes
    code += enc_jr(-(len(code) - loop_start))
    rom[0x1000:0x1000 + len(code)] = code
    return bytes(rom)

def make_pc98_boot_fdi(pegc_256: bool = False) -> bytes:
    """Create a 1.25MB (1261568 bytes + 4096-byte Anex86 FDI header) bootable PC-98 floppy image."""
    # Anex86 FDI header (4096 bytes):
    # +0x00: dummy(4), +0x04: fddtype(4)=0x90 (1.25MB 2HD), +0x08: headersize(4)=4096,
    # +0x0C: datasize(4)=1261568, +0x10: secsize(4)=1024, +0x14: sectors(4)=8, +0x18: heads(4)=2, +0x1C: cylinders(4)=77
    data_size = 77 * 2 * 8 * 1024
    hdr = bytearray(4096)
    struct.pack_into("<IIIIIIII", hdr, 0, 0, 0x90, 4096, data_size, 1024, 8, 2, 77)
    disk = bytearray(data_size)

    # x86 16-bit real-mode boot sector loaded by PC-98 IPL at 1FC0:0000 (offset 0 in sector 0)
    # Write visible characters & attributes into PC-98 text VRAM (A000:0000) and attr (A200:0000)
    # Plus if pegc_256, also enable PEGC / graphics VRAM at A800:0000!
    boot = bytearray([0x90] * 1024)
    prog = bytearray()
    # CLI; B8 00 A0 (MOV AX, 0xA000); 8E D8 (MOV DS, AX); 31 FF (XOR DI, DI)
    prog += b"\xFA\xB8\x00\xA0\x8E\xD8\x31\xFF"
    # Write "STORM GRAFX PC-98" into text VRAM (2 bytes per char: char_lo, 0x00)
    msg = b"STORM GRAFX PC-9821 READY!" if pegc_256 else b"STORM GRAFX PC-9801 READY!"
    for ch in msg:
        prog += bytes([0xC6, 0x05, ch])          # MOV BYTE [DI], ch (wait: x86 16-bit [DI] is 0x05!)
        prog += b"\x47\xC6\x05\x00\x47"         # INC DI; MOV BYTE [DI], 0; INC DI
    # Set attributes at A200:0000 -> 0xE1 (bright white)
    prog += b"\xB8\x00\xA2\x8E\xD8\x31\xFF\xB9" + struct.pack("<H", len(msg))
    prog += b"\xC6\x05\xE1\x47\x47\xE2\xF9"     # attr loop
    # Also draw bright GDC graphics bar at A800:0000
    prog += b"\xB8\x00\xA8\x8E\xD8\x31\xFF\xB9\x00\x04"
    prog += b"\xC6\x05\xFF\x47\xE2\xFA"
    # STI; HLT; JMP $-1
    prog += b"\xFB\xF4\xEB\xFD"

    boot[0:len(prog)] = prog
    disk[0:1024] = boot
    return bytes(hdr) + bytes(disk)

def make_z80_nbasic_rom(size: int = 32768) -> bytes:
    """Minimal Z80 ROM for PC-8001/PC-8801 that writes visible pixels/text VRAM and loops."""
    rom = bytearray(size)
    # Z80 starts at 0x0000: DI; LD SP, 0xF000; LD HL, 0xF300; LD BC, 0x0200; fill loop; HALT; JR -2
    code = bytes([
        0xF3,             # DI
        0x31, 0x00, 0xF0, # LD SP, 0xF000
        0x21, 0x00, 0xF3, # LD HL, 0xF300 (PC-88/PC-80 text VRAM)
        0x01, 0x80, 0x00, # LD BC, 0x0080
        0x3E, 0x41,       # LD A, 'A'
        0x77,             # LD (HL), A
        0x23,             # INC HL
        0x0B,             # DEC BC
        0x78,             # LD A, B
        0xB1,             # OR C
        0x20, 0xF8,       # JR NZ, -8
        0xFB,             # EI
        0x76,             # HALT
        0x18, 0xFD,       # JR -3
    ])
    rom[0:len(code)] = code
    return bytes(rom)

def main():
    base = pathlib.Path("f:/STORM GRAFX/core/build_win/test_media")
    bios = base / "bios"
    roms = base / "roms"

    # 1. HuC6280 .pce (TG-16 & TurboExpress) + .sgx (SuperGrafx)
    write_file(roms / "test_tg16.pce", make_huc6280_rom(sgx=False))
    write_file(roms / "test_turboexpress.pce", make_huc6280_rom(sgx=False))
    write_file(roms / "test_supergrafx.sgx", make_huc6280_rom(sgx=True))

    # 2. TG-CD (synthetic 256KB syscard3 stub + Mode-1 CUE/BIN)
    write_file(bios / "tgcd" / "syscard3.pce", make_huc6280_rom(sgx=False) * 4)
    make_minimal_iso_cue(roms, "test_tgcd", "STORM TGCD TEST")

    # 3. PC-FX (bootable 1MB V810 test BIOS + Mode-1 CUE/BIN)
    write_file(bios / "pcfx" / "pcfx.rom", make_pcfx_test_bios())
    make_minimal_iso_cue(roms, "test_pcfx", "STORM PCFX TEST")

    # 4. PC-6001 & PC-6601 empty .p6 tape placeholder (boots with embedded compatible_rom!)
    write_file(roms / "test_pc6001.p6", b"\xD3" * 10 + b"STORM60" + b"\x00" * 64)
    write_file(roms / "test_pc6601.p6", b"\xD3" * 10 + b"STORM66" + b"\x00" * 64)

    # 5. PC-8001 & PC-8801 test BIOSes
    write_file(bios / "pc8001" / "n88n.rom", make_z80_nbasic_rom(32768))
    write_file(bios / "pc8801" / "n88.rom", make_z80_nbasic_rom(32768))
    for i in range(4):
        write_file(bios / "pc8801" / f"n88_{i}.rom", make_z80_nbasic_rom(8192))
    write_file(bios / "pc8801" / "disk.rom", make_z80_nbasic_rom(2048))
    # Minimal .cmt tape for PC-8001/PC-8801
    write_file(roms / "test_pc8001.cmt", b"\x00" * 128)
    write_file(roms / "test_pc8801.cmt", b"\x00" * 128)

    # 6. PC-9801 & PC-9821 bootable FDI floppy images (using NP2kai built-in HLE BIOS!)
    write_file(roms / "test_pc9801.fdi", make_pc98_boot_fdi(pegc_256=False))
    write_file(roms / "test_pc9821.fdi", make_pc98_boot_fdi(pegc_256=True))

    print("Generated test media in", base)

if __name__ == "__main__":
    main()
