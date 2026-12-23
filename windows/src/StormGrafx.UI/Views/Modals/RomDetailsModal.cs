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
using StormGrafx.Core.Paths;
using StormGrafx.Core.Subsystems;
using StormGrafx.UI.Common;
using StormGrafx.UI.Views.Bento;

namespace StormGrafx.UI.Views.Modals;

public class RomDetailsModal : AuroraGlassCard
{
    private readonly GrafxRomRecord _rom;
    private readonly WrapPanel _tabBar;
    private readonly ContentControl _tabContent;
    private readonly TextBlock _headerTitle;
    private readonly List<TextBlock> _tabLabels = [];
    private int _selectedTab;

    public event Action? CloseRequested;

    public RomDetailsModal(GrafxRomRecord rom, int initialTab = 0)
    {
        _rom = rom;
        _selectedTab = initialTab;
        MaxWidth = 660;
        MaxHeight = 560;
        Margin = new Thickness(24, 18);
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Center;
        Padding = new Thickness(20);
        SpotlightEnabled = true;

        var mainGrid = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto,*") };

        var header = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"), ColumnSpacing = 8, Margin = new Thickness(0, 0, 0, 10) };
        header.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.RomCartridge, Size = 20, VerticalAlignment = VerticalAlignment.Center });
        _headerTitle = new TextBlock
        {
            Text = $"{_rom.GetCleanTitleBeforeYear()} ({_rom.PlatformFullName})",
            FontSize = 14,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        header.Children.Add(_headerTitle);
        Grid.SetColumn(_headerTitle, 1);

        var closeBtn = new Button
        {
            Width = 30,
            Height = 30,
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = new AuroraVectorIcon { Kind = AuroraIconKind.WindowClose, Size = 13 }
        };
        closeBtn.Click += (_, _) => CloseRequested?.Invoke();
        StormTooltipHelper.Apply(closeBtn, GrafxLoc.T("ActionClose"));
        header.Children.Add(closeBtn);
        Grid.SetColumn(closeBtn, 2);
        mainGrid.Children.Add(header);

        _tabBar = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 0, 0, 12) };
        AddTabHeader(0, AuroraIconKind.InfoCrystal, GrafxLoc.T("RomDetailsTabInfo"));
        AddTabHeader(1, AuroraIconKind.CheatMatrix, GrafxLoc.T("InspectorBtnCheats"));
        AddTabHeader(2, AuroraIconKind.TrophyCrown, GrafxLoc.T("RomDetailsTabAchievements"));
        AddTabHeader(3, AuroraIconKind.SaveSlotRibbon, GrafxLoc.T("RomDetailsTabSaves"));
        AddTabHeader(4, AuroraIconKind.SettingsCore, GrafxLoc.T("MenuSettings"));
        mainGrid.Children.Add(_tabBar);
        Grid.SetRow(_tabBar, 1);

        _tabContent = new ContentControl();
        mainGrid.Children.Add(_tabContent);
        Grid.SetRow(_tabContent, 2);

        Content = mainGrid;

        GrafxLoc.LanguageChanged += _ => Avalonia.Threading.Dispatcher.UIThread.Post(() =>
        {
            if (_tabLabels.Count >= 5)
            {
                _tabLabels[0].Text = GrafxLoc.T("RomDetailsTabInfo");
                _tabLabels[1].Text = GrafxLoc.T("InspectorBtnCheats");
                _tabLabels[2].Text = GrafxLoc.T("RomDetailsTabAchievements");
                _tabLabels[3].Text = GrafxLoc.T("RomDetailsTabSaves");
                _tabLabels[4].Text = GrafxLoc.T("MenuSettings");
            }
            LoadTab(_selectedTab);
        });

        StormThemeBrushes.BindTheme(this, () =>
        {
            _headerTitle.Foreground = StormThemeBrushes.Accent;
            LoadTab(_selectedTab);
        });
        LoadTab(_selectedTab);
    }

    private void AddTabHeader(int idx, AuroraIconKind icon, string title)
    {
        var btn = new Border
        {
            Height = 32,
            Margin = new Thickness(0, 0, 6, 4),
            Padding = new Thickness(10, 4),
            CornerRadius = new CornerRadius(8),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        var lbl = new TextBlock { Text = title, FontSize = 11.5, FontWeight = FontWeight.Medium, VerticalAlignment = VerticalAlignment.Center };
        _tabLabels.Add(lbl);
        s.Children.Add(lbl);
        btn.Child = s;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            LoadTab(idx);
        };
        StormTooltipHelper.Apply(btn, title);
        _tabBar.Children.Add(btn);
    }

    private void LoadTab(int index)
    {
        _selectedTab = index;
        var accent = StormThemeBrushes.AccentPrimaryColor;

        for (int i = 0; i < _tabBar.Children.Count; i++)
        {
            if (_tabBar.Children[i] is Border b)
            {
                bool sel = i == index;
                b.Background = sel ? StormThemeBrushes.HoverSurface : Brushes.Transparent;
                b.BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder;
                if (b.Child is StackPanel sp && sp.Children.Count > 1 && sp.Children[1] is TextBlock tb)
                {
                    tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
                }
            }
        }

        var scroll = new ScrollViewer { Padding = new Thickness(0, 0, 8, 0) };
        var stack = new StackPanel { Spacing = 8 };
        switch (index)
        {
            case 0: BuildInfoTab(stack); break;
            case 1: BuildCheatsTab(stack); break;
            case 2: BuildRaTab(stack); break;
            case 3: BuildSavesTab(stack); break;
            case 4: BuildConfigTab(stack); break;
        }
        scroll.Content = stack;
        _tabContent.Content = scroll;
    }

    private static string FormatRomSize(ulong bytes)
    {
        if (bytes >= 1024UL * 1024UL) return GrafxLoc.Format("SizeMbFmt", bytes / (1024.0 * 1024.0));
        return GrafxLoc.Format("SizeKbFmt", Math.Max(1.0, bytes / 1024.0));
    }

    private static StormCoreBackend ResolveCoreBackend(StormPlatform platform, StormCoreBackend preferredPce) => platform switch
    {
        StormPlatform.Tg16 or StormPlatform.TgCd or StormPlatform.Sgx or StormPlatform.TurboExpress
            => preferredPce == StormCoreBackend.BeetlePce ? StormCoreBackend.BeetlePce : StormCoreBackend.Geargrafx,
        StormPlatform.Pcfx => StormCoreBackend.BeetlePcfx,
        StormPlatform.Pc6001 or StormPlatform.Pc6601 => StormCoreBackend.Pc6001Vx,
        StormPlatform.Pc8001 or StormPlatform.Pc8801 => StormCoreBackend.Quasi88,
        StormPlatform.Pc9801 or StormPlatform.Pc9821 => StormCoreBackend.Np2Kai,
        _ => StormCoreBackend.Auto,
    };

    private static void AddNecCapabilityBadges(WrapPanel host, GrafxRomRecord rom)
    {
        var flags = rom.HardwareFlags;
        if (flags.HasFlag(StormHwFlags.CdRom) || rom.HasCdAudio) host.Children.Add(BentoRomCard.CreateTagBadge("CD-ROM", Color.Parse("#06B6D4"), false));
        if (flags.HasFlag(StormHwFlags.BiosReq) || rom.RequiresBios) host.Children.Add(BentoRomCard.CreateTagBadge("BIOS", Color.Parse("#F59E0B"), false));
        if (flags.HasFlag(StormHwFlags.Keyboard) || rom.IsNecComputer) host.Children.Add(BentoRomCard.CreateTagBadge("Keyboard", Color.Parse("#8B5CF6"), false));
        if (flags.HasFlag(StormHwFlags.SixButton)) host.Children.Add(BentoRomCard.CreateTagBadge("6-BTN", Color.Parse("#10B981"), false));
        if (flags.HasFlag(StormHwFlags.ArcadeCard)) host.Children.Add(BentoRomCard.CreateTagBadge("ARCADE", Color.Parse("#EC4899"), false));
        if (flags.HasFlag(StormHwFlags.SuperGrafx)) host.Children.Add(BentoRomCard.CreateTagBadge("NEC SuperGrafx", Color.Parse("#7C3AED"), false));
        if (flags.HasFlag(StormHwFlags.Mouse)) host.Children.Add(BentoRomCard.CreateTagBadge("MOUSE", Color.Parse("#38BDF8"), false));
        if (flags.HasFlag(StormHwFlags.Floppy)) host.Children.Add(BentoRomCard.CreateTagBadge("FDD", Color.Parse("#64748B"), false));
        if (flags.HasFlag(StormHwFlags.Tape)) host.Children.Add(BentoRomCard.CreateTagBadge("TAPE", Color.Parse("#64748B"), false));
    }

    private void BuildInfoTab(StackPanel stack)
    {
        string sourceName = !string.IsNullOrWhiteSpace(_rom.FileName) ? _rom.FileName : _rom.FilePath;
        string ext = Path.GetExtension(sourceName).ToUpperInvariant();
        if (string.IsNullOrWhiteSpace(ext)) ext = "-";

        var settings = StormGrafxUiState.Instance.Settings;
        _ = ResolveCoreBackend(_rom.Platform, settings.PreferredCorePce);
        string coreText = "STORM CORE";
        var biosReport = BiosInspection.InspectSystem(_rom.Platform, settings.BiosDirectoryPath);

        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldTitle"), _rom.GetCleanTitleBeforeYear()));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldFile"), _rom.FilePath));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldExtension"), ext));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldPlatform"), _rom.PlatformFullName));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("InspectorActiveCore"), coreText));
        stack.Children.Add(CreateMetaRow("BIOS:", biosReport.Summary));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldHeader"), string.IsNullOrWhiteSpace(_rom.Title) ? "-" : _rom.Title));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldCode"), string.IsNullOrWhiteSpace(_rom.GameCode) ? "-" : _rom.GameCode));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldRegion"), GrafxLoc.LocalizeRegion(_rom.Region)));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldSize"), $"{FormatRomSize(_rom.RomSize)} ({_rom.RomSize} {GrafxLoc.T("UnitBytes")})"));
        stack.Children.Add(CreateMetaRow("CRC32:", _rom.Crc32Hex));
        stack.Children.Add(CreateMetaRow("MD5:", _rom.Md5));

        string raHash = !string.IsNullOrWhiteSpace(_rom.RaHash)
            ? _rom.RaHash
            : (_rom.IsCloudSgw
                ? (!string.IsNullOrWhiteSpace(_rom.StreamedLocalPath) && File.Exists(_rom.StreamedLocalPath)
                    ? StormGrafxUiState.Instance.RetroAchievements.ComputeRomHash(_rom.StreamedLocalPath, _rom.Platform)
                    : _rom.Md5)
                : StormGrafxUiState.Instance.RetroAchievements.ComputeRomHash(_rom.FilePath, _rom.Platform));
        _rom.RaHash = raHash;
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldRaHash"), string.IsNullOrWhiteSpace(raHash) ? "-" : raHash));

        var badges = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        if (_rom.IsCloudSgw) badges.Children.Add(BentoRomCard.CreateTagBadge("SGW", Color.Parse("#10B981"), true));
        AddNecCapabilityBadges(badges, _rom);
        if (badges.Children.Count > 0) stack.Children.Add(badges);
        if (_rom.IsCloudSgw)
        {
            stack.Children.Add(new TextBlock
            {
                Text = GrafxLoc.T("SgwCloudReadOnlyNote"),
                FontSize = 11,
                Foreground = new SolidColorBrush(Color.Parse("#10B981")),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 4, 0, 0)
            });
        }

        var sgwUpdate = StormGrafxUiState.Instance.GetUpdateForRom(_rom);
        if (sgwUpdate != null)
        {
            var updCard = new Border
            {
                Margin = new Thickness(0, 8, 0, 0),
                Padding = new Thickness(12, 10),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(30, 16, 185, 129)),
                BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
                BorderThickness = new Thickness(1)
            };
            var updStack = new StackPanel { Spacing = 6 };
            updStack.Children.Add(new TextBlock
            {
                Text = $"{sgwUpdate.RemoteGame.Title} ({sgwUpdate.LocalVersion} -> {sgwUpdate.RemoteVersion})",
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            updStack.Children.Add(new TextBlock
            {
                Text = GrafxLoc.T("SgwSaveMigrationNote"),
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var updBtnLabel = new TextBlock
            {
                Text = GrafxLoc.T("BtnUpdateFromSgw"),
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = Brushes.White,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            };
            var updBtn = new AuroraVolumetricButton
            {
                IsHero = true,
                Height = 36,
                HorizontalAlignment = HorizontalAlignment.Stretch,
                Content = updBtnLabel
            };
            updBtn.Click += async (_, _) =>
            {
                updBtn.IsEnabled = false;
                var progress = new Progress<SgwDownloadProgress>(p =>
                {
                    Avalonia.Threading.Dispatcher.UIThread.Post(() =>
                    {
                        if (p.TotalBytes > 1)
                        {
                            int pct = (int)Math.Clamp((double)p.DownloadedBytes * 100.0 / p.TotalBytes, 0.0, 100.0);
                            updBtnLabel.Text = $"{pct}%";
                        }
                        else if (!string.IsNullOrWhiteSpace(p.StatusText))
                        {
                            updBtnLabel.Text = p.StatusText;
                        }
                    });
                });
                var res = await StormGrafxUiState.Instance.DownloadCatalogGameAsync(sgwUpdate.RemoteGame, _rom, progress);
                Avalonia.Threading.Dispatcher.UIThread.Post(() =>
                {
                    if (res.Success)
                    {
                        CloseRequested?.Invoke();
                    }
                    else
                    {
                        updBtn.IsEnabled = true;
                        updBtnLabel.Text = GrafxLoc.T("BtnUpdateFromSgw");
                        if (!string.IsNullOrWhiteSpace(res.ErrorMessage))
                        {
                            StormGrafxUiState.Instance.NotifyStatus(res.ErrorMessage);
                        }
                    }
                });
            };
            updStack.Children.Add(updBtn);
            updCard.Child = updStack;
            stack.Children.Add(updCard);
        }
    }

    private void BuildCheatsTab(StackPanel stack)
    {
        bool cheatsBlocked = StormGrafxUiState.Instance.IsEmulationActive && StormGrafxUiState.Instance.Emulator.IsHardcoreMode;
        if (cheatsBlocked)
        {
            stack.Children.Add(new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = new SolidColorBrush(Color.FromArgb(40, 250, 204, 21)),
                BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = GrafxLoc.T("CheatsHardcoreLocked"),
                    FontSize = 11.5,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            });
        }

        string romKey = !string.IsNullOrWhiteSpace(_rom.FileName) ? _rom.FileName : _rom.GameCode;
        var cheats = StormGrafxUiState.Instance.Cheats;
        cheats.LoadCheatsForRom(romKey);

        var listPanel = new StackPanel { Spacing = 6, IsEnabled = !cheatsBlocked };
        void RebuildList()
        {
            listPanel.Children.Clear();
            var list = cheats.Cheats;
            if (list.Count == 0)
            {
                listPanel.Children.Add(new TextBlock { Text = GrafxLoc.T("CheatsNoneAdded"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText });
                return;
            }

            for (int i = 0; i < list.Count; i++)
            {
                int idx = i;
                var item = list[idx];
                var row = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.RowSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
                var cb = new AuroraNeonCheckBox { Label = $"{item.Name} ({item.Code})", IsChecked = item.Enabled };
                cb.IsCheckedChanged += (_, _) =>
                {
                    cheats.ToggleCheat(idx, romKey);
                    StormGrafxUiState.Instance.ApplyLiveCheats();
                };
                rg.Children.Add(cb);

                var del = new Button { Width = 28, Height = 28, Background = Brushes.Transparent, BorderThickness = new Thickness(0), Cursor = new Cursor(StandardCursorType.Hand), Content = new AuroraVectorIcon { Kind = AuroraIconKind.TrashClean, Size = 13 } };
                del.Click += (_, _) =>
                {
                    cheats.RemoveCheat(idx, romKey);
                    StormGrafxUiState.Instance.ApplyLiveCheats();
                    RebuildList();
                };
                rg.Children.Add(del);
                Grid.SetColumn(del, 1);

                row.Child = rg;
                listPanel.Children.Add(row);
            }
        }
        RebuildList();
        stack.Children.Add(listPanel);

        var nameBox = new TextBox { PlaceholderText = GrafxLoc.T("CheatNamePlaceholder"), Height = 32, IsEnabled = !cheatsBlocked };
        var codeBox = new TextBox { PlaceholderText = GrafxLoc.T("CheatCodePlaceholder"), MinHeight = 64, MaxHeight = 156, AcceptsReturn = true, TextWrapping = TextWrapping.Wrap, IsEnabled = !cheatsBlocked };
        var addToCodeBtn = new AuroraVolumetricButton { Height = 32, MinWidth = 150, Padding = new Thickness(12, 0), IsEnabled = !cheatsBlocked };
        addToCodeBtn.Content = new TextBlock { Text = GrafxLoc.T("CheatAddToCode"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        addToCodeBtn.Click += (_, _) =>
        {
            string cur = codeBox.Text ?? string.Empty;
            if (cur.Length > 0 && !cur.EndsWith("\n")) cur += "\n";
            codeBox.Text = cur;
            codeBox.CaretIndex = cur.Length;
            codeBox.Focus();
        };
        var addBtn = new AuroraVolumetricButton { Height = 32, Width = 180, HorizontalAlignment = HorizontalAlignment.Left, IsEnabled = !cheatsBlocked };
        addBtn.Content = new TextBlock { Text = GrafxLoc.T("BtnAddCheatCode"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        addBtn.Click += (_, _) =>
        {
            string n = (nameBox.Text ?? string.Empty).Trim();
            string c = (codeBox.Text ?? string.Empty).Trim();
            if (string.IsNullOrWhiteSpace(n) || string.IsNullOrWhiteSpace(c)) return;
            cheats.AddCheat(new GrafxCheatEntry { Name = n, Code = c, Enabled = true }, romKey);
            StormGrafxUiState.Instance.ApplyLiveCheats();
            nameBox.Text = string.Empty;
            codeBox.Text = string.Empty;
            RebuildList();
        };
        stack.Children.Add(nameBox);
        stack.Children.Add(codeBox);
        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
        btnRow.Children.Add(addToCodeBtn);
        btnRow.Children.Add(addBtn);
        stack.Children.Add(btnRow);
    }

    private void BuildSavesTab(StackPanel stack)
    {
        string key = !string.IsNullOrWhiteSpace(_rom.FileName) ? _rom.FileName : _rom.GameCode;
        string savPath = StormGrafxPaths.GetSaveFilePath(key);
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldSavSave"), savPath));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldSavSize"), File.Exists(savPath) ? $"{new FileInfo(savPath).Length / 1024.0:0.1} {GrafxLoc.T("UnitKb")}" : GrafxLoc.T("RomSavNotCreated")));

        for (int i = 0; i < 10; i++)
        {
            int slot = i;
            string slotPath = StormGrafxPaths.GetSaveStateFilePath(key, slot);
            string thumbPath = StormGrafxPaths.GetSaveStateThumbnailPath(key, slot);
            bool exists = File.Exists(slotPath);
            var row = new Border
            {
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,78,*,Auto"), ColumnSpacing = 10 };

            var thumbBox = new Border
            {
                Width = 64,
                Height = 42,
                CornerRadius = new CornerRadius(6),
                Background = StormThemeBrushes.CardSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                ClipToBounds = true,
                Child = new Image
                {
                    Stretch = Stretch.Uniform,
                    Source = File.Exists(thumbPath) ? BitmapHelper.LoadBitmapCached(thumbPath) : null
                }
            };
            g.Children.Add(thumbBox);

            var slotLbl = new TextBlock { Text = GrafxLoc.Format("SlotNumberFmt", slot + 1), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
            g.Children.Add(slotLbl);
            Grid.SetColumn(slotLbl, 1);

            var dt = new TextBlock
            {
                Text = exists ? $"{new FileInfo(slotPath).Length / 1024.0:0.1} {GrafxLoc.T("UnitKb")} | {File.GetLastWriteTime(slotPath):dd.MM.yyyy HH:mm}" : GrafxLoc.T("SlotEmptyLabel"),
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                VerticalAlignment = VerticalAlignment.Center,
                TextTrimming = TextTrimming.CharacterEllipsis
            };
            g.Children.Add(dt);
            Grid.SetColumn(dt, 2);

            if (exists)
            {
                var delBtn = new Button { Width = 28, Height = 28, Background = Brushes.Transparent, BorderThickness = new Thickness(0), Cursor = new Cursor(StandardCursorType.Hand), Content = new AuroraVectorIcon { Kind = AuroraIconKind.TrashClean, Size = 13 } };
                delBtn.Click += (_, _) =>
                {
                    try { File.Delete(slotPath); } catch { }
                    try { if (File.Exists(thumbPath)) File.Delete(thumbPath); } catch { }
                    LoadTab(3);
                };
                g.Children.Add(delBtn);
                Grid.SetColumn(delBtn, 3);
            }
            row.Child = g;
            stack.Children.Add(row);
        }
    }

    private void BuildRaTab(StackPanel stack)
    {
        var ra = StormGrafxUiState.Instance.RetroAchievements;
        string raHash = !string.IsNullOrWhiteSpace(_rom.RaHash)
            ? _rom.RaHash
            : ra.ComputeRomHash(_rom.FilePath, _rom.Platform);
        _rom.RaHash = raHash;

        stack.Children.Add(CreateMetaRow(GrafxLoc.T("RomFieldRaHash"), string.IsNullOrWhiteSpace(raHash) ? "-" : raHash));
        stack.Children.Add(CreateMetaRow("RA Game ID:", _rom.RaGameId > 0 ? _rom.RaGameId.ToString() : "-"));
        stack.Children.Add(CreateMetaRow(GrafxLoc.T("SetSecRaAccount"), ra.IsLoggedIn ? GrafxLoc.Format("RaUiConnectedFmt", ra.Username) : GrafxLoc.T("RaUiNotConnected")));
        stack.Children.Add(CreateMetaRow(
            GrafxLoc.T("RaModeLabel"),
            ra.IsHardcoreMode ? GrafxLoc.T("RaUiModeHardcoreLong") : GrafxLoc.T("RaUiModeCasualLong")));

        var openRaBtn = new AuroraVolumetricButton
        {
            IsHero = true,
            Height = 34,
            Padding = new Thickness(16, 0),
            HorizontalAlignment = HorizontalAlignment.Left,
            Margin = new Thickness(0, 6, 0, 0)
        };
        openRaBtn.Content = new TextBlock
        {
            Text = GrafxLoc.T("NavAchievements"),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        openRaBtn.Click += (_, _) =>
        {
            CloseRequested?.Invoke();
            StormGrafxUiState.Instance.SetNavSection(NavSectionKind.Achievements);
        };
        stack.Children.Add(openRaBtn);
    }

    private void BuildConfigTab(StackPanel stack)
    {
        var ui = StormGrafxUiState.Instance;
        var s = ui.Settings;

        StormVideoFilter? workingFilter = _rom.OverrideVideoFilter;
        GrafxScaleMode? workingScale = _rom.OverrideScaleMode;
        float? workingFastForward = _rom.OverrideFastForwardMultiplier;
        bool? workingRewind = _rom.OverrideRewindEnabled;

        stack.Children.Add(new TextBlock
        {
            Text = $"{GrafxLoc.T("MenuSettings")} - {_rom.GetCleanTitleBeforeYear()}",
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 0, 4)
        });

        string globalLbl = GrafxLoc.T("SettingsRestoreDefaultsBtn");

        ComboBox AddComboRow(string label, string[] items, int selectedIdx, Action<int> onPick, string? tooltip = null)
        {
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("190,*"), ColumnSpacing = 8, Margin = new Thickness(0, 2) };
            g.Children.Add(new TextBlock
            {
                Text = label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap
            });
            var cb = new ComboBox
            {
                ItemsSource = items,
                SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, items.Length - 1)),
                HorizontalAlignment = HorizontalAlignment.Stretch,
                FontSize = 11.5
            };
            cb.SelectionChanged += (_, _) =>
            {
                if (cb.SelectedIndex >= 0) onPick(cb.SelectedIndex);
            };
            g.Children.Add(cb);
            Grid.SetColumn(cb, 1);
            StormTooltipHelper.Apply(g, tooltip ?? label.TrimEnd(':'));
            StormTooltipHelper.Apply(cb, tooltip ?? label.TrimEnd(':'));
            stack.Children.Add(g);
            return cb;
        }

        // Video Filter Override
        string[] filterNames =
        [
            globalLbl,
            GrafxLoc.T("FilterNearest"),
            GrafxLoc.T("FilterBilinear"),
            GrafxLoc.T("FilterCrtScanlines"),
            GrafxLoc.T("FilterLcdGrid"),
            GrafxLoc.T("FilterRgbSubpixel"),
            GrafxLoc.T("FilterXbrzLite"),
            GrafxLoc.T("FilterSharpBilinear"),
            GrafxLoc.T("FilterFsr1"),
            GrafxLoc.T("FilterFsr3"),
        ];
        int filterIdx = workingFilter.HasValue ? (int)workingFilter.Value + 1 : 0;
        AddComboRow(GrafxLoc.T("SetVideoFilterLabel"), filterNames, filterIdx, idx =>
        {
            workingFilter = idx == 0 ? null : (StormVideoFilter)(idx - 1);
        }, $"{GrafxLoc.T("SetVideoFilterLabel").TrimEnd(':')} ({GrafxLoc.T("FilterCrtScanlines")} / {GrafxLoc.T("FilterFsr1")})");

        // Aspect / Scale Mode Override
        string[] scaleNames =
        [
            globalLbl,
            GrafxLoc.T("SetAspectKeep"),
            GrafxLoc.T("SetAspectInt"),
            GrafxLoc.T("SetAspectStretch"),
        ];
        int scaleIdx = workingScale.HasValue ? (int)workingScale.Value + 1 : 0;
        AddComboRow(GrafxLoc.T("SetAspectModeLabel"), scaleNames, scaleIdx, idx =>
        {
            workingScale = idx == 0 ? null : (GrafxScaleMode)(idx - 1);
        });

        // Fast-Forward Override
        float[] ffValues = [1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f];
        string[] ffNames = [globalLbl, "1.5x", "2x", "3x", "4x", "6x", "8x"];
        int ffIdx = 0;
        if (workingFastForward.HasValue)
        {
            int best = Array.FindIndex(ffValues, v => Math.Abs(v - workingFastForward.Value) < 0.1f);
            ffIdx = best >= 0 ? best + 1 : 0;
        }
        AddComboRow(GrafxLoc.T("SetFastForwardLabel"), ffNames, ffIdx, idx =>
        {
            workingFastForward = idx == 0 ? null : ffValues[Math.Clamp(idx - 1, 0, ffValues.Length - 1)];
        }, $"{GrafxLoc.T("SetFastForwardLabel").TrimEnd(':')} ({s.FastForwardMultiplier:0.#}x)");

        // Rewind Override
        string[] rewindOpts = [globalLbl, GrafxLoc.T("SetRewindEnable"), GrafxLoc.T("AudHpOff")];
        int rewindIdx = workingRewind.HasValue ? (workingRewind.Value ? 1 : 2) : 0;
        AddComboRow(GrafxLoc.T("SetRewindEnable"), rewindOpts, rewindIdx, idx =>
        {
            workingRewind = idx == 0 ? null : (idx == 1);
        }, GrafxLoc.T("SetRewindEnable"));

        // Save + Reset buttons
        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(0, 12, 0, 4) };
        var saveBtn = new AuroraVolumetricButton
        {
            IsHero = true,
            Height = 34,
            Padding = new Thickness(16, 4),
            Content = new TextBlock { Text = GrafxLoc.T("SaveSettingsBtn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White }
        };
        StormTooltipHelper.Apply(saveBtn, GrafxLoc.T("SaveSettingsBtn"));
        saveBtn.Click += (_, _) =>
        {
            _rom.OverrideVideoFilter = workingFilter;
            _rom.OverrideScaleMode = workingScale;
            _rom.OverrideFastForwardMultiplier = workingFastForward;
            _rom.OverrideRewindEnabled = workingRewind;
            ui.Library.SaveMetadata();
            ui.NotifyStatus(GrafxLoc.T("SettingsSavedMsg"));
        };
        var resetBtn = new AuroraVolumetricButton
        {
            Height = 34,
            Padding = new Thickness(14, 4),
            Content = new TextBlock { Text = GrafxLoc.T("SettingsRestoreDefaultsBtn"), FontSize = 12, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText }
        };
        StormTooltipHelper.Apply(resetBtn, GrafxLoc.T("SettingsRestoreDefaultsBtn"));
        resetBtn.Click += (_, _) =>
        {
            _rom.OverrideVideoFilter = null;
            _rom.OverrideScaleMode = null;
            _rom.OverrideFastForwardMultiplier = null;
            _rom.OverrideRewindEnabled = null;
            ui.Library.SaveMetadata();
            ui.NotifyStatus(GrafxLoc.T("RestoreDefaultsConfirmMsg"));
            LoadTab(4);
        };
        btnRow.Children.Add(saveBtn);
        btnRow.Children.Add(resetBtn);
        stack.Children.Add(btnRow);
    }

    private static Grid CreateMetaRow(string label, string val, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("190,*"), Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11, Foreground = StormThemeBrushes.SecondaryText });
        var vt = new TextBlock { Text = val, FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, TextTrimming = TextTrimming.CharacterEllipsis };
        g.Children.Add(vt);
        Grid.SetColumn(vt, 1);
        StormTooltipHelper.Apply(g, tooltip ?? $"{label.TrimEnd(':')} {val}".Trim());
        return g;
    }
}
