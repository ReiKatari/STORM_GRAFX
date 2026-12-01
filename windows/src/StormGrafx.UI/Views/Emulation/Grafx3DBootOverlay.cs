// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.Emulation;

/// <summary>
/// Animated 3D NEC turbine/pixel STORM GRAFX boot splash overlay for all 11 NEC systems.
/// </summary>
public class Grafx3DBootOverlay : Border
{
    private readonly TextBlock _platformText;
    private readonly TextBlock _subText;
    private readonly Border _glowCard;
    private readonly Border _turbineRing;
    private readonly ProgressBar _bar;
    private DispatcherTimer? _timer;
    private double _progress;
    private string _lastCoreName = string.Empty;
    private bool _hasPlayed;

    public Grafx3DBootOverlay()
    {
        Background = new SolidColorBrush(Color.FromArgb(245, 7, 9, 18));
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Stretch;
        IsVisible = false;

        _glowCard = new Border
        {
            Width = 440,
            Padding = new Thickness(28, 24),
            CornerRadius = new CornerRadius(20),
            Background = new SolidColorBrush(Color.FromArgb(228, 12, 16, 30)),
            BorderThickness = new Thickness(1.8),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };

        var stack = new StackPanel { Spacing = 12, HorizontalAlignment = HorizontalAlignment.Center };

        _turbineRing = new Border
        {
            Width = 74,
            Height = 74,
            CornerRadius = new CornerRadius(37),
            BorderThickness = new Thickness(2.2),
            Background = new SolidColorBrush(Color.FromArgb(40, 255, 85, 0)),
            HorizontalAlignment = HorizontalAlignment.Center,
            Child = new AuroraVectorIcon
            {
                Kind = AuroraIconKind.ShaderPrism,
                Size = 40,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
        stack.Children.Add(_turbineRing);

        stack.Children.Add(new TextBlock
        {
            Text = "STORM GRAFX",
            FontSize = 26,
            FontWeight = FontWeight.Black,
            LetterSpacing = 2.0,
            Foreground = Brushes.White,
            HorizontalAlignment = HorizontalAlignment.Center
        });

        _platformText = new TextBlock
        {
            Text = "NEC TURBOGRAFX-16",
            FontSize = 14,
            FontWeight = FontWeight.Bold,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        stack.Children.Add(_platformText);

        _bar = new ProgressBar
        {
            Width = 290,
            Height = 6,
            Minimum = 0,
            Maximum = 100,
            Value = 0
        };
        stack.Children.Add(_bar);

        _subText = new TextBlock
        {
            Text = GrafxLoc.T("BootInitCore"),
            FontSize = 11.5,
            Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")),
            HorizontalAlignment = HorizontalAlignment.Center,
            TextAlignment = TextAlignment.Center,
            TextWrapping = TextWrapping.Wrap
        };
        stack.Children.Add(_subText);

        _glowCard.Child = stack;
        Child = _glowCard;

        PointerPressed += (_, _) => Dismiss();
        GrafxLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLanguage);
    }

    private void RefreshLanguage()
    {
        _subText.Text = _hasPlayed
            ? GrafxLoc.Format("BootCoreSkipHintFmt", _lastCoreName)
            : GrafxLoc.T("BootInitCore");
    }

    public void PlayForPlatform(StormPlatform platform, string coreName)
    {
        _lastCoreName = coreName;
        _hasPlayed = true;
        Color c = StormGrafxUiState.GetPlatformBadgeColor(platform);
        _glowCard.BorderBrush = new SolidColorBrush(c);
        _glowCard.BoxShadow = new BoxShadows(new BoxShadow { OffsetX = 0, OffsetY = 0, Blur = 36, Color = Color.FromArgb(145, c.R, c.G, c.B) });
        _turbineRing.BorderBrush = new SolidColorBrush(c);
        _turbineRing.Background = new SolidColorBrush(Color.FromArgb(45, c.R, c.G, c.B));
        _platformText.Foreground = new SolidColorBrush(c);
        _platformText.Text = GrafxRomRecord.GetPlatformFullName(platform).ToUpperInvariant();
        _subText.Text = GrafxLoc.Format("BootCoreSkipHintFmt", coreName);
        _bar.Foreground = new SolidColorBrush(c);

        _progress = 0;
        _bar.Value = 0;
        IsVisible = true;

        _timer?.Stop();
        _timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(20) };
        _timer.Tick += (_, _) =>
        {
            _progress += 3.5;
            _bar.Value = Math.Min(100, _progress);
            if (_progress >= 100)
            {
                Dismiss();
            }
        };
        _timer.Start();
    }

    public void Dismiss()
    {
        _timer?.Stop();
        _hasPlayed = false;
        IsVisible = false;
    }
}
