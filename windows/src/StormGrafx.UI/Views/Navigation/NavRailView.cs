// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormGrafx.Core.Localization;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Navigation;

public class NavRailView : Border
{
    private readonly List<(NavSectionKind Kind, Border Container, TextBlock Label)> _items = [];
    private Border? _catalogBadge;
    private TextBlock? _catalogBadgeText;

    public NavRailView()
    {
        Width = 82;
        HorizontalAlignment = HorizontalAlignment.Left;
        VerticalAlignment = VerticalAlignment.Stretch;
        BorderThickness = new Thickness(0, 0, 1, 0);

        var rootGrid = new Grid { RowDefinitions = new RowDefinitions("*,Auto") };
        var topStack = new StackPanel { Spacing = 6, Margin = new Thickness(0, 12, 0, 0) };

        AddItem(topStack, NavSectionKind.Library, AuroraIconKind.LibraryGrid, GrafxLoc.T("NavLibrary"));
        AddItem(topStack, NavSectionKind.Favorites, AuroraIconKind.StarFavorite, GrafxLoc.T("NavFavorites"));
        AddItem(topStack, NavSectionKind.Recent, AuroraIconKind.RecentClock, GrafxLoc.T("NavRecent"));
        AddItem(topStack, NavSectionKind.Achievements, AuroraIconKind.TrophyCrown, GrafxLoc.T("NavAchievements"));
        AddItem(topStack, NavSectionKind.Catalog, AuroraIconKind.ImportBox, GrafxLoc.T("NavCatalog"));
        AddItem(topStack, NavSectionKind.SkinsAndOverlays, AuroraIconKind.ShaderPrism, GrafxLoc.T("NavSkins"));
        AddItem(topStack, NavSectionKind.Netplay, AuroraIconKind.WifiGlobe, GrafxLoc.T("NavNetplay"));
        AddItem(topStack, NavSectionKind.PlayerStats, AuroraIconKind.RecentClock, GrafxLoc.T("NavStats"));

        rootGrid.Children.Add(topStack);

        var bottomStack = new StackPanel { Margin = new Thickness(0, 0, 0, 14) };
        AddItem(bottomStack, NavSectionKind.Settings, AuroraIconKind.SettingsCore, GrafxLoc.T("NavSettings"));
        rootGrid.Children.Add(bottomStack);
        Grid.SetRow(bottomStack, 1);

        Child = rootGrid;

        StormGrafxUiState.Instance.NavSectionChanged += _ => UpdateActiveStyles();
        StormGrafxUiState.Instance.RomUpdatesChanged += () => Dispatcher.UIThread.Post(UpdateCatalogBadge);
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.GlassPanel;
            BorderBrush = StormThemeBrushes.SubtleBorder;
            UpdateActiveStyles();
        });
        UpdateActiveStyles();
        UpdateCatalogBadge();
    }

    private void AddItem(StackPanel panel, NavSectionKind kind, AuroraIconKind icon, string label)
    {
        var container = new Border
        {
            Width = 68,
            Height = 58,
            CornerRadius = new CornerRadius(12),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalAlignment = HorizontalAlignment.Center
        };

        var stack = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 3
        };
        stack.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 22, HorizontalAlignment = HorizontalAlignment.Center });
        var tb = new TextBlock
        {
            Text = label,
            FontSize = 9.5,
            FontWeight = FontWeight.Medium,
            Foreground = StormThemeBrushes.SecondaryText,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        stack.Children.Add(tb);

        if (kind == NavSectionKind.Catalog)
        {
            var wrapper = new Grid();
            wrapper.Children.Add(stack);
            _catalogBadgeText = new TextBlock
            {
                Text = "0",
                FontSize = 9,
                FontWeight = FontWeight.Bold,
                Foreground = Brushes.White,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            };
            _catalogBadge = new Border
            {
                IsVisible = false,
                MinWidth = 17,
                Height = 17,
                Padding = new Thickness(4, 0),
                CornerRadius = new CornerRadius(9),
                Background = new SolidColorBrush(Color.Parse("#10B981")),
                HorizontalAlignment = HorizontalAlignment.Right,
                VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(0, 4, 4, 0),
                Child = _catalogBadgeText
            };
            wrapper.Children.Add(_catalogBadge);
            container.Child = wrapper;
        }
        else
        {
            container.Child = stack;
        }

        container.PointerEntered += (_, _) =>
        {
            if (StormGrafxUiState.Instance.ActiveNavSection != kind)
            {
                container.Background = StormThemeBrushes.RowSurface;
                AuroraTactileFeedbackService.Instance.PlayHoverTick();
            }
        };
        container.PointerExited += (_, _) =>
        {
            if (StormGrafxUiState.Instance.ActiveNavSection != kind)
            {
                container.Background = Brushes.Transparent;
            }
        };
        container.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormGrafxUiState.Instance.SetNavSection(kind);
        };

        panel.Children.Add(container);
        _items.Add((kind, container, tb));
    }

    private void UpdateActiveStyles()
    {
        var active = StormGrafxUiState.Instance.ActiveNavSection;
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        var (primary, sec) = AuroraThemeManager.ResolveAccentColors(theme, AuroraThemeManager.Instance.CurrentAccentOverride);

        foreach (var item in _items)
        {
            bool isSel = item.Kind == active;
            if (isSel)
            {
                item.Container.Background = new LinearGradientBrush
                {
                    StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                    EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                    GradientStops =
                    {
                        new GradientStop(Color.FromArgb(70, primary.R, primary.G, primary.B), 0.0),
                        new GradientStop(Color.FromArgb(30, sec.R, sec.G, sec.B), 1.0)
                    }
                };
                item.Container.BorderBrush = new SolidColorBrush(Color.FromArgb(140, primary.R, primary.G, primary.B));
                item.Container.BorderThickness = new Thickness(1);
                item.Label.Foreground = StormThemeBrushes.PrimaryText;
            }
            else
            {
                item.Container.Background = Brushes.Transparent;
                item.Container.BorderBrush = Brushes.Transparent;
                item.Container.BorderThickness = new Thickness(0);
                item.Label.Foreground = StormThemeBrushes.SecondaryText;
            }
        }
    }

    private void ApplyLocalization()
    {
        foreach (var item in _items)
        {
            item.Label.Text = item.Kind switch
            {
                NavSectionKind.Library => GrafxLoc.T("NavLibrary"),
                NavSectionKind.Favorites => GrafxLoc.T("NavFavorites"),
                NavSectionKind.Recent => GrafxLoc.T("NavRecent"),
                NavSectionKind.Catalog => GrafxLoc.T("NavCatalog"),
                NavSectionKind.SkinsAndOverlays => GrafxLoc.T("NavSkins"),
                NavSectionKind.Achievements => GrafxLoc.T("NavAchievements"),
                NavSectionKind.Netplay => GrafxLoc.T("NavNetplay"),
                NavSectionKind.PlayerStats => GrafxLoc.T("NavStats"),
                NavSectionKind.Settings => GrafxLoc.T("NavSettings"),
                _ => item.Label.Text
            };
        }
    }

    private void UpdateCatalogBadge()
    {
        if (_catalogBadge == null || _catalogBadgeText == null) return;
        int count = StormGrafxUiState.Instance.AvailableRomUpdates.Count;
        _catalogBadge.IsVisible = count > 0;
        _catalogBadgeText.Text = count > 99 ? "99+" : count.ToString();
    }
}

public class NavDockView : Border
{
    private readonly List<(NavSectionKind Kind, Border Container)> _items = [];

    public NavDockView()
    {
        HorizontalAlignment = HorizontalAlignment.Center;
        VerticalAlignment = VerticalAlignment.Bottom;
        Margin = new Thickness(0, 0, 0, 14);
        Padding = new Thickness(10, 6);
        CornerRadius = new CornerRadius(18);
        BorderThickness = new Thickness(1);

        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
        AddDockBtn(row, NavSectionKind.Library, AuroraIconKind.LibraryGrid, GrafxLoc.T("NavLibrary"));
        AddDockBtn(row, NavSectionKind.Favorites, AuroraIconKind.StarFavorite, GrafxLoc.T("NavFavorites"));
        AddDockBtn(row, NavSectionKind.Recent, AuroraIconKind.RecentClock, GrafxLoc.T("NavRecent"));
        AddDockBtn(row, NavSectionKind.Achievements, AuroraIconKind.TrophyCrown, GrafxLoc.T("NavAchievements"));
        AddDockBtn(row, NavSectionKind.Catalog, AuroraIconKind.ImportBox, GrafxLoc.T("NavCatalog"));
        AddDockBtn(row, NavSectionKind.SkinsAndOverlays, AuroraIconKind.ShaderPrism, GrafxLoc.T("NavSkins"));
        AddDockBtn(row, NavSectionKind.Settings, AuroraIconKind.SettingsCore, GrafxLoc.T("NavSettings"));
        Child = row;

        StormGrafxUiState.Instance.NavSectionChanged += _ => UpdateActiveStyles();
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            foreach (var (kind, container) in _items)
            {
                string tip = kind switch
                {
                    NavSectionKind.Library => GrafxLoc.T("NavLibrary"),
                    NavSectionKind.Favorites => GrafxLoc.T("NavFavorites"),
                    NavSectionKind.Recent => GrafxLoc.T("NavRecent"),
                    NavSectionKind.Catalog => GrafxLoc.T("NavCatalog"),
                    NavSectionKind.SkinsAndOverlays => GrafxLoc.T("NavSkins"),
                    NavSectionKind.Achievements => GrafxLoc.T("NavAchievements"),
                    NavSectionKind.Settings => GrafxLoc.T("NavSettings"),
                    _ => string.Empty
                };
                if (!string.IsNullOrEmpty(tip)) ToolTip.SetTip(container, tip);
            }
        });
        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.GlassPanel;
            BorderBrush = StormThemeBrushes.StrongBorder;
            UpdateActiveStyles();
        });
        UpdateActiveStyles();
    }

    private void AddDockBtn(StackPanel row, NavSectionKind kind, AuroraIconKind icon, string tooltip)
    {
        var btn = new Border
        {
            Width = 42,
            Height = 42,
            CornerRadius = new CornerRadius(12),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new AuroraVectorIcon { Kind = icon, Size = 20, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center }
        };
        ToolTip.SetTip(btn, tooltip);
        btn.PointerEntered += (_, _) =>
        {
            if (StormGrafxUiState.Instance.ActiveNavSection != kind)
            {
                btn.Background = StormThemeBrushes.RowSurface;
                AuroraTactileFeedbackService.Instance.PlayHoverTick();
            }
        };
        btn.PointerExited += (_, _) =>
        {
            if (StormGrafxUiState.Instance.ActiveNavSection != kind)
            {
                btn.Background = Brushes.Transparent;
            }
        };
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormGrafxUiState.Instance.SetNavSection(kind);
        };
        row.Children.Add(btn);
        _items.Add((kind, btn));
    }

    private void UpdateActiveStyles()
    {
        var active = StormGrafxUiState.Instance.ActiveNavSection;
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        var (primary, sec) = AuroraThemeManager.ResolveAccentColors(theme, AuroraThemeManager.Instance.CurrentAccentOverride);

        foreach (var (kind, container) in _items)
        {
            if (kind == active)
            {
                container.Background = new LinearGradientBrush
                {
                    StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                    EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                    GradientStops =
                    {
                        new GradientStop(Color.FromArgb(70, primary.R, primary.G, primary.B), 0.0),
                        new GradientStop(Color.FromArgb(30, sec.R, sec.G, sec.B), 1.0)
                    }
                };
                container.BorderBrush = new SolidColorBrush(Color.FromArgb(140, primary.R, primary.G, primary.B));
                container.BorderThickness = new Thickness(1);
            }
            else
            {
                container.Background = Brushes.Transparent;
                container.BorderBrush = Brushes.Transparent;
                container.BorderThickness = new Thickness(0);
            }
        }
    }
}
