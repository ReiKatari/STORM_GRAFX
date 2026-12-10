// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using System.Globalization;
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
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;
using StormGrafx.UI.Views.Bento;

namespace StormGrafx.UI.Views.Sections;

public sealed class CatalogView : Grid
{
    private const string SgwProgramsUrl = "https://stormgamesworld.ru/programs?repo=STORM_GRAFX";

    private enum CatalogFilterKind
    {
        All = -1,
        Tg16 = 0,
        PcEngine = 13,
        TgCd = 1,
        PcEngineCd = 14,
        Sgx = 2,
        TurboExpress = 3,
        Pcfx = 4,
        Pc6001 = 5,
        Pc6601 = 6,
        Pc8001 = 7,
        Pc8801 = 8,
        Pc9801 = 9,
        Pc9821 = 10,
        Translations = 11,
        Updates = 12,
    }

    private enum CatalogStatusFilter
    {
        All,
        StormTeam,
        Translations,
        Installed,
    }

    private enum CatalogRegionFilter
    {
        All,
        Usa,
        Eur,
        Jpn,
        Ww,
    }

    private enum CatalogSortMode
    {
        NameAsc,
        NameDesc,
        TranslationsFirst,
        InstalledFirst,
        SizeDesc,
        SizeAsc,
    }

    private sealed record CatalogTabSpec(CatalogFilterKind Kind, StormPlatform Platform, string Label, Color Accent);

    private static readonly CatalogTabSpec[] s_platformTabs =
    [
        new(CatalogFilterKind.Tg16, StormPlatform.Tg16, "NEC TurboGrafx-16", Color.Parse("#F97316")),
        new(CatalogFilterKind.PcEngine, StormPlatform.PcEngine, "NEC PC Engine", Color.Parse("#EA580C")),
        new(CatalogFilterKind.TgCd, StormPlatform.TgCd, "NEC TurboGrafx-CD", Color.Parse("#06B6D4")),
        new(CatalogFilterKind.PcEngineCd, StormPlatform.PcEngineCd, "NEC PC Engine CD-ROM2", Color.Parse("#0891B2")),
        new(CatalogFilterKind.Sgx, StormPlatform.Sgx, "NEC SuperGrafx", Color.Parse("#8B5CF6")),
        new(CatalogFilterKind.TurboExpress, StormPlatform.TurboExpress, "NEC TurboExpress", Color.Parse("#10B981")),
        new(CatalogFilterKind.Pcfx, StormPlatform.Pcfx, "NEC PC-FX", Color.Parse("#6366F1")),
        new(CatalogFilterKind.Pc6001, StormPlatform.Pc6001, "NEC PC-6001", Color.Parse("#22C55E")),
        new(CatalogFilterKind.Pc6601, StormPlatform.Pc6601, "NEC PC-6601", Color.Parse("#14B8A6")),
        new(CatalogFilterKind.Pc8001, StormPlatform.Pc8001, "NEC PC-8001", Color.Parse("#3B82F6")),
        new(CatalogFilterKind.Pc8801, StormPlatform.Pc8801, "NEC PC-8801", Color.Parse("#0EA5E9")),
        new(CatalogFilterKind.Pc9801, StormPlatform.Pc9801, "NEC PC-9801", Color.Parse("#A855F7")),
        new(CatalogFilterKind.Pc9821, StormPlatform.Pc9821, "NEC PC-9821", Color.Parse("#EC4899")),
    ];

    private readonly Border _headerIconBox;
    private readonly TextBlock _titleText;
    private readonly Border _headerUpdatesBadge;
    private readonly TextBlock _headerUpdatesBadgeText;
    private readonly TextBlock _subtitleText;
    private readonly Border _sgwBanner;
    private readonly TextBlock _sgwBannerTitle;
    private readonly TextBlock _sgwBannerUrl;
    private readonly AuroraSearchBox _searchBox;
    private readonly Border _refreshBtn;
    private readonly TextBlock _refreshLabel;
    private readonly Border _folderBtn;
    private readonly TextBlock _folderLabel;
    private readonly WrapPanel _chipsPanel;
    private readonly Border _downloadBanner;
    private readonly TextBlock _dlTitleText;
    private readonly ProgressBar _dlProgressBar;
    private readonly TextBlock _dlStatsText;
    private readonly TextBlock _dlSpeedText;
    private readonly TextBlock _dlPercentText;
    private readonly Border _dlCancelBtn;
    private readonly TextBlock _dlCancelLabel;
    private readonly Grid _splitHost;
    private readonly ScrollViewer _masterScroll;
    private readonly StackPanel _masterStack;
    private readonly TextBlock _emptyLabel;
    private readonly Border _detailPane;
    private readonly ScrollViewer _detailScroll;
    private readonly StackPanel _detailStack;

    public event Action? BackRequested;

    private readonly List<(CatalogFilterKind Kind, Color Accent, Border Chip, TextBlock Label)> _chips = [];
    private readonly List<(CatalogStatusFilter Status, Color Accent, Border Chip, TextBlock Label)> _statusChips = [];
    private readonly List<(CatalogRegionFilter Region, Color Accent, Border Chip, TextBlock Label)> _regionChips = [];
    private readonly TextBlock _sortLabel;
    private readonly ComboBox _sortBox;
    private readonly Border _filterDivider1;
    private readonly Border _filterDivider2;
    private readonly Border _bottomBackBar;
    private readonly TextBlock _backBtnLabel;
    private readonly SemaphoreSlim _coverSemaphore = new(4, 4);
    private CancellationTokenSource? _coverCts;
    private CatalogFilterKind _activeFilter = CatalogFilterKind.All;
    private CatalogStatusFilter _activeStatusFilter = CatalogStatusFilter.All;
    private CatalogRegionFilter _activeRegionFilter = CatalogRegionFilter.All;
    private CatalogSortMode _activeSortMode = CatalogSortMode.NameAsc;
    private bool _suppressSortEvent;
    private SgwCatalogGame? _selectedGame;
    private string _searchQuery = string.Empty;
    private bool _isLoading;
    private bool _isDownloading;
    private CancellationTokenSource? _downloadCts;

    public CatalogView()
    {
        Margin = new Thickness(16, 0, 16, 0);
        RowDefinitions = new RowDefinitions("Auto,Auto,Auto,Auto,*,Auto");

        // 1. Top Bar: Icon + Title + Update Badge, Search, Download Folder Picker, Refresh
        var topBar = new Grid
        {
            Margin = new Thickness(0, 8, 0, 6),
            ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto,Auto"),
            ColumnSpacing = 8
        };

        var headerLeft = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 10,
            VerticalAlignment = VerticalAlignment.Center
        };

        _headerIconBox = new Border
        {
            Width = 38,
            Height = 38,
            CornerRadius = new CornerRadius(10),
            BorderThickness = new Thickness(1),
            VerticalAlignment = VerticalAlignment.Center,
            Child = new AuroraVectorIcon
            {
                Kind = AuroraIconKind.WifiGlobe,
                Size = 20,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
        headerLeft.Children.Add(_headerIconBox);

        var titleCol = new StackPanel { Spacing = 2, VerticalAlignment = VerticalAlignment.Center };
        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        _titleText = new TextBlock
        {
            Text = GrafxLoc.T("CatalogTitle"),
            FontSize = 18,
            FontWeight = FontWeight.Black,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        titleRow.Children.Add(_titleText);

        _headerUpdatesBadgeText = new TextBlock
        {
            Text = "0",
            FontSize = 10.5,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        _headerUpdatesBadge = new Border
        {
            IsVisible = false,
            Padding = new Thickness(7, 2),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.Parse("#10B981")),
            VerticalAlignment = VerticalAlignment.Center,
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _headerUpdatesBadgeText
        };
        _headerUpdatesBadge.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            OpenUpdatesTab();
        };
        titleRow.Children.Add(_headerUpdatesBadge);
        titleCol.Children.Add(titleRow);

        _subtitleText = new TextBlock
        {
            Text = GrafxLoc.T("CatalogSubtitle"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        titleCol.Children.Add(_subtitleText);
        headerLeft.Children.Add(titleCol);
        topBar.Children.Add(headerLeft);

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = GrafxLoc.T("CatalogSearchPlaceholder"),
            Width = 240,
            VerticalAlignment = VerticalAlignment.Center
        };
        _searchBox.TextChanged += (_, _) =>
        {
            _searchQuery = _searchBox.Text ?? string.Empty;
            RebuildMasterAndDetail();
        };
        topBar.Children.Add(_searchBox);
        Grid.SetColumn(_searchBox, 1);

        (_folderBtn, _folderLabel) = CreateHeaderButton(AuroraIconKind.FolderVault, BuildFolderButtonText(), async () => await PickDownloadFolderAsync());
        topBar.Children.Add(_folderBtn);
        Grid.SetColumn(_folderBtn, 2);

        (_refreshBtn, _refreshLabel) = CreateHeaderButton(AuroraIconKind.ResetCycle, GrafxLoc.T("CatalogRefreshBtn"), () => _ = LoadCatalogAsync(forceRefresh: true));
        topBar.Children.Add(_refreshBtn);
        Grid.SetColumn(_refreshBtn, 3);

        Children.Add(topBar);

        // 2. Clickable Green SGW Banner
        _sgwBanner = new Border
        {
            Margin = new Thickness(0, 0, 0, 8),
            Padding = new Thickness(12, 7),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(40, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var bannerGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"), ColumnSpacing = 8 };
        bannerGrid.Children.Add(new AuroraVectorIcon
        {
            Kind = AuroraIconKind.WifiGlobe,
            Size = 15,
            CustomColorOverride = new SolidColorBrush(Color.Parse("#10B981")),
            VerticalAlignment = VerticalAlignment.Center
        });
        _sgwBannerTitle = new TextBlock
        {
            Text = "STORM GAMES WORLD - stormgamesworld.ru (11 NEC Systems + STORM TEAM RUS)",
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = new SolidColorBrush(Color.Parse("#10B981")),
            VerticalAlignment = VerticalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        bannerGrid.Children.Add(_sgwBannerTitle);
        Grid.SetColumn(_sgwBannerTitle, 1);

        _sgwBannerUrl = new TextBlock
        {
            Text = "stormgamesworld.ru ->",
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#10B981")),
            VerticalAlignment = VerticalAlignment.Center
        };
        bannerGrid.Children.Add(_sgwBannerUrl);
        Grid.SetColumn(_sgwBannerUrl, 2);
        _sgwBanner.Child = bannerGrid;
        _sgwBanner.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            try
            {
                Process.Start(new ProcessStartInfo(SgwProgramsUrl) { UseShellExecute = true });
            }
            catch
            {
            }
        };
        Children.Add(_sgwBanner);
        Grid.SetRow(_sgwBanner, 1);

        // 3. All + 11 NEC System Tabs + Translations (N) + Updates (N), plus Status/Region/Sort row
        var filterRowsHost = new StackPanel { Spacing = 4, Margin = new Thickness(0, 0, 0, 6) };
        _chipsPanel = new WrapPanel { Orientation = Orientation.Horizontal };
        AddFilterChip(CatalogFilterKind.All, AuroraIconKind.LibraryGrid, GrafxLoc.T("CatalogFilterAll"), Color.Parse("#38BDF8"));
        foreach (var tab in s_platformTabs)
        {
            AddFilterChip(tab.Kind, AuroraIconKind.RomCartridge, tab.Label, tab.Accent);
        }
        AddFilterChip(CatalogFilterKind.Translations, AuroraIconKind.LanguageWorld, GrafxLoc.T("CatalogFilterTranslations"), Color.Parse("#10B981"));
        AddFilterChip(CatalogFilterKind.Updates, AuroraIconKind.UpdateRocket, string.Format(CultureInfo.InvariantCulture, GrafxLoc.T("CatalogFilterUpdatesFmt"), 0), Color.Parse("#06B6D4"));
        filterRowsHost.Children.Add(_chipsPanel);

        var secondaryBar = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        void AddStatusChip(CatalogStatusFilter status, AuroraIconKind icon, string text, Color accent)
        {
            var chip = new Border
            {
                Margin = new Thickness(0, 2, 6, 2),
                Padding = new Thickness(10, 4),
                CornerRadius = new CornerRadius(14),
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
            row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
            var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.SemiBold, VerticalAlignment = VerticalAlignment.Center };
            row.Children.Add(tb);
            chip.Child = row;
            chip.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _activeStatusFilter = status;
                UpdateChipLabelsAndStyles();
                RebuildMasterAndDetail();
            };
            secondaryBar.Children.Add(chip);
            _statusChips.Add((status, accent, chip, tb));
        }

        AddStatusChip(CatalogStatusFilter.All, AuroraIconKind.LibraryGrid, GrafxLoc.T("CatalogFilterAll"), Color.Parse("#38BDF8"));
        AddStatusChip(CatalogStatusFilter.StormTeam, AuroraIconKind.ShieldVerified, GrafxLoc.T("CatalogFilterStormTeam"), Color.Parse("#10B981"));
        AddStatusChip(CatalogStatusFilter.Translations, AuroraIconKind.AiTranslatorSpark, GrafxLoc.T("CatalogFilterTranslations"), Color.Parse("#EC4899"));
        AddStatusChip(CatalogStatusFilter.Installed, AuroraIconKind.CheckSuccess, GrafxLoc.T("CatalogFilterInstalled"), Color.Parse("#06B6D4"));

        _filterDivider1 = new Border { Width = 1, Height = 20, Margin = new Thickness(4, 3, 10, 3), VerticalAlignment = VerticalAlignment.Center };
        secondaryBar.Children.Add(_filterDivider1);

        void AddRegionChip(CatalogRegionFilter region, string text, Color accent)
        {
            var chip = new Border
            {
                Margin = new Thickness(0, 2, 6, 2),
                Padding = new Thickness(10, 4),
                CornerRadius = new CornerRadius(14),
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.SemiBold, VerticalAlignment = VerticalAlignment.Center };
            chip.Child = tb;
            chip.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _activeRegionFilter = region;
                UpdateChipLabelsAndStyles();
                RebuildMasterAndDetail();
            };
            secondaryBar.Children.Add(chip);
            _regionChips.Add((region, accent, chip, tb));
        }

        AddRegionChip(CatalogRegionFilter.All, GrafxLoc.T("CatalogRegionAll"), Color.Parse("#6366F1"));
        AddRegionChip(CatalogRegionFilter.Usa, "USA", Color.Parse("#38BDF8"));
        AddRegionChip(CatalogRegionFilter.Eur, "EUR", Color.Parse("#3B82F6"));
        AddRegionChip(CatalogRegionFilter.Jpn, "JPN", Color.Parse("#F43F5E"));
        AddRegionChip(CatalogRegionFilter.Ww, "WW", Color.Parse("#14B8A6"));

        _filterDivider2 = new Border { Width = 1, Height = 20, Margin = new Thickness(4, 3, 10, 3), VerticalAlignment = VerticalAlignment.Center };
        secondaryBar.Children.Add(_filterDivider2);

        _sortLabel = new TextBlock
        {
            Text = GrafxLoc.T("CatalogSortLabel"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 2, 6, 2)
        };
        secondaryBar.Children.Add(_sortLabel);

        _sortBox = new ComboBox
        {
            MinWidth = 178,
            FontSize = 11.5,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 2, 0, 2),
            ItemsSource = BuildSortLabels(),
            SelectedIndex = 0
        };
        _sortBox.SelectionChanged += (_, _) =>
        {
            if (_suppressSortEvent) return;
            if (_sortBox.SelectedIndex is >= 0 and <= 5)
            {
                _activeSortMode = (CatalogSortMode)_sortBox.SelectedIndex;
                RebuildMasterAndDetail();
            }
        };
        secondaryBar.Children.Add(_sortBox);

        filterRowsHost.Children.Add(secondaryBar);
        Children.Add(filterRowsHost);
        Grid.SetRow(filterRowsHost, 2);

        // 4. Active 4-Chunk Download Banner
        _downloadBanner = new Border
        {
            IsVisible = false,
            Margin = new Thickness(0, 0, 0, 8),
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(12),
            BorderThickness = new Thickness(1)
        };
        var dlGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), RowDefinitions = new RowDefinitions("Auto,Auto,Auto"), ColumnSpacing = 12, RowSpacing = 6 };
        _dlTitleText = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, TextTrimming = TextTrimming.CharacterEllipsis };
        dlGrid.Children.Add(_dlTitleText);

        (_dlCancelBtn, _dlCancelLabel) = CreateHeaderButton(AuroraIconKind.WindowClose, GrafxLoc.T("CatalogCancelBtn"), () => _downloadCts?.Cancel());
        _dlCancelBtn.Height = 28;
        dlGrid.Children.Add(_dlCancelBtn);
        Grid.SetColumn(_dlCancelBtn, 1);
        Grid.SetRowSpan(_dlCancelBtn, 3);

        _dlProgressBar = new ProgressBar { Minimum = 0, Maximum = 100, Value = 0, Height = 7 };
        dlGrid.Children.Add(_dlProgressBar);
        Grid.SetRow(_dlProgressBar, 1);

        var statsRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto"), ColumnSpacing = 10 };
        _dlStatsText = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText };
        _dlSpeedText = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText };
        _dlPercentText = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent };
        statsRow.Children.Add(_dlStatsText);
        statsRow.Children.Add(_dlSpeedText);
        Grid.SetColumn(_dlSpeedText, 1);
        statsRow.Children.Add(_dlPercentText);
        Grid.SetColumn(_dlPercentText, 2);
        dlGrid.Children.Add(statsRow);
        Grid.SetRow(statsRow, 2);

        _downloadBanner.Child = dlGrid;
        Children.Add(_downloadBanner);
        Grid.SetRow(_downloadBanner, 3);

        // 5. Split Master-Detail Pane
        _splitHost = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,390"),
            ColumnSpacing = 12,
            RowSpacing = 10,
            Margin = new Thickness(0, 0, 0, 12)
        };

        _emptyLabel = new TextBlock
        {
            Text = GrafxLoc.T("CatalogEmptyMsg"),
            FontSize = 13,
            Foreground = StormThemeBrushes.SecondaryText,
            Margin = new Thickness(4, 20, 4, 20),
            IsVisible = false,
            TextWrapping = TextWrapping.Wrap
        };
        _masterStack = new StackPanel { Spacing = 8 };
        _masterStack.Children.Add(_emptyLabel);

        _masterScroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 8, 8),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            Content = _masterStack
        };
        _splitHost.Children.Add(_masterScroll);

        _detailStack = new StackPanel { Spacing = 10 };
        _detailScroll = new ScrollViewer
        {
            Padding = new Thickness(14, 14, 14, 14),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            Content = _detailStack
        };
        _detailPane = new Border
        {
            CornerRadius = new CornerRadius(14),
            BorderThickness = new Thickness(1),
            Child = _detailScroll
        };
        _splitHost.Children.Add(_detailPane);
        Grid.SetColumn(_detailPane, 1);

        Children.Add(_splitHost);
        Grid.SetRow(_splitHost, 4);

        var backBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(14, 0),
            HorizontalAlignment = HorizontalAlignment.Left
        };
        var backRow = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 8,
            VerticalAlignment = VerticalAlignment.Center
        };
        backRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.LibraryGrid, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _backBtnLabel = new TextBlock
        {
            Text = GrafxLoc.T("CatalogBackBtn"),
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            VerticalAlignment = VerticalAlignment.Center
        };
        backRow.Children.Add(_backBtnLabel);
        backBtn.Content = backRow;
        backBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            BackRequested?.Invoke();
        };

        _bottomBackBar = new Border
        {
            Padding = new Thickness(0, 8, 0, 8),
            BorderThickness = new Thickness(0, 1, 0, 0),
            Child = backBtn
        };
        Children.Add(_bottomBackBar);
        Grid.SetRow(_bottomBackBar, 5);

        SizeChanged += (_, e) => ApplyResponsiveSplit(e.NewSize.Width);

        StormGrafxUiState.Instance.RomUpdatesChanged += () => Dispatcher.UIThread.Post(() =>
        {
            UpdateChipLabelsAndStyles();
            RebuildMasterAndDetail();
        });
        StormGrafxUiState.Instance.Library.LibraryChanged += () => Dispatcher.UIThread.Post(RebuildMasterAndDetail);
        StormGrafxUiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(() =>
        {
            _folderLabel.Text = BuildFolderButtonText();
        });
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, ApplyThemeStyles);

        ApplyLocalization();
        ApplyThemeStyles();
    }

    private void ApplyResponsiveSplit(double width)
    {
        if (width <= 0) return;
        bool stacked = width < 920;
        if (stacked)
        {
            _splitHost.ColumnDefinitions = new ColumnDefinitions("*");
            _splitHost.RowDefinitions = new RowDefinitions("*,Auto");
            Grid.SetColumn(_masterScroll, 0);
            Grid.SetRow(_masterScroll, 0);
            Grid.SetColumn(_detailPane, 0);
            Grid.SetRow(_detailPane, 1);
            _detailPane.MaxHeight = 360;
        }
        else
        {
            _splitHost.ColumnDefinitions = new ColumnDefinitions("*,390");
            _splitHost.RowDefinitions = new RowDefinitions("*");
            Grid.SetColumn(_masterScroll, 0);
            Grid.SetRow(_masterScroll, 0);
            Grid.SetColumn(_detailPane, 1);
            Grid.SetRow(_detailPane, 0);
            _detailPane.MaxHeight = double.PositiveInfinity;
        }
    }

    public void OpenUpdatesTab()
    {
        _activeFilter = CatalogFilterKind.Updates;
        _activeStatusFilter = CatalogStatusFilter.All;
        _activeRegionFilter = CatalogRegionFilter.All;
        UpdateChipLabelsAndStyles();
        RebuildMasterAndDetail();
        _ = EnsureLoadedAsync();
    }

    public async Task EnsureLoadedAsync(bool forceRefresh = false)
    {
        if (!forceRefresh && StormGrafxUiState.Instance.CatalogGames.Count > 0)
        {
            UpdateChipLabelsAndStyles();
            RebuildMasterAndDetail();
            return;
        }
        await LoadCatalogAsync(forceRefresh);
    }

    private async Task LoadCatalogAsync(bool forceRefresh)
    {
        if (_isLoading) return;
        _isLoading = true;
        Dispatcher.UIThread.Post(() =>
        {
            _emptyLabel.Text = GrafxLoc.T("CatalogLoadingMsg");
            _emptyLabel.IsVisible = StormGrafxUiState.Instance.CatalogGames.Count == 0;
        });

        try
        {
            await StormGrafxUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh);
        }
        catch (Exception ex)
        {
            Dispatcher.UIThread.Post(() => StormGrafxUiState.Instance.NotifyStatus(ex.Message));
        }
        finally
        {
            _isLoading = false;
            Dispatcher.UIThread.Post(() =>
            {
                UpdateChipLabelsAndStyles();
                RebuildMasterAndDetail();
            });
        }
    }

    private static string[] BuildSortLabels() =>
    [
        GrafxLoc.T("CatalogSortNameAsc"),
        GrafxLoc.T("CatalogSortNameDesc"),
        GrafxLoc.T("CatalogSortTransFirst"),
        GrafxLoc.T("CatalogSortInstalledFirst"),
        GrafxLoc.T("CatalogSortSizeDesc"),
        GrafxLoc.T("CatalogSortSizeAsc"),
    ];

    private void ApplyLocalization()
    {
        _titleText.Text = GrafxLoc.T("CatalogTitle");
        _subtitleText.Text = GrafxLoc.T("CatalogSubtitle");
        _searchBox.PlaceholderText = GrafxLoc.T("CatalogSearchPlaceholder");
        _refreshLabel.Text = GrafxLoc.T("CatalogRefreshBtn");
        _folderLabel.Text = BuildFolderButtonText();
        _dlCancelLabel.Text = GrafxLoc.T("CatalogCancelBtn");
        _sortLabel.Text = GrafxLoc.T("CatalogSortLabel");
        _backBtnLabel.Text = GrafxLoc.T("CatalogBackBtn");
        _suppressSortEvent = true;
        try
        {
            int curSort = Math.Clamp((int)_activeSortMode, 0, 5);
            _sortBox.ItemsSource = BuildSortLabels();
            _sortBox.SelectedIndex = curSort;
        }
        finally
        {
            _suppressSortEvent = false;
        }
        UpdateChipLabelsAndStyles();
        RebuildMasterAndDetail();
    }

    private void ApplyThemeStyles()
    {
        _headerIconBox.Background = StormThemeBrushes.RowSurface;
        _headerIconBox.BorderBrush = StormThemeBrushes.SubtleBorder;
        _titleText.Foreground = StormThemeBrushes.PrimaryText;
        _subtitleText.Foreground = StormThemeBrushes.SecondaryText;
        _emptyLabel.Foreground = StormThemeBrushes.SecondaryText;
        _refreshBtn.Background = StormThemeBrushes.RowSurface;
        _refreshBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _refreshLabel.Foreground = StormThemeBrushes.PrimaryText;
        _folderBtn.Background = StormThemeBrushes.RowSurface;
        _folderBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _folderLabel.Foreground = StormThemeBrushes.PrimaryText;
        _filterDivider1.Background = StormThemeBrushes.SubtleBorder;
        _filterDivider2.Background = StormThemeBrushes.SubtleBorder;
        _sortLabel.Foreground = StormThemeBrushes.SecondaryText;
        _bottomBackBar.BorderBrush = StormThemeBrushes.SubtleBorder;
        _backBtnLabel.Foreground = StormThemeBrushes.PrimaryText;
        _downloadBanner.Background = StormThemeBrushes.CardSurface;
        _downloadBanner.BorderBrush = new SolidColorBrush(StormThemeBrushes.AccentPrimaryColor);
        _dlProgressBar.Foreground = StormThemeBrushes.Accent;
        _dlTitleText.Foreground = StormThemeBrushes.PrimaryText;
        _dlStatsText.Foreground = StormThemeBrushes.SecondaryText;
        _dlSpeedText.Foreground = StormThemeBrushes.SecondaryText;
        _dlPercentText.Foreground = StormThemeBrushes.Accent;
        _dlCancelBtn.Background = StormThemeBrushes.RowSurface;
        _dlCancelBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _dlCancelLabel.Foreground = StormThemeBrushes.PrimaryText;
        _detailPane.Background = StormThemeBrushes.CardSurface;
        _detailPane.BorderBrush = StormThemeBrushes.SubtleBorder;
        UpdateChipLabelsAndStyles();
        RebuildMasterAndDetail();
    }

    private static string ResolveFullPlatformLabel(SgwCatalogGame game) =>
        !string.IsNullOrWhiteSpace(game.PlatformName) && game.PlatformName.StartsWith("NEC ", StringComparison.Ordinal)
            ? game.PlatformName
            : GrafxRomRecord.GetPlatformFullName(game.Platform);

    private static Color GetPlatformColor(StormPlatform platform)
    {
        foreach (var tab in s_platformTabs)
        {
            if (tab.Platform == platform) return tab.Accent;
        }
        return Color.Parse("#06B6D4");
    }

    private string BuildFolderButtonText()
    {
        string dir = SgwCatalogService.ResolveTargetDirectory(StormGrafxUiState.Instance.Settings);
        string leaf = Path.GetFileName(dir.TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar));
        if (string.IsNullOrWhiteSpace(leaf)) leaf = dir;
        return $"{GrafxLoc.T("CatalogFolderLabel")} {leaf}";
    }

    private async Task PickDownloadFolderAsync()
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
            var s = StormGrafxUiState.Instance.Settings;
            s.RomDirectories.RemoveAll(d => string.Equals(d, folder, StringComparison.OrdinalIgnoreCase));
            s.RomDirectories.Insert(0, folder);
            StormGrafxUiState.Instance.SaveSettings(notify: true);
            _folderLabel.Text = BuildFolderButtonText();
        }
    }

    private void AddFilterChip(CatalogFilterKind kind, AuroraIconKind icon, string text, Color accent)
    {
        var chip = new Border
        {
            Height = 30,
            Padding = new Thickness(10, 3),
            Margin = new Thickness(0, 0, 6, 6),
            CornerRadius = new CornerRadius(15),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.SemiBold, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(tb);
        chip.Child = row;
        chip.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _activeFilter = kind;
            UpdateChipLabelsAndStyles();
            RebuildMasterAndDetail();
        };
        _chipsPanel.Children.Add(chip);
        _chips.Add((kind, accent, chip, tb));
    }

    private void UpdateChipLabelsAndStyles()
    {
        var allGames = StormGrafxUiState.Instance.CatalogGames;
        int allCount = allGames.Count;
        int transCount = allGames.Count(g => g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation);
        int updateCount = StormGrafxUiState.Instance.AvailableRomUpdates.Count;
        var countsByPlatform = new Dictionary<StormPlatform, int>();
        foreach (var g in allGames)
        {
            countsByPlatform[g.Platform] = countsByPlatform.GetValueOrDefault(g.Platform) + 1;
        }

        _headerUpdatesBadge.IsVisible = updateCount > 0;
        _headerUpdatesBadgeText.Text = updateCount > 99 ? "99+" : updateCount.ToString(CultureInfo.InvariantCulture);

        foreach (var (kind, accent, chip, label) in _chips)
        {
            if (kind == CatalogFilterKind.All)
            {
                label.Text = $"{GrafxLoc.T("CatalogFilterAll")} ({allCount})";
            }
            else if (kind == CatalogFilterKind.Translations)
            {
                label.Text = $"{GrafxLoc.T("CatalogFilterTranslations")} ({transCount})";
            }
            else if (kind == CatalogFilterKind.Updates)
            {
                label.Text = string.Format(CultureInfo.InvariantCulture, GrafxLoc.T("CatalogFilterUpdatesFmt"), updateCount);
            }
            else
            {
                var tab = Array.Find(s_platformTabs, t => t.Kind == kind);
                if (tab != null)
                {
                    int count = allGames.Count(g => tab.Platform.MatchesLinkedGroup(g.Platform));
                    label.Text = $"{tab.Label} ({count})";
                }
            }

            bool sel = kind == _activeFilter;
            chip.Background = sel
                ? new SolidColorBrush(Color.FromArgb(80, accent.R, accent.G, accent.B))
                : StormThemeBrushes.RowSurface;
            chip.BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder;
            label.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
        }

        foreach (var (status, accent, chip, label) in _statusChips)
        {
            label.Text = status switch
            {
                CatalogStatusFilter.All => GrafxLoc.T("CatalogFilterAll"),
                CatalogStatusFilter.StormTeam => GrafxLoc.T("CatalogFilterStormTeam"),
                CatalogStatusFilter.Translations => GrafxLoc.T("CatalogFilterTranslations"),
                CatalogStatusFilter.Installed => GrafxLoc.T("CatalogFilterInstalled"),
                _ => label.Text,
            };

            bool sel = status == _activeStatusFilter;
            chip.Background = sel
                ? new SolidColorBrush(Color.FromArgb(80, accent.R, accent.G, accent.B))
                : StormThemeBrushes.RowSurface;
            chip.BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder;
            label.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
        }

        foreach (var (region, accent, chip, label) in _regionChips)
        {
            if (region == CatalogRegionFilter.All)
            {
                label.Text = GrafxLoc.T("CatalogRegionAll");
            }

            bool sel = region == _activeRegionFilter;
            chip.Background = sel
                ? new SolidColorBrush(Color.FromArgb(80, accent.R, accent.G, accent.B))
                : StormThemeBrushes.RowSurface;
            chip.BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder;
            label.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
        }
    }

    private static bool MatchesRegionFilter(SgwCatalogGame game, CatalogRegionFilter regionFilter)
    {
        if (regionFilter == CatalogRegionFilter.All) return true;
        string targetCode = regionFilter switch
        {
            CatalogRegionFilter.Usa => "USA",
            CatalogRegionFilter.Eur => "EUR",
            CatalogRegionFilter.Jpn => "JPN",
            CatalogRegionFilter.Ww => "WW",
            _ => string.Empty,
        };
        if (string.IsNullOrEmpty(targetCode)) return true;

        var regs = SgwCatalogService.SplitRegionStrings(game.Regions);
        if (regs.Count == 0) return targetCode == "WW";
        foreach (string r in regs)
        {
            string code = GrafxLoc.LocalizeRegion(r);
            if (string.Equals(code, targetCode, StringComparison.OrdinalIgnoreCase)) return true;
        }
        return false;
    }

    private static string BuildCoveragePillText(SgwCatalogGame game)
    {
        string transType = game.DisplayTranslationType;
        if (!string.IsNullOrWhiteSpace(transType) && game.TranslationProgress.HasValue)
        {
            return $"{transType} {game.TranslationProgress.Value}%";
        }
        if (!string.IsNullOrWhiteSpace(transType)) return transType;
        if (game.TranslationProgress.HasValue) return $"{game.TranslationProgress.Value}%";
        return string.Empty;
    }

    private static bool MatchesUpdate(SgwGameUpdateInfo u, SgwCatalogGame g) =>
        u.RemoteGame.Platform == g.Platform &&
        u.RemoteGame.GameId == g.GameId &&
        u.RemoteGame.IsTranslationRelease == g.IsTranslationRelease &&
        (g.TranslationReleaseId <= 0 || u.RemoteGame.TranslationReleaseId <= 0 || u.RemoteGame.TranslationReleaseId == g.TranslationReleaseId);

    private void RebuildMasterAndDetail()
    {
        _coverCts?.Cancel();
        _coverCts?.Dispose();
        _coverCts = new CancellationTokenSource();
        var coverCt = _coverCts.Token;

        _masterStack.Children.Clear();
        _masterStack.Children.Add(_emptyLabel);

        var state = StormGrafxUiState.Instance;
        var allGames = state.CatalogGames;
        var updatesList = state.AvailableRomUpdates.Values.ToList();
        var library = state.Library.AllRoms;

        IEnumerable<SgwCatalogGame> filtered = _activeFilter switch
        {
            CatalogFilterKind.All => allGames,
            CatalogFilterKind.Tg16 => allGames.Where(g => StormPlatform.Tg16.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.PcEngine => allGames.Where(g => StormPlatform.PcEngine.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.TurboExpress => allGames.Where(g => StormPlatform.TurboExpress.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.TgCd => allGames.Where(g => StormPlatform.TgCd.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.PcEngineCd => allGames.Where(g => StormPlatform.PcEngineCd.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Sgx => allGames.Where(g => g.Platform == StormPlatform.Sgx),
            CatalogFilterKind.Pcfx => allGames.Where(g => g.Platform == StormPlatform.Pcfx),
            CatalogFilterKind.Pc6001 => allGames.Where(g => StormPlatform.Pc6001.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Pc6601 => allGames.Where(g => StormPlatform.Pc6601.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Pc8001 => allGames.Where(g => g.Platform == StormPlatform.Pc8001),
            CatalogFilterKind.Pc8801 => allGames.Where(g => g.Platform == StormPlatform.Pc8801),
            CatalogFilterKind.Pc9801 => allGames.Where(g => g.Platform == StormPlatform.Pc9801),
            CatalogFilterKind.Pc9821 => allGames.Where(g => g.Platform == StormPlatform.Pc9821),
            CatalogFilterKind.Translations => allGames.Where(g => g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation),
            CatalogFilterKind.Updates => updatesList.GroupBy(u => $"{u.RemoteGame.Platform}|{u.RemoteGame.GameId}|{u.RemoteGame.IsTranslationRelease}|{u.RemoteGame.TranslationReleaseId}").Select(g => g.First().RemoteGame),
            _ => allGames
        };

        filtered = _activeStatusFilter switch
        {
            CatalogStatusFilter.StormTeam => filtered.Where(g => g.IsStormTeam),
            CatalogStatusFilter.Translations => filtered.Where(g => g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation),
            CatalogStatusFilter.Installed => filtered.Where(g => state.CatalogService.IsCatalogGameInstalled(g, library)),
            _ => filtered
        };

        if (_activeRegionFilter != CatalogRegionFilter.All)
        {
            filtered = filtered.Where(g => MatchesRegionFilter(g, _activeRegionFilter));
        }

        if (!string.IsNullOrWhiteSpace(_searchQuery))
        {
            string q = _searchQuery.Trim();
            filtered = filtered.Where(g => MatchesQuery(g, q));
        }

        filtered = _activeSortMode switch
        {
            CatalogSortMode.NameDesc => filtered.OrderByDescending(g => g.Title, StringComparer.OrdinalIgnoreCase),
            CatalogSortMode.TranslationsFirst => filtered
                .OrderByDescending(g => g.IsStormTeam ? 2 : ((g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation) ? 1 : 0))
                .ThenBy(g => g.Title, StringComparer.OrdinalIgnoreCase),
            CatalogSortMode.InstalledFirst => filtered
                .OrderByDescending(g => state.CatalogService.IsCatalogGameInstalled(g, library))
                .ThenBy(g => g.Title, StringComparer.OrdinalIgnoreCase),
            CatalogSortMode.SizeDesc => filtered
                .OrderByDescending(g => g.FileSizeBytes)
                .ThenBy(g => g.Title, StringComparer.OrdinalIgnoreCase),
            CatalogSortMode.SizeAsc => filtered
                .OrderBy(g => g.FileSizeBytes <= 0 ? long.MaxValue : g.FileSizeBytes)
                .ThenBy(g => g.Title, StringComparer.OrdinalIgnoreCase),
            _ => filtered.OrderBy(g => g.Title, StringComparer.OrdinalIgnoreCase),
        };

        var list = filtered.Take(240).ToList();
        if (list.Count == 0)
        {
            string? err = state.CatalogService.LastCatalogError;
            _emptyLabel.Text = _isLoading
                ? GrafxLoc.T("CatalogLoadingMsg")
                : (!string.IsNullOrWhiteSpace(err) && allGames.Count == 0 ? err : GrafxLoc.T("CatalogEmptyMsg"));
            _emptyLabel.IsVisible = true;
            _selectedGame = null;
            RenderDetailPane(null, null, SgwEntryStatus.NotInstalled, coverCt);
            return;
        }

        _emptyLabel.IsVisible = false;
        SgwCatalogGame selectedGame = _selectedGame != null && list.Any(g => IsSameEntry(g, _selectedGame))
            ? _selectedGame
            : list[0];
        _selectedGame = selectedGame;

        foreach (var game in list)
        {
            var updateInfo = updatesList.FirstOrDefault(u => MatchesUpdate(u, game));
            var status = state.CatalogService.EvaluateGameStatus(game, library, updatesList);
            if (updateInfo != null && status != SgwEntryStatus.UpdateAvailable)
            {
                status = SgwEntryStatus.UpdateAvailable;
            }
            bool isSelected = IsSameEntry(game, selectedGame);
            _masterStack.Children.Add(BuildMasterRow(game, updateInfo, status, isSelected, coverCt));
        }

        var selUpdate = updatesList.FirstOrDefault(u => MatchesUpdate(u, selectedGame));
        var selStatus = state.CatalogService.EvaluateGameStatus(selectedGame, library, updatesList);
        if (selUpdate != null && selStatus != SgwEntryStatus.UpdateAvailable)
        {
            selStatus = SgwEntryStatus.UpdateAvailable;
        }
        RenderDetailPane(selectedGame, selUpdate, selStatus, coverCt);
    }

    private static bool IsSameEntry(SgwCatalogGame a, SgwCatalogGame b) =>
        a.GameId == b.GameId &&
        a.Platform == b.Platform &&
        a.IsTranslationRelease == b.IsTranslationRelease &&
        a.TranslationReleaseId == b.TranslationReleaseId;

    private static bool MatchesQuery(SgwCatalogGame g, string q)
    {
        return g.Title.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.CodeName.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.SerialId.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.EffectiveTranslator.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.OriginalTitle.Contains(q, StringComparison.OrdinalIgnoreCase);
    }

    private Border BuildMasterRow(SgwCatalogGame game, SgwGameUpdateInfo? updateInfo, SgwEntryStatus status, bool selected, CancellationToken coverCt)
    {
        Color platColor = GetPlatformColor(game.Platform);
        Color stormGreen = Color.Parse("#10B981");

        var row = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(12),
            Background = selected
                ? new SolidColorBrush(Color.FromArgb(45, platColor.R, platColor.G, platColor.B))
                : StormThemeBrushes.RowSurface,
            BorderBrush = selected ? new SolidColorBrush(platColor) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(selected ? 1.5 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };

        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("56,*,Auto"), ColumnSpacing = 12 };

        var coverBox = new Border
        {
            Width = 56,
            Height = 68,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            BorderThickness = new Thickness(1),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, platColor.R, platColor.G, platColor.B)),
            Background = new SolidColorBrush(Color.FromArgb(55, platColor.R, platColor.G, platColor.B))
        };
        var coverLayer = new Grid();
        var placeholderIcon = new AuroraVectorIcon
        {
            Kind = game.HasTranslation ? AuroraIconKind.AiTranslatorSpark : AuroraIconKind.RomCartridge,
            Size = 22,
            CustomColorOverride = new SolidColorBrush(game.IsStormTeam ? stormGreen : platColor),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        coverLayer.Children.Add(placeholderIcon);
        var coverImg = new Image { Stretch = Stretch.UniformToFill };
        coverLayer.Children.Add(coverImg);
        coverBox.Child = coverLayer;
        g.Children.Add(coverBox);
        LoadCoverAsync(game, coverImg, placeholderIcon, coverCt);

        var col = new StackPanel { Spacing = 4, VerticalAlignment = VerticalAlignment.Center };
        col.Children.Add(new TextBlock
        {
            Text = game.Title,
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            MaxLines = 2,
            TextWrapping = TextWrapping.Wrap,
            TextTrimming = TextTrimming.CharacterEllipsis
        });

        var badges = new WrapPanel { Orientation = Orientation.Horizontal };
        badges.Children.Add(BentoRomCard.CreateTagBadge(ResolveFullPlatformLabel(game), platColor, true));
        foreach (string reg in SgwCatalogService.SplitRegionStrings(game.Regions).Take(2))
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge(GrafxLoc.LocalizeRegion(reg), Color.Parse("#38BDF8"), false));
        }
        if (game.IsStormTeam)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("STORM TEAM", stormGreen, true));
        }
        else if (game.HasTranslation || game.IsRussianTranslation)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("RUS", Color.Parse("#EC4899"), true));
        }
        string rowCoverage = BuildCoveragePillText(game);
        if (!string.IsNullOrWhiteSpace(rowCoverage))
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge(rowCoverage, Color.Parse("#06B6D4"), false));
        }
        if (game.HasRetroAchievements)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("RetroAchievements", Color.Parse("#F59E0B"), true));
        }
        col.Children.Add(badges);

        string subMeta = string.Join(" | ", new[]
        {
            !string.IsNullOrWhiteSpace(game.DisplayTranslationVersion) ? game.DisplayTranslationVersion : game.CleanVersion,
            game.DisplaySize,
            game.EffectiveTranslator
        }.Where(s => !string.IsNullOrWhiteSpace(s) && s != "-"));
        if (!string.IsNullOrWhiteSpace(subMeta))
        {
            col.Children.Add(new TextBlock
            {
                Text = subMeta,
                FontSize = 10.5,
                Foreground = StormThemeBrushes.SecondaryText,
                TextTrimming = TextTrimming.CharacterEllipsis
            });
        }
        g.Children.Add(col);
        Grid.SetColumn(col, 1);

        var statusBadgeText = status switch
        {
            SgwEntryStatus.UpdateAvailable => GrafxLoc.T("CatalogUpdateBtn"),
            SgwEntryStatus.Installed => GrafxLoc.T("CatalogInstalledBadge"),
            _ => game.DisplaySize
        };
        Color statusColor = status switch
        {
            SgwEntryStatus.UpdateAvailable => stormGreen,
            SgwEntryStatus.Installed => Color.Parse("#06B6D4"),
            _ => platColor
        };
        var rightPill = BentoRomCard.CreateTagBadge(statusBadgeText, statusColor, status != SgwEntryStatus.NotInstalled);
        rightPill.VerticalAlignment = VerticalAlignment.Center;
        g.Children.Add(rightPill);
        Grid.SetColumn(rightPill, 2);

        row.Child = g;
        row.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _selectedGame = game;
            RebuildMasterAndDetail();
        };
        return row;
    }

    private void RenderDetailPane(SgwCatalogGame? game, SgwGameUpdateInfo? updateInfo, SgwEntryStatus status, CancellationToken coverCt)
    {
        _detailStack.Children.Clear();
        if (game == null)
        {
            _detailStack.Children.Add(new TextBlock
            {
                Text = GrafxLoc.T("InspectorSelectInList"),
                FontSize = 12.5,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            return;
        }

        Color platColor = GetPlatformColor(game.Platform);
        Color stormGreen = Color.Parse("#10B981");

        // 1. Large Regional Boxart + Title + Badges
        var coverBox = new Border
        {
            Height = 190,
            CornerRadius = new CornerRadius(12),
            ClipToBounds = true,
            BorderThickness = new Thickness(1),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, platColor.R, platColor.G, platColor.B)),
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(75, platColor.R, platColor.G, platColor.B), 0.0),
                    new GradientStop(StormThemeBrushes.IsDark ? Color.FromArgb(200, 12, 16, 28) : Color.FromArgb(230, 241, 245, 249), 1.0)
                }
            }
        };
        var coverLayer = new Grid();
        var placeholderIcon = new AuroraVectorIcon
        {
            Kind = game.HasTranslation ? AuroraIconKind.AiTranslatorSpark : AuroraIconKind.RomCartridge,
            Size = 44,
            CustomColorOverride = new SolidColorBrush(game.IsStormTeam ? stormGreen : platColor),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        coverLayer.Children.Add(placeholderIcon);
        var coverImg = new Image { Stretch = Stretch.Uniform };
        coverLayer.Children.Add(coverImg);
        coverBox.Child = coverLayer;
        _detailStack.Children.Add(coverBox);
        LoadCoverAsync(game, coverImg, placeholderIcon, coverCt);

        _detailStack.Children.Add(new TextBlock
        {
            Text = game.Title,
            FontSize = 16,
            FontWeight = FontWeight.Black,
            Foreground = StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        });
        if (!string.IsNullOrWhiteSpace(game.OriginalTitle) &&
            !string.Equals(game.OriginalTitle, game.Title, StringComparison.OrdinalIgnoreCase))
        {
            _detailStack.Children.Add(new TextBlock
            {
                Text = game.OriginalTitle,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
        }

        var badges = new WrapPanel { Orientation = Orientation.Horizontal };
        badges.Children.Add(BentoRomCard.CreateTagBadge(ResolveFullPlatformLabel(game), platColor, true));
        foreach (string reg in SgwCatalogService.SplitRegionStrings(game.Regions))
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge(GrafxLoc.LocalizeRegion(reg), Color.Parse("#38BDF8"), false));
        }
        if (game.IsStormTeam)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("STORM TEAM", stormGreen, true));
        }
        else if (game.HasTranslation || game.IsRussianTranslation)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("RUS", Color.Parse("#EC4899"), true));
        }
        string detailCoverage = BuildCoveragePillText(game);
        if (!string.IsNullOrWhiteSpace(detailCoverage))
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge(detailCoverage, Color.Parse("#06B6D4"), false));
        }
        if (game.HasRetroAchievements)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("RetroAchievements", Color.Parse("#F59E0B"), true));
        }
        _detailStack.Children.Add(badges);

        if (updateInfo != null)
        {
            string reasonKey = updateInfo.Kind switch
            {
                SgwUpdateKind.TranslationAvailable => "CatalogReasonRusAvailable",
                SgwUpdateKind.TranslationUpdate => "CatalogReasonTransUpdate",
                _ => game.IsTranslationRelease ? "CatalogReasonTransUpdate" : "CatalogReasonNewVersion",
            };
            _detailStack.Children.Add(new TextBlock
            {
                Text = $"{GrafxLoc.T(reasonKey)} ({updateInfo.LocalVersion} -> {updateInfo.RemoteVersion})",
                FontSize = 11.5,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(stormGreen),
                TextWrapping = TextWrapping.Wrap
            });
        }

        _detailStack.Children.Add(new Border { Height = 1, Background = StormThemeBrushes.SubtleBorder });

        // 2. Aligned Metadata Table
        var metaGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("140,*"),
            ColumnSpacing = 8,
            RowSpacing = 4
        };
        void AddMetaRow(string label, string? value, IBrush? valueBrush = null)
        {
            if (string.IsNullOrWhiteSpace(value)) return;
            int r = metaGrid.RowDefinitions.Count;
            metaGrid.RowDefinitions.Add(new RowDefinition(GridLength.Auto));

            var lbl = new TextBlock
            {
                Text = label,
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextTrimming = TextTrimming.CharacterEllipsis,
                VerticalAlignment = VerticalAlignment.Top
            };
            var val = new TextBlock
            {
                Text = value,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = valueBrush ?? StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap,
                VerticalAlignment = VerticalAlignment.Top
            };
            metaGrid.Children.Add(lbl);
            Grid.SetRow(lbl, r);
            metaGrid.Children.Add(val);
            Grid.SetRow(val, r);
            Grid.SetColumn(val, 1);
        }

        var splitRegions = SgwCatalogService.SplitRegionStrings(game.Regions);
        if (splitRegions.Count > 0)
        {
            AddMetaRow(GrafxLoc.T("CatalogMetaRegion"), string.Join(", ", splitRegions.Select(GrafxLoc.LocalizeRegion)));
        }
        AddMetaRow(GrafxLoc.T("CatalogMetaVersion"), game.CleanVersion);
        AddMetaRow(GrafxLoc.T("CatalogMetaCodeName"), game.CodeName);
        AddMetaRow(GrafxLoc.T("CatalogMetaTitleId"), game.SerialId);

        string translatorBase = game.EffectiveTranslator;
        if (!string.IsNullOrWhiteSpace(translatorBase))
        {
            string translatorDisplay = translatorBase;
            if (game.IsStormTeam || game.HasTranslation)
            {
                var extras = new List<string>();
                string transType = game.DisplayTranslationType;
                if (!string.IsNullOrWhiteSpace(transType)) extras.Add(transType);
                if (game.TranslationProgress.HasValue) extras.Add($"{game.TranslationProgress.Value}%");
                if (extras.Count > 0) translatorDisplay = $"{translatorBase} ({string.Join(" ", extras)})";
            }
            AddMetaRow(
                GrafxLoc.T("CatalogMetaTranslator"),
                translatorDisplay,
                (game.IsStormTeam || game.HasTranslation) ? new SolidColorBrush(stormGreen) : null);
        }

        AddMetaRow(GrafxLoc.T("CatalogMetaTranslationVersion"), game.DisplayTranslationVersion);
        if (game.FileSizeBytes > 0 || (!string.IsNullOrWhiteSpace(game.SizeText) && game.DisplaySize != "-"))
        {
            AddMetaRow(GrafxLoc.T("CatalogMetaSize"), game.DisplaySize);
        }
        if (!string.IsNullOrWhiteSpace(game.Md5)) AddMetaRow("MD5:", game.Md5);
        _detailStack.Children.Add(metaGrid);

        // 3. Description & Translation Notes
        if (!string.IsNullOrWhiteSpace(game.Description))
        {
            _detailStack.Children.Add(new TextBlock
            {
                Text = game.Description,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                TextWrapping = TextWrapping.Wrap
            });
        }

        string notes = !string.IsNullOrWhiteSpace(game.TranslationNotes)
            ? game.TranslationNotes
            : string.Join("\n", new[] { game.Changelog, game.Fixes }.Where(s => !string.IsNullOrWhiteSpace(s)).Distinct());

        if (!string.IsNullOrWhiteSpace(notes))
        {
            var notesCard = new Border
            {
                CornerRadius = new CornerRadius(8),
                Padding = new Thickness(10, 8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };
            notesCard.Child = new TextBlock
            {
                Text = notes,
                FontSize = 11,
                Foreground = StormThemeBrushes.BodyText,
                TextWrapping = TextWrapping.Wrap
            };
            _detailStack.Children.Add(notesCard);
        }

        // 4. Primary Action Button (4-Chunk Parallel Download)
        bool canDownload = !_isDownloading && (game.FileExists || !string.IsNullOrWhiteSpace(game.DownloadUrl));
        Color stormRed = Color.Parse("#EF4444");

        IBrush btnBg;
        IBrush btnBorder;
        IBrush btnFg;
        string btnLabel;
        switch (status)
        {
            case SgwEntryStatus.UpdateAvailable:
                btnBg = new SolidColorBrush(stormGreen);
                btnBorder = new SolidColorBrush(stormGreen);
                btnFg = Brushes.White;
                btnLabel = GrafxLoc.T("CatalogUpdateBtn");
                break;
            case SgwEntryStatus.Installed:
                btnBg = new SolidColorBrush(Color.FromArgb(36, stormGreen.R, stormGreen.G, stormGreen.B));
                btnBorder = new SolidColorBrush(stormGreen);
                btnFg = new SolidColorBrush(stormGreen);
                btnLabel = GrafxLoc.T("CatalogInstalledBadge");
                break;
            default:
                btnBg = new SolidColorBrush(stormRed);
                btnBorder = new SolidColorBrush(stormRed);
                btnFg = Brushes.White;
                btnLabel = GrafxLoc.T("CatalogDownloadBtn");
                break;
        }

        var actionBtn = new Border
        {
            Height = 38,
            HorizontalAlignment = HorizontalAlignment.Stretch,
            CornerRadius = new CornerRadius(9),
            Background = btnBg,
            BorderBrush = btnBorder,
            BorderThickness = new Thickness(1),
            Opacity = canDownload ? 1.0 : 0.5,
            Cursor = canDownload ? new Cursor(StandardCursorType.Hand) : new Cursor(StandardCursorType.Arrow),
            Child = new TextBlock
            {
                Text = btnLabel,
                FontSize = 12.5,
                FontWeight = FontWeight.Bold,
                Foreground = btnFg,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
        if (status == SgwEntryStatus.UpdateAvailable && updateInfo != null)
        {
            ToolTip.SetTip(actionBtn, GrafxLoc.T("CatalogUpdateTooltip"));
        }
        if (canDownload)
        {
            actionBtn.PointerPressed += async (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                await StartCatalogDownloadAsync(game, updateInfo?.LocalRom);
            };
        }
        _detailStack.Children.Add(actionBtn);
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _coverCts?.Cancel();
        _coverCts?.Dispose();
        _coverCts = null;
        _downloadCts?.Cancel();
        base.OnDetachedFromVisualTree(e);
    }

    private void LoadCoverAsync(SgwCatalogGame game, Image targetImage, Control fallback, CancellationToken ct)
    {
        if (game.GameId <= 0 || ct.IsCancellationRequested) return;
        _ = Task.Run(async () =>
        {
            bool acquired = false;
            try
            {
                await _coverSemaphore.WaitAsync(ct).ConfigureAwait(false);
                acquired = true;
                if (ct.IsCancellationRequested) return;
                string? path = await StormGrafxUiState.Instance.CatalogService.GetOrDownloadCoverPathAsync(game, ct).ConfigureAwait(false);
                if (ct.IsCancellationRequested || string.IsNullOrWhiteSpace(path)) return;
                await Dispatcher.UIThread.InvokeAsync(() =>
                {
                    if (ct.IsCancellationRequested) return;
                    var bmp = BitmapHelper.LoadBitmapCached(path);
                    if (bmp != null)
                    {
                        targetImage.Source = bmp;
                        fallback.IsVisible = false;
                    }
                });
            }
            catch (OperationCanceledException)
            {
            }
            finally
            {
                if (acquired) _coverSemaphore.Release();
            }
        }, ct);
    }

    private async Task StartCatalogDownloadAsync(SgwCatalogGame game, GrafxRomRecord? replacingRom)
    {
        if (_isDownloading) return;
        _isDownloading = true;
        _downloadCts = new CancellationTokenSource();

        _dlTitleText.Text = string.Format(CultureInfo.InvariantCulture, GrafxLoc.T("CatalogDownloadingFmt"), game.Title);
        _dlProgressBar.Value = 0;
        _dlProgressBar.IsIndeterminate = game.FileSizeBytes <= 0;
        _dlStatsText.Text = game.DisplaySize;
        _dlSpeedText.Text = string.Empty;
        _dlPercentText.Text = string.Empty;
        _downloadBanner.IsVisible = true;
        RebuildMasterAndDetail();

        var progress = new Progress<SgwDownloadProgress>(p =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                long total = p.TotalBytes > 0 ? p.TotalBytes : game.FileSizeBytes;
                if (total > 1)
                {
                    _dlProgressBar.IsIndeterminate = false;
                    double pct = Math.Clamp((double)p.DownloadedBytes * 100.0 / total, 0.0, 100.0);
                    _dlProgressBar.Value = pct;
                    _dlStatsText.Text = GrafxLoc.Format(
                        "ProgressMbOfMbFmt",
                        p.DownloadedBytes / (1024.0 * 1024.0),
                        total / (1024.0 * 1024.0));
                    _dlPercentText.Text = $"{(int)pct}%";
                }
                else if (!string.IsNullOrWhiteSpace(p.StatusText))
                {
                    _dlStatsText.Text = p.StatusText;
                }
                _dlSpeedText.Text = p.SpeedMbPerSec > 0.05
                    ? string.Format(CultureInfo.InvariantCulture, GrafxLoc.T("UpdateSpeedMbFmt"), p.SpeedMbPerSec)
                    : string.Empty;
            });
        });

        try
        {
            var res = await StormGrafxUiState.Instance.DownloadCatalogGameAsync(game, replacingRom, progress, _downloadCts.Token);
            if (!res.Success)
            {
                string errText = res.HttpStatusCode == 404
                    ? GrafxLoc.T("CatalogHttp404Error")
                    : (res.ErrorMessage ?? GrafxLoc.T("CommonError"));
                StormGrafxUiState.Instance.NotifyStatus(errText);
            }
        }
        catch (OperationCanceledException)
        {
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("CatalogCancelBtn"));
        }
        catch (Exception ex)
        {
            StormGrafxUiState.Instance.NotifyStatus(ex.Message);
        }
        finally
        {
            _isDownloading = false;
            _downloadBanner.IsVisible = false;
            _downloadCts?.Dispose();
            _downloadCts = null;
            UpdateChipLabelsAndStyles();
            RebuildMasterAndDetail();
        }
    }

    private static (Border Btn, TextBlock Label) CreateHeaderButton(AuroraIconKind icon, string label, Action onClick)
    {
        var btn = new Border
        {
            Height = 32,
            Padding = new Thickness(10, 4),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            FontWeight = FontWeight.Medium,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        row.Children.Add(tb);
        btn.Child = row;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return (btn, tb);
    }
}
