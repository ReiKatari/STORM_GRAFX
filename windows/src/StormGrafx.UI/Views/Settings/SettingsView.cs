// Copyright (c) 2026 STORM TEAM. All rights reserved.

// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).



using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Engine;
using StormGrafx.Core.Input;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;
using StormGrafx.UI.Views.Bento;
using StormGrafx.UI.Views.Emulation;
using StormGrafx.UI.Views.Skins;

namespace StormGrafx.UI.Views.Settings;

/// <summary>
/// Full Settings View covering 11 NEC Systems, STORM COMPILER, Interactive BIOS Manager,
/// Video (7 NEC color modes + Filters + AMD FSR 1/3 + FrameGen + 3D Depth),
/// Audio (48kHz + High-Pass + Hermite + DRC), 24 NEC 3D Skins, Input (6-BTN + NEC Keyboard/Mouse + XInput),
/// RetroAchievements, and 9 STORM Themes / 13 Accents / 10 Fonts / 11 Languages / Dual-Mirror Updater.
/// </summary>
public class SettingsView : Grid
{
    private readonly AuroraSearchBox _searchBox;
    private readonly ScrollViewer _tabsScroll;
    private readonly StackPanel _tabsRail;
    private readonly AuroraGlassCard _glassCard;
    private readonly ContentControl _contentPresenter;
    private readonly TextBlock _savedFeedbackText;
    private readonly TextBlock _savePillLabel;
    private readonly DispatcherTimer _saveDebounceTimer;
    private readonly List<(int Index, AuroraIconKind Icon, string Title, Border Button)> _tabButtons = [];

    private int _activeTabIndex;
    private string _filterQuery = string.Empty;
    private string? _listeningActionKey;
    private string? _listeningXInputKey;
    private int _selectedGamepadPlayerPort;
    private bool _listeningGamepadPadBinding;
    private XInputRawState _xinputCapturePrev;
    private readonly DispatcherTimer _xinputCaptureTimer;
    private bool _pendingDebouncedBanner;
    private bool _isCompactLayout;
    private bool _isWideInputCols = true;
    private string _lastRefreshSignature = string.Empty;
    private UniformGrid? _inputBindingsGrid;

    private StormPlatform _selectedSkinPlatform = StormPlatform.Tg16;
    private string _biosFeedback = string.Empty;
    private readonly string[] _mediaSlotPaths = new string[4];
    private string _mediaSwapFeedback = string.Empty;
    private bool _pendingHardcoreConfirm;
    private bool _fsr3BlockedNotice;
    private TextBlock? _videoRendererTitle;
    private TextBlock? _gpuDetailedInfoText;
    private TextBlock? _aboutDiagnosticsText;
    private ScrollViewer? _activeTabScroll;



    public SettingsView()

    {

        Focusable = true;

        Margin = new Thickness(16, 8, 16, 12);

        RowDefinitions = new RowDefinitions("Auto,*");

        ColumnDefinitions = new ColumnDefinitions("268,*");



        _xinputCaptureTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(25) };
        _xinputCaptureTimer.Tick += OnXInputCaptureTick;

        _saveDebounceTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(250) };

        _saveDebounceTimer.Tick += (_, _) =>

        {

            _saveDebounceTimer.Stop();

            CommitSave(_pendingDebouncedBanner);

            _pendingDebouncedBanner = false;

        };



        var topHeader = new Grid

        {

            ColumnDefinitions = new ColumnDefinitions("*,Auto"),

            Margin = new Thickness(0, 0, 0, 10)

        };



        _searchBox = new AuroraSearchBox

        {

            PlaceholderText = GrafxLoc.T("SearchSettingsPlaceholder"),

            HotkeyHint = "Ctrl+F",

            Height = 36,

            HorizontalAlignment = HorizontalAlignment.Stretch,

            Margin = new Thickness(0, 0, 14, 0)

        };

        _searchBox.TextChanged += (_, _) =>

        {

            _filterQuery = _searchBox.Text ?? string.Empty;

            LoadTab(_activeTabIndex);

        };

        topHeader.Children.Add(_searchBox);



        var topRight = new StackPanel

        {

            Orientation = Orientation.Horizontal,

            Spacing = 12,

            HorizontalAlignment = HorizontalAlignment.Right,

            VerticalAlignment = VerticalAlignment.Center

        };

        _savedFeedbackText = new TextBlock

        {

            Text = string.Empty,

            FontSize = 11.5,

            FontWeight = FontWeight.SemiBold,

            Foreground = GetSuccessTextBrush(),

            VerticalAlignment = VerticalAlignment.Center,

            IsVisible = false

        };

        topRight.Children.Add(_savedFeedbackText);



        var savePill = new Border

        {

            Height = 36,

            CornerRadius = new CornerRadius(8),

            Background = new SolidColorBrush(Color.FromArgb(40, 16, 185, 129)),

            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),

            BorderThickness = new Thickness(1),

            Padding = new Thickness(14, 0),

            Cursor = new Cursor(StandardCursorType.Hand)

        };

        var spStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };

        spStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.CheckSuccess, Size = 14, VerticalAlignment = VerticalAlignment.Center });

        _savePillLabel = new TextBlock

        {

            Text = GrafxLoc.T("SaveSettingsBtn"),

            FontSize = 11.5,

            FontWeight = FontWeight.Bold,

            Foreground = GetSuccessTextBrush(),

            VerticalAlignment = VerticalAlignment.Center

        };

        spStack.Children.Add(_savePillLabel);

        savePill.Child = spStack;
        StormTooltipHelper.Apply(savePill, GrafxLoc.T("SaveSettingsBtn"));

        savePill.PointerPressed += (_, _) =>

        {

            AuroraTactileFeedbackService.Instance.PlayAchievementChime();

            CommitSave(showBanner: true);

        };

        topRight.Children.Add(savePill);

        topHeader.Children.Add(topRight);

        Grid.SetColumn(topRight, 1);



        Children.Add(topHeader);

        Grid.SetColumnSpan(topHeader, 2);



        _tabsScroll = new ScrollViewer

        {

            Padding = new Thickness(0, 0, 10, 0),

            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,

            VerticalScrollBarVisibility = ScrollBarVisibility.Auto

        };

        _tabsRail = new StackPanel { Spacing = 4, Orientation = Orientation.Vertical };

        AddTabHeader(0, AuroraIconKind.VulkanFlame, "TabVideo");
        AddTabHeader(1, AuroraIconKind.AudioWaveDsp, "TabAudio");
        AddTabHeader(2, AuroraIconKind.GamepadController, "TabInput");
        AddTabHeader(3, AuroraIconKind.DualScreenLayout, "TabSkins");
        AddTabHeader(4, AuroraIconKind.SettingsCore, "TabCoreOpt");
        AddTabHeader(5, AuroraIconKind.LanMesh, "TabMultiplayer");
        AddTabHeader(6, AuroraIconKind.TrophyCrown, "TabRA");
        AddTabHeader(7, AuroraIconKind.ThemePalette, "TabThemes");

        _tabsScroll.Content = _tabsRail;

        Children.Add(_tabsScroll);

        Grid.SetRow(_tabsScroll, 1);



        _glassCard = new AuroraGlassCard { SpotlightEnabled = true, Margin = new Thickness(6, 0, 0, 0) };

        _contentPresenter = new ContentControl();

        _glassCard.Content = _contentPresenter;

        Children.Add(_glassCard);

        Grid.SetRow(_glassCard, 1);

        Grid.SetColumn(_glassCard, 1);



        AddHandler(KeyDownEvent, OnKeyCaptureKeyDown, Avalonia.Interactivity.RoutingStrategies.Tunnel, handledEventsToo: true);

        SizeChanged += (_, e) => UpdateResponsiveLayout(e.NewSize.Width);

        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() => RefreshTabLabelsAndContent(force: false));

        StormThemeBrushes.BindTheme(this, () => RefreshTabLabelsAndContent(force: false));

        SkiaLcdViewportControl.RendererInfoDetected += info =>

        {

            if (_videoRendererTitle != null)

            {

                _videoRendererTitle.Text = $"{GrafxLoc.T("GpuRendererLabel")} {info}";

            }

            if (_gpuDetailedInfoText != null)

            {

                _gpuDetailedInfoText.Text = SkiaLcdViewportControl.DetailedGpuApiSummary;

            }

            if (_aboutDiagnosticsText != null)

            {

                _aboutDiagnosticsText.Text = $"{GrafxLoc.T("DiagnosticsLabel")} {info} | {SkiaLcdViewportControl.DetailedGpuApiSummary}";

            }

        };

    }



    public void FocusSearchBox() => _searchBox?.Focus();

    private static IBrush GetSuccessTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#34D399") : Color.Parse("#047857"));



    private static IBrush GetDangerTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#F87171") : Color.Parse("#DC2626"));



    private static IBrush GetWarningTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));



    private void UpdateResponsiveLayout(double width)

    {

        if (width <= 0) return;



        bool compact = width < 960;

        if (compact != _isCompactLayout)

        {

            _isCompactLayout = compact;

            if (compact)

            {

                RowDefinitions = new RowDefinitions("Auto,Auto,*");

                ColumnDefinitions = new ColumnDefinitions("*,Auto");

                _tabsRail.Orientation = Orientation.Vertical;

                _tabsRail.Spacing = 6;

                _tabsScroll.Padding = new Thickness(0, 0, 0, 8);

                _tabsScroll.MaxHeight = 168;
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;

                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;

                Grid.SetRow(_tabsScroll, 1);

                Grid.SetColumn(_tabsScroll, 0);

                Grid.SetColumnSpan(_tabsScroll, 2);



                _glassCard.Margin = new Thickness(0, 4, 0, 0);

                Grid.SetRow(_glassCard, 2);

                Grid.SetColumn(_glassCard, 0);

                Grid.SetColumnSpan(_glassCard, 2);

            }

            else

            {

                RowDefinitions = new RowDefinitions("Auto,*");

                ColumnDefinitions = new ColumnDefinitions("268,*");

                _tabsRail.Orientation = Orientation.Vertical;

                _tabsRail.Spacing = 4;

                _tabsScroll.Padding = new Thickness(0, 0, 10, 0);
                _tabsScroll.MaxHeight = double.PositiveInfinity;

                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;

                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;

                Grid.SetRow(_tabsScroll, 1);

                Grid.SetColumn(_tabsScroll, 0);

                Grid.SetColumnSpan(_tabsScroll, 1);



                _glassCard.Margin = new Thickness(6, 0, 0, 0);

                Grid.SetRow(_glassCard, 1);

                Grid.SetColumn(_glassCard, 1);

                Grid.SetColumnSpan(_glassCard, 1);

            }

        }



        bool wideInput = width >= 900;

        if (wideInput != _isWideInputCols)

        {

            _isWideInputCols = wideInput;

            if (_inputBindingsGrid != null)

            {

                _inputBindingsGrid.Columns = wideInput ? 2 : 1;

            }

        }

    }



    private void CommitSave(bool showBanner = false)

    {

        _saveDebounceTimer.Stop();

        _pendingDebouncedBanner = false;

        StormGrafxUiState.Instance.SaveSettings(showBanner);

        _savedFeedbackText.Foreground = GetSuccessTextBrush();

        _savedFeedbackText.Text = GrafxLoc.T("SettingsSavedMsg");

        _savedFeedbackText.IsVisible = true;

        DispatcherTimer.RunOnce(() => _savedFeedbackText.IsVisible = false, TimeSpan.FromSeconds(2));

    }



    private void ScheduleDebouncedSave(bool showBanner = false)

    {

        _pendingDebouncedBanner = _pendingDebouncedBanner || showBanner;

        _saveDebounceTimer.Stop();

        _saveDebounceTimer.Start();

    }



    private void RefreshTabLabelsAndContent(bool force)

    {

        var theme = AuroraThemeManager.Instance.CurrentTheme;

        string signature = $"{theme.Id}|{AuroraThemeManager.Instance.CurrentAccentOverride}|{AuroraThemeManager.Instance.CurrentTypography}|{GrafxLoc.CurrentLanguage}";

        if (!force && string.Equals(_lastRefreshSignature, signature, StringComparison.Ordinal))

        {

            return;

        }

        _lastRefreshSignature = signature;



        _searchBox.PlaceholderText = GrafxLoc.T("SearchSettingsPlaceholder");

        _savePillLabel.Text = GrafxLoc.T("SaveSettingsBtn");

        _savePillLabel.Foreground = GetSuccessTextBrush();

        _savedFeedbackText.Foreground = GetSuccessTextBrush();



        foreach (var item in _tabButtons)

        {

            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)

            {

                tb.Text = GrafxLoc.T(item.Title);

            }

        }

        LoadTab(_activeTabIndex, preserveScroll: true);

    }



    public void OpenTab(int index)
    {
        if (index is < 0 or > 7) return;
        _fsr3BlockedNotice = false;
        LoadTab(index, preserveScroll: false);
    }

    public void RefreshAllContent()
    {
        _fsr3BlockedNotice = false;
        LoadTab(_activeTabIndex, preserveScroll: false);
    }



    private void ReloadActiveTabPreservingScroll()

    {

        LoadTab(_activeTabIndex, preserveScroll: true);

    }



    private void AddTabHeader(int idx, AuroraIconKind icon, string title)

    {

        var btn = new Border

        {

            Height = 44,

            CornerRadius = new CornerRadius(10),

            Padding = new Thickness(12, 0),

            Background = Brushes.Transparent,

            Cursor = new Cursor(StandardCursorType.Hand)

        };

        var row = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*") };

        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 18, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 10, 0) });

        var tb = new TextBlock { Text = GrafxLoc.T(title), FontSize = 12.5, FontWeight = FontWeight.Medium, VerticalAlignment = VerticalAlignment.Center };

        row.Children.Add(tb);

        Grid.SetColumn(tb, 1);

        btn.Child = row;

        btn.PointerPressed += (_, _) =>

        {

            AuroraTactileFeedbackService.Instance.PlayClick();

            if (_saveDebounceTimer.IsEnabled)

            {

                CommitSave(false);

            }

            LoadTab(idx);

        };

        _tabsRail.Children.Add(btn);

        _tabButtons.Add((idx, icon, title, btn));

    }



    private void LoadTab(int index, bool preserveScroll = false)

    {

        Vector savedOffset = preserveScroll && _activeTabScroll != null ? _activeTabScroll.Offset : default;

        _activeTabIndex = index;

        _inputBindingsGrid = null;

        var primary = StormThemeBrushes.AccentPrimaryColor;



        foreach (var item in _tabButtons)

        {

            bool sel = item.Index == index;

            item.Button.Background = sel ? new SolidColorBrush(Color.FromArgb(50, primary.R, primary.G, primary.B)) : Brushes.Transparent;

            item.Button.BorderBrush = sel ? new SolidColorBrush(primary) : Brushes.Transparent;

            item.Button.BorderThickness = new Thickness(sel ? 1 : 0);

            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)

            {

                tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText;

            }

        }



        var scroll = new ScrollViewer { Padding = new Thickness(18, 16, 22, 16), HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };

        _activeTabScroll = scroll;

        var container = new StackPanel { Spacing = 12 };

        string q = _filterQuery.Trim();



        if (q.Length >= 2)

        {

            var all = new StackPanel { Spacing = 12 };

            BuildVideoTab(all);
            BuildAudioTab(all);
            BuildInputTab(all);
            BuildSkinsSummaryTab(all);
            BuildCoreTab(all);
            BuildCoversBadgesTab(all);
            BuildMultiplayerTab(all);
            BuildRaTab(all);
            BuildThemesTab(all);

            foreach (var c in all.Children.ToList())

            {

                if (ControlContainsText(c, q))

                {

                    all.Children.Remove(c);

                    container.Children.Add(c);

                }

            }

            if (container.Children.Count == 0)

            {

                container.Children.Add(new TextBlock { Text = GrafxLoc.Format("SetSearchNotFoundFmt", q), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText });

            }

        }

        else

        {

            switch (index)

            {

                case 0: BuildVideoTab(container); break;
                case 1: BuildAudioTab(container); break;
                case 2: BuildInputTab(container); break;
                case 3: BuildSkinsSummaryTab(container); break;
                case 4:
                    BuildCoreTab(container);
                    BuildCoversBadgesTab(container);
                    break;
                case 5: BuildMultiplayerTab(container); break;
                case 6: BuildRaTab(container); break;
                case 7: BuildThemesTab(container); break;

            }

        }



        scroll.Content = container;

        _contentPresenter.Content = scroll;

        if (preserveScroll && savedOffset != default)

        {

            Dispatcher.UIThread.Post(() =>

            {

                if (_activeTabScroll == scroll)

                {

                    scroll.Offset = savedOffset;

                }

            }, DispatcherPriority.Loaded);

        }

    }



    private static bool ControlContainsText(Control control, string query)

    {

        if (control is TextBlock tb && tb.Text?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;

        if (control is AuroraNeonCheckBox cb && cb.Label?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;

        if (control is Panel p) return p.Children.Any(c => ControlContainsText(c, query));

        if (control is Border b && b.Child is Control bc) return ControlContainsText(bc, query);

        if (control is ContentControl cc && cc.Content is Control c2) return ControlContainsText(c2, query);

        return false;

    }



    private void BuildCoreTab(StackPanel p)
    {
        var s = StormGrafxUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("StormCoreSectionTitle")));
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("OptProfileTitle")));
        var optDescBlock = new TextBlock
        {
            Text = s.OptimizationProfile switch
            {
                StormOptimizationProfile.Lite => GrafxLoc.T("OptLiteDesc"),
                StormOptimizationProfile.Performance => GrafxLoc.T("OptPerformanceDesc"),
                StormOptimizationProfile.HighAccuracy => GrafxLoc.T("OptAccuracyDesc"),
                _ => GrafxLoc.T("OptBalancedDesc"),
            },
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(4, 0, 0, 4)
        };
        p.Children.Add(CreateCombo(GrafxLoc.T("OptProfileTitle") + ":",
        [
            GrafxLoc.T("OptLite"),
            GrafxLoc.T("OptBalanced"),
            GrafxLoc.T("OptPerformance"),
            GrafxLoc.T("OptAccuracy")
        ], (int)s.OptimizationProfile, i =>
        {
            s.OptimizationProfile = (StormOptimizationProfile)i;
            optDescBlock.Text = s.OptimizationProfile switch
            {
                StormOptimizationProfile.Lite => GrafxLoc.T("OptLiteDesc"),
                StormOptimizationProfile.Performance => GrafxLoc.T("OptPerformanceDesc"),
                StormOptimizationProfile.HighAccuracy => GrafxLoc.T("OptAccuracyDesc"),
                _ => GrafxLoc.T("OptBalancedDesc"),
            };
            if (s.OptimizationProfile != StormOptimizationProfile.Lite) _fsr3BlockedNotice = false;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.ResolutionScale = 1;
                s.UpscaleMode = StormUpscaleMode.None;
                s.RewindEnabled = false;
                s.RunAheadFrames = 0;
                s.FrameGeneration = false;
                if (s.VideoFilter == StormVideoFilter.Fsr3) s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var plat in GrafxAppSettings.AllNecPlatforms)
                {
                    var ov = s.GetOverlayProfileForPlatform(plat);
                    if (ov.VideoFilter == StormVideoFilter.Fsr3) ov.VideoFilter = StormVideoFilter.Bilinear;
                }
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Balanced)
            {
                s.RewindEnabled = true;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Performance)
            {
                s.RewindEnabled = true;
                s.RunAheadFrames = Math.Max(s.RunAheadFrames, 1);
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.HighAccuracy)
            {
                s.AudioInterpMode = StormAudioInterpMode.Hermite;
                s.AudioHighpassMode = StormAudioHighpassMode.Accurate;
                s.RewindBufferMb = Math.Max(s.RewindBufferMb, 24);
            }
        }, reloadAfter: true));
        p.Children.Add(optDescBlock);

        p.Children.Add(new TextBlock
        {
            Text = GrafxLoc.Format("SetCpuCoresInfoFmt", Environment.ProcessorCount, Environment.Is64BitOperatingSystem, Environment.ProcessorCount <= 4 ? GrafxLoc.T("OptLite") : GrafxLoc.T("OptBalanced")),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        // ROM Folders Manager Card
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("RomFoldersTitle")));
        p.Children.Add(BuildRomFoldersCard(s));

        // Reactive STORM GAMES WORLD Direct Play Toggle
        var sgwDirectCb = new AuroraNeonCheckBox
        {
            Label = GrafxLoc.T("SgwDirectPlayToggle"),
            IsChecked = s.SgwDirectPlayEnabled,
            Margin = new Thickness(0, 6, 0, 2)
        };
        sgwDirectCb.IsCheckedChanged += (_, chk) => StormGrafxUiState.Instance.SetSgwDirectPlayEnabled(chk);
        p.Children.Add(sgwDirectCb);
        p.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("SgwDirectPlayDesc"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(24, 0, 0, 6)
        });

        // STORM COMPILER Card
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("CompilerTitle")));
        p.Children.Add(BuildStormCompilerCard(s));

        // NEC Emulation Cores & Hardware Settings
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecCoreBios")));
        p.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("StatusCoresReady"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = GetSuccessTextBrush(),
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 2, 0, 4)
        });

        var hintPlatforms = new List<StormPlatform> { StormPlatform.None };
        hintPlatforms.AddRange(GrafxAppSettings.AllNecPlatforms);
        var hintItems = new List<DropdownOptionItem> { new(GrafxLoc.T("SetHwAuto"), "ic_plat_all.png") };
        hintItems.AddRange(GrafxAppSettings.AllNecPlatforms.Select(p =>
            new DropdownOptionItem(GrafxRomRecord.GetPlatformFullName(p), StormDropdownIcons.ForPlatform(p))));
        int hintIdx = Math.Max(0, hintPlatforms.IndexOf(s.PreferredPlatformHint));
        p.Children.Add(CreateIconCombo(
            GrafxLoc.T("SetNecSystemHintLabel"),
            hintItems.ToArray(),
            hintIdx,
            i => s.PreferredPlatformHint = hintPlatforms[Math.Clamp(i, 0, hintPlatforms.Count - 1)]));

        p.Children.Add(CreateCheck(GrafxLoc.T("SetHwSixButtonPad"), s.SixButtonPad, v => s.SixButtonPad = v));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetArcadeCardCheck"), s.ArcadeCardEnabled, v => s.ArcadeCardEnabled = v));

        p.Children.Add(CreateCombo(
            GrafxLoc.T("SetPc88ModelLabel"),
            [
                GrafxLoc.T("Pc88ModelV2"),
                GrafxLoc.T("Pc88ModelV1H"),
                GrafxLoc.T("Pc88ModelV1S"),
                GrafxLoc.T("Pc88ModelNBasic")
            ],
            Math.Clamp(s.Pc88Model, 0, 3),
            i => s.Pc88Model = Math.Clamp(i, 0, 3)));

        int[] pc98Clocks = [0, 8, 10, 16, 25, 33, 66, 100, 133, 200];
        string mhzUnit = GrafxLoc.T("UnitMhz");
        string[] pc98ClockLabels =
        [
            GrafxLoc.T("Pc98ClockAuto"),
            $"8 {mhzUnit}",
            $"10 {mhzUnit}",
            $"16 {mhzUnit}",
            $"25 {mhzUnit}",
            $"33 {mhzUnit}",
            $"66 {mhzUnit}",
            $"100 {mhzUnit}",
            $"133 {mhzUnit}",
            $"200 {mhzUnit}"
        ];
        int clkIdx = Array.IndexOf(pc98Clocks, s.Pc98CpuClockMhz);
        if (clkIdx < 0) clkIdx = 4; // 25 MHz
        p.Children.Add(CreateCombo(
            GrafxLoc.T("SetPc98ClockLabel"),
            pc98ClockLabels,
            clkIdx,
            i => s.Pc98CpuClockMhz = pc98Clocks[Math.Clamp(i, 0, pc98Clocks.Length - 1)]));

        bool hcCore = StormGrafxUiState.Instance.IsEmulationActive && StormGrafxUiState.Instance.Emulator.IsHardcoreMode;
        var rwCheck = CreateCheck(hcCore ? GrafxLoc.T("SetRewindBlocked") : GrafxLoc.T("SetRewindEnable"), !hcCore && s.RewindEnabled, v => { if (!hcCore) s.RewindEnabled = v; });
        if (hcCore)
        {
            rwCheck.IsEnabled = false;
            rwCheck.Opacity = 0.5;
        }
        p.Children.Add(rwCheck);
        p.Children.Add(CreateSlider(GrafxLoc.T("SetRunAheadLabel"), 0, 2, s.RunAheadFrames, GrafxLoc.T("UnitFrames"), v => s.RunAheadFrames = (int)v));
        p.Children.Add(CreateSlider(GrafxLoc.T("SetRewindBufLabel"), 4, 128, s.RewindBufferMb, GrafxLoc.T("UnitMb"), v => s.RewindBufferMb = (int)v));

        // Interactive BIOS Manager Card (All 11 NEC Systems)
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("BiosTitle")));
        p.Children.Add(BuildBiosManagerCard(s));
    }

    private Border BuildStormCompilerCard(GrafxAppSettings s)
    {
        var card = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = new SolidColorBrush(Color.FromArgb(110, StormThemeBrushes.AccentPrimaryColor.R, StormThemeBrushes.AccentPrimaryColor.G, StormThemeBrushes.AccentPrimaryColor.B)),
            BorderThickness = new Thickness(1)
        };
        var col = new StackPanel { Spacing = 8 };
        col.Children.Add(CreateCheck(GrafxLoc.T("CompilerEnableLabel"), s.EnableStormCompiler, v => s.EnableStormCompiler = v));
        int[] modeOrder = [4, 0, 1, 2, 3];
        int currentMode = Math.Clamp(s.StormCompilerMode, 0, 4);
        int selectedModeIdx = Math.Max(0, Array.IndexOf(modeOrder, currentMode));
        var compilerDescBlock = new TextBlock
        {
            Text = GrafxLoc.T($"CompilerMode{currentMode}Desc"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(4, 0, 0, 4)
        };
        col.Children.Add(CreateCombo(
            GrafxLoc.T("CompilerModeLabel"),
            [
                GrafxLoc.T("CompilerMode4"),
                GrafxLoc.T("CompilerMode0"),
                GrafxLoc.T("CompilerMode1"),
                GrafxLoc.T("CompilerMode2"),
                GrafxLoc.T("CompilerMode3"),
            ],
            selectedModeIdx,
            i =>
            {
                int chosenMode = modeOrder[Math.Clamp(i, 0, modeOrder.Length - 1)];
                s.StormCompilerMode = chosenMode;
                s.StormCompilerProfile = chosenMode switch
                {
                    0 => "compatibility",
                    1 => "balanced",
                    2 => "performance",
                    3 => "ultra",
                    _ => "auto",
                };
                compilerDescBlock.Text = GrafxLoc.T($"CompilerMode{chosenMode}Desc");
            }));
        col.Children.Add(compilerDescBlock);
        col.Children.Add(CreateSlider(
            GrafxLoc.T("SetCompilerCacheLabel"),
            32,
            512,
            s.StormCompilerCacheMb,
            GrafxLoc.T("UnitMb"),
            v => s.StormCompilerCacheMb = Math.Clamp((int)v, 32, 512),
            v => Math.Clamp(Math.Round(v / 16.0) * 16.0, 32, 512)));

        if (StormGrafxUiState.Instance.IsEmulationActive)
        {
            var stats = StormGrafxUiState.Instance.Emulator.GetCompilerStats();
            string backend = stats.GetBackendName();
            col.Children.Add(new TextBlock
            {
                Text = GrafxLoc.Format("CompilerStatsFmt", stats.compiled_blocks, stats.fast_dispatch_hit_rate, string.IsNullOrWhiteSpace(backend) ? "Active" : backend),
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = GetSuccessTextBrush(),
                TextWrapping = TextWrapping.Wrap
            });
        }

        card.Child = col;
        return card;
    }

    private Border BuildBiosManagerCard(GrafxAppSettings s)
    {
        var card = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var col = new StackPanel { Spacing = 10 };

        col.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("BiosSubtitle"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        col.Children.Add(CreateTextRow(GrafxLoc.T("BiosDirLabel"), s.BiosDirectoryPath, t => s.BiosDirectoryPath = t));

        var actions = new WrapPanel { Orientation = Orientation.Horizontal };
        var importBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 4) };
        importBtn.Content = new TextBlock
        {
            Text = GrafxLoc.T("BiosImportBtn"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        importBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = GrafxLoc.T("BiosImportBtn"),
                AllowMultiple = true,
                FileTypeFilter =
                [
                    new FilePickerFileType("NEC BIOS (.pce, .rom, .bin, .bmp, .60, .66)") { Patterns = ["*.pce", "*.rom", "*.bin", "*.bmp", "*.60", "*.66"] },
                    FilePickerFileTypes.All
                ]
            });
            if (files.Count == 0) return;
            var importedNames = new List<string>();
            foreach (var f in files)
            {
                string? localPath = f.TryGetLocalPath();
                if (string.IsNullOrWhiteSpace(localPath)) continue;
                var res = BiosInspection.ImportBiosFile(localPath, s.BiosDirectoryPath);
                if (res.Success)
                {
                    importedNames.Add($"{res.TargetFileName} ({res.Md5[..Math.Min(8, res.Md5.Length)]})");
                }
            }
            if (importedNames.Count > 0)
            {
                _biosFeedback = string.Join(", ", importedNames);
                CommitSave(true);
                ReloadActiveTabPreservingScroll();
            }
        };
        actions.Children.Add(importBtn);

        var pickDirBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 4) };
        pickDirBtn.Content = new TextBlock { Text = GrafxLoc.T("BtnBrowse"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        pickDirBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions { Title = GrafxLoc.T("BiosDirLabel"), AllowMultiple = false });
            string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))
            {
                s.BiosDirectoryPath = folder;
                CommitSave(true);
                ReloadActiveTabPreservingScroll();
            }
        };
        actions.Children.Add(pickDirBtn);

        var refreshBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 4) };
        refreshBtn.Content = new TextBlock { Text = GrafxLoc.T("CatalogRefreshBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        refreshBtn.Click += (_, _) => ReloadActiveTabPreservingScroll();
        actions.Children.Add(refreshBtn);
        col.Children.Add(actions);

        if (!string.IsNullOrWhiteSpace(_biosFeedback))
        {
            col.Children.Add(new TextBlock
            {
                Text = _biosFeedback,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = GetSuccessTextBrush(),
                TextWrapping = TextWrapping.Wrap
            });
        }

        var reports = BiosInspection.InspectAllSystems(s.BiosDirectoryPath);
        foreach (var report in reports)
        {
            bool anyReal = report.Entries.Any(e => e.Status == BiosStatusKind.VerifiedReal);
            Color stColor;
            string stText;
            if (report.Policy == BiosPolicy.NotRequired)
            {
                stColor = Color.Parse("#64748B");
                stText = GrafxLoc.T("BiosStatusNotRequired");
            }
            else if (report.LaunchBlocked)
            {
                stColor = Color.Parse("#EF4444");
                stText = GrafxLoc.T("BiosStatusMissing");
            }
            else if (report.Policy == BiosPolicy.BuiltinCompatible && !anyReal)
            {
                stColor = Color.Parse("#06B6D4");
                stText = GrafxLoc.T("BiosStatusBuiltin");
            }
            else
            {
                stColor = Color.Parse("#10B981");
                stText = GrafxLoc.T("BiosStatusVerified");
            }

            var row = new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = new SolidColorBrush(Color.FromArgb(90, stColor.R, stColor.G, stColor.B)),
                BorderThickness = new Thickness(1)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"), ColumnSpacing = 10 };
            rg.Children.Add(BentoRomCard.CreateTagBadge(GrafxRomRecord.GetPlatformFullName(report.Platform), stColor, true));

            var mid = new StackPanel { Spacing = 2, VerticalAlignment = VerticalAlignment.Center };
            mid.Children.Add(new TextBlock
            {
                Text = report.PlatformName,
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText
            });
            string filesDesc = report.ExpectedFiles.Count > 0
                ? $"{string.Join(", ", report.ExpectedFiles)} | {report.Summary}"
                : report.Summary;
            mid.Children.Add(new TextBlock
            {
                Text = filesDesc,
                FontSize = 10.5,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            rg.Children.Add(mid);
            Grid.SetColumn(mid, 1);

            var badge = BentoRomCard.CreateTagBadge(stText, stColor, false);
            badge.VerticalAlignment = VerticalAlignment.Center;
            rg.Children.Add(badge);
            Grid.SetColumn(badge, 2);

            row.Child = rg;
            col.Children.Add(row);
        }

        card.Child = col;
        return card;
    }



    private Border BuildRomFoldersCard(GrafxAppSettings s)

    {

        var card = new Border

        {

            Padding = new Thickness(12, 10),

            CornerRadius = new CornerRadius(10),

            Background = StormThemeBrushes.CardSurface,

            BorderBrush = StormThemeBrushes.SubtleBorder,

            BorderThickness = new Thickness(1)

        };

        var col = new StackPanel { Spacing = 8 };

        col.Children.Add(new TextBlock

        {

            Text = $"{GrafxLoc.T("RomFoldersDesc")} ({StormGrafxPaths.RomsDirectory})",

            FontSize = 11,

            Foreground = StormThemeBrushes.SecondaryText,

            TextWrapping = TextWrapping.Wrap

        });



        if (s.RomDirectories.Count == 0)

        {

            col.Children.Add(new TextBlock

            {

                Text = GrafxLoc.T("RomFoldersEmpty"),

                FontSize = 11.5,

                Foreground = StormThemeBrushes.SecondaryText

            });

        }

        else

        {

            foreach (string dir in s.RomDirectories.ToList())

            {

                string captured = dir;

                var row = new Border

                {

                    Padding = new Thickness(10, 6),

                    CornerRadius = new CornerRadius(8),

                    Background = StormThemeBrushes.RowSurface,

                    BorderBrush = StormThemeBrushes.SubtleBorder,

                    BorderThickness = new Thickness(1)

                };

                var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };

                rg.Children.Add(new TextBlock

                {

                    Text = captured,

                    FontSize = 11.5,

                    Foreground = StormThemeBrushes.PrimaryText,

                    VerticalAlignment = VerticalAlignment.Center,

                    TextTrimming = TextTrimming.CharacterEllipsis,

                    Margin = new Thickness(0, 0, 10, 0)

                });

                var removeBtn = new AuroraVolumetricButton

                {

                    Height = 28,

                    Padding = new Thickness(10, 0)

                };

                removeBtn.Content = new TextBlock

                {

                    Text = GrafxLoc.T("BtnRemoveFolder"),

                    FontSize = 11,

                    FontWeight = FontWeight.SemiBold,

                    Foreground = StormThemeBrushes.PrimaryText,

                    VerticalAlignment = VerticalAlignment.Center

                };

                removeBtn.Click += (_, _) =>

                {

                    s.RomDirectories.RemoveAll(d => string.Equals(d, captured, StringComparison.OrdinalIgnoreCase));

                    CommitSave();

                    _ = StormGrafxUiState.Instance.Library.RescanAsync(s.RomDirectories);

                    LoadTab(_activeTabIndex);

                };

                rg.Children.Add(removeBtn);

                Grid.SetColumn(removeBtn, 1);

                row.Child = rg;

                col.Children.Add(row);

            }

        }



        var actions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 0) };

        var addBtn = new AuroraVolumetricButton

        {

            Height = 32,

            Padding = new Thickness(12, 0),

            Margin = new Thickness(0, 0, 8, 4)

        };

        addBtn.Content = new TextBlock

        {

            Text = GrafxLoc.T("BtnAddFolder"),

            FontSize = 11.5,

            FontWeight = FontWeight.SemiBold,

            Foreground = StormThemeBrushes.PrimaryText,

            VerticalAlignment = VerticalAlignment.Center

        };

        addBtn.Click += async (_, _) =>

        {

            var top = TopLevel.GetTopLevel(this);

            if (top?.StorageProvider == null) return;

            var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions

            {

                Title = GrafxLoc.T("MenuScanFolder"),

                AllowMultiple = false

            });

            string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;

            if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))

            {

                if (!s.RomDirectories.Contains(folder, StringComparer.OrdinalIgnoreCase))

                {

                    s.RomDirectories.Add(folder);

                    CommitSave();

                    _ = StormGrafxUiState.Instance.Library.RescanAsync(s.RomDirectories);

                    LoadTab(_activeTabIndex);

                }

            }

        };

        actions.Children.Add(addBtn);



        var rescanBtn = new AuroraVolumetricButton

        {

            Height = 32,

            Padding = new Thickness(12, 0),

            Margin = new Thickness(0, 0, 0, 4)

        };

        rescanBtn.Content = new TextBlock

        {

            Text = GrafxLoc.T("MenuRescanLibrary"),

            FontSize = 11.5,

            FontWeight = FontWeight.SemiBold,

            Foreground = StormThemeBrushes.PrimaryText,

            VerticalAlignment = VerticalAlignment.Center

        };

        rescanBtn.Click += (_, _) =>

        {

            _ = StormGrafxUiState.Instance.Library.RescanAsync(s.RomDirectories);

            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("MenuRescanLibrary"));

        };

        actions.Children.Add(rescanBtn);

        col.Children.Add(actions);



        card.Child = col;

        return card;

    }



    private void BuildVideoTab(StackPanel p)

    {

        var s = StormGrafxUiState.Instance.Settings;



        var gpuCard = new Border

        {

            Padding = new Thickness(12, 9),

            Margin = new Thickness(0, 0, 0, 8),

            CornerRadius = new CornerRadius(10),

            Background = StormThemeBrushes.RowSurface,

            BorderBrush = StormThemeBrushes.SubtleBorder,

            BorderThickness = new Thickness(1)

        };

        var gpuRow = new StackPanel { Spacing = 6 };

        gpuRow.Children.Add(CreateCombo(
            GrafxLoc.T("GpuRendererLabel"),
            ["OpenGL", "Vulkan"],
            Math.Clamp(s.GraphicsBackend, 0, 1),
            i =>
            {
                s.GraphicsBackend = Math.Clamp(i, 0, 1);
                StormGrafxUiState.Instance.SaveSettings();
                StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("GpuRendererRestartHint"));
            }));

        var rendererTitle = new TextBlock

        {

            Text = $"{GrafxLoc.T("GpuRendererLabel")} {SkiaLcdViewportControl.ActiveRendererInfo}",

            FontSize = 12,

            FontWeight = FontWeight.SemiBold,

            Foreground = StormThemeBrushes.Accent,

            TextWrapping = TextWrapping.Wrap

        };

        _videoRendererTitle = rendererTitle;

        var gpuDetailedInfo = new TextBlock

        {

            Text = SkiaLcdViewportControl.DetailedGpuApiSummary,

            FontSize = 11,

            Foreground = StormThemeBrushes.PrimaryText,

            TextWrapping = TextWrapping.Wrap

        };

        _gpuDetailedInfoText = gpuDetailedInfo;

        var probe = new SkiaRendererProbeControl();

        gpuRow.Children.Add(rendererTitle);

        gpuRow.Children.Add(gpuDetailedInfo);

        gpuRow.Children.Add(new TextBlock

        {

            Text = $"{GrafxLoc.T("GpuMinReqLabel")} | {GrafxLoc.T("GpuRendererRestartHint")}",

            FontSize = 10.5,

            Foreground = StormThemeBrushes.SecondaryText,

            TextWrapping = TextWrapping.Wrap

        });

        gpuRow.Children.Add(probe);

        gpuCard.Child = gpuRow;

        p.Children.Add(gpuCard);



        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecVidScale")));

        int[] resScales = [1, 2, 3, 4, 5, 6, 7, 8, 12, 16];

        string[] resLabels =

        [

            GrafxLoc.T("SetScale1xLong"),

            "2x HD (480x320 / 320x288)",

            "3x Full HD (720x480 / 480x432)",

            "4x Ultra HD (960x640 / 640x576)",

            "5x",

            "6x",

            "7x",

            "8x",

            "12x",

            "16x"

        ];

        int currentScaleIdx = Array.IndexOf(resScales, s.ResolutionScale);

        if (currentScaleIdx < 0) currentScaleIdx = 0;

        p.Children.Add(CreateCombo(GrafxLoc.T("SetVidInternalScale"), resLabels, currentScaleIdx, i =>

        {

            s.ResolutionScale = resScales[Math.Clamp(i, 0, resScales.Length - 1)];

            if (s.ResolutionScale > 1 && s.UpscaleMode == StormUpscaleMode.None)

            {

                s.UpscaleMode = StormUpscaleMode.Xbrz;

            }

        }, reloadAfter: true));



        p.Children.Add(CreateCombo(GrafxLoc.T("UpscalingAlgorithmLabel"),
        [
            GrafxLoc.T("SetUpscalerNearestDesc"),
            GrafxLoc.T("SetUpscalerXbrzDesc"),
            GrafxLoc.T("SetUpscalerScale2xDesc"),
            GrafxLoc.T("SetUpscalerMmpxDesc"),
            GrafxLoc.T("SetUpscalerLcdDesc"),
            GrafxLoc.T("SetUpscalerCrtDesc"),
            GrafxLoc.T("SetUpscalerScale3xDesc"),
            GrafxLoc.T("SetUpscalerXbrz2xDesc"),
            GrafxLoc.T("SetUpscalerXbrz3xDesc"),
            GrafxLoc.T("SetUpscalerXbrz4xDesc"),
            GrafxLoc.T("SetUpscalerFsr1EasuDesc"),
            GrafxLoc.T("SetUpscalerFsr3SharpDesc")
        ], Math.Clamp((int)s.UpscaleMode, 0, 11), i =>

        {

            s.UpscaleMode = (StormUpscaleMode)i;

            if (s.UpscaleMode == StormUpscaleMode.None)

            {

                s.ResolutionScale = 1;

            }

            else if (s.ResolutionScale < 2)

            {

                s.ResolutionScale = 2;

            }

        }, reloadAfter: true));



        bool hcVideo = StormGrafxUiState.Instance.IsEmulationActive && StormGrafxUiState.Instance.Emulator.IsHardcoreMode;

        var ocSlider = CreateSlider(hcVideo ? GrafxLoc.T("SetCpuOverclockHardcore") : GrafxLoc.T("SetCpuOverclockLabel"), 50, 400, hcVideo ? 100 : s.CpuOverclockPct, "%", v =>

        {

            if (!hcVideo) s.CpuOverclockPct = Math.Clamp((int)v, 50, 400);

        }, v => Math.Clamp(Math.Round(v / 25.0) * 25.0, 50, 400));

        if (hcVideo)

        {

            ocSlider.IsEnabled = false;

            ocSlider.Opacity = 0.5;

        }

        p.Children.Add(ocSlider);

        p.Children.Add(CreateCombo(GrafxLoc.T("SetFrameSkipLabel"), [GrafxLoc.T("SetFrameSkip0"), GrafxLoc.T("SetFrameSkip1"), GrafxLoc.T("SetFrameSkip2"), GrafxLoc.T("SetFrameSkip3"), GrafxLoc.T("SetFrameSkip4")], Math.Clamp(s.FrameSkip, 0, 4), i => s.FrameSkip = i));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetShowFpsOverlayChk"), s.ShowFpsOverlay, v => s.ShowFpsOverlay = v));



        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecVidColor")));
        p.Children.Add(CreateCombo(GrafxLoc.T("SetColorModesLabel"),
        [
            GrafxLoc.T("SetColorOff"),
            GrafxLoc.T("SetColorPceRgb"),
            GrafxLoc.T("SetColorTg16Composite"),
            GrafxLoc.T("SetColorTeLcd"),
            GrafxLoc.T("SetColorPc98Crt"),
            GrafxLoc.T("SetColorPc6001Green"),
            GrafxLoc.T("SetColorModernBoost"),
            GrafxLoc.T("SetColorPc98Amber")
        ], Math.Clamp((int)s.ColorCorrectionMode, 0, 7), i => s.ColorCorrectionMode = (StormColorCorrectionMode)i));

        bool isLiteProfile = s.OptimizationProfile == StormOptimizationProfile.Lite;
        if (isLiteProfile)
        {
            s.FrameGeneration = false;
            if (s.VideoFilter == StormVideoFilter.Fsr3)
            {
                s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var plat in GrafxAppSettings.AllNecPlatforms)
                {
                    var ov = s.GetOverlayProfileForPlatform(plat);
                    if (ov.VideoFilter == StormVideoFilter.Fsr3) ov.VideoFilter = StormVideoFilter.Bilinear;
                }
            }
        }

        string activeShaderPath = GetActiveRetroArchShaderPath(s);
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath) || s.CustomShaderPasses.Count > 0;
        bool isFsrFilter = s.VideoFilter is StormVideoFilter.Fsr1 or StormVideoFilter.Fsr3;
        bool canTuneFsr = isFsrFilter && !hasCustomShader;

        p.Children.Add(BuildVideoInterlockBanner(s, isLiteProfile, hasCustomShader && string.IsNullOrWhiteSpace(activeShaderPath) ? "custom_chain" : activeShaderPath, canTuneFsr, out var interlockBannerText));

        string fsr3OptionLabel = isLiteProfile
            ? $"{GrafxLoc.T("FilterFsr3")} [{GrafxLoc.T("FsrInterlockLockedTag")}]"
            : GrafxLoc.T("FilterFsr3");

        p.Children.Add(CreateCombo(GrafxLoc.T("SetVideoFilterLabel"),
        [
            GrafxLoc.T("FilterNearest"),
            GrafxLoc.T("FilterBilinear"),
            GrafxLoc.T("FilterCrtScanlines"),
            GrafxLoc.T("FilterLcdGrid"),
            GrafxLoc.T("FilterRgbSubpixel"),
            GrafxLoc.T("FilterXbrzLite"),
            GrafxLoc.T("FilterSharpBilinear"),
            GrafxLoc.T("FilterFsr1"),
            fsr3OptionLabel
        ], (int)s.VideoFilter, i =>
        {
            var filter = (StormVideoFilter)i;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filter == StormVideoFilter.Fsr3)
            {
                filter = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filter;
            foreach (var plat in GrafxAppSettings.AllNecPlatforms)
            {
                s.GetOverlayProfileForPlatform(plat).VideoFilter = filter;
            }
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }, reloadAfter: true));



        if (isLiteProfile)

        {

            p.Children.Add(new TextBlock

            {

                Text = _fsr3BlockedNotice ? GrafxLoc.T("FsrInterlockFsr3RejectedMsg") : GrafxLoc.T("FsrInterlockFsr3LockHint"),

                FontSize = 10.5,

                FontWeight = _fsr3BlockedNotice ? FontWeight.SemiBold : FontWeight.Normal,

                Foreground = GetWarningTextBrush(),

                TextWrapping = TextWrapping.Wrap,

                Margin = new Thickness(4, 0, 0, 4)

            });

        }



        var fsrQualityDesc = new TextBlock

        {

            Text = GrafxLoc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 5)}Desc"),

            FontSize = 10.5,

            Foreground = StormThemeBrushes.SecondaryText,

            TextWrapping = TextWrapping.Wrap,

            Margin = new Thickness(4, 0, 0, 4)

        };

        var fsrQualityRow = CreateCombo(GrafxLoc.T("FsrQualityLabel"),
        [
            GrafxLoc.T("FsrQuality0"),
            GrafxLoc.T("FsrQuality1"),
            GrafxLoc.T("FsrQuality2"),
            GrafxLoc.T("FsrQuality3"),
            GrafxLoc.T("FsrQuality4"),
            GrafxLoc.T("FsrQuality5")
        ], Math.Clamp(s.FsrQualityMode, 0, 5), i =>

        {

            s.FsrQualityMode = i;

            fsrQualityDesc.Text = GrafxLoc.T($"FsrQuality{Math.Clamp(i, 0, 5)}Desc");

            if (canTuneFsr && interlockBannerText != null)

            {

                interlockBannerText.Text = FormatActiveFsrBanner(s);

            }

        });

        fsrQualityRow.IsEnabled = canTuneFsr;

        fsrQualityRow.Opacity = canTuneFsr ? 1.0 : 0.48;

        fsrQualityDesc.Opacity = canTuneFsr ? 1.0 : 0.48;

        p.Children.Add(fsrQualityRow);

        p.Children.Add(fsrQualityDesc);



        var fsrSharpnessRow = CreateSlider(GrafxLoc.T("FsrSharpnessLabel"), 0, 100, s.FsrSharpness, "%", v =>

        {

            s.FsrSharpness = Math.Clamp((int)Math.Round(v), 0, 100);

            if (canTuneFsr && interlockBannerText != null)

            {

                interlockBannerText.Text = FormatActiveFsrBanner(s);

            }

        });

        fsrSharpnessRow.IsEnabled = canTuneFsr;

        fsrSharpnessRow.Opacity = canTuneFsr ? 1.0 : 0.48;

        p.Children.Add(fsrSharpnessRow);



        if (!canTuneFsr)

        {

            p.Children.Add(new TextBlock

            {

                Text = hasCustomShader ? GrafxLoc.T("FsrInterlockControlsShaderDisabled") : GrafxLoc.T("FsrInterlockRequiresFsrHint"),

                FontSize = 10.5,

                Foreground = hasCustomShader ? GetWarningTextBrush() : StormThemeBrushes.SecondaryText,

                TextWrapping = TextWrapping.Wrap,

                Margin = new Thickness(4, 0, 0, 4)

            });

        }



        var fgCheck = CreateCheck(GrafxLoc.T("FrameGenToggle"), !isLiteProfile && s.FrameGeneration, v =>

        {

            if (s.OptimizationProfile == StormOptimizationProfile.Lite)

            {

                s.FrameGeneration = false;

                return;

            }

            s.FrameGeneration = v;

            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();

            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);

        });

        fgCheck.IsEnabled = !isLiteProfile;

        fgCheck.Opacity = isLiteProfile ? 0.5 : 1.0;

        p.Children.Add(fgCheck);

        if (isLiteProfile)

        {

            p.Children.Add(new TextBlock

            {

                Text = GrafxLoc.T("FsrInterlockFrameGenLockReason"),

                FontSize = 10.5,

                FontWeight = FontWeight.SemiBold,

                Foreground = GetWarningTextBrush(),

                TextWrapping = TextWrapping.Wrap,

                Margin = new Thickness(24, 0, 0, 2)

            });

        }

        p.Children.Add(new TextBlock

        {

            Text = GrafxLoc.T("FrameGenNote"),

            FontSize = 10.5,

            Foreground = StormThemeBrushes.SecondaryText,

            TextWrapping = TextWrapping.Wrap,

            Margin = new Thickness(24, 0, 0, 6)

        });

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("Depth3dSection")));

        p.Children.Add(CreateCombo(
            GrafxLoc.T("Depth3dModeLabel"),
            [
                GrafxLoc.T("Depth3dMode0"),
                GrafxLoc.T("Depth3dMode1"),
                GrafxLoc.T("Depth3dMode2"),
                GrafxLoc.T("Depth3dMode3")
            ],
            Math.Clamp(s.Depth3dMode, 0, 3),
            i =>
            {
                s.Depth3dMode = Math.Clamp(i, 0, 3);
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            },
            reloadAfter: true));

        var depthStrengthValues = new[] { 25, 50, 75, 100 };
        int curDepthStrengthIdx = Array.IndexOf(depthStrengthValues, s.Depth3dStrength);
        if (curDepthStrengthIdx < 0) curDepthStrengthIdx = 1;
        var depthStrengthRow = CreateCombo(
            GrafxLoc.T("Depth3dStrengthLabel"),
            ["25%", "50%", "75%", "100%"],
            curDepthStrengthIdx,
            i =>
            {
                s.Depth3dStrength = depthStrengthValues[Math.Clamp(i, 0, 3)];
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            });
        depthStrengthRow.IsEnabled = s.Depth3dMode != 0;
        depthStrengthRow.Opacity = s.Depth3dMode != 0 ? 1.0 : 0.48;
        p.Children.Add(depthStrengthRow);



        p.Children.Add(CreateCombo(GrafxLoc.T("SetAspectModeLabel"), [GrafxLoc.T("SetAspectKeep"), GrafxLoc.T("SetAspectInt"), GrafxLoc.T("SetAspectStretch")], (int)s.ScaleMode, i =>

        {

            s.ScaleMode = (GrafxScaleMode)i;

            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();

        }));



        p.Children.Add(CreateSlider(GrafxLoc.T("SetGhostingCheck"), 0, 100, s.LcdGhosting, "%", v => s.LcdGhosting = (int)v));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetBoot3dCheck"), s.Show3DBootSplash, v => s.Show3DBootSplash = v));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetScreenViewLocked"), s.ScreenViewLocked, v => s.ScreenViewLocked = v));

        bool isRuTv = string.Equals(GrafxLoc.CurrentLanguage, "ru", StringComparison.OrdinalIgnoreCase);
        var tvModes = StormTvCalibrationModeHelper.AllModes;
        int tvSelIdx = Math.Max(0, Array.IndexOf(tvModes, StormTvCalibrationModeHelper.FromId(s.TvCalibrationMode)));
        p.Children.Add(CreateCombo(
            GrafxLoc.T("TvCalibLabelColon"),
            tvModes.Select(m => StormTvCalibrationModeHelper.GetDisplayName(m, isRuTv)).ToArray(),
            tvSelIdx,
            idx =>
            {
                var chosen = tvModes[Math.Clamp(idx, 0, tvModes.Length - 1)];
                s.TvCalibrationMode = StormTvCalibrationModeHelper.ToId(chosen);
                if (chosen == StormTvCalibrationMode.Off) s.TvCalibrationAsBackground = false;
                StormGrafxUiState.Instance.SaveSettings();
            }));
        p.Children.Add(CreateCheck(
            GrafxLoc.T("TvCalibUseAsBg"),
            s.TvCalibrationAsBackground,
            v =>
            {
                s.TvCalibrationAsBackground = v;
                if (v && StormTvCalibrationModeHelper.FromId(s.TvCalibrationMode) == StormTvCalibrationMode.Off)
                {
                    s.TvCalibrationMode = "white_snow";
                }
                StormGrafxUiState.Instance.SaveSettings();
            }));
        var tvOpenBtn = new Button { Content = GrafxLoc.T("TvCalibOpenViewer"), Padding = new Thickness(12, 6), HorizontalAlignment = HorizontalAlignment.Left };
        tvOpenBtn.Click += (_, _) =>
        {
            var win = new Window
            {
                Title = GrafxLoc.T("TvCalibTitle"),
                Width = 960,
                Height = 720,
                WindowStartupLocation = WindowStartupLocation.CenterOwner,
                WindowState = WindowState.FullScreen,
            };
            win.Content = StormTvCalibrationControl.BuildFullscreenViewer(
                s.TvCalibrationMode,
                s.TvCalibrationAsBackground,
                isRuTv,
                m => { s.TvCalibrationMode = StormTvCalibrationModeHelper.ToId(m); StormGrafxUiState.Instance.SaveSettings(); },
                (m, en) =>
                {
                    s.TvCalibrationMode = StormTvCalibrationModeHelper.ToId(m);
                    s.TvCalibrationAsBackground = en;
                    StormGrafxUiState.Instance.SaveSettings();
                },
                () => win.Close());
            if (TopLevel.GetTopLevel(this) is Window owner) win.ShowDialog(owner);
            else win.Show();
        };
        p.Children.Add(tvOpenBtn);

        var shaderPlat = StormGrafxUiState.Instance.IsEmulationActive && StormGrafxUiState.Instance.Emulator.ActivePlatform != StormPlatform.None
            ? StormGrafxUiState.Instance.Emulator.ActivePlatform
            : _selectedSkinPlatform;
        p.Children.Add(RetroArchShaderEditorPanel.Build(shaderPlat, this, compactMode: false, ReloadActiveTabPreservingScroll));
    }

    private static string GetActiveRetroArchShaderPath(GrafxAppSettings s)
    {
        if (StormGrafxUiState.Instance.IsEmulationActive && StormGrafxUiState.Instance.Emulator.ActivePlatform != StormPlatform.None)
        {
            return s.GetOverlayProfileForPlatform(StormGrafxUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath ?? string.Empty;
        }
        foreach (var plat in GrafxAppSettings.AllNecPlatforms)
        {
            string path = s.GetOverlayProfileForPlatform(plat).RetroArchShaderPath ?? string.Empty;
            if (!string.IsNullOrWhiteSpace(path)) return path;
        }
        return string.Empty;
    }



    private static string FormatActiveFsrBanner(GrafxAppSettings s)

    {

        string baseText = s.VideoFilter == StormVideoFilter.Fsr3

            ? GrafxLoc.T("FsrInterlockActiveFsr3")

            : GrafxLoc.T("FsrInterlockActiveFsr1");

        string qualityLabel = GrafxLoc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 5)}");

        string summary = $"{baseText} | {qualityLabel} | {s.FsrSharpness}%";

        return s.FrameGeneration

            ? $"{summary} + {GrafxLoc.T("FsrInterlockFrameGenActive")}"

            : summary;

    }



    private Border BuildVideoInterlockBanner(GrafxAppSettings s, bool isLiteProfile, string activeShaderPath, bool canTuneFsr, out TextBlock? bannerText)

    {

        bannerText = null;

        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);

        Color borderColor;

        Color bgColor;

        IBrush textBrush;

        string message;

        string? actionLabel = null;

        Action? actionCallback = null;



        if (isLiteProfile)

        {

            borderColor = Color.Parse("#F59E0B");

            bgColor = Color.FromArgb(42, 245, 158, 11);

            textBrush = GetWarningTextBrush();

            message = GrafxLoc.T("FsrInterlockLiteBanner");

            actionLabel = GrafxLoc.T("FsrInterlockSwitchBalancedBtn");

            actionCallback = () =>

            {

                s.OptimizationProfile = StormOptimizationProfile.Balanced;

                s.RewindEnabled = true;

                _fsr3BlockedNotice = false;

                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();

                CommitSave();

                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);

            };

        }

        else if (hasCustomShader)

        {

            borderColor = Color.Parse("#F59E0B");

            bgColor = Color.FromArgb(42, 245, 158, 11);

            textBrush = GetWarningTextBrush();

            message = string.Format(GrafxLoc.T("FsrInterlockShaderBanner"), Path.GetFileName(activeShaderPath));

            actionLabel = GrafxLoc.T("FsrInterlockResetShaderBtn");

            actionCallback = () =>

            {

                if (StormGrafxUiState.Instance.IsEmulationActive && StormGrafxUiState.Instance.Emulator.ActivePlatform != StormPlatform.None)
                {
                    s.GetOverlayProfileForPlatform(StormGrafxUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath = string.Empty;
                }
                else
                {
                    foreach (var plat in GrafxAppSettings.AllNecPlatforms)
                    {
                        s.GetOverlayProfileForPlatform(plat).RetroArchShaderPath = string.Empty;
                    }
                }

                s.CustomShaderPasses.Clear();
                RetroArchSkslEngine.Instance.InvalidateCache();
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();

                CommitSave();

                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);

            };

        }

        else if (canTuneFsr)

        {

            borderColor = Color.Parse("#10B981");

            bgColor = Color.FromArgb(40, 16, 185, 129);

            textBrush = GetSuccessTextBrush();

            message = FormatActiveFsrBanner(s);

        }

        else

        {

            return new Border

            {

                Padding = new Thickness(12, 8),

                Margin = new Thickness(0, 2, 0, 4),

                CornerRadius = new CornerRadius(8),

                Background = StormThemeBrushes.RowSurface,

                BorderBrush = StormThemeBrushes.SubtleBorder,

                BorderThickness = new Thickness(1),

                Child = new TextBlock

                {

                    Text = GrafxLoc.T("FsrInterlockSelectFsrHint"),

                    FontSize = 11,

                    Foreground = StormThemeBrushes.SecondaryText,

                    TextWrapping = TextWrapping.Wrap

                }

            };

        }



        var rowPanel = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12 };

        bannerText = new TextBlock

        {

            Text = message,

            FontSize = 11.5,

            FontWeight = FontWeight.SemiBold,

            Foreground = textBrush,

            TextWrapping = TextWrapping.Wrap,

            VerticalAlignment = VerticalAlignment.Center

        };

        rowPanel.Children.Add(bannerText);

        if (!string.IsNullOrEmpty(actionLabel) && actionCallback != null)

        {

            var btn = new AuroraVolumetricButton

            {

                Height = 30,

                Padding = new Thickness(12, 0),

                VerticalAlignment = VerticalAlignment.Center

            };

            btn.Content = new TextBlock

            {

                Text = actionLabel,

                FontSize = 11,

                FontWeight = FontWeight.SemiBold,

                Foreground = StormThemeBrushes.PrimaryText,

                VerticalAlignment = VerticalAlignment.Center

            };

            btn.Click += (_, _) => actionCallback();

            rowPanel.Children.Add(btn);

            Grid.SetColumn(btn, 1);

        }



        return new Border

        {

            Padding = new Thickness(12, 8),

            Margin = new Thickness(0, 2, 0, 4),

            CornerRadius = new CornerRadius(10),

            Background = new SolidColorBrush(bgColor),

            BorderBrush = new SolidColorBrush(borderColor),

            BorderThickness = new Thickness(1),

            Child = rowPanel

        };

    }



    private void BuildCoversBadgesTab(StackPanel p)

    {

        var s = StormGrafxUiState.Instance.Settings;

        var lib = StormGrafxUiState.Instance.Library;



        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SecCoversTitle")));

        p.Children.Add(CreateCheck(GrafxLoc.T("OptLibretroCovers"), s.ShowLibretroCovers, v =>

        {

            s.ShowLibretroCovers = v;

            s.AutoFetchCovers = v;

            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);

            if (v) _ = lib.PreloadAllMissingCoversAsync(s);

        }));

        p.Children.Add(CreateCheck(GrafxLoc.T("OptRaCovers"), s.ShowRaCovers, v =>

        {

            s.ShowRaCovers = v;

            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);

            if (v) _ = lib.PreloadAllMissingCoversAsync(s);

        }));



        var covActions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 4) };

        var fetchBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 10, 4) };

        fetchBtn.Content = new TextBlock { Text = GrafxLoc.T("BtnFetchCoversNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };

        fetchBtn.Click += (_, _) =>

        {

            if (!s.ShowLibretroCovers && !s.ShowRaCovers)

            {

                s.ShowLibretroCovers = true;

                s.AutoFetchCovers = true;

            }

            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);

            CommitSave();

            _ = lib.PreloadAllMissingCoversAsync(s);

            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("SetDownloadingCovers"));

            LoadTab(_activeTabIndex);

        };

        covActions.Children.Add(fetchBtn);



        var clearBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 4) };

        clearBtn.Content = new TextBlock { Text = GrafxLoc.T("BtnClearCoverCache"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };

        clearBtn.Click += (_, _) =>

        {

            int removed = lib.ClearCoverCache();

            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.Format("SetCoverCacheClearedFmt", removed));

            CommitSave();

        };

        covActions.Children.Add(clearBtn);

        p.Children.Add(covActions);



        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SecBadgesTitle")));

        p.Children.Add(CreateCheck(GrafxLoc.T("OptPlatformBadge"), s.ShowPlatformBadge, v => s.ShowPlatformBadge = v));

        p.Children.Add(CreateCheck(GrafxLoc.T("OptRegionBadge"), s.ShowRegionBadge, v => s.ShowRegionBadge = v));

        p.Children.Add(CreateCheck(GrafxLoc.T("OptHardwareBadges"), s.ShowHardwareBadges, v => s.ShowHardwareBadges = v));

        p.Children.Add(CreateCheck(GrafxLoc.T("OptRaBadge"), s.ShowRaBadge, v => s.ShowRaBadge = v));

    }



    private void BuildMultiplayerTab(StackPanel p)
    {
        var s = StormGrafxUiState.Instance.Settings;
        var emu = StormGrafxUiState.Instance.Emulator;

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("MpSectionTitle")));
        p.Children.Add(new Border
        {
            Padding = new Thickness(12, 9),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = new TextBlock
            {
                Text = GrafxLoc.T("MpUiBannerDesc"),
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            }
        });

        p.Children.Add(CreateCheck(GrafxLoc.T("SetHwSixButtonPad"), s.SixButtonPad, v => s.SixButtonPad = v));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetArcadeCardCheck"), s.ArcadeCardEnabled, v => s.ArcadeCardEnabled = v));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetRtcSync"), s.NecKeyboardPassThrough, v => s.NecKeyboardPassThrough = v));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetShowTouchControls"), s.ShowTouchControls, v => { s.ShowTouchControls = v; StormGrafxUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetHideTouchOnGamepad"), s.HideTouchOnGamepad, v => { s.HideTouchOnGamepad = v; StormGrafxUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCombo(GrafxLoc.T("SetFastForwardMode"), [GrafxLoc.T("FastForwardHold"), GrafxLoc.T("FastForwardToggle")],
            string.Equals(s.FastForwardMode, "toggle", StringComparison.OrdinalIgnoreCase) ? 1 : 0,
            i => s.FastForwardMode = i == 1 ? "toggle" : "hold"));
        p.Children.Add(CreateCheck(GrafxLoc.T("NecMouseCaptureLabel"), s.MouseCaptureEnabled, v => s.MouseCaptureEnabled = v));
            p.Children.Add(CreateCheck(GrafxLoc.T("SetTouchMouseCrosshair"), s.ShowTouchMouseCrosshair, v => s.ShowTouchMouseCrosshair = v));

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("MediaSwapTitle")));
        for (int slotIdx = 0; slotIdx < 4; slotIdx++)
        {
            int slot = slotIdx;
            var slotRow = new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto,Auto"), ColumnSpacing = 8 };
            rg.Children.Add(new TextBlock
            {
                Text = GrafxLoc.Format("SlotNumberFmt", slot + 1),
                FontSize = 11.5,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            });

            string cur = string.IsNullOrWhiteSpace(_mediaSlotPaths[slot])
                ? GrafxLoc.T("SlotEmptyLabel")
                : Path.GetFileName(_mediaSlotPaths[slot]);
            var pathLbl = new TextBlock
            {
                Text = cur,
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                VerticalAlignment = VerticalAlignment.Center,
                TextTrimming = TextTrimming.CharacterEllipsis
            };
            rg.Children.Add(pathLbl);
            Grid.SetColumn(pathLbl, 1);

            var pickBtn = new AuroraVolumetricButton { Height = 28, Padding = new Thickness(10, 0) };
            pickBtn.Content = new TextBlock { Text = GrafxLoc.T("BtnBrowse"), FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
            pickBtn.Click += async (_, _) =>
            {
                var top = TopLevel.GetTopLevel(this);
                if (top?.StorageProvider == null) return;
                var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
                {
                    Title = GrafxLoc.T("MediaSwapTitle"),
                    AllowMultiple = false,
                    FileTypeFilter =
                    [
                        new FilePickerFileType(GrafxLoc.T("DialogRomFilterName"))
                        {
                            Patterns = ["*.cue", "*.chd", "*.iso", "*.ccd", "*.d88", "*.fdi", "*.hdm", "*.p6", "*.cas", "*.t88", "*.zip", "*.7z"]
                        },
                        FilePickerFileTypes.All
                    ]
                });
                string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
                if (!string.IsNullOrWhiteSpace(path))
                {
                    _mediaSlotPaths[slot] = path;
                    bool ok = emu.SwapMedia(slot, path);
                    _mediaSwapFeedback = ok
                        ? GrafxLoc.Format("CoreMediaSwappedFmt", slot + 1, Path.GetFileName(path))
                        : GrafxLoc.Format("CoreMediaSwapFailedFmt", slot + 1);
                    ReloadActiveTabPreservingScroll();
                }
            };
            rg.Children.Add(pickBtn);
            Grid.SetColumn(pickBtn, 2);

            var ejectBtn = new AuroraVolumetricButton { Height = 28, Padding = new Thickness(10, 0) };
            ejectBtn.Content = new TextBlock { Text = GrafxLoc.T("ActionClose"), FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
            ejectBtn.Click += (_, _) =>
            {
                _mediaSlotPaths[slot] = string.Empty;
                emu.SwapMedia(slot, null);
                _mediaSwapFeedback = GrafxLoc.Format("CoreMediaEjectedFmt", slot + 1);
                ReloadActiveTabPreservingScroll();
            };
            rg.Children.Add(ejectBtn);
            Grid.SetColumn(ejectBtn, 3);

            slotRow.Child = rg;
            p.Children.Add(slotRow);
        }

        if (!string.IsNullOrWhiteSpace(_mediaSwapFeedback))
        {
            p.Children.Add(new TextBlock
            {
                Text = _mediaSwapFeedback,
                FontSize = 11,
                Foreground = StormThemeBrushes.AccentSecondary,
                TextWrapping = TextWrapping.Wrap
            });
        }
    }

    private void BuildAudioTab(StackPanel p)
    {
        var s = StormGrafxUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("AudSecDsp")));
        p.Children.Add(CreateCombo(GrafxLoc.T("AudHpLabel"), [GrafxLoc.T("AudHpOff"), GrafxLoc.T("AudHpAcc"), GrafxLoc.T("AudHpDc")], (int)s.AudioHighpassMode, i => s.AudioHighpassMode = (StormAudioHighpassMode)i));
        p.Children.Add(CreateCombo(GrafxLoc.T("AudInterpLabel"), [GrafxLoc.T("AudInterpNear"), GrafxLoc.T("AudInterpLin"), GrafxLoc.T("AudInterpHerm")], (int)s.AudioInterpMode, i => s.AudioInterpMode = (StormAudioInterpMode)i));
        p.Children.Add(CreateCheck(GrafxLoc.T("AudDrcLabel"), s.DynamicRateControl, v => s.DynamicRateControl = v));
        p.Children.Add(CreateSlider("DRC Max Skew:", 0.002, 0.050, s.DrcMaxSkew, "", v => s.DrcMaxSkew = (float)v));
        p.Children.Add(CreateCheck(GrafxLoc.T("AudMuteLabel"), s.AudioMuted, v => s.AudioMuted = v));
        p.Children.Add(CreateSlider(GrafxLoc.T("AudMasterVolLabel"), 0.0, 2.0, s.MasterVolume, "x", v => s.MasterVolume = (float)v));

        bool isRuAud = string.Equals(GrafxLoc.CurrentLanguage, "ru", StringComparison.OrdinalIgnoreCase);
        var panoValText = new TextBlock
        {
            Text = s.AudioStereoPanorama <= 0 ? GrafxLoc.T("TvCalibOff") : $"{s.AudioStereoPanorama} / 12",
            FontSize = 12,
            VerticalAlignment = VerticalAlignment.Center,
            MinWidth = 78,
            Foreground = StormThemeBrushes.PrimaryText,
        };
        var panoSlider = new Slider
        {
            Minimum = 0,
            Maximum = 12,
            Value = Math.Clamp(s.AudioStereoPanorama, 0, 12),
            TickFrequency = 1,
            IsSnapToTickEnabled = true,
            VerticalAlignment = VerticalAlignment.Center,
        };
        panoSlider.PropertyChanged += (_, ev) =>
        {
            if (ev.Property == Slider.ValueProperty)
            {
                int lv = Math.Clamp((int)Math.Round(panoSlider.Value), 0, 12);
                s.AudioStereoPanorama = lv;
                panoValText.Text = lv <= 0 ? GrafxLoc.T("TvCalibOff") : $"{lv} / 12";
                StormGrafxUiState.Instance.SaveSettings();
                StormGrafxUiState.Instance.Emulator.ApplySettings(s);
            }
        };
        var panoRow = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"), Margin = new Thickness(0, 2, 0, 2) };
        var panoLbl = new TextBlock { Text = GrafxLoc.T("AudStereoPanoramaColon"), FontSize = 12, VerticalAlignment = VerticalAlignment.Center, Foreground = StormThemeBrushes.PrimaryText, Margin = new Thickness(0, 0, 12, 0) };
        Grid.SetColumn(panoSlider, 1);
        Grid.SetColumn(panoValText, 2);
        panoValText.Margin = new Thickness(12, 0, 0, 0);
        panoRow.Children.Add(panoLbl);
        panoRow.Children.Add(panoSlider);
        panoRow.Children.Add(panoValText);
        p.Children.Add(panoRow);

        string[] chLabels = [GrafxLoc.T("AudCh1"), GrafxLoc.T("AudCh2"), GrafxLoc.T("AudCh3"), GrafxLoc.T("AudCh4"), GrafxLoc.T("AudCh5"), GrafxLoc.T("AudCh6")];
        var chCard = new Border
        {
            Padding = new Thickness(12, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = new TextBlock
            {
                Text = string.Join(" | ", chLabels),
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            }
        };
        p.Children.Add(chCard);

        p.Children.Add(CreateCheck(GrafxLoc.T("AudUiSoundsLabel"), s.UiTactileAudioEnabled, v =>
        {
            s.UiTactileAudioEnabled = v;
            AuroraTactileFeedbackService.Instance.Enabled = v;
        }));
    }

    private static string GetLocalizedSkinName(NecConsoleSkin skin)
    {
        if (skin == NecConsoleSkin.None) return GrafxLoc.T("SkinNoneLabel");
        string key = "Skin" + skin;
        string loc = GrafxLoc.T(key);
        return string.Equals(loc, key, StringComparison.Ordinal) ? skin.ToString() : loc;
    }

    private void BuildSkinsSummaryTab(StackPanel p)
    {
        var s = StormGrafxUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecSkins")));

        bool shellEnabled = s.Enable3dConsoleShell;
        var shellToggleStack = new StackPanel { Spacing = 4 };
        shellToggleStack.Children.Add(CreateCheck(GrafxLoc.T("SetEnable3dShell"), shellEnabled, v =>
        {
            s.Set3dConsoleShellEnabled(v, _selectedSkinPlatform);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        }));
        shellToggleStack.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("SetEnable3dShellSub"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(30, 0, 0, 2)
        });
        p.Children.Add(new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = shellEnabled ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = shellToggleStack
        });

        // 13 NEC System Selector Dropdown (with platform icons on the left)
        var necPlatforms = GrafxAppSettings.AllNecPlatforms;
        int curPlatIdx = Math.Max(0, Array.IndexOf(necPlatforms, _selectedSkinPlatform));
        p.Children.Add(CreateIconCombo(
            GrafxLoc.T("SetNecSystemHintLabel"),
            necPlatforms.Select(pl => new DropdownOptionItem(
                GrafxRomRecord.GetPlatformFullName(pl),
                StormDropdownIcons.ForPlatform(pl))).ToArray(),
            curPlatIdx,
            i =>
            {
                _selectedSkinPlatform = necPlatforms[Math.Clamp(i, 0, necPlatforms.Length - 1)];
            },
            reloadAfter: true));

        // Artistic NEC Bezels sub-selector with thumbnails + Import PNG/CFG
        p.Children.Add(new Border
        {
            Padding = new Thickness(12, 10),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = ArtisticBezelSelectorPanel.Build(_selectedSkinPlatform, this, compactMode: false, ReloadActiveTabPreservingScroll)
        });

        // Selected NEC system: all 24 NEC skins + None
        var allSkins = Enum.GetValues<NecConsoleSkin>();
        var skinNames = allSkins.Select(GetLocalizedSkinName).ToArray();
        var curSkin = s.GetEffectiveSkinForPlatform(_selectedSkinPlatform);
        int curSkinIdx = Math.Max(0, Array.IndexOf(allSkins, curSkin));

        var skinComboRow = CreateCombo(
            GrafxLoc.Format("SetSkinPlatformSkinsFmt", GrafxRomRecord.GetPlatformFullName(_selectedSkinPlatform)),
            skinNames,
            curSkinIdx,
            i =>
            {
                s.SetSkinForPlatform(_selectedSkinPlatform, allSkins[Math.Clamp(i, 0, allSkins.Length - 1)]);
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            },
            reloadAfter: true);
        skinComboRow.IsEnabled = shellEnabled;
        skinComboRow.Opacity = shellEnabled ? 1.0 : 0.45;
        p.Children.Add(skinComboRow);

        var brightnessSlider = CreateSlider(
            GrafxLoc.Format("SetSkinBrightnessFmt", GrafxRomRecord.GetPlatformFullName(_selectedSkinPlatform)),
            30,
            100,
            s.GetSkinDimmingForPlatform(_selectedSkinPlatform),
            "%",
            v =>
            {
                s.SetSkinDimmingForPlatform(_selectedSkinPlatform, (int)Math.Round(v));
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            });
        brightnessSlider.IsEnabled = shellEnabled;
        brightnessSlider.Opacity = shellEnabled ? 1.0 : 0.45;
        p.Children.Add(brightnessSlider);

        var nightDimCheck = CreateCheck(GrafxLoc.T("SetSkinDimLabel"), s.SkinNightDimming, v =>
        {
            s.SkinNightDimming = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        });
        nightDimCheck.IsEnabled = shellEnabled;
        nightDimCheck.Opacity = shellEnabled ? 1.0 : 0.45;
        p.Children.Add(nightDimCheck);

        // Summary grid of all 11 NEC systems
        var summaryCard = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var sumStack = new StackPanel { Spacing = 4 };
        foreach (var plat in GrafxAppSettings.AllNecPlatforms)
        {
            var row = new Grid { ColumnDefinitions = new ColumnDefinitions("180,*"), ColumnSpacing = 10, Margin = new Thickness(0, 1) };
            row.Children.Add(new TextBlock
            {
                Text = GrafxRomRecord.GetPlatformFullName(plat),
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap,
                VerticalAlignment = VerticalAlignment.Center
            });
            string platBezel = s.GetEffectiveImageBezelForPlatform(plat);
            string skinSummary = !shellEnabled
                ? GrafxLoc.T("SkinDisabledLabel")
                : !string.IsNullOrEmpty(platBezel)
                    ? GrafxLoc.Format("SetSkinSummaryBezelFmt", BezelCatalogService.Instance.FindBezel(platBezel)?.Title ?? GrafxLoc.T("BezelFallbackLabel"))
                    : GetLocalizedSkinName(s.GetEffectiveSkinForPlatform(plat));
            var valTb = new TextBlock
            {
                Text = skinSummary,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = !shellEnabled
                    ? StormThemeBrushes.SecondaryText
                    : (plat == _selectedSkinPlatform ? StormThemeBrushes.Accent : StormThemeBrushes.PrimaryText),
                TextWrapping = TextWrapping.Wrap,
                VerticalAlignment = VerticalAlignment.Center
            };
            row.Children.Add(valTb);
            Grid.SetColumn(valTb, 1);
            sumStack.Children.Add(row);
        }
        summaryCard.Child = sumStack;
        p.Children.Add(summaryCard);

        double[] uiScales = [0.0, 0.75, 0.85, 1.0, 1.15, 1.25, 1.5, 1.75];
        int scaleIdx = Array.FindIndex(uiScales, v => Math.Abs(v - s.UiScaleFactor) < 0.03);
        if (scaleIdx < 0) scaleIdx = 0;
        p.Children.Add(CreateCombo(
            GrafxLoc.T("UiScaleLabel"),
            [GrafxLoc.T("SetHwAuto"), "75%", "85%", "100%", "115%", "125%", "150%", "175%"],
            scaleIdx,
            i =>
            {
                s.UiScaleFactor = uiScales[Math.Clamp(i, 0, uiScales.Length - 1)];
                StormGrafxUiState.Instance.NotifyUiScaleChanged();
            }));

        var openStudioBtn = new AuroraVolumetricButton { IsHero = true, Height = 38, Padding = new Thickness(18, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        openStudioBtn.Content = new TextBlock { Text = GrafxLoc.T("SetOpenStudioBtn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        openStudioBtn.Click += (_, _) => StormGrafxUiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays);
        p.Children.Add(openStudioBtn);
    }

    private void BuildInputTab(StackPanel p)
    {
        var s = StormGrafxUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecKeyboard")));

        var grid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        _inputBindingsGrid = grid;
        (string Key, string Label)[] bindings =
        [
            ("Up", GrafxLoc.T("KeyUpLabel")),
            ("Down", GrafxLoc.T("KeyDownLabel")),
            ("Left", GrafxLoc.T("KeyLeftLabel")),
            ("Right", GrafxLoc.T("KeyRightLabel")),
            ("ButtonI", GrafxLoc.T("KeyALabel")),
            ("ButtonII", GrafxLoc.T("KeyBLabel")),
            ("ButtonIII", GrafxLoc.T("KeyLLabel")),
            ("ButtonIV", GrafxLoc.T("KeyRLabel")),
            ("ButtonV", GrafxLoc.T("KeyBtnVLabel")),
            ("ButtonVI", GrafxLoc.T("KeyBtnVILabel")),
            ("Run", GrafxLoc.T("KeyStartLabel")),
            ("Select", GrafxLoc.T("KeySelectLabel")),
            ("FastForward", GrafxLoc.T("KeyFfLabel")),
            ("HoldFastForward", GrafxLoc.T("BindHoldFastForward")),
            ("Rewind", GrafxLoc.T("KeyRewindLabel")),
            ("QuickSave", GrafxLoc.T("MenuQuickSave")),
            ("QuickLoad", GrafxLoc.T("MenuQuickLoad")),
            ("SwapMedia", GrafxLoc.T("KeySwapMediaLabel")),
            ("ToggleKeyboard", GrafxLoc.T("KeyToggleKbLabel")),
            ("OpenMenu", GrafxLoc.T("BindOpenMenu"))
        ];

        foreach (var b in bindings)
        {
            string currentKey = s.KeyBindings.TryGetValue(b.Key, out string? k) ? k : "-";
            bool listening = _listeningActionKey == b.Key;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listening ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = b.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });

            var keyCap = Create3DPhysicalKeyBadge(listening ? GrafxLoc.T("SetPressKeyWait") : currentKey, listening);
            rg.Children.Add(keyCap);
            Grid.SetColumn(keyCap, 1);

            row.Child = rg;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                StopXInputCapture();
                _listeningActionKey = b.Key;
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            grid.Children.Add(row);
        }
        p.Children.Add(grid);
        p.Children.Add(CreateSlider(
            GrafxLoc.T("SetRewindSpeedLabel"),
            0.5,
            4.0,
            s.RewindSpeedMultiplier,
            "x",
            v => s.RewindSpeedMultiplier = (float)v,
            quantize: v => Math.Clamp(Math.Round(v * 2.0) / 2.0, 0.5, 4.0)));
        p.Children.Add(CreateSlider(GrafxLoc.T("SetFastForwardLabel"), 1, 8, s.FastForwardMultiplier, "x", v => s.FastForwardMultiplier = (float)v));

        var resetKeysBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 4, 0, 4) };
        resetKeysBtn.Content = new TextBlock { Text = GrafxLoc.T("ResetDefaultKeys"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetKeysBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _listeningActionKey = null;
            s.KeyBindings = GrafxAppSettings.CreateDefaultKeyBindings();
            CommitSave();
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetKeysBtn);

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetXinputHotkeysTitle")));
        p.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("SetXinputHotkeysSub"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 0, 4)
        });

        var gpGrid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        (string Key, string Label)[] gpHotkeys =
        [
            ("FastForward", GrafxLoc.T("KeyFfLabel")),
            ("HoldFastForward", GrafxLoc.T("BindHoldFastForward")),
            ("Rewind", GrafxLoc.T("KeyRewindLabel")),
            ("QuickSave", GrafxLoc.T("MenuQuickSave")),
            ("QuickLoad", GrafxLoc.T("MenuQuickLoad")),
            ("SwapMedia", GrafxLoc.T("KeySwapMediaLabel")),
            ("ToggleKeyboard", GrafxLoc.T("KeyToggleKbLabel")),
            ("OpenMenu", GrafxLoc.T("BindOpenMenu")),
        ];
        foreach (var (hkKey, hkLabel) in gpHotkeys)
        {
            s.XInputHotkeyBindings ??= GrafxAppSettings.CreateDefaultXInputHotkeyBindings();
            string rawTok = s.XInputHotkeyBindings.TryGetValue(hkKey, out string? tv) ? tv : string.Empty;
            string dispTok = XInputGamepadService.FormatTokenLabel(rawTok);
            bool listeningGp = _listeningXInputKey == hkKey;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listeningGp ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto"), ColumnSpacing = 6 };
            rg.Children.Add(new TextBlock
            {
                Text = hkLabel,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 4, 0)
            });

            var badge = Create3DPhysicalKeyBadge(listeningGp ? GrafxLoc.T("SetXinputPressWait") : dispTok, listeningGp);
            rg.Children.Add(badge);
            Grid.SetColumn(badge, 1);

            if (!string.IsNullOrWhiteSpace(rawTok) && !listeningGp)
            {
                var clrBtn = new Button
                {
                    Content = "X",
                    Width = 26,
                    Height = 26,
                    Padding = new Thickness(0),
                    FontSize = 10.5,
                    FontWeight = FontWeight.Bold,
                    CornerRadius = new CornerRadius(6),
                    VerticalContentAlignment = VerticalAlignment.Center,
                    HorizontalContentAlignment = HorizontalAlignment.Center
                };
                string kCopy = hkKey;
                clrBtn.Click += (_, ev) =>
                {
                    ev.Handled = true;
                    s.XInputHotkeyBindings[kCopy] = string.Empty;
                    CommitSave();
                    ReloadActiveTabPreservingScroll();
                };
                rg.Children.Add(clrBtn);
                Grid.SetColumn(clrBtn, 2);
            }

            row.Child = rg;
            string hkCopy = hkKey;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _listeningActionKey = null;
                StartXInputCapture(hkCopy);
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            gpGrid.Children.Add(row);
        }
        p.Children.Add(gpGrid);

        var clearGpBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 4, 0, 6) };
        clearGpBtn.Content = new TextBlock { Text = GrafxLoc.T("ClearXinputHotkeys"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        clearGpBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StopXInputCapture();
            s.XInputHotkeyBindings = GrafxAppSettings.CreateDefaultXInputHotkeyBindings();
            CommitSave();
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(clearGpBtn);

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("GamepadControllersTitle")));
        var gpSvc = StormGrafxUiState.Instance.Emulator.Gamepad;
        bool pad0Connected = gpSvc.IsPlayerConnected(0);
        bool pad1Connected = gpSvc.IsPlayerConnected(1);
        bool p1Ready = s.SwapPlayer1And2 ? pad1Connected : pad0Connected;
        bool p2Ready = s.SwapPlayer1And2 ? pad0Connected : pad1Connected;
        Color cyanAccent = Color.Parse("#00E5FF");
        Color emeraldAccent = Color.Parse("#10B981");

        Border BuildPlayerCard(string title, string slotText, bool connected, Color accent)
        {
            return new Border
            {
                Margin = new Thickness(0, 2, 8, 6),
                Padding = new Thickness(12, 10),
                CornerRadius = new CornerRadius(12),
                Background = connected
                    ? new SolidColorBrush(Color.FromArgb(26, accent.R, accent.G, accent.B))
                    : StormThemeBrushes.RowSurface,
                BorderBrush = new SolidColorBrush(connected ? accent : Color.FromArgb(75, accent.R, accent.G, accent.B)),
                BorderThickness = new Thickness(connected ? 1.5 : 1),
                Child = new StackPanel
                {
                    Spacing = 4,
                    Children =
                    {
                        new StackPanel
                        {
                            Orientation = Orientation.Horizontal,
                            Spacing = 6,
                            Children =
                            {
                                new AuroraVectorIcon { Kind = AuroraIconKind.GamepadController, Size = 15, CustomColorOverride = new SolidColorBrush(accent), VerticalAlignment = VerticalAlignment.Center },
                                new TextBlock { Text = title, FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(accent), VerticalAlignment = VerticalAlignment.Center },
                                new Border
                                {
                                    Padding = new Thickness(6, 2),
                                    CornerRadius = new CornerRadius(8),
                                    Background = new SolidColorBrush(Color.FromArgb(35, accent.R, accent.G, accent.B)),
                                    Child = new TextBlock { Text = slotText, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(accent) }
                                }
                            }
                        },
                        new TextBlock
                        {
                            Text = connected ? GrafxLoc.T("GamepadConnected") : GrafxLoc.T("GamepadWaiting"),
                            FontSize = 11,
                            FontWeight = connected ? FontWeight.SemiBold : FontWeight.Normal,
                            Foreground = connected ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText
                        }
                    }
                }
            };
        }

        var playersGrid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        playersGrid.Children.Add(BuildPlayerCard(
            GrafxLoc.T("Player1Label"),
            s.SwapPlayer1And2 ? "XInput #2" : "XInput #1",
            p1Ready,
            cyanAccent));
        playersGrid.Children.Add(BuildPlayerCard(
            GrafxLoc.T("Player2Label"),
            s.SwapPlayer1And2 ? "XInput #1" : "XInput #2",
            p2Ready,
            emeraldAccent));
        p.Children.Add(playersGrid);

        var swapBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 2, 0, 8) };
        swapBtn.Content = new TextBlock { Text = GrafxLoc.T("GamepadSwapP1P2"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        swapBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            s.SwapPlayer1And2 = !s.SwapPlayer1And2;
            CommitSave();
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(swapBtn);

        // Per-Player (1P / 2P) Gamepad Deadzone & XInput Button Bindings
        p.Children.Add(CreateSectionTitle(GrafxLoc.T("GamepadPadBindingsTitle")));
        var padTabs = new UniformGrid { Columns = 2, Margin = new Thickness(0, 2, 0, 6) };
        for (int pIdx = 0; pIdx < 2; pIdx++)
        {
            int port = pIdx;
            Color accent = port == 0 ? cyanAccent : emeraldAccent;
            bool sel = _selectedGamepadPlayerPort == port;
            var tabBtn = new Border
            {
                Margin = new Thickness(port == 0 ? 0 : 4, 0, port == 0 ? 4 : 0, 0),
                Padding = new Thickness(12, 8),
                CornerRadius = new CornerRadius(10),
                Background = sel
                    ? new SolidColorBrush(Color.FromArgb(40, accent.R, accent.G, accent.B))
                    : StormThemeBrushes.RowSurface,
                BorderBrush = new SolidColorBrush(sel ? accent : Color.FromArgb(70, accent.R, accent.G, accent.B)),
                BorderThickness = new Thickness(sel ? 1.5 : 1),
                Cursor = new Cursor(StandardCursorType.Hand),
                Child = new TextBlock
                {
                    Text = $"{(port == 0 ? GrafxLoc.T("Player1Label") : GrafxLoc.T("Player2Label"))} ({port + 1}P)",
                    FontSize = 12,
                    FontWeight = FontWeight.Bold,
                    Foreground = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SecondaryText,
                    HorizontalAlignment = HorizontalAlignment.Center,
                }
            };
            tabBtn.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                StopXInputCapture();
                _selectedGamepadPlayerPort = port;
                ReloadActiveTabPreservingScroll();
            };
            padTabs.Children.Add(tabBtn);
        }
        p.Children.Add(padTabs);

        int selDz = _selectedGamepadPlayerPort == 0
            ? Math.Clamp(s.Player1DeadzonePercent, 5, 50)
            : Math.Clamp(s.Player2DeadzonePercent, 5, 50);
        p.Children.Add(CreateSlider(
            $"{GrafxLoc.T("GamepadDeadzoneLabel")} ({_selectedGamepadPlayerPort + 1}P)",
            5,
            50,
            selDz,
            "%",
            v =>
            {
                int val = Math.Clamp((int)Math.Round(v), 5, 50);
                if (_selectedGamepadPlayerPort == 0) s.Player1DeadzonePercent = val;
                else s.Player2DeadzonePercent = val;
            },
            v => Math.Clamp(Math.Round(v), 5, 50)));

        var activePadMap = _selectedGamepadPlayerPort == 0
            ? (s.Player1XInputPadBindings ??= GrafxAppSettings.CreateDefaultXInputPadBindings())
            : (s.Player2XInputPadBindings ??= GrafxAppSettings.CreateDefaultXInputPadBindings());

        (string Key, string Label)[] padActions =
        [
            ("Up", GrafxLoc.T("KeyUpLabel")),
            ("Down", GrafxLoc.T("KeyDownLabel")),
            ("Left", GrafxLoc.T("KeyLeftLabel")),
            ("Right", GrafxLoc.T("KeyRightLabel")),
            ("ButtonI", GrafxLoc.T("KeyALabel")),
            ("ButtonII", GrafxLoc.T("KeyBLabel")),
            ("ButtonIII", GrafxLoc.T("KeyLLabel")),
            ("ButtonIV", GrafxLoc.T("KeyRLabel")),
            ("ButtonV", GrafxLoc.T("KeyBtnVLabel")),
            ("ButtonVI", GrafxLoc.T("KeyBtnVILabel")),
            ("Run", GrafxLoc.T("KeyStartLabel")),
            ("Select", GrafxLoc.T("KeySelectLabel")),
        ];

        var padBindGrid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        foreach (var (padKey, padLabel) in padActions)
        {
            string rawTok = activePadMap.TryGetValue(padKey, out string? pv) ? pv : string.Empty;
            string dispTok = XInputGamepadService.FormatTokenLabel(rawTok);
            bool listeningPad = _listeningGamepadPadBinding && _listeningXInputKey == padKey;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listeningPad ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto"), ColumnSpacing = 6 };
            rg.Children.Add(new TextBlock
            {
                Text = padLabel,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 4, 0)
            });

            var badge = Create3DPhysicalKeyBadge(listeningPad ? GrafxLoc.T("SetXinputPressWait") : dispTok, listeningPad);
            rg.Children.Add(badge);
            Grid.SetColumn(badge, 1);

            if (!string.IsNullOrWhiteSpace(rawTok) && !listeningPad)
            {
                var clrBtn = new Button
                {
                    Content = "X",
                    Width = 26,
                    Height = 26,
                    Padding = new Thickness(0),
                    FontSize = 10.5,
                    FontWeight = FontWeight.Bold,
                    CornerRadius = new CornerRadius(6),
                    VerticalContentAlignment = VerticalAlignment.Center,
                    HorizontalContentAlignment = HorizontalAlignment.Center
                };
                string kCopy = padKey;
                clrBtn.Click += (_, ev) =>
                {
                    ev.Handled = true;
                    activePadMap[kCopy] = string.Empty;
                    CommitSave();
                    ReloadActiveTabPreservingScroll();
                };
                rg.Children.Add(clrBtn);
                Grid.SetColumn(clrBtn, 2);
            }

            row.Child = rg;
            string pkCopy = padKey;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _listeningActionKey = null;
                StartXInputPadCapture(pkCopy);
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            padBindGrid.Children.Add(row);
        }
        p.Children.Add(padBindGrid);

        var resetPadBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 4, 0, 8) };
        resetPadBtn.Content = new TextBlock { Text = $"{GrafxLoc.T("GamepadResetPadBtn")} ({_selectedGamepadPlayerPort + 1}P)", FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetPadBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StopXInputCapture();
            if (_selectedGamepadPlayerPort == 0)
                s.Player1XInputPadBindings = GrafxAppSettings.CreateDefaultXInputPadBindings();
            else
                s.Player2XInputPadBindings = GrafxAppSettings.CreateDefaultXInputPadBindings();
            CommitSave();
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetPadBtn);

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecXinput")));
        p.Children.Add(new TextBlock
        {
            Text = $"{GrafxLoc.T("SetXinputStatusLabel")} {(StormGrafxUiState.Instance.Emulator.Gamepad.IsSupported ? GrafxLoc.T("SetXinputActive") : GrafxLoc.T("SetXinputUnavail"))}",
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        p.Children.Add(CreateCheck(GrafxLoc.T("SetXinputRumble"), s.SixButtonPad, v => s.SixButtonPad = v));
        p.Children.Add(CreateCheck(GrafxLoc.T("SetRtcSync"), s.NecKeyboardPassThrough, v => s.NecKeyboardPassThrough = v));
        p.Children.Add(CreateCheck(GrafxLoc.T("NecMouseCaptureLabel"), s.MouseCaptureEnabled, v => s.MouseCaptureEnabled = v));
            p.Children.Add(CreateCheck(GrafxLoc.T("SetTouchMouseCrosshair"), s.ShowTouchMouseCrosshair, v => s.ShowTouchMouseCrosshair = v));

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetRightStickTitle")));
        var rsCard = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = new SolidColorBrush(Color.FromArgb(110, StormThemeBrushes.AccentPrimaryColor.R, StormThemeBrushes.AccentPrimaryColor.G, StormThemeBrushes.AccentPrimaryColor.B)),
            BorderThickness = new Thickness(1)
        };
        var rsCol = new StackPanel { Spacing = 8 };
        rsCol.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("SetRightStickDesc"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        rsCol.Children.Add(CreateCombo(
            GrafxLoc.T("SetRightStickModeLabel"),
            [
                GrafxLoc.T("RightStickModeAuto"),
                GrafxLoc.T("RightStickModeNecMouse"),
                GrafxLoc.T("RightStickModeFaceButtons"),
                GrafxLoc.T("RightStickModeDpadMirror"),
                GrafxLoc.T("RightStickModeHotkeys"),
                GrafxLoc.T("RightStickModeOff")
            ],
            Math.Clamp((int)s.RightStickMode, 0, 5),
            i => s.RightStickMode = (RightStickMode)Math.Clamp(i, 0, 5)));
        rsCol.Children.Add(CreateSlider(
            GrafxLoc.T("SetRightStickDeadzoneLabel"),
            5,
            50,
            Math.Clamp(s.RightStickDeadzonePercent, 5, 50),
            "%",
            v => s.RightStickDeadzonePercent = Math.Clamp((int)Math.Round(v), 5, 50),
            v => Math.Clamp(Math.Round(v), 5, 50)));
        rsCol.Children.Add(CreateSlider(
            GrafxLoc.T("SetRightStickSensitivityLabel"),
            0.4,
            3.0,
            Math.Clamp(s.RightStickSensitivity, 0.4f, 3.0f),
            "x",
            v => s.RightStickSensitivity = (float)Math.Clamp(Math.Round(v, 1), 0.4, 3.0),
            v => Math.Clamp(Math.Round(v, 1), 0.4, 3.0)));
        rsCol.Children.Add(CreateCheck(
            GrafxLoc.T("SetShowQuickActionsBar"),
            s.ShowQuickActionsBar,
            v =>
            {
                s.ShowQuickActionsBar = v;
                foreach (var plat in GrafxAppSettings.AllNecPlatforms)
                {
                    s.GetOverlayProfileForPlatform(plat).ShowQuickActionsBar = v;
                }
            }));
        rsCard.Child = rsCol;
        p.Children.Add(rsCard);
    }



    private static Border Create3DPhysicalKeyBadge(string keyName, bool highlighted)

    {

        var accent = StormThemeBrushes.AccentPrimaryColor;

        bool isDark = StormThemeBrushes.IsDark;



        Color topColor = highlighted

            ? accent

            : (isDark ? Color.Parse("#334155") : Color.Parse("#F8FAFC"));

        Color bottomColor = highlighted

            ? Color.FromArgb(200, accent.R, accent.G, accent.B)

            : (isDark ? Color.Parse("#1E293B") : Color.Parse("#E2E8F0"));

        IBrush borderBrush = highlighted

            ? new SolidColorBrush(Colors.White)

            : (isDark

                ? new SolidColorBrush(Color.FromArgb(140, 255, 255, 255))

                : new SolidColorBrush(Color.Parse("#94A3B8")));

        IBrush textBrush = (highlighted || isDark)

            ? Brushes.White

            : new SolidColorBrush(Color.Parse("#0F172A"));

        Color shadowColor = isDark

            ? Color.FromArgb(120, 0, 0, 0)

            : Color.FromArgb(45, 15, 23, 42);



        return new Border

        {

            MinWidth = 68,

            Height = 28,

            Padding = new Thickness(10, 2),

            CornerRadius = new CornerRadius(7),

            Background = new LinearGradientBrush

            {

                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),

                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),

                GradientStops =

                {

                    new GradientStop(topColor, 0.0),

                    new GradientStop(bottomColor, 1.0)

                }

            },

            BorderBrush = borderBrush,

            BorderThickness = new Thickness(1, 1, 1, 3),

            BoxShadow = new BoxShadows(new BoxShadow { OffsetX = 0, OffsetY = 2, Blur = 5, Color = shadowColor }),

            Child = new TextBlock

            {

                Text = keyName,

                FontSize = 11,

                FontWeight = FontWeight.Bold,

                FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),

                Foreground = textBrush,

                HorizontalAlignment = HorizontalAlignment.Center,

                VerticalAlignment = VerticalAlignment.Center

            }

        };

    }



    private void StartXInputCapture(string actionKey)
    {
        _listeningGamepadPadBinding = false;
        _listeningXInputKey = actionKey;
        StormGrafxUiState.Instance.Emulator.Gamepad.PollRawState(out _xinputCapturePrev);
        _xinputCaptureTimer.Start();
    }

    private void StartXInputPadCapture(string padKey)
    {
        _listeningGamepadPadBinding = true;
        _listeningXInputKey = padKey;
        bool swapped = StormGrafxUiState.Instance.Settings.SwapPlayer1And2;
        uint padIndex = swapped ? (uint)(_selectedGamepadPlayerPort == 0 ? 1 : 0) : (uint)_selectedGamepadPlayerPort;
        StormGrafxUiState.Instance.Emulator.Gamepad.PollPlayerGamepadState(padIndex, out _xinputCapturePrev, out _, out _, out _, out _, out _);
        _xinputCaptureTimer.Start();
    }

    private void StopXInputCapture()
    {
        _xinputCaptureTimer.Stop();
        _listeningXInputKey = null;
        _listeningGamepadPadBinding = false;
    }

    private void OnXInputCaptureTick(object? sender, EventArgs e)
    {
        if (string.IsNullOrWhiteSpace(_listeningXInputKey))
        {
            _xinputCaptureTimer.Stop();
            return;
        }
        bool swapped = StormGrafxUiState.Instance.Settings.SwapPlayer1And2;
        uint pollIndex = _listeningGamepadPadBinding
            ? (swapped ? (uint)(_selectedGamepadPlayerPort == 0 ? 1 : 0) : (uint)_selectedGamepadPlayerPort)
            : 0u;
        bool polled = _listeningGamepadPadBinding
            ? StormGrafxUiState.Instance.Emulator.Gamepad.PollPlayerGamepadState(pollIndex, out var curPad, out _, out _, out _, out _, out _) != 0 || curPad.Connected
            : StormGrafxUiState.Instance.Emulator.Gamepad.PollRawState(out curPad);
        var cur = curPad;
        if (!polled) return;
        string? detected = XInputGamepadService.DetectTriggeredToken(in cur, in _xinputCapturePrev);
        _xinputCapturePrev = cur;
        if (detected != null)
        {
            var s = StormGrafxUiState.Instance.Settings;
            if (_listeningGamepadPadBinding)
            {
                var targetMap = _selectedGamepadPlayerPort == 0
                    ? (s.Player1XInputPadBindings ??= GrafxAppSettings.CreateDefaultXInputPadBindings())
                    : (s.Player2XInputPadBindings ??= GrafxAppSettings.CreateDefaultXInputPadBindings());
                targetMap[_listeningXInputKey] = detected;
            }
            else
            {
                s.XInputHotkeyBindings ??= GrafxAppSettings.CreateDefaultXInputHotkeyBindings();
                s.XInputHotkeyBindings[_listeningXInputKey] = detected;
            }
            StopXInputCapture();
            CommitSave();
            LoadTab(_activeTabIndex, preserveScroll: true);
        }
    }

    private void OnKeyCaptureKeyDown(object? sender, KeyEventArgs e)

    {

        if (!string.IsNullOrWhiteSpace(_listeningXInputKey))
        {
            if (e.Key == Key.Escape)
            {
                StopXInputCapture();
                e.Handled = true;
                LoadTab(_activeTabIndex, preserveScroll: true);
            }
            return;
        }

        if (string.IsNullOrWhiteSpace(_listeningActionKey)) return;

        if (e.Key != Key.Escape)

        {

            StormGrafxUiState.Instance.Settings.KeyBindings[_listeningActionKey] = e.Key.ToString();

            CommitSave();

        }

        _listeningActionKey = null;

        e.Handled = true;

        LoadTab(_activeTabIndex, preserveScroll: true);

    }



    private void BuildRaTab(StackPanel p)

    {

        var s = StormGrafxUiState.Instance.Settings;

        var ra = StormGrafxUiState.Instance.RetroAchievements;

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecRaAccount")));



        var statusBanner = new Border

        {

            Padding = new Thickness(14, 10),

            CornerRadius = new CornerRadius(10),

            Background = ra.IsLoggedIn

                ? new SolidColorBrush(Color.FromArgb(40, 16, 185, 129))

                : StormThemeBrushes.RowSurface,

            BorderBrush = ra.IsLoggedIn ? new SolidColorBrush(Color.Parse("#10B981")) : StormThemeBrushes.SubtleBorder,

            BorderThickness = new Thickness(1)

        };

        var statusCol = new StackPanel { Spacing = 4 };

        var statusTitle = new TextBlock

        {

            Text = ra.IsLoggedIn ? GrafxLoc.Format("RaUiConnectedFmt", ra.Username) : GrafxLoc.T("SetRaNotLinked"),

            FontSize = 13.5,

            FontWeight = FontWeight.Bold,

            Foreground = ra.IsLoggedIn ? GetSuccessTextBrush() : StormThemeBrushes.PrimaryText,

            TextWrapping = TextWrapping.Wrap

        };

        var statusSub = new TextBlock

        {

            Text = ra.IsLoggedIn

                ? $"Hardcore: {ra.Points} {GrafxLoc.T("UnitPts")}  |  Casual: {ra.SoftcorePoints} {GrafxLoc.T("UnitPts")}{(ra.Rank > 0 ? $"  |  {GrafxLoc.T("SetRaRankWord")} #{ra.Rank}" : "")}"

                : GrafxLoc.T("SetRaLoginDesc"),

            FontSize = 11.5,

            Foreground = StormThemeBrushes.SecondaryText,

            TextWrapping = TextWrapping.Wrap

        };

        statusCol.Children.Add(statusTitle);

        statusCol.Children.Add(statusSub);

        statusBanner.Child = statusCol;

        p.Children.Add(statusBanner);



        p.Children.Add(CreateTextRow(GrafxLoc.T("SetRaUserLabel"), s.RetroAchievementsUsername, t => s.RetroAchievementsUsername = t));



        var passGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210"), Margin = new Thickness(0, 4) };

        passGrid.Children.Add(new TextBlock

        {

            Text = GrafxLoc.T("SetRaPassLabel"),

            FontSize = 11.5,

            Foreground = StormThemeBrushes.BodyText,

            VerticalAlignment = VerticalAlignment.Center,

            TextWrapping = TextWrapping.Wrap,

            Margin = new Thickness(0, 0, 12, 0)

        });

        var passBox = new TextBox { PlaceholderText = GrafxLoc.T("SetRaPassHint"), PasswordChar = '*', Height = 32, MinWidth = 0 };

        passGrid.Children.Add(passBox);

        Grid.SetColumn(passBox, 1);

        p.Children.Add(passGrid);



        var statusTxt = new TextBlock { Text = ra.LastStatusMessage, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap };

        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(0, 4) };



        var loginBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(16, 0) };

        loginBtn.Content = new TextBlock { Text = GrafxLoc.T("SetRaBtnSignIn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };

        loginBtn.Click += async (_, _) =>

        {

            statusTxt.Text = GrafxLoc.T("SetRaAuthorizing");

            var res = await ra.LoginAsync(s.RetroAchievementsUsername, passBox.Text ?? string.Empty);

            await Dispatcher.UIThread.InvokeAsync(() =>

            {

                if (res.Success)

                {

                    s.RetroAchievementsUsername = ra.Username;

                    s.RetroAchievementsToken = ra.Token;

                    s.RetroAchievementsPoints = ra.Points;

                    s.RetroAchievementsSoftcorePoints = ra.SoftcorePoints;

                    s.RetroAchievementsRank = ra.Rank;

                    StormGrafxUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);

                    CommitSave(true);

                    LoadTab(_activeTabIndex);

                }

                else

                {

                    statusTxt.Text = res.Message;

                }

            });

        };

        btnRow.Children.Add(loginBtn);



        if (ra.IsLoggedIn)

        {

            var logoutBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0) };

            logoutBtn.Content = new TextBlock { Text = GrafxLoc.T("SetRaBtnSignOut"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = GetDangerTextBrush(), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };

            logoutBtn.Click += (_, _) =>

            {

                ra.Logout();

                s.RetroAchievementsUsername = string.Empty;

                s.RetroAchievementsToken = string.Empty;

                s.RetroAchievementsPoints = 0;

                s.RetroAchievementsSoftcorePoints = 0;

                s.RetroAchievementsRank = 0;

                StormGrafxUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, string.Empty, string.Empty);

                CommitSave(true);

                LoadTab(_activeTabIndex);

            };

            btnRow.Children.Add(logoutBtn);

        }



        p.Children.Add(btnRow);

        p.Children.Add(statusTxt);



        var hcCheck = new AuroraNeonCheckBox

        {

            Label = GrafxLoc.T("SetRaHardcoreLong"),

            IsChecked = s.RetroAchievementsHardcoreMode,

            Margin = new Thickness(0, 2)

        };

        hcCheck.IsCheckedChanged += (_, v) =>

        {

            if (StormGrafxUiState.Instance.IsEmulationActive && v && !StormGrafxUiState.Instance.Emulator.IsHardcoreMode)

            {

                _pendingHardcoreConfirm = true;

                LoadTab(_activeTabIndex);

                return;

            }

            _pendingHardcoreConfirm = false;

            StormGrafxUiState.Instance.SetHardcoreModeFromUi(v);

            LoadTab(_activeTabIndex);

        };

        p.Children.Add(hcCheck);



        if (_pendingHardcoreConfirm && StormGrafxUiState.Instance.IsEmulationActive)

        {

            var confirmCard = new Border

            {

                Padding = new Thickness(12, 9),

                CornerRadius = new CornerRadius(10),

                Background = new SolidColorBrush(Color.FromArgb(45, 245, 158, 11)),

                BorderBrush = new SolidColorBrush(Color.Parse("#F59E0B")),

                BorderThickness = new Thickness(1)

            };

            var cCol = new StackPanel { Spacing = 8 };

            cCol.Children.Add(new TextBlock

            {

                Text = GrafxLoc.T("SetRaConfirmTitleMsg"),

                FontSize = 11.5,

                FontWeight = FontWeight.SemiBold,

                Foreground = StormThemeBrushes.PrimaryText,

                TextWrapping = TextWrapping.Wrap

            });

            var cBtns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };

            var okBtn = new AuroraVolumetricButton { IsHero = true, Height = 30, Padding = new Thickness(12, 0) };

            okBtn.Content = new TextBlock { Text = GrafxLoc.T("SetBtnConfirmRestart"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };

            okBtn.Click += (_, _) =>

            {

                _pendingHardcoreConfirm = false;

                StormGrafxUiState.Instance.SetHardcoreModeFromUi(true);

                LoadTab(_activeTabIndex);

            };

            var cancelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };

            cancelBtn.Content = new TextBlock { Text = GrafxLoc.T("ActionCancel"), FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };

            cancelBtn.Click += (_, _) =>

            {

                _pendingHardcoreConfirm = false;

                LoadTab(_activeTabIndex);

            };

            cBtns.Children.Add(okBtn);

            cBtns.Children.Add(cancelBtn);

            cCol.Children.Add(cBtns);

            confirmCard.Child = cCol;

            p.Children.Add(confirmCard);

        }



        bool isHardcore = s.RetroAchievementsHardcoreMode;

        var rpCheck = CreateCheck(GrafxLoc.T("SetRaRichPres"), isHardcore || s.RetroAchievementsRichPresence, v => s.RetroAchievementsRichPresence = v);

        rpCheck.IsEnabled = !isHardcore;

        rpCheck.Opacity = isHardcore ? 0.55 : 1.0;

        p.Children.Add(rpCheck);

        p.Children.Add(CreateCheck(GrafxLoc.T("SetRaEnableChk"), s.RetroAchievementsEnabled, v => s.RetroAchievementsEnabled = v));

        p.Children.Add(CreateCheck(GrafxLoc.T("SetRaEncoreChk"), s.RetroAchievementsEncoreMode, v => s.RetroAchievementsEncoreMode = v));

        var unoffCheck = CreateCheck(GrafxLoc.T("SetRaUnofficialChk"), !isHardcore && s.RetroAchievementsUnofficial, v => s.RetroAchievementsUnofficial = v);

        unoffCheck.IsEnabled = !isHardcore;

        unoffCheck.Opacity = isHardcore ? 0.55 : 1.0;

        p.Children.Add(unoffCheck);

        p.Children.Add(CreateCheck(GrafxLoc.T("SetRaNotifPopupsChk"), s.RetroAchievementsNotifications, v => s.RetroAchievementsNotifications = v));

        var lbCheck = CreateCheck(GrafxLoc.T("SetRaLbEvalChk"), isHardcore || s.RetroAchievementsLeaderboards, v => s.RetroAchievementsLeaderboards = v);

        lbCheck.IsEnabled = !isHardcore;

        lbCheck.Opacity = isHardcore ? 0.55 : 1.0;

        p.Children.Add(lbCheck);

        p.Children.Add(CreateCheck(GrafxLoc.T("SetRaLbPopupsChk"), s.RetroAchievementsShowLeaderboardPopups, v => s.RetroAchievementsShowLeaderboardPopups = v));

        p.Children.Add(CreateCheck(GrafxLoc.T("SetRaChallengeIndChk"), s.RetroAchievementsProgressIndicators, v => { s.RetroAchievementsProgressIndicators = v; s.RetroAchievementsChallengeIndicators = v; }));



        var testBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };

        testBtn.Content = new TextBlock { Text = GrafxLoc.T("RaTestConn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };

        testBtn.Click += async (_, _) =>

        {

            statusTxt.Text = GrafxLoc.T("RaUiTestingServer");

            var (ok, _, details) = await ra.TestConnectionAsync();

            await Dispatcher.UIThread.InvokeAsync(() => statusTxt.Text = (ok ? "[OK] " : "[FAIL] ") + details);

        };

        p.Children.Add(testBtn);

    }



    private void BuildThemesTab(StackPanel p)

    {

        var s = StormGrafxUiState.Instance.Settings;

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecThemes9")));



        (string Id, string Title, string Sub)[] themes =
        [
            ("MIDNIGHT", "STORM MIDNIGHT", "Deep Violet"),
            ("NIGHT", "STORM NIGHT", "OLED Dark"),
            ("DARK", "STORM DARK", "Slate Cyber"),
            ("DAY", "STORM DAY", "Light Mode"),
            ("FANTASY", "STORM FANTASY", "Royal Violet"),
            ("CYBERPUNK", "STORM CYBERPUNK", "Night City Neon"),
            ("WARHAMMER 40K", "STORM WARHAMMER 40K", "Imperial Crimson"),
            ("ELEMENTAL", "STORM ELEMENTAL", "Glacier Cyan"),
            ("MATRIX", "STORM MATRIX", "Emerald Matrix"),
            ("GOTHIC", "STORM GOTHIC", "Obsidian Crimson"),
            ("FLAGSHIP", "STORM FLAGSHIP", "Aurora Indigo")
        ];



        var themesGrid = new UniformGrid { Columns = 3 };

        foreach (var t in themes)

        {

            bool sel = string.Equals(AuroraThemeManager.Instance.CurrentTheme.Id, t.Id, StringComparison.OrdinalIgnoreCase);

            var btn = new Button

            {

                Margin = new Thickness(4),

                Padding = new Thickness(8, 6),

                Background = sel ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,

                BorderBrush = sel ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,

                BorderThickness = new Thickness(1),

                CornerRadius = new CornerRadius(8),

                Cursor = new Cursor(StandardCursorType.Hand),

                HorizontalContentAlignment = HorizontalAlignment.Center

            };

            var st = new StackPanel { Spacing = 2, HorizontalAlignment = HorizontalAlignment.Center };

            st.Children.Add(new TextBlock { Text = t.Title, FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });

            st.Children.Add(new TextBlock { Text = t.Sub, FontSize = 9.5, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });

            btn.Content = st;

            btn.Click += (_, _) =>

            {

                AuroraTactileFeedbackService.Instance.PlayClick();

                s.Theme = t.Title;

                AuroraThemeManager.Instance.ApplyTheme(t.Id);

                CommitSave();

            };

            themesGrid.Children.Add(btn);

        }

        p.Children.Add(themesGrid);



        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecAccents13")));

        var accentsWrap = new WrapPanel { Orientation = Orientation.Horizontal };

        foreach (var kind in Enum.GetValues<AuroraAccentKind>())

        {

            var (swatchColor, _) = AuroraThemeManager.ResolveAccentColors(AuroraThemeManager.Instance.CurrentTheme, kind);

            bool activeAccent = AuroraThemeManager.Instance.CurrentAccentOverride == kind;

            var swatchBtn = new Button

            {

                Margin = new Thickness(0, 0, 6, 6),

                Padding = new Thickness(8, 5),

                CornerRadius = new CornerRadius(8),

                Background = activeAccent ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,

                BorderBrush = activeAccent ? new SolidColorBrush(swatchColor) : StormThemeBrushes.SubtleBorder,

                BorderThickness = new Thickness(1),

                Cursor = new Cursor(StandardCursorType.Hand)

            };

            var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };

            row.Children.Add(new Border { Width = 12, Height = 12, CornerRadius = new CornerRadius(6), Background = new SolidColorBrush(swatchColor) });

            row.Children.Add(new TextBlock { Text = kind == AuroraAccentKind.DefaultThemeAccent ? GrafxLoc.T("SetAccentByTheme") : kind.ToString(), FontSize = 10.5, Foreground = StormThemeBrushes.PrimaryText });

            swatchBtn.Content = row;

            swatchBtn.Click += (_, _) =>

            {

                AuroraTactileFeedbackService.Instance.PlayClick();

                s.AccentName = kind.ToString();

                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, kind);

                CommitSave();

            };

            accentsWrap.Children.Add(swatchBtn);

        }

        p.Children.Add(accentsWrap);



        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecFonts10")));

        var fontsGrid = new UniformGrid { Columns = 2 };

        foreach (var preset in Enum.GetValues<AuroraTypographyPreset>())

        {

            bool activeFont = AuroraThemeManager.Instance.CurrentTypography == preset;

            var fBtn = new Button

            {

                Margin = new Thickness(3),

                Padding = new Thickness(8, 5),

                CornerRadius = new CornerRadius(6),

                Background = activeFont ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,

                BorderBrush = activeFont ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,

                BorderThickness = new Thickness(1),

                Cursor = new Cursor(StandardCursorType.Hand),

                HorizontalContentAlignment = HorizontalAlignment.Center,

                Content = new TextBlock { Text = preset.ToString(), FontSize = 11, FontFamily = AuroraThemeManager.ResolveFontFamily(preset), Foreground = StormThemeBrushes.PrimaryText }

            };

            fBtn.Click += (_, _) =>

            {

                AuroraTactileFeedbackService.Instance.PlayClick();

                s.TypographyName = preset.ToString();

                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, null, preset);

                CommitSave();

            };

            fontsGrid.Children.Add(fBtn);

        }

        p.Children.Add(fontsGrid);



        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecLangUpdater")));

        var langGrid = new UniformGrid { Columns = 4, Margin = new Thickness(0, 0, 0, 8) };
        foreach (var l in GrafxLoc.SupportedLanguages)
        {
            bool activeLang = string.Equals(GrafxLoc.CurrentLanguage, l.Code, StringComparison.OrdinalIgnoreCase);
            var lBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(6, 5),
                Background = activeLang ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeLang ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(6),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            lBtn.Content = new TextBlock
            {
                Text = l.NativeName,
                FontSize = 11,
                FontWeight = activeLang ? FontWeight.Bold : FontWeight.Medium,
                HorizontalAlignment = HorizontalAlignment.Center,
                Foreground = StormThemeBrushes.PrimaryText
            };
            lBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                GrafxLoc.CurrentLanguage = l.Code;
                s.Language = l.Code;
                CommitSave();
                LoadTab(_activeTabIndex);
            };
            langGrid.Children.Add(lBtn);
        }
        p.Children.Add(langGrid);

        var updateCard = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var uStack = new StackPanel { Spacing = 8 };
        uStack.Children.Add(new TextBlock
        {
            Text = GrafxLoc.Format("SetUpdateMirrorStatusFmt", GrafxLoc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        uStack.Children.Add(CreateCheck(GrafxLoc.T("MinimizeToTray"), s.MinimizeToTrayOnClose, v => s.MinimizeToTrayOnClose = v));
        uStack.Children.Add(CreateCheck(GrafxLoc.T("SetAutoCheckUpdatesChk"), s.AutoCheckUpdates, v => s.AutoCheckUpdates = v));
        uStack.Children.Add(CreateCombo(
            GrafxLoc.T("DefaultUpdateSourceSetting"),
            ["GitHub", "STORM GAMES WORLD"],
            string.Equals(s.UpdateDownloadSource, "github", StringComparison.OrdinalIgnoreCase) ? 0 : 1,
            idx => s.UpdateDownloadSource = idx == 0 ? "github" : "storm"));
        uStack.Children.Add(CreateCheck(GrafxLoc.T("AutoCheckGameUpdatesSetting"), s.AutoCheckGameUpdates, v =>
        {
            s.AutoCheckGameUpdates = v;
            if (v) _ = StormGrafxUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }));

        var updBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left };
        updBtn.Content = new TextBlock { Text = GrafxLoc.T("SetBtnCheckUpdatesNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        updBtn.Click += (_, _) => StormGrafxUiState.Instance.RequestUpdateCheck(true);
        uStack.Children.Add(updBtn);
        updateCard.Child = uStack;
        p.Children.Add(updateCard);

        p.Children.Add(CreateSectionTitle(GrafxLoc.T("SetSecAboutOpenSource")));

        var aboutCard = new Border

        {

            Padding = new Thickness(14, 10),

            CornerRadius = new CornerRadius(10),

            Background = StormThemeBrushes.RowSurface,

            BorderBrush = StormThemeBrushes.SubtleBorder,

            BorderThickness = new Thickness(1)

        };

        var aboutCol = new StackPanel { Spacing = 8 };

        aboutCol.Children.Add(new TextBlock

        {

            Text = GrafxLoc.Format("SetAboutMplDescFmt", GrafxLoc.AppVersion),

            FontSize = 11.5,

            Foreground = StormThemeBrushes.BodyText,

            TextWrapping = TextWrapping.Wrap

        });

        aboutCol.Children.Add(new TextBlock

        {

            Text = $"{GrafxLoc.T("AboutCreditsTitle")}: {GrafxLoc.T("AboutCreditsBody")}",

            FontSize = 11,

            Foreground = StormThemeBrushes.SecondaryText,

            TextWrapping = TextWrapping.Wrap

        });

        var aboutDiagnosticsText = new TextBlock

        {

            Text = $"{GrafxLoc.T("DiagnosticsLabel")} {SkiaLcdViewportControl.ActiveRendererInfo} | {SkiaLcdViewportControl.DetailedGpuApiSummary}",

            FontSize = 11,

            Foreground = StormThemeBrushes.SecondaryText,

            TextWrapping = TextWrapping.Wrap

        };

        _aboutDiagnosticsText = aboutDiagnosticsText;

        aboutCol.Children.Add(aboutDiagnosticsText);

        aboutCol.Children.Add(new SkiaRendererProbeControl());

        var linksWrap = new WrapPanel { Orientation = Orientation.Horizontal };

        linksWrap.Children.Add(CreateExternalLinkBtn($"{GrafxLoc.T("PrivacyPolicyLink")} (PRIVACY_POLICY.md)", "https://github.com/ReiKatari/STORM_GRAFX/blob/main/PRIVACY_POLICY.md"));

        linksWrap.Children.Add(CreateExternalLinkBtn($"{GrafxLoc.T("ThirdPartyLicensesLink")} (THIRD_PARTY_LICENSES.md)", "https://github.com/ReiKatari/STORM_GRAFX/blob/main/THIRD_PARTY_LICENSES.md"));

        linksWrap.Children.Add(CreateExternalLinkBtn(GrafxLoc.T("SetGithubSourceBtn"), "https://github.com/ReiKatari/STORM_GRAFX"));

        aboutCol.Children.Add(linksWrap);

        aboutCard.Child = aboutCol;

        p.Children.Add(aboutCard);

    }



    private static AuroraVolumetricButton CreateExternalLinkBtn(string label, string url)

    {

        var btn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 8, 6) };

        btn.Content = new TextBlock

        {

            Text = label,

            FontSize = 11,

            FontWeight = FontWeight.SemiBold,

            Foreground = StormThemeBrushes.Accent,

            VerticalAlignment = VerticalAlignment.Center

        };

        btn.Click += (_, _) =>

        {

            try

            {

                Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });

            }

            catch { }

        };

        return btn;

    }



    private static TextBlock CreateSectionTitle(string title) => new()

    {

        Text = title.ToUpperInvariant(),

        FontSize = 11,

        FontWeight = FontWeight.Bold,

        Foreground = StormThemeBrushes.Accent,

        Margin = new Thickness(0, 6, 0, 2),

        TextWrapping = TextWrapping.Wrap

    };



    private Control CreateCheck(string label, bool initial, Action<bool> onChange, string? tooltip = null)

    {

        var cb = new AuroraNeonCheckBox { Label = label, IsChecked = initial, Margin = new Thickness(0, 2) };
        StormTooltipHelper.Apply(cb, tooltip ?? label);

        cb.IsCheckedChanged += (_, chk) =>

        {

            onChange(chk);

            CommitSave();

        };

        return cb;

    }



    private Grid CreateSlider(string label, double min, double max, double initial, string unit, Action<double> onChange, Func<double, double>? quantize = null, string? tooltip = null)

    {

        double initVal = quantize != null ? quantize(initial) : initial;

        var g = new Grid { Margin = new Thickness(0, 4), RowDefinitions = new RowDefinitions("Auto,Auto"), RowSpacing = 4 };

        var lbl = new TextBlock { Text = $"{label} {initVal:0.##} {unit}", FontSize = 11, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap };

        g.Children.Add(lbl);

        var slider = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(initVal, min, max), Height = 24 };
        string tipText = tooltip ?? $"{label.TrimEnd(':')} ({min:0.##}..{max:0.##} {unit})".Trim();
        StormTooltipHelper.Apply(g, tipText);
        StormTooltipHelper.Apply(slider, tipText);

        slider.ValueChanged += (_, val) =>

        {

            double qv = quantize != null ? quantize(val) : val;

            lbl.Text = $"{label} {qv:0.##} {unit}";

            onChange(qv);

            ScheduleDebouncedSave();

        };

        g.Children.Add(slider);

        Grid.SetRow(slider, 1);

        return g;

    }



    private Grid CreateCombo(string label, string[] options, int selectedIndex, Action<int> onSelect, bool reloadAfter = false, string? tooltip = null)

    {

        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,275"), Margin = new Thickness(0, 4) };

        g.Children.Add(new TextBlock

        {

            Text = label,

            FontSize = 11.5,

            Foreground = StormThemeBrushes.BodyText,

            VerticalAlignment = VerticalAlignment.Center,

            TextWrapping = TextWrapping.Wrap,

            Margin = new Thickness(0, 0, 12, 0)

        });

        var combo = new ComboBox

        {

            HorizontalAlignment = HorizontalAlignment.Stretch,

            MinWidth = 0,

            ItemsSource = options,

            SelectedIndex = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1))

        };
        string tipText = tooltip ?? label.TrimEnd(':');
        StormTooltipHelper.Apply(g, tipText);
        StormTooltipHelper.Apply(combo, tipText);

        combo.SelectionChanged += (_, _) =>

        {

            if (combo.SelectedIndex >= 0)

            {

                onSelect(combo.SelectedIndex);

                CommitSave();

                if (reloadAfter)

                {

                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);

                }

            }

        };

        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private Grid CreateIconCombo(string label, DropdownOptionItem[] options, int selectedIndex, Action<int> onSelect, bool reloadAfter = false, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,275"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Stretch,
            MinWidth = 0,
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            ItemsSource = options,
            SelectedIndex = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1))
        };
        string tipText = tooltip ?? label.TrimEnd(':');
        StormTooltipHelper.Apply(g, tipText);
        StormTooltipHelper.Apply(combo, tipText);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                onSelect(combo.SelectedIndex);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }



    private Grid CreateTextRow(string label, string initial, Action<string> onChange, string? tooltip = null)

    {

        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210"), Margin = new Thickness(0, 4) };

        g.Children.Add(new TextBlock

        {

            Text = label,

            FontSize = 11.5,

            Foreground = StormThemeBrushes.BodyText,

            VerticalAlignment = VerticalAlignment.Center,

            TextWrapping = TextWrapping.Wrap,

            Margin = new Thickness(0, 0, 12, 0)

        });

        var tb = new TextBox { Text = initial, Height = 30, MinWidth = 0 };
        string tipText = tooltip ?? label.TrimEnd(':');
        StormTooltipHelper.Apply(g, tipText);
        StormTooltipHelper.Apply(tb, tipText);

        tb.TextChanged += (_, _) =>

        {

            onChange(tb.Text ?? string.Empty);

            ScheduleDebouncedSave();

        };

        g.Children.Add(tb);

        Grid.SetColumn(tb, 1);

        return g;

    }



    private Grid CreatePathRow(string label, string initial, string[] patterns, Action<string> onTextChange, Action<string> onPicked, string? tooltip = null)

    {

        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,180,Auto"), Margin = new Thickness(0, 4) };

        g.Children.Add(new TextBlock

        {

            Text = label,

            FontSize = 11.5,

            Foreground = StormThemeBrushes.BodyText,

            VerticalAlignment = VerticalAlignment.Center,

            TextWrapping = TextWrapping.Wrap,

            Margin = new Thickness(0, 0, 12, 0)

        });

        var tb = new TextBox { Text = initial, Height = 30, MinWidth = 0 };
        string tipText = tooltip ?? label.TrimEnd(':');
        StormTooltipHelper.Apply(g, tipText);
        StormTooltipHelper.Apply(tb, tipText);

        tb.TextChanged += (_, _) => onTextChange(tb.Text ?? string.Empty);

        g.Children.Add(tb);

        Grid.SetColumn(tb, 1);

        var btn = new Button

        {

            Content = GrafxLoc.T("BtnBrowse"),

            Foreground = StormThemeBrushes.PrimaryText,

            Height = 30,

            Margin = new Thickness(6, 0, 0, 0),

            Padding = new Thickness(10, 0),

            Cursor = new Cursor(StandardCursorType.Hand)

        };
        StormTooltipHelper.Apply(btn, GrafxLoc.T("BtnBrowse"));

        btn.Click += async (_, _) =>

        {

            var top = TopLevel.GetTopLevel(this);

            if (top?.StorageProvider == null) return;

            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions

            {

                Title = label,

                AllowMultiple = false,

                FileTypeFilter = [new FilePickerFileType(label) { Patterns = patterns }, FilePickerFileTypes.All]

            });

            string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;

            if (!string.IsNullOrWhiteSpace(path))

            {

                tb.Text = path;

                onPicked(path);

            }

        };

        g.Children.Add(btn);

        Grid.SetColumn(btn, 2);

        return g;

    }

}

