// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Buffers.Binary;
using System.Diagnostics;
using System.IO.Compression;
using StormGrafx.Core.Audio;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Input;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;
using StormGrafx.Core.Subsystems;

namespace StormGrafx.Core.Engine;

public readonly record struct GrafxFrameMetrics(
    int Width,
    int Height,
    float TargetFps,
    double MeasuredFps,
    double FrameTimeMs,
    int RewindAvailableFrames,
    string ActiveCore,
    StormCompilerStats CompilerStats
);

/// <summary>
/// Thread-safe emulation session driving storm_grafx_core.dll across all 11 NEC systems,
/// with pre-launch BIOS verification (STORM_ERR_BIOS_MISSING), WinMM 48kHz audio streaming,
/// XInput 6-button Avenue Pad / FX-PAD input, NEC computer keyboard & mouse forwarding,
/// multi-disk/CD/tape media swap, 10 savestate slots, auto-SRAM/BRAM flush, IPS/UPS/BPS patching,
/// rewind, run-ahead, fast-forward 1x..8x, cheats, RAM finder, and RetroAchievements runtime.
/// </summary>
public sealed unsafe class GrafxEmulatorSession : IDisposable
{
    public const double NominalNecFps = 59.94;
    public const int SavestateSlotCount = 10;

    private readonly object _coreLock = new();
    private readonly object _frameLock = new();
    private readonly WinMmAudioOutput _audioOut = new();
    private readonly XInputGamepadService _gamepad = new();
    private readonly short[] _audioScratch = new short[4096 * 2];

    private nint _ctx;
    private Thread? _runnerThread;
    private volatile bool _stopRequested;
    private volatile bool _isPaused;
    private volatile bool _isRunning;

    private uint _keyboardMask;
    private uint _overlayMask;
    private uint _port2Mask;
    private volatile bool _swapPlayersP1P2;
    private volatile uint _rightStickPadMask;
    private float _fastForwardMult = 1.0f;
    private volatile float _configuredFastForwardMult = 3.0f;
    private volatile float _rewindSpeedMult = 1.0f;
    private volatile int _rewindInterval = 1;
    private bool _fastForwardActive;

    private volatile int _rightStickMode = (int)RightStickMode.Auto;
    private volatile int _rightStickDeadzonePercent = 20;
    private volatile int _player1DeadzonePercent = 20;
    private volatile int _player2DeadzonePercent = 20;
    private volatile float _rightStickSensitivity = 1.2f;
    private volatile bool _sixButtonPad = true;
    private volatile bool _mouseCaptureEnabled = true;
    private volatile bool _keyboardRewindHold;
    private volatile bool _gamepadRewindHold;
    private volatile bool _rightStickRewindHold;
    private volatile bool _pointerRewindHold;
    private volatile bool _latchedRewindActive;
    private volatile string _fastForwardMode = "hold";
    private readonly object _hotkeyLock = new();
    private Dictionary<string, string> _xinputHotkeyBindings = new(StringComparer.OrdinalIgnoreCase);
    private Dictionary<string, string> _player1PadBindings = GrafxAppSettings.CreateDefaultXInputPadBindings();
    private Dictionary<string, string> _player2PadBindings = GrafxAppSettings.CreateDefaultXInputPadBindings();
    private readonly Dictionary<string, bool> _prevXInputHotkeyStates = new(StringComparer.OrdinalIgnoreCase);
    private bool _hcRewindNotified;

    private readonly object _rightStickLock = new();
    private float _rightStickLastRx;
    private float _rightStickLastRy;
    private string _rightStickHudStatus = string.Empty;
    private float _cursorX = 0.5f;
    private float _cursorY = 0.5f;
    private long _lastMouseMoveTicks;

    private byte[] _frameBgra = new byte[256 * 224 * 4];
    private byte[] _prevFrameBgra = new byte[256 * 224 * 4];
    private int _frameWidth = 256;
    private int _frameHeight = 224;
    private float _targetFps = (float)NominalNecFps;
    private long _frameCounter;
    private long _frameSeq;
    private long _lastFrameTicks;
    private long _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / NominalNecFps);
    private double _measuredFps = NominalNecFps;
    private double _lastFrameMs = 16.68;
    private string _activeCoreName = "STORM CORE";
    private string _activeRomKey = string.Empty;
    private string _activeSramPath = string.Empty;
    private bool _sramLoaded;
    private StormCompilerStats _lastCompilerStats;

    private bool _hardcoreMode;
    private RetroAchievementsService? _raService;
    private RaGameSessionInfo? _activeRaSession;
    private string _activeGameHash = string.Empty;
    private string _currentRichPresence = string.Empty;
    private Timer? _raPingTimer;
    private readonly Dictionary<uint, (int Value, int Target, string Formatted)> _measuredProgress = new();
    private readonly HashSet<uint> _primedAchievements = [];
    private readonly object _raStateLock = new();

    public bool IsRunning => _isRunning;
    public bool IsPaused => _isPaused;
    public bool IsFastForward => _fastForwardActive;
    public bool IsRewindActive => _latchedRewindActive || _pointerRewindHold || _keyboardRewindHold || _gamepadRewindHold || _rightStickRewindHold;
    public bool IsHardcoreMode => _hardcoreMode;
    public float FastForwardMultiplier => _fastForwardMult;
    public StormVideoFilter? ActiveVideoFilterOverride { get; private set; }
    public GrafxScaleMode? ActiveScaleModeOverride { get; private set; }
    public nint NativeContext => _ctx;
    public StormPlatform ActivePlatform { get; private set; } = StormPlatform.None;
    public StormHwFlags ActiveHardwareFlags { get; private set; } = StormHwFlags.None;
    public string ActiveCoreName => _activeCoreName;
    public string ActiveRomKey => _activeRomKey;
    public string LoadedRaHash { get; private set; } = string.Empty;
    public string CurrentRichPresence => _currentRichPresence;
    public string LastErrorMessage { get; private set; } = string.Empty;
    public XInputGamepadService Gamepad => _gamepad;
    public uint RightStickPadMask => _rightStickPadMask;
    public float RightStickLastRx { get { lock (_rightStickLock) return _rightStickLastRx; } }
    public float RightStickLastRy { get { lock (_rightStickLock) return _rightStickLastRy; } }
    public string RightStickHudStatus { get { lock (_rightStickLock) return _rightStickHudStatus; } }
    public float CursorX { get { lock (_rightStickLock) return _cursorX; } }
    public float CursorY { get { lock (_rightStickLock) return _cursorY; } }
    public bool IsRightStickMouseRecentlyActive
    {
        get
        {
            long ticks = Interlocked.Read(ref _lastMouseMoveTicks);
            if (ticks == 0) return false;
            return (Stopwatch.GetTimestamp() - ticks) / (double)Stopwatch.Frequency <= 1.8;
        }
    }

    public event Action<GrafxFrameMetrics>? FrameCompleted;
    public event Action<string>? StatusMessage;
    public event Action? PauseRequested;
    public event Action? PauseToggleRequested;
    public event Action? ToggleKeyboardRequested;
    public event Action? SwapMediaRequested;
    public event Action<StormPlatform, SystemBiosReport>? BiosMissing;
    public event Action<RaAchievementInfo, bool>? RaAchievementUnlocked;
    public event Action<uint, string, bool>? RaChallengePrimedChanged;
    public event Action<uint, string, int, int, string>? RaMeasuredProgressUpdated;
    public event Action<uint, string, int, string, StormRaEventType>? RaLeaderboardUpdated;
    public event Action<string>? RaRichPresenceUpdated;
    public event Action<RaGameSessionInfo, bool>? RaSessionActivated;

    public IReadOnlyDictionary<uint, (int Value, int Target, string Formatted)> GetMeasuredProgressSnapshot()
    {
        lock (_raStateLock) return new Dictionary<uint, (int, int, string)>(_measuredProgress);
    }

    public IReadOnlySet<uint> GetPrimedAchievementsSnapshot()
    {
        lock (_raStateLock) return new HashSet<uint>(_primedAchievements);
    }

    public GrafxEmulatorSession()
    {
        if (NativeCoreBindings.IsAvailable)
        {
            _ctx = NativeCoreBindings.storm_grafx_create();
        }
    }

    public void ApplySettings(GrafxAppSettings settings, bool hardcoreActive = false)
    {
        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable) return;

        StormGrafxConfig cfg = default;
        NativeCoreBindings.storm_grafx_get_default_config(&cfg);

        cfg.preferred_core_pce = (int)StormCoreBackend.Auto;
        cfg.preferred_platform_hint = (int)settings.PreferredPlatformHint;
        cfg.enable_storm_compiler = settings.EnableStormCompiler ? 1 : 0;
        cfg.storm_compiler_mode = Math.Clamp(settings.StormCompilerMode, 0, 4);
        cfg.storm_compiler_cache_mb = Math.Clamp(settings.StormCompilerCacheMb, 32, 512);
        cfg.six_button_pad = settings.SixButtonPad ? 1 : 0;
        cfg.arcade_card_enabled = settings.ArcadeCardEnabled ? 1 : 0;
        cfg.color_correction_mode = (int)settings.ColorCorrectionMode;
        cfg.lcd_ghosting = Math.Clamp(settings.LcdGhosting, 0, 100);
        cfg.video_filter = (int)settings.VideoFilter;
        cfg.audio_highpass_mode = (int)settings.AudioHighpassMode;
        cfg.audio_interp_mode = (int)settings.AudioInterpMode;
        cfg.master_volume = Math.Clamp(settings.MasterVolume, 0f, 2.0f);

        bool effHardcore = hardcoreActive || _hardcoreMode;
        cfg.run_ahead_frames = Math.Clamp(settings.RunAheadFrames, 0, 2);
        cfg.rewind_enabled = (settings.RewindEnabled && !effHardcore) ? 1 : 0;
        cfg.rewind_buffer_mb = Math.Clamp(settings.RewindBufferMb, 4, 128);
        cfg.rewind_interval = Math.Clamp(settings.RewindInterval, 1, 10);
        _rewindInterval = Math.Clamp(settings.RewindInterval <= 0 ? 1 : settings.RewindInterval, 1, 8);
        cfg.dynamic_rate_control = settings.DynamicRateControl ? 1 : 0;
        cfg.drc_max_skew = Math.Clamp(settings.DrcMaxSkew, 0.001f, 0.05f);
        cfg.pc88_model = Math.Clamp(settings.Pc88Model, 0, 3);
        cfg.pc98_cpu_clock_mhz = settings.Pc98CpuClockMhz <= 0 ? 0 : Math.Clamp(settings.Pc98CpuClockMhz, 8, 200);

        string biosDir = string.IsNullOrWhiteSpace(settings.BiosDirectoryPath)
            ? StormGrafxPaths.BiosDirectory
            : settings.BiosDirectoryPath.Trim();
        Directory.CreateDirectory(biosDir);
        StormGrafxPaths.SyncBundledBios(biosDir);
        Directory.CreateDirectory(StormGrafxPaths.SavesDirectory);
        cfg.SetBiosDir(biosDir);
        cfg.SetSaveDir(StormGrafxPaths.SavesDirectory);

        int effectiveOverclock = effHardcore ? 100 : Math.Clamp(settings.CpuOverclockPct, 50, 400);

        lock (_coreLock)
        {
            NativeCoreBindings.storm_grafx_set_config(_ctx, &cfg);
            NativeCoreBindings.storm_grafx_set_optimization_profile(_ctx, (int)settings.OptimizationProfile);
            NativeCoreBindings.storm_grafx_set_upscale(_ctx, Math.Clamp(settings.ResolutionScale, 1, 4), (int)settings.UpscaleMode);
            NativeCoreBindings.storm_grafx_set_performance(_ctx, effectiveOverclock, Math.Clamp(settings.FrameSkip, 0, 4));
            RefreshVideoInfoLocked();
        }

        _audioOut.IsMuted = settings.AudioMuted;
        _audioOut.StereoPanoramaLevel = Math.Clamp(settings.AudioStereoPanorama, 0, 12);
        _audioOut.Volume = 1.0f;
        _fastForwardMult = Math.Clamp(settings.FastForwardMultiplier, 1f, 8f);
        _configuredFastForwardMult = _fastForwardMult;
        _rewindSpeedMult = float.IsFinite(settings.RewindSpeedMultiplier)
            ? Math.Clamp(settings.RewindSpeedMultiplier, 0.5f, 4.0f)
            : 1.0f;
        _swapPlayersP1P2 = settings.SwapPlayer1And2;
        _rightStickMode = Enum.IsDefined(typeof(RightStickMode), settings.RightStickMode)
            ? (int)settings.RightStickMode
            : (int)RightStickMode.Auto;
        _rightStickDeadzonePercent = Math.Clamp(settings.RightStickDeadzonePercent, 5, 50);
        _player1DeadzonePercent = Math.Clamp(settings.Player1DeadzonePercent, 5, 50);
        _player2DeadzonePercent = Math.Clamp(settings.Player2DeadzonePercent, 5, 50);
        _rightStickSensitivity = float.IsFinite(settings.RightStickSensitivity)
            ? Math.Clamp(settings.RightStickSensitivity, 0.4f, 3.0f)
            : 1.2f;
        _sixButtonPad = settings.SixButtonPad;
        _mouseCaptureEnabled = settings.MouseCaptureEnabled;
        _fastForwardMode = string.Equals(settings.FastForwardMode, "toggle", StringComparison.OrdinalIgnoreCase) ? "toggle" : "hold";
        lock (_hotkeyLock)
        {
            _xinputHotkeyBindings = settings.XInputHotkeyBindings != null
                ? new Dictionary<string, string>(settings.XInputHotkeyBindings, StringComparer.OrdinalIgnoreCase)
                : new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            _player1PadBindings = settings.Player1XInputPadBindings != null
                ? new Dictionary<string, string>(settings.Player1XInputPadBindings, StringComparer.OrdinalIgnoreCase)
                : GrafxAppSettings.CreateDefaultXInputPadBindings();
            _player2PadBindings = settings.Player2XInputPadBindings != null
                ? new Dictionary<string, string>(settings.Player2XInputPadBindings, StringComparer.OrdinalIgnoreCase)
                : GrafxAppSettings.CreateDefaultXInputPadBindings();
        }
    }

    public bool LoadAndStartRom(
        GrafxRomRecord rom,
        GrafxAppSettings settings,
        GrafxCheatService cheatService,
        RetroAchievementsService raService)
    {
        Stop();
        LastErrorMessage = string.Empty;
        string launchPath = rom.IsCloudSgw && !string.IsNullOrWhiteSpace(rom.StreamedLocalPath)
            ? rom.StreamedLocalPath
            : rom.FilePath;
        if (_ctx == nint.Zero || string.IsNullOrWhiteSpace(launchPath) || !File.Exists(launchPath)) return false;

        string biosDir = string.IsNullOrWhiteSpace(settings.BiosDirectoryPath)
            ? StormGrafxPaths.BiosDirectory
            : settings.BiosDirectoryPath.Trim();

        // Pre-launch BIOS check (STORM_ERR_BIOS_MISSING)
        var biosReport = BiosInspection.InspectSystem(rom.Platform, biosDir);
        if (biosReport.LaunchBlocked)
        {
            LastErrorMessage = !string.IsNullOrWhiteSpace(biosReport.Summary)
                ? biosReport.Summary
                : GrafxLoc.Format("BiosMissingRequiredFmt", rom.PlatformFullName);
            BiosMissing?.Invoke(rom.Platform, biosReport);
            StatusMessage?.Invoke(LastErrorMessage);
            return false;
        }

        _raService = raService;
        _hardcoreMode = raService.IsEnabled && raService.IsHardcoreMode;
        LoadedRaHash = string.Empty;
        ActiveVideoFilterOverride = null;
        ActiveScaleModeOverride = null;

        // Hint the native core with the record's detected NEC platform when Auto and apply per-game overrides temporarily
        var prevHint = settings.PreferredPlatformHint;
        var prevVideoFilter = settings.VideoFilter;
        var prevScaleMode = settings.ScaleMode;
        var prevFastForward = settings.FastForwardMultiplier;
        var prevRewind = settings.RewindEnabled;

        if (prevHint == StormPlatform.None && rom.Platform != StormPlatform.None)
        {
            settings.PreferredPlatformHint = rom.Platform;
        }
        if (rom.OverrideVideoFilter.HasValue)
        {
            settings.VideoFilter = rom.OverrideVideoFilter.Value;
        }
        if (rom.OverrideScaleMode.HasValue)
        {
            settings.ScaleMode = rom.OverrideScaleMode.Value;
        }
        if (rom.OverrideFastForwardMultiplier.HasValue)
        {
            settings.FastForwardMultiplier = Math.Clamp(rom.OverrideFastForwardMultiplier.Value, 1.0f, 8.0f);
        }
        if (rom.OverrideRewindEnabled.HasValue)
        {
            settings.RewindEnabled = rom.OverrideRewindEnabled.Value;
        }

        ActiveVideoFilterOverride = rom.OverrideVideoFilter;
        ActiveScaleModeOverride = rom.OverrideScaleMode;
        try
        {
            ApplySettings(settings, _hardcoreMode);
        }
        finally
        {
            settings.PreferredPlatformHint = prevHint;
            settings.VideoFilter = prevVideoFilter;
            settings.ScaleMode = prevScaleMode;
            settings.FastForwardMultiplier = prevFastForward;
            settings.RewindEnabled = prevRewind;
        }

        int rc = NativeCoreBindings.StormErrLoadFailed;
        StormGrafxRomInfo info = default;
        bool isZip = string.Equals(Path.GetExtension(launchPath), ".zip", StringComparison.OrdinalIgnoreCase);

        lock (_coreLock)
        {
            NativeCoreBindings.storm_grafx_ra_clear_all(_ctx);
            NativeCoreBindings.storm_grafx_set_hardcore_mode(_ctx, 0);

            rc = NativeCoreBindings.storm_grafx_load_rom_file(_ctx, launchPath);
            if (rc != NativeCoreBindings.StormOk && rc != NativeCoreBindings.StormErrBiosMissing && isZip)
            {
                if (GrafxRomLibrary.TryExtractRomFromZip(launchPath, out byte[] zipRomBytes, out string innerEntryName))
                {
                    fixed (byte* p = zipRomBytes)
                    {
                        rc = NativeCoreBindings.storm_grafx_load_rom_buffer(_ctx, p, (nuint)zipRomBytes.Length, innerEntryName);
                    }
                }
            }

            if (rc == NativeCoreBindings.StormErrBiosMissing)
            {
                string nativeErr = NativeCoreBindings.GetLastError(_ctx);
                LastErrorMessage = !string.IsNullOrWhiteSpace(nativeErr) ? nativeErr : biosReport.Summary;
                BiosMissing?.Invoke(rom.Platform, biosReport);
                StatusMessage?.Invoke(LastErrorMessage);
                return false;
            }

            if (rc != NativeCoreBindings.StormOk)
            {
                string nativeErr = NativeCoreBindings.GetLastError(_ctx);
                LastErrorMessage = !string.IsNullOrWhiteSpace(nativeErr)
                    ? nativeErr
                    : GrafxLoc.Format("UiLaunchFailedFmt", rom.FileName);
                StatusMessage?.Invoke(LastErrorMessage);
                return false;
            }

            // Auto-apply matching .ips / .ups / .bps soft patch if present alongside ROM (pre-boot only, before Hardcore lock)
            if (!_hardcoreMode && !rom.IsCloudSgw)
            {
                TryAutoApplyAdjacentPatchLocked(launchPath);
            }

            NativeCoreBindings.storm_grafx_set_hardcore_mode(_ctx, _hardcoreMode ? 1 : 0);

            NativeCoreBindings.storm_grafx_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            ActiveHardwareFlags = (StormHwFlags)info.hw_flags;
            _activeCoreName = info.GetActiveCore();
            _raService.SetActiveCore(_activeCoreName);

            string? loadedHash = NativeCoreBindings.GetLoadedRaHash(_ctx);
            LoadedRaHash = !string.IsNullOrWhiteSpace(loadedHash)
                ? loadedHash
                : raService.ComputeRomHash(launchPath, ActivePlatform);
            _activeRomKey = !string.IsNullOrWhiteSpace(rom.FileName) ? rom.FileName : rom.GameCode;
            _activeSramPath = StormGrafxPaths.GetSaveFilePath(_activeRomKey);

            if (File.Exists(_activeSramPath))
            {
                _sramLoaded = NativeCoreBindings.storm_grafx_load_sram_file(_ctx, _activeSramPath) == NativeCoreBindings.StormOk;
            }
            else
            {
                _sramLoaded = false;
            }

            RefreshVideoInfoLocked();
            NativeCoreBindings.GetCompilerStats(_ctx, out _lastCompilerStats);

            bool cheatsAllowed = !_hardcoreMode && raService.IsFeatureAllowedInCurrentMode("cheats");
            cheatService.LoadCheatsForRom(_activeRomKey);
            cheatService.ApplyToNative(_ctx, cheatsAllowed);
        }

        _frameCounter = 0;
        _isPaused = false;
        _fastForwardActive = false;
        _rightStickPadMask = 0;
        _keyboardRewindHold = false;
        _gamepadRewindHold = false;
        _rightStickRewindHold = false;
        _pointerRewindHold = false;
        _latchedRewindActive = false;
        _prevXInputHotkeyStates.Clear();
        lock (_rightStickLock)
        {
            _rightStickLastRx = 0f;
            _rightStickLastRy = 0f;
            _rightStickHudStatus = string.Empty;
            _cursorX = 0.5f;
            _cursorY = 0.5f;
        }
        Interlocked.Exchange(ref _lastMouseMoveTicks, 0);
        _stopRequested = false;
        _isRunning = true;
        _audioOut.BeginHighResTimer();

        _runnerThread = new Thread(EmulationLoop)
        {
            IsBackground = true,
            Name = "STORM_GRAFX_EmuLoop",
            Priority = ThreadPriority.AboveNormal
        };
        _runnerThread.Start();
        return true;
    }

    public bool LoadRomBufferForTest(byte[] romBytes, string virtualName, StormCoreBackend preferredCore = StormCoreBackend.Geargrafx)
    {
        if (_ctx == nint.Zero || romBytes.Length == 0) return false;
        lock (_coreLock)
        {
            StormGrafxConfig cfg = default;
            NativeCoreBindings.storm_grafx_get_default_config(&cfg);
            cfg.preferred_core_pce = (int)preferredCore;
            cfg.rewind_enabled = 1;
            NativeCoreBindings.storm_grafx_set_config(_ctx, &cfg);

            int rc;
            fixed (byte* p = romBytes)
            {
                rc = NativeCoreBindings.storm_grafx_load_rom_buffer(_ctx, p, (nuint)romBytes.Length, virtualName);
            }
            if (rc != NativeCoreBindings.StormOk) return false;

            StormGrafxRomInfo info = default;
            NativeCoreBindings.storm_grafx_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            _activeCoreName = info.GetActiveCore();
            RefreshVideoInfoLocked();
            return true;
        }
    }

    public bool RunSingleFrameForTest(out int width, out int height)
    {
        width = _frameWidth;
        height = _frameHeight;
        if (_ctx == nint.Zero) return false;

        lock (_coreLock)
        {
            if (NativeCoreBindings.storm_grafx_run_frame(_ctx) != NativeCoreBindings.StormOk) return false;
            RefreshVideoInfoLocked();
            CopyFrameLocked();
            width = _frameWidth;
            height = _frameHeight;
            return true;
        }
    }

    public void Stop()
    {
        StopRaPingTimer();
        _stopRequested = true;
        _isRunning = false;
        if (_runnerThread != null && _runnerThread.IsAlive)
        {
            _runnerThread.Join(1500);
        }
        _runnerThread = null;
        _gamepad.StopRumble();
        _rightStickPadMask = 0;
        UpdateRightStickTelemetry(0f, 0f, string.Empty);
        Interlocked.Exchange(ref _lastMouseMoveTicks, 0);
        _audioOut.ResetQueue();
        _audioOut.EndHighResTimer();

        lock (_raStateLock)
        {
            _activeRaSession = null;
            _activeGameHash = string.Empty;
            _currentRichPresence = string.Empty;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        LoadedRaHash = string.Empty;
        ActiveVideoFilterOverride = null;
        ActiveScaleModeOverride = null;

        lock (_coreLock)
        {
            FlushSramLocked();
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_grafx_ra_clear_all(_ctx);
                NativeCoreBindings.storm_grafx_unload_rom(_ctx);
            }
        }
    }

    public void SetKeyboardRewindHold(bool active)
    {
        if (active && _fastForwardActive) SetFastForward(false, 1.0f);
        _keyboardRewindHold = active;
        if (!active) _hcRewindNotified = false;
    }

    public void SetPointerRewindHold(bool active)
    {
        if (active && _hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreRewindHardcoreBlocked"));
            _pointerRewindHold = false;
            _latchedRewindActive = false;
            return;
        }
        if (active && _fastForwardActive) SetFastForward(false, 1.0f);
        _pointerRewindHold = active;
        if (!active)
        {
            _latchedRewindActive = false;
            _hcRewindNotified = false;
        }
    }

    public void SetRewindLatched(bool active)
    {
        if (active && _hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreRewindHardcoreBlocked"));
            _latchedRewindActive = false;
            _pointerRewindHold = false;
            return;
        }
        if (active && _fastForwardActive) SetFastForward(false, 1.0f);
        _latchedRewindActive = active;
        if (!active)
        {
            _pointerRewindHold = false;
            _hcRewindNotified = false;
        }
    }

    public void SetPaused(bool paused)
    {
        _isPaused = paused;
        if (paused)
        {
            _keyboardRewindHold = false;
            _gamepadRewindHold = false;
            _rightStickRewindHold = false;
            _pointerRewindHold = false;
            _latchedRewindActive = false;
            _gamepad.StopRumble();
            _audioOut.ResetQueue();
            lock (_coreLock)
            {
                FlushSramLocked();
            }
        }
    }

    public void Reset()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                FlushSramLocked();
                NativeCoreBindings.storm_grafx_reset(_ctx);
                NativeCoreBindings.storm_grafx_ra_reset(_ctx);
            }
        }
        lock (_raStateLock)
        {
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        StatusMessage?.Invoke(GrafxLoc.T("CoreConsoleReset"));
    }

    // -----------------------------------------------------------------------
    // 6-Button Pad, NEC Keyboard, NEC Mouse & Multi-Media Swap
    // -----------------------------------------------------------------------
    public void SetKeyboardMask(uint mask) => _keyboardMask = mask;
    public void SetOverlayMask(uint mask) => _overlayMask = mask;
    public void SetPort2Mask(uint mask) => _port2Mask = mask;
    public void SetRewindSpeedMultiplier(float multiplier)
        => _rewindSpeedMult = float.IsFinite(multiplier) ? Math.Clamp(multiplier, 0.5f, 4.0f) : 1.0f;
    public void SetSwapPlayersP1P2(bool swap) => _swapPlayersP1P2 = swap;

    public void SendNecKey(int necScancode, bool pressed)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                NativeCoreBindings.storm_grafx_send_key(_ctx, necScancode, pressed ? 1 : 0);
            }
        }
    }

    public void SendNecKey(StormNecKey key, bool pressed) => SendNecKey((int)key, pressed);

    public void SendNecAsciiChar(char ch, bool pressed)
    {
        if (ch is >= ' ' and <= '~')
        {
            SendNecKey((int)StormNecKey.AsciiBase + ch, pressed);
        }
    }

    public void SendMouse(int dx, int dy, uint buttonsMask)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                NativeCoreBindings.storm_grafx_send_mouse(_ctx, dx, dy, buttonsMask);
            }
        }
    }

    public bool SwapMedia(int slot, string? mediaPath)
    {
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_grafx_swap_media(_ctx, slot, mediaPath);
            if (rc == NativeCoreBindings.StormOk)
            {
                string label = string.IsNullOrWhiteSpace(mediaPath)
                    ? GrafxLoc.Format("CoreMediaEjectedFmt", slot + 1)
                    : GrafxLoc.Format("CoreMediaSwappedFmt", slot + 1, Path.GetFileName(mediaPath));
                StatusMessage?.Invoke(label);
                return true;
            }
            StatusMessage?.Invoke(GrafxLoc.Format("CoreMediaSwapFailedFmt", slot + 1));
            return false;
        }
    }

    public StormCompilerStats GetCompilerStats()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && NativeCoreBindings.GetCompilerStats(_ctx, out var stats))
            {
                _lastCompilerStats = stats;
            }
            return _lastCompilerStats;
        }
    }

    public void SetFastForward(bool enabled, float multiplier = 3.0f)
    {
        if (_hardcoreMode && enabled && multiplier < 1.0f)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreSlowdownHardcoreBlocked"));
            multiplier = 1.0f;
            enabled = false;
        }
        if (enabled)
        {
            _latchedRewindActive = false;
            _pointerRewindHold = false;
            _keyboardRewindHold = false;
            _gamepadRewindHold = false;
            _rightStickRewindHold = false;
        }
        _fastForwardActive = enabled;
        _fastForwardMult = _hardcoreMode
            ? Math.Clamp(multiplier, 1.0f, 8.0f)
            : Math.Clamp(multiplier, 0.25f, 8.0f);
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_grafx_set_fast_forward(_ctx, enabled ? _fastForwardMult : 1.0f);
            }
        }
    }

    public bool StepFrame()
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreStepHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_grafx_run_frame(_ctx);
            if (rc == NativeCoreBindings.StormOk)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public bool ApplyPatchFile(string patchPath)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CorePatchHardcoreBlocked"));
            return false;
        }
        if (string.IsNullOrWhiteSpace(patchPath) || !File.Exists(patchPath)) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_grafx_apply_patch_file(_ctx, patchPath);
            if (rc == NativeCoreBindings.StormOk)
            {
                RefreshVideoInfoLocked();
                StatusMessage?.Invoke(GrafxLoc.Format("CorePatchAppliedFmt", Path.GetFileName(patchPath)));
                return true;
            }
            return false;
        }
    }

    public bool SaveState(int slot)
    {
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        Directory.CreateDirectory(StormGrafxPaths.StatesDirectory);
        string path = StormGrafxPaths.GetSaveStateFilePath(_activeRomKey, slot);
        bool ok;
        byte[]? raProg = null;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            ok = NativeCoreBindings.storm_grafx_save_state_file(_ctx, path) == NativeCoreBindings.StormOk;
            FlushSramLocked();
            if (ok)
            {
                if (!_hardcoreMode)
                {
                    raProg = NativeCoreBindings.SerializeRaProgress(_ctx);
                }
                CopyFrameLocked();
                try
                {
                    string thumbPath = StormGrafxPaths.GetSaveStateThumbnailPath(_activeRomKey, slot);
                    lock (_frameLock)
                    {
                        if (_frameBgra.Length >= _frameWidth * _frameHeight * 4 && _frameWidth > 0 && _frameHeight > 0)
                        {
                            WriteBgraPng(thumbPath, _frameBgra, _frameWidth, _frameHeight);
                        }
                    }
                }
                catch
                {
                }
            }
        }
        if (ok && !_hardcoreMode && raProg is { Length: > 0 })
        {
            try { File.WriteAllBytes(path + ".raprog", raProg); } catch { }
        }
        if (ok) StatusMessage?.Invoke(GrafxLoc.Format("CoreStateSavedFmt", slot + 1));
        return ok;
    }

    public bool LoadState(int slot)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreLoadHardcoreBlocked"));
            return false;
        }
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        string path = StormGrafxPaths.GetSaveStateFilePath(_activeRomKey, slot);
        if (!File.Exists(path)) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            bool ok = NativeCoreBindings.storm_grafx_load_state_file(_ctx, path) == NativeCoreBindings.StormOk;
            if (ok)
            {
                string progPath = path + ".raprog";
                if (File.Exists(progPath))
                {
                    try
                    {
                        byte[] progBytes = File.ReadAllBytes(progPath);
                        NativeCoreBindings.DeserializeRaProgress(_ctx, progBytes);
                    }
                    catch { }
                }
                CopyFrameLocked();
                StatusMessage?.Invoke(GrafxLoc.Format("CoreStateLoadedFmt", slot + 1));
            }
            return ok;
        }
    }

    public bool RewindStep()
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreRewindHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            if (NativeCoreBindings.storm_grafx_rewind_step(_ctx) == NativeCoreBindings.StormOk)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public int GetRewindAvailableFrames()
    {
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_grafx_rewind_available_frames(_ctx) : 0;
        }
    }

    public int CopyCurrentFrameBgra(ref byte[] dst, out int width, out int height)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            int need = width * height * 4;
            if (dst.Length != need) dst = new byte[need];
            Buffer.BlockCopy(_frameBgra, 0, dst, 0, Math.Min(need, _frameBgra.Length));
            return need;
        }
    }

    public bool CopyFramePairBgra(ref byte[] prevDst, ref byte[] currDst, out int width, out int height, out long seq, out float progress)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            seq = _frameSeq;
            int need = width * height * 4;
            if (need <= 0 || _frameBgra.Length < need || _frameSeq <= 0)
            {
                progress = 0f;
                return false;
            }

            if (currDst.Length != need) currDst = new byte[need];
            if (prevDst.Length != need) prevDst = new byte[need];

            Buffer.BlockCopy(_frameBgra, 0, currDst, 0, need);
            if (_prevFrameBgra.Length >= need)
            {
                Buffer.BlockCopy(_prevFrameBgra, 0, prevDst, 0, need);
            }
            else
            {
                Buffer.BlockCopy(_frameBgra, 0, prevDst, 0, need);
            }

            if (_isPaused || _fastForwardActive || !_isRunning)
            {
                progress = 0f;
            }
            else
            {
                long now = Stopwatch.GetTimestamp();
                long period = Math.Max(1L, _framePeriodTicks);
                progress = Math.Clamp((float)((now - _lastFrameTicks) / (double)period), 0f, 1f);
            }
            return true;
        }
    }

    private static uint MapXInputToNecPad(uint xinputMask) => xinputMask;

    private static short ToInt16Axis(float value)
        => (short)Math.Clamp((int)MathF.Round(Math.Clamp(value, -1f, 1f) * 32767f), short.MinValue, short.MaxValue);

    private RightStickMode ResolveEffectiveRightStickMode()
    {
        var mode = (RightStickMode)_rightStickMode;
        if (mode != RightStickMode.Auto) return mode;

        bool isComputerOrPcfx = ActivePlatform is StormPlatform.Pcfx
            or StormPlatform.Pc6001 or StormPlatform.Pc6601
            or StormPlatform.Pc8001 or StormPlatform.Pc8801
            or StormPlatform.Pc9801 or StormPlatform.Pc9821;
        bool hasMouseHw = ActiveHardwareFlags.HasFlag(StormHwFlags.Mouse) && _mouseCaptureEnabled;
        return (isComputerOrPcfx || hasMouseHw) ? RightStickMode.NecMouse : RightStickMode.FaceButtons;
    }

    private void UpdateRightStickTelemetry(float rx, float ry, string hudStatus)
    {
        lock (_rightStickLock)
        {
            _rightStickLastRx = rx;
            _rightStickLastRy = ry;
            _rightStickHudStatus = hudStatus;
        }
    }

    private void EmulationLoop()
    {
        var sw = Stopwatch.StartNew();
        double nextFrameDueSec = sw.Elapsed.TotalSeconds;
        long fpsSampleStartTicks = sw.ElapsedTicks;
        int fpsSampleFrames = 0;
        int sramFlushTick = 0;

        float mouseAccumX = 0f;
        float mouseAccumY = 0f;
        bool mouseEnabledSent = false;
        bool prevMouseR3 = false;
        bool prevR3 = false;
        bool prevHkRight = false;
        bool prevHkLeft = false;
        bool prevHkUp = false;
        bool prevHkDown = false;
        float rewindStepAccum = 0f;

        while (!_stopRequested)
        {
            Dictionary<string, string> hkSnapshot;
            Dictionary<string, string> p1PadSnapshot;
            Dictionary<string, string> p2PadSnapshot;
            lock (_hotkeyLock)
            {
                hkSnapshot = _xinputHotkeyBindings.Count > 0
                    ? new Dictionary<string, string>(_xinputHotkeyBindings, StringComparer.OrdinalIgnoreCase)
                    : new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
                p1PadSnapshot = new Dictionary<string, string>(_player1PadBindings, StringComparer.OrdinalIgnoreCase);
                p2PadSnapshot = new Dictionary<string, string>(_player2PadBindings, StringComparer.OrdinalIgnoreCase);
            }

            if (_isPaused)
            {
                if (_gamepad.PollRawState(out var pausedRaw) &&
                    hkSnapshot.TryGetValue("OpenMenu", out string? openTok) &&
                    !string.IsNullOrWhiteSpace(openTok))
                {
                    bool nowOpen = XInputGamepadService.IsTokenActive(in pausedRaw, openTok);
                    bool wasOpen = _prevXInputHotkeyStates.TryGetValue("OpenMenu", out bool p) && p;
                    _prevXInputHotkeyStates["OpenMenu"] = nowOpen;
                    if (nowOpen && !wasOpen) PauseToggleRequested?.Invoke();
                }
                else
                {
                    _prevXInputHotkeyStates["OpenMenu"] = false;
                }
                Thread.Sleep(16);
                nextFrameDueSec = sw.Elapsed.TotalSeconds;
                continue;
            }

            double frameStartMs = sw.Elapsed.TotalMilliseconds;
            int steps = _fastForwardActive ? Math.Clamp((int)Math.Round(_fastForwardMult), 2, 8) : 1;

            HashSet<string>? suppressedTokens = null;
            foreach (string tok in hkSnapshot.Values)
            {
                if (!string.IsNullOrWhiteSpace(tok))
                {
                    suppressedTokens ??= new HashSet<string>(StringComparer.OrdinalIgnoreCase);
                    suppressedTokens.Add(tok.Trim());
                }
            }

            bool swapPlayers = _swapPlayersP1P2;
            uint rawGpMask = _gamepad.PollPlayerGamepadState(
                0,
                out XInputRawState rawGp,
                out float lx,
                out float ly,
                out float rx,
                out float ry,
                out bool r3Pressed,
                swapPlayers ? _player2DeadzonePercent : _player1DeadzonePercent,
                suppressedTokens,
                swapPlayers ? p2PadSnapshot : p1PadSnapshot);

            bool gpRewindActive = false;
            foreach (string actionKey in GrafxAppSettings.HotkeyActionKeys)
            {
                hkSnapshot.TryGetValue(actionKey, out string? tok);
                bool nowActive = !string.IsNullOrWhiteSpace(tok) && XInputGamepadService.IsTokenActive(in rawGp, tok);
                bool wasActive = _prevXInputHotkeyStates.TryGetValue(actionKey, out bool prevAct) && prevAct;
                _prevXInputHotkeyStates[actionKey] = nowActive;

                switch (actionKey)
                {
                    case "Rewind":
                        if (nowActive) gpRewindActive = true;
                        break;
                    case "HoldFastForward":
                        if (nowActive != wasActive)
                            SetFastForward(nowActive, nowActive ? _configuredFastForwardMult : 1.0f);
                        break;
                    case "FastForward":
                        if (string.Equals(_fastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
                        {
                            if (nowActive != wasActive)
                                SetFastForward(nowActive, nowActive ? _configuredFastForwardMult : 1.0f);
                        }
                        else if (nowActive && !wasActive)
                        {
                            SetFastForward(!_fastForwardActive, _configuredFastForwardMult);
                        }
                        break;
                    case "QuickSave":
                        if (nowActive && !wasActive) SaveState(0);
                        break;
                    case "QuickLoad":
                        if (nowActive && !wasActive) LoadState(0);
                        break;
                    case "SwapMedia":
                        if (nowActive && !wasActive) SwapMediaRequested?.Invoke();
                        break;
                    case "ToggleKeyboard":
                        if (nowActive && !wasActive) ToggleKeyboardRequested?.Invoke();
                        break;
                    case "OpenMenu":
                        if (nowActive && !wasActive) PauseToggleRequested?.Invoke();
                        break;
                }
            }
            _gamepadRewindHold = gpRewindActive;
            uint gpNecMask = MapXInputToNecPad(rawGpMask);
            uint rawGp2Mask = _gamepad.PollPlayerGamepadState(
                1,
                out _,
                out _,
                out _,
                out _,
                out _,
                out _,
                swapPlayers ? _player1DeadzonePercent : _player2DeadzonePercent,
                null,
                swapPlayers ? p1PadSnapshot : p2PadSnapshot);
            uint gp2NecMask = MapXInputToNecPad(rawGp2Mask);

            RightStickMode effMode = ResolveEffectiveRightStickMode();
            uint rsPadMask = 0;
            int mouseDx = 0;
            int mouseDy = 0;
            bool sendMousePacket = false;
            bool enableMouseNow = false;
            bool deflected = MathF.Abs(rx) > 0.05f || MathF.Abs(ry) > 0.05f || r3Pressed;
            string hudStatus = string.Empty;

            switch (effMode)
            {
                case RightStickMode.NecMouse:
                {
                    bool mouseActive = MathF.Abs(rx) > 0.001f || MathF.Abs(ry) > 0.001f || r3Pressed;
                    if (mouseActive && !mouseEnabledSent)
                    {
                        enableMouseNow = true;
                        mouseEnabledSent = true;
                    }
                    const float basePxPerFrame = 8.0f;
                    mouseAccumX += rx * basePxPerFrame * _rightStickSensitivity;
                    mouseAccumY += -ry * basePxPerFrame * _rightStickSensitivity;
                    mouseDx = (int)MathF.Truncate(mouseAccumX);
                    mouseDy = (int)MathF.Truncate(mouseAccumY);
                    mouseAccumX -= mouseDx;
                    mouseAccumY -= mouseDy;

                    if (mouseDx != 0 || mouseDy != 0 || r3Pressed != prevMouseR3)
                    {
                        sendMousePacket = true;
                        float refW = Math.Max(256, _frameWidth);
                        float refH = Math.Max(192, _frameHeight);
                        lock (_rightStickLock)
                        {
                            _cursorX = Math.Clamp(_cursorX + mouseDx / refW, 0f, 1f);
                            _cursorY = Math.Clamp(_cursorY + mouseDy / refH, 0f, 1f);
                        }
                        if (mouseDx != 0 || mouseDy != 0)
                        {
                            Interlocked.Exchange(ref _lastMouseMoveTicks, Stopwatch.GetTimestamp());
                        }
                    }
                    prevMouseR3 = r3Pressed;
                    if (deflected) hudStatus = r3Pressed ? "MOUSE CLICK" : "MOUSE";
                    break;
                }
                case RightStickMode.FaceButtons:
                {
                    _rightStickRewindHold = false;
                    bool SupRs(string t) => suppressedTokens != null && suppressedTokens.Contains(t);
                    const float thresh = 0.35f;
                    bool sixBtn = _sixButtonPad || ActiveHardwareFlags.HasFlag(StormHwFlags.SixButton);
                    if (rx > thresh && !SupRs("RS_RIGHT")) rsPadMask |= (uint)StormKeyMask.ButtonI;
                    if (ry < -thresh && !SupRs("RS_DOWN")) rsPadMask |= (uint)StormKeyMask.ButtonII;
                    if (rx < -thresh && !SupRs("RS_LEFT")) rsPadMask |= (uint)(sixBtn ? StormKeyMask.ButtonIII : StormKeyMask.ButtonII);
                    if (ry > thresh && !SupRs("RS_UP")) rsPadMask |= (uint)(sixBtn ? StormKeyMask.ButtonIV : StormKeyMask.ButtonI);
                    if (r3Pressed && !prevR3 && !SupRs("R3"))
                    {
                        SetFastForward(!_fastForwardActive, _configuredFastForwardMult);
                    }
                    if (deflected)
                    {
                        hudStatus = rsPadMask != 0 ? "FACE" : (r3Pressed ? "FF" : "PAD");
                    }
                    break;
                }
                case RightStickMode.DpadMirror:
                {
                    _rightStickRewindHold = false;
                    bool SupRs(string t) => suppressedTokens != null && suppressedTokens.Contains(t);
                    const float thresh = 0.35f;
                    if (rx > thresh && !SupRs("RS_RIGHT")) rsPadMask |= (uint)StormKeyMask.Right;
                    if (rx < -thresh && !SupRs("RS_LEFT")) rsPadMask |= (uint)StormKeyMask.Left;
                    if (ry > thresh && !SupRs("RS_UP")) rsPadMask |= (uint)StormKeyMask.Up;
                    if (ry < -thresh && !SupRs("RS_DOWN")) rsPadMask |= (uint)StormKeyMask.Down;
                    if (r3Pressed && !prevR3 && !SupRs("R3"))
                    {
                        PauseRequested?.Invoke();
                    }
                    if (deflected) hudStatus = "D-PAD";
                    break;
                }
                case RightStickMode.Hotkeys:
                {
                    bool SupRs(string t) => suppressedTokens != null && suppressedTokens.Contains(t);
                    const float hkThresh = 0.45f;
                    bool hkRight = !SupRs("RS_RIGHT") && rx > hkThresh;
                    bool hkLeft = !SupRs("RS_LEFT") && rx < -hkThresh;
                    bool hkUp = !SupRs("RS_UP") && ry > hkThresh;
                    bool hkDown = !SupRs("RS_DOWN") && ry < -hkThresh;
                    if (hkRight && !prevHkRight) SetFastForward(!_fastForwardActive, _configuredFastForwardMult);
                    _rightStickRewindHold = hkLeft;
                    if (hkUp && !prevHkUp) SaveState(0);
                    if (hkDown && !prevHkDown) LoadState(0);
                    if (r3Pressed && !prevR3 && !SupRs("R3")) PauseRequested?.Invoke();
                    prevHkRight = hkRight;
                    prevHkLeft = hkLeft;
                    prevHkUp = hkUp;
                    prevHkDown = hkDown;
                    if (deflected) hudStatus = "HOTKEYS";
                    break;
                }
                default:
                    mouseAccumX = 0f;
                    mouseAccumY = 0f;
                    break;
            }

            if (effMode != RightStickMode.Hotkeys)
            {
                _rightStickRewindHold = false;
                prevHkRight = false;
                prevHkLeft = false;
                prevHkUp = false;
                prevHkDown = false;
            }
            if (effMode != RightStickMode.NecMouse)
            {
                prevMouseR3 = false;
            }
            prevR3 = r3Pressed;

            _rightStickPadMask = rsPadMask;
            UpdateRightStickTelemetry(rx, ry, hudStatus);

            bool rewindHeld = _latchedRewindActive || _pointerRewindHold || _keyboardRewindHold || _gamepadRewindHold || _rightStickRewindHold;
            if (rewindHeld)
            {
                if (_hardcoreMode)
                {
                    _latchedRewindActive = false;
                    _pointerRewindHold = false;
                    rewindStepAccum = 0f;
                    if (!_hcRewindNotified)
                    {
                        _hcRewindNotified = true;
                        StatusMessage?.Invoke(GrafxLoc.T("CoreRewindHardcoreBlocked"));
                    }
                }
                else
                {
                    _hcRewindNotified = false;
                    int rwFrames = 0;
                    bool steppedAny = false;
                    rewindStepAccum += Math.Clamp(_rewindSpeedMult, 0.5f, 4.0f) / Math.Max(1, _rewindInterval);
                    int rwSteps = 0;
                    while (rewindStepAccum >= 1.0f && rwSteps < 8)
                    {
                        rewindStepAccum -= 1.0f;
                        rwSteps++;
                    }
                    lock (_coreLock)
                    {
                        if (_ctx == nint.Zero || _stopRequested) break;
                        for (int rs = 0; rs < rwSteps; rs++)
                        {
                            if (NativeCoreBindings.storm_grafx_rewind_step(_ctx) == NativeCoreBindings.StormOk)
                            {
                                steppedAny = true;
                            }
                            else
                            {
                                break;
                            }
                        }
                        if (steppedAny)
                        {
                            CopyFrameLocked();
                        }
                        rwFrames = NativeCoreBindings.storm_grafx_rewind_available_frames(_ctx);
                    }
                    if (rwSteps > 0 && (!steppedAny || rwFrames <= 0))
                    {
                        _latchedRewindActive = false;
                    }
                    _frameCounter++;
                    FrameCompleted?.Invoke(new GrafxFrameMetrics(
                        _frameWidth,
                        _frameHeight,
                        _targetFps,
                        _measuredFps,
                        sw.Elapsed.TotalMilliseconds - frameStartMs,
                        rwFrames,
                        _activeCoreName,
                        _lastCompilerStats));
                    double rwStepPeriod = 1.0 / Math.Max(30.0, _targetFps);
                    nextFrameDueSec += rwStepPeriod;
                    double rwNow = sw.Elapsed.TotalSeconds;
                    if (rwNow - nextFrameDueSec > 0.1) nextFrameDueSec = rwNow;
                    while (true)
                    {
                        double rem = nextFrameDueSec - sw.Elapsed.TotalSeconds;
                        if (rem <= 0 || _stopRequested) break;
                        if (rem > 0.0025) Thread.Sleep(1); else Thread.SpinWait(64);
                    }
                    continue;
                }
            }
            else
            {
                _hcRewindNotified = false;
                rewindStepAccum = 0f;
            }

            // Rule 23: Touch overlay and keyboard virtual mask always drive Port 0 (1P) ONLY.
            uint p1PhysMask = swapPlayers ? gp2NecMask : (gpNecMask | rsPadMask);
            uint p2PhysMask = swapPlayers ? (gpNecMask | rsPadMask) : gp2NecMask;
            uint virtualMask = _keyboardMask | _overlayMask;
            uint combinedMask = p1PhysMask | virtualMask;
            uint combinedPort2Mask = p2PhysMask | _port2Mask;

            int rwAvail = 0;

            lock (_coreLock)
            {
                if (_ctx == nint.Zero || _stopRequested) break;

                NativeCoreBindings.storm_grafx_set_keys_port(_ctx, 0, combinedMask);
                NativeCoreBindings.storm_grafx_set_analog(_ctx, ToInt16Axis(lx), ToInt16Axis(ly), ToInt16Axis(rx), ToInt16Axis(ry));
                if (enableMouseNow)
                {
                    NativeCoreBindings.storm_grafx_set_mouse_enabled(_ctx, 1);
                }
                if (sendMousePacket)
                {
                    NativeCoreBindings.storm_grafx_send_mouse(_ctx, mouseDx, mouseDy, r3Pressed ? 1u : 0u);
                }
                NativeCoreBindings.storm_grafx_set_keys_port(_ctx, 1, combinedPort2Mask);

                for (int s = 0; s < steps; s++)
                {
                    NativeCoreBindings.storm_grafx_run_frame(_ctx);
                }

                NativeCoreBindings.storm_grafx_set_audio_buffer_level(_ctx, _audioOut.GetQueueFillRatio());
                fixed (short* aPtr = _audioScratch)
                {
                    bool submitAudio = !_fastForwardActive || steps <= 2;
                    while (true)
                    {
                        int gotFrames = NativeCoreBindings.storm_grafx_read_audio(_ctx, aPtr, 4096);
                        if (gotFrames <= 0) break;
                        if (submitAudio)
                        {
                            _audioOut.SubmitSamples(_audioScratch.AsSpan(0, gotFrames * 2), gotFrames);
                        }
                        if (gotFrames < 4096) break;
                    }
                }

                RefreshVideoInfoLocked();
                CopyFrameLocked();
                rwAvail = NativeCoreBindings.storm_grafx_rewind_available_frames(_ctx);

                sramFlushTick++;
                if (sramFlushTick % 30 == 0)
                {
                    NativeCoreBindings.GetCompilerStats(_ctx, out _lastCompilerStats);
                }
                if (sramFlushTick >= 180)
                {
                    sramFlushTick = 0;
                    FlushSramLocked();
                }
            }

            _frameCounter++;
            fpsSampleFrames++;
            _lastFrameMs = sw.Elapsed.TotalMilliseconds - frameStartMs;

            double elapsedFpsWindow = (double)(sw.ElapsedTicks - fpsSampleStartTicks) / Stopwatch.Frequency;
            if (elapsedFpsWindow >= 0.5)
            {
                _measuredFps = fpsSampleFrames / elapsedFpsWindow;
                fpsSampleFrames = 0;
                fpsSampleStartTicks = sw.ElapsedTicks;
            }

            FrameCompleted?.Invoke(new GrafxFrameMetrics(
                _frameWidth,
                _frameHeight,
                _targetFps,
                _measuredFps,
                _lastFrameMs,
                rwAvail,
                _activeCoreName,
                _lastCompilerStats));

            double stepPeriod = 1.0 / Math.Max(30.0, _targetFps);
            nextFrameDueSec += stepPeriod;
            double now = sw.Elapsed.TotalSeconds;
            if (now - nextFrameDueSec > 0.1)
            {
                nextFrameDueSec = now;
            }

            while (true)
            {
                double rem = nextFrameDueSec - sw.Elapsed.TotalSeconds;
                if (rem <= 0 || _stopRequested) break;
                if (rem > 0.0025)
                {
                    Thread.Sleep(1);
                }
                else
                {
                    Thread.SpinWait(64);
                }
            }
        }
    }

    private static void WriteBgraPng(string path, byte[] bgraPixels, int w, int h)
    {
        WritePngCore(path, w, h, (raw, y) =>
        {
            int rowOff = y * (1 + w * 4);
            raw[rowOff] = 0;
            for (int x = 0; x < w; x++)
            {
                int srcOff = (y * w + x) * 4;
                int o = rowOff + 1 + x * 4;
                raw[o] = bgraPixels[srcOff + 2];
                raw[o + 1] = bgraPixels[srcOff + 1];
                raw[o + 2] = bgraPixels[srcOff];
                raw[o + 3] = bgraPixels[srcOff + 3];
            }
        });
    }

    private static void WritePngCore(string path, int w, int h, Action<byte[], int> fillRow)
    {
        using var fs = File.Create(path);
        fs.Write([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]);

        byte[] ihdr = new byte[13];
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(0, 4), w);
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(4, 4), h);
        ihdr[8] = 8;
        ihdr[9] = 6;
        WritePngChunk(fs, "IHDR", ihdr);

        byte[] raw = new byte[h * (1 + w * 4)];
        for (int y = 0; y < h; y++)
        {
            fillRow(raw, y);
        }
        using var compMs = new MemoryStream();
        using (var zs = new ZLibStream(compMs, CompressionLevel.Fastest, leaveOpen: true))
        {
            zs.Write(raw, 0, raw.Length);
        }
        WritePngChunk(fs, "IDAT", compMs.ToArray());
        WritePngChunk(fs, "IEND", []);
    }

    private static void WritePngChunk(Stream s, string type, byte[] data)
    {
        Span<byte> len = stackalloc byte[4];
        BinaryPrimitives.WriteInt32BigEndian(len, data.Length);
        s.Write(len);
        byte[] t = System.Text.Encoding.ASCII.GetBytes(type);
        s.Write(t);
        if (data.Length > 0) s.Write(data);
        uint crc = 0xFFFFFFFFu;
        crc = UpdateCrc32(crc, t);
        crc = UpdateCrc32(crc, data);
        crc ^= 0xFFFFFFFFu;
        Span<byte> cb = stackalloc byte[4];
        BinaryPrimitives.WriteUInt32BigEndian(cb, crc);
        s.Write(cb);
    }

    private static uint UpdateCrc32(uint crc, ReadOnlySpan<byte> buf)
    {
        foreach (byte b in buf)
        {
            crc ^= b;
            for (int k = 0; k < 8; k++)
            {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xEDB88320u : (crc >> 1);
            }
        }
        return crc;
    }

    // -----------------------------------------------------------------------
    // Cheats & RAM Search
    // -----------------------------------------------------------------------
    public void ClearCheats()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning) NativeCoreBindings.storm_grafx_cheats_clear(_ctx);
        }
    }

    public bool AddCheat(string name, string code, bool enabled = true)
    {
        if (_hardcoreMode) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            return NativeCoreBindings.storm_grafx_cheat_add(_ctx, name ?? "Cheat", code, enabled ? 1 : 0) == NativeCoreBindings.StormOk;
        }
    }

    public int MemSearchReset(StormMemoryRegion region, int valueSizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreRamHardcoreBlocked"));
            return 0;
        }
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_grafx_mem_search_reset(_ctx, (int)region, valueSizeBytes) : 0;
        }
    }

    public int MemSearchFilter(StormSearchCmp cmpOp, uint targetValue)
    {
        if (_hardcoreMode) return 0;
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_grafx_mem_search_filter(_ctx, (int)cmpOp, targetValue) : 0;
        }
    }

    public List<(uint Offset, uint Value)> MemSearchGetResults(int maxResults = 64)
    {
        var list = new List<(uint, uint)>();
        if (_hardcoreMode) return list;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return list;
            int cap = Math.Clamp(maxResults, 1, 256);
            uint* addrs = stackalloc uint[cap];
            uint* vals = stackalloc uint[cap];
            int count = NativeCoreBindings.storm_grafx_mem_search_get_results(_ctx, addrs, vals, cap);
            for (int i = 0; i < count; i++) list.Add((addrs[i], vals[i]));
        }
        return list;
    }

    public bool WriteMemoryValue(StormMemoryRegion region, uint offset, uint value, int sizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(GrafxLoc.T("CoreWriteRamHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return false;
            int sz = Math.Clamp(sizeBytes, 1, 4);
            byte* buf = stackalloc byte[4];
            buf[0] = (byte)(value & 0xFF);
            buf[1] = (byte)((value >> 8) & 0xFF);
            buf[2] = (byte)((value >> 16) & 0xFF);
            buf[3] = (byte)((value >> 24) & 0xFF);
            return NativeCoreBindings.storm_grafx_write_memory(_ctx, (int)region, offset, buf, (nuint)sz) == NativeCoreBindings.StormOk;
        }
    }

    // -----------------------------------------------------------------------
    // Live RetroAchievements Runtime & Hardcore Mode Control
    // -----------------------------------------------------------------------
    public void SetHardcoreMode(bool enabled, GrafxAppSettings settings, GrafxCheatService cheatService, RetroAchievementsService raService)
    {
        _raService = raService;
        bool wasHardcore = _hardcoreMode;
        _hardcoreMode = enabled && raService.IsEnabled;
        raService.IsHardcoreMode = enabled;
        settings.RetroAchievementsHardcoreMode = enabled;

        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable)
        {
            return;
        }

        if (_hardcoreMode)
        {
            bool needsReset;
            lock (_coreLock)
            {
                if (_isRunning)
                {
                    NativeCoreBindings.storm_grafx_cheats_clear(_ctx);
                    if (_fastForwardActive && _fastForwardMult < 1.0f)
                    {
                        _fastForwardActive = false;
                        _fastForwardMult = 1.0f;
                        NativeCoreBindings.storm_grafx_set_fast_forward(_ctx, 1.0f);
                    }
                }
                int rc = NativeCoreBindings.storm_grafx_set_hardcore_mode(_ctx, 1);
                needsReset = _isRunning && (rc == 1 || !wasHardcore);
                if (needsReset)
                {
                    FlushSramLocked();
                    NativeCoreBindings.storm_grafx_reset(_ctx);
                    NativeCoreBindings.storm_grafx_ra_reset(_ctx);
                }
            }
            ApplySettings(settings, hardcoreActive: true);
            if (needsReset)
            {
                lock (_raStateLock)
                {
                    _measuredProgress.Clear();
                    _primedAchievements.Clear();
                }
                if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
                {
                    _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
                }
                StatusMessage?.Invoke(GrafxLoc.T("CoreHardcoreActivated"));
            }
        }
        else
        {
            lock (_coreLock)
            {
                NativeCoreBindings.storm_grafx_set_hardcore_mode(_ctx, 0);
                if (_isRunning)
                {
                    cheatService.ApplyToNative(_ctx, cheatsAllowed: true);
                }
            }
            ApplySettings(settings, hardcoreActive: false);
            if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
            {
                _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
            }
            if (wasHardcore && _isRunning)
            {
                StatusMessage?.Invoke(GrafxLoc.T("CoreSwitchedCasual"));
            }
        }
    }

    public Task ActivateRaSessionAsync(RaGameSessionInfo session, string gameHash, CancellationToken ct = default)
    {
        var raService = _raService;
        if (_ctx == nint.Zero || !_isRunning || raService == null || !raService.IsEnabled)
        {
            return Task.CompletedTask;
        }

        bool hardcore = _hardcoreMode;
        lock (_raStateLock)
        {
            _activeRaSession = session;
            _activeGameHash = gameHash;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
            _currentRichPresence = string.Empty;
        }

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return Task.CompletedTask;
            NativeCoreBindings.storm_grafx_ra_clear_all(_ctx);
            NativeCoreBindings.storm_grafx_set_hardcore_mode(_ctx, hardcore ? 1 : 0);

            foreach (var ach in session.Achievements)
            {
                bool isCore = ach.Flags == 3 || ach.Flags == 0;
                if (!isCore && (hardcore || !raService.IsUnofficialEnabled)) continue;

                bool alreadyEarned = hardcore ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                if (alreadyEarned && !raService.IsEncoreMode) continue;
                if (string.IsNullOrWhiteSpace(ach.MemAddr)) continue;

                NativeCoreBindings.storm_grafx_ra_activate_achievement(_ctx, (uint)ach.Id, ach.MemAddr);
            }

            if (hardcore || raService.LeaderboardsEnabled)
            {
                foreach (var lb in session.Leaderboards)
                {
                    if (string.IsNullOrWhiteSpace(lb.Mem)) continue;
                    NativeCoreBindings.storm_grafx_ra_activate_leaderboard(_ctx, (uint)lb.Id, lb.Mem, lb.Format);
                }
            }

            if ((hardcore || raService.IsRichPresenceEnabled) && !string.IsNullOrWhiteSpace(session.RichPresencePatch))
            {
                NativeCoreBindings.storm_grafx_ra_activate_rich_presence(_ctx, session.RichPresencePatch);
            }
        }

        return raService.StartSessionAsync(session.GameId, gameHash, hardcore, ct).ContinueWith(_ =>
        {
            RaSessionActivated?.Invoke(session, hardcore);
            StartRaPingTimer();
        }, TaskScheduler.Default);
    }

    public void PollRaEvents()
    {
        if (_ctx == nint.Zero || !_isRunning || _isPaused || _raService == null || !_raService.IsEnabled) return;

        List<StormGrafxRaEvent>? events = null;
        string? rpSnapshot = null;

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return;
            for (int i = 0; i < 32; i++)
            {
                if (!NativeCoreBindings.PollRaEvent(_ctx, out var ev)) break;
                events ??= [];
                events.Add(ev);
            }

            if ((_frameCounter % 120) == 0)
            {
                string rp = NativeCoreBindings.GetRichPresence(_ctx);
                if (!string.Equals(rp, _currentRichPresence, StringComparison.Ordinal))
                {
                    _currentRichPresence = rp;
                    rpSnapshot = rp;
                }
            }
        }

        if (rpSnapshot != null)
        {
            RaRichPresenceUpdated?.Invoke(rpSnapshot);
        }

        if (events == null) return;

        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }

        foreach (var ev in events)
        {
            var type = (StormRaEventType)ev.type;
            string fmt = ev.GetFormatted();
            switch (type)
            {
                case StormRaEventType.AchTriggered:
                {
                    var ach = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)
                        ?? new RaAchievementInfo((int)ev.id, GrafxLoc.Format("CoreAchFallbackFmt", ev.id), string.Empty, 0, string.Empty, string.Empty, false, false);
                    bool hc = _hardcoreMode;
                    if (hc && ach.Flags != 3 && ach.Flags != 0) break;
                    bool alreadyEarned = hc ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                    lock (_raStateLock)
                    {
                        _primedAchievements.Remove(ev.id);
                    }
                    RaChallengePrimedChanged?.Invoke(ev.id, ach.Title, false);
                    RaAchievementUnlocked?.Invoke(ach, hc);
                    if (!alreadyEarned)
                    {
                        _ = Task.Run(() => _raService.AwardAchievementAsync((int)ev.id, hc, gameHash));
                    }
                    break;
                }
                case StormRaEventType.AchPrimed:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? GrafxLoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Add(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, true);
                    break;
                }
                case StormRaEventType.AchUnprimed:
                case StormRaEventType.AchReset:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? GrafxLoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Remove(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, false);
                    break;
                }
                case StormRaEventType.AchMeasured:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? GrafxLoc.Format("CoreAchFallbackFmt", ev.id);
                    lock (_raStateLock)
                    {
                        _measuredProgress[ev.id] = (ev.value, ev.target, fmt);
                    }
                    RaMeasuredProgressUpdated?.Invoke(ev.id, title, ev.value, ev.target, fmt);
                    break;
                }
                case StormRaEventType.LboardStarted:
                case StormRaEventType.LboardUpdated:
                case StormRaEventType.LboardCanceled:
                case StormRaEventType.LboardTriggered:
                {
                    string title = session?.Leaderboards.FirstOrDefault(l => l.Id == (int)ev.id)?.Title ?? GrafxLoc.Format("CoreLbFallbackFmt", ev.id);
                    RaLeaderboardUpdated?.Invoke(ev.id, title, ev.value, fmt, type);
                    if (type == StormRaEventType.LboardTriggered && _hardcoreMode)
                    {
                        int score = ev.value;
                        uint lbId = ev.id;
                        _ = Task.Run(() => _raService.SubmitLeaderboardAsync((int)lbId, score, gameHash, true));
                    }
                    break;
                }
            }
        }
    }

    private void StartRaPingTimer()
    {
        StopRaPingTimer();
        _raPingTimer = new Timer(_ => _ = SendRaPingTickAsync(), null, TimeSpan.FromSeconds(5), TimeSpan.FromMinutes(2));
    }

    private void StopRaPingTimer()
    {
        _raPingTimer?.Dispose();
        _raPingTimer = null;
    }

    private Task SendRaPingTickAsync()
    {
        var raService = _raService;
        if (!_isRunning || raService == null || !raService.IsLoggedIn) return Task.CompletedTask;
        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }
        if (session == null || session.GameId <= 0) return Task.CompletedTask;

        string rp = string.Empty;
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                rp = NativeCoreBindings.GetRichPresence(_ctx);
                _currentRichPresence = rp;
            }
        }
        if (!string.IsNullOrEmpty(rp)) RaRichPresenceUpdated?.Invoke(rp);
        return raService.SendPingAsync(session.GameId, gameHash, rp, _hardcoreMode);
    }

    private void RefreshVideoInfoLocked()
    {
        if (_ctx == nint.Zero) return;
        int w = 0, h = 0;
        float fps = 0f;
        if (NativeCoreBindings.storm_grafx_get_video_info(_ctx, &w, &h, &fps) == NativeCoreBindings.StormOk && w > 0 && h > 0)
        {
            int upW = w, upH = h;
            NativeCoreBindings.storm_grafx_get_upscaled_size(_ctx, &upW, &upH);
            if (upW > 0 && upH > 0) { w = upW; h = upH; }
            lock (_frameLock)
            {
                _frameWidth = w;
                _frameHeight = h;
                _targetFps = fps > 10f ? fps : (float)NominalNecFps;
                _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / Math.Max(30.0, _targetFps));
                int bytes = w * h * 4;
                if (_frameBgra.Length != bytes)
                {
                    _frameBgra = new byte[bytes];
                    _prevFrameBgra = new byte[bytes];
                    _frameSeq = 0;
                }
                else if (_prevFrameBgra.Length != bytes)
                {
                    _prevFrameBgra = new byte[bytes];
                }
            }
        }
    }

    private void CopyFrameLocked()
    {
        if (_ctx == nint.Zero) return;
        int upW = 0, upH = 0;
        NativeCoreBindings.storm_grafx_get_upscaled_size(_ctx, &upW, &upH);
        lock (_frameLock)
        {
            int w = upW > 0 ? upW : _frameWidth;
            int h = upH > 0 ? upH : _frameHeight;
            if (w <= 0 || h <= 0) return;
            _frameWidth = w;
            _frameHeight = h;
            int need = w * h * 4;
            if (_frameBgra.Length == need)
            {
                if (_prevFrameBgra.Length != need)
                {
                    _prevFrameBgra = new byte[need];
                }
                if (_frameSeq > 0)
                {
                    (_prevFrameBgra, _frameBgra) = (_frameBgra, _prevFrameBgra);
                }
            }
            else
            {
                _frameBgra = new byte[need];
                _prevFrameBgra = new byte[need];
                _frameSeq = 0;
            }
            fixed (byte* dst = _frameBgra)
            {
                int outW = w, outH = h;
                NativeCoreBindings.storm_grafx_copy_upscaled_frame(_ctx, (uint*)dst, w, (int)StormPixelFormat.Bgra8888, &outW, &outH);
            }
            if (_frameSeq == 0)
            {
                Buffer.BlockCopy(_frameBgra, 0, _prevFrameBgra, 0, need);
            }
            _frameSeq++;
            _lastFrameTicks = Stopwatch.GetTimestamp();
        }
    }

    private void FlushSramLocked()
    {
        if (_ctx == nint.Zero || string.IsNullOrWhiteSpace(_activeSramPath)) return;
        if (NativeCoreBindings.storm_grafx_is_sram_dirty(_ctx) != 0 || !_sramLoaded)
        {
            Directory.CreateDirectory(StormGrafxPaths.SavesDirectory);
            if (NativeCoreBindings.storm_grafx_save_sram_file(_ctx, _activeSramPath) == NativeCoreBindings.StormOk)
            {
                _sramLoaded = true;
            }
        }
    }

    private void TryAutoApplyAdjacentPatchLocked(string romPath)
    {
        string dir = Path.GetDirectoryName(romPath) ?? string.Empty;
        string stem = Path.GetFileNameWithoutExtension(romPath);
        string[] exts = [".bps", ".ups", ".ips"];
        foreach (string ext in exts)
        {
            string candidate = Path.Combine(dir, stem + ext);
            if (File.Exists(candidate))
            {
                NativeCoreBindings.storm_grafx_apply_patch_file(_ctx, candidate);
                return;
            }
        }
    }

    public void Dispose()
    {
        Stop();
        _audioOut.Dispose();
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_grafx_destroy(_ctx);
                _ctx = nint.Zero;
            }
        }
    }
}
