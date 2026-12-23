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
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;
using StormGrafx.UI.Views.Emulation;

namespace StormGrafx.UI.Views.Skins;

/// <summary>
/// Shared Artistic NEC Bezels sub-selector with live thumbnail previews (bp_*, duimon_*, side_*, univ_*, custom)
/// and PNG/WebP/CFG import button. Reused across Settings, Skins Studio, and Pause Overlay.
/// </summary>
public static class ArtisticBezelSelectorPanel
{
    private static string L(string key, string fallback)
    {
        string v = GrafxLoc.T(key);
        return string.Equals(v, key, StringComparison.Ordinal) ? fallback : v;
    }

    public static Control Build(
        StormPlatform platform,
        Control pickerHost,
        bool compactMode,
        Action onChanged)
    {
        var s = StormGrafxUiState.Instance.Settings;
        var bezels = BezelCatalogService.Instance.GetBezelsForPlatform(platform);
        string activeKey = s.GetEffectiveImageBezelForPlatform(platform);

        var root = new StackPanel { Spacing = 8 };

        // Header + Import PNG/CFG button
        var hdrRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
        hdrRow.Children.Add(new TextBlock
        {
            Text = L("BezelSectionTitle", "Художественные рамки NEC (Безели 4:3)"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        });

        var importBtn = new AuroraVolumetricButton
        {
            Height = 30,
            Padding = new Thickness(12, 0),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var impContent = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        impContent.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ImportBox, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        impContent.Children.Add(new TextBlock
        {
            Text = L("BezelImportBtn", "Импорт PNG/CFG..."),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        });
        importBtn.Content = impContent;
        importBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(pickerHost);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = L("BezelImportPickerTitle", "Выберите рамку (.png, .webp, .cfg)"),
                AllowMultiple = false,
                FileTypeFilter =
                [
                    new FilePickerFileType("Bezels (.png, .webp, .cfg)") { Patterns = ["*.png", "*.webp", "*.cfg"] }
                ]
            });
            string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
            if (string.IsNullOrWhiteSpace(path)) return;

            var imported = BezelCatalogService.Instance.ImportCustomBezel(path);
            if (imported != null)
            {
                s.SetImageBezelForPlatform(platform, imported.Id);
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                StormGrafxUiState.Instance.NotifyStatus(imported.Title);
                Dispatcher.UIThread.Post(onChanged);
            }
        };
        hdrRow.Children.Add(importBtn);
        Grid.SetColumn(importBtn, 1);
        root.Children.Add(hdrRow);

        // Quick ComboBox selector (great for compact screens & keyboard navigation)
        var comboLabels = new List<string> { GrafxLoc.T("SkinNoneLabel") };
        var comboKeys = new List<string> { string.Empty };
        foreach (var b in bezels)
        {
            comboLabels.Add(b.Title);
            comboKeys.Add(b.Id);
        }
        int selIdx = Math.Max(0, comboKeys.FindIndex(k => string.Equals(k, activeKey, StringComparison.OrdinalIgnoreCase)));
        var comboRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,240"), ColumnSpacing = 8 };
        comboRow.Children.Add(new TextBlock
        {
            Text = L("BezelSelectLabel", "Активная рамка NEC:"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        });
        var combo = new ComboBox
        {
            ItemsSource = comboLabels,
            SelectedIndex = selIdx,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex < 0 || combo.SelectedIndex >= comboKeys.Count) return;
            string picked = comboKeys[combo.SelectedIndex];
            s.SetImageBezelForPlatform(platform, picked);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            StormGrafxUiState.Instance.SaveSettings();
            Dispatcher.UIThread.Post(onChanged);
        };
        comboRow.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        root.Children.Add(comboRow);

        // Thumbnail preview gallery
        int tileW = compactMode ? 124 : 154;
        int imgW = compactMode ? 110 : 138;
        int imgH = compactMode ? 64 : 80;

        var wrap = new WrapPanel { Orientation = Orientation.Horizontal };
        wrap.Children.Add(CreateBezelTile(platform, null, GrafxLoc.T("SkinNoneLabel"), string.IsNullOrEmpty(activeKey), tileW, imgW, imgH, () =>
        {
            s.SetImageBezelForPlatform(platform, string.Empty);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            StormGrafxUiState.Instance.SaveSettings();
            Dispatcher.UIThread.Post(onChanged);
        }));

        foreach (var entry in bezels)
        {
            bool active = string.Equals(entry.Id, activeKey, StringComparison.OrdinalIgnoreCase);
            wrap.Children.Add(CreateBezelTile(platform, entry, entry.Title, active, tileW, imgW, imgH, () =>
            {
                s.SetImageBezelForPlatform(platform, entry.Id);
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(onChanged);
            }));
        }

        if (compactMode)
        {
            root.Children.Add(new ScrollViewer
            {
                MaxHeight = 220,
                HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
                VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
                Content = wrap
            });
        }
        else
        {
            root.Children.Add(wrap);
        }

        return root;
    }

    private static Border CreateBezelTile(
        StormPlatform platform,
        BezelEntry? entry,
        string title,
        bool isSelected,
        int tileW,
        int imgW,
        int imgH,
        Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = tileW,
            Margin = new Thickness(0, 0, 8, 8),
            Padding = new Thickness(8, 8, 8, 10),
            CornerRadius = new CornerRadius(10),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };

        var stack = new StackPanel { Spacing = 5 };
        stack.Children.Add(new Border
        {
            Width = imgW,
            Height = imgH,
            CornerRadius = new CornerRadius(6),
            ClipToBounds = true,
            Child = new Image
            {
                Width = imgW,
                Height = imgH,
                Stretch = Stretch.UniformToFill,
                Source = GrafxConsoleSkinRenderer.RenderBezelPreviewBitmap(imgW, imgH, platform, entry)
            }
        });
        stack.Children.Add(new TextBlock
        {
            Text = title,
            FontSize = 10.5,
            LineHeight = 14,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextAlignment = TextAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxLines = 3,
            Margin = new Thickness(2, 0, 2, 2)
        });

        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }
}
