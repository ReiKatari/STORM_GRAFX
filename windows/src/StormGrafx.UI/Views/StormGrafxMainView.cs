// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Services;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.UI.Common;
using StormGrafx.UI.Views.Bento;
using StormGrafx.UI.Views.Emulation;
using StormGrafx.UI.Views.Inspector;
using StormGrafx.UI.Views.Modals;
using StormGrafx.UI.Views.Navigation;
using StormGrafx.UI.Views.Sections;
using StormGrafx.UI.Views.Settings;
using StormGrafx.UI.Views.Skins;
using StormGrafx.UI.Views.StatusBar;
using StormGrafx.UI.Views.TitleBar;
using StormGrafx.UI.Windows;

namespace StormGrafx.UI.Views;

public class StormGrafxMainView : Grid
{
    private readonly Window? _hostWindow;
    private readonly CustomTitleBar? _titleBar;
    private readonly Grid _bodyHeaderGrid;
    private readonly Grid _centerGrid;
    private readonly NavRailView _navRail;
    private readonly NavDockView _navDock;
    private readonly BentoWorkspaceView _bentoWorkspace;
    private readonly CatalogView _catalogView;
    private readonly GrafxSkinAndOverlayViews _skinsView;
    private readonly AchievementsView _achievementsView;
    private readonly NetplayView _netplayView;
    private readonly PlayerStatsView _playerStatsView;
    private readonly SettingsView _settingsView;
    private readonly RomInspectorPane _inspectorPane;
    private readonly SingleScreenSessionView _emulationView;
    private readonly StormStatusBar _statusBar;
    private readonly DropImportOverlay _dropOverlay;
    private readonly AuroraModalHost _modalHost;
    private SettingsWindow? _settingsWindow;

    private AuroraSearchBox? _searchBox;
    private Button? _fileMenuBtn;
    private Button? _emuMenuBtn;
    private Button? _skinsMenuBtn;
    private Button? _configMenuBtn;
    private Button? _helpMenuBtn;
    private TextBlock? _stormTitleText;
    private TextBlock? _grafxTitleText;
    private TextBlock? _subTitleText;

    public StormGrafxMainView(Window? hostWindow = null, bool includeTitleBar = true)
    {
        _hostWindow = hostWindow;
        ClipToBounds = true;
        Focusable = true;

        int rowOffset = includeTitleBar ? 1 : 0;
        int totalRows = includeTitleBar ? 4 : 3;
        RowDefinitions = includeTitleBar
            ? new RowDefinitions("Auto,Auto,*,Auto")
            : new RowDefinitions("Auto,*,Auto");

        var tvBgLayer = new StormTvCalibrationControl { IsVisible = false };
        tvBgLayer.ApplyState(StormGrafxUiState.Instance.Settings.TvCalibrationMode, StormGrafxUiState.Instance.Settings.TvCalibrationAsBackground, StormThemeBrushes.IsDark);
        Children.Add(tvBgLayer);
        Grid.SetRowSpan(tvBgLayer, totalRows);
        void RefreshTvBg() => Dispatcher.UIThread.Post(() => tvBgLayer.ApplyState(StormGrafxUiState.Instance.Settings.TvCalibrationMode, StormGrafxUiState.Instance.Settings.TvCalibrationAsBackground, StormThemeBrushes.IsDark));
        StormGrafxUiState.Instance.SettingsSaved += RefreshTvBg;
        StormThemeBrushes.BindTheme(this, RefreshTvBg);

        if (includeTitleBar)
        {
            _titleBar = new CustomTitleBar(_hostWindow);
            Children.Add(_titleBar);
            Grid.SetRow(_titleBar, 0);
        }

        _bodyHeaderGrid = BuildTopCommandAndHeader();
        Children.Add(_bodyHeaderGrid);
        Grid.SetRow(_bodyHeaderGrid, rowOffset);

        var workspaceGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto") };

        _navRail = new NavRailView();
        workspaceGrid.Children.Add(_navRail);

        _centerGrid = new Grid();
        _bentoWorkspace = new BentoWorkspaceView();
        _catalogView = new CatalogView { IsVisible = false };
        _catalogView.BackRequested += () => StormGrafxUiState.Instance.SetNavSection(NavSectionKind.Library);
        _skinsView = new GrafxSkinAndOverlayViews { IsVisible = false };
        _achievementsView = new AchievementsView { IsVisible = false };
        _netplayView = new NetplayView { IsVisible = false };
        _playerStatsView = new PlayerStatsView { IsVisible = false };
        _settingsView = new SettingsView { IsVisible = false };
        _emulationView = new SingleScreenSessionView { IsVisible = false };

        _centerGrid.Children.Add(_bentoWorkspace);
        _centerGrid.Children.Add(_catalogView);
        _centerGrid.Children.Add(_skinsView);
        _centerGrid.Children.Add(_achievementsView);
        _centerGrid.Children.Add(_netplayView);
        _centerGrid.Children.Add(_playerStatsView);
        _centerGrid.Children.Add(_settingsView);
        _centerGrid.Children.Add(_emulationView);
        workspaceGrid.Children.Add(_centerGrid);
        Grid.SetColumn(_centerGrid, 1);

        _inspectorPane = new RomInspectorPane((rom, tab) => ShowRomModal(rom, tab));
        workspaceGrid.Children.Add(_inspectorPane);
        Grid.SetColumn(_inspectorPane, 2);

        Children.Add(workspaceGrid);
        Grid.SetRow(workspaceGrid, rowOffset + 1);

        _navDock = new NavDockView { IsVisible = false };
        Children.Add(_navDock);
        Grid.SetRow(_navDock, rowOffset + 1);

        _statusBar = new StormStatusBar();
        Children.Add(_statusBar);
        Grid.SetRow(_statusBar, rowOffset + 2);

        _dropOverlay = new DropImportOverlay { IsVisible = false };
        Children.Add(_dropOverlay);
        Grid.SetRowSpan(_dropOverlay, totalRows);

        _modalHost = new AuroraModalHost();
        Children.Add(_modalHost);
        Grid.SetRowSpan(_modalHost, totalRows);

        DragDrop.SetAllowDrop(this, true);
        AddHandler(DragDrop.DragEnterEvent, (_, _) => _dropOverlay.IsVisible = true);
        AddHandler(DragDrop.DragLeaveEvent, (_, _) => _dropOverlay.IsVisible = false);
        AddHandler(DragDrop.DropEvent, OnDrop);

        KeyDown += OnRootKeyDown;
        StormGrafxUiState.Instance.NavSectionChanged += OnNavSectionChanged;
        StormGrafxUiState.Instance.OpenSettingsWindowRequested += OpenSettingsWindow;
        StormGrafxUiState.Instance.SettingsTabRequested += tabIdx => OpenSettingsWindow(tabIdx);
        StormGrafxUiState.Instance.CatalogUpdatesRequested += () => _catalogView.OpenUpdatesTab();
        StormGrafxUiState.Instance.EmulationStarted += _ => SwitchToEmulation(true);
        StormGrafxUiState.Instance.EmulationStopped += () => SwitchToEmulation(false);
        StormGrafxUiState.Instance.Emulator.BiosMissing += (plat, report) => Dispatcher.UIThread.Post(() =>
        {
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.Format("BiosMissingRequiredFmt", report.PlatformName));
            StormGrafxUiState.Instance.RequestOpenSettingsWindow(4);
        });
        StormGrafxUiState.Instance.FullscreenChanged += OnFullscreenChanged;
        StormGrafxUiState.Instance.UpdateCheckRequested += manual => _ = CheckAndShowUpdateModalAsync(manual);
        StormGrafxUiState.Instance.RomModalRequested += ShowRomModal;
        StormGrafxUiState.Instance.CoverViewerRequested += ShowCoverViewer;
        StormGrafxUiState.Instance.DeleteRomRequested += rom => Dispatcher.UIThread.Post(() => ShowDeleteConfirmModal(rom));
        StormGrafxUiState.Instance.CloudStreamLaunchRequested += rom => Dispatcher.UIThread.Post(() => _ = ShowCloudStreamLaunchModalAsync(rom));
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyHeaderTextsAndTheme);
        StormThemeBrushes.BindTheme(this, ApplyHeaderTextsAndTheme);

        _ = ScanLibraryAndCheckGameUpdatesAsync();

        if (StormGrafxUiState.Instance.Settings.AutoCheckUpdates)
        {
            DispatcherTimer.RunOnce(() => _ = CheckAndShowUpdateModalAsync(manual: false), TimeSpan.FromMilliseconds(1400));
        }
    }

    private async Task ScanLibraryAndCheckGameUpdatesAsync()
    {
        try
        {
            await StormGrafxUiState.Instance.Library.ScanDirectoriesAsync(StormGrafxUiState.Instance.Settings.RomDirectories);
            if (StormGrafxUiState.Instance.Settings.AutoCheckGameUpdates || StormGrafxUiState.Instance.Settings.SgwDirectPlayEnabled)
            {
                await StormGrafxUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
            }
        }
        catch
        {
        }
    }

    private Grid BuildTopCommandAndHeader()
    {
        var root = new Grid
        {
            RowDefinitions = new RowDefinitions("Auto,Auto"),
            Margin = new Thickness(0, 0, 0, 4)
        };

        var menuStrip = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4, Margin = new Thickness(14, 2, 14, 2) };
        _fileMenuBtn = CreateMenuButton(GrafxLoc.T("MenuFile"), ShowFileMenu);
        _emuMenuBtn = CreateMenuButton(GrafxLoc.T("MenuEmulation"), ShowEmulationMenu);
        _skinsMenuBtn = CreateMenuButton(GrafxLoc.T("MenuSkins"), _ => StormGrafxUiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays));
        _configMenuBtn = CreateMenuButton(GrafxLoc.T("MenuSettings"), _ => OpenSettingsWindow(null));
        _helpMenuBtn = CreateMenuButton(GrafxLoc.T("MenuHelp"), ShowHelpMenu);

        menuStrip.Children.Add(_fileMenuBtn);
        menuStrip.Children.Add(_emuMenuBtn);
        menuStrip.Children.Add(_skinsMenuBtn);
        menuStrip.Children.Add(_configMenuBtn);
        menuStrip.Children.Add(_helpMenuBtn);
        root.Children.Add(menuStrip);

        var headerBar = new Grid
        {
            Margin = new Thickness(16, 6, 16, 6),
            ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto")
        };
        var brandStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        _stormTitleText = new TextBlock { Text = "STORM", FontSize = 18, FontWeight = FontWeight.Black, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
        _grafxTitleText = new TextBlock { Text = "GRAFX", FontSize = 18, FontWeight = FontWeight.Black, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        _subTitleText = new TextBlock { Text = "- " + GrafxLoc.T("AppSubtitle"), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(4, 0, 0, 0) };
        brandStack.Children.Add(_stormTitleText);
        brandStack.Children.Add(_grafxTitleText);
        brandStack.Children.Add(_subTitleText);
        headerBar.Children.Add(brandStack);

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = GrafxLoc.T("SearchLibraryPlaceholder"),
            HotkeyHint = "Ctrl+K",
            MinWidth = 220,
            MaxWidth = 340,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        _searchBox.TextChanged += (_, _) => StormGrafxUiState.Instance.SetSearchQuery(_searchBox.Text ?? string.Empty);
        headerBar.Children.Add(_searchBox);
        Grid.SetColumn(_searchBox, 2);

        headerBar.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && headerBar.Bounds.Width > 0)
            {
                _subTitleText.IsVisible = headerBar.Bounds.Width >= 900;
            }
        };

        root.Children.Add(headerBar);
        Grid.SetRow(headerBar, 1);
        return root;
    }

    private void ApplyHeaderTextsAndTheme()
    {
        _bodyHeaderGrid.Background = StormThemeBrushes.ChromeSurface;
        if (_stormTitleText != null) _stormTitleText.Foreground = StormThemeBrushes.Accent;
        if (_grafxTitleText != null) _grafxTitleText.Foreground = StormThemeBrushes.PrimaryText;
        if (_subTitleText != null)
        {
            _subTitleText.Foreground = StormThemeBrushes.SecondaryText;
            _subTitleText.Text = "- " + GrafxLoc.T("AppSubtitle");
        }
        if (_searchBox != null)
        {
            _searchBox.PlaceholderText = GrafxLoc.T("SearchLibraryPlaceholder");
        }
        SetMenuText(_fileMenuBtn, GrafxLoc.T("MenuFile"));
        SetMenuText(_emuMenuBtn, GrafxLoc.T("MenuEmulation"));
        SetMenuText(_skinsMenuBtn, GrafxLoc.T("MenuSkins"));
        SetMenuText(_configMenuBtn, GrafxLoc.T("MenuSettings"));
        SetMenuText(_helpMenuBtn, GrafxLoc.T("MenuHelp"));
    }

    private static void SetMenuText(Button? btn, string text)
    {
        if (btn == null) return;
        btn.Resources["ButtonBackgroundPointerOver"] = StormThemeBrushes.HoverSurface;
        btn.Resources["ButtonBackgroundPressed"] = StormThemeBrushes.RowSurface;
        if (btn.Content is TextBlock tb)
        {
            tb.Text = text;
            tb.Foreground = StormThemeBrushes.BodyText;
        }
    }

    private static Button CreateMenuButton(string text, Action<Button> onClick)
    {
        var btn = new Button
        {
            Padding = new Thickness(8, 4),
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            CornerRadius = new CornerRadius(6),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = new TextBlock { Text = text, FontSize = 11.5, FontWeight = FontWeight.Medium, Foreground = StormThemeBrushes.BodyText }
        };
        btn.Resources["ButtonBackground"] = Brushes.Transparent;
        btn.Resources["ButtonBackgroundPointerOver"] = StormThemeBrushes.HoverSurface;
        btn.Resources["ButtonBackgroundPressed"] = StormThemeBrushes.RowSurface;
        btn.PointerEntered += (_, _) => btn.Background = StormThemeBrushes.HoverSurface;
        btn.PointerExited += (_, _) => btn.Background = Brushes.Transparent;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick(btn);
        };
        return btn;
    }

    private static MenuItem CreateMenuItem(string header, Action action, bool enabled = true)
    {
        var item = new MenuItem { Header = header, IsEnabled = enabled };
        item.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            action();
        };
        return item;
    }

    private void ShowFileMenu(Button anchor)
    {
        var flyout = new MenuFlyout();
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuOpenRom"), () => _ = PickAndOpenRomAsync()));
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuScanFolder"), () => _ = PickAndScanFolderAsync()));
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuRescanLibrary"), () => _ = StormGrafxUiState.Instance.Library.ScanDirectoriesAsync(StormGrafxUiState.Instance.Settings.RomDirectories)));
        flyout.Items.Add(new Separator());
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuExit"), () => AuroraTrayManager.Instance.RequestExit()));
        flyout.ShowAt(anchor, true);
    }

    private void ShowEmulationMenu(Button anchor)
    {
        bool active = StormGrafxUiState.Instance.IsEmulationActive;
        bool paused = StormGrafxUiState.Instance.IsPaused;
        var flyout = new MenuFlyout();
        flyout.Items.Add(CreateMenuItem(active ? (paused ? GrafxLoc.T("MenuResume") : GrafxLoc.T("MenuPause")) : GrafxLoc.T("LaunchGame"), () =>
        {
            if (active) StormGrafxUiState.Instance.TogglePause();
            else StormGrafxUiState.Instance.StartEmulation();
        }));
        flyout.Items.Add(new Separator());
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuReset"), () => StormGrafxUiState.Instance.Emulator.Reset(), active));
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuQuickSave"), () => StormGrafxUiState.Instance.Emulator.SaveState(0), active));
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuQuickLoad"), () =>
        {
            if (StormGrafxUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
            {
                StormGrafxUiState.Instance.Emulator.LoadState(0);
            }
        }, active));
        flyout.ShowAt(anchor, true);
    }

    private void ShowHelpMenu(Button anchor)
    {
        var flyout = new MenuFlyout();
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuCheckUpdates"), () => StormGrafxUiState.Instance.RequestUpdateCheck(true)));
        flyout.Items.Add(CreateMenuItem(GrafxLoc.T("MenuAbout"), ShowAboutModal));
        flyout.ShowAt(anchor, true);
    }

    private void ShowDeleteConfirmModal(GrafxRomRecord rom)
    {
        if (rom.IsCloudSgw) return;
        var card = new AuroraGlassCard { Width = 460, Padding = new Thickness(22), SpotlightEnabled = true };
        var sp = new StackPanel { Spacing = 12 };
        sp.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("DeleteGameConfirmTitle"),
            FontSize = 16,
            FontWeight = FontWeight.Black,
            Foreground = StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        });
        sp.Children.Add(new TextBlock
        {
            Text = GrafxLoc.Format("DeleteGameConfirmMsgFmt", rom.GetDisplayTitle(), rom.FileName),
            FontSize = 12.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        var btnRow = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 10,
            HorizontalAlignment = HorizontalAlignment.Right,
            Margin = new Thickness(0, 6, 0, 0)
        };
        var cancelBtn = new AuroraVolumetricButton { Height = 34, MinWidth = 110, Padding = new Thickness(14, 0) };
        cancelBtn.Content = new TextBlock { Text = GrafxLoc.T("ActionCancel"), FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center, HorizontalAlignment = HorizontalAlignment.Center };
        cancelBtn.Click += (_, _) => _modalHost.Dismiss();

        var deleteBtn = new AuroraVolumetricButton { Height = 34, MinWidth = 120, Padding = new Thickness(14, 0) };
        deleteBtn.Background = new SolidColorBrush(Color.Parse("#EF4444"));
        deleteBtn.Content = new TextBlock { Text = GrafxLoc.T("ActionDelete"), FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center, HorizontalAlignment = HorizontalAlignment.Center };
        deleteBtn.Click += (_, _) =>
        {
            _modalHost.Dismiss();
            var (ok, err) = StormGrafxUiState.Instance.DeleteRomFromDisk(rom);
            StormGrafxUiState.Instance.NotifyStatus(ok
                ? GrafxLoc.Format("DeleteGameSuccessFmt", rom.GetDisplayTitle())
                : GrafxLoc.Format("DeleteGameFailedFmt", err ?? GrafxLoc.T("CommonError")));
        };
        btnRow.Children.Add(cancelBtn);
        btnRow.Children.Add(deleteBtn);
        sp.Children.Add(btnRow);
        card.Content = sp;
        _modalHost.Show(card);
    }

    private async Task ShowCloudStreamLaunchModalAsync(GrafxRomRecord rom)
    {
        var cts = new CancellationTokenSource();
        var card = new AuroraGlassCard { Width = 460, Padding = new Thickness(22), SpotlightEnabled = true };
        var sp = new StackPanel { Spacing = 10 };
        sp.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("SgwStreamLaunchingTitle"),
            FontSize = 15,
            FontWeight = FontWeight.Black,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });
        sp.Children.Add(new TextBlock
        {
            Text = rom.GetDisplayTitle(),
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        });
        var statusText = new TextBlock
        {
            Text = GrafxLoc.T("SgwStreamPreparing"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        };
        sp.Children.Add(statusText);
        var progBar = new ProgressBar
        {
            Minimum = 0,
            Maximum = 100,
            IsIndeterminate = true,
            Height = 8,
            Foreground = new SolidColorBrush(Color.Parse("#10B981"))
        };
        sp.Children.Add(progBar);
        var statsText = new TextBlock
        {
            Text = string.Empty,
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText
        };
        sp.Children.Add(statsText);
        var cancelBtn = new AuroraVolumetricButton { Height = 34, MinWidth = 120, HorizontalAlignment = HorizontalAlignment.Right };
        cancelBtn.Content = new TextBlock { Text = GrafxLoc.T("ActionCancel"), FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        cancelBtn.Click += (_, _) =>
        {
            try { cts.Cancel(); } catch { }
            _modalHost.Dismiss();
        };
        sp.Children.Add(cancelBtn);
        card.Content = sp;
        _modalHost.Show(card);

        var progress = new Progress<StormGrafx.Core.Subsystems.SgwDownloadProgress>(p =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (!string.IsNullOrWhiteSpace(p.StatusText)) statusText.Text = p.StatusText;
                else statusText.Text = GrafxLoc.T("SgwStreamDownloading");
                if (p.TotalBytes > 0)
                {
                    progBar.IsIndeterminate = false;
                    double pct = Math.Clamp(p.DownloadedBytes * 100.0 / p.TotalBytes, 0.0, 100.0);
                    progBar.Value = pct;
                    statsText.Text = $"{p.DownloadedBytes / (1024.0 * 1024.0):0.0} MB / {p.TotalBytes / (1024.0 * 1024.0):0.0} MB ({pct:0}%)";
                }
                else if (p.DownloadedBytes > 0)
                {
                    statsText.Text = $"{p.DownloadedBytes / (1024.0 * 1024.0):0.0} MB";
                }
            });
        });

        try
        {
            var res = await StormGrafx.Core.Subsystems.SgwDirectPlayService.StreamAndPrepareRomAsync(
                rom,
                StormGrafxUiState.Instance.CatalogService,
                StormGrafxUiState.Instance.Library,
                progress,
                cts.Token);
            if (!cts.IsCancellationRequested)
            {
                _modalHost.Dismiss();
                if (res.Success)
                {
                    StormGrafxUiState.Instance.StartEmulation(rom);
                }
                else
                {
                    StormGrafxUiState.Instance.NotifyStatus(res.ErrorMessage ?? GrafxLoc.Format("UiLaunchFailedFmt", rom.FileName));
                }
            }
        }
        catch (OperationCanceledException)
        {
        }
        catch (Exception ex)
        {
            _modalHost.Dismiss();
            StormGrafxUiState.Instance.NotifyStatus(ex.Message);
        }
        finally
        {
            cts.Dispose();
        }
    }

    private void ShowAboutModal()
    {
        var card = new AuroraGlassCard { Width = 500, Padding = new Thickness(22), SpotlightEnabled = true };
        var sp = new StackPanel { Spacing = 10 };
        sp.Children.Add(new TextBlock { Text = $"STORM GRAFX {GrafxLoc.AppVersion}", FontSize = 18, FontWeight = FontWeight.Black, Foreground = StormThemeBrushes.Accent });
        sp.Children.Add(new TextBlock { Text = GrafxLoc.T("AppSubtitle"), FontSize = 12.5, Foreground = StormThemeBrushes.PrimaryText, TextWrapping = TextWrapping.Wrap });
        sp.Children.Add(new TextBlock { Text = GrafxLoc.Format("MainCoresVersionFmt", NativeCoreBindings.GetVersionString()), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
        sp.Children.Add(new TextBlock { Text = GrafxLoc.T("AboutOpenSourceDesc"), FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap });
        sp.Children.Add(new TextBlock { Text = GrafxLoc.T("AboutCreditsTitle"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, Margin = new Thickness(0, 4, 0, 0), TextWrapping = TextWrapping.Wrap });
        sp.Children.Add(new TextBlock { Text = GrafxLoc.T("AboutCreditsBody"), FontSize = 11, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });

        var linkRow = new WrapPanel { Orientation = Orientation.Horizontal };
        void AddLink(string title, string url)
        {
            var lb = new AuroraVolumetricButton { Height = 28, Padding = new Thickness(10, 0), Margin = new Thickness(0, 0, 8, 4) };
            lb.Content = new TextBlock { Text = title, FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
            lb.Click += (_, _) => { try { System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(url) { UseShellExecute = true }); } catch { } };
            linkRow.Children.Add(lb);
        }
        AddLink(GrafxLoc.T("PrivacyPolicyLink"), "https://github.com/ReiKatari/STORM_GRAFX/blob/main/PRIVACY_POLICY.md");
        AddLink(GrafxLoc.T("ThirdPartyLicensesLink"), "https://github.com/ReiKatari/STORM_GRAFX/blob/main/THIRD_PARTY_LICENSES.md");
        sp.Children.Add(linkRow);

        var closeBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Width = 140, HorizontalAlignment = HorizontalAlignment.Right };
        closeBtn.Content = new TextBlock { Text = GrafxLoc.T("ActionClose"), FontWeight = FontWeight.SemiBold, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        closeBtn.Click += (_, _) => _modalHost.Dismiss();
        sp.Children.Add(closeBtn);
        card.Content = sp;
        _modalHost.Show(card);
    }

    private async Task PickAndOpenRomAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
        {
            Title = GrafxLoc.T("MenuOpenRom"),
            AllowMultiple = false,
            FileTypeFilter =
            [
                new FilePickerFileType(GrafxLoc.T("DialogRomFilterName"))
                {
                    Patterns = GrafxRomLibrary.NecMediaExtensions
                        .Concat(GrafxRomLibrary.ArchiveExtensions)
                        .Select(ext => "*" + ext)
                        .ToArray()
                },
                FilePickerFileTypes.All
            ]
        });
        string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(path) && File.Exists(path))
        {
            StormGrafxUiState.Instance.StartRomFromPath(path);
        }
    }

    private async Task PickAndScanFolderAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions { Title = GrafxLoc.T("MenuScanFolder"), AllowMultiple = false });
        string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))
        {
            if (!StormGrafxUiState.Instance.Settings.RomDirectories.Contains(folder, StringComparer.OrdinalIgnoreCase))
            {
                StormGrafxUiState.Instance.Settings.RomDirectories.Add(folder);
                StormGrafxUiState.Instance.SaveSettings();
            }
            await StormGrafxUiState.Instance.Library.ScanDirectoriesAsync(StormGrafxUiState.Instance.Settings.RomDirectories);
        }
    }

    private async Task CheckAndShowUpdateModalAsync(bool manual)
    {
        StormUpdateModal? modal = null;
        if (manual)
        {
            modal = new StormUpdateModal(StormUpdateModal.UpdateModalMode.Checking, onRetry: () => _ = CheckAndShowUpdateModalAsync(true));
            modal.CloseRequested += () => _modalHost.Dismiss();
            _modalHost.Show(modal);
        }

        try
        {
            var curVer = AuroraDualMirrorUpdater.TryParseSemanticVersion(GrafxLoc.AppVersion, out var parsed) ? parsed : new Version(1, 0, 0);
            var updater = new AuroraDualMirrorUpdater();
            var res = await updater.CheckStormGrafxUpdateAsync(curVer, StormGrafxUiState.Instance.Settings.UpdateDownloadSource);

            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (res.IsUpdateAvailable)
                {
                    string cleanNew = res.LatestVersion.ToString().TrimStart('v', 'V');
                    if (!manual && string.Equals(StormGrafxUiState.Instance.Settings.SkippedUpdateVersion, cleanNew, StringComparison.OrdinalIgnoreCase))
                    {
                        return;
                    }
                    if (modal == null)
                    {
                        modal = new StormUpdateModal(StormUpdateModal.UpdateModalMode.UpdateAvailable, res, onRetry: () => _ = CheckAndShowUpdateModalAsync(true));
                        modal.CloseRequested += () => _modalHost.Dismiss();
                        _modalHost.Show(modal);
                    }
                    else
                    {
                        modal.UpdateState(StormUpdateModal.UpdateModalMode.UpdateAvailable, res);
                    }
                }
                else if (manual && modal != null)
                {
                    modal.UpdateState(res.CheckSucceeded ? StormUpdateModal.UpdateModalMode.UpToDate : StormUpdateModal.UpdateModalMode.Error, res);
                }
            });
        }
        catch (Exception ex)
        {
            if (manual && modal != null)
            {
                var curVer = new Version(1, 0, 0);
                await Dispatcher.UIThread.InvokeAsync(() =>
                {
                    modal.UpdateState(StormUpdateModal.UpdateModalMode.Error, new AuroraUpdateCheckResult(false, curVer, curVer, string.Empty, string.Empty, null, "None", CheckSucceeded: false, ErrorMessage: ex.Message));
                });
            }
        }
    }

    private void ShowCommandPalette()
    {
        var palette = new CommandPaletteModal();
        palette.CloseRequested += () => _modalHost.Dismiss();
        _modalHost.Show(palette);
    }

    private void ShowRomModal(GrafxRomRecord rom, int tabIdx)
    {
        var modal = new RomDetailsModal(rom, tabIdx);
        modal.CloseRequested += () => _modalHost.Dismiss();
        _modalHost.Show(modal);
    }

    private void ShowCoverViewer(GrafxRomRecord rom)
    {
        var viewer = new CoverViewerModal(rom);
        viewer.CloseRequested += () => _modalHost.Dismiss();
        _modalHost.Show(viewer);
    }

    private void OnNavSectionChanged(NavSectionKind section)
    {
        if (StormGrafxUiState.Instance.IsEmulationActive) return;
        _bentoWorkspace.IsVisible = section is NavSectionKind.Library or NavSectionKind.Favorites or NavSectionKind.Recent;
        _catalogView.IsVisible = section == NavSectionKind.Catalog;
        _skinsView.IsVisible = section == NavSectionKind.SkinsAndOverlays;
        _achievementsView.IsVisible = section == NavSectionKind.Achievements;
        _netplayView.IsVisible = section == NavSectionKind.Netplay;
        _playerStatsView.IsVisible = section == NavSectionKind.PlayerStats;
        if (_playerStatsView.IsVisible) _playerStatsView.Refresh();
        _settingsView.IsVisible = section == NavSectionKind.Settings;
        if (_catalogView.IsVisible) _ = _catalogView.EnsureLoadedAsync();
        if (_skinsView.IsVisible) _skinsView.RefreshBody();
        if (_achievementsView.IsVisible) _achievementsView.RefreshData();
        UpdateResponsiveChrome();
    }

    private void SwitchToEmulation(bool active)
    {
        var sec = StormGrafxUiState.Instance.ActiveNavSection;
        _emulationView.IsVisible = active;
        _bodyHeaderGrid.IsVisible = !active;
        _bentoWorkspace.IsVisible = !active && sec is NavSectionKind.Library or NavSectionKind.Favorites or NavSectionKind.Recent;
        _catalogView.IsVisible = !active && sec == NavSectionKind.Catalog;
        _skinsView.IsVisible = !active && sec == NavSectionKind.SkinsAndOverlays;
        _achievementsView.IsVisible = !active && sec == NavSectionKind.Achievements;
        _netplayView.IsVisible = !active && sec == NavSectionKind.Netplay;
        _playerStatsView.IsVisible = !active && sec == NavSectionKind.PlayerStats;
        _settingsView.IsVisible = !active && sec == NavSectionKind.Settings;
        UpdateResponsiveChrome();
        if (active) _emulationView.Focus();
    }

    private void OnFullscreenChanged(bool isFullscreen)
    {
        if (_titleBar != null) _titleBar.IsVisible = !isFullscreen;
        _statusBar.IsVisible = !isFullscreen;
        if (!isFullscreen)
        {
            _bodyHeaderGrid.IsVisible = !StormGrafxUiState.Instance.IsEmulationActive;
            UpdateResponsiveChrome();
        }
    }

    private void UpdateResponsiveChrome()
    {
        double w = Bounds.Width;
        if (w <= 0) return;
        bool emulating = StormGrafxUiState.Instance.IsEmulationActive;
        bool isDesktop = w >= 840;
        _navRail.IsVisible = !emulating && isDesktop;
        _navDock.IsVisible = !emulating && !isDesktop;
        bool isLibrarySection = StormGrafxUiState.Instance.ActiveNavSection is NavSectionKind.Library or NavSectionKind.Favorites or NavSectionKind.Recent;
        _inspectorPane.IsVisible = !emulating && w >= 1120 && isLibrarySection;
        _centerGrid.Margin = _navDock.IsVisible ? new Thickness(0, 0, 0, 76) : new Thickness(0);
    }

    private void OpenSettingsWindow(int? tabIndex)
    {
        if (_settingsWindow != null)
        {
            if (tabIndex.HasValue) _settingsWindow.OpenTab(tabIndex.Value);
            if (_settingsWindow.WindowState == WindowState.Minimized)
            {
                _settingsWindow.WindowState = WindowState.Normal;
            }
            _settingsWindow.Activate();
            return;
        }
        var win = new SettingsWindow(tabIndex ?? 0);
        _settingsWindow = win;
        win.Closed += (_, _) => { if (ReferenceEquals(_settingsWindow, win)) _settingsWindow = null; };
        var owner = _hostWindow ?? TopLevel.GetTopLevel(this) as Window;
        if (owner != null) win.Show(owner);
        else win.Show();
    }

    public bool TryDismissOpenModal()
    {
        if (!_modalHost.IsOpen) return false;
        if (_modalHost.Content is StormUpdateModal upd) upd.RequestSafeClose();
        else _modalHost.Dismiss();
        return true;
    }

    protected override void OnPropertyChanged(AvaloniaPropertyChangedEventArgs change)
    {
        base.OnPropertyChanged(change);
        if (change.Property == BoundsProperty) UpdateResponsiveChrome();
    }

    private void OnRootKeyDown(object? sender, KeyEventArgs e)
    {
        if (e.Key == Key.OemComma && (e.KeyModifiers & KeyModifiers.Control) != 0)
        {
            OpenSettingsWindow(null);
            e.Handled = true;
            return;
        }
        if (e.Key == Key.K && (e.KeyModifiers & KeyModifiers.Control) != 0)
        {
            ShowCommandPalette();
            e.Handled = true;
            return;
        }
        if (e.Key == Key.F && (e.KeyModifiers & KeyModifiers.Control) != 0)
        {
            if (StormGrafxUiState.Instance.ActiveNavSection == NavSectionKind.Settings)
            {
                _settingsView.FocusSearchBox();
            }
            else
            {
                _searchBox?.Focus();
            }
            e.Handled = true;
            return;
        }
        if (e.Key == Key.Escape && TryDismissOpenModal())
        {
            e.Handled = true;
        }
    }

    private void OnDrop(object? sender, DragEventArgs e)
    {
        _dropOverlay.IsVisible = false;
        var files = e.DataTransfer?.TryGetFiles();
        if (files == null) return;

        foreach (var item in files)
        {
            string? path = item.TryGetLocalPath();
            if (string.IsNullOrWhiteSpace(path)) continue;
            if (Directory.Exists(path))
            {
                var dirs = StormGrafxUiState.Instance.Settings.RomDirectories;
                if (!dirs.Any(d => string.Equals(d, path, StringComparison.OrdinalIgnoreCase)))
                {
                    dirs.Add(path);
                    StormGrafxUiState.Instance.SaveSettings();
                }
                _ = StormGrafxUiState.Instance.Library.ScanDirectoriesAsync(dirs);
            }
            else if (File.Exists(path) && GrafxRomLibrary.IsSupportedRomExtension(path))
            {
                StormGrafxUiState.Instance.StartRomFromPath(path);
                break;
            }
        }
    }
}
