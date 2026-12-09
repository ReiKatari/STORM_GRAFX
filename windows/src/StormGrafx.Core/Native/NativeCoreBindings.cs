// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Runtime.InteropServices;
using System.Text;

namespace StormGrafx.Core.Native;

[Flags]
public enum StormKeyMask : uint
{
    None = 0,
    Up = 1u << 0,
    Down = 1u << 1,
    Left = 1u << 2,
    Right = 1u << 3,
    ButtonI = 1u << 4,
    ButtonII = 1u << 5,
    ButtonIII = 1u << 6,
    ButtonIV = 1u << 7,
    ButtonV = 1u << 8,
    ButtonVI = 1u << 9,
    Run = 1u << 10,
    Select = 1u << 11,
    ModeA = 1u << 12,
    ModeB = 1u << 13,
    TurboI = 1u << 14,
    TurboII = 1u << 15,
}

public enum StormPlatform : int
{
    None = 0,
    Tg16 = 1,
    TgCd = 2,
    Sgx = 3,
    TurboExpress = 4,
    Pcfx = 5,
    Pc6001 = 6,
    Pc6601 = 7,
    Pc8001 = 8,
    Pc8801 = 9,
    Pc9801 = 10,
    Pc9821 = 11,
}

public enum StormCoreBackend : int
{
    Auto = 0,
    Geargrafx = 1,
    BeetlePce = 2,
    BeetlePcfx = 3,
    Pc6001Vx = 4,
    Quasi88 = 5,
    Np2Kai = 6,
}

public enum StormCompilerMode : int
{
    Compatibility = 0,
    Balanced = 1,
    Performance = 2,
    Ultra = 3,
    Auto = 4,
}

public enum StormPixelFormat : int
{
    Rgba8888 = 0,
    Bgra8888 = 1,
}

public enum StormColorCorrectionMode : int
{
    Disabled = 0,
    PceRgb = 1,
    Tg16Composite = 2,
    TurboExpressLcd = 3,
    Pc98Crt = 4,
    Pc6001Green = 5,
    ModernBoost = 6,
}

public enum StormVideoFilter : int
{
    Nearest = 0,
    Bilinear = 1,
    CrtScanlines = 2,
    LcdGrid = 3,
    RgbSubpixel = 4,
    XbrzLite = 5,
    SharpBilinear = 6,
    Fsr1 = 7,
    Fsr3 = 8,
}

public enum StormUpscaleMode : int
{
    None = 0,
    Xbrz = 1,
    ScaleEpx = 2,
    Mmpx = 3,
    LcdHd = 4,
    CrtHd = 5,
}

public enum StormAudioHighpassMode : int
{
    Off = 0,
    Accurate = 1,
    RemoveDc = 2,
}

public enum StormAudioInterpMode : int
{
    Nearest = 0,
    Linear = 1,
    Hermite = 2,
}

public enum StormMemoryRegion : int
{
    CartRom = 0,
    CartRam = 1,
    Wram = 2,
    Vram = 3,
    Io = 4,
    SystemBus = 5,
}

public enum StormSearchCmp : int
{
    Eq = 0,
    Neq = 1,
    Gt = 2,
    Lt = 3,
    Changed = 4,
    Unchanged = 5,
    Increased = 6,
    Decreased = 7,
}

public enum StormOptimizationProfile : int
{
    Lite = 0,
    Balanced = 1,
    Performance = 2,
    HighAccuracy = 3,
}

[Flags]
public enum StormHwFlags : uint
{
    None = 0,
    CdRom = 1u << 0,
    SuperGrafx = 1u << 1,
    SixButton = 1u << 2,
    ArcadeCard = 1u << 3,
    Keyboard = 1u << 4,
    Mouse = 1u << 5,
    Floppy = 1u << 6,
    Tape = 1u << 7,
    BiosReq = 1u << 8,
}

public enum StormRaEventType : int
{
    None = 0,
    AchTriggered = 1,
    AchPrimed = 2,
    AchUnprimed = 3,
    AchMeasured = 4,
    LboardStarted = 5,
    LboardUpdated = 6,
    LboardCanceled = 7,
    LboardTriggered = 8,
    AchReset = 9,
}

public enum StormNecKey : int
{
    None = 0,
    Esc = 1,
    Return = 2,
    Space = 3,
    Backspace = 4,
    Tab = 5,
    Shift = 6,
    Ctrl = 7,
    Graph = 8,
    Stop = 9,
    Help = 10,
    Kana = 11,
    Up = 12,
    Down = 13,
    Left = 14,
    Right = 15,
    F1 = 20,
    F2 = 21,
    F3 = 22,
    F4 = 23,
    F5 = 24,
    F6 = 25,
    F7 = 26,
    F8 = 27,
    F9 = 28,
    F10 = 29,
    AsciiBase = 0x100,
}

[StructLayout(LayoutKind.Sequential)]
public unsafe struct StormGrafxRomInfo
{
    public int platform;
    public fixed byte title[64];
    public fixed byte game_code[24];
    public fixed byte maker[16];
    public fixed byte region[16];
    public uint crc32;
    public fixed byte md5[33];
    public ulong rom_size;
    public uint hw_flags;
    public fixed byte active_core[32];

    public readonly string GetTitle()
    {
        fixed (byte* p = title) return ReadFixedUtf8(p, 64);
    }

    public readonly string GetGameCode()
    {
        fixed (byte* p = game_code) return ReadFixedUtf8(p, 24);
    }

    public readonly string GetMaker()
    {
        fixed (byte* p = maker) return ReadFixedUtf8(p, 16);
    }

    public readonly string GetRegion()
    {
        fixed (byte* p = region) return ReadFixedUtf8(p, 16);
    }

    public readonly string GetMd5()
    {
        fixed (byte* p = md5) return ReadFixedUtf8(p, 33);
    }

    public readonly string GetActiveCore()
    {
        fixed (byte* p = active_core) return ReadFixedUtf8(p, 32);
    }

    internal static string ReadFixedUtf8(byte* ptr, int maxLen)
    {
        int len = 0;
        while (len < maxLen && ptr[len] != 0) len++;
        return len == 0 ? string.Empty : Encoding.UTF8.GetString(ptr, len);
    }
}

[StructLayout(LayoutKind.Sequential)]
public struct StormGrafxAudioConfig
{
    public int highpass_mode;
    public int interp_mode;
    public float master_volume;
    public int dynamic_rate_control;
    public float drc_max_skew;
    public int target_sample_rate;
}

[StructLayout(LayoutKind.Sequential)]
public unsafe struct StormCompilerStats
{
    public ulong compiled_blocks;
    public ulong cache_hits;
    public ulong cache_misses;
    public double fast_dispatch_hit_rate;
    public ulong idle_skips;
    public ulong native_jit_blocks;
    public ulong smc_invalidations;
    public ulong cache_used_bytes;
    public int active_mode;
    public int native_jit_active;
    public fixed byte backend_name[64];

    public readonly string GetBackendName()
    {
        fixed (byte* p = backend_name) return StormGrafxRomInfo.ReadFixedUtf8(p, 64);
    }
}

[StructLayout(LayoutKind.Sequential)]
public unsafe struct StormGrafxConfig
{
    public int preferred_core_pce;
    public int preferred_platform_hint;
    public int enable_storm_compiler;
    public int storm_compiler_mode;
    public int storm_compiler_cache_mb;
    public int six_button_pad;
    public int arcade_card_enabled;
    public int color_correction_mode;
    public int lcd_ghosting;
    public int video_filter;
    public int audio_highpass_mode;
    public int audio_interp_mode;
    public float master_volume;
    public int run_ahead_frames;
    public int rewind_enabled;
    public int rewind_buffer_mb;
    public int rewind_interval;
    public int dynamic_rate_control;
    public float drc_max_skew;
    public int pc88_model;
    public int pc98_cpu_clock_mhz;
    public fixed byte bios_dir[512];
    public fixed byte save_dir[512];

    public void SetBiosDir(string? path)
    {
        fixed (byte* p = bios_dir) WriteFixedUtf8(p, 512, path);
    }

    public void SetSaveDir(string? path)
    {
        fixed (byte* p = save_dir) WriteFixedUtf8(p, 512, path);
    }

    public readonly string GetBiosDir()
    {
        fixed (byte* p = bios_dir) return StormGrafxRomInfo.ReadFixedUtf8(p, 512);
    }

    public readonly string GetSaveDir()
    {
        fixed (byte* p = save_dir) return StormGrafxRomInfo.ReadFixedUtf8(p, 512);
    }

    private static void WriteFixedUtf8(byte* dst, int maxLen, string? value)
    {
        new Span<byte>(dst, maxLen).Clear();
        if (string.IsNullOrWhiteSpace(value)) return;
        byte[] utf8 = Encoding.UTF8.GetBytes(value.Trim());
        int count = Math.Min(utf8.Length, maxLen - 1);
        utf8.AsSpan(0, count).CopyTo(new Span<byte>(dst, count));
    }
}

[StructLayout(LayoutKind.Sequential)]
public unsafe struct StormGrafxRaEvent
{
    public int type;
    public uint id;
    public int value;
    public int target;
    public fixed byte formatted[64];

    public readonly string GetFormatted()
    {
        fixed (byte* p = formatted) return StormGrafxRomInfo.ReadFixedUtf8(p, 64);
    }
}

/// <summary>
/// Exact P/Invoke bindings for storm_grafx_core.dll matching core/include/storm_grafx_core.h.
/// Uses CallingConvention.Cdecl, explicit UTF-8 marshaling, and 64-bit natural struct alignment.
/// </summary>
public static unsafe class NativeCoreBindings
{
    public const string DllName = "storm_grafx_core";
    public const string CoreVersionString = "1.4.0";

    public const int StormOk = 0;
    public const int StormErrInvalidArg = -1;
    public const int StormErrLoadFailed = -2;
    public const int StormErrNotLoaded = -3;
    public const int StormErrBiosMissing = -10;
    public const int StormErrHardcoreBlocked = -11;

    static NativeCoreBindings()
    {
        NativeLibrary.SetDllImportResolver(typeof(NativeCoreBindings).Assembly, (name, assembly, searchPath) =>
        {
            if (!string.Equals(name, DllName, StringComparison.OrdinalIgnoreCase))
            {
                return nint.Zero;
            }

            string baseDir = AppContext.BaseDirectory;
            string[] candidates =
            [
                Path.Combine(baseDir, "storm_grafx_core.dll"),
                Path.Combine(baseDir, "native", "storm_grafx_core.dll"),
                Path.Combine(baseDir, "runtimes", "win-x64", "native", "storm_grafx_core.dll"),
                @"F:\STORM GRAFX\core\build_win\storm_grafx_core.dll"
            ];

            foreach (string candidate in candidates)
            {
                if (File.Exists(candidate) && NativeLibrary.TryLoad(candidate, out nint handle))
                {
                    return handle;
                }
            }

            return NativeLibrary.TryLoad(name, assembly, searchPath, out nint fallback) ? fallback : nint.Zero;
        });
    }

    public static bool IsAvailable
    {
        get
        {
            try
            {
                return !string.IsNullOrEmpty(GetVersionString());
            }
            catch
            {
                return false;
            }
        }
    }

    public static string GetVersionString()
    {
        byte* ptr = storm_grafx_version();
        if (ptr == null) return string.Empty;
        return Marshal.PtrToStringUTF8((nint)ptr) ?? string.Empty;
    }

    public static int CheckBiosJson(StormPlatform platform, string? biosDir, out string reportJson)
    {
        reportJson = string.Empty;
        if (!IsAvailable) return StormErrLoadFailed;
        byte[] buf = new byte[8192];
        fixed (byte* p = buf)
        {
            int rc = storm_grafx_check_bios((int)platform, biosDir ?? string.Empty, p, buf.Length);
            reportJson = StormGrafxRomInfo.ReadFixedUtf8(p, buf.Length);
            return rc;
        }
    }

    public static string GetLastError(nint ctx)
    {
        if (ctx == nint.Zero || !IsAvailable) return string.Empty;
        byte[] buf = new byte[1024];
        fixed (byte* p = buf)
        {
            if (storm_grafx_get_last_error(ctx, p, buf.Length) != StormOk) return string.Empty;
            return StormGrafxRomInfo.ReadFixedUtf8(p, buf.Length);
        }
    }

    public static bool GetCompilerStats(nint ctx, out StormCompilerStats stats)
    {
        stats = default;
        if (ctx == nint.Zero || !IsAvailable) return false;
        StormCompilerStats tmp = default;
        if (storm_grafx_get_compiler_stats(ctx, &tmp) == StormOk)
        {
            stats = tmp;
            return true;
        }
        return false;
    }

    public static bool InspectRomFile(string romPath, StormPlatform platformHint, out StormGrafxRomInfo info)
    {
        info = default;
        if (string.IsNullOrWhiteSpace(romPath) || !IsAvailable) return false;
        StormGrafxRomInfo tmp = default;
        if (storm_grafx_inspect_rom_file(romPath, (int)platformHint, &tmp) == StormOk &&
            tmp.platform != (int)StormPlatform.None)
        {
            info = tmp;
            return true;
        }
        return false;
    }

    // Lifecycle
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern byte* storm_grafx_version();

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern nint storm_grafx_create();

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_destroy(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_reset(nint ctx);

    // Configuration
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_get_default_config(StormGrafxConfig* out_cfg);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_set_config(nint ctx, StormGrafxConfig* cfg);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_set_audio_config(nint ctx, StormGrafxAudioConfig* cfg);

    // BIOS verification & reporting
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_check_bios(
        int platform,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string bios_dir,
        byte* out_report_json,
        int cap);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_last_error(nint ctx, byte* out_msg, int cap);

    // ROM / Media loading & inspection
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_load_rom_file(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string rom_path);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_load_rom_buffer(nint ctx, void* data, nuint size, [MarshalAs(UnmanagedType.LPUTF8Str)] string virtual_name);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_unload_rom(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_inspect_rom_file([MarshalAs(UnmanagedType.LPUTF8Str)] string rom_path, int platform_hint, StormGrafxRomInfo* out_info);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_inspect_rom_buffer(void* data, nuint size, [MarshalAs(UnmanagedType.LPUTF8Str)] string virtual_name, int platform_hint, StormGrafxRomInfo* out_info);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_rom_info(nint ctx, StormGrafxRomInfo* out_info);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_swap_media(nint ctx, int slot, [MarshalAs(UnmanagedType.LPUTF8Str)] string? path);

    // IPS/UPS/BPS soft patching
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_apply_patch_file(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string patch_path);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_apply_patch_buffer(void* rom_data, nuint rom_size, void* patch_data, nuint patch_size, byte** out_patched, nuint* out_size);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_free_buffer(void* ptr);

    // Execution & Input (Gamepad, NEC Keyboard, NEC Mouse)
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_keys(nint ctx, uint mask);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_keys_port(nint ctx, int port, uint mask);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_analog(nint ctx, short lx, short ly, short rx, short ry);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_mouse_enabled(nint ctx, int enabled);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_send_key(nint ctx, int nec_scancode, int pressed);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_send_mouse(nint ctx, int dx, int dy, uint buttons_mask);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_run_frame(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_fast_forward(nint ctx, float mult);

    // STORM COMPILER telemetry
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_compiler_stats(nint ctx, StormCompilerStats* out_stats);

    // Video
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_video_info(nint ctx, int* out_w, int* out_h, float* out_fps);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_copy_frame(nint ctx, uint* dst, int dst_stride_px, int pixel_format);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_raw_frame_rgba(nint ctx, uint** out_ptr, int* out_w, int* out_h);

    // Audio
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_read_audio(nint ctx, short* dst_interleaved, int max_frames);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_audio_buffer_level(nint ctx, float fill_ratio);

    // Savestates & BRAM/SRAM
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_save_state_file(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string path);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_load_state_file(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string path);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_save_state_buffer(nint ctx, void* dst, nuint capacity, nuint* out_size);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_load_state_buffer(nint ctx, void* src, nuint size);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_save_sram_file(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string path);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_load_sram_file(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string path);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_is_sram_dirty(nint ctx);

    // Rewind
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_rewind_step(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_rewind_available_frames(nint ctx);

    // Cheats
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_cheats_clear(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_cheat_add(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string name, [MarshalAs(UnmanagedType.LPUTF8Str)] string code, int enabled);

    // Memory & RetroAchievements
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern nuint storm_grafx_read_memory(nint ctx, int region, uint addr, byte* dst, nuint len);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_write_memory(nint ctx, int region, uint addr, byte* src, nuint len);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_compute_ra_hash([MarshalAs(UnmanagedType.LPUTF8Str)] string rom_path, int platform, byte* out_hash_33);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_compute_ra_hash_buffer(void* data, nuint size, int platform, byte* out_hash_33);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_loaded_ra_hash(nint ctx, byte[] outHash33);

    // Resolution Upscaling & Performance
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_upscale(nint ctx, int scale_1_to_4, int upscale_mode);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_upscaled_size(nint ctx, int* out_w, int* out_h);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_copy_upscaled_frame(nint ctx, uint* dst, int dst_stride_px, int pixel_format, int* out_w, int* out_h);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_performance(nint ctx, int cpu_overclock_pct, int frame_skip);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_set_optimization_profile(nint ctx, int profile);

    // RAM Cheat Finder
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_mem_search_reset(nint ctx, int region, int value_size_bytes);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_mem_search_filter(nint ctx, int cmp_op, uint target_value);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_mem_search_get_results(nint ctx, uint* out_addrs, uint* out_vals, int max_count);

    // RetroAchievements Hardcore & Live Runtime
    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_set_hardcore_mode(nint ctx, int enabled);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_get_hardcore_mode(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_ra_reset(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_ra_clear_all(nint ctx);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_activate_achievement(nint ctx, uint id, [MarshalAs(UnmanagedType.LPUTF8Str)] string memaddr);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_ra_deactivate_achievement(nint ctx, uint id);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_activate_leaderboard(nint ctx, uint id, [MarshalAs(UnmanagedType.LPUTF8Str)] string memaddr, [MarshalAs(UnmanagedType.LPUTF8Str)] string format);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern void storm_grafx_ra_deactivate_leaderboard(nint ctx, uint id);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_activate_rich_presence(nint ctx, [MarshalAs(UnmanagedType.LPUTF8Str)] string script);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_poll_event(nint ctx, StormGrafxRaEvent* out_event);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_get_rich_presence(nint ctx, byte* out_buf, int buf_size);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_get_achievement_measured(nint ctx, uint id, uint* out_val, uint* out_target);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_get_achievement_state(nint ctx, uint id);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_serialize_progress(nint ctx, byte* dst, int capacity);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_deserialize_progress(nint ctx, byte* src, int size);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_build_login_request(
        [MarshalAs(UnmanagedType.LPUTF8Str)] string username,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string password,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string api_token,
        byte* out_url, int url_cap, byte* out_post, int post_cap);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_build_start_session_request(
        [MarshalAs(UnmanagedType.LPUTF8Str)] string username,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string api_token,
        uint game_id,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string game_hash,
        int hardcore,
        byte* out_url, int url_cap, byte* out_post, int post_cap);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_build_award_request(
        [MarshalAs(UnmanagedType.LPUTF8Str)] string username,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string api_token,
        uint achievement_id,
        int hardcore,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string game_hash,
        byte* out_url, int url_cap, byte* out_post, int post_cap);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_build_lboard_request(
        [MarshalAs(UnmanagedType.LPUTF8Str)] string username,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string api_token,
        uint lboard_id,
        int score,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string game_hash,
        byte* out_url, int url_cap, byte* out_post, int post_cap);

    [DllImport(DllName, CallingConvention = CallingConvention.Cdecl)]
    public static extern int storm_grafx_ra_build_ping_request(
        [MarshalAs(UnmanagedType.LPUTF8Str)] string username,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string api_token,
        uint game_id,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string rich_presence,
        [MarshalAs(UnmanagedType.LPUTF8Str)] string game_hash,
        int hardcore,
        byte* out_url, int url_cap, byte* out_post, int post_cap);

    public static bool PollRaEvent(nint ctx, out StormGrafxRaEvent ev)
    {
        ev = default;
        if (ctx == nint.Zero || !IsAvailable) return false;
        StormGrafxRaEvent tmp = default;
        if (storm_grafx_ra_poll_event(ctx, &tmp) != 0)
        {
            ev = tmp;
            return true;
        }
        return false;
    }

    public static string GetRichPresence(nint ctx)
    {
        if (ctx == nint.Zero || !IsAvailable) return string.Empty;
        byte* buf = stackalloc byte[512];
        int len = storm_grafx_ra_get_rich_presence(ctx, buf, 512);
        return len > 0 ? StormGrafxRomInfo.ReadFixedUtf8(buf, 512) : string.Empty;
    }

    public static string? GetLoadedRaHash(nint ctx)
    {
        if (ctx == nint.Zero || !IsAvailable) return null;
        byte[] buf = new byte[33];
        if (storm_grafx_get_loaded_ra_hash(ctx, buf) != 0) return null;
        int len = Array.IndexOf(buf, (byte)0);
        if (len < 0) len = buf.Length;
        if (len <= 0) return null;
        string hash = Encoding.UTF8.GetString(buf, 0, len);
        return hash.Length == 32 ? hash : null;
    }

    public static byte[] SerializeRaProgress(nint ctx)
    {
        if (ctx == nint.Zero || !IsAvailable) return [];
        int need = storm_grafx_ra_serialize_progress(ctx, null, 0);
        if (need <= 0) return [];
        byte[] buf = new byte[need];
        fixed (byte* p = buf)
        {
            int written = storm_grafx_ra_serialize_progress(ctx, p, buf.Length);
            if (written <= 0) return [];
            if (written < buf.Length) Array.Resize(ref buf, written);
            return buf;
        }
    }

    public static bool DeserializeRaProgress(nint ctx, byte[] data)
    {
        if (ctx == nint.Zero || data == null || data.Length == 0 || !IsAvailable) return false;
        fixed (byte* p = data)
        {
            return storm_grafx_ra_deserialize_progress(ctx, p, data.Length) == 0;
        }
    }

    public static bool BuildLoginRequest(string username, string password, string apiToken, out string url, out string postBody)
    {
        url = string.Empty;
        postBody = string.Empty;
        if (!IsAvailable) return false;
        byte[] uBuf = new byte[1024];
        byte[] pBuf = new byte[2048];
        fixed (byte* pu = uBuf)
        fixed (byte* pp = pBuf)
        {
            if (storm_grafx_ra_build_login_request(username ?? string.Empty, password ?? string.Empty, apiToken ?? string.Empty, pu, uBuf.Length, pp, pBuf.Length) != 0)
                return false;
            url = StormGrafxRomInfo.ReadFixedUtf8(pu, uBuf.Length);
            postBody = StormGrafxRomInfo.ReadFixedUtf8(pp, pBuf.Length);
            return !string.IsNullOrWhiteSpace(url);
        }
    }

    public static bool BuildStartSessionRequest(string username, string apiToken, uint gameId, string gameHash, bool hardcore, out string url, out string postBody)
    {
        url = string.Empty;
        postBody = string.Empty;
        if (!IsAvailable) return false;
        byte[] uBuf = new byte[1024];
        byte[] pBuf = new byte[2048];
        fixed (byte* pu = uBuf)
        fixed (byte* pp = pBuf)
        {
            if (storm_grafx_ra_build_start_session_request(username ?? string.Empty, apiToken ?? string.Empty, gameId, gameHash ?? string.Empty, hardcore ? 1 : 0, pu, uBuf.Length, pp, pBuf.Length) != 0)
                return false;
            url = StormGrafxRomInfo.ReadFixedUtf8(pu, uBuf.Length);
            postBody = StormGrafxRomInfo.ReadFixedUtf8(pp, pBuf.Length);
            return !string.IsNullOrWhiteSpace(url);
        }
    }

    public static bool BuildAwardRequest(string username, string apiToken, uint achievementId, bool hardcore, string gameHash, out string url, out string postBody)
    {
        url = string.Empty;
        postBody = string.Empty;
        if (!IsAvailable) return false;
        byte[] uBuf = new byte[1024];
        byte[] pBuf = new byte[2048];
        fixed (byte* pu = uBuf)
        fixed (byte* pp = pBuf)
        {
            if (storm_grafx_ra_build_award_request(username ?? string.Empty, apiToken ?? string.Empty, achievementId, hardcore ? 1 : 0, gameHash ?? string.Empty, pu, uBuf.Length, pp, pBuf.Length) != 0)
                return false;
            url = StormGrafxRomInfo.ReadFixedUtf8(pu, uBuf.Length);
            postBody = StormGrafxRomInfo.ReadFixedUtf8(pp, pBuf.Length);
            return !string.IsNullOrWhiteSpace(url);
        }
    }

    public static bool BuildLboardRequest(string username, string apiToken, uint lboardId, int score, string gameHash, out string url, out string postBody)
    {
        url = string.Empty;
        postBody = string.Empty;
        if (!IsAvailable) return false;
        byte[] uBuf = new byte[1024];
        byte[] pBuf = new byte[2048];
        fixed (byte* pu = uBuf)
        fixed (byte* pp = pBuf)
        {
            if (storm_grafx_ra_build_lboard_request(username ?? string.Empty, apiToken ?? string.Empty, lboardId, score, gameHash ?? string.Empty, pu, uBuf.Length, pp, pBuf.Length) != 0)
                return false;
            url = StormGrafxRomInfo.ReadFixedUtf8(pu, uBuf.Length);
            postBody = StormGrafxRomInfo.ReadFixedUtf8(pp, pBuf.Length);
            return !string.IsNullOrWhiteSpace(url);
        }
    }

    public static bool BuildPingRequest(string username, string apiToken, uint gameId, string richPresence, string gameHash, bool hardcore, out string url, out string postBody)
    {
        url = string.Empty;
        postBody = string.Empty;
        if (!IsAvailable) return false;
        byte[] uBuf = new byte[1024];
        byte[] pBuf = new byte[4096];
        fixed (byte* pu = uBuf)
        fixed (byte* pp = pBuf)
        {
            if (storm_grafx_ra_build_ping_request(username ?? string.Empty, apiToken ?? string.Empty, gameId, richPresence ?? string.Empty, gameHash ?? string.Empty, hardcore ? 1 : 0, pu, uBuf.Length, pp, pBuf.Length) != 0)
                return false;
            url = StormGrafxRomInfo.ReadFixedUtf8(pu, uBuf.Length);
            postBody = StormGrafxRomInfo.ReadFixedUtf8(pp, pBuf.Length);
            return !string.IsNullOrWhiteSpace(url);
        }
    }
}
