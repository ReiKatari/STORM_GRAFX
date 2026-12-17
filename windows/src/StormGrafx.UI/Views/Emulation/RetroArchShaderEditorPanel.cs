// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using Avalonia;
using Avalonia.Controls;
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

namespace StormGrafx.UI.Views.Emulation;

/// <summary>
/// Reusable Multi-Pass RetroArch Shader Chain Editor UI (dot.glsl + 34 presets,
/// Apply Changes, Passes 0..8, Pass #K shader/filter/scale, live #pragma parameter sliders,
/// Import .glsl/.glslp/.slang/.slangp/.zip, and async RetroArch official pack download).
/// Shared between SettingsView (Video Tab) and EmulationPauseOverlay (Video Tab).
/// </summary>
public static class RetroArchShaderEditorPanel
{
    private static string L(string key, string fallback)
    {
        string v = GrafxLoc.T(key);
        return string.Equals(v, key, StringComparison.Ordinal) ? fallback : v;
    }

    public static Control Build(
        StormPlatform activePlatform,
        Control pickerHost,
        bool compactMode,
        Action onChanged)
    {
        var s = StormGrafxUiState.Instance.Settings;
        var prof = s.GetOverlayProfileForPlatform(activePlatform);
        var catalog = RetroArchShaderCatalogService.Instance;
        var presets = catalog.GetPresets();
        var singleShaders = catalog.GetAvailableSingleShaders();

        var card = new Border
        {
            Padding = new Thickness(12, 10),
            Margin = new Thickness(0, 4, 0, 6),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };

        var root = new StackPanel { Spacing = 8 };

        // Header
        root.Children.Add(new TextBlock
        {
            Text = L("ShaderEditorTitle", "Шейдеры RetroArch (GLSL / SLANG / Multi-Pass)"),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });

        // 1. Live Before/After Split-Slider Preview BEFORE Apply Changes + Category Filter + Search
        string currentPresetPath = prof.RetroArchShaderPath ?? string.Empty;
        string stagedPresetPath = currentPresetPath;
        string stagedPresetId = catalog.FindPreset(currentPresetPath)?.Id ?? string.Empty;
        string activeCategory = "all";
        string searchQuery = string.Empty;

        var accentColor = StormThemeBrushes.AccentPrimaryColor;
        var previewCtrl = new StormShaderPreviewControl { Height = 155, HorizontalAlignment = HorizontalAlignment.Stretch };
        previewCtrl.SetPreviewState(StormShaderPreviewControl.ResolveModeFromPath(stagedPresetPath), stagedPresetPath, accentColor);
        var previewGrid = new Grid { Height = 155, HorizontalAlignment = HorizontalAlignment.Stretch };
        previewGrid.Children.Add(previewCtrl);
        static Border BuildPreviewTag(string text, HorizontalAlignment align) => new()
        {
            HorizontalAlignment = align,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(8),
            Padding = new Thickness(7, 3),
            CornerRadius = new CornerRadius(6),
            IsHitTestVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(195, 7, 10, 18)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(90, 255, 255, 255)),
            BorderThickness = new Thickness(1),
            Child = new TextBlock { Text = text, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = Brushes.White }
        };
        previewGrid.Children.Add(BuildPreviewTag(GrafxLoc.T("ShaderPreviewBefore"), HorizontalAlignment.Left));
        previewGrid.Children.Add(BuildPreviewTag(GrafxLoc.T("ShaderPreviewAfter"), HorizontalAlignment.Right));
        root.Children.Add(new Border
        {
            CornerRadius = new CornerRadius(12),
            ClipToBounds = true,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Background = Brushes.Black,
            Child = previewGrid,
        });

        var catRow = new WrapPanel { Orientation = Orientation.Horizontal };
        var searchBox = new AuroraSearchBox { PlaceholderText = GrafxLoc.T("ShaderSearchHint"), HorizontalAlignment = HorizontalAlignment.Stretch };
        var presetCombo = new ComboBox { HorizontalAlignment = HorizontalAlignment.Stretch };
        var presetValues = new List<string>();
        var presetIds = new List<string>();
        bool suppressPresetChange = false;

        void RefreshCatalogList()
        {
            catRow.Children.Clear();
            (string Key, string Label)[] cats =
            [
                ("all", GrafxLoc.T("ShaderCatAll")),
                ("crt", GrafxLoc.T("ShaderCatCrt")),
                ("handheld", GrafxLoc.T("ShaderCatHandheld")),
                ("pixel", GrafxLoc.T("ShaderCatPixel")),
                ("upscale", GrafxLoc.T("ShaderCatUpscale")),
                ("analog", L("ShaderCatAnalog", "Analog / NTSC")),
                ("custom", GrafxLoc.T("ShaderCatCustom")),
            ];
            foreach (var (ck, cl) in cats)
            {
                bool sel = string.Equals(activeCategory, ck, StringComparison.Ordinal);
                var pill = new Border
                {
                    Margin = new Thickness(0, 0, 6, 4),
                    Padding = new Thickness(10, 4),
                    CornerRadius = new CornerRadius(14),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = sel ? new SolidColorBrush(Color.FromArgb(48, accentColor.R, accentColor.G, accentColor.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = sel ? new SolidColorBrush(accentColor) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new TextBlock { Text = cl, FontSize = 11, FontWeight = sel ? FontWeight.Bold : FontWeight.Medium, Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText }
                };
                pill.PointerPressed += (_, _) => { activeCategory = ck; RefreshCatalogList(); };
                catRow.Children.Add(pill);
            }

            var presetLabels = new List<string> { GrafxLoc.T("StudioShaderOffBuiltin") };
            presetValues.Clear();
            presetValues.Add(string.Empty);
            presetIds.Clear();
            presetIds.Add(string.Empty);
            string qLow = searchQuery.Trim().ToLowerInvariant();
            foreach (var pr in presets)
            {
                string mode = StormShaderPreviewControl.ResolveModeFromPath(pr.PresetPath, pr.Category);
                string cat = (pr.Category ?? string.Empty).Trim().ToLowerInvariant();
                bool catOk = activeCategory == "all" ||
                    (activeCategory == "crt" && (cat == "crt" || mode == "crt")) ||
                    (activeCategory == "handheld" && (cat == "handheld" || mode == "lcd" || mode == "rgb")) ||
                    (activeCategory == "pixel" && (cat == "pixel" || mode == "nearest" || mode == "sharp")) ||
                    (activeCategory == "upscale" && (cat is "upscale_aa" or "upscaling" or "upscale" || mode == "xbrz" || mode == "sharp")) ||
                    (activeCategory == "analog" && (cat is "analog_fx" or "aa_ntsc" or "analog" || mode == "analog" || mode == "custom")) ||
                    (activeCategory == "custom" && pr.IsCustom);
                bool qOk = string.IsNullOrEmpty(qLow) || pr.Name.ToLowerInvariant().Contains(qLow) || pr.PresetPath.ToLowerInvariant().Contains(qLow);
                if (!catOk || !qOk) continue;

                string tag = pr.IsCustom ? "[Custom] " : pr.Format.Equals("glsl", StringComparison.OrdinalIgnoreCase) ? "[GLSL] " : string.Empty;
                string passTxt = pr.Passes > 1 ? $" ({pr.Passes}p)" : string.Empty;
                presetLabels.Add($"{tag}{pr.Name}{passTxt}");
                presetValues.Add(pr.PresetPath);
                presetIds.Add(pr.Id);
            }
            int selPresetIdx = 0;
            if (!string.IsNullOrWhiteSpace(stagedPresetId))
            {
                int byId = presetIds.FindIndex(id => string.Equals(id, stagedPresetId, StringComparison.OrdinalIgnoreCase));
                if (byId > 0) selPresetIdx = byId;
            }
            if (selPresetIdx == 0 && !string.IsNullOrWhiteSpace(stagedPresetPath))
            {
                string normStaged = RetroArchShaderCatalogService.NormalizePathKey(stagedPresetPath);
                int idx = presetValues.FindIndex(v =>
                    !string.IsNullOrEmpty(v) &&
                    string.Equals(RetroArchShaderCatalogService.NormalizePathKey(v), normStaged, StringComparison.OrdinalIgnoreCase));
                if (idx <= 0 && !normStaged.Contains('/'))
                {
                    idx = presetValues.FindIndex(v =>
                        !string.IsNullOrEmpty(v) &&
                        string.Equals(Path.GetFileName(v), Path.GetFileName(normStaged), StringComparison.OrdinalIgnoreCase));
                }
                if (idx > 0) selPresetIdx = idx;
            }
            suppressPresetChange = true;
            presetCombo.ItemsSource = presetLabels;
            presetCombo.SelectedIndex = selPresetIdx;
            suppressPresetChange = false;
        }

        presetCombo.SelectionChanged += (_, _) =>
        {
            if (suppressPresetChange || presetCombo.SelectedIndex < 0 || presetCombo.SelectedIndex >= presetValues.Count) return;
            stagedPresetPath = presetValues[presetCombo.SelectedIndex];
            stagedPresetId = presetCombo.SelectedIndex < presetIds.Count ? presetIds[presetCombo.SelectedIndex] : string.Empty;
            previewCtrl.SetPreviewState(StormShaderPreviewControl.ResolveModeFromPath(stagedPresetPath), stagedPresetPath, accentColor);
        };
        searchBox.TextChanged += (_, _) => { searchQuery = searchBox.Text ?? string.Empty; RefreshCatalogList(); };
        RefreshCatalogList();

        root.Children.Add(catRow);
        root.Children.Add(searchBox);
        var presetGrid = new Grid { ColumnDefinitions = new ColumnDefinitions(compactMode ? "*,200" : "*,260"), ColumnSpacing = 8 };
        presetGrid.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("StudioShaderLabel"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        });
        presetGrid.Children.Add(presetCombo);
        Grid.SetColumn(presetCombo, 1);
        root.Children.Add(presetGrid);

        // 2. Action Buttons Row: Apply, Import, Download RetroArch Pack, Reset
        var statusText = new TextBlock
        {
            IsVisible = false,
            FontSize = 10.5,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        };

        var actionsWrap = new WrapPanel { Orientation = Orientation.Horizontal };

        var applyBtn = CreateActionBtn(L("ShaderApplyBtn", "Применить изменения"), isHero: true, () =>
        {
            if (!string.Equals(stagedPresetPath, prof.RetroArchShaderPath ?? string.Empty, StringComparison.OrdinalIgnoreCase))
            {
                ApplyPresetToPlatforms(s, activePlatform, stagedPresetPath);
                s.CustomShaderPasses.Clear();
            }
            RetroArchSkslEngine.Instance.InvalidateCache();
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            StormGrafxUiState.Instance.SaveSettings(notify: true);
            statusText.Text = L("ShaderAppliedMsg", "Шейдерный конвейер применён");
            statusText.IsVisible = true;
            Dispatcher.UIThread.Post(onChanged);
        });
        actionsWrap.Children.Add(applyBtn);

        var importBtn = CreateActionBtn(L("ShaderImportBtn", "Импорт .glsl/.slang/.zip..."), isHero: false, async () =>
        {
            var top = TopLevel.GetTopLevel(pickerHost);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = L("ShaderImportPickerTitle", "Импорт шейдера RetroArch"),
                AllowMultiple = false,
                FileTypeFilter =
                [
                    new FilePickerFileType("RetroArch Shaders") { Patterns = ["*.glsl", "*.glslp", "*.slang", "*.slangp", "*.zip"] }
                ]
            });
            string? file = files.Count > 0 ? files[0].TryGetLocalPath() : null;
            if (string.IsNullOrWhiteSpace(file)) return;

            string? imported = await catalog.ImportShaderAsync(file);
            if (!string.IsNullOrEmpty(imported))
            {
                ApplyPresetToPlatforms(s, activePlatform, imported);
                s.CustomShaderPasses.Clear();
                RetroArchSkslEngine.Instance.InvalidateCache();
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(onChanged);
            }
        });
        actionsWrap.Children.Add(importBtn);

        var downloadBtn = CreateActionBtn(L("ShaderDownloadPackBtn", "Скачать пакет RetroArch"), isHero: false, null);
        downloadBtn.Click += async (_, _) =>
        {
            downloadBtn.IsEnabled = false;
            statusText.IsVisible = true;
            var progress = new Progress<string>(msg => Dispatcher.UIThread.Post(() => statusText.Text = msg));
            var res = await catalog.DownloadRetroArchShaderPacksAsync(progress);
            downloadBtn.IsEnabled = true;
            statusText.Text = res.Message;
            if (res.Ok)
            {
                Dispatcher.UIThread.Post(onChanged);
            }
        };
        actionsWrap.Children.Add(downloadBtn);

        if (!string.IsNullOrWhiteSpace(currentPresetPath) || s.CustomShaderPasses.Count > 0)
        {
            actionsWrap.Children.Add(CreateActionBtn(GrafxLoc.T("FsrInterlockResetShaderBtn"), isHero: false, () =>
            {
                ApplyPresetToPlatforms(s, activePlatform, string.Empty);
                s.CustomShaderPasses.Clear();
                RetroArchSkslEngine.Instance.InvalidateCache();
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(onChanged);
            }));
        }

        root.Children.Add(actionsWrap);
        root.Children.Add(statusText);

        // 3. Shader Passes 0..8 Editor
        int passCount = Math.Clamp(s.CustomShaderPasses.Count, 0, 8);
        string[] passOptions =
        [
            L("ShaderPassesPresetDefault", "0 (По пресету)"),
            "1", "2", "3", "4", "5", "6", "7", "8"
        ];
        var passCountGrid = new Grid { ColumnDefinitions = new ColumnDefinitions(compactMode ? "*,150" : "*,200"), ColumnSpacing = 8 };
        passCountGrid.Children.Add(new TextBlock
        {
            Text = L("ShaderPassCountLabel", "Проходы шейдера (0..8):"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center
        });
        var passCountCombo = new ComboBox
        {
            ItemsSource = passOptions,
            SelectedIndex = passCount,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        passCountCombo.SelectionChanged += (_, _) =>
        {
            int targetCount = Math.Clamp(passCountCombo.SelectedIndex, 0, 8);
            if (targetCount == s.CustomShaderPasses.Count) return;

            if (targetCount == 0)
            {
                s.CustomShaderPasses.Clear();
            }
            else
            {
                var resolvedForSeed = catalog.ResolvePreset(currentPresetPath, null);
                while (s.CustomShaderPasses.Count < targetCount)
                {
                    int idx = s.CustomShaderPasses.Count;
                    var seedPass = resolvedForSeed != null && idx < resolvedForSeed.Passes.Count ? resolvedForSeed.Passes[idx] : null;
                    string defaultShader = seedPass?.ShaderPath
                        ?? singleShaders.FirstOrDefault(sh => sh.EndsWith("dot.glsl", StringComparison.OrdinalIgnoreCase))
                        ?? singleShaders.FirstOrDefault()
                        ?? string.Empty;
                    s.CustomShaderPasses.Add(new ShaderPassConfigRecord
                    {
                        ShaderPath = defaultShader,
                        FilterLinear = seedPass?.FilterLinear ?? false,
                        ScaleType = seedPass?.ScaleTypeX ?? "source",
                        Scale = seedPass?.ScaleX ?? 1.0f
                    });
                }
                while (s.CustomShaderPasses.Count > targetCount)
                {
                    s.CustomShaderPasses.RemoveAt(s.CustomShaderPasses.Count - 1);
                }
            }

            RetroArchSkslEngine.Instance.InvalidateCache();
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            StormGrafxUiState.Instance.SaveSettings();
            Dispatcher.UIThread.Post(onChanged);
        };
        passCountGrid.Children.Add(passCountCombo);
        Grid.SetColumn(passCountCombo, 1);
        root.Children.Add(passCountGrid);

        // Per-pass #K editors when passCount > 0
        if (passCount > 0 && singleShaders.Count > 0)
        {
            var singleLabels = singleShaders.Select(p => Path.GetFileName(p)).ToArray();
            string[] scaleLabels = ["Auto (Source)", "1x", "2x", "3x", "4x", "5x", "Viewport"];
            (string Type, float Scale)[] scaleSpecs =
            [
                ("source", 1.0f),
                ("source", 1.0f),
                ("source", 2.0f),
                ("source", 3.0f),
                ("source", 4.0f),
                ("source", 5.0f),
                ("viewport", 1.0f),
            ];

            for (int k = 0; k < s.CustomShaderPasses.Count; k++)
            {
                int passIdx = k;
                var passRec = s.CustomShaderPasses[passIdx];

                var passRow = new Border
                {
                    Padding = new Thickness(8, 6),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.HoverSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };

                var pStack = new StackPanel { Spacing = 4 };
                pStack.Children.Add(new TextBlock
                {
                    Text = $"{L("ShaderPassIndexPrefix", "Шейдер #")}{passIdx}",
                    FontSize = 11,
                    FontWeight = FontWeight.Bold,
                    Foreground = StormThemeBrushes.Accent
                });

                var rowCols = new Grid
                {
                    ColumnDefinitions = compactMode ? new ColumnDefinitions("*,85,95") : new ColumnDefinitions("*,110,120"),
                    ColumnSpacing = 6
                };

                int sIdx = Math.Max(0, singleShaders.ToList().FindIndex(sh =>
                    string.Equals(sh, passRec.ShaderPath, StringComparison.OrdinalIgnoreCase)
                    || string.Equals(Path.GetFileName(sh), Path.GetFileName(passRec.ShaderPath), StringComparison.OrdinalIgnoreCase)));
                var shCombo = new ComboBox
                {
                    ItemsSource = singleLabels,
                    SelectedIndex = sIdx,
                    HorizontalAlignment = HorizontalAlignment.Stretch
                };
                shCombo.SelectionChanged += (_, _) =>
                {
                    if (shCombo.SelectedIndex >= 0 && shCombo.SelectedIndex < singleShaders.Count)
                    {
                        passRec.ShaderPath = singleShaders[shCombo.SelectedIndex];
                        RetroArchSkslEngine.Instance.InvalidateCache();
                        StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                        StormGrafxUiState.Instance.SaveSettings();
                        Dispatcher.UIThread.Post(onChanged);
                    }
                };
                rowCols.Children.Add(shCombo);

                var fltCombo = new ComboBox
                {
                    ItemsSource = new[] { "Nearest", "Linear" },
                    SelectedIndex = passRec.FilterLinear ? 1 : 0,
                    HorizontalAlignment = HorizontalAlignment.Stretch
                };
                fltCombo.SelectionChanged += (_, _) =>
                {
                    passRec.FilterLinear = fltCombo.SelectedIndex == 1;
                    RetroArchSkslEngine.Instance.InvalidateCache();
                    StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                    StormGrafxUiState.Instance.SaveSettings();
                };
                rowCols.Children.Add(fltCombo);
                Grid.SetColumn(fltCombo, 1);

                int scIdx = 0;
                if (string.Equals(passRec.ScaleType, "viewport", StringComparison.OrdinalIgnoreCase)) scIdx = 6;
                else if (passRec.Scale >= 4.5f) scIdx = 5;
                else if (passRec.Scale >= 3.5f) scIdx = 4;
                else if (passRec.Scale >= 2.5f) scIdx = 3;
                else if (passRec.Scale >= 1.5f) scIdx = 2;
                else scIdx = 1;

                var scCombo = new ComboBox
                {
                    ItemsSource = scaleLabels,
                    SelectedIndex = scIdx,
                    HorizontalAlignment = HorizontalAlignment.Stretch
                };
                scCombo.SelectionChanged += (_, _) =>
                {
                    if (scCombo.SelectedIndex >= 0 && scCombo.SelectedIndex < scaleSpecs.Length)
                    {
                        var sp = scaleSpecs[scCombo.SelectedIndex];
                        passRec.ScaleType = sp.Type;
                        passRec.Scale = sp.Scale;
                        RetroArchSkslEngine.Instance.InvalidateCache();
                        StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                        StormGrafxUiState.Instance.SaveSettings();
                    }
                };
                rowCols.Children.Add(scCombo);
                Grid.SetColumn(scCombo, 2);

                pStack.Children.Add(rowCols);
                passRow.Child = pStack;
                root.Children.Add(passRow);
            }
        }

        // 4. Live #pragma parameter Sliders
        var resolved = catalog.ResolvePreset(currentPresetPath, s.CustomShaderPasses.Count > 0 ? s.CustomShaderPasses : null);
        if (resolved != null && resolved.Parameters.Count > 0)
        {
            var paramHdr = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4, 0, 0) };
            paramHdr.Children.Add(new TextBlock
            {
                Text = L("ShaderParamsHeader", "Параметры шейдера (#pragma parameter)"),
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.Accent,
                VerticalAlignment = VerticalAlignment.Center
            });
            var resetParamsBtn = CreateActionBtn(L("ShaderResetParamsBtn", "Сброс параметров"), isHero: false, () =>
            {
                foreach (var prm in resolved.Parameters)
                {
                    s.RetroArchShaderParams.Remove(prm.Name);
                }
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(onChanged);
            });
            paramHdr.Children.Add(resetParamsBtn);
            Grid.SetColumn(resetParamsBtn, 1);
            root.Children.Add(paramHdr);

            foreach (var prm in resolved.Parameters)
            {
                float curVal = s.RetroArchShaderParams.TryGetValue(prm.Name, out float savedVal)
                    ? Math.Clamp(savedVal, prm.MinValue, prm.MaxValue)
                    : prm.DefaultValue;

                var pGrid = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto"), Margin = new Thickness(0, 1) };
                var lbl = new TextBlock
                {
                    Text = $"{prm.Description}: {curVal.ToString("0.###", CultureInfo.InvariantCulture)}",
                    FontSize = 10.5,
                    Foreground = StormThemeBrushes.BodyText
                };
                pGrid.Children.Add(lbl);

                var slider = new AuroraVolumetricSlider
                {
                    Minimum = prm.MinValue,
                    Maximum = prm.MaxValue,
                    Value = curVal,
                    Height = 20
                };
                slider.ValueChanged += (_, rawV) =>
                {
                    float snapped = prm.Step > 0.0001f
                        ? (float)(Math.Round((rawV - prm.MinValue) / prm.Step) * prm.Step + prm.MinValue)
                        : (float)rawV;
                    snapped = Math.Clamp(snapped, prm.MinValue, prm.MaxValue);
                    s.RetroArchShaderParams[prm.Name] = snapped;
                    lbl.Text = $"{prm.Description}: {snapped.ToString("0.###", CultureInfo.InvariantCulture)}";
                    StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                };
                pGrid.Children.Add(slider);
                Grid.SetRow(slider, 1);
                root.Children.Add(pGrid);
            }
        }

        card.Child = root;
        return card;
    }

    private static void ApplyPresetToPlatforms(GrafxAppSettings s, StormPlatform activePlatform, string path)
    {
        if (StormGrafxUiState.Instance.IsEmulationActive && activePlatform != StormPlatform.None)
        {
            s.GetOverlayProfileForPlatform(activePlatform).RetroArchShaderPath = path;
        }
        else
        {
            foreach (var plat in GrafxAppSettings.AllNecPlatforms)
            {
                s.GetOverlayProfileForPlatform(plat).RetroArchShaderPath = path;
            }
        }
    }

    private static AuroraVolumetricButton CreateActionBtn(string text, bool isHero, Action? onClick)
    {
        var btn = new AuroraVolumetricButton
        {
            IsHero = isHero,
            Height = 30,
            Margin = new Thickness(0, 0, 6, 4),
            Padding = new Thickness(10, 0),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = new TextBlock
            {
                Text = text,
                FontSize = 11,
                FontWeight = isHero ? FontWeight.Bold : FontWeight.SemiBold,
                Foreground = isHero ? Brushes.White : StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
        if (onClick != null)
        {
            btn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                onClick();
            };
        }
        return btn;
    }
}
