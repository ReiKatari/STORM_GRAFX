// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormGrafx.Core.Localization;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Sections;

public sealed class NetplayView : ScrollViewer
{
    private readonly TextBlock _titleBlock;
    private readonly TextBlock _statusText;
    private readonly TextBlock _modeLabel;
    private readonly TextBlock _roomLabel;
    private readonly TextBlock _hostIpLabel;
    private readonly TextBlock _portLabel;
    private readonly TextBlock _roomsHeader;
    private readonly ComboBox _modeCombo;
    private readonly TextBox _roomBox;
    private readonly TextBox _hostIpBox;
    private readonly TextBox _portBox;
    private readonly StackPanel _roomsStack;
    private readonly TextBlock _connectLbl;
    private readonly TextBlock _disconnectLbl;
    private readonly TextBlock _scanLbl;
    private bool _connected;

    public NetplayView()
    {
        Margin = new Thickness(16, 8, 16, 8);
        Padding = new Thickness(0, 0, 14, 0);

        var rootStack = new StackPanel { Spacing = 14 };
        rootStack.Children.Add(new UnifiedNetplay4ModeCard());
        var card = new AuroraGlassCard { Padding = new Thickness(18), SpotlightEnabled = true };
        var stack = new StackPanel { Spacing = 10 };

        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        titleRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.WifiGlobe, Size = 22, VerticalAlignment = VerticalAlignment.Center });
        _titleBlock = new TextBlock { Text = GrafxLoc.T("MpSectionTitle"), FontSize = 15, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, TextWrapping = TextWrapping.Wrap };
        titleRow.Children.Add(_titleBlock);
        stack.Children.Add(titleRow);

        _statusText = new TextBlock { Text = GrafxLoc.T("MpDisconnected"), FontSize = 12.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, TextWrapping = TextWrapping.Wrap };
        stack.Children.Add(_statusText);

        var inputs = new StackPanel { Spacing = 6 };
        _modeLabel = new TextBlock { Text = GrafxLoc.T("NavNetplay"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
        _modeCombo = new ComboBox { HorizontalAlignment = HorizontalAlignment.Stretch };
        PopulateModes();
        inputs.Children.Add(MakeRow(_modeLabel, _modeCombo));

        _roomLabel = new TextBlock { Text = GrafxLoc.T("MpRoomLabel"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
        _roomBox = new TextBox { Text = "STORM-GRAFX-01" };
        inputs.Children.Add(MakeRow(_roomLabel, _roomBox));

        _hostIpLabel = new TextBlock { Text = GrafxLoc.T("MpHostIpLabel"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
        _hostIpBox = new TextBox { Text = "127.0.0.1" };
        inputs.Children.Add(MakeRow(_hostIpLabel, _hostIpBox));

        _portLabel = new TextBlock { Text = GrafxLoc.T("MpPortLabel"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
        _portBox = new TextBox { Text = "55435" };
        inputs.Children.Add(MakeRow(_portLabel, _portBox));
        stack.Children.Add(inputs);

        var btnRow = new WrapPanel { Orientation = Orientation.Horizontal };
        _connectLbl = new TextBlock { Text = GrafxLoc.T("MpBtnConnect"), FontSize = 12, FontWeight = FontWeight.SemiBold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        var connectBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 6), IsHero = true, Content = _connectLbl };
        connectBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _connected = true;
            RefreshStatus();
        };

        _disconnectLbl = new TextBlock { Text = GrafxLoc.T("MpBtnDisconnect"), FontSize = 12, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        var disconnectBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 6), Content = _disconnectLbl };
        disconnectBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _connected = false;
            RefreshStatus();
        };

        _scanLbl = new TextBlock { Text = GrafxLoc.T("MpScanLan"), FontSize = 12, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        var scanBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 6), Content = _scanLbl };
        scanBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            PopulateLanRooms();
        };

        btnRow.Children.Add(connectBtn);
        btnRow.Children.Add(disconnectBtn);
        btnRow.Children.Add(scanBtn);
        stack.Children.Add(btnRow);

        card.Content = stack;
        rootStack.Children.Add(card);

        _roomsHeader = new TextBlock { Text = GrafxLoc.T("MpLanRoomsHeader"), FontSize = 13, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent };
        rootStack.Children.Add(_roomsHeader);
        _roomsStack = new StackPanel { Spacing = 8 };
        rootStack.Children.Add(_roomsStack);

        Content = rootStack;
        PopulateLanRooms();
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, ApplyLocalization);
    }

    private static Grid MakeRow(Control left, Control right)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("180,*"), ColumnSpacing = 12 };
        g.Children.Add(left);
        g.Children.Add(right);
        Grid.SetColumn(right, 1);
        return g;
    }

    private void PopulateModes()
    {
        int sel = Math.Max(0, _modeCombo.SelectedIndex);
        _modeCombo.ItemsSource = new[]
        {
            GrafxLoc.T("MpModeHost"),
            GrafxLoc.T("MpModeJoin"),
            GrafxLoc.T("MpModeRelay"),
            GrafxLoc.T("MpModeWirelessLan"),
        };
        _modeCombo.SelectedIndex = Math.Clamp(sel, 0, 3);
    }

    private void PopulateLanRooms()
    {
        _roomsStack.Children.Clear();
        _roomsStack.Children.Add(new TextBlock { Text = GrafxLoc.T("MpNoLanRooms"), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
    }

    private void RefreshStatus()
    {
        _statusText.Text = _connected ? $"{GrafxLoc.T("MpConnected")}: {_roomBox.Text}" : GrafxLoc.T("MpDisconnected");
        _statusText.Foreground = _connected ? StormThemeBrushes.Accent : StormThemeBrushes.PrimaryText;
    }

    private void ApplyLocalization()
    {
        _titleBlock.Text = GrafxLoc.T("MpSectionTitle");
        _modeLabel.Text = GrafxLoc.T("NavNetplay");
        _roomLabel.Text = GrafxLoc.T("MpRoomLabel");
        _hostIpLabel.Text = GrafxLoc.T("MpHostIpLabel");
        _portLabel.Text = GrafxLoc.T("MpPortLabel");
        _connectLbl.Text = GrafxLoc.T("MpBtnConnect");
        _disconnectLbl.Text = GrafxLoc.T("MpBtnDisconnect");
        _scanLbl.Text = GrafxLoc.T("MpScanLan");
        _roomsHeader.Text = GrafxLoc.T("MpLanRoomsHeader");
        PopulateModes();
        RefreshStatus();
        PopulateLanRooms();
    }
}
