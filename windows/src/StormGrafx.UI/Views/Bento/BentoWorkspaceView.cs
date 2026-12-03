// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormGrafx.Core.Library;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Bento;

public class BentoWorkspaceView : Grid
{
    private readonly WrapPanel _chipsPanel;
    private readonly WrapPanel _modChipsPanel;
    private readonly WrapPanel _romsWrapPanel;
    private readonly ScrollViewer _workspaceScroll;
    private readonly StackPanel _workspaceStack;
    private readonly CollectorTableView _collectorTable;
    private readonly BentoHeroCard _heroCard;
    private readonly BentoHardwareCard _hwCard;
    private readonly Border _viewToggleBtn;
    private readonly TextBlock _viewToggleLabel;
    private readonly Border _scanBtn;
    private readonly TextBlock _scanLabel;
    private readonly Border _sgwUpdatesBanner;
    private readonly TextBlock _sgwUpdatesBannerText;
    private readonly TextBlock _sgwUpdatesOpenLabel;
    private readonly Border _biosMissingBanner;
    private readonly TextBlock _biosMissingBannerText;
    private readonly TextBlock _biosImportLabel;
    private StormPlatform _lastMissingBiosPlatform = StormPlatform.None;
    private string _lastRenderKey = string.Empty;
    private readonly Border _quickJumpRail;
    private readonly StackPanel _quickJumpStack;
    private readonly Border _quickJumpBubble;
    private readonly TextBlock _quickJumpBubbleText;
    private readonly List<(string Bucket, BentoRomCard FirstCard, Border ItemBorder, TextBlock ItemLabel)> _quickJumpItems = [];
    private readonly List<(GrafxPlatformFilter Filter, Color Accent, Border Chip, TextBlock Label)> _chips = [];
    private readonly List<(string ModFilter, Border Chip, TextBlock Label)> _modChips = [];
    private string _lastModChipsKey = string.Empty;
    private DispatcherTimer? _smoothScrollTimer;
    private double _scrollStartY;
    private double _scrollTargetY;
    private long _scrollStartTick;
    private bool _isDraggingRail;
    private int _activeRailIndex = -1;

    public BentoWorkspaceView()
    {
        Margin = new Thickness(16, 0, 16, 0);
        RowDefinitions = new RowDefinitions("Auto,Auto,*");

        var controlsBar = new Grid
        {
            Margin = new Thickness(0, 8, 0, 6),
            ColumnDefinitions = new ColumnDefinitions("*,Auto")
        };

        _chipsPanel = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        AddChip(GrafxPlatformFilter.All, AuroraIconKind.FilterFunnel, GrafxLoc.T("FilterAll"), Color.Parse("#38BDF8"));
        foreach (var plat in GrafxAppSettings.AllNecPlatforms)
        {
            var filterVal = (GrafxPlatformFilter)(int)plat;
            var icon = plat is StormPlatform.Pc6001 or StormPlatform.Pc6601 or StormPlatform.Pc8001
                or StormPlatform.Pc8801 or StormPlatform.Pc9801 or StormPlatform.Pc9821
                ? AuroraIconKind.SettingsCore
                : (plat is StormPlatform.TgCd or StormPlatform.Pcfx ? AuroraIconKind.ShaderPrism : AuroraIconKind.RomCartridge);
            AddChip(filterVal, icon, GrafxRomRecord.GetPlatformFullName(plat), StormGrafxUiState.GetPlatformBadgeColor(plat));
        }
        AddChip(GrafxPlatformFilter.Favorites, AuroraIconKind.StarFavorite, GrafxLoc.T("FilterFavorites"), Color.Parse("#EF4444"));
        AddChip(GrafxPlatformFilter.WithAchievements, AuroraIconKind.SpeedGauge, GrafxLoc.T("FilterWithAchievements"), Color.Parse("#06B6D4"));
        controlsBar.Children.Add(_chipsPanel);

        var rightStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        (_viewToggleBtn, _viewToggleLabel) = CreateActionButton(AuroraIconKind.LibraryGrid, GrafxLoc.T("ViewTable"), () =>
        {
            var next = StormGrafxUiState.Instance.ActiveViewMode == GrafxViewMode.BentoCards
                ? GrafxViewMode.CollectorTable
                : GrafxViewMode.BentoCards;
            StormGrafxUiState.Instance.SetViewMode(next);
        });
        (_scanBtn, _scanLabel) = CreateActionButton(AuroraIconKind.FolderVault, GrafxLoc.T("BtnAddFolder"), async () => await PickAndScanFolderAsync());
        rightStack.Children.Add(_viewToggleBtn);
        rightStack.Children.Add(_scanBtn);
        controlsBar.Children.Add(rightStack);
        Grid.SetColumn(rightStack, 1);

        Children.Add(controlsBar);
        Grid.SetRow(controlsBar, 0);

        _modChipsPanel = new WrapPanel
        {
            Orientation = Orientation.Horizontal,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 0, 0, 4),
            IsVisible = false
        };
        Children.Add(_modChipsPanel);
        Grid.SetRow(_modChipsPanel, 1);

        var topBento = new Grid
        {
            Margin = new Thickness(0, 0, 0, 10),
            ColumnDefinitions = new ColumnDefinitions("*,330"),
            RowDefinitions = new RowDefinitions("Auto")
        };
        _heroCard = new BentoHeroCard();
        _hwCard = new BentoHardwareCard();
        topBento.Children.Add(_heroCard);
        topBento.Children.Add(_hwCard);
        Grid.SetColumn(_hwCard, 1);

        _romsWrapPanel = new WrapPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Left };
        _collectorTable = new CollectorTableView { IsVisible = false, MinHeight = 340 };

        _sgwUpdatesBannerText = new TextBlock
        {
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        };
        _sgwUpdatesOpenLabel = new TextBlock
        {
            Text = GrafxLoc.T("CatalogBannerOpenUpdates"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        var openUpdatesBtn = new Border
        {
            Padding = new Thickness(12, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.Parse("#10B981")),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _sgwUpdatesOpenLabel
        };
        openUpdatesBtn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormGrafxUiState.Instance.RequestCatalogUpdates();
        };
        var bannerGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"),
            ColumnSpacing = 10
        };
        bannerGrid.Children.Add(new AuroraVectorIcon
        {
            Kind = AuroraIconKind.UpdateRocket,
            Size = 18,
            CustomColorOverride = new SolidColorBrush(Color.Parse("#10B981")),
            VerticalAlignment = VerticalAlignment.Center
        });
        bannerGrid.Children.Add(_sgwUpdatesBannerText);
        Grid.SetColumn(_sgwUpdatesBannerText, 1);
        bannerGrid.Children.Add(openUpdatesBtn);
        Grid.SetColumn(openUpdatesBtn, 2);
        _sgwUpdatesBanner = new Border
        {
            IsVisible = false,
            Margin = new Thickness(0, 0, 0, 8),
            Padding = new Thickness(12, 8),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(28, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            Child = bannerGrid
        };

        _biosMissingBannerText = new TextBlock
        {
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        };
        _biosImportLabel = new TextBlock
        {
            Text = GrafxLoc.T("BiosImportBtn"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        var importBiosBtn = new Border
        {
            Padding = new Thickness(12, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.Parse("#EF4444")),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _biosImportLabel
        };
        importBiosBtn.PointerPressed += async (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            await ImportBiosFromBannerAsync();
        };
        var openBiosSettingsBtn = new Border
        {
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = new SolidColorBrush(Color.Parse("#EF4444")),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock { Text = GrafxLoc.T("MenuSettings"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center }
        };
        openBiosSettingsBtn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _biosMissingBanner.IsVisible = false;
            StormGrafxUiState.Instance.RequestSettingsTab(0);
        };
        var biosActionsWrap = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        biosActionsWrap.Children.Add(importBiosBtn);
        biosActionsWrap.Children.Add(openBiosSettingsBtn);
        var biosBannerGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"), ColumnSpacing = 10 };
        biosBannerGrid.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.InfoCrystal, Size = 18, CustomColorOverride = new SolidColorBrush(Color.Parse("#EF4444")), VerticalAlignment = VerticalAlignment.Center });
        biosBannerGrid.Children.Add(_biosMissingBannerText);
        Grid.SetColumn(_biosMissingBannerText, 1);
        biosBannerGrid.Children.Add(biosActionsWrap);
        Grid.SetColumn(biosActionsWrap, 2);
        _biosMissingBanner = new Border
        {
            IsVisible = false,
            Margin = new Thickness(0, 0, 0, 8),
            Padding = new Thickness(12, 8),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(32, 239, 68, 68)),
            BorderBrush = new SolidColorBrush(Color.Parse("#EF4444")),
            BorderThickness = new Thickness(1),
            Child = biosBannerGrid
        };

        _workspaceStack = new StackPanel { Spacing = 4 };
        _workspaceStack.Children.Add(_biosMissingBanner);
        _workspaceStack.Children.Add(_sgwUpdatesBanner);
        _workspaceStack.Children.Add(topBento);
        _workspaceStack.Children.Add(_romsWrapPanel);
        _workspaceStack.Children.Add(_collectorTable);

        _workspaceScroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 10, 12),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            Content = _workspaceStack
        };

        _quickJumpStack = new StackPanel
        {
            Orientation = Orientation.Vertical,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        _quickJumpRail = new Border
        {
            IsVisible = false,
            Width = 24,
            Margin = new Thickness(4, 6, 0, 10),
            Padding = new Thickness(2, 6),
            CornerRadius = new CornerRadius(12),
            BorderThickness = new Thickness(1),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center,
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _quickJumpStack
        };
        _quickJumpRail.PointerPressed += OnQuickJumpPointerPressed;
        _quickJumpRail.PointerMoved += OnQuickJumpPointerMoved;
        _quickJumpRail.PointerReleased += OnQuickJumpPointerReleased;
        _quickJumpRail.PointerCaptureLost += (_, _) => EndRailDrag();

        _quickJumpBubbleText = new TextBlock
        {
            FontSize = 16,
            FontWeight = FontWeight.Black,
            Foreground = Brushes.White,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            TextAlignment = TextAlignment.Center
        };
        _quickJumpBubble = new Border
        {
            IsVisible = false,
            IsHitTestVisible = false,
            Width = 38,
            Height = 38,
            CornerRadius = new CornerRadius(12),
            Margin = new Thickness(0, 0, 32, 0),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center,
            Child = _quickJumpBubbleText
        };

        var workspaceBodyGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
        workspaceBodyGrid.Children.Add(_workspaceScroll);
        workspaceBodyGrid.Children.Add(_quickJumpBubble);
        workspaceBodyGrid.Children.Add(_quickJumpRail);
        Grid.SetColumn(_quickJumpRail, 1);

        Children.Add(workspaceBodyGrid);
        Grid.SetRow(workspaceBodyGrid, 2);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool stacked = Bounds.Width < 880;
                if (stacked)
                {
                    topBento.ColumnDefinitions = new ColumnDefinitions("*");
                    topBento.RowDefinitions = new RowDefinitions("Auto,Auto");
                    Grid.SetColumn(_hwCard, 0);
                    Grid.SetRow(_hwCard, 1);
                    _heroCard.Margin = new Thickness(0, 0, 0, 8);
                }
                else
                {
                    topBento.ColumnDefinitions = new ColumnDefinitions("*,330");
                    topBento.RowDefinitions = new RowDefinitions("Auto");
                    Grid.SetColumn(_hwCard, 1);
                    Grid.SetRow(_hwCard, 0);
                    _heroCard.Margin = new Thickness(0, 0, 8, 8);
                }
                double reserve = stacked ? 68 : 250;
                _collectorTable.Height = Math.Max(340, Bounds.Height - reserve);
                UpdateQuickJumpLayoutDensity();
            }
        };

        StormGrafxUiState.Instance.Library.LibraryChanged += () => Dispatcher.UIThread.Post(RefreshGrid);
        StormGrafxUiState.Instance.FilterChanged += RefreshGrid;
        StormGrafxUiState.Instance.SettingsSaved += RefreshGrid;
        StormGrafxUiState.Instance.EmulationStopped += RefreshGrid;
        StormGrafxUiState.Instance.StateChanged += RefreshGrid;
        StormGrafxUiState.Instance.RomUpdatesChanged += () => Dispatcher.UIThread.Post(RefreshUpdateBanner);
        StormGrafxUiState.Instance.BiosMissingRequested += (plat, report) => Dispatcher.UIThread.Post(() =>
        {
            _lastMissingBiosPlatform = plat;
            string reqList = string.Join(", ", report.Entries.Where(e => e.Required && e.Status == BiosStatusKind.MissingRequired).Select(e => e.ExpectedFile));
            if (string.IsNullOrWhiteSpace(reqList)) reqList = string.Join(", ", report.ExpectedFiles);
            _biosMissingBannerText.Foreground = StormThemeBrushes.PrimaryText;
            _biosMissingBannerText.Text = string.IsNullOrWhiteSpace(reqList)
                ? GrafxLoc.Format("BiosMissingRequiredFmt", GrafxRomRecord.GetPlatformFullName(plat))
                : $"{GrafxLoc.Format("BiosMissingRequiredFmt", GrafxRomRecord.GetPlatformFullName(plat))} ({reqList})";
            _biosMissingBanner.IsVisible = true;
        });
        StormGrafxUiState.Instance.EmulationStarted += _ => Dispatcher.UIThread.Post(() => _biosMissingBanner.IsVisible = false);
        StormGrafxUiState.Instance.RomSelected += selected =>
        {
            _biosMissingBanner.IsVisible = false;
            UpdateSelectionVisual(selected);
        };
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, () =>
        {
            UpdateChipStyles();
            UpdateActionButtonBrushes();
            RefreshUpdateBanner();
            RefreshGrid();
        });

        UpdateChipStyles();
        UpdateActionButtonBrushes();
        RefreshUpdateBanner();
        RefreshGrid();
    }

    private void ApplyLocalization()
    {
        foreach (var item in _chips)
        {
            if (item.Filter == GrafxPlatformFilter.All) item.Label.Text = GrafxLoc.T("FilterAll");
            else if (item.Filter == GrafxPlatformFilter.Favorites) item.Label.Text = GrafxLoc.T("FilterFavorites");
            else if (item.Filter == GrafxPlatformFilter.WithAchievements) item.Label.Text = GrafxLoc.T("FilterWithAchievements");
        }
        _scanLabel.Text = GrafxLoc.T("BtnAddFolder");
        bool isTable = StormGrafxUiState.Instance.ActiveViewMode == GrafxViewMode.CollectorTable;
        _viewToggleLabel.Text = isTable ? GrafxLoc.T("ViewGrid") : GrafxLoc.T("ViewTable");
        RefreshUpdateBanner();
        _heroCard.ApplyLocalization();
        _hwCard.ApplyLocalization();
        _collectorTable.ApplyLocalization();
        RefreshGrid();
    }

    private void AddChip(GrafxPlatformFilter filter, AuroraIconKind icon, string label, Color accent)
    {
        var chip = new Border
        {
            Height = 32,
            Padding = new Thickness(12, 4),
            Margin = new Thickness(0, 0, 8, 6),
            CornerRadius = new CornerRadius(16),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var stack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        stack.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = label, FontSize = 11.5, FontWeight = FontWeight.SemiBold, VerticalAlignment = VerticalAlignment.Center };
        stack.Children.Add(tb);
        chip.Child = stack;

        chip.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormGrafxUiState.Instance.SetFilter(filter);
            UpdateChipStyles();
        };

        _chipsPanel.Children.Add(chip);
        _chips.Add((filter, accent, chip, tb));
    }

    private void UpdateChipStyles()
    {
        var active = StormGrafxUiState.Instance.ActiveFilter;
        string? activeMod = StormGrafxUiState.Instance.ActiveModFilter;
        foreach (var item in _chips)
        {
            bool sel = item.Filter == active && (item.Filter != GrafxPlatformFilter.All || string.IsNullOrEmpty(activeMod));
            item.Chip.Background = sel
                ? new SolidColorBrush(Color.FromArgb(80, item.Accent.R, item.Accent.G, item.Accent.B))
                : StormThemeBrushes.RowSurface;
            item.Chip.BorderBrush = sel
                ? new SolidColorBrush(item.Accent)
                : StormThemeBrushes.SubtleBorder;
            item.Label.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
        }

        foreach (var item in _modChips)
        {
            bool sel = string.Equals(item.ModFilter, activeMod, StringComparison.OrdinalIgnoreCase);
            bool isRus = item.ModFilter == RomModTagExtractor.AnyModSentinel || RomModTagExtractor.IsRussianModTag(item.ModFilter);
            Color modAccent = isRus ? Color.Parse("#10B981") : Color.Parse("#F59E0B");
            item.Label.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
            item.Chip.Background = sel
                ? new SolidColorBrush(Color.FromArgb(80, modAccent.R, modAccent.G, modAccent.B))
                : StormThemeBrushes.RowSurface;
            item.Chip.BorderBrush = sel
                ? new SolidColorBrush(modAccent)
                : new SolidColorBrush(Color.FromArgb(100, modAccent.R, modAccent.G, modAccent.B));
        }
    }

    private void RebuildModChipsIfNeeded()
    {
        var (totalModCount, options) = StormGrafxUiState.Instance.GetAvailableModOptions();
        string key = $"{GrafxLoc.CurrentLanguage}|{totalModCount}|{string.Join(",", options.Select(o => $"{o.Tag}:{o.Count}"))}";
        if (key == _lastModChipsKey) return;
        _lastModChipsKey = key;

        _modChipsPanel.Children.Clear();
        _modChips.Clear();

        if (options.Count == 0)
        {
            _modChipsPanel.IsVisible = false;
            return;
        }

        _modChipsPanel.IsVisible = true;
        AddModChip(RomModTagExtractor.AnyModSentinel, $"{GrafxLoc.T("ModFilterAll")} ({totalModCount})");
        foreach (var (tag, count) in options)
        {
            AddModChip(tag, $"{tag} ({count})");
        }
    }

    private void AddModChip(string modFilter, string label)
    {
        var chip = new Border
        {
            Height = 28,
            Padding = new Thickness(10, 3),
            Margin = new Thickness(0, 0, 8, 4),
            CornerRadius = new CornerRadius(14),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var tb = new TextBlock
        {
            Text = label,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center
        };
        chip.Child = tb;

        chip.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormGrafxUiState.Instance.SetModFilter(modFilter);
            UpdateChipStyles();
        };

        _modChipsPanel.Children.Add(chip);
        _modChips.Add((modFilter, chip, tb));
    }

    private static (Border Button, TextBlock Label) CreateActionButton(AuroraIconKind icon, string label, Action onClick)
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
        var stack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        stack.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = label, FontSize = 11.5, FontWeight = FontWeight.Medium, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        stack.Children.Add(tb);
        btn.Child = stack;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return (btn, tb);
    }

    private void RefreshUpdateBanner()
    {
        int count = StormGrafxUiState.Instance.AvailableRomUpdates.Count;
        _sgwUpdatesBanner.IsVisible = count > 0;
        if (count > 0)
        {
            _sgwUpdatesBannerText.Foreground = StormThemeBrushes.PrimaryText;
            _sgwUpdatesBannerText.Text = string.Format(
                System.Globalization.CultureInfo.InvariantCulture,
                GrafxLoc.T("CatalogBannerUpdatesFmt"),
                count);
            _sgwUpdatesOpenLabel.Text = GrafxLoc.T("CatalogBannerOpenUpdates");
        }
    }

    private void UpdateActionButtonBrushes()
    {
        _viewToggleBtn.Background = StormThemeBrushes.RowSurface;
        _viewToggleBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _viewToggleLabel.Foreground = StormThemeBrushes.PrimaryText;
        _scanBtn.Background = StormThemeBrushes.RowSurface;
        _scanBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _scanLabel.Foreground = StormThemeBrushes.PrimaryText;
        _quickJumpRail.Background = StormThemeBrushes.CardSurface;
        _quickJumpRail.BorderBrush = StormThemeBrushes.SubtleBorder;
        _quickJumpBubble.Background = StormThemeBrushes.Accent;
        UpdateQuickJumpHighlight();
    }

    private void UpdateSelectionVisual(GrafxRomRecord? selected)
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(() => UpdateSelectionVisual(selected));
            return;
        }
        foreach (var child in _romsWrapPanel.Children)
        {
            if (child is BentoRomCard card)
            {
                bool isSel = selected != null && string.Equals(selected.FilePath, card.Rom.FilePath, StringComparison.OrdinalIgnoreCase);
                card.UpdateSelectedState(isSel);
            }
        }
    }

    private async Task ImportBiosFromBannerAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
        {
            Title = GrafxLoc.T("BiosImportBtn"),
            AllowMultiple = false
        });
        string? filePath = files.Count > 0 ? files[0].TryGetLocalPath() : null;
        if (string.IsNullOrWhiteSpace(filePath)) return;

        var s = StormGrafxUiState.Instance.Settings;
        var (ok, targetName, _, _) = BiosInspection.ImportBiosFile(filePath, s.BiosDirectoryPath);
        if (ok)
        {
            StormGrafxUiState.Instance.NotifyStatus($"{GrafxLoc.T("BiosTitle")}: {targetName}");
            var plat = _lastMissingBiosPlatform != StormPlatform.None
                ? _lastMissingBiosPlatform
                : (StormGrafxUiState.Instance.SelectedRom?.Platform ?? StormPlatform.TgCd);
            var report = BiosInspection.InspectSystem(plat, s.BiosDirectoryPath);
            if (report.IsReady)
            {
                _biosMissingBanner.IsVisible = false;
                if (StormGrafxUiState.Instance.SelectedRom != null)
                {
                    StormGrafxUiState.Instance.StartEmulation(StormGrafxUiState.Instance.SelectedRom);
                }
            }
        }
    }

    private async Task PickAndScanFolderAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null)
        {
            await StormGrafxUiState.Instance.Library.ScanDirectoriesAsync(StormGrafxUiState.Instance.Settings.RomDirectories);
            return;
        }

        var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions
        {
            Title = GrafxLoc.T("PickRomFolderTitle"),
            AllowMultiple = false
        });
        string? folderPath = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(folderPath) && Directory.Exists(folderPath))
        {
            if (!StormGrafxUiState.Instance.Settings.RomDirectories.Contains(folderPath, StringComparer.OrdinalIgnoreCase))
            {
                StormGrafxUiState.Instance.Settings.RomDirectories.Add(folderPath);
                StormGrafxUiState.Instance.SaveSettings();
            }
            await StormGrafxUiState.Instance.Library.ScanDirectoriesAsync(StormGrafxUiState.Instance.Settings.RomDirectories);
            StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.Format("FolderAddedFmt", folderPath));
        }
    }

    private void RefreshGrid()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(RefreshGrid);
            return;
        }
        RebuildModChipsIfNeeded();
        UpdateChipStyles();
        bool isTable = StormGrafxUiState.Instance.ActiveViewMode == GrafxViewMode.CollectorTable;
        _viewToggleLabel.Text = isTable ? GrafxLoc.T("ViewGrid") : GrafxLoc.T("ViewTable");
        _romsWrapPanel.IsVisible = !isTable;
        _collectorTable.IsVisible = isTable;

        if (!isTable)
        {
            var filtered = StormGrafxUiState.Instance.GetFilteredRoms();
            var state = StormGrafxUiState.Instance;
            string renderKey = $"{state.ActiveNavSection}|{state.ActiveFilter}|{state.ActiveModFilter}|{state.ActiveSort}|{state.SearchQuery}|{AuroraThemeManager.Instance.CurrentTheme.Id}|{AuroraThemeManager.Instance.CurrentAccentOverride}|{GrafxLoc.CurrentLanguage}|{filtered.Count}|{string.Join(";", filtered.Select(r => $"{r.FilePath}:{r.IsFavorite}:{r.CoverLocalPath}"))}";
            if (renderKey == _lastRenderKey) return;
            _lastRenderKey = renderKey;
            _romsWrapPanel.Children.Clear();
            var cards = new List<BentoRomCard>();
            foreach (var rom in filtered)
            {
                var card = new BentoRomCard(rom);
                cards.Add(card);
                _romsWrapPanel.Children.Add(card);
            }
            if (cards.Count == 0)
            {
                var emptyBox = new Border
                {
                    Margin = new Thickness(0, 24, 0, 0),
                    Padding = new Thickness(24),
                    CornerRadius = new CornerRadius(14),
                    Background = StormThemeBrushes.GlassPanel,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var es = new StackPanel { Spacing = 10, HorizontalAlignment = HorizontalAlignment.Center };
                var addBtn = CreateActionButton(AuroraIconKind.FolderVault, GrafxLoc.T("BtnAddFolder"), async () => await PickAndScanFolderAsync());
                es.Children.Add(addBtn.Button);
                var drvWrap = new WrapPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Center };
                foreach (var drv in DriveInfo.GetDrives().Where(d => d.IsReady && (d.DriveType == DriveType.Fixed || d.DriveType == DriveType.Removable)).Take(5))
                {
                    string rootPath = drv.RootDirectory.FullName;
                    var db = CreateActionButton(AuroraIconKind.ImportBox, $"{GrafxLoc.T("EmptyQuickScanVolumes")}: {drv.Name}", async () =>
                    {
                        var settings = StormGrafxUiState.Instance.Settings;
                        if (!settings.RomDirectories.Contains(rootPath, StringComparer.OrdinalIgnoreCase))
                        {
                            settings.RomDirectories.Add(rootPath);
                            StormGrafxUiState.Instance.SaveSettings();
                        }
                        await StormGrafxUiState.Instance.Library.ScanDirectoriesAsync(settings.RomDirectories);
                    });
                    db.Button.Margin = new Thickness(4);
                    drvWrap.Children.Add(db.Button);
                }
                es.Children.Add(drvWrap);
                emptyBox.Child = es;
                _romsWrapPanel.Children.Add(emptyBox);
            }
            RebuildQuickJumpRail(cards);
        }
        else
        {
            _quickJumpRail.IsVisible = false;
            _quickJumpBubble.IsVisible = false;
            _collectorTable.RefreshRows();
        }
    }

    private void RebuildQuickJumpRail(List<BentoRomCard> cards)
    {
        _quickJumpStack.Children.Clear();
        _quickJumpItems.Clear();
        _activeRailIndex = -1;

        if (cards.Count < 2)
        {
            _quickJumpRail.IsVisible = false;
            return;
        }

        var bucketFirstCard = new Dictionary<string, BentoRomCard>(StringComparer.Ordinal);
        foreach (var card in cards)
        {
            string bucket = ResolveJumpBucket(card.Rom.GetDisplayTitle());
            if (!bucketFirstCard.ContainsKey(bucket))
            {
                bucketFirstCard[bucket] = card;
            }
        }

        var orderedBuckets = bucketFirstCard.Keys
            .OrderBy(GetBucketSortRank)
            .ToList();

        if (orderedBuckets.Count <= 1)
        {
            _quickJumpRail.IsVisible = false;
            return;
        }

        foreach (string bucket in orderedBuckets)
        {
            var tb = new TextBlock
            {
                Text = bucket,
                FontSize = 9.5,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.SecondaryText,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center,
                TextAlignment = TextAlignment.Center
            };
            var itemBorder = new Border
            {
                Width = 18,
                Height = 14,
                CornerRadius = new CornerRadius(5),
                Background = Brushes.Transparent,
                Child = tb
            };
            _quickJumpStack.Children.Add(itemBorder);
            _quickJumpItems.Add((bucket, bucketFirstCard[bucket], itemBorder, tb));
        }

        _quickJumpRail.IsVisible = true;
        UpdateQuickJumpLayoutDensity();
        UpdateQuickJumpHighlight();
    }

    private void UpdateQuickJumpLayoutDensity()
    {
        if (_quickJumpItems.Count == 0) return;
        double availH = Math.Max(180, (Bounds.Height > 0 ? Bounds.Height - 90 : 520));
        double itemH = Math.Clamp((availH - 12) / _quickJumpItems.Count, 9.0, 15.0);
        double fontSize = itemH >= 13.0 ? 9.5 : (itemH >= 11.0 ? 8.5 : 7.5);
        foreach (var item in _quickJumpItems)
        {
            item.ItemBorder.Height = itemH;
            item.ItemLabel.FontSize = fontSize;
        }
    }

    private void OnQuickJumpPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        if (_quickJumpItems.Count == 0) return;
        var pt = e.GetCurrentPoint(_quickJumpStack);
        if (!pt.Properties.IsLeftButtonPressed) return;
        _isDraggingRail = true;
        e.Pointer.Capture(_quickJumpRail);
        e.Handled = true;
        AuroraTactileFeedbackService.Instance.PlayClick();
        JumpToRailPoint(pt.Position);
    }

    private void OnQuickJumpPointerMoved(object? sender, PointerEventArgs e)
    {
        if (!_isDraggingRail || _quickJumpItems.Count == 0) return;
        var pos = e.GetPosition(_quickJumpStack);
        JumpToRailPoint(pos);
    }

    private void OnQuickJumpPointerReleased(object? sender, PointerReleasedEventArgs e)
    {
        if (_isDraggingRail)
        {
            e.Pointer.Capture(null);
            EndRailDrag();
        }
    }

    private void EndRailDrag()
    {
        _isDraggingRail = false;
        _quickJumpBubble.IsVisible = false;
    }

    private void JumpToRailPoint(Point posInStack)
    {
        if (_quickJumpItems.Count == 0 || _quickJumpStack.Bounds.Height <= 0) return;
        double ratio = Math.Clamp(posInStack.Y / _quickJumpStack.Bounds.Height, 0.0, 0.9999);
        int idx = Math.Clamp((int)(ratio * _quickJumpItems.Count), 0, _quickJumpItems.Count - 1);
        var chosen = _quickJumpItems[idx];

        _activeRailIndex = idx;
        UpdateQuickJumpHighlight();

        _quickJumpBubbleText.Text = chosen.Bucket;
        _quickJumpBubble.Background = StormThemeBrushes.Accent;
        _quickJumpBubble.IsVisible = true;

        var rel = chosen.FirstCard.TranslatePoint(new Point(0, 0), _workspaceStack);
        if (rel.HasValue)
        {
            double maxOffset = Math.Max(0, _workspaceScroll.Extent.Height - _workspaceScroll.Viewport.Height);
            double targetY = Math.Clamp(rel.Value.Y - 8.0, 0.0, maxOffset);
            AnimateScrollToY(targetY);
        }
    }

    private void UpdateQuickJumpHighlight()
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var activeBg = new SolidColorBrush(Color.FromArgb(65, accent.R, accent.G, accent.B));
        for (int i = 0; i < _quickJumpItems.Count; i++)
        {
            bool active = i == _activeRailIndex;
            _quickJumpItems[i].ItemBorder.Background = active ? activeBg : Brushes.Transparent;
            _quickJumpItems[i].ItemLabel.Foreground = active
                ? StormThemeBrushes.Accent
                : StormThemeBrushes.SecondaryText;
        }
    }

    private void AnimateScrollToY(double targetY)
    {
        _scrollStartY = _workspaceScroll.Offset.Y;
        _scrollTargetY = targetY;
        if (Math.Abs(_scrollTargetY - _scrollStartY) < 1.5)
        {
            _workspaceScroll.Offset = new Vector(_workspaceScroll.Offset.X, _scrollTargetY);
            return;
        }

        _scrollStartTick = Environment.TickCount64;
        if (_smoothScrollTimer == null)
        {
            _smoothScrollTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
            _smoothScrollTimer.Tick += (_, _) =>
            {
                double elapsedMs = Environment.TickCount64 - _scrollStartTick;
                double t = Math.Clamp(elapsedMs / 180.0, 0.0, 1.0);
                double eased = 1.0 - Math.Pow(1.0 - t, 3.0);
                double curY = _scrollStartY + (_scrollTargetY - _scrollStartY) * eased;
                _workspaceScroll.Offset = new Vector(_workspaceScroll.Offset.X, curY);
                if (t >= 1.0)
                {
                    _smoothScrollTimer?.Stop();
                }
            };
        }
        _smoothScrollTimer.Start();
    }

    private static string ResolveJumpBucket(string? rawTitle)
    {
        if (string.IsNullOrWhiteSpace(rawTitle)) return "#";
        foreach (char rawChar in rawTitle.TrimStart())
        {
            char ch = char.ToUpperInvariant(rawChar);
            if (ch == 'Ё') ch = 'Е';
            if (ch is >= '0' and <= '9') return ch.ToString();
            if (ch is >= 'A' and <= 'Z') return ch.ToString();
            if (ch is >= 'А' and <= 'Я') return ch.ToString();
            if (char.IsLetterOrDigit(ch)) return "#";
            return "#";
        }
        return "#";
    }

    private static int GetBucketSortRank(string bucket)
    {
        if (string.IsNullOrEmpty(bucket) || bucket == "#") return 0;
        char c = bucket[0];
        if (c is >= '0' and <= '9') return 100 + (c - '0');
        if (c is >= 'A' and <= 'Z') return 200 + (c - 'A');
        if (c is >= 'А' and <= 'Я') return 300 + (c - 'А');
        return 400 + c;
    }
}
