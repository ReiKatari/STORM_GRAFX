// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;

namespace StormGrafx.Core.Configuration;

/// <summary>
/// 24 NEC hardware 3D skins across all 11 supported NEC systems (plus None).
/// </summary>
public enum NecConsoleSkin
{
    None = 0,
    Tg16Charcoal = 1,
    PceWhite = 2,
    CoreGrafxBlue = 3,
    CoreGrafx2Orange = 4,
    PceShuttleGrey = 5,
    PceLtPortable = 6,
    TurboExpressHandheld = 7,
    PceGtCarbon = 8,
    NecStormAurora = 9,
    Tg16StormCrimson = 10,
    TurboDuoPro = 11,
    PceDuoRx = 12,
    PceCdrom2Unit = 13,
    PceDuoBlack = 14,
    PceDuoRWhite = 15,
    TurboDuoGold = 16,
    LaserActivePacN1 = 17,
    PceCdSuper = 18,
    TgcdStormAzure = 19,
    TgcdStormObsidian = 20,
    SuperGrafxCyber = 21,
    SgfxTitanium = 22,
    SgfxStealthBlk = 23,
    SgfxNeonViolet = 24,
    SgfxSuperCd = 25,
    SgfxDevUnit = 26,
    SgfxArcadia = 27,
    SgfxBronzePro = 28,
    SgfxStormPlasma = 29,
    SgfxStormPrism = 30,
    PcfxTowerWhite = 31,
    PcfxDarkEdition = 32,
    PcfxGaBoard = 33,
    PcfxPearlSilver = 34,
    PcfxMidnightBlue = 35,
    PcfxChampagnePro = 36,
    PcfxRubyLimited = 37,
    PcfxCrystalIce = 38,
    PcfxStormQuantum = 39,
    PcfxStormViolet = 40,
    Pc6001Classic = 41,
    Pc6001Mk2 = 42,
    Pc6001Mk2Sr = 43,
    Pc6601Classic = 44,
    Pc6601Sr = 45,
    Pc6001GreenCrt = 46,
    Pc6001AmberCrt = 47,
    Pc6001SmokeGray = 48,
    Pc6001StormEmerald = 49,
    Pc6001StormNeon = 50,
    Pc8001Beige = 51,
    Pc8001Mk2 = 52,
    Pc8001Mk2Sr = 53,
    Pc8001ProGray = 54,
    Pc8001GreenCrt = 55,
    Pc8001AmberCrt = 56,
    Pc8001MonoCrt = 57,
    Pc8001OnyxDev = 58,
    Pc8001StormMagenta = 59,
    Pc8001StormCobalt = 60,
    Pc8801Mk2Sr = 61,
    Pc8801Ma2 = 62,
    Pc8801Fh = 63,
    Pc8801Mh = 64,
    Pc8801Fa = 65,
    Pc8801Va = 66,
    Pc8801Mc = 67,
    Pc8801GreenCrt = 68,
    Pc8801StormRuby = 69,
    Pc8801StormOnyx = 70,
    Pc9801Vm = 71,
    Pc9801AmberCrt = 72,
    Pc9801GreenCrt = 73,
    Pc9801Vx = 74,
    Pc9801Ux = 75,
    Pc9801Rx = 76,
    Pc9801Dx = 77,
    Pc9801DoPlus = 78,
    Pc9801StormGold = 79,
    Pc9801StormCarbon = 80,
    Pc9821Ra = 81,
    Pc9821Ap = 82,
    Pc9821As = 83,
    Pc9821Ce = 84,
    Pc9821Na = 85,
    Pc9821V13 = 86,
    Pc9821Valuestar = 87,
    Pc9821MatteBlack = 88,
    Pc9821StormIce = 89,
    Pc9821StormTitan = 90,
    TrinitronCrt = 91,
}

public enum OverlayBezelStyle
{
    None = 0,
    MinimalFrame = 1,
    ClassicBezel = 2,
    GlassDeck = 3,
    RetroPlastic = 4,
    StormNeonDeck = 5,
    CyberGrid = 6,
    TrinitronBezel = 7,
}

public enum OverlayButtonStyle
{
    Tg16Charcoal = 0,
    PceWhite = 1,
    CoreGrafxCyan = 2,
    TurboDuoBlue = 3,
    SuperGrafxViolet = 4,
    PcfxIndigo = 5,
    NecComputerBeige = 6,
    StormNeon = 7,
    MatteDark = 8,
    CrystalGlass = 9,
    Cyberpunk = 10,
}

public enum GrafxScaleMode
{
    AspectFit = 0,
    IntegerPixelPerfect = 1,
    StretchFill = 2,
}

public enum RightStickMode
{
    Auto = 0,
    NecMouse = 1,
    FaceButtons = 2,
    DpadMirror = 3,
    Hotkeys = 4,
    Off = 5,
}

public sealed class ShaderPassConfigRecord
{
    public string ShaderPath { get; set; } = string.Empty;
    public bool FilterLinear { get; set; } = false;
    public string ScaleType { get; set; } = "source";
    public float Scale { get; set; } = 1.0f;
}

public sealed class ScreenRectSettings
{
    public bool UseCustom { get; set; } = false;
    // 0 = Inside 3D Skin, 1 = Max Aspect Fit, 2 = Fullscreen 100% Stretch, 3 = Integer Pixel-Perfect, 4 = Free Custom
    public int ScreenPreset { get; set; } = 1;
    public bool HideSkinInFullscreen { get; set; } = true;
    public float CenterX { get; set; } = 0.50f;
    public float CenterY { get; set; } = 0.48f;
    public float WidthFraction { get; set; } = 0.84f;
    public float HeightFraction { get; set; } = 0.80f;
    public int RotationDeg { get; set; } = 0;
}

public sealed class SystemOverlayProfile
{
    public OverlayBezelStyle OverlayLayout { get; set; } = OverlayBezelStyle.GlassDeck;
    public OverlayButtonStyle ButtonStyle { get; set; } = OverlayButtonStyle.Tg16Charcoal;
    public StormVideoFilter VideoFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public string RetroArchShaderPath { get; set; } = string.Empty;
    public float Opacity { get; set; } = 0.88f;
    public float Scale { get; set; } = 1.0f;
    public bool ShowControlsDeck { get; set; } = true;
    public bool ShowSixButtons { get; set; } = false;
    public bool ShowTurboSwitches { get; set; } = true;
    public bool ShowKeyboardToggle { get; set; } = false;
    public bool SeparateFaceButtons { get; set; } = false;
    public int ButtonSpacingPercent { get; set; } = 135;
    public bool ShowQuickActionsBar { get; set; } = true;
    public ScreenRectSettings ScreenRect { get; set; } = new();
}

public sealed class GrafxAppSettings
{
    public static readonly StormPlatform[] AllNecPlatforms =
    [
        StormPlatform.Tg16,
        StormPlatform.PcEngine,
        StormPlatform.Sgx,
        StormPlatform.TgCd,
        StormPlatform.PcEngineCd,
        StormPlatform.TurboExpress,
        StormPlatform.Pcfx,
        StormPlatform.Pc6001,
        StormPlatform.Pc6601,
        StormPlatform.Pc8001,
        StormPlatform.Pc8801,
        StormPlatform.Pc9801,
        StormPlatform.Pc9821,
    ];

    // Appearance & Window
    public string Theme { get; set; } = "STORM MIDNIGHT";
    public string AccentName { get; set; } = "DefaultThemeAccent";
    public string TypographyName { get; set; } = "Inter";
    public string Language { get; set; } = "ru";
    public double UiScaleFactor { get; set; } = 0.0;
    public double WindowWidth { get; set; } = 1320;
    public double WindowHeight { get; set; } = 840;
    public bool WindowMaximized { get; set; } = false;
    public bool UiTactileAudioEnabled { get; set; } = true;
    public bool AutoCheckUpdates { get; set; } = true;
    public string UpdateDownloadSource { get; set; } = "storm";
    public string UpdateChannel { get; set; } = "stable";
    public bool AutoCheckGameUpdates { get; set; } = true;
    public string SkippedUpdateVersion { get; set; } = string.Empty;
    public bool Show3DBootSplash { get; set; } = false;
    public bool AutoFetchCovers { get; set; } = false;

    // Cover & Badge toggles (Covers OFF by default; Badges ON by default)
    public bool ShowLibretroCovers { get; set; } = true;
    public bool ShowRaCovers { get; set; } = false;
    public bool ShowPlatformBadge { get; set; } = true;
    public bool ShowRegionBadge { get; set; } = true;
    public bool ShowHardwareBadges { get; set; } = true;
    public bool ShowRaBadge { get; set; } = true;
    public int UiBadgeDefaultsVersion { get; set; } = 0;

    // Hardware Optimization Profile
    public StormOptimizationProfile OptimizationProfile { get; set; } = StormOptimizationProfile.Balanced;

    // NEC Emulation Cores & STORM COMPILER
    public StormCoreBackend PreferredCorePce { get; set; } = StormCoreBackend.Auto;
    public StormPlatform PreferredPlatformHint { get; set; } = StormPlatform.None;
    public bool EnableStormCompiler { get; set; } = true;
    public int StormCompilerMode { get; set; } = (int)Native.StormCompilerMode.Auto;
    public string StormCompilerProfile { get; set; } = "auto";
    public int StormCompilerCacheMb { get; set; } = 128;
    public bool SixButtonPad { get; set; } = true;
    public bool ArcadeCardEnabled { get; set; } = true;
    public int Pc88Model { get; set; } = 0; // 0=V2 (8MHz), 1=V1H, 2=V1S, 3=N-BASIC
    public int Pc98CpuClockMhz { get; set; } = 25; // 0=auto or MHz (e.g. 25, 66, 100)
    public int RunAheadFrames { get; set; } = 0;
    public bool RewindEnabled { get; set; } = true;
    public int RewindBufferMb { get; set; } = 16;
    public int RewindInterval { get; set; } = 1;
    public float RewindSpeedMultiplier { get; set; } = 1.0f;
    public float FastForwardMultiplier { get; set; } = 3.0f;

    // BIOS Directory & Per-System Overrides
    public string BiosDirectoryPath { get; set; } = StormGrafxPaths.BiosDirectory;
    public Dictionary<string, string> BiosSystemPaths { get; set; } = new(StringComparer.OrdinalIgnoreCase);

    // Video & Color
    public int GraphicsBackend { get; set; } = 1; // 0=OpenGL, 1=Vulkan
    public StormColorCorrectionMode ColorCorrectionMode { get; set; } = StormColorCorrectionMode.PceRgb;
    public int LcdGhosting { get; set; } = 14;
    public StormVideoFilter VideoFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public int FsrSharpness { get; set; } = 65;
    public int FsrQualityMode { get; set; } = 1;
    public bool FrameGeneration { get; set; } = false;
    public int Depth3dMode { get; set; } = 0;
    public int Depth3dStrength { get; set; } = 50;
    public GrafxScaleMode ScaleMode { get; set; } = GrafxScaleMode.AspectFit;
    public int ResolutionScale { get; set; } = 1;
    public StormUpscaleMode UpscaleMode { get; set; } = StormUpscaleMode.None;
    public int CpuOverclockPct { get; set; } = 100;
    public int FrameSkip { get; set; } = 0;
    public bool ShowFpsOverlay { get; set; } = false;

    // Status Bar Telemetry Pills Visibility
    public bool ShowStatusBarSpeed { get; set; } = true;
    public bool ShowStatusBarFps { get; set; } = true;
    public bool ShowStatusBarFrametime { get; set; } = true;
    public bool ShowStatusBarRam { get; set; } = true;

    // Audio
    public StormAudioHighpassMode AudioHighpassMode { get; set; } = StormAudioHighpassMode.RemoveDc;
    public StormAudioInterpMode AudioInterpMode { get; set; } = StormAudioInterpMode.Hermite;
    public float MasterVolume { get; set; } = 1.0f;
    public bool DynamicRateControl { get; set; } = true;
    public float DrcMaxSkew { get; set; } = 0.015f;
    public bool AudioMuted { get; set; } = false;
    public int AudioStereoPanorama { get; set; } = 0;
    public string TvCalibrationMode { get; set; } = "off";
    public bool TvCalibrationAsBackground { get; set; } = false;

    // Per-System 3D NEC Console Skins & Overlays (all 11 NEC systems)
    public bool Enable3dConsoleShell { get; set; } = false;
    public int ShellSettingsVersion { get; set; } = 2;
    public string SelectedImageBezelKey { get; set; } = string.Empty;
    public Dictionary<string, string> SystemImageBezels { get; set; } = CreateDefaultImageBezels();
    public Dictionary<string, NecConsoleSkin> SystemSkins { get; set; } = CreateDefaultSkins();
    public Dictionary<string, int> SystemSkinDimming { get; set; } = CreateDefaultSkinDimming();
    public Dictionary<string, SystemOverlayProfile> SystemOverlays { get; set; } = CreateDefaultOverlays();
    public bool SkinNightDimming { get; set; } = false;
    public List<ShaderPassConfigRecord> CustomShaderPasses { get; set; } = [];
    public Dictionary<string, float> RetroArchShaderParams { get; set; } = new(StringComparer.OrdinalIgnoreCase);

    // Peripherals & Input
    public bool SwapPlayer1And2 { get; set; } = false;
    public bool RumbleToXInput { get; set; } = true;
    public bool NecKeyboardPassThrough { get; set; } = true;
    public bool MouseCaptureEnabled { get; set; } = true;
    public bool ShowTouchMouseCrosshair { get; set; } = false;
    public RightStickMode RightStickMode { get; set; } = RightStickMode.Auto;
    public int RightStickDeadzonePercent { get; set; } = 20;
    public int Player1DeadzonePercent { get; set; } = 20;
    public int Player2DeadzonePercent { get; set; } = 20;
    public float RightStickSensitivity { get; set; } = 1.2f;
    public bool ShowQuickActionsBar { get; set; } = true;
    public bool ShowTouchControls { get; set; } = true;
    public bool HideTouchOnGamepad { get; set; } = true;
    public string FastForwardMode { get; set; } = "hold";
    public bool ScreenViewLocked { get; set; } = false;

    // Window & Tray Behavior
    public bool MinimizeToTrayOnClose { get; set; } = true;

    public static Dictionary<string, string> CreateDefaultKeyBindings() => new()
    {
        ["Up"] = "Up",
        ["Down"] = "Down",
        ["Left"] = "Left",
        ["Right"] = "Right",
        ["ButtonI"] = "X",
        ["ButtonII"] = "Z",
        ["ButtonIII"] = "A",
        ["ButtonIV"] = "S",
        ["ButtonV"] = "Q",
        ["ButtonVI"] = "W",
        ["Run"] = "Return",
        ["Select"] = "Back",
        ["FastForward"] = "Space",
        ["HoldFastForward"] = "F6",
        ["OpenMenu"] = "F1",
        ["Rewind"] = "R",
        ["QuickSave"] = "F5",
        ["QuickLoad"] = "F8",
        ["SwapMedia"] = "F9",
        ["ToggleKeyboard"] = "F12",
    };

    public static readonly string[] HotkeyActionKeys =
    [
        "FastForward",
        "HoldFastForward",
        "Rewind",
        "QuickSave",
        "QuickLoad",
        "SwapMedia",
        "ToggleKeyboard",
        "OpenMenu",
    ];

    public static Dictionary<string, string> CreateDefaultXInputHotkeyBindings() => new(StringComparer.OrdinalIgnoreCase)
    {
        ["FastForward"] = string.Empty,
        ["HoldFastForward"] = string.Empty,
        ["Rewind"] = string.Empty,
        ["QuickSave"] = string.Empty,
        ["QuickLoad"] = string.Empty,
        ["SwapMedia"] = string.Empty,
        ["ToggleKeyboard"] = string.Empty,
        ["OpenMenu"] = string.Empty,
    };

    public static readonly string[] PadActionKeys =
    [
        "Up",
        "Down",
        "Left",
        "Right",
        "ButtonI",
        "ButtonII",
        "ButtonIII",
        "ButtonIV",
        "ButtonV",
        "ButtonVI",
        "Run",
        "Select",
    ];

    public static Dictionary<string, string> CreateDefaultXInputPadBindings() => new(StringComparer.OrdinalIgnoreCase)
    {
        ["Up"] = "DPAD_UP",
        ["Down"] = "DPAD_DOWN",
        ["Left"] = "DPAD_LEFT",
        ["Right"] = "DPAD_RIGHT",
        ["ButtonI"] = "B",
        ["ButtonII"] = "A",
        ["ButtonIII"] = "X",
        ["ButtonIV"] = "Y",
        ["ButtonV"] = "LB",
        ["ButtonVI"] = "RB",
        ["Run"] = "START",
        ["Select"] = "BACK",
    };

    // Keyboard Mappings (Avalonia Key enum string names)
    public Dictionary<string, string> KeyBindings { get; set; } = CreateDefaultKeyBindings();

    // Per-Player XInput Gamepad Button Bindings & Hotkey Bindings
    public Dictionary<string, string> Player1XInputPadBindings { get; set; } = CreateDefaultXInputPadBindings();
    public Dictionary<string, string> Player2XInputPadBindings { get; set; } = CreateDefaultXInputPadBindings();
    public Dictionary<string, string> XInputHotkeyBindings { get; set; } = CreateDefaultXInputHotkeyBindings();

    // RetroAchievements
    public string RetroAchievementsUsername { get; set; } = string.Empty;
    public string RetroAchievementsToken { get; set; } = string.Empty;
    public bool RetroAchievementsHardcoreMode { get; set; } = false;
    public bool RetroAchievementsEnabled { get; set; } = true;
    public bool RetroAchievementsRichPresence { get; set; } = true;
    public bool RetroAchievementsEncoreMode { get; set; } = false;
    public bool RetroAchievementsUnofficial { get; set; } = false;
    public bool RetroAchievementsNotifications { get; set; } = true;
    public bool RetroAchievementsLeaderboards { get; set; } = true;
    public bool RetroAchievementsShowLeaderboardPopups { get; set; } = true;
    public bool RetroAchievementsProgressIndicators { get; set; } = true;
    public bool RetroAchievementsChallengeIndicators { get; set; } = true;
    public int RetroAchievementsPoints { get; set; } = 0;
    public int RetroAchievementsSoftcorePoints { get; set; } = 0;
    public int RetroAchievementsRank { get; set; } = 0;

    // Library
    public List<string> RomDirectories { get; set; } = [];
    public List<string> FavoriteRoms { get; set; } = [];
    public List<string> RecentRoms { get; set; } = [];
    public bool SgwDirectPlayEnabled { get; set; } = false;

    public static NecConsoleSkin GetRecommendedSkinForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.Tg16 => NecConsoleSkin.Tg16Charcoal,
        StormPlatform.PcEngine => NecConsoleSkin.PceWhite,
        StormPlatform.TgCd => NecConsoleSkin.TurboDuoPro,
        StormPlatform.PcEngineCd => NecConsoleSkin.PceDuoRx,
        StormPlatform.Sgx => NecConsoleSkin.SuperGrafxCyber,
        StormPlatform.TurboExpress => NecConsoleSkin.TurboExpressHandheld,
        StormPlatform.Pcfx => NecConsoleSkin.PcfxTowerWhite,
        StormPlatform.Pc6001 => NecConsoleSkin.Pc6001Classic,
        StormPlatform.Pc6601 => NecConsoleSkin.Pc6601Sr,
        StormPlatform.Pc8001 => NecConsoleSkin.Pc8001Beige,
        StormPlatform.Pc8801 => NecConsoleSkin.Pc8801Mk2Sr,
        StormPlatform.Pc9801 => NecConsoleSkin.Pc9801Vm,
        StormPlatform.Pc9821 => NecConsoleSkin.Pc9821Ra,
        _ => NecConsoleSkin.Tg16Charcoal,
    };

    public static NecConsoleSkin GetDefaultSkinForPlatform(StormPlatform platform)
    {
        _ = platform;
        return NecConsoleSkin.None;
    }

    public NecConsoleSkin GetEffectiveSkinForPlatform(StormPlatform platform) =>
        Enable3dConsoleShell ? GetSkinForPlatform(platform) : NecConsoleSkin.None;

    public string GetImageBezelForPlatform(StormPlatform platform)
    {
        string key = platform.ToString();
        if (SystemImageBezels != null && SystemImageBezels.TryGetValue(key, out string? bezel) && !string.IsNullOrWhiteSpace(bezel))
        {
            return NormalizeBezelKey(bezel);
        }
        return NormalizeBezelKey(SelectedImageBezelKey);
    }

    public string GetEffectiveImageBezelForPlatform(StormPlatform platform) =>
        Enable3dConsoleShell ? GetImageBezelForPlatform(platform) : string.Empty;

    public void SetImageBezelForPlatform(StormPlatform platform, string? bezelKey)
    {
        SystemImageBezels ??= CreateDefaultImageBezels();
        string norm = NormalizeBezelKey(bezelKey);
        SystemImageBezels[platform.ToString()] = norm;
        SelectedImageBezelKey = norm;
        if (!string.IsNullOrEmpty(norm))
        {
            Enable3dConsoleShell = true;
            var rect = GetOverlayProfileForPlatform(platform).ScreenRect;
            if (!rect.UseCustom && rect.ScreenPreset == 1)
            {
                rect.ScreenPreset = 0;
            }
        }
        else if (AllNecPlatforms.All(p => GetSkinForPlatform(p) == NecConsoleSkin.None && string.IsNullOrEmpty(GetImageBezelForPlatform(p))))
        {
            Enable3dConsoleShell = false;
        }
    }

    private static string NormalizeBezelKey(string? key)
    {
        if (string.IsNullOrWhiteSpace(key)) return string.Empty;
        string trimmed = key.Trim();
        return string.Equals(trimmed, "none", StringComparison.OrdinalIgnoreCase) ? string.Empty : trimmed;
    }

    public static Dictionary<string, string> CreateDefaultImageBezels()
    {
        var dict = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        foreach (var p in AllNecPlatforms)
        {
            dict[p.ToString()] = string.Empty;
        }
        return dict;
    }

    public void Set3dConsoleShellEnabled(bool enabled, StormPlatform? activePlatform = null)
    {
        Enable3dConsoleShell = enabled;
        SystemSkins ??= CreateDefaultSkins();
        if (enabled)
        {
            foreach (var p in AllNecPlatforms)
            {
                if (GetSkinForPlatform(p) == NecConsoleSkin.None && string.IsNullOrEmpty(GetImageBezelForPlatform(p)))
                {
                    SystemSkins[p.ToString()] = GetRecommendedSkinForPlatform(p);
                }
            }
            if (activePlatform.HasValue)
            {
                var rect = GetOverlayProfileForPlatform(activePlatform.Value).ScreenRect;
                if (!rect.UseCustom && rect.ScreenPreset == 1)
                {
                    rect.ScreenPreset = 0;
                }
            }
        }
        else
        {
            foreach (var p in AllNecPlatforms)
            {
                var rect = GetOverlayProfileForPlatform(p).ScreenRect;
                if (!rect.UseCustom && rect.ScreenPreset == 0)
                {
                    rect.ScreenPreset = 1;
                }
            }
        }
    }

    public static IReadOnlyList<NecConsoleSkin> GetSkinsForPlatform(StormPlatform platform)
    {
        NecConsoleSkin[] dedicated = platform switch
        {
            StormPlatform.Tg16 or StormPlatform.PcEngine => new[] { NecConsoleSkin.Tg16Charcoal, NecConsoleSkin.PceWhite, NecConsoleSkin.CoreGrafxBlue, NecConsoleSkin.CoreGrafx2Orange, NecConsoleSkin.PceShuttleGrey, NecConsoleSkin.PceLtPortable, NecConsoleSkin.TurboExpressHandheld, NecConsoleSkin.PceGtCarbon, NecConsoleSkin.NecStormAurora, NecConsoleSkin.Tg16StormCrimson },
            StormPlatform.TgCd or StormPlatform.PcEngineCd => new[] { NecConsoleSkin.TurboDuoPro, NecConsoleSkin.PceDuoRx, NecConsoleSkin.PceCdrom2Unit, NecConsoleSkin.PceDuoBlack, NecConsoleSkin.PceDuoRWhite, NecConsoleSkin.TurboDuoGold, NecConsoleSkin.LaserActivePacN1, NecConsoleSkin.PceCdSuper, NecConsoleSkin.TgcdStormAzure, NecConsoleSkin.TgcdStormObsidian },
            StormPlatform.Sgx => new[] { NecConsoleSkin.SuperGrafxCyber, NecConsoleSkin.SgfxTitanium, NecConsoleSkin.SgfxStealthBlk, NecConsoleSkin.SgfxNeonViolet, NecConsoleSkin.SgfxSuperCd, NecConsoleSkin.SgfxDevUnit, NecConsoleSkin.SgfxArcadia, NecConsoleSkin.SgfxBronzePro, NecConsoleSkin.SgfxStormPlasma, NecConsoleSkin.SgfxStormPrism },
            StormPlatform.TurboExpress => new[] { NecConsoleSkin.TurboExpressHandheld, NecConsoleSkin.PceGtCarbon, NecConsoleSkin.PceLtPortable, NecConsoleSkin.PceShuttleGrey, NecConsoleSkin.Tg16Charcoal, NecConsoleSkin.PceWhite, NecConsoleSkin.CoreGrafxBlue, NecConsoleSkin.CoreGrafx2Orange, NecConsoleSkin.NecStormAurora, NecConsoleSkin.Tg16StormCrimson },
            StormPlatform.Pcfx => new[] { NecConsoleSkin.PcfxTowerWhite, NecConsoleSkin.PcfxDarkEdition, NecConsoleSkin.PcfxGaBoard, NecConsoleSkin.PcfxPearlSilver, NecConsoleSkin.PcfxMidnightBlue, NecConsoleSkin.PcfxChampagnePro, NecConsoleSkin.PcfxRubyLimited, NecConsoleSkin.PcfxCrystalIce, NecConsoleSkin.PcfxStormQuantum, NecConsoleSkin.PcfxStormViolet },
            StormPlatform.Pc6001 => new[] { NecConsoleSkin.Pc6001Classic, NecConsoleSkin.Pc6001Mk2, NecConsoleSkin.Pc6001Mk2Sr, NecConsoleSkin.Pc6601Classic, NecConsoleSkin.Pc6601Sr, NecConsoleSkin.Pc6001GreenCrt, NecConsoleSkin.Pc6001AmberCrt, NecConsoleSkin.Pc6001SmokeGray, NecConsoleSkin.Pc6001StormEmerald, NecConsoleSkin.Pc6001StormNeon },
            StormPlatform.Pc6601 => new[] { NecConsoleSkin.Pc6601Sr, NecConsoleSkin.Pc6601Classic, NecConsoleSkin.Pc6001Classic, NecConsoleSkin.Pc6001Mk2, NecConsoleSkin.Pc6001Mk2Sr, NecConsoleSkin.Pc6001GreenCrt, NecConsoleSkin.Pc6001AmberCrt, NecConsoleSkin.Pc6001SmokeGray, NecConsoleSkin.Pc6001StormEmerald, NecConsoleSkin.Pc6001StormNeon },
            StormPlatform.Pc8001 => new[] { NecConsoleSkin.Pc8001Beige, NecConsoleSkin.Pc8001Mk2, NecConsoleSkin.Pc8001Mk2Sr, NecConsoleSkin.Pc8001ProGray, NecConsoleSkin.Pc8001GreenCrt, NecConsoleSkin.Pc8001AmberCrt, NecConsoleSkin.Pc8001MonoCrt, NecConsoleSkin.Pc8001OnyxDev, NecConsoleSkin.Pc8001StormMagenta, NecConsoleSkin.Pc8001StormCobalt },
            StormPlatform.Pc8801 => new[] { NecConsoleSkin.Pc8801Mk2Sr, NecConsoleSkin.Pc8801Ma2, NecConsoleSkin.Pc8801Fh, NecConsoleSkin.Pc8801Mh, NecConsoleSkin.Pc8801Fa, NecConsoleSkin.Pc8801Va, NecConsoleSkin.Pc8801Mc, NecConsoleSkin.Pc8801GreenCrt, NecConsoleSkin.Pc8801StormRuby, NecConsoleSkin.Pc8801StormOnyx },
            StormPlatform.Pc9801 => new[] { NecConsoleSkin.Pc9801Vm, NecConsoleSkin.Pc9801AmberCrt, NecConsoleSkin.Pc9801GreenCrt, NecConsoleSkin.Pc9801Vx, NecConsoleSkin.Pc9801Ux, NecConsoleSkin.Pc9801Rx, NecConsoleSkin.Pc9801Dx, NecConsoleSkin.Pc9801DoPlus, NecConsoleSkin.Pc9801StormGold, NecConsoleSkin.Pc9801StormCarbon },
            StormPlatform.Pc9821 => new[] { NecConsoleSkin.Pc9821Ra, NecConsoleSkin.Pc9821Ap, NecConsoleSkin.Pc9821As, NecConsoleSkin.Pc9821Ce, NecConsoleSkin.Pc9821Na, NecConsoleSkin.Pc9821V13, NecConsoleSkin.Pc9821Valuestar, NecConsoleSkin.Pc9821MatteBlack, NecConsoleSkin.Pc9821StormIce, NecConsoleSkin.Pc9821StormTitan },
            _ => new[] { NecConsoleSkin.Tg16Charcoal, NecConsoleSkin.PceWhite, NecConsoleSkin.CoreGrafxBlue, NecConsoleSkin.CoreGrafx2Orange, NecConsoleSkin.PceShuttleGrey, NecConsoleSkin.PceLtPortable, NecConsoleSkin.TurboExpressHandheld, NecConsoleSkin.PceGtCarbon, NecConsoleSkin.NecStormAurora, NecConsoleSkin.Tg16StormCrimson },
        };
        if (dedicated.Contains(NecConsoleSkin.NecStormAurora))
        {
            return [.. dedicated, NecConsoleSkin.TrinitronCrt, NecConsoleSkin.None];
        }
        return [.. dedicated, NecConsoleSkin.TrinitronCrt, NecConsoleSkin.NecStormAurora, NecConsoleSkin.None];
    }
    public NecConsoleSkin GetSkinForPlatform(StormPlatform platform)
    {
        string key = platform.ToString();
        if (SystemSkins != null && SystemSkins.TryGetValue(key, out var skin))
        {
            return skin;
        }
        return GetDefaultSkinForPlatform(platform);
    }

    public void SetSkinForPlatform(StormPlatform platform, NecConsoleSkin skin)
    {
        SystemSkins ??= CreateDefaultSkins();
        SystemSkins[platform.ToString()] = skin;
        if (skin != NecConsoleSkin.None)
        {
            Enable3dConsoleShell = true;
        }
        else if (AllNecPlatforms.All(p => GetSkinForPlatform(p) == NecConsoleSkin.None))
        {
            Enable3dConsoleShell = false;
        }
    }

    public int GetSkinDimmingForPlatform(StormPlatform platform)
    {
        string key = platform.ToString();
        if (SystemSkinDimming != null && SystemSkinDimming.TryGetValue(key, out int val))
        {
            return Math.Clamp(val, 30, 100);
        }
        return SkinNightDimming ? 72 : 100;
    }

    public void SetSkinDimmingForPlatform(StormPlatform platform, int percent)
    {
        SystemSkinDimming ??= CreateDefaultSkinDimming();
        SystemSkinDimming[platform.ToString()] = Math.Clamp(percent, 30, 100);
    }

    public SystemOverlayProfile GetOverlayProfileForPlatform(StormPlatform platform)
    {
        SystemOverlays ??= CreateDefaultOverlays();
        string key = platform.ToString();
        if (SystemOverlays.TryGetValue(key, out var profile))
        {
            profile.ScreenRect ??= new ScreenRectSettings();
            return profile;
        }
        var created = CreateDefaultOverlayForPlatform(platform);
        SystemOverlays[key] = created;
        return created;
    }

    public static Dictionary<string, NecConsoleSkin> CreateDefaultSkins()
    {
        var dict = new Dictionary<string, NecConsoleSkin>(StringComparer.OrdinalIgnoreCase);
        foreach (var p in AllNecPlatforms)
        {
            dict[p.ToString()] = GetDefaultSkinForPlatform(p);
        }
        return dict;
    }

    public static Dictionary<string, int> CreateDefaultSkinDimming()
    {
        var dict = new Dictionary<string, int>(StringComparer.OrdinalIgnoreCase);
        foreach (var p in AllNecPlatforms)
        {
            dict[p.ToString()] = 100;
        }
        return dict;
    }

    public static Dictionary<string, SystemOverlayProfile> CreateDefaultOverlays()
    {
        var dict = new Dictionary<string, SystemOverlayProfile>(StringComparer.OrdinalIgnoreCase);
        foreach (var p in AllNecPlatforms)
        {
            dict[p.ToString()] = CreateDefaultOverlayForPlatform(p);
        }
        return dict;
    }

    public static SystemOverlayProfile CreateDefaultOverlayForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.Tg16 => new SystemOverlayProfile
        {
            OverlayLayout = OverlayBezelStyle.ClassicBezel,
            ButtonStyle = OverlayButtonStyle.Tg16Charcoal,
            VideoFilter = StormVideoFilter.CrtScanlines,
            ShowSixButtons = false,
            ShowTurboSwitches = true,
        },
        StormPlatform.TgCd => new SystemOverlayProfile
        {
            OverlayLayout = OverlayBezelStyle.GlassDeck,
            ButtonStyle = OverlayButtonStyle.TurboDuoBlue,
            VideoFilter = StormVideoFilter.CrtScanlines,
            ShowSixButtons = true,
            ShowTurboSwitches = true,
        },
        StormPlatform.Sgx => new SystemOverlayProfile
        {
            OverlayLayout = OverlayBezelStyle.StormNeonDeck,
            ButtonStyle = OverlayButtonStyle.SuperGrafxViolet,
            VideoFilter = StormVideoFilter.CrtScanlines,
            ShowSixButtons = true,
            ShowTurboSwitches = true,
        },
        StormPlatform.TurboExpress => new SystemOverlayProfile
        {
            OverlayLayout = OverlayBezelStyle.RetroPlastic,
            ButtonStyle = OverlayButtonStyle.Tg16Charcoal,
            VideoFilter = StormVideoFilter.LcdGrid,
            ShowSixButtons = false,
            ShowTurboSwitches = true,
        },
        StormPlatform.Pcfx => new SystemOverlayProfile
        {
            OverlayLayout = OverlayBezelStyle.StormNeonDeck,
            ButtonStyle = OverlayButtonStyle.PcfxIndigo,
            VideoFilter = StormVideoFilter.SharpBilinear,
            ShowSixButtons = true,
            ShowTurboSwitches = false,
        },
        _ => new SystemOverlayProfile
        {
            OverlayLayout = OverlayBezelStyle.TrinitronBezel,
            ButtonStyle = OverlayButtonStyle.NecComputerBeige,
            VideoFilter = StormVideoFilter.CrtScanlines,
            ShowSixButtons = false,
            ShowTurboSwitches = false,
            ShowKeyboardToggle = true,
        },
    };
}

public sealed class GrafxRomRecord
{
    public string FilePath { get; set; } = string.Empty;
    public string FileName { get; set; } = string.Empty;
    public StormPlatform Platform { get; set; } = StormPlatform.Tg16;
    public string Title { get; set; } = string.Empty;
    public string GameCode { get; set; } = string.Empty;
    public string Maker { get; set; } = string.Empty;
    public string Region { get; set; } = "World";
    public uint Crc32 { get; set; }
    public string Md5 { get; set; } = string.Empty;
    public ulong RomSize { get; set; }
    public StormHwFlags HardwareFlags { get; set; } = StormHwFlags.None;
    public string ActiveCoreHint { get; set; } = string.Empty;
    public string RaHash { get; set; } = string.Empty;
    public int RaGameId { get; set; }
    public string? CoverLocalPath { get; set; }
    public bool IsFavorite { get; set; }
    public int PlayCount { get; set; }
    public DateTime? LastPlayedUtc { get; set; }
    public StormVideoFilter? OverrideVideoFilter { get; set; }
    public GrafxScaleMode? OverrideScaleMode { get; set; }
    public float? OverrideFastForwardMultiplier { get; set; }
    public bool? OverrideRewindEnabled { get; set; }

    [JsonIgnore]
    public bool HasPerGameOverrides =>
        OverrideVideoFilter.HasValue ||
        OverrideScaleMode.HasValue ||
        OverrideFastForwardMultiplier.HasValue ||
        OverrideRewindEnabled.HasValue;

    [JsonIgnore] public bool IsCloudSgw { get; set; }
    [JsonIgnore] public int SgwGameId { get; set; }
    [JsonIgnore] public int SgwReleaseId { get; set; }
    [JsonIgnore] public string SgwDownloadUrl { get; set; } = string.Empty;
    [JsonIgnore] public List<string> SgwFallbackUrls { get; set; } = [];
    [JsonIgnore] public string SgwCoverUrl { get; set; } = string.Empty;
    [JsonIgnore] public bool SgwIsStormTeam { get; set; }
    [JsonIgnore] public string SgwTranslator { get; set; } = string.Empty;
    [JsonIgnore] public string SgwVersion { get; set; } = string.Empty;
    [JsonIgnore] public bool SgwHasTranslation { get; set; }
    [JsonIgnore] public string? StreamedLocalPath { get; set; }

    [JsonIgnore]
    public string Crc32Hex => $"{Crc32:X8}";

    [JsonIgnore]
    public string PlatformShortName => GetPlatformShortLabel(Platform);

    [JsonIgnore]
    public string PlatformFullName => GetPlatformFullName(Platform);

    [JsonIgnore]
    public bool IsNecComputer => Platform is StormPlatform.Pc6001 or StormPlatform.Pc6601
        or StormPlatform.Pc8001 or StormPlatform.Pc8801
        or StormPlatform.Pc9801 or StormPlatform.Pc9821;

    [JsonIgnore]
    public bool HasCdAudio => Platform is StormPlatform.TgCd or StormPlatform.Pcfx or StormPlatform.Pc9821;

    [JsonIgnore]
    public bool RequiresBios => Platform is StormPlatform.TgCd or StormPlatform.Pcfx
        or StormPlatform.Pc8001 or StormPlatform.Pc8801;

    [JsonIgnore]
    public string RegionBadgeCode => Region switch
    {
        "USA" or "US" => "USA",
        "Europe" or "EUR" or "EU" => "EUR",
        "Japan" or "JPN" or "JP" => "JPN",
        "Russia" or "RUS" or "RU" => "RUS",
        "Korea" or "KOR" => "KOR",
        "China" or "CHN" => "CHN",
        "Germany" or "GER" => "GER",
        "France" or "FRA" => "FRA",
        "Italy" or "ITA" => "ITA",
        "Spain" or "SPA" => "SPA",
        "Australia" or "AUS" => "AUS",
        "Taiwan" or "TWN" => "TWN",
        _ => "WW",
    };

    public static string GetPlatformShortLabel(StormPlatform platform) => platform.GetDisplayName();

    public static string GetPlatformFullName(StormPlatform platform) => platform switch
    {
        StormPlatform.Tg16 => "NEC TurboGrafx-16",
        StormPlatform.PcEngine => "NEC PC Engine",
        StormPlatform.PcEngineCd => "NEC PC Engine CD",
        StormPlatform.TgCd => "NEC TurboGrafx-CD",
        StormPlatform.Sgx => "NEC SuperGrafx",
        StormPlatform.TurboExpress => "NEC TurboExpress",
        StormPlatform.Pcfx => "NEC PC-FX",
        StormPlatform.Pc6001 => "NEC PC-6001",
        StormPlatform.Pc6601 => "NEC PC-6601",
        StormPlatform.Pc8001 => "NEC PC-8001",
        StormPlatform.Pc8801 => "NEC PC-8801",
        StormPlatform.Pc9801 => "NEC PC-9801",
        StormPlatform.Pc9821 => "NEC PC-9821",
        _ => "NEC System",
    };

    private static readonly Regex s_yearTagRegex = new(@"\s*[\(\[]\s*(?:19|20)\d{2}\b.*", RegexOptions.Compiled);
    private static readonly Regex s_metaTagRegex = new(@"\s*[\(\[].*", RegexOptions.Compiled);

    public string GetDisplayTitle()
    {
        string fileTitle = Path.GetFileNameWithoutExtension(FileName);
        if (!string.IsNullOrWhiteSpace(fileTitle)) return fileTitle;
        return !string.IsNullOrWhiteSpace(Title) ? Title : GameCode;
    }

    public string GetCleanTitleBeforeYear()
    {
        string raw = GetDisplayTitle();
        if (string.IsNullOrWhiteSpace(raw)) return raw;

        string cleaned = s_yearTagRegex.IsMatch(raw)
            ? s_yearTagRegex.Replace(raw, string.Empty)
            : s_metaTagRegex.Replace(raw, string.Empty);

        cleaned = cleaned.Trim().TrimEnd('-', '_').Trim();
        return string.IsNullOrWhiteSpace(cleaned) ? raw : cleaned;
    }
}

public sealed class GrafxCheatEntry
{
    public string Name { get; set; } = string.Empty;
    public string Code { get; set; } = string.Empty;
    public bool Enabled { get; set; } = true;
}

public sealed class RetroAchievementsQueueItem
{
    public string ItemType { get; set; } = "achievement";
    public int AchievementId { get; set; }
    public int LeaderboardId { get; set; }
    public int Score { get; set; }
    public bool Hardcore { get; set; }
    public string GameHash { get; set; } = string.Empty;
    public string Username { get; set; } = string.Empty;
    public DateTime TimestampUtc { get; set; } = DateTime.UtcNow;
}

[JsonSourceGenerationOptions(WriteIndented = true)]
[JsonSerializable(typeof(GrafxAppSettings))]
[JsonSerializable(typeof(SystemOverlayProfile))]
[JsonSerializable(typeof(ScreenRectSettings))]
[JsonSerializable(typeof(ShaderPassConfigRecord))]
[JsonSerializable(typeof(List<ShaderPassConfigRecord>))]
[JsonSerializable(typeof(Dictionary<string, string>))]
[JsonSerializable(typeof(Dictionary<string, float>))]
[JsonSerializable(typeof(List<GrafxRomRecord>))]
[JsonSerializable(typeof(List<GrafxCheatEntry>))]
[JsonSerializable(typeof(List<RetroAchievementsQueueItem>))]
internal partial class GrafxJsonContext : JsonSerializerContext
{
}

public static class GrafxSettingsStore
{
    public static GrafxAppSettings Load()
    {
        StormGrafxPaths.EnsureDirectories();
        string path = StormGrafxPaths.SettingsFilePath;
        if (File.Exists(path))
        {
            try
            {
                string json = File.ReadAllText(path);
                var loaded = JsonSerializer.Deserialize(json, GrafxJsonContext.Default.GrafxAppSettings);
                if (loaded != null)
                {
                    bool needsShellMigration = !json.Contains("\"ShellSettingsVersion\"", StringComparison.Ordinal) || loaded.ShellSettingsVersion < 2;
                    if (needsShellMigration && loaded.ShellSettingsVersion >= 2)
                    {
                        loaded.ShellSettingsVersion = 1;
                    }
                    Normalize(loaded);
                    bool needsBadgeMigration = loaded.UiBadgeDefaultsVersion < 1;
                    MigrateBadgeDefaultsIfNeeded(loaded);
                    if (needsShellMigration && !needsBadgeMigration)
                    {
                        Save(loaded);
                    }
                    return loaded;
                }
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine($"[GrafxSettingsStore] Notice: Failed reading settings.json: {ex.Message}");
            }
        }

        var fresh = new GrafxAppSettings();
        Normalize(fresh);
        MigrateBadgeDefaultsIfNeeded(fresh);
        return fresh;
    }

    private static void MigrateBadgeDefaultsIfNeeded(GrafxAppSettings settings)
    {
        if (settings.UiBadgeDefaultsVersion < 1)
        {
            settings.ShowPlatformBadge = true;
            settings.ShowRegionBadge = true;
            settings.ShowHardwareBadges = true;
            settings.ShowRaBadge = true;
            settings.UiBadgeDefaultsVersion = 1;
            Save(settings);
        }
    }

    public static string SerializeToJson(GrafxAppSettings settings)
        => JsonSerializer.Serialize(settings, GrafxJsonContext.Default.GrafxAppSettings);

    public static GrafxAppSettings? DeserializeFromJson(string json)
        => JsonSerializer.Deserialize(json, GrafxJsonContext.Default.GrafxAppSettings);

    public static void CopyInto(GrafxAppSettings source, GrafxAppSettings target)
    {
        foreach (var prop in typeof(GrafxAppSettings).GetProperties(System.Reflection.BindingFlags.Public | System.Reflection.BindingFlags.Instance))
        {
            if (prop.CanRead && prop.CanWrite)
            {
                try { prop.SetValue(target, prop.GetValue(source)); } catch { }
            }
        }
    }

    public static void Save(GrafxAppSettings settings)
    {
        try
        {
            Normalize(settings);
            StormGrafxPaths.EnsureDirectories();
            string json = JsonSerializer.Serialize(settings, GrafxJsonContext.Default.GrafxAppSettings);
            File.WriteAllText(StormGrafxPaths.SettingsFilePath, json);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[GrafxSettingsStore] Warning: Failed saving settings.json: {ex.Message}");
        }
    }

    private static void Normalize(GrafxAppSettings s)
    {
        if (string.IsNullOrWhiteSpace(s.BiosDirectoryPath))
        {
            s.BiosDirectoryPath = StormGrafxPaths.BiosDirectory;
        }
        s.BiosSystemPaths ??= new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);

        if (s.PreferredCorePce is not (StormCoreBackend.Auto or StormCoreBackend.Geargrafx or StormCoreBackend.BeetlePce))
        {
            s.PreferredCorePce = StormCoreBackend.Auto;
        }

        s.StormCompilerMode = Math.Clamp(s.StormCompilerMode, 0, 4);
        s.StormCompilerProfile = s.StormCompilerMode switch
        {
            0 => "compatibility",
            1 => "balanced",
            2 => "performance",
            3 => "ultra",
            _ => "auto",
        };
        s.StormCompilerCacheMb = Math.Clamp(s.StormCompilerCacheMb, 32, 512);
        s.Pc88Model = Math.Clamp(s.Pc88Model, 0, 3);
        s.Pc98CpuClockMhz = s.Pc98CpuClockMhz == 0 ? 0 : Math.Clamp(s.Pc98CpuClockMhz, 8, 200);
        s.LcdGhosting = Math.Clamp(s.LcdGhosting, 0, 100);
        s.RunAheadFrames = Math.Clamp(s.RunAheadFrames, 0, 2);
        s.RewindBufferMb = Math.Clamp(s.RewindBufferMb, 4, 128);
        s.RewindInterval = Math.Clamp(s.RewindInterval, 1, 10);
        s.RewindSpeedMultiplier = float.IsFinite(s.RewindSpeedMultiplier)
            ? Math.Clamp(s.RewindSpeedMultiplier, 0.5f, 4.0f)
            : 1.0f;
        s.FastForwardMultiplier = float.IsFinite(s.FastForwardMultiplier)
            ? Math.Clamp(s.FastForwardMultiplier, 1.0f, 8.0f)
            : 3.0f;
        s.MasterVolume = Math.Clamp(s.MasterVolume, 0f, 2.0f);
        s.AudioStereoPanorama = Math.Clamp(s.AudioStereoPanorama, 0, 12);
        s.DrcMaxSkew = Math.Clamp(s.DrcMaxSkew, 0.001f, 0.05f);

        s.SystemSkins ??= GrafxAppSettings.CreateDefaultSkins();
        s.SystemImageBezels ??= GrafxAppSettings.CreateDefaultImageBezels();
        s.SystemSkinDimming ??= GrafxAppSettings.CreateDefaultSkinDimming();
        s.SystemOverlays ??= GrafxAppSettings.CreateDefaultOverlays();
        s.CustomShaderPasses ??= [];
        s.RetroArchShaderParams ??= new Dictionary<string, float>(StringComparer.OrdinalIgnoreCase);
        if (string.Equals(s.SelectedImageBezelKey?.Trim(), "none", StringComparison.OrdinalIgnoreCase))
        {
            s.SelectedImageBezelKey = string.Empty;
        }
        s.SelectedImageBezelKey ??= string.Empty;
        foreach (var p in GrafxAppSettings.AllNecPlatforms)
        {
            string key = p.ToString();
            if (!s.SystemImageBezels.ContainsKey(key) || string.Equals(s.SystemImageBezels[key]?.Trim(), "none", StringComparison.OrdinalIgnoreCase))
                s.SystemImageBezels[key] = string.Empty;
            if (!s.SystemSkins.ContainsKey(key))
                s.SystemSkins[key] = GrafxAppSettings.GetDefaultSkinForPlatform(p);
            if (!s.SystemSkinDimming.ContainsKey(key))
                s.SystemSkinDimming[key] = 100;
            else
                s.SystemSkinDimming[key] = Math.Clamp(s.SystemSkinDimming[key], 30, 100);
            if (!s.SystemOverlays.TryGetValue(key, out var ov) || ov == null)
                s.SystemOverlays[key] = GrafxAppSettings.CreateDefaultOverlayForPlatform(p);
            else
                ov.ScreenRect ??= new ScreenRectSettings();
        }

        if (s.ShellSettingsVersion < 2)
        {
            s.ShellSettingsVersion = 2;
            s.Enable3dConsoleShell = false;
            foreach (var p in GrafxAppSettings.AllNecPlatforms)
            {
                string key = p.ToString();
                s.SystemSkins[key] = NecConsoleSkin.None;
                var rect = s.GetOverlayProfileForPlatform(p).ScreenRect;
                if (rect.ScreenPreset == 0)
                {
                    rect.ScreenPreset = 1;
                }
            }
        }

        s.GraphicsBackend = Math.Clamp(s.GraphicsBackend, 0, 1);
        s.ResolutionScale = Math.Clamp(s.ResolutionScale, 1, 16);
        s.FsrSharpness = Math.Clamp(s.FsrSharpness, 0, 100);
        s.FsrQualityMode = Math.Clamp(s.FsrQualityMode, 0, 5);
        s.ColorCorrectionMode = (StormColorCorrectionMode)Math.Clamp((int)s.ColorCorrectionMode, 0, 7);
        s.UpscaleMode = (StormUpscaleMode)Math.Clamp((int)s.UpscaleMode, 0, 11);
        s.Depth3dMode = Math.Clamp(s.Depth3dMode, 0, 3);
        s.Depth3dStrength = s.Depth3dStrength <= 37 ? 25 : s.Depth3dStrength <= 62 ? 50 : s.Depth3dStrength <= 87 ? 75 : 100;
        s.CpuOverclockPct = Math.Clamp(s.CpuOverclockPct, 50, 400);
        s.FrameSkip = Math.Clamp(s.FrameSkip, 0, 4);
        if (!Enum.IsDefined(typeof(RightStickMode), s.RightStickMode))
        {
            s.RightStickMode = RightStickMode.Auto;
        }
        s.RightStickDeadzonePercent = Math.Clamp(s.RightStickDeadzonePercent, 5, 50);
        s.Player1DeadzonePercent = Math.Clamp(s.Player1DeadzonePercent, 5, 50);
        s.Player2DeadzonePercent = Math.Clamp(s.Player2DeadzonePercent, 5, 50);
        s.RightStickSensitivity = float.IsFinite(s.RightStickSensitivity)
            ? Math.Clamp(s.RightStickSensitivity, 0.4f, 3.0f)
            : 1.2f;
        s.KeyBindings ??= new Dictionary<string, string>();
        s.KeyBindings.TryAdd("HoldFastForward", "F6");
        s.KeyBindings.TryAdd("OpenMenu", "F1");
        s.Player1XInputPadBindings = NormalizePadBindings(s.Player1XInputPadBindings);
        s.Player2XInputPadBindings = NormalizePadBindings(s.Player2XInputPadBindings);
        s.XInputHotkeyBindings = s.XInputHotkeyBindings != null
            ? new Dictionary<string, string>(s.XInputHotkeyBindings, StringComparer.OrdinalIgnoreCase)
            : GrafxAppSettings.CreateDefaultXInputHotkeyBindings();
        foreach (string hk in GrafxAppSettings.HotkeyActionKeys)
        {
            s.XInputHotkeyBindings.TryAdd(hk, string.Empty);
        }
        s.FastForwardMode = string.Equals(s.FastForwardMode, "toggle", StringComparison.OrdinalIgnoreCase) ? "toggle" : "hold";
        s.RomDirectories ??= [];
        s.FavoriteRoms ??= [];
        s.RecentRoms ??= [];
        s.UpdateDownloadSource = string.Equals(s.UpdateDownloadSource, "github", StringComparison.OrdinalIgnoreCase)
            ? "github"
            : "storm";
        s.UpdateChannel = "stable";
    }

    private static Dictionary<string, string> NormalizePadBindings(Dictionary<string, string>? src)
    {
        var defaults = GrafxAppSettings.CreateDefaultXInputPadBindings();
        if (src == null) return defaults;
        var res = new Dictionary<string, string>(src, StringComparer.OrdinalIgnoreCase);
        foreach (var (k, v) in defaults)
        {
            res.TryAdd(k, v);
        }
        return res;
    }
}
