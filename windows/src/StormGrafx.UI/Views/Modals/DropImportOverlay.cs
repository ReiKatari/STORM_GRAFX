// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using StormGrafx.Core.Localization;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Modals;

public class DropImportOverlay : Border
{
    public DropImportOverlay()
    {
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Stretch;
        Padding = new Thickness(24);
        IsHitTestVisible = false;

        var centerBorder = new Border
        {
            MaxWidth = 460,
            MinHeight = 200,
            Padding = new Thickness(24),
            CornerRadius = new CornerRadius(16),
            BorderThickness = new Thickness(2),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };

        var stack = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 10
        };

        stack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ImportBox, Size = 48, HorizontalAlignment = HorizontalAlignment.Center });
        var titleText = new TextBlock
        {
            Text = GrafxLoc.T("DropImportTitle"),
            FontSize = 13.5,
            FontWeight = FontWeight.Bold,
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        var subText = new TextBlock
        {
            Text = GrafxLoc.T("DropImportSub"),
            FontSize = 11.5,
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        var extText = new TextBlock
        {
            Text = ".pce  .sgx  .hes  .pcfx  .cue  .chd  .iso  .p6  .d88  .fdi  .hdi  .nhd  .zip  .7z",
            FontSize = 10.5,
            FontWeight = FontWeight.SemiBold,
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        stack.Children.Add(titleText);
        stack.Children.Add(subText);
        stack.Children.Add(extText);

        centerBorder.Child = stack;
        Child = centerBorder;

        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            titleText.Text = GrafxLoc.T("DropImportTitle");
            subText.Text = GrafxLoc.T("DropImportSub");
        });

        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = new SolidColorBrush(StormThemeBrushes.IsDark
                ? Color.FromArgb(200, 10, 15, 25)
                : Color.FromArgb(190, 226, 232, 240));
            centerBorder.Background = StormThemeBrushes.GlassPanel;
            centerBorder.BorderBrush = StormThemeBrushes.Accent;
            titleText.Foreground = StormThemeBrushes.PrimaryText;
            subText.Foreground = StormThemeBrushes.SecondaryText;
            extText.Foreground = StormThemeBrushes.Accent;
        });
    }
}
