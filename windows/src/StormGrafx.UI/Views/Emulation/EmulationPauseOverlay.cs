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
using StormGrafx.Core.Engine;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;
using StormGrafx.UI.Common;
using StormGrafx.UI.Views.Skins;

namespace StormGrafx.UI.Views.Emulation;

/// <summary>
/// Translucent 1:1 STORM DS Pause &amp; Live-Tuning Overlay (ESC) for all 11 NEC systems:
/// Quick Slots 1..4 + 2-column action tiles on the main card, expanding smoothly into
/// 10 Savestate Slots with Thumbnails, Media Swap, NEC Hardware &amp; Input, 24 3D Skins,
/// Video/Shaders/FSR1/FSR3, Audio DSP, STORM COMPILER, RAM Finder, and RetroAchievements.
/// </summary>
public class EmulationPauseOverlay : Border
{
    private readonly AuroraGlassCard _centerCard;
    private readonly Border _subNavBar;
    private readonly TextBlock _subBackLabel;
    private readonly TextBlock _subTitleLabel;
    private readonly StackPanel _bodyPanel;
    private readonly TextBlock _bannerGameTitle;
    private readonly TextBlock _bannerTelemetry;
    private readonly TextBlock _pausedBadgeLabel;
    private readonly TextBlock _resumeBtnLabel;
    private readonly Button _bottomRewindBtn;
    private readonly TextBlock _bottomRewindLabel;
    private readonly TextBlock _bottomResetLabel;
    private readonly TextBlock _bottomExitLabel;

    private int _subView = -1;
    private bool _pendingHardcoreConfirm;
    private bool _fsr3BlockedNotice;

    private StormMemoryRegion _ramRegion = StormMemoryRegion.Wram;
    private int _ramValSize = 1;
    private string _ramSearchInput = "0";
    private string _ramWriteInput = "99";
    private List<(uint Offset, uint Value)> _ramHits = [];
    private Func<string> _ramStatusProvider = () => GrafxLoc.T("RamTapNewSearch");

    public event Action? ResumeRequested;
    public event Action? StopRequested;
    public event Action<int>? SaveSlotRequested;
    public event Action<int>? LoadSlotRequested;
    public event Action? RewindRequested;
    public event Action? ResetRequested;

    public EmulationPauseOverlay()
    {
        Background = new SolidColorBrush(Color.FromArgb(210, 10, 12, 20));
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Stretch;
        Padding = new Thickness(24, 20);

        _centerCard = new AuroraGlassCard
        {
            Width = 560,
            MaxWidth = 560,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Padding = new Thickness(24, 20),
            SpotlightEnabled = true
        };

        var root = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto,*,Auto") };

        // DS Header: Game Title + PAUSED pill & telemetry on left, AuroraVolumetricButton Resume on right
        var headerRow = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            ColumnSpacing = 12
        };

        var titleStack = new StackPanel { Spacing = 2, VerticalAlignment = VerticalAlignment.Center };
        var titleRow = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        _bannerGameTitle = new TextBlock
        {
            Text = "STORM GRAFX",
            FontSize = 16,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 0, 8, 2),
            TextWrapping = TextWrapping.Wrap
        };
        _pausedBadgeLabel = new TextBlock
        {
            Text = GrafxLoc.T("PauseBadge"),
            FontSize = 9.5,
            FontWeight = FontWeight.Black,
            Foreground = Brushes.White
        };
        var pausedBadge = new Border
        {
            CornerRadius = new CornerRadius(5),
            Background = new SolidColorBrush(Color.Parse("#EF4444")),
            Padding = new Thickness(7, 2),
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 0, 0, 2),
            Child = _pausedBadgeLabel
        };
        titleRow.Children.Add(_bannerGameTitle);
        titleRow.Children.Add(pausedBadge);
        titleStack.Children.Add(titleRow);

        _bannerTelemetry = new TextBlock
        {
            Text = GrafxLoc.T("PauseEscReturnFull"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        };
        titleStack.Children.Add(_bannerTelemetry);
        headerRow.Children.Add(titleStack);

        var resumeBtn = new AuroraVolumetricButton
        {
            IsHero = true,
            Height = 36,
            Width = 140
        };
        var resContent = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        resContent.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.PlayPrism, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _resumeBtnLabel = new TextBlock
        {
            Text = GrafxLoc.T("PauseBtnResume"),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        resContent.Children.Add(_resumeBtnLabel);
        resumeBtn.Content = resContent;
        resumeBtn.Click += (_, _) => ResumeRequested?.Invoke();
        headerRow.Children.Add(resumeBtn);
        Grid.SetColumn(resumeBtn, 1);
        root.Children.Add(headerRow);

        // 1px divider + sub-view Back bar
        var dividerStack = new StackPanel { Spacing = 10, Margin = new Thickness(0, 12, 0, 10) };
        dividerStack.Children.Add(new Border { Height = 1, Background = StormThemeBrushes.SubtleBorder });

        _subNavBar = new Border
        {
            IsVisible = false,
            Padding = new Thickness(0, 0, 0, 2)
        };
        var subGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*"), ColumnSpacing = 12 };
        _subBackLabel = new TextBlock
        {
            Text = GrafxLoc.T("PauseBackToMenu"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        var backBtn = new Border
        {
            Padding = new Thickness(12, 6),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.HoverSurface,
            BorderBrush = StormThemeBrushes.Accent,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _subBackLabel
        };
        backBtn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            SwitchSubView(-1);
        };
        subGrid.Children.Add(backBtn);

        _subTitleLabel = new TextBlock
        {
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        subGrid.Children.Add(_subTitleLabel);
        Grid.SetColumn(_subTitleLabel, 1);
        _subNavBar.Child = subGrid;
        dividerStack.Children.Add(_subNavBar);

        root.Children.Add(dividerStack);
        Grid.SetRow(dividerStack, 1);

        // Scrollable Body (Main Pause View or active sub-view)
        var scroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 4, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        _bodyPanel = new StackPanel { Spacing = 12 };
        scroll.Content = _bodyPanel;
        root.Children.Add(scroll);
        Grid.SetRow(scroll, 2);

        // DS Bottom Bar: Rewind flat button left, Reset + Exit to Library AuroraVolumetricButtons right
        var bottomRow = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            Margin = new Thickness(0, 12, 0, 0),
            ColumnSpacing = 8
        };

        _bottomRewindBtn = new Button
        {
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Padding = new Thickness(2, 4),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center
        };
        var rwStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6 };
        rwStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.RewindVortex, Size = 15, VerticalAlignment = VerticalAlignment.Center });
        _bottomRewindLabel = new TextBlock
        {
            Text = GrafxLoc.T("PauseBtnRewind"),
            FontSize = 11,
            Foreground = new SolidColorBrush(Color.Parse("#94A3B8")),
            VerticalAlignment = VerticalAlignment.Center
        };
        rwStack.Children.Add(_bottomRewindLabel);
        _bottomRewindBtn.Content = rwStack;
        _bottomRewindBtn.Click += (_, _) =>
        {
            if (StormGrafxUiState.Instance.Emulator.IsHardcoreMode)
            {
                StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("CoreRewindHardcoreBlocked"));
                return;
            }
            AuroraTactileFeedbackService.Instance.PlayClick();
            RewindRequested?.Invoke();
        };
        bottomRow.Children.Add(_bottomRewindBtn);

        var rightActions = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 8,
            VerticalAlignment = VerticalAlignment.Center
        };

        var resetBtn = new AuroraVolumetricButton
        {
            Height = 32,
            MinWidth = 116,
            Padding = new Thickness(10, 2)
        };
        var rstStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        rstStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ResetCycle, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _bottomResetLabel = new TextBlock
        {
            Text = GrafxLoc.T("PauseBtnReset"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#F59E0B")),
            VerticalAlignment = VerticalAlignment.Center
        };
        rstStack.Children.Add(_bottomResetLabel);
        resetBtn.Content = rstStack;
        resetBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            ResetRequested?.Invoke();
        };
        rightActions.Children.Add(resetBtn);

        var exitBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Width = 164,
            Padding = new Thickness(8, 2)
        };
        var exStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        exStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.StopOctagon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _bottomExitLabel = new TextBlock
        {
            Text = GrafxLoc.T("PauseBtnExitLib"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#EF4444")),
            VerticalAlignment = VerticalAlignment.Center
        };
        exStack.Children.Add(_bottomExitLabel);
        exitBtn.Content = exStack;
        exitBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StopRequested?.Invoke();
        };
        rightActions.Children.Add(exitBtn);

        bottomRow.Children.Add(rightActions);
        Grid.SetColumn(rightActions, 1);

        root.Children.Add(bottomRow);
        Grid.SetRow(bottomRow, 3);

        _centerCard.Content = root;
        Child = _centerCard;

        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLanguage);
        StormThemeBrushes.BindTheme(this, () =>
        {
            _bannerGameTitle.Foreground = StormThemeBrushes.Accent;
            _bannerTelemetry.Foreground = StormThemeBrushes.SecondaryText;
            _subBackLabel.Foreground = StormThemeBrushes.PrimaryText;
            _subTitleLabel.Foreground = StormThemeBrushes.Accent;
            RefreshView();
        });

        RefreshView();
    }

    private void RefreshLanguage()
    {
        _pausedBadgeLabel.Text = GrafxLoc.T("PauseBadge");
        _resumeBtnLabel.Text = GrafxLoc.T("PauseBtnResume");
        _subBackLabel.Text = GrafxLoc.T("PauseBackToMenu");
        _bottomRewindLabel.Text = GrafxLoc.T("PauseBtnRewind");
        _bottomResetLabel.Text = GrafxLoc.T("PauseBtnReset");
        _bottomExitLabel.Text = GrafxLoc.T("PauseBtnExitLib");
        UpdateBannerTelemetry();
        RefreshView();
    }

    private void UpdateBannerTelemetry()
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        var m = StormGrafxUiState.Instance.LastMetrics;
        var stats = emu.GetCompilerStats();
        string hcTag = emu.IsHardcoreMode ? GrafxLoc.T("PauseHardcoreTag") : string.Empty;
        string jitTag = stats.compiled_blocks > 0 ? $" | STORM COMPILER:{stats.compiled_blocks} ({stats.fast_dispatch_hit_rate:P0})" : string.Empty;
        string platName = GrafxRomRecord.GetPlatformFullName(GetActivePlatform());
        string coreName = string.IsNullOrWhiteSpace(emu.ActiveCoreName) ? m.ActiveCore : emu.ActiveCoreName;
        _bannerTelemetry.Text = $"{GrafxLoc.T("PauseEscReturnFull")} | {platName} | {coreName} | {m.MeasuredFps:0.0} FPS{jitTag}{hcTag}";
    }

    public void RefreshOnOpen()
    {
        _subView = -1;
        var rom = StormGrafxUiState.Instance.SelectedRom;
        _bannerGameTitle.Text = rom != null ? rom.GetDisplayTitle() : "STORM GRAFX";
        UpdateBannerTelemetry();

        bool hc = StormGrafxUiState.Instance.Emulator.IsHardcoreMode;
        _bottomRewindBtn.IsEnabled = !hc;
        _bottomRewindBtn.Opacity = hc ? 0.42 : 1.0;
        StormTooltipHelper.Apply(_bottomRewindBtn, hc ? GrafxLoc.T("CoreRewindHardcoreBlocked") : GrafxLoc.T("PauseBtnRewind"));

        RefreshView();
    }

    private void SwitchSubView(int subView)
    {
        _subView = subView;
        RefreshView();
    }

    private string GetSubViewTitle(int subView) => subView switch
    {
        0 => GrafxLoc.T("PauseTabSlots"),
        1 => GrafxLoc.T("PauseTabSkins"),
        2 => GrafxLoc.T("PauseTabVideo"),
        3 => GrafxLoc.T("PauseTabAudio"),
        4 => GrafxLoc.T("MediaSwapTitle"),
        5 => "STORM COMPILER",
        6 => GrafxLoc.T("PauseTabRam"),
        7 => "RetroAchievements",
        8 => GrafxLoc.T("PauseTileHwTitle"),
        _ => string.Empty,
    };

    private void RefreshView()
    {
        bool isMain = _subView < 0;
        _centerCard.Width = isMain ? 560 : double.NaN;
        _centerCard.MaxWidth = isMain ? 560 : 760;
        _centerCard.HorizontalAlignment = isMain ? HorizontalAlignment.Center : HorizontalAlignment.Stretch;
        _subNavBar.IsVisible = !isMain;
        _subTitleLabel.Text = GetSubViewTitle(_subView);

        _bodyPanel.Children.Clear();
        switch (_subView)
        {
            case -1: BuildMainPauseView(); break;
            case 0: BuildSlotsTab(); break;
            case 1: BuildSkinOverlayTab(); break;
            case 2: BuildVideoTab(); break;
            case 3: BuildAudioMixerTab(); break;
            case 4: BuildMediaSwapTab(); break;
            case 5: BuildCompilerAndCoreTab(); break;
            case 6: BuildRamFinderTab(); break;
            case 7: BuildRetroAchievementsTab(); break;
            case 8: BuildNecHardwareAndInputTab(); break;
        }
    }

    private void BuildMainPauseView()
    {
        bool hc = StormGrafxUiState.Instance.Emulator.IsHardcoreMode;
        string romKey = StormGrafxUiState.Instance.Emulator.ActiveRomKey;

        // Section Header: Quick Slots 1..4 + Link to All 10 Slots
        var slotsHdr = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
        slotsHdr.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("InspectorQuickSlots"),
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center
        });

        var allSlotsLink = new Border
        {
            Padding = new Thickness(8, 3),
            CornerRadius = new CornerRadius(6),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock
            {
                Text = GrafxLoc.T("PauseAllSlotsLink"),
                FontSize = 10,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.Accent
            }
        };
        allSlotsLink.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            SwitchSubView(0);
        };
        slotsHdr.Children.Add(allSlotsLink);
        Grid.SetColumn(allSlotsLink, 1);
        _bodyPanel.Children.Add(slotsHdr);

        // Quick Save & Load Grid (Slots 1..4)
        var slotsGrid = new UniformGrid { Columns = 4 };
        for (int i = 0; i < 4; i++)
        {
            int slot = i;
            string stPath = StormGrafxPaths.GetSaveStateFilePath(romKey, slot);
            string thumbPath = StormGrafxPaths.GetSaveStateThumbnailPath(romKey, slot);
            bool exists = File.Exists(stPath);
            var thumbBmp = File.Exists(thumbPath) ? BitmapHelper.LoadBitmapCached(thumbPath) : null;

            var card = new Border
            {
                Margin = new Thickness(3),
                Padding = new Thickness(6),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = exists ? new SolidColorBrush(Color.FromArgb(120, 16, 185, 129)) : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(8)
            };

            var sPanel = new StackPanel { Spacing = 5 };
            var slotTitleRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 4 };
            slotTitleRow.Children.Add(new TextBlock
            {
                Text = GrafxLoc.Format("SlotNumberFmt", slot + 1),
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            });

            if (thumbBmp != null)
            {
                var thumbBadge = new Border
                {
                    Width = 22,
                    Height = 14,
                    CornerRadius = new CornerRadius(3),
                    BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
                    BorderThickness = new Thickness(1),
                    ClipToBounds = true,
                    VerticalAlignment = VerticalAlignment.Center,
                    Child = new Image { Source = thumbBmp, Stretch = Stretch.UniformToFill }
                };
                slotTitleRow.Children.Add(thumbBadge);
                Grid.SetColumn(thumbBadge, 1);
            }
            else if (exists)
            {
                var dotBadge = new Border
                {
                    Width = 8,
                    Height = 8,
                    CornerRadius = new CornerRadius(4),
                    Background = new SolidColorBrush(Color.Parse("#10B981")),
                    VerticalAlignment = VerticalAlignment.Center
                };
                slotTitleRow.Children.Add(dotBadge);
                Grid.SetColumn(dotBadge, 1);
            }
            sPanel.Children.Add(slotTitleRow);

            var btnRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,*"), ColumnSpacing = 4 };
            var saveBtn = CreateMiniSlotButton(GrafxLoc.T("PauseQuickSaveShort"), Color.Parse("#10B981"), () =>
            {
                SaveSlotRequested?.Invoke(slot);
                RefreshView();
            });
            var loadBtn = CreateMiniSlotButton(GrafxLoc.T("PauseQuickLoadShort"), Color.Parse("#38BDF8"), () =>
            {
                if (hc)
                {
                    StormGrafxUiState.Instance.NotifyStatus(GrafxLoc.T("CoreLoadHardcoreBlocked"));
                    return;
                }
                LoadSlotRequested?.Invoke(slot);
                ResumeRequested?.Invoke();
            });
            if (hc)
            {
                loadBtn.Opacity = 0.45;
                StormTooltipHelper.Apply(loadBtn, GrafxLoc.T("CoreLoadHardcoreBlocked"));
            }
            btnRow.Children.Add(saveBtn);
            btnRow.Children.Add(loadBtn);
            Grid.SetColumn(loadBtn, 1);

            sPanel.Children.Add(btnRow);
            card.Child = sPanel;
            slotsGrid.Children.Add(card);
        }
        _bodyPanel.Children.Add(slotsGrid);

        // 2-Column Action Tile Grid (1:1 STORM DS aesthetic)
        var tuningGrid = new UniformGrid { Columns = 2 };
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.SaveSlotRibbon, GrafxLoc.T("PauseTabSlots"), GrafxLoc.T("PauseTileSlotsSub"), () => SwitchSubView(0)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.RomCartridge, GrafxLoc.T("MediaSwapTitle"), GrafxLoc.T("PauseTileMediaSub"), () => SwitchSubView(4)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.GamepadController, GrafxLoc.T("PauseTileHwTitle"), GrafxLoc.T("PauseTileHwSub"), () => SwitchSubView(8)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.DualScreenLayout, GrafxLoc.T("PauseTabSkins"), GrafxLoc.T("PauseTileSkinsSub"), () => SwitchSubView(1)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.ShaderPrism, GrafxLoc.T("PauseTabVideo"), GrafxLoc.T("PauseTileVideoSub"), () => SwitchSubView(2)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.AudioWaveDsp, GrafxLoc.T("PauseTabAudio"), GrafxLoc.T("PauseTileAudioSub"), () => SwitchSubView(3)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.SettingsCore, "STORM COMPILER", GrafxLoc.T("PauseTileCompilerSub"), () => SwitchSubView(5)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.MemoryRam, GrafxLoc.T("PauseTabRam"), GrafxLoc.T("PauseTileRamSub"), () => SwitchSubView(6)));
        tuningGrid.Children.Add(CreateActionTile(AuroraIconKind.TrophyCrown, "RetroAchievements", GrafxLoc.T("PauseTileRaSub"), () => SwitchSubView(7)));

        _bodyPanel.Children.Add(tuningGrid);
    }

    private static StormPlatform GetActivePlatform()
    {
        var plat = StormGrafxUiState.Instance.Emulator.ActivePlatform;
        if (plat != StormPlatform.None) return plat;
        return StormGrafxUiState.Instance.SelectedRom?.Platform is { } p && p != StormPlatform.None
            ? p
            : StormPlatform.Tg16;
    }

    private void BuildSlotsTab()
    {
        bool hc = StormGrafxUiState.Instance.Emulator.IsHardcoreMode;
        if (hc)
        {
            _bodyPanel.Children.Add(new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = new SolidColorBrush(Color.FromArgb(40, 250, 204, 21)),
                BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = GrafxLoc.T("CoreLoadHardcoreBlocked"),
                    FontSize = 11.5,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            });
        }

        string romKey = StormGrafxUiState.Instance.Emulator.ActiveRomKey;
        var grid = new UniformGrid { Columns = 2 };

        for (int i = 0; i < 10; i++)
        {
            int slot = i;
            string stPath = StormGrafxPaths.GetSaveStateFilePath(romKey, slot);
            string thumbPath = StormGrafxPaths.GetSaveStateThumbnailPath(romKey, slot);
            bool exists = File.Exists(stPath);

            var card = new Border
            {
                Margin = new Thickness(4),
                Padding = new Thickness(8),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };

            var row = new Grid { ColumnDefinitions = new ColumnDefinitions("76,*,Auto") };
            var thumb = new Border
            {
                Width = 68,
                Height = 46,
                CornerRadius = new CornerRadius(6),
                Background = new SolidColorBrush(Color.FromArgb(140, 0, 0, 0)),
                ClipToBounds = true,
                Child = new Image { Stretch = Stretch.Uniform, Source = BitmapHelper.LoadBitmapCached(thumbPath) }
            };
            row.Children.Add(thumb);

            var info = new StackPanel { VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(8, 0), Spacing = 2 };
            info.Children.Add(new TextBlock { Text = GrafxLoc.Format("SlotNumberFmt", slot + 1), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText });
            info.Children.Add(new TextBlock
            {
                Text = exists ? $"{File.GetLastWriteTime(stPath):dd.MM.yyyy HH:mm}" : GrafxLoc.T("SlotEmptyLabel"),
                FontSize = 10,
                Foreground = StormThemeBrushes.SecondaryText
            });
            row.Children.Add(info);
            Grid.SetColumn(info, 1);

            var btns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4, VerticalAlignment = VerticalAlignment.Center };
            btns.Children.Add(CreateMiniBtn(GrafxLoc.T("PauseSaveBtn"), Color.Parse("#10B981"), () =>
            {
                SaveSlotRequested?.Invoke(slot);
                RefreshView();
            }));
            var loadBtn = CreateMiniBtn(GrafxLoc.T("PauseLoadBtn"), Color.Parse("#38BDF8"), () =>
            {
                if (!hc)
                {
                    LoadSlotRequested?.Invoke(slot);
                    ResumeRequested?.Invoke();
                }
            });
            if (hc)
            {
                loadBtn.IsEnabled = false;
                loadBtn.Opacity = 0.42;
                StormTooltipHelper.Apply(loadBtn, GrafxLoc.T("CoreLoadHardcoreBlocked"));
            }
            btns.Children.Add(loadBtn);
            row.Children.Add(btns);
            Grid.SetColumn(btns, 2);

            card.Child = row;
            grid.Children.Add(card);
        }
        _bodyPanel.Children.Add(grid);

        var toolsRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        var patchBtn = CreateActionPill(GrafxLoc.T("PauseApplyPatchBtn"), Color.Parse("#8B5CF6"), async () => await PickAndApplyPatchAsync());
        patchBtn.Margin = new Thickness(0, 0, 8, 4);
        if (hc)
        {
            patchBtn.IsEnabled = false;
            patchBtn.Opacity = 0.45;
        }
        toolsRow.Children.Add(patchBtn);

        if (StormGrafxUiState.Instance.SelectedRom != null)
        {
            var cheatBtn = CreateActionPill(GrafxLoc.T("PauseCheatMgrBtn"), Color.Parse("#EC4899"), () =>
            {
                StormGrafxUiState.Instance.RequestRomModal(StormGrafxUiState.Instance.SelectedRom, 1);
            });
            cheatBtn.Margin = new Thickness(0, 0, 8, 4);
            toolsRow.Children.Add(cheatBtn);
        }
        _bodyPanel.Children.Add(toolsRow);
    }

    private async Task PickAndApplyPatchAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
        {
            Title = GrafxLoc.T("PausePickPatchTitle"),
            AllowMultiple = false
        });
        string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(path))
        {
            StormGrafxUiState.Instance.Emulator.ApplyPatchFile(path);
        }
    }

    private void BuildSkinOverlayTab()
    {
        var s = StormGrafxUiState.Instance.Settings;
        var plat = GetActivePlatform();
        var prof = s.GetOverlayProfileForPlatform(plat);
        bool shellEnabled = s.Enable3dConsoleShell;

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GrafxLoc.Format("PauseActivePlatFmt", GrafxRomRecord.GetPlatformFullName(plat)),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });

        var shellCardStack = new StackPanel { Spacing = 4 };
        var shellToggle = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetEnable3dShell"), IsChecked = shellEnabled };
        shellToggle.IsCheckedChanged += (_, v) =>
        {
            s.Set3dConsoleShellEnabled(v, plat);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(RefreshView);
        };
        shellCardStack.Children.Add(shellToggle);
        shellCardStack.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("SetEnable3dShellSub"),
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(30, 0, 0, 0)
        });
        _bodyPanel.Children.Add(new Border
        {
            Padding = new Thickness(10, 8),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = shellEnabled ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = shellCardStack
        });

        var allSkins = Enum.GetValues<NecConsoleSkin>();
        var skinLabels = allSkins.Select(GrafxConsoleSkinRenderer.GetLocalizedSkinName).ToArray();
        var currentSkin = s.GetEffectiveSkinForPlatform(plat);
        int skinIdx = Math.Max(0, Array.IndexOf(allSkins, currentSkin));
        var skinCombo = CreateCombo(GrafxLoc.T("InspectorSkin"), skinLabels, skinIdx, idx =>
        {
            s.SetSkinForPlatform(plat, allSkins[idx]);
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(RefreshView);
        });
        skinCombo.IsEnabled = shellEnabled;
        skinCombo.Opacity = shellEnabled ? 1.0 : 0.45;
        _bodyPanel.Children.Add(skinCombo);

        _bodyPanel.Children.Add(new Border
        {
            Padding = new Thickness(10, 8),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = ArtisticBezelSelectorPanel.Build(plat, this, compactMode: true, RefreshView)
        });

        if (!shellEnabled)
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = GrafxLoc.T("SkinDisabledLabel"),
                FontSize = 10.5,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 2)
            });
        }

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("StudioOverlayLayoutLabel"), Enum.GetValues<OverlayBezelStyle>().Select(Views.Skins.GrafxSkinAndOverlayViews.GetLocalizedOverlayLayoutName).ToArray(), (int)prof.OverlayLayout, idx =>
        {
            prof.OverlayLayout = (OverlayBezelStyle)idx;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("StudioBtnStyleLabel"), Enum.GetValues<OverlayButtonStyle>().Select(Views.Skins.GrafxSkinAndOverlayViews.GetLocalizedButtonStyleName).ToArray(), (int)prof.ButtonStyle, idx =>
        {
            prof.ButtonStyle = (OverlayButtonStyle)idx;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var deckCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("StudioShowButtonsChk"), IsChecked = prof.ShowControlsDeck };
        deckCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowControlsDeck = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        _bodyPanel.Children.Add(deckCheck);

        var sixBtnCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetHwSixButtonPad"), IsChecked = prof.ShowSixButtons };
        sixBtnCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowSixButtons = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        _bodyPanel.Children.Add(sixBtnCheck);

        var turboCheck = new AuroraNeonCheckBox { Label = "Turbo I / Turbo II", IsChecked = prof.ShowTurboSwitches };
        turboCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowTurboSwitches = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        _bodyPanel.Children.Add(turboCheck);

        var dimCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetSkinDimLabel"), IsChecked = s.SkinNightDimming };
        dimCheck.IsCheckedChanged += (_, v) =>
        {
            s.SkinNightDimming = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
        };
        dimCheck.IsEnabled = shellEnabled;
        dimCheck.Opacity = shellEnabled ? 1.0 : 0.45;
        _bodyPanel.Children.Add(dimCheck);
    }

    private void BuildVideoTab()
    {
        var s = StormGrafxUiState.Instance.Settings;
        int[] resScales = [1, 2, 3, 4, 5, 6, 7, 8, 12, 16];
        string[] resScaleLabels =
        [
            GrafxLoc.T("SetScale1xShort"),
            "2x HD",
            "3x Full HD",
            "4x Ultra HD",
            "5x",
            "6x",
            "7x",
            "8x",
            "12x",
            "16x"
        ];
        int resIdx = Math.Max(0, Array.IndexOf(resScales, s.ResolutionScale));
        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("SetVidInternalScale"), resScaleLabels, resIdx, idx =>
        {
            s.ResolutionScale = resScales[Math.Clamp(idx, 0, resScales.Length - 1)];
            if (s.ResolutionScale > 1 && s.UpscaleMode == StormUpscaleMode.None) s.UpscaleMode = StormUpscaleMode.Xbrz;
            StormGrafxUiState.Instance.SaveSettings();
        }));
        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("UpscalingAlgorithmLabel"),
        [
            GrafxLoc.T("SetUpscalerNearestDesc"),
            GrafxLoc.T("SetUpscalerXbrzDesc"),
            GrafxLoc.T("SetUpscalerScale2xDesc"),
            GrafxLoc.T("SetUpscalerMmpxDesc"),
            GrafxLoc.T("SetUpscalerLcdDesc"),
            GrafxLoc.T("SetUpscalerCrtDesc")
        ], Math.Clamp((int)s.UpscaleMode, 0, 5), idx =>
        {
            s.UpscaleMode = (StormUpscaleMode)idx;
            if (s.UpscaleMode == StormUpscaleMode.None) s.ResolutionScale = 1;
            else if (s.ResolutionScale < 2) s.ResolutionScale = 2;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        bool hc = StormGrafxUiState.Instance.Emulator.IsHardcoreMode;
        var ocSlider = CreateSlider(hc ? GrafxLoc.T("SetCpuOverclockHardcore") : GrafxLoc.T("SetCpuOverclockLabel"), 50, 400, hc ? 100 : s.CpuOverclockPct, "%", v =>
        {
            if (hc) return;
            s.CpuOverclockPct = Math.Clamp((int)v, 50, 400);
            StormGrafxUiState.Instance.SaveSettings();
        }, v => Math.Clamp(Math.Round(v / 25.0) * 25.0, 50, 400));
        if (hc)
        {
            ocSlider.IsEnabled = false;
            ocSlider.Opacity = 0.45;
            StormTooltipHelper.Apply(ocSlider, GrafxLoc.T("CoreHardcoreActivated"));
        }
        _bodyPanel.Children.Add(ocSlider);

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("SetFrameSkipLabel"),
        [
            GrafxLoc.T("SetFrameSkip0"),
            GrafxLoc.T("SetFrameSkip1"),
            GrafxLoc.T("SetFrameSkip2"),
            GrafxLoc.T("SetFrameSkip3"),
            GrafxLoc.T("SetFrameSkip4")
        ], Math.Clamp(s.FrameSkip, 0, 4), idx =>
        {
            s.FrameSkip = idx;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("SetColorModesLabel"),
        [
            GrafxLoc.T("SetColorOff"),
            GrafxLoc.T("SetColorPceRgb"),
            GrafxLoc.T("SetColorTg16Composite"),
            GrafxLoc.T("SetColorTeLcd"),
            GrafxLoc.T("SetColorPc98Crt"),
            GrafxLoc.T("SetColorPc6001Green"),
            GrafxLoc.T("SetColorModernBoost"),
            GrafxLoc.T("SetColorPc98Amber")
        ], Math.Clamp((int)s.ColorCorrectionMode, 0, 7), idx =>
        {
            s.ColorCorrectionMode = (StormColorCorrectionMode)idx;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        bool isLiteProfile = s.OptimizationProfile == StormOptimizationProfile.Lite;
        if (isLiteProfile)
        {
            s.FrameGeneration = false;
            if (s.VideoFilter == StormVideoFilter.Fsr3)
            {
                s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var p in GrafxAppSettings.AllNecPlatforms)
                {
                    s.GetOverlayProfileForPlatform(p).VideoFilter = StormVideoFilter.Bilinear;
                }
            }
        }

        var activePlat = GetActivePlatform();
        var activeProf = s.GetOverlayProfileForPlatform(activePlat);
        string activeShaderPath = activeProf.RetroArchShaderPath ?? string.Empty;
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath) || s.CustomShaderPasses.Count > 0;
        bool isFsrFilter = s.VideoFilter is StormVideoFilter.Fsr1 or StormVideoFilter.Fsr3;
        bool canTuneFsr = isFsrFilter && !hasCustomShader;

        _bodyPanel.Children.Add(BuildVideoInterlockNote(s, activeProf, isLiteProfile, hasCustomShader && string.IsNullOrWhiteSpace(activeShaderPath) ? "custom_chain" : activeShaderPath, canTuneFsr, out var interlockSummaryText));

        string fsr3OptionLabel = isLiteProfile
            ? $"{GrafxLoc.T("FilterFsr3")} [{GrafxLoc.T("FsrInterlockLockedTag")}]"
            : GrafxLoc.T("FilterFsr3");

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("SetVideoFilterLabel"),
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
        ], Math.Clamp((int)s.VideoFilter, 0, 8), idx =>
        {
            var filter = (StormVideoFilter)idx;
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
            activeProf.VideoFilter = filter;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            StormGrafxUiState.Instance.SaveSettings();
            Dispatcher.UIThread.Post(RefreshView);
        }));

        if (isLiteProfile)
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = _fsr3BlockedNotice ? GrafxLoc.T("FsrInterlockFsr3RejectedMsg") : GrafxLoc.T("FsrInterlockFsr3LockHint"),
                FontSize = 10.5,
                FontWeight = _fsr3BlockedNotice ? FontWeight.SemiBold : FontWeight.Normal,
                Foreground = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309")),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, -2, 0, 2)
            });
        }

        var fsrQualityRow = CreateCombo(GrafxLoc.T("FsrQualityLabel"),
        [
            GrafxLoc.T("FsrQuality0"),
            GrafxLoc.T("FsrQuality1"),
            GrafxLoc.T("FsrQuality2"),
            GrafxLoc.T("FsrQuality3"),
            GrafxLoc.T("FsrQuality4"),
            GrafxLoc.T("FsrQuality5")
        ], Math.Clamp(s.FsrQualityMode, 0, 5), idx =>
        {
            s.FsrQualityMode = idx;
            StormGrafxUiState.Instance.SaveSettings();
            if (canTuneFsr && interlockSummaryText != null)
            {
                interlockSummaryText.Text = FormatActiveFsrSummary(s);
            }
        });
        fsrQualityRow.IsEnabled = canTuneFsr;
        fsrQualityRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        _bodyPanel.Children.Add(fsrQualityRow);

        var fsrSharpnessRow = CreateSlider(GrafxLoc.T("FsrSharpnessLabel"), 0, 100, s.FsrSharpness, "%", v =>
        {
            s.FsrSharpness = Math.Clamp((int)Math.Round(v), 0, 100);
            StormGrafxUiState.Instance.SaveSettings();
            if (canTuneFsr && interlockSummaryText != null)
            {
                interlockSummaryText.Text = FormatActiveFsrSummary(s);
            }
        });
        fsrSharpnessRow.IsEnabled = canTuneFsr;
        fsrSharpnessRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        _bodyPanel.Children.Add(fsrSharpnessRow);

        var fgCheck = new AuroraNeonCheckBox { Label = GrafxLoc.T("FrameGenToggle"), IsChecked = !isLiteProfile && s.FrameGeneration };
        fgCheck.IsEnabled = !isLiteProfile;
        fgCheck.Opacity = isLiteProfile ? 0.5 : 1.0;
        fgCheck.IsCheckedChanged += (_, v) =>
        {
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.FrameGeneration = false;
                return;
            }
            s.FrameGeneration = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            StormGrafxUiState.Instance.SaveSettings();
            Dispatcher.UIThread.Post(RefreshView);
        };
        _bodyPanel.Children.Add(fgCheck);

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("Depth3dSection"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            Margin = new Thickness(0, 6, 0, 2)
        });

        _bodyPanel.Children.Add(CreateCombo(
            GrafxLoc.T("Depth3dModeLabel"),
            [GrafxLoc.T("Depth3dMode0"), GrafxLoc.T("Depth3dMode1"), GrafxLoc.T("Depth3dMode2"), GrafxLoc.T("Depth3dMode3")],
            Math.Clamp(s.Depth3dMode, 0, 3),
            idx =>
            {
                s.Depth3dMode = Math.Clamp(idx, 0, 3);
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(RefreshView);
            }));

        var pauseDepthValues = new[] { 25, 50, 75, 100 };
        int pauseDepthIdx = Math.Max(0, Array.IndexOf(pauseDepthValues, s.Depth3dStrength));
        var pauseDepthStrengthRow = CreateCombo(
            GrafxLoc.T("Depth3dStrengthLabel"),
            ["25%", "50%", "75%", "100%"],
            pauseDepthIdx,
            idx =>
            {
                s.Depth3dStrength = pauseDepthValues[Math.Clamp(idx, 0, 3)];
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
            });
        pauseDepthStrengthRow.IsEnabled = s.Depth3dMode != 0;
        pauseDepthStrengthRow.Opacity = s.Depth3dMode != 0 ? 1.0 : 0.48;
        _bodyPanel.Children.Add(pauseDepthStrengthRow);

        _bodyPanel.Children.Add(CreateSlider(GrafxLoc.T("SetTeGhostingLabel"), 0, 100, s.LcdGhosting, "%", v =>
        {
            s.LcdGhosting = (int)v;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        _bodyPanel.Children.Add(CreateSlider(
            GrafxLoc.T("SetRewindSpeedLabel"),
            0.5,
            4.0,
            s.RewindSpeedMultiplier,
            "x",
            v =>
            {
                s.RewindSpeedMultiplier = (float)Math.Clamp(Math.Round(v * 2.0) / 2.0, 0.5, 4.0);
                StormGrafxUiState.Instance.SaveSettings();
            }));

        _bodyPanel.Children.Add(CreateSlider(GrafxLoc.T("SetFastForwardLabel"), 1, 8, s.FastForwardMultiplier, "x", v =>
        {
            s.FastForwardMultiplier = (float)v;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        _bodyPanel.Children.Add(RetroArchShaderEditorPanel.Build(activePlat, this, compactMode: true, RefreshView));
    }

    private static string FormatActiveFsrSummary(GrafxAppSettings s)
    {
        string baseText = s.VideoFilter == StormVideoFilter.Fsr3
            ? GrafxLoc.T("FsrInterlockActiveFsr3")
            : GrafxLoc.T("FsrInterlockActiveFsr1");
        string qualityLabel = GrafxLoc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 5)}");
        string summary = $"{baseText} | {qualityLabel} | {s.FsrSharpness}%";
        return s.FrameGeneration ? $"{summary} + {GrafxLoc.T("FsrInterlockFrameGenActive")}" : summary;
    }

    private Border BuildVideoInterlockNote(GrafxAppSettings s, SystemOverlayProfile activeProf, bool isLiteProfile, string activeShaderPath, bool canTuneFsr, out TextBlock? summaryText)
    {
        summaryText = null;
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
            bgColor = Color.FromArgb(40, 245, 158, 11);
            textBrush = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));
            message = GrafxLoc.T("FsrInterlockLiteBanner");
            actionLabel = GrafxLoc.T("FsrInterlockSwitchBalancedBtn");
            actionCallback = () =>
            {
                s.OptimizationProfile = StormOptimizationProfile.Balanced;
                s.RewindEnabled = true;
                _fsr3BlockedNotice = false;
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(RefreshView);
            };
        }
        else if (hasCustomShader)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(40, 245, 158, 11);
            textBrush = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));
            message = GrafxLoc.Format("FsrInterlockShaderBanner", Path.GetFileName(activeShaderPath));
            actionLabel = GrafxLoc.T("FsrInterlockResetShaderBtn");
            actionCallback = () =>
            {
                activeProf.RetroArchShaderPath = string.Empty;
                s.CustomShaderPasses.Clear();
                RetroArchSkslEngine.Instance.InvalidateCache();
                StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
                StormGrafxUiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(RefreshView);
            };
        }
        else if (canTuneFsr)
        {
            borderColor = Color.Parse("#10B981");
            bgColor = Color.FromArgb(32, 16, 185, 129);
            textBrush = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#34D399") : Color.Parse("#047857"));
            message = FormatActiveFsrSummary(s);
        }
        else
        {
            borderColor = Color.Parse("#38BDF8");
            bgColor = Color.FromArgb(24, 56, 189, 248);
            textBrush = StormThemeBrushes.SecondaryText;
            message = GrafxLoc.T("FsrInterlockSelectFsrHint");
        }

        var rowPanel = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
        summaryText = new TextBlock
        {
            Text = message,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = textBrush,
            TextWrapping = TextWrapping.Wrap,
            VerticalAlignment = VerticalAlignment.Center
        };
        rowPanel.Children.Add(summaryText);

        if (actionLabel != null && actionCallback != null)
        {
            var actBtn = CreateMiniBtn(actionLabel, borderColor, actionCallback);
            rowPanel.Children.Add(actBtn);
            Grid.SetColumn(actBtn, 1);
        }

        return new Border
        {
            Padding = new Thickness(10, 7),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(bgColor),
            BorderBrush = new SolidColorBrush(borderColor),
            BorderThickness = new Thickness(1),
            Child = rowPanel
        };
    }

    private void BuildAudioMixerTab()
    {
        var s = StormGrafxUiState.Instance.Settings;
        _bodyPanel.Children.Add(CreateSlider(GrafxLoc.T("AudMasterVolLabel"), 0.0, 2.0, s.MasterVolume, "x", v =>
        {
            s.MasterVolume = (float)v;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        var muteChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("AudMuteLabel"), IsChecked = s.AudioMuted };
        muteChk.IsCheckedChanged += (_, v) =>
        {
            s.AudioMuted = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(muteChk);

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("AudHpLabel"),
        [
            GrafxLoc.T("AudHpOff"),
            GrafxLoc.T("AudHpAcc"),
            GrafxLoc.T("AudHpDc")
        ], (int)s.AudioHighpassMode, idx =>
        {
            s.AudioHighpassMode = (StormAudioHighpassMode)idx;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("AudInterpLabel"),
        [
            GrafxLoc.T("AudInterpNear"),
            GrafxLoc.T("AudInterpLin"),
            GrafxLoc.T("AudInterpHerm")
        ], (int)s.AudioInterpMode, idx =>
        {
            s.AudioInterpMode = (StormAudioInterpMode)idx;
            StormGrafxUiState.Instance.SaveSettings();
        }));

        var drcChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("AudDrcLabel"), IsChecked = s.DynamicRateControl };
        drcChk.IsCheckedChanged += (_, v) =>
        {
            s.DynamicRateControl = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(drcChk);

        var uiAudioChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("AudUiSoundsLabel"), IsChecked = s.UiTactileAudioEnabled };
        uiAudioChk.IsCheckedChanged += (_, v) =>
        {
            s.UiTactileAudioEnabled = v;
            AuroraTactileFeedbackService.Instance.Enabled = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(uiAudioChk);
    }

    private void BuildMediaSwapTab()
    {
        var s = StormGrafxUiState.Instance.Settings;
        var emu = StormGrafxUiState.Instance.Emulator;

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("MediaSwapTitle"),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        for (int slot = 0; slot < 2; slot++)
        {
            int capturedSlot = slot;
            var row = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
            var swapPill = CreateActionPill($"{GrafxLoc.T("MediaSwapTitle")} #{slot + 1}...", Color.Parse("#0EA5E9"), async () => await PickAndSwapMediaSlotAsync(capturedSlot));
            swapPill.Margin = new Thickness(0, 0, 8, 6);
            var ejectPill = CreateActionPill(GrafxLoc.Format("PauseEjectSlotFmt", slot + 1), Color.Parse("#EF4444"), () => emu.SwapMedia(capturedSlot, null));
            ejectPill.Margin = new Thickness(0, 0, 8, 6);
            row.Children.Add(swapPill);
            row.Children.Add(ejectPill);
            _bodyPanel.Children.Add(row);
        }

        var bios = BiosInspection.InspectSystem(GetActivePlatform(), s.BiosDirectoryPath);
        _bodyPanel.Children.Add(new Border
        {
            Padding = new Thickness(12, 9),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = bios.LaunchBlocked ? new SolidColorBrush(Color.Parse("#EF4444")) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = new TextBlock
            {
                Text = $"{GrafxLoc.T("BiosTitle")}: {bios.Summary}",
                FontSize = 11.5,
                Foreground = bios.LaunchBlocked ? new SolidColorBrush(Color.Parse("#EF4444")) : StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            }
        });
    }

    private void BuildNecHardwareAndInputTab()
    {
        var s = StormGrafxUiState.Instance.Settings;
        var emu = StormGrafxUiState.Instance.Emulator;

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("SetSecXinput"),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var sixBtnChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetHwSixButtonPad"), IsChecked = s.SixButtonPad };
        sixBtnChk.IsCheckedChanged += (_, v) =>
        {
            s.SixButtonPad = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(sixBtnChk);

        var arcadeChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetArcadeCardCheck"), IsChecked = s.ArcadeCardEnabled };
        arcadeChk.IsCheckedChanged += (_, v) =>
        {
            s.ArcadeCardEnabled = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(arcadeChk);

        _bodyPanel.Children.Add(CreateCombo(
            GrafxLoc.T("PauseRightStickModeLabel"),
            [
                GrafxLoc.T("PauseRightStickAuto"),
                GrafxLoc.T("PauseRightStickMouse"),
                GrafxLoc.T("PauseRightStickFaceButtons"),
                GrafxLoc.T("PauseRightStickDpad"),
                GrafxLoc.T("PauseRightStickHotkeys"),
                GrafxLoc.T("PauseRightStickOff")
            ],
            Math.Clamp((int)s.RightStickMode, 0, 5),
            idx =>
            {
                s.RightStickMode = (RightStickMode)Math.Clamp(idx, 0, 5);
                StormGrafxUiState.Instance.SaveSettings();
            }));

        var quickBarChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("PauseShowQuickActionsBar"), IsChecked = s.ShowQuickActionsBar };
        quickBarChk.IsCheckedChanged += (_, v) =>
        {
            s.ShowQuickActionsBar = v;
            StormGrafxUiState.Instance.NotifySkinOrOverlayChanged();
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(quickBarChk);

        var mouseChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("NecMouseCaptureLabel"), IsChecked = s.MouseCaptureEnabled };
        mouseChk.IsCheckedChanged += (_, v) =>
        {
            s.MouseCaptureEnabled = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(mouseChk);

        var kbChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("SetRtcSync"), IsChecked = s.NecKeyboardPassThrough };
        kbChk.IsCheckedChanged += (_, v) =>
        {
            s.NecKeyboardPassThrough = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(kbChk);

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("NecKeyboardTitle"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.SecondaryText,
            Margin = new Thickness(0, 6, 0, 2)
        });

        var keysWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        (string Label, StormNecKey Key)[] quickKeys =
        [
            ("ESC", StormNecKey.Esc),
            ("RETURN", StormNecKey.Return),
            ("STOP", StormNecKey.Stop),
            ("GRAPH", StormNecKey.Graph),
            ("KANA", StormNecKey.Kana),
            ("HELP", StormNecKey.Help),
            ("F1", StormNecKey.F1),
            ("F2", StormNecKey.F2),
            ("F3", StormNecKey.F3),
            ("F4", StormNecKey.F4),
            ("F5", StormNecKey.F5),
        ];
        foreach (var (lbl, nk) in quickKeys)
        {
            var btn = CreateMiniBtn(lbl, Color.Parse("#10B981"), () =>
            {
                emu.SendNecKey(nk, true);
                DispatcherTimer.RunOnce(() => emu.SendNecKey(nk, false), TimeSpan.FromMilliseconds(90));
            });
            btn.Margin = new Thickness(0, 0, 6, 6);
            keysWrap.Children.Add(btn);
        }
        _bodyPanel.Children.Add(keysWrap);
    }

    private async Task PickAndSwapMediaSlotAsync(int slot)
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
        {
            Title = $"{GrafxLoc.T("MediaSwapTitle")} #{slot + 1}",
            AllowMultiple = false
        });
        string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(path))
        {
            StormGrafxUiState.Instance.Emulator.SwapMedia(slot, path);
        }
    }

    private void BuildCompilerAndCoreTab()
    {
        var s = StormGrafxUiState.Instance.Settings;
        var emu = StormGrafxUiState.Instance.Emulator;
        var stats = emu.GetCompilerStats();

        var statsCard = new Border
        {
            Padding = new Thickness(12, 9),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.Accent,
            BorderThickness = new Thickness(1),
            Child = new StackPanel
            {
                Spacing = 4,
                Children =
                {
                    new TextBlock { Text = GrafxLoc.T("CompilerTitle"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent },
                    new TextBlock
                    {
                        Text = GrafxLoc.Format("CompilerStatsFmt", stats.compiled_blocks, stats.fast_dispatch_hit_rate, stats.native_jit_active != 0 ? "ON" : "OFF"),
                        FontSize = 11.5,
                        FontWeight = FontWeight.SemiBold,
                        Foreground = StormThemeBrushes.PrimaryText,
                        TextWrapping = TextWrapping.Wrap
                    },
                    new TextBlock
                    {
                        Text = $"Backend: {stats.GetBackendName()} | Hits: {stats.cache_hits} | Misses: {stats.cache_misses} | IdleSkip: {stats.idle_skips}",
                        FontSize = 10.5,
                        Foreground = StormThemeBrushes.SecondaryText,
                        TextWrapping = TextWrapping.Wrap
                    }
                }
            }
        };
        _bodyPanel.Children.Add(statsCard);

        var compChk = new AuroraNeonCheckBox { Label = GrafxLoc.T("CompilerEnableLabel"), IsChecked = s.EnableStormCompiler };
        compChk.IsCheckedChanged += (_, v) =>
        {
            s.EnableStormCompiler = v;
            StormGrafxUiState.Instance.SaveSettings();
        };
        _bodyPanel.Children.Add(compChk);

        int[] modeOrder = [4, 0, 1, 2, 3];
        int currentMode = Math.Clamp(s.StormCompilerMode, 0, 4);
        int selectedModeIdx = Math.Max(0, Array.IndexOf(modeOrder, currentMode));
        var compilerModeDesc = new TextBlock
        {
            Text = GrafxLoc.T($"CompilerMode{currentMode}Desc"),
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(4, 0, 0, 4)
        };
        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("CompilerModeLabel"),
        [
            GrafxLoc.T("CompilerMode4"),
            GrafxLoc.T("CompilerMode0"),
            GrafxLoc.T("CompilerMode1"),
            GrafxLoc.T("CompilerMode2"),
            GrafxLoc.T("CompilerMode3")
        ], selectedModeIdx, idx =>
        {
            int chosenMode = modeOrder[Math.Clamp(idx, 0, modeOrder.Length - 1)];
            s.StormCompilerMode = chosenMode;
            s.StormCompilerProfile = chosenMode switch
            {
                0 => "compatibility",
                1 => "balanced",
                2 => "performance",
                3 => "ultra",
                _ => "auto",
            };
            compilerModeDesc.Text = GrafxLoc.T($"CompilerMode{chosenMode}Desc");
            StormGrafxUiState.Instance.SaveSettings();
        }));
        _bodyPanel.Children.Add(compilerModeDesc);

        _bodyPanel.Children.Add(CreateSlider(GrafxLoc.T("SetCompilerCacheLabel"), 32, 512, s.StormCompilerCacheMb, GrafxLoc.T("UnitMb"), v =>
        {
            s.StormCompilerCacheMb = Math.Clamp((int)Math.Round(v / 32.0) * 32, 32, 512);
            StormGrafxUiState.Instance.SaveSettings();
        }, v => Math.Clamp(Math.Round(v / 32.0) * 32.0, 32, 512)));

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GrafxLoc.T("StatusCoresReady"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 4, 0, 4)
        });

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("SetPc88ModelLabel"),
            ["V2 (8 MHz)", "V1H", "V1S", "N-BASIC"],
            Math.Clamp(s.Pc88Model, 0, 3),
            idx =>
            {
                s.Pc88Model = idx;
                StormGrafxUiState.Instance.SaveSettings();
            }));

        int[] clocks = [0, 12, 25, 40, 66, 100];
        int clkIdx = Math.Max(0, Array.IndexOf(clocks, s.Pc98CpuClockMhz));
        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("SetPc98ClockLabel"),
            ["Auto", "12 MHz", "25 MHz", "40 MHz", "66 MHz", "100 MHz"],
            clkIdx,
            idx =>
            {
                s.Pc98CpuClockMhz = clocks[Math.Clamp(idx, 0, clocks.Length - 1)];
                StormGrafxUiState.Instance.SaveSettings();
            }));

        var bios = BiosInspection.InspectSystem(GetActivePlatform(), s.BiosDirectoryPath);
        _bodyPanel.Children.Add(new TextBlock
        {
            Text = $"{GrafxLoc.T("BiosTitle")}: {bios.Summary}",
            FontSize = 11,
            Foreground = bios.LaunchBlocked ? new SolidColorBrush(Color.Parse("#EF4444")) : StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
    }

    private void BuildRamFinderTab()
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        if (emu.IsHardcoreMode)
        {
            _bodyPanel.Children.Add(new Border
            {
                Padding = new Thickness(12, 10),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(40, 250, 204, 21)),
                BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = GrafxLoc.T("CoreRamHardcoreBlocked"),
                    FontSize = 12,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            });
            return;
        }

        StormMemoryRegion[] regions =
        [
            StormMemoryRegion.Wram,
            StormMemoryRegion.CartRam,
            StormMemoryRegion.Vram,
            StormMemoryRegion.Io,
            StormMemoryRegion.SystemBus
        ];
        string[] regionNames = ["Work RAM (WRAM)", "BRAM / Save RAM", "Video RAM (VRAM)", "I/O Ports", "System Bus"];
        int regIdx = Array.IndexOf(regions, _ramRegion);
        if (regIdx < 0) { regIdx = 0; _ramRegion = regions[0]; }

        _bodyPanel.Children.Add(new TextBlock { Text = _ramStatusProvider(), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.Accent });

        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("RamRegionLabel"), regionNames, regIdx, idx => _ramRegion = regions[idx]));
        int szIdx = _ramValSize == 4 ? 2 : (_ramValSize == 2 ? 1 : 0);
        _bodyPanel.Children.Add(CreateCombo(GrafxLoc.T("RamSizeLabel"), [GrafxLoc.T("Ram8Bit"), GrafxLoc.T("Ram16Bit"), GrafxLoc.T("Ram32Bit")], szIdx, idx => _ramValSize = idx == 2 ? 4 : (idx == 1 ? 2 : 1)));

        var inputs = new Grid { ColumnDefinitions = new ColumnDefinitions("*,*"), ColumnSpacing = 10 };
        var searchBox = new TextBox { Text = _ramSearchInput, PlaceholderText = GrafxLoc.T("RamSearchValueHint"), Height = 30 };
        searchBox.TextChanged += (_, _) => _ramSearchInput = searchBox.Text ?? "0";
        var writeBox = new TextBox { Text = _ramWriteInput, PlaceholderText = GrafxLoc.T("RamWriteValueHint"), Height = 30 };
        writeBox.TextChanged += (_, _) => _ramWriteInput = writeBox.Text ?? "99";
        inputs.Children.Add(searchBox);
        inputs.Children.Add(writeBox);
        Grid.SetColumn(writeBox, 1);
        _bodyPanel.Children.Add(inputs);

        var row1 = new WrapPanel { Orientation = Orientation.Horizontal };
        void AddSearchPill(string text, Color col, Action act)
        {
            var p = CreateActionPill(text, col, act);
            p.Margin = new Thickness(0, 0, 6, 6);
            row1.Children.Add(p);
        }
        AddSearchPill(GrafxLoc.T("RamBtnNewSearch"), Color.Parse("#10B981"), () =>
        {
            int n = emu.MemSearchReset(_ramRegion, _ramValSize);
            _ramHits = n <= 64 ? emu.MemSearchGetResults(48) : [];
            _ramStatusProvider = () => GrafxLoc.Format("RamSnapshotFmt", n);
            RefreshView();
        });
        AddSearchPill(GrafxLoc.T("RamEq"), Color.Parse("#38BDF8"), () => RunRamFilter(StormSearchCmp.Eq));
        AddSearchPill(GrafxLoc.T("RamGt"), Color.Parse("#38BDF8"), () => RunRamFilter(StormSearchCmp.Gt));
        AddSearchPill(GrafxLoc.T("RamLt"), Color.Parse("#38BDF8"), () => RunRamFilter(StormSearchCmp.Lt));
        AddSearchPill(GrafxLoc.T("RamInc"), Color.Parse("#A855F7"), () => RunRamFilter(StormSearchCmp.Increased));
        AddSearchPill(GrafxLoc.T("RamDec"), Color.Parse("#F59E0B"), () => RunRamFilter(StormSearchCmp.Decreased));
        _bodyPanel.Children.Add(row1);

        foreach (var hit in _ramHits.Take(24))
        {
            string hexAddr = $"0x{hit.Offset:X6}";
            var rCard = new Border
            {
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            g.Children.Add(new TextBlock
            {
                Text = GrafxLoc.Format("RamHitRowFmt", hexAddr, hit.Value, hit.Value),
                FontSize = 11.5,
                FontFamily = new FontFamily("Consolas, monospace"),
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            });
            var wBtn = CreateMiniBtn(GrafxLoc.T("RamBtnWrite"), Color.Parse("#10B981"), () =>
            {
                uint wv = uint.TryParse(_ramWriteInput.Trim(), out uint parsed) ? parsed : 0;
                if (emu.WriteMemoryValue(_ramRegion, hit.Offset, wv, _ramValSize))
                {
                    _ramStatusProvider = () => GrafxLoc.Format("RamWroteFmt", wv, hexAddr);
                    _ramHits = emu.MemSearchGetResults(48);
                    RefreshView();
                }
            });
            g.Children.Add(wBtn);
            Grid.SetColumn(wBtn, 1);
            rCard.Child = g;
            _bodyPanel.Children.Add(rCard);
        }
    }

    private void RunRamFilter(StormSearchCmp op)
    {
        uint val = uint.TryParse(_ramSearchInput.Trim(), out uint parsed) ? parsed : 0;
        int n = StormGrafxUiState.Instance.Emulator.MemSearchFilter(op, val);
        _ramHits = StormGrafxUiState.Instance.Emulator.MemSearchGetResults(48);
        _ramStatusProvider = () => GrafxLoc.Format("RamMatchesFmt", n);
        RefreshView();
    }

    private void BuildRetroAchievementsTab()
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        var ra = StormGrafxUiState.Instance.RetroAchievements;
        bool hc = emu.IsHardcoreMode;

        Color modeColor = hc ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        var modeBanner = new Border
        {
            Padding = new Thickness(12, 9),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(35, modeColor.R, modeColor.G, modeColor.B)),
            BorderBrush = new SolidColorBrush(modeColor),
            BorderThickness = new Thickness(1)
        };
        var modeGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
        var modeCol = new StackPanel { Spacing = 2 };
        modeCol.Children.Add(new TextBlock
        {
            Text = hc ? GrafxLoc.T("RaBannerHardcore") : GrafxLoc.T("RaBannerCasual"),
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = new SolidColorBrush(modeColor)
        });
        modeCol.Children.Add(new TextBlock
        {
            Text = hc ? GrafxLoc.T("RaUiModeHardcoreLong") : GrafxLoc.T("RaUiModeCasualLong"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        modeGrid.Children.Add(modeCol);

        var toggleBtn = CreateActionPill(
            hc ? GrafxLoc.T("RaBadgeCasual") : GrafxLoc.T("RaBadgeHardcore"),
            hc ? Color.Parse("#38BDF8") : Color.Parse("#FACC15"),
            () =>
            {
                if (hc)
                {
                    StormGrafxUiState.Instance.SetHardcoreModeFromUi(false);
                    _pendingHardcoreConfirm = false;
                    RefreshOnOpen();
                }
                else
                {
                    _pendingHardcoreConfirm = true;
                    RefreshView();
                }
            });
        modeGrid.Children.Add(toggleBtn);
        Grid.SetColumn(toggleBtn, 1);
        modeBanner.Child = modeGrid;
        _bodyPanel.Children.Add(modeBanner);

        if (_pendingHardcoreConfirm && !hc)
        {
            var confirmCard = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(45, 245, 158, 11)),
                BorderBrush = new SolidColorBrush(Color.Parse("#F59E0B")),
                BorderThickness = new Thickness(1)
            };
            var cStack = new StackPanel { Spacing = 8 };
            cStack.Children.Add(new TextBlock
            {
                Text = GrafxLoc.T("SetRaConfirmTitleMsg"),
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var cBtns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
            cBtns.Children.Add(CreateActionPill(GrafxLoc.T("SetBtnConfirmRestart"), Color.Parse("#FACC15"), () =>
            {
                _pendingHardcoreConfirm = false;
                StormGrafxUiState.Instance.SetHardcoreModeFromUi(true);
                RefreshOnOpen();
            }));
            cBtns.Children.Add(CreateActionPill(GrafxLoc.T("ActionCancel"), Color.Parse("#64748B"), () =>
            {
                _pendingHardcoreConfirm = false;
                RefreshView();
            }));
            cStack.Children.Add(cBtns);
            confirmCard.Child = cStack;
            _bodyPanel.Children.Add(confirmCard);
        }

        if (!string.IsNullOrWhiteSpace(emu.CurrentRichPresence))
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = $"Rich Presence: {emu.CurrentRichPresence}",
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.AccentSecondary,
                TextWrapping = TextWrapping.Wrap
            });
        }

        var session = ra.ActiveSession;
        if (session == null)
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = ra.IsLoggedIn ? GrafxLoc.T("RaUiSelectAnyHint") : GrafxLoc.T("RaUiSignInFirst"),
                FontSize = 12,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            return;
        }

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = $"{session.GameTitle}  |  {session.UnlockedCount}/{session.TotalCount} ({session.CompletionPercent}%)  |  {session.EarnedPoints}/{session.TotalPoints} {GrafxLoc.T("UnitPts")}",
            FontSize = 12.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });

        var measured = emu.GetMeasuredProgressSnapshot();
        var primed = emu.GetPrimedAchievementsSnapshot();

        foreach (var ach in session.Achievements)
        {
            bool earned = ach.Unlocked || ach.UnlockedHardcore;
            bool isPrimed = primed.Contains((uint)ach.Id);
            bool hasMeasured = measured.TryGetValue((uint)ach.Id, out var mInfo);

            Color accent = ach.UnlockedHardcore
                ? Color.Parse("#FACC15")
                : (ach.Unlocked ? Color.Parse("#10B981") : (isPrimed ? Color.Parse("#F59E0B") : Color.Parse("#38BDF8")));

            var card = new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = new SolidColorBrush(Color.FromArgb(earned || isPrimed ? (byte)185 : (byte)65, accent.R, accent.G, accent.B)),
                BorderThickness = new Thickness(1)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
            var col = new StackPanel { Spacing = 2 };
            string extraTag = isPrimed ? GrafxLoc.T("RaUiChallengeTag") : (hasMeasured ? $" [{(!string.IsNullOrWhiteSpace(mInfo.Formatted) ? mInfo.Formatted : $"{mInfo.Value}/{mInfo.Target}")}]" : string.Empty);
            col.Children.Add(new TextBlock
            {
                Text = ach.Title + extraTag,
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            col.Children.Add(new TextBlock
            {
                Text = ach.Description,
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            g.Children.Add(col);

            var right = new StackPanel { Spacing = 2, VerticalAlignment = VerticalAlignment.Center };
            right.Children.Add(new TextBlock
            {
                Text = $"{ach.Points} {GrafxLoc.T("UnitPts")}",
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(Color.Parse("#FACC15")),
                HorizontalAlignment = HorizontalAlignment.Right
            });
            right.Children.Add(new TextBlock
            {
                Text = ach.UnlockedHardcore ? GrafxLoc.T("RaBadgeHardcore") : (ach.Unlocked ? GrafxLoc.T("RaBadgeCasual") : GrafxLoc.T("RaBadgeLocked")),
                FontSize = 9.5,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(accent),
                HorizontalAlignment = HorizontalAlignment.Right
            });
            g.Children.Add(right);
            Grid.SetColumn(right, 1);

            card.Child = g;
            _bodyPanel.Children.Add(card);
        }
    }

    private static Button CreateMiniSlotButton(string text, Color accent, Action onClick)
    {
        var btn = new Button
        {
            Height = 24,
            Padding = new Thickness(4, 1),
            Background = new SolidColorBrush(Color.FromArgb(45, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(120, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(5),
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalAlignment = HorizontalAlignment.Stretch,
            HorizontalContentAlignment = HorizontalAlignment.Center,
            VerticalContentAlignment = VerticalAlignment.Center,
            Content = new TextBlock
            {
                Text = text,
                FontSize = 9.5,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText
            }
        };
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        StormTooltipHelper.Apply(btn, text);
        return btn;
    }

    private static Border CreateActionTile(AuroraIconKind icon, string title, string sub, Action onClick)
    {
        var border = new Border
        {
            Margin = new Thickness(4),
            Padding = new Thickness(8, 6),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };

        var row = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*") };
        row.Children.Add(new AuroraVectorIcon
        {
            Kind = icon,
            Size = 18,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 0, 8, 0)
        });

        var textStack = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
        textStack.Children.Add(new TextBlock
        {
            Text = title,
            FontSize = 11,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        textStack.Children.Add(new TextBlock
        {
            Text = sub,
            FontSize = 9.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        row.Children.Add(textStack);
        Grid.SetColumn(textStack, 1);

        border.Child = row;
        StormTooltipHelper.Apply(border, string.IsNullOrWhiteSpace(sub) ? title : $"{title} - {sub}");
        border.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return border;
    }

    private static Border CreateMiniBtn(string text, Color accent, Action onClick)
    {
        var b = new Border
        {
            Height = 26,
            Padding = new Thickness(8, 2),
            CornerRadius = new CornerRadius(6),
            Background = new SolidColorBrush(Color.FromArgb(StormThemeBrushes.IsDark ? (byte)45 : (byte)32, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock { Text = text, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center }
        };
        StormTooltipHelper.Apply(b, text);
        b.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return b;
    }

    private static Border CreateActionPill(string text, Color accent, Action onClick)
    {
        var b = new Border
        {
            Height = 32,
            Padding = new Thickness(12, 4),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(StormThemeBrushes.IsDark ? (byte)45 : (byte)32, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock { Text = text, FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center }
        };
        StormTooltipHelper.Apply(b, text);
        b.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return b;
    }

    private static Grid CreateCombo(string label, string[] options, int selectedIdx, Action<int> onChanged, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,230"), ColumnSpacing = 10, Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap, VerticalAlignment = VerticalAlignment.Center });
        var combo = new ComboBox { ItemsSource = options, SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, options.Length - 1)), HorizontalAlignment = HorizontalAlignment.Stretch };
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0) onChanged(combo.SelectedIndex);
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        string tipText = tooltip ?? label.TrimEnd(':');
        StormTooltipHelper.Apply(g, tipText);
        StormTooltipHelper.Apply(combo, tipText);
        return g;
    }

    private static Grid CreateSlider(string label, double min, double max, double val, string unit, Action<double> onChanged, Func<double, double>? quantize = null, string? tooltip = null)
    {
        double init = quantize != null ? quantize(val) : val;
        var g = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto"), RowSpacing = 3, Margin = new Thickness(0, 2) };
        var lbl = new TextBlock { Text = $"{label} {init:0.##} {unit}", FontSize = 11, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap };
        g.Children.Add(lbl);
        var sld = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(init, min, max), Height = 22 };
        string tipText = tooltip ?? $"{label.TrimEnd(':')} ({min:0.##}..{max:0.##} {unit})".Trim();
        StormTooltipHelper.Apply(g, tipText);
        StormTooltipHelper.Apply(sld, tipText);
        sld.ValueChanged += (_, v) =>
        {
            double qv = quantize != null ? quantize(v) : v;
            lbl.Text = $"{label} {qv:0.##} {unit}";
            onChanged(qv);
        };
        g.Children.Add(sld);
        Grid.SetRow(sld, 1);
        return g;
    }
}
