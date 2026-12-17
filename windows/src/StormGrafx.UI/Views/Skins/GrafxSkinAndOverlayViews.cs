// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Services;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;
using StormGrafx.UI.Views.Emulation;

namespace StormGrafx.UI.Views.Skins;

/// <summary>
/// Dedicated per-system 3D Skin and Overlay customization studio for all 11 NEC systems
/// with live SkiaSharp mini-renders across all 24 NEC hardware skins and interactive button/bezel overlays.
/// </summary>
public class GrafxSkinAndOverlayViews : Grid
{
    private readonly ComboBox _platformCombo;
    private readonly StackPanel _bodyStack;
    private readonly TextBlock _titleText;
    private readonly TextBlock _subtitleText;
    private Image? _overlayLivePreview;
    private Grid? _ovGrid;
    private Border? _previewFrame;
    private int _selectedSystemTab;
    private bool _suppressPlatformCombo;

    public GrafxSkinAndOverlayViews()
    {
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");

        var headerCard = new AuroraGlassCard { Padding = new Thickness(16, 12), Margin = new Thickness(0, 0, 0, 10), SpotlightEnabled = true };
        var hStack = new StackPanel { Spacing = 8 };
        _titleText = new TextBlock { Text = GrafxLoc.T("StudioTitle"), FontSize = 14.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, TextWrapping = TextWrapping.Wrap };
        _subtitleText = new TextBlock { Text = GrafxLoc.T("StudioSubtitle"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        hStack.Children.Add(_titleText);
        hStack.Children.Add(_subtitleText);

        var platforms = GrafxAppSettings.AllNecPlatforms;
        _platformCombo = new ComboBox
        {
            MinWidth = 280,
            HorizontalAlignment = HorizontalAlignment.Left,
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            ItemsSource = platforms.Select(p => new DropdownOptionItem(
                GrafxRomRecord.GetPlatformFullName(p),
                StormDropdownIcons.ForPlatform(p))).ToArray(),
            SelectedIndex = 0
        };
        _platformCombo.SelectionChanged += (_, _) =>
        {
            if (_suppressPlatformCombo || _platformCombo.SelectedIndex < 0) return;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _selectedSystemTab = _platformCombo.SelectedIndex;
            RefreshBody();
        };
        hStack.Children.Add(_platformCombo);

        headerCard.Content = hStack;
        Children.Add(headerCard);

        var scroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 14, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled
        };
        _bodyStack = new StackPanel { Spacing = 14 };
        scroll.Content = _bodyStack;
        Children.Add(scroll);
        Grid.SetRow(scroll, 1);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                ApplyOvGridLayout();
            }
        };

        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            _titleText.Text = GrafxLoc.T("StudioTitle");
            _subtitleText.Text = GrafxLoc.T("StudioSubtitle");
            RefreshBody();
        });
        StormThemeBrushes.BindTheme(this, RefreshBody);
        RefreshBody();
    }

    private void ApplyOvGridLayout()
    {
        if (_ovGrid == null || _previewFrame == null) return;
        bool stackVert = Bounds.Width > 0 && Bounds.Width < 860;
        if (stackVert)
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto,Auto");
            Grid.SetColumn(_previewFrame, 0);
            Grid.SetRow(_previewFrame, 1);
        }
        else
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*,300");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto");
            Grid.SetColumn(_previewFrame, 1);
            Grid.SetRow(_previewFrame, 0);
        }
    }

    public void RefreshBody()
    {
        _titleText.Foreground = StormThemeBrushes.Accent;
        _subtitleText.Foreground = StormThemeBrushes.SecondaryText;

        var platforms = GrafxAppSettings.AllNecPlatforms;
        _selectedSystemTab = Math.Clamp(_selectedSystemTab, 0, platforms.Length - 1);

        _suppressPlatformCombo = true;
        try
        {
            if (_platformCombo.SelectedIndex != _selectedSystemTab)
            {
                _platformCombo.SelectedIndex = _selectedSystemTab;
            }
        }
        finally
        {
            _suppressPlatformCombo = false;
        }

        _bodyStack.Children.Clear();
        var s = StormGrafxUiState.Instance.Settings;
        StormPlatform plat = platforms[_selectedSystemTab];
        string platTitle = GrafxRomRecord.GetPlatformFullName(plat);

        // 1. Master 3D Shell / Bezel Toggle + Artistic NEC Bezels + 3D Console Skins Catalog
        var skinCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var skinStack = new StackPanel { Spacing = 10 };

        var masterToggle = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetEnable3dShell"), IsChecked = s.Enable3dConsoleShell };
        masterToggle.IsCheckedChanged += (_, v) =>
        {
            s.Set3dConsoleShellEnabled(v, plat);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(RefreshBody);
        };
        skinStack.Children.Add(masterToggle);

        skinStack.Children.Add(ArtisticBezelSelectorPanel.Build(plat, this, compactMode: false, () => RefreshBody()));

        skinStack.Children.Add(new TextBlock
        {
            Text = GrafxLoc.Format("StudioPickSkinFmt", platTitle),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var recommended = GrafxAppSettings.GetSkinsForPlatform(plat);
        var orderedSkins = new List<NecConsoleSkin>(25);
        foreach (var sk in recommended)
        {
            if (!orderedSkins.Contains(sk)) orderedSkins.Add(sk);
        }
        foreach (var sk in Enum.GetValues<NecConsoleSkin>())
        {
            if (!orderedSkins.Contains(sk)) orderedSkins.Add(sk);
        }

        var currentSkin = s.GetEffectiveSkinForPlatform(plat);
        var skinsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var skin in orderedSkins)
        {
            var pal = GrafxConsoleSkinRenderer.GetPalette(skin);
            string displayName = GrafxConsoleSkinRenderer.GetLocalizedSkinName(skin);
            bool active = currentSkin == skin;
            skinsWrap.Children.Add(CreateSkinTile(plat, pal, displayName, active, () =>
            {
                s.SetSkinForPlatform(plat, skin);
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            }));
        }
        skinStack.Children.Add(skinsWrap);

        skinStack.Children.Add(CreateSlider(GrafxLoc.T("SetSkinDimLabel"), 30, 100, s.GetSkinDimmingForPlatform(plat), "%", v =>
        {
            s.SetSkinDimmingForPlatform(plat, (int)Math.Round(v));
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var nightCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("StudioSkinDimmingLong"), IsChecked = s.SkinNightDimming };
        nightCheck.IsCheckedChanged += (_, v) =>
        {
            s.SkinNightDimming = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        skinStack.Children.Add(nightCheck);
        skinCard.Content = skinStack;
        _bodyStack.Children.Add(skinCard);

        // 2. Per-System Overlay Profile & Live SkiaSharp Preview
        var prof = s.GetOverlayProfileForPlatform(plat);
        var overlayCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        _ovGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,300"), ColumnSpacing = 16, RowSpacing = 12 };

        var controlsCol = new StackPanel { Spacing = 8 };
        controlsCol.Children.Add(new TextBlock
        {
            Text = GrafxLoc.Format("StudioOverlayProfileFmt", platTitle),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        controlsCol.Children.Add(CreateCombo(GrafxLoc.T("StudioOverlayLayoutLabel"), Enum.GetValues<OverlayBezelStyle>().Select(GetLocalizedOverlayLayoutName).ToArray(), (int)prof.OverlayLayout, idx =>
        {
            prof.OverlayLayout = (OverlayBezelStyle)idx;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateCombo(GrafxLoc.T("StudioBtnStyleLabel"), Enum.GetValues<OverlayButtonStyle>().Select(GetLocalizedButtonStyleName).ToArray(), (int)prof.ButtonStyle, idx =>
        {
            prof.ButtonStyle = (OverlayButtonStyle)idx;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateCombo(GrafxLoc.T("SystemLcdFilterLabel"),
        [
            GrafxLoc.T("FilterNearest"),
            GrafxLoc.T("FilterBilinear"),
            GrafxLoc.T("FilterCrtScanlines"),
            GrafxLoc.T("FilterLcdGrid"),
            GrafxLoc.T("FilterRgbSubpixel"),
            GrafxLoc.T("FilterXbrzLite"),
            GrafxLoc.T("FilterSharpBilinear"),
            GrafxLoc.T("FilterFsr1"),
            GrafxLoc.T("FilterFsr3")
        ], Math.Clamp((int)prof.VideoFilter, 0, 8), idx =>
        {
            prof.VideoFilter = (StormVideoFilter)idx;
            s.VideoFilter = prof.VideoFilter;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        controlsCol.Children.Add(CreateSlider(GrafxLoc.T("StudioOverlayOpacityLabel"), 0.15, 1.0, prof.Opacity, "", v =>
        {
            prof.Opacity = (float)v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateSlider(GrafxLoc.T("StudioOverlayScaleLabel"), 0.6, 1.6, prof.Scale, "x", v =>
        {
            prof.Scale = (float)v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        var deckCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("StudioShowButtonsChk"), IsChecked = prof.ShowControlsDeck };
        deckCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowControlsDeck = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(deckCheck);

        var sixCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetHwSixButtonPad"), IsChecked = prof.ShowSixButtons };
        sixCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowSixButtons = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(sixCheck);

        var turboCheck = new AuroraNeonCheckBox { Label = "Turbo I / Turbo II", IsChecked = prof.ShowTurboSwitches };
        turboCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowTurboSwitches = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(turboCheck);

        var kbToggleCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("KeyToggleKbLabel"), IsChecked = prof.ShowKeyboardToggle };
        kbToggleCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowKeyboardToggle = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        controlsCol.Children.Add(kbToggleCheck);

        var sepCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("StudioSeparateABChk"), IsChecked = prof.SeparateFaceButtons };
        sepCheck.IsCheckedChanged += (_, v) =>
        {
            prof.SeparateFaceButtons = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(sepCheck);

        controlsCol.Children.Add(CreateSlider(GrafxLoc.T("StudioAbSpacingLabel"), 95, 200, prof.ButtonSpacingPercent, "%", v =>
        {
            prof.ButtonSpacingPercent = (int)Math.Round(v);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        _ovGrid.Children.Add(controlsCol);

        _overlayLivePreview = new Image { Width = 280, Height = 165, Stretch = Stretch.Uniform };
        _previewFrame = new Border
        {
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.StrongBorder,
            BorderThickness = new Thickness(1),
            Padding = new Thickness(10),
            VerticalAlignment = VerticalAlignment.Center,
            Child = new StackPanel
            {
                Spacing = 8,
                HorizontalAlignment = HorizontalAlignment.Center,
                Children =
                {
                    new TextBlock { Text = GrafxLoc.T("StudioOverlayPreviewHdr"), FontSize = 10, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center },
                    _overlayLivePreview
                }
            }
        };
        _ovGrid.Children.Add(_previewFrame);
        Grid.SetColumn(_previewFrame, 1);
        ApplyOvGridLayout();

        overlayCard.Content = _ovGrid;
        _bodyStack.Children.Add(overlayCard);
        UpdateOverlayPreview(plat, prof);

        // 3. Per-System Screen Size, Position, Rotation & RetroArch Shader Preset
        var scr = prof.ScreenRect ?? new ScreenRectSettings();
        prof.ScreenRect = scr;

        var screenCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var screenStack = new StackPanel { Spacing = 8 };
        screenStack.Children.Add(new TextBlock
        {
            Text = GrafxLoc.Format("StudioScreenShaderHdrFmt", platTitle),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var presetRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 4) };
        (int Id, string Label)[] screenPresets =
        [
            (0, GrafxLoc.T("StudioPresetInsideSkin")),
            (1, GrafxLoc.T("StudioPresetMaxAspect")),
            (2, GrafxLoc.T("StudioPresetFullscreen")),
            (3, GrafxLoc.T("StudioPresetPixelPerfect"))
        ];
        foreach (var pr in screenPresets)
        {
            bool activePreset = !scr.UseCustom && scr.ScreenPreset == pr.Id;
            var pBtn = new AuroraVolumetricButton { IsHero = activePreset, Height = 30, Margin = new Thickness(0, 0, 8, 6), Padding = new Thickness(12, 0) };
            pBtn.Content = new TextBlock
            {
                Text = pr.Label,
                FontSize = 11,
                FontWeight = activePreset ? FontWeight.Bold : FontWeight.SemiBold,
                Foreground = activePreset ? Brushes.White : StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            pBtn.Click += (_, _) =>
            {
                scr.UseCustom = false;
                scr.ScreenPreset = pr.Id;
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            };
            presetRow.Children.Add(pBtn);
        }
        screenStack.Children.Add(presetRow);

        var hideSkinFs = new AuroraNeonCheckBox { Label = GrafxLoc.T("StudioAutoHideSkinFs"), IsChecked = scr.HideSkinInFullscreen };
        hideSkinFs.IsCheckedChanged += (_, v) =>
        {
            scr.HideSkinInFullscreen = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(hideSkinFs);

        var customCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("StudioCustomRectChk"), IsChecked = scr.UseCustom };
        customCheck.IsCheckedChanged += (_, v) =>
        {
            scr.UseCustom = v;
            if (v) scr.ScreenPreset = 4;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(customCheck);

        screenStack.Children.Add(CreateSlider(GrafxLoc.T("StudioScreenW"), 25, 100, Math.Round(scr.WidthFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.WidthFraction = (float)(v / 100.0);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(GrafxLoc.T("StudioScreenH"), 20, 100, Math.Round(scr.HeightFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.HeightFraction = (float)(v / 100.0);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(GrafxLoc.T("StudioScreenPosX"), 10, 90, Math.Round(scr.CenterX * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterX = (float)(v / 100.0);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(GrafxLoc.T("StudioScreenPosY"), 10, 90, Math.Round(scr.CenterY * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterY = (float)(v / 100.0);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        int[] rotAngles = [0, 90, 180, 270];
        int rotIdx = Math.Max(0, Array.IndexOf(rotAngles, scr.RotationDeg));
        screenStack.Children.Add(CreateCombo(GrafxLoc.T("StudioScreenRotLabel"), [GrafxLoc.T("StudioDeg0"), GrafxLoc.T("StudioDeg90"), GrafxLoc.T("StudioDeg180"), GrafxLoc.T("StudioDeg270")], rotIdx, idx =>
        {
            scr.RotationDeg = rotAngles[Math.Clamp(idx, 0, rotAngles.Length - 1)];
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        screenStack.Children.Add(RetroArchShaderEditorPanel.Build(plat, this, compactMode: false, () => RefreshBody()));

        var resetBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left };
        resetBtn.Content = new TextBlock { Text = GrafxLoc.T("StudioResetGeoBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetBtn.Click += (_, _) =>
        {
            prof.ScreenRect = new ScreenRectSettings();
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        };
        screenStack.Children.Add(resetBtn);

        screenCard.Content = screenStack;
        _bodyStack.Children.Add(screenCard);
    }

    private void UpdateOverlayPreview(StormPlatform plat, SystemOverlayProfile prof)
    {
        if (_overlayLivePreview != null)
        {
            _overlayLivePreview.Source = GrafxOverlayRenderer.RenderPreviewBitmap(280, 165, plat, prof);
        }
    }

    private static Border CreateSkinTile(StormPlatform plat, ConsoleSkinPalette pal, string displayName, bool isSelected, Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = 176,
            Margin = new Thickness(0, 0, 10, 10),
            Padding = new Thickness(8),
            CornerRadius = new CornerRadius(12),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };

        var stack = new StackPanel { Spacing = 6 };
        var imgBorder = new Border
        {
            Width = 158,
            Height = 108,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            Child = new Image
            {
                Width = 158,
                Height = 108,
                Stretch = Stretch.UniformToFill,
                Source = GrafxConsoleSkinRenderer.RenderPreviewBitmap(158, 108, plat, pal)
            }
        };
        stack.Children.Add(imgBorder);
        stack.Children.Add(new TextBlock
        {
            Text = displayName,
            FontSize = 11.5,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });

        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }

    public static string GetLocalizedOverlayLayoutName(OverlayBezelStyle style) => style switch
    {
        OverlayBezelStyle.None => GrafxLoc.T("SkinNoneLabel"),
        OverlayBezelStyle.MinimalFrame => GrafxLoc.T("OverlayLayoutMinimalFrame"),
        OverlayBezelStyle.ClassicBezel => GrafxLoc.T("OverlayLayoutClassicBezel"),
        OverlayBezelStyle.GlassDeck => GrafxLoc.T("OverlayLayoutGlassDeck"),
        OverlayBezelStyle.RetroPlastic => GrafxLoc.T("OverlayLayoutRetroPlastic"),
        OverlayBezelStyle.StormNeonDeck => GrafxLoc.T("OverlayLayoutStormNeonDeck"),
        OverlayBezelStyle.CyberGrid => GrafxLoc.T("OverlayLayoutCyberGrid"),
        OverlayBezelStyle.TrinitronBezel => GrafxLoc.T("OverlayLayoutTrinitronBezel"),
        _ => style.ToString(),
    };

    public static string GetLocalizedButtonStyleName(OverlayButtonStyle style) => style switch
    {
        OverlayButtonStyle.Tg16Charcoal => GrafxLoc.T("OverlayBtnTg16Charcoal"),
        OverlayButtonStyle.PceWhite => GrafxLoc.T("OverlayBtnPceWhite"),
        OverlayButtonStyle.CoreGrafxCyan => GrafxLoc.T("OverlayBtnCoreGrafxCyan"),
        OverlayButtonStyle.TurboDuoBlue => GrafxLoc.T("OverlayBtnTurboDuoBlue"),
        OverlayButtonStyle.SuperGrafxViolet => GrafxLoc.T("OverlayBtnSuperGrafxViolet"),
        OverlayButtonStyle.PcfxIndigo => GrafxLoc.T("OverlayBtnPcfxIndigo"),
        OverlayButtonStyle.NecComputerBeige => GrafxLoc.T("OverlayBtnNecComputerBeige"),
        OverlayButtonStyle.StormNeon => GrafxLoc.T("OverlayBtnStormNeon"),
        OverlayButtonStyle.MatteDark => GrafxLoc.T("OverlayBtnMatteDark"),
        OverlayButtonStyle.CrystalGlass => GrafxLoc.T("OverlayBtnCrystalGlass"),
        OverlayButtonStyle.Cyberpunk => GrafxLoc.T("OverlayBtnCyberpunk"),
        _ => style.ToString(),
    };

    private static Grid CreateCombo(string label, string[] options, int selectedIdx, Action<int> onChanged)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,220"), Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center });
        var combo = new ComboBox { ItemsSource = options, SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, options.Length - 1)), HorizontalAlignment = HorizontalAlignment.Stretch };
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0) onChanged(combo.SelectedIndex);
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private static Grid CreateSlider(string label, double min, double max, double val, string unit, Action<double> onChanged)
    {
        var g = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto"), Margin = new Thickness(0, 2) };
        var lbl = new TextBlock { Text = $"{label} {val:0.00} {unit}".Trim(), FontSize = 11, Foreground = StormThemeBrushes.BodyText };
        g.Children.Add(lbl);
        var sld = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(val, min, max), Height = 22 };
        sld.ValueChanged += (_, v) =>
        {
            lbl.Text = $"{label} {v:0.00} {unit}".Trim();
            onChanged(v);
        };
        g.Children.Add(sld);
        Grid.SetRow(sld, 1);
        return g;
    }
}
