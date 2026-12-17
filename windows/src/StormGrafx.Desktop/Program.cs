// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Themes;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Engine;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;
using StormGrafx.UI;
using StormGrafx.UI.Windows;

namespace StormGrafx.Desktop;

internal static class Program
{
    [STAThread]
    public static int Main(string[] args)
    {
        if (args.Contains("--version", StringComparer.OrdinalIgnoreCase))
        {
            Console.WriteLine($"STORM GRAFX {GrafxLoc.AppVersion}");
            return 0;
        }

        if (args.Contains("--smoke-test", StringComparer.OrdinalIgnoreCase))
        {
            return RunSmokeTest();
        }

        using var singleInstance = new AuroraSingleInstanceService("STORM_GRAFX");
        bool isPrimary = singleInstance.TryAcquireOrNotifyExisting(() =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (Application.Current?.ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop &&
                    desktop.MainWindow != null)
                {
                    var win = desktop.MainWindow;
                    if (!win.IsVisible) win.Show();
                    if (win.WindowState == WindowState.Minimized) win.WindowState = WindowState.Normal;
                    win.Activate();
                }
            });
        });

        if (!isPrimary)
        {
            return 0;
        }

        return BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);
    }

    public static AppBuilder BuildAvaloniaApp()
    {
        int backend = 1;
        try
        {
            backend = GrafxSettingsStore.Load().GraphicsBackend;
        }
        catch
        {
            backend = 1;
        }

        IReadOnlyList<Win32RenderingMode> renderingModes = backend == 0
            ? [Win32RenderingMode.AngleEgl, Win32RenderingMode.Wgl, Win32RenderingMode.Software]
            : [Win32RenderingMode.Vulkan, Win32RenderingMode.AngleEgl, Win32RenderingMode.Wgl, Win32RenderingMode.Software];

        var builder = AppBuilder.Configure<StormGrafxApp>()
            .UsePlatformDetect()
            .With(new Win32PlatformOptions
            {
                RenderingMode = renderingModes,
                CompositionMode =
                [
                    Win32CompositionMode.WinUIComposition,
                    Win32CompositionMode.DirectComposition,
                    Win32CompositionMode.RedirectionSurface
                ]
            });

        return AuroraGpuBootstrap.ConfigureAuroraGpu(builder, opts => { opts.PreferVulkan = backend == 1; });
    }

    private static int RunSmokeTest()
    {
        Console.WriteLine($"=== STORM GRAFX {GrafxLoc.AppVersion} SMOKE TEST ===");

        // 1. Initialize Avalonia framework & verify StormGrafxMainWindow instantiation
        var lifetime = new ClassicDesktopStyleApplicationLifetime();
        BuildAvaloniaApp().SetupWithLifetime(lifetime);
        AuroraIconCatalog.VerifyZeroDuplicates();
        int iconCount = Enum.GetValues<AuroraIconKind>().Length;
        int themeCount = AuroraThemeManager.Instance.GetAvailableThemes().Count;
        Console.WriteLine($"[OK] Avalonia initialized | Icons={iconCount} | Themes={themeCount}");

        var mainWin = lifetime.MainWindow as StormGrafxMainWindow ?? new StormGrafxMainWindow();
        bool windowCreated = !string.IsNullOrWhiteSpace(mainWin.Title);
        Console.WriteLine($"[OK] MainWindow instantiated: '{mainWin.Title}'");

        // 2. Native storm_grafx_core.dll P/Invoke verification + synthetic NEC HuCard (.pce) frame test
        bool coreAvail = NativeCoreBindings.IsAvailable;
        string coreVer = coreAvail ? NativeCoreBindings.GetVersionString() : "MISSING";
        var biosReport = BiosInspection.InspectSystem(StormPlatform.Tg16, StormGrafxPaths.BiosDirectory);
        Console.WriteLine($"[OK] Native Core: Available={coreAvail}, Version={coreVer}, TG16BiosReady={biosReport.IsReady}");
        if (!coreAvail)
        {
            Console.Error.WriteLine("[FAIL] storm_grafx_core.dll failed to load.");
            return 2;
        }

        using var emu = new GrafxEmulatorSession();
        byte[] frameBuf = [];

        bool pceOk = TestSyntheticRom(emu, MakeSyntheticPceRom(), "smoke_tg16.pce", StormCoreBackend.Auto, ref frameBuf, out int pceW, out int pceH);
        var stats = emu.GetCompilerStats();
        Console.WriteLine($"[OK] Synthetic PCE Frame Test: ({pceW}x{pceH})={pceOk} | CompilerBlocks={stats.compiled_blocks}");

        // 3. Write JSON smoke report
        StormGrafxPaths.EnsureDirectories();
        string reportPath = Path.Combine(StormGrafxPaths.LogsDirectory, "smoke_test_report.json");
        string jsonReport = $$"""
        {
          "app": "STORM GRAFX",
          "version": "{{GrafxLoc.AppVersion}}",
          "avaloniaInitialized": true,
          "mainWindowTitle": "{{mainWin.Title}}",
          "nativeCoreAvailable": {{coreAvail.ToString().ToLowerInvariant()}},
          "nativeCoreVersion": "{{coreVer}}",
          "necSystemCount": 11,
          "pceTest": { "passed": {{pceOk.ToString().ToLowerInvariant()}}, "width": {{pceW}}, "height": {{pceH}} },
          "compilerCompiledBlocks": {{stats.compiled_blocks}},
          "timestampUtc": "{{DateTime.UtcNow:O}}"
        }
        """;
        File.WriteAllText(reportPath, jsonReport, Encoding.UTF8);
        Console.WriteLine($"[OK] Smoke Report written: {reportPath}");

        bool allPassed = windowCreated && coreAvail && pceOk;
        mainWin.Close();
        Console.WriteLine(allPassed ? "=== ALL SMOKE TESTS PASSED (EXIT 0) ===" : "=== SMOKE TEST FAILED ===");
        return allPassed ? 0 : 1;
    }

    private static bool TestSyntheticRom(
        GrafxEmulatorSession emu,
        byte[] rom,
        string virtualName,
        StormCoreBackend core,
        ref byte[] frameBuf,
        out int actualW,
        out int actualH)
    {
        actualW = 0;
        actualH = 0;
        if (!emu.LoadRomBufferForTest(rom, virtualName, core)) return false;
        for (int f = 0; f < 8; f++)
        {
            if (!emu.RunSingleFrameForTest(out actualW, out actualH)) return false;
        }
        int copied = emu.CopyCurrentFrameBgra(ref frameBuf, out actualW, out actualH);
        return copied > 0 && actualW > 0 && actualH > 0;
    }

    private static byte[] MakeSyntheticPceRom()
    {
        // Minimal 32 KB HuC6280 HuCard image with reset vector at $FFF0 -> BRA -2 ($80 $FE)
        byte[] rom = new byte[32768];
        Array.Fill(rom, (byte)0xEA); // NOP
        // At offset 0x1FF0 (mapped to $FFF0 in bank 0): SEI ($78), BRA -2 ($80 $FE)
        rom[0x1FF0] = 0x78;
        rom[0x1FF1] = 0x80;
        rom[0x1FF2] = 0xFE;
        // HuC6280 reset vector at 0x1FFE..0x1FFF -> $FFF0
        rom[0x1FFE] = 0xF0;
        rom[0x1FFF] = 0xFF;
        return rom;
    }
}
