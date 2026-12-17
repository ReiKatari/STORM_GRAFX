// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Media;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Engine;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Subsystems;

namespace StormGrafx.UI.Common;

public enum NavSectionKind
{
    Library = 0,
    Favorites = 1,
    Recent = 2,
    SkinsAndOverlays = 3,
    Achievements = 4,
    Settings = 5,
    Catalog = 6,
    Netplay = 7,
    PlayerStats = 8,
}

public enum GrafxViewMode
{
    BentoCards = 0,
    CollectorTable = 1,
}

public sealed class StormGrafxUiState
{
    private static readonly Lazy<StormGrafxUiState> s_instance = new(() => new StormGrafxUiState());
    public static StormGrafxUiState Instance => s_instance.Value;

    public GrafxAppSettings Settings { get; }
    public GrafxRomLibrary Library { get; }
    public GrafxEmulatorSession Emulator { get; }
    public GrafxCheatService Cheats { get; }
    public RetroAchievementsService RetroAchievements { get; }
    public SgwCatalogService CatalogService { get; }

    public IReadOnlyList<SgwCatalogGame> CatalogGames { get; private set; } = [];
    public IReadOnlyDictionary<string, SgwGameUpdateInfo> AvailableRomUpdates { get; private set; } =
        new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);

    public NavSectionKind ActiveNavSection { get; private set; } = NavSectionKind.Library;
    public GrafxPlatformFilter ActiveFilter { get; private set; } = GrafxPlatformFilter.All;
    public string? ActiveModFilter { get; private set; }
    public GrafxSortMode ActiveSort { get; private set; } = GrafxSortMode.Title;
    public GrafxViewMode ActiveViewMode { get; private set; } = GrafxViewMode.BentoCards;
    public string SearchQuery { get; private set; } = string.Empty;

    private readonly object _metricsLock = new();
    private GrafxFrameMetrics _lastMetrics;

    public GrafxRomRecord? SelectedRom { get; private set; }
    public bool IsEmulationActive { get; private set; }
    public bool IsPaused { get; private set; }
    public bool IsHiddenToTray { get; private set; }
    public bool IsFullscreen { get; private set; }
    public GrafxFrameMetrics LastMetrics
    {
        get { lock (_metricsLock) return _lastMetrics; }
        set { lock (_metricsLock) _lastMetrics = value; }
    }

    public event Action? StateChanged;
    public event Action<GrafxRomRecord?>? RomSelected;
    public event Action<GrafxRomRecord>? EmulationStarted;
    public event Action? EmulationStopped;
    public event Action<NavSectionKind>? NavSectionChanged;
    public event Action? FilterChanged;
    public event Action? SkinOrOverlayChanged;
    public event Action? UiScaleChanged;
    public event Action? FullscreenToggled;
    public event Action<bool>? FullscreenChanged;
    public event Action<bool>? UpdateCheckRequested;
    public event Action<GrafxRomRecord, int>? RomModalRequested;
    public event Action<GrafxRomRecord>? CoverViewerRequested;
    public event Action<bool>? HiddenToTrayChanged;
    public event Action? SettingsSaved;
    public event Action<string>? StatusNotification;
    public event Action<StormPlatform, SystemBiosReport>? BiosMissingRequested;
    public event Action? RomUpdatesChanged;
    public event Action<int>? SettingsTabRequested;
    public event Action<int?>? OpenSettingsWindowRequested;
    public event Action? CatalogUpdatesRequested;
    public event Action<GrafxRomRecord>? DeleteRomRequested;
    public event Action<GrafxRomRecord>? CloudStreamLaunchRequested;

    private StormGrafxUiState()
    {
        Settings = GrafxSettingsStore.Load();
        Library = new GrafxRomLibrary();
        Emulator = new GrafxEmulatorSession();
        Cheats = new GrafxCheatService();
        RetroAchievements = new RetroAchievementsService();
        CatalogService = new SgwCatalogService();

        Library.SyncFavoritesAndRecents(Settings);
        SyncServicesFromSettings();

        Library.LibraryChanged += () =>
        {
            Library.SyncFavoritesAndRecents(Settings);
            if (Settings.ShowLibretroCovers)
            {
                _ = Library.PreloadAllMissingCoversAsync();
            }
            void NotifyOnUi()
            {
                if (SelectedRom == null && Library.AllRoms.Count > 0)
                {
                    SelectRom(Library.AllRoms[0]);
                }
                RecomputeLibraryUpdates();
                StateChanged?.Invoke();
            }
            if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
            {
                NotifyOnUi();
            }
            else
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(NotifyOnUi);
            }
        };

        Emulator.FrameCompleted += metrics => LastMetrics = metrics;
        Emulator.StatusMessage += msg => NotifyStatus(msg);
        Emulator.BiosMissing += (plat, report) => BiosMissingRequested?.Invoke(plat, report);
    }

    public void SyncServicesFromSettings()
    {
        RetroAchievements.Username = Settings.RetroAchievementsUsername;
        RetroAchievements.Token = Settings.RetroAchievementsToken;
        RetroAchievements.IsHardcoreMode = Settings.RetroAchievementsHardcoreMode;
        RetroAchievements.IsRichPresenceEnabled = Settings.RetroAchievementsRichPresence;
        RetroAchievements.Points = Settings.RetroAchievementsPoints;
        RetroAchievements.SoftcorePoints = Settings.RetroAchievementsSoftcorePoints;
        RetroAchievements.Rank = Settings.RetroAchievementsRank;
        RetroAchievements.IsEnabled = Settings.RetroAchievementsEnabled;
        RetroAchievements.IsEncoreMode = Settings.RetroAchievementsEncoreMode;
        RetroAchievements.IsUnofficialEnabled = Settings.RetroAchievementsUnofficial;
        RetroAchievements.NotificationsEnabled = Settings.RetroAchievementsNotifications;
        RetroAchievements.LeaderboardsEnabled = Settings.RetroAchievementsLeaderboards;
        RetroAchievements.ShowLeaderboardPopups = Settings.RetroAchievementsShowLeaderboardPopups;
    }

    public void SetHardcoreModeFromUi(bool enabled)
    {
        Settings.RetroAchievementsHardcoreMode = enabled;
        if (enabled)
        {
            Settings.RetroAchievementsRichPresence = true;
            Settings.RetroAchievementsLeaderboards = true;
            Settings.RetroAchievementsUnofficial = false;
        }
        SyncServicesFromSettings();
        GrafxSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.SetHardcoreMode(enabled, Settings, Cheats, RetroAchievements);
        }
        SettingsSaved?.Invoke();
        StateChanged?.Invoke();
    }

    public void SaveSettings(bool notify = false)
    {
        GrafxSettingsStore.Save(Settings);
        SyncServicesFromSettings();
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SettingsSaved?.Invoke();
        SkinOrOverlayChanged?.Invoke();
        if (notify) NotifyStatus(GrafxLoc.T("UiConfigSaved"));
    }

    public void NotifyStatus(string message) => StatusNotification?.Invoke(message ?? string.Empty);

    public void SelectRom(GrafxRomRecord? rom)
    {
        SelectedRom = rom;
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            RomSelected?.Invoke(rom);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => RomSelected?.Invoke(rom));
        }
        if (rom != null && string.IsNullOrWhiteSpace(rom.CoverLocalPath))
        {
            if (rom.IsCloudSgw && !string.IsNullOrWhiteSpace(rom.SgwCoverUrl))
            {
                _ = Task.Run(async () =>
                {
                    string? path = await CatalogService.GetOrDownloadCoverPathAsync(SgwDirectPlayService.ToCatalogGame(rom)).ConfigureAwait(false);
                    if (!string.IsNullOrWhiteSpace(path))
                    {
                        rom.CoverLocalPath = path;
                        Library.NotifyCoverArtUpdated(rom);
                    }
                });
            }
            else if (Settings.ShowLibretroCovers)
            {
                _ = Library.EnsureCoverArtAsync(rom);
            }
        }
    }

    public void RequestSettingsTab(int tabIndex)
    {
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            SettingsTabRequested?.Invoke(tabIndex);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => SettingsTabRequested?.Invoke(tabIndex));
        }
    }

    public void RequestOpenSettingsWindow(int? tabIndex = null)
    {
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            OpenSettingsWindowRequested?.Invoke(tabIndex);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => OpenSettingsWindowRequested?.Invoke(tabIndex));
        }
    }

    public void SetNavSection(NavSectionKind section)
    {
        ActiveNavSection = section;
        if (section == NavSectionKind.Favorites)
        {
            ActiveFilter = GrafxPlatformFilter.Favorites;
            FilterChanged?.Invoke();
        }
        else if (section == NavSectionKind.Library && ActiveFilter == GrafxPlatformFilter.Favorites)
        {
            ActiveFilter = GrafxPlatformFilter.All;
            FilterChanged?.Invoke();
        }
        NavSectionChanged?.Invoke(section);
        StateChanged?.Invoke();
    }

    public void SetFilter(GrafxPlatformFilter filter)
    {
        ActiveFilter = filter;
        if (filter == GrafxPlatformFilter.All)
        {
            ActiveModFilter = null;
        }
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetModFilter(string? modFilter)
    {
        ActiveModFilter = string.Equals(ActiveModFilter, modFilter, StringComparison.OrdinalIgnoreCase)
            ? null
            : (string.IsNullOrWhiteSpace(modFilter) ? null : modFilter);
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetSort(GrafxSortMode sort)
    {
        ActiveSort = sort;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetViewMode(GrafxViewMode mode)
    {
        ActiveViewMode = mode;
        StateChanged?.Invoke();
    }

    public void SetSearchQuery(string query)
    {
        SearchQuery = query ?? string.Empty;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void ToggleFavorite(GrafxRomRecord rom)
    {
        Library.ToggleFavorite(rom, Settings);
        GrafxSettingsStore.Save(Settings);
        StateChanged?.Invoke();
    }

    public bool StartEmulation(GrafxRomRecord? rom = null)
    {
        var target = rom ?? SelectedRom;
        if (target == null)
        {
            NotifyStatus(GrafxLoc.T("UiSelectOrDropRom"));
            return false;
        }

        SelectRom(target);
        if (target.IsCloudSgw)
        {
            if (string.IsNullOrWhiteSpace(target.StreamedLocalPath) || !File.Exists(target.StreamedLocalPath))
            {
                string? cached = SgwDirectPlayService.FindCachedStreamedPath(target);
                if (!string.IsNullOrWhiteSpace(cached) && File.Exists(cached))
                {
                    target.StreamedLocalPath = cached;
                }
                else
                {
                    CloudStreamLaunchRequested?.Invoke(target);
                    return true;
                }
            }
        }
        else if (string.IsNullOrWhiteSpace(target.FilePath) || !File.Exists(target.FilePath))
        {
            NotifyStatus(GrafxLoc.Format("UiLaunchFailedFmt", target.FileName));
            return false;
        }
        bool ok = Emulator.LoadAndStartRom(target, Settings, Cheats, RetroAchievements);
        if (!ok)
        {
            string err = !string.IsNullOrWhiteSpace(Emulator.LastErrorMessage)
                ? Emulator.LastErrorMessage
                : GrafxLoc.Format("UiLaunchFailedFmt", target.FileName);
            NotifyStatus(err);
            return false;
        }

        Library.RecordPlay(target, Settings);
        string raHash = !string.IsNullOrWhiteSpace(Emulator.LoadedRaHash)
            ? Emulator.LoadedRaHash
            : target.RaHash;
        if (string.IsNullOrWhiteSpace(raHash))
        {
            string hashPath = target.IsCloudSgw && !string.IsNullOrWhiteSpace(target.StreamedLocalPath)
                ? target.StreamedLocalPath
                : target.FilePath;
            if (!string.IsNullOrWhiteSpace(hashPath) && File.Exists(hashPath))
            {
                raHash = RetroAchievements.ComputeRomHash(hashPath, target.Platform);
            }
        }
        if (!string.IsNullOrWhiteSpace(raHash))
        {
            target.RaHash = raHash;
        }
        if (RetroAchievements.IsEnabled && RetroAchievements.IsLoggedIn && !string.IsNullOrWhiteSpace(raHash))
        {
            _ = Task.Run(async () =>
            {
                var session = await RetroAchievements.FetchGameSessionAsync(raHash).ConfigureAwait(false);
                if (session != null && IsEmulationActive)
                {
                    await Emulator.ActivateRaSessionAsync(session, raHash).ConfigureAwait(false);
                    NotifyStatus(GrafxLoc.Format("UiRaSummaryFmt", session.GameTitle, session.UnlockedCount, session.TotalCount, session.EarnedPoints));
                }
            });
        }

        GrafxSettingsStore.Save(Settings);
        IsEmulationActive = true;
        IsPaused = false;
        EmulationStarted?.Invoke(target);
        StateChanged?.Invoke();
        return true;
    }

    public void StartRomFromPath(string romPath)
    {
        var rec = Library.ImportSingleFile(romPath);
        if (rec != null)
        {
            StartEmulation(rec);
        }
        else
        {
            NotifyStatus(GrafxLoc.Format("UiUnsupportedFileFmt", Path.GetFileName(romPath)));
        }
    }

    public void StopEmulation()
    {
        Emulator.Stop();
        IsEmulationActive = false;
        IsPaused = false;
        EmulationStopped?.Invoke();
        StateChanged?.Invoke();
    }

    public void TogglePause()
    {
        if (!IsEmulationActive) return;
        IsPaused = !IsPaused;
        Emulator.SetPaused(IsPaused);
        StateChanged?.Invoke();
    }

    public void SetPaused(bool paused)
    {
        if (!IsEmulationActive) return;
        IsPaused = paused;
        Emulator.SetPaused(paused);
        StateChanged?.Invoke();
    }

    public void SetHiddenToTray(bool hidden)
    {
        if (IsHiddenToTray == hidden) return;
        IsHiddenToTray = hidden;
        if (IsEmulationActive)
        {
            Emulator.SetPaused(hidden || IsPaused);
        }
        HiddenToTrayChanged?.Invoke(hidden);
        StateChanged?.Invoke();
    }

    public void ApplyLiveCheats()
    {
        if (!IsEmulationActive || Emulator.NativeContext == nint.Zero) return;
        bool allowed = !Emulator.IsHardcoreMode && RetroAchievements.IsFeatureAllowedInCurrentMode("cheats");
        Cheats.ApplyToNative(Emulator.NativeContext, allowed);
    }

    public void NotifySkinOrOverlayChanged()
    {
        GrafxSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SkinOrOverlayChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void NotifyUiScaleChanged() => UiScaleChanged?.Invoke();
    public void RequestToggleFullscreen() => FullscreenToggled?.Invoke();

    public void SetFullscreen(bool active)
    {
        IsFullscreen = active;
        FullscreenChanged?.Invoke(active);
    }

    public void RequestUpdateCheck(bool manual = true) => UpdateCheckRequested?.Invoke(manual);
    public void RequestCatalogUpdates()
    {
        SetNavSection(NavSectionKind.Catalog);
        CatalogUpdatesRequested?.Invoke();
    }
    public void RequestRomModal(GrafxRomRecord rom, int tabIndex = 0) => RomModalRequested?.Invoke(rom, tabIndex);
    public void RequestCoverViewer(GrafxRomRecord rom) => CoverViewerRequested?.Invoke(rom);

    public void RequestDeleteRom(GrafxRomRecord rom)
    {
        if (rom.IsCloudSgw) return;
        DeleteRomRequested?.Invoke(rom);
    }

    public (bool Success, string? ErrorMessage) DeleteRomFromDisk(GrafxRomRecord rom)
    {
        if (rom.IsCloudSgw) return (false, GrafxLoc.T("SgwCloudReadOnlyNote"));
        if (IsEmulationActive && string.Equals(Emulator.ActiveRomKey, rom.FileName, StringComparison.OrdinalIgnoreCase))
        {
            StopEmulation();
        }
        var res = Library.DeleteRomFromDisk(rom, Settings);
        if (res.Success)
        {
            if (SelectedRom != null && string.Equals(SelectedRom.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase))
            {
                SelectRom(GetEffectiveLibraryRoms().FirstOrDefault());
            }
            RecomputeLibraryUpdates();
            StateChanged?.Invoke();
        }
        return res;
    }

    public void SetSgwDirectPlayEnabled(bool enabled)
    {
        if (Settings.SgwDirectPlayEnabled == enabled) return;
        Settings.SgwDirectPlayEnabled = enabled;
        SaveSettings();
        if (enabled && CatalogGames.Count == 0)
        {
            _ = RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public SgwGameUpdateInfo? GetUpdateForRom(GrafxRomRecord? rom)
    {
        if (rom == null || rom.IsCloudSgw || string.IsNullOrWhiteSpace(rom.FilePath)) return null;
        return AvailableRomUpdates.TryGetValue(rom.FilePath, out var info) ? info : null;
    }

    public void RecomputeLibraryUpdates()
    {
        if (CatalogGames.Count == 0)
        {
            AvailableRomUpdates = new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            RomUpdatesChanged?.Invoke();
            return;
        }
        AvailableRomUpdates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames);
        RomUpdatesChanged?.Invoke();
    }

    public async Task RefreshCatalogAndUpdatesAsync(bool forceRefresh = false, CancellationToken ct = default)
    {
        var games = await CatalogService.GetCatalogAsync(forceRefresh, ct).ConfigureAwait(false);
        CatalogGames = games;
        var updates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, games);
        AvailableRomUpdates = updates;
        await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
        {
            RomUpdatesChanged?.Invoke();
            StateChanged?.Invoke();
        });
    }

    public async Task<SgwDownloadResult> DownloadCatalogGameAsync(
        SgwCatalogGame game,
        GrafxRomRecord? replacingRom = null,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
    {
        if (replacingRom != null && IsEmulationActive &&
            string.Equals(Emulator.ActiveRomKey, replacingRom.FileName, StringComparison.OrdinalIgnoreCase))
        {
            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(StopEmulation);
        }

        bool wasSelected = replacingRom != null && SelectedRom != null &&
                           string.Equals(SelectedRom.FilePath, replacingRom.FilePath, StringComparison.OrdinalIgnoreCase);

        var res = await CatalogService.DownloadOrUpdateRomAsync(game, Settings, Library, replacingRom, progress, ct).ConfigureAwait(false);
        if (res.Success)
        {
            var refreshedUpdates = CatalogGames.Count > 0
                ? CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames)
                : new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            AvailableRomUpdates = refreshedUpdates;

            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (wasSelected && res.NewRecord != null)
                {
                    SelectRom(res.NewRecord);
                }
                RomUpdatesChanged?.Invoke();
                StateChanged?.Invoke();
                NotifyStatus(string.Format(System.Globalization.CultureInfo.InvariantCulture,
                    StormGrafx.Core.Localization.GrafxLoc.T("CatalogDoneMsgFmt"),
                    res.NewRecord?.GetDisplayTitle() ?? game.Title));
            });
        }
        return res;
    }

    public IReadOnlyList<GrafxRomRecord> GetEffectiveLibraryRoms()
    {
        var localRoms = Library.AllRoms;
        if (!Settings.SgwDirectPlayEnabled || CatalogGames.Count == 0)
        {
            return localRoms;
        }
        return SgwDirectPlayService.MergeCloudCatalogIntoLibrary(localRoms, CatalogGames, CatalogService, Settings);
    }

    public (int TotalModCount, List<(string Tag, int Count)> Options) GetAvailableModOptions()
        => RomModTagExtractor.CollectAvailableModOptions(GetEffectiveLibraryRoms());

    public IReadOnlyList<GrafxRomRecord> GetFilteredRoms()
    {
        var list = GrafxRomLibrary.FilterAndSort(GetEffectiveLibraryRoms(), SearchQuery, ActiveFilter, ActiveSort);
        if (!string.IsNullOrWhiteSpace(ActiveModFilter))
        {
            list = list.Where(r => RomModTagExtractor.MatchesFilter(r.FileName, r.Title, ActiveModFilter)).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Favorites)
        {
            return list.Where(r => r.IsFavorite).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Recent)
        {
            return list.Where(r => r.PlayCount > 0).OrderByDescending(r => r.LastPlayedUtc).ToList();
        }
        return list;
    }

    public static Color GetPlatformBadgeColor(StormPlatform platform) => platform switch
    {
        StormPlatform.Tg16 => Color.Parse("#FF5500"),
        StormPlatform.PcEngine => Color.Parse("#F97316"),
        StormPlatform.TgCd => Color.Parse("#0EA5E9"),
        StormPlatform.PcEngineCd => Color.Parse("#0284C7"),
        StormPlatform.Sgx => Color.Parse("#7C3AED"),
        StormPlatform.TurboExpress => Color.Parse("#F59E0B"),
        StormPlatform.Pcfx => Color.Parse("#4F46E5"),
        StormPlatform.Pc6001 => Color.Parse("#10B981"),
        StormPlatform.Pc6601 => Color.Parse("#14B8A6"),
        StormPlatform.Pc8001 => Color.Parse("#EC4899"),
        StormPlatform.Pc8801 => Color.Parse("#E11D48"),
        StormPlatform.Pc9801 => Color.Parse("#D97706"),
        StormPlatform.Pc9821 => Color.Parse("#3B82F6"),
        _ => Color.Parse("#64748B"),
    };
}
