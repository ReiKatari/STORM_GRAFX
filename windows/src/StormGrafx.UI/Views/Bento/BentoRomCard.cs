// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Bento;

/// <summary>
/// STORM SWITCH Gold Parity Bento Game Cover Card:
/// - CornerRadius=12 card / CornerRadius=8 cover artwork
/// - Top and bottom dark scrims for crisp badge contrast
/// - 4-corner non-overlapping badges (top-left platform, top-right RA + star, bottom-left update/mod/RUS, bottom-right region/hardware)
/// - 2-line bold title ONLY (ZERO platform subtitle under Grid cards)
/// </summary>
public class BentoRomCard : AuroraGlassCard
{
    private readonly GrafxRomRecord _rom;
    private readonly Border _coverFrame;
    private readonly Image _coverImage;
    private readonly Border _fallbackArt;
    private readonly TextBlock _placeholderTitle;
    private readonly TextBlock _titleText;
    private readonly Border _starButton;
    private readonly AuroraVectorIcon _starIcon;
    private readonly Border _selectionBorder;
    private readonly Border _platPill;
    private readonly Border _raPill;
    private readonly WrapPanel _bottomRightStack;
    private readonly Border _updatePill;
    private readonly TextBlock _updatePillText;

    public GrafxRomRecord Rom => _rom;

    public BentoRomCard(GrafxRomRecord rom)
    {
        _rom = rom;
        const int coverSize = 180;
        const int coverHeight = 166;

        Width = coverSize + 16;
        Height = coverHeight + 58;
        Margin = new Thickness(6);
        Padding = new Thickness(0);
        CornerRadius = new CornerRadius(12);
        SpotlightEnabled = true;
        Cursor = new Cursor(StandardCursorType.Hand);

        var rootGrid = new Grid
        {
            RowDefinitions = new RowDefinitions($"{coverHeight + 8},*")
        };

        Color platColor = StormGrafxUiState.GetPlatformBadgeColor(rom.Platform);
        _coverFrame = new Border
        {
            Width = coverSize,
            Height = coverHeight,
            CornerRadius = new CornerRadius(8),
            Margin = new Thickness(8, 8, 8, 0),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            ClipToBounds = true,
            BorderBrush = new SolidColorBrush(Color.FromArgb(125, platColor.R, platColor.G, platColor.B)),
            BorderThickness = new Thickness(1)
        };

        var artLayer = new Grid();

        var placeholder = BuildProceduralBoxPlaceholder(rom, platColor, out _placeholderTitle);
        _fallbackArt = new Border
        {
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Stretch,
            Child = placeholder
        };
        artLayer.Children.Add(_fallbackArt);

        _coverImage = new Image
        {
            Stretch = Stretch.UniformToFill,
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Stretch
        };
        LoadCoverIfPresent();
        artLayer.Children.Add(_coverImage);

        var topScrim = new Border
        {
            Height = 38,
            VerticalAlignment = VerticalAlignment.Top,
            IsHitTestVisible = false,
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(165, 6, 9, 18), 0.0),
                    new GradientStop(Color.FromArgb(0, 6, 9, 18), 1.0)
                }
            }
        };
        artLayer.Children.Add(topScrim);

        var bottomScrim = new Border
        {
            Height = 40,
            VerticalAlignment = VerticalAlignment.Bottom,
            IsHitTestVisible = false,
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(0, 6, 9, 18), 0.0),
                    new GradientStop(Color.FromArgb(175, 6, 9, 18), 1.0)
                }
            }
        };
        artLayer.Children.Add(bottomScrim);

        // Corner 1 (Top-Left): Platform pill
        _platPill = CreateTagBadge(rom.PlatformFullName, platColor, isSolid: true);
        _platPill.HorizontalAlignment = HorizontalAlignment.Left;
        _platPill.VerticalAlignment = VerticalAlignment.Top;
        _platPill.Margin = new Thickness(6, 6, 46, 0);
        _platPill.IsVisible = false;
        artLayer.Children.Add(_platPill);

        // Corner 2 (Top-Right): RA badge + Favorite star
        var topRightStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 4,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(0, 6, 6, 0)
        };

        _raPill = CreateTagBadge("RA", Color.Parse("#F59E0B"), isSolid: true);
        _raPill.VerticalAlignment = VerticalAlignment.Center;
        _raPill.Margin = new Thickness(0);
        topRightStack.Children.Add(_raPill);

        _starIcon = new AuroraVectorIcon
        {
            Kind = AuroraIconKind.StarFavorite,
            Size = 13,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        _starButton = new Border
        {
            Width = 24,
            Height = 24,
            CornerRadius = new CornerRadius(12),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _starIcon
        };
        _starButton.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            StormGrafxUiState.Instance.ToggleFavorite(_rom);
            UpdateFavoriteVisual();
        };
        topRightStack.Children.Add(_starButton);
        artLayer.Children.Add(topRightStack);

        // Corner 3 (Bottom-Left): Update badge + MOD/RUS badge
        var bottomLeftStack = new StackPanel
        {
            Orientation = Orientation.Vertical,
            Spacing = 3,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Bottom,
            Margin = new Thickness(6, 0, 0, 6)
        };
        _updatePillText = new TextBlock
        {
            Text = GrafxLoc.T("BadgeUpdatePrefix"),
            FontSize = 8.5,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White
        };
        _updatePill = new Border
        {
            IsVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(235, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(5),
            Padding = new Thickness(5, 1),
            HorizontalAlignment = HorizontalAlignment.Left,
            Child = _updatePillText
        };
        bottomLeftStack.Children.Add(_updatePill);

        if (rom.IsCloudSgw)
        {
            bottomLeftStack.Children.Add(CreateTagBadge("SGW", Color.Parse("#10B981"), isSolid: true));
        }
        string? modTag = RomModTagExtractor.PrimaryModTag(rom);
        bool isRus = !string.IsNullOrEmpty(modTag)
            ? RomModTagExtractor.IsRussianModTag(modTag)
            : SgwCatalogService.HasRussianTranslationMarker(rom) ||
              (rom.IsCloudSgw && rom.SgwHasTranslation) ||
              StormGrafxUiState.Instance.CatalogService.IsInstalledAsTranslated(rom.FilePath, rom.Md5);
        if (!string.IsNullOrEmpty(modTag) || isRus)
        {
            string badgeText = !string.IsNullOrEmpty(modTag) ? modTag : "RUS";
            var modBadge = new Border
            {
                Background = new SolidColorBrush(isRus ? Color.FromArgb(230, 4, 120, 87) : Color.FromArgb(230, 180, 83, 9)),
                BorderBrush = new SolidColorBrush(isRus ? Color.Parse("#34D399") : Color.Parse("#FBBF24")),
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(5),
                Padding = new Thickness(5, 1),
                HorizontalAlignment = HorizontalAlignment.Left,
                Child = new TextBlock
                {
                    Text = badgeText,
                    FontSize = 8.5,
                    FontWeight = FontWeight.Bold,
                    Foreground = Brushes.White
                }
            };
            bottomLeftStack.Children.Add(modBadge);
        }
        artLayer.Children.Add(bottomLeftStack);

        // Corner 4 (Bottom-Right): Region badge
        _bottomRightStack = new WrapPanel
        {
            Orientation = Orientation.Horizontal,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Bottom,
            Margin = new Thickness(0, 0, 6, 6)
        };
        artLayer.Children.Add(_bottomRightStack);

        _coverFrame.Child = artLayer;
        rootGrid.Children.Add(_coverFrame);

        // 2-Line Bold Title ONLY (ZERO platform subtitle under Grid cards!)
        _titleText = new TextBlock
        {
            Text = rom.GetDisplayTitle(),
            FontSize = 12.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxLines = 2,
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Left,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(10, 4, 10, 6)
        };
        rootGrid.Children.Add(_titleText);
        Grid.SetRow(_titleText, 1);

        _selectionBorder = new Border
        {
            CornerRadius = CornerRadius,
            BorderThickness = new Thickness(2),
            BorderBrush = Brushes.Transparent,
            IsHitTestVisible = false
        };
        rootGrid.Children.Add(_selectionBorder);
        Grid.SetRowSpan(_selectionBorder, 2);

        Content = rootGrid;

        ContextMenu = BuildRomContextMenu(_rom);
        PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormGrafxUiState.Instance.SelectRom(_rom);
        };
        DoubleTapped += (_, _) => StormGrafxUiState.Instance.StartEmulation(_rom);

        void OnCoverArtUpdated(GrafxRomRecord updated)
        {
            if (string.Equals(updated.FilePath, _rom.FilePath, StringComparison.OrdinalIgnoreCase))
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(LoadCoverIfPresent);
            }
        }
        void OnSettingsSaved() => Avalonia.Threading.Dispatcher.UIThread.Post(RefreshBadgesAndCover);
        void OnUpdatesChanged() => Avalonia.Threading.Dispatcher.UIThread.Post(RefreshUpdateBadge);
        void OnLanguageChanged(string _) => Avalonia.Threading.Dispatcher.UIThread.Post(() =>
        {
            RefreshBadgesAndCover();
            RefreshUpdateBadge();
        });

        AttachedToVisualTree += (_, _) =>
        {
            StormGrafxUiState.Instance.Library.CoverArtUpdated -= OnCoverArtUpdated;
            StormGrafxUiState.Instance.Library.CoverArtUpdated += OnCoverArtUpdated;
            StormGrafxUiState.Instance.SettingsSaved -= OnSettingsSaved;
            StormGrafxUiState.Instance.SettingsSaved += OnSettingsSaved;
            StormGrafxUiState.Instance.RomUpdatesChanged -= OnUpdatesChanged;
            StormGrafxUiState.Instance.RomUpdatesChanged += OnUpdatesChanged;
            GrafxLoc.LanguageChanged -= OnLanguageChanged;
            GrafxLoc.LanguageChanged += OnLanguageChanged;
            RefreshBadgesAndCover();
            RefreshUpdateBadge();
        };
        DetachedFromVisualTree += (_, _) =>
        {
            StormGrafxUiState.Instance.Library.CoverArtUpdated -= OnCoverArtUpdated;
            StormGrafxUiState.Instance.SettingsSaved -= OnSettingsSaved;
            StormGrafxUiState.Instance.RomUpdatesChanged -= OnUpdatesChanged;
            GrafxLoc.LanguageChanged -= OnLanguageChanged;
        };

        StormThemeBrushes.BindTheme(this, () =>
        {
            bool dark = StormThemeBrushes.IsDark;
            _coverFrame.Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(dark ? (byte)95 : (byte)55, platColor.R, platColor.G, platColor.B), 0.0),
                    new GradientStop(dark ? Color.FromArgb(180, 12, 16, 28) : Color.FromArgb(225, 241, 245, 249), 1.0)
                }
            };
            _coverFrame.BoxShadow = new BoxShadows(new BoxShadow
            {
                OffsetX = 2,
                OffsetY = 4,
                Blur = 10,
                Color = Color.FromArgb(dark ? (byte)130 : (byte)50, 0, 0, 0)
            });
            _placeholderTitle.Foreground = StormThemeBrushes.PrimaryText;
            _titleText.Foreground = StormThemeBrushes.PrimaryText;
            UpdateFavoriteVisual();
            UpdateSelectionVisual();
        });

        RefreshBadgesAndCover();
        RefreshUpdateBadge();
        UpdateFavoriteVisual();
        UpdateSelectionVisual();
    }

    private void RefreshUpdateBadge()
    {
        var upd = StormGrafxUiState.Instance.GetUpdateForRom(_rom);
        if (upd == null || upd.Kind == SgwUpdateKind.TranslationAvailable)
        {
            _updatePill.IsVisible = false;
            return;
        }
        _updatePillText.Text = $"{GrafxLoc.T("BadgeUpdatePrefix")} {upd.RemoteVersion}";
        ToolTip.SetTip(_updatePill, GrafxLoc.T("CatalogUpdateTooltip"));
        _updatePill.IsVisible = true;
    }

    private void RefreshBadgesAndCover()
    {
        var s = StormGrafxUiState.Instance.Settings;
        _platPill.IsVisible = false;
        _raPill.IsVisible = s.ShowRaBadge;
        _bottomRightStack.Children.Clear();
        if (s.ShowRegionBadge)
        {
            _bottomRightStack.Children.Add(CreateTagBadge(GrafxLoc.LocalizeRegion(_rom.Region), Color.Parse("#38BDF8"), isSolid: true));
        }
        _bottomRightStack.IsVisible = _bottomRightStack.Children.Count > 0;
        LoadCoverIfPresent();
    }

    private void LoadCoverIfPresent()
    {
        var s = StormGrafxUiState.Instance.Settings;
        if (!s.ShowLibretroCovers && !s.ShowRaCovers)
        {
            _coverImage.Source = null;
            _fallbackArt.IsVisible = true;
            return;
        }
        var bmp = BitmapHelper.LoadBitmapCached(_rom.CoverLocalPath);
        _coverImage.Source = bmp;
        _fallbackArt.IsVisible = bmp == null;
        if (bmp == null && _rom.IsCloudSgw && !string.IsNullOrWhiteSpace(_rom.SgwCoverUrl))
        {
            _ = Task.Run(async () =>
            {
                string? path = await StormGrafxUiState.Instance.CatalogService
                    .GetOrDownloadCoverPathAsync(SgwDirectPlayService.ToCatalogGame(_rom)).ConfigureAwait(false);
                if (!string.IsNullOrWhiteSpace(path))
                {
                    _rom.CoverLocalPath = path;
                    StormGrafxUiState.Instance.Library.NotifyCoverArtUpdated(_rom);
                }
            });
        }
    }

    private static StackPanel BuildProceduralBoxPlaceholder(GrafxRomRecord rom, Color platColor, out TextBlock titleBlock)
    {
        var s = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 6,
            Margin = new Thickness(12, 24, 12, 16)
        };
        s.Children.Add(new AuroraVectorIcon
        {
            Kind = AuroraIconKind.RomCartridge,
            Size = 36,
            CustomColorOverride = new SolidColorBrush(platColor),
            HorizontalAlignment = HorizontalAlignment.Center
        });
        titleBlock = new TextBlock
        {
            Text = string.IsNullOrWhiteSpace(rom.Title) ? rom.PlatformFullName : rom.Title,
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextAlignment = TextAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis,
            MaxWidth = 148
        };
        s.Children.Add(titleBlock);
        return s;
    }

    public static void AddHardwareBadges(WrapPanel host, StormHwFlags flags)
    {
        if (flags.HasFlag(StormHwFlags.CdRom)) host.Children.Add(CreateTagBadge("CD", Color.Parse("#0EA5E9"), false));
        if (flags.HasFlag(StormHwFlags.SuperGrafx)) host.Children.Add(CreateTagBadge("NEC SuperGrafx", Color.Parse("#7C3AED"), false));
        if (flags.HasFlag(StormHwFlags.SixButton)) host.Children.Add(CreateTagBadge("6-BTN", Color.Parse("#F59E0B"), false));
        if (flags.HasFlag(StormHwFlags.ArcadeCard)) host.Children.Add(CreateTagBadge("ARCADE", Color.Parse("#EC4899"), false));
        if (flags.HasFlag(StormHwFlags.Keyboard)) host.Children.Add(CreateTagBadge("KBD", Color.Parse("#10B981"), false));
        if (flags.HasFlag(StormHwFlags.Mouse)) host.Children.Add(CreateTagBadge("MOUSE", Color.Parse("#06B6D4"), false));
        if (flags.HasFlag(StormHwFlags.Floppy)) host.Children.Add(CreateTagBadge("FDD", Color.Parse("#8B5CF6"), false));
        if (flags.HasFlag(StormHwFlags.Tape)) host.Children.Add(CreateTagBadge("TAPE", Color.Parse("#14B8A6"), false));
        if (flags.HasFlag(StormHwFlags.BiosReq)) host.Children.Add(CreateTagBadge("BIOS", Color.Parse("#EF4444"), false));
    }

    public static Border CreateTagBadge(string text, Color color, bool isSolid)
    {
        Color textColor = isSolid || StormThemeBrushes.IsDark
            ? color
            : Color.FromRgb((byte)(color.R * 0.65), (byte)(color.G * 0.65), (byte)(color.B * 0.65));
        return new Border
        {
            Background = new SolidColorBrush(isSolid
                ? Color.FromArgb(225, color.R, color.G, color.B)
                : Color.FromArgb(StormThemeBrushes.IsDark ? (byte)35 : (byte)28, color.R, color.G, color.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(isSolid ? (byte)255 : (byte)155, color.R, color.G, color.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(5),
            Padding = new Thickness(6, 1),
            Margin = new Thickness(0, 0, 4, 2),
            Child = new TextBlock
            {
                Text = text,
                FontSize = 9,
                FontWeight = FontWeight.Bold,
                Foreground = isSolid ? Brushes.White : new SolidColorBrush(textColor)
            }
        };
    }

    public static string FormatRomSize(ulong bytes)
    {
        if (bytes >= 1024UL * 1024UL) return GrafxLoc.Format("SizeMbFmt", bytes / (1024.0 * 1024.0));
        return GrafxLoc.Format("SizeKbFmt", Math.Max(1.0, bytes / 1024.0));
    }

    private void UpdateFavoriteVisual()
    {
        bool fav = _rom.IsFavorite;
        _starButton.Background = fav
            ? new SolidColorBrush(Color.Parse("#F59E0B"))
            : new SolidColorBrush(StormThemeBrushes.IsDark ? Color.FromArgb(140, 15, 23, 42) : Color.FromArgb(220, 255, 255, 255));
        _starButton.BorderBrush = fav
            ? new SolidColorBrush(Color.Parse("#F59E0B"))
            : StormThemeBrushes.SubtleBorder;
        _starIcon.CustomColorOverride = fav ? Brushes.White : StormThemeBrushes.PrimaryText;
    }

    public void UpdateSelectedState(bool selected)
    {
        _selectionBorder.BorderBrush = selected
            ? new SolidColorBrush(StormThemeBrushes.AccentPrimaryColor)
            : Brushes.Transparent;
    }

    public static ContextMenu BuildRomContextMenu(GrafxRomRecord rom)
    {
        var menu = new ContextMenu();
        menu.Opening += (_, _) =>
        {
            menu.Items.Clear();
            var playItem = new MenuItem { Header = GrafxLoc.T("CtxLaunchGame") };
            playItem.Click += (_, _) => StormGrafxUiState.Instance.StartEmulation(rom);
            menu.Items.Add(playItem);

            var favItem = new MenuItem { Header = rom.IsFavorite ? GrafxLoc.T("CtxRemoveFavorite") : GrafxLoc.T("CtxAddFavorite") };
            favItem.Click += (_, _) => StormGrafxUiState.Instance.ToggleFavorite(rom);
            menu.Items.Add(favItem);

            var detailsItem = new MenuItem { Header = GrafxLoc.T("CtxGameDetails") };
            detailsItem.Click += (_, _) => StormGrafxUiState.Instance.RequestRomModal(rom, 0);
            menu.Items.Add(detailsItem);

            if (!rom.IsCloudSgw && !string.IsNullOrWhiteSpace(rom.FilePath))
            {
                var openDirItem = new MenuItem { Header = GrafxLoc.T("CtxOpenFolder") };
                openDirItem.Click += (_, _) =>
                {
                    try
                    {
                        if (File.Exists(rom.FilePath))
                        {
                            System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo("explorer.exe", $"/select,\"{rom.FilePath}\"") { UseShellExecute = true });
                        }
                        else
                        {
                            string? dir = Path.GetDirectoryName(rom.FilePath);
                            if (!string.IsNullOrWhiteSpace(dir) && Directory.Exists(dir))
                            {
                                System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo("explorer.exe", $"\"{dir}\"") { UseShellExecute = true });
                            }
                        }
                    }
                    catch { }
                };
                menu.Items.Add(openDirItem);

                menu.Items.Add(new Separator());

                var delItem = new MenuItem { Header = GrafxLoc.T("CtxDeleteGame") };
                delItem.Click += (_, _) => StormGrafxUiState.Instance.RequestDeleteRom(rom);
                menu.Items.Add(delItem);
            }
        };
        return menu;
    }

    private void UpdateSelectionVisual()
    {
        bool isSel = string.Equals(StormGrafxUiState.Instance.SelectedRom?.FilePath, _rom.FilePath, StringComparison.OrdinalIgnoreCase);
        UpdateSelectedState(isSel);
    }
}
