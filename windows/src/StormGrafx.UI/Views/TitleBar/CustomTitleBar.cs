// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Avalonia.VisualTree;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormGrafx.Core.Engine;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Configuration;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.TitleBar;

public class CustomTitleBar : Grid
{
    private readonly Window? _hostWindow;
    private readonly Border _corePill;
    private readonly Border _fpsPill;
    private readonly Border _themePill;
    private readonly TextBlock _titleBrand;
    private readonly TextBlock _versionLabel;
    private readonly TextBlock _coreText;
    private readonly TextBlock _fpsText;
    private readonly TextBlock _themeLabelText;
    private readonly Button _minBtn;
    private readonly Button _maxBtn;
    private readonly Button _closeBtn;
    private readonly AuroraVectorIcon _minIcon;
    private readonly AuroraVectorIcon _maxIcon;
    private readonly AuroraVectorIcon _closeIcon;
    private bool _isCloseHovered;
    private bool _isIdleReady = true;
    private long _lastFpsPostTickMs;

    public CustomTitleBar(Window? hostWindow = null)
    {
        _hostWindow = hostWindow;
        Height = 42;
        Background = Brushes.Transparent;
        VerticalAlignment = VerticalAlignment.Top;

        ColumnDefinitions = new ColumnDefinitions("Auto,Auto,*,Auto");

        var titleStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(14, 0, 16, 0),
            Spacing = 6
        };

        titleStack.Children.Add(new AuroraVectorIcon
        {
            Kind = AuroraIconKind.RomCartridge,
            Size = 18,
            VerticalAlignment = VerticalAlignment.Center
        });

        _titleBrand = new TextBlock
        {
            Text = "STORM GRAFX",
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };

        _versionLabel = new TextBlock
        {
            Text = GrafxLoc.AppVersion,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.SecondaryText,
            VerticalAlignment = VerticalAlignment.Center
        };

        titleStack.Children.Add(_titleBrand);
        titleStack.Children.Add(_versionLabel);
        SetColumn(titleStack, 0);
        Children.Add(titleStack);

        var badgesStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 8
        };

        _coreText = new TextBlock
        {
            Text = "STORM CORE | STORM COMPILER",
            FontSize = 10.5,
            FontWeight = FontWeight.Medium,
            VerticalAlignment = VerticalAlignment.Center
        };
        _corePill = CreateCustomPill(AuroraIconKind.ShaderPrism, _coreText, Color.Parse("#10B981"));
        badgesStack.Children.Add(_corePill);

        _fpsText = new TextBlock
        {
            Text = GrafxLoc.T("StatusReady"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            VerticalAlignment = VerticalAlignment.Center
        };
        _fpsPill = CreateCustomPill(AuroraIconKind.SpeedGauge, _fpsText, Color.Parse("#06B6D4"));
        badgesStack.Children.Add(_fpsPill);

        _themeLabelText = new TextBlock
        {
            Text = AuroraThemeManager.Instance.CurrentTheme.DisplayName,
            FontSize = 10.5,
            FontWeight = FontWeight.Medium,
            VerticalAlignment = VerticalAlignment.Center
        };
        _themePill = CreateCustomPill(AuroraIconKind.ThemePalette, _themeLabelText, Color.Parse("#A855F7"));
        _themePill.Cursor = new Cursor(StandardCursorType.Hand);
        _themePill.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            CycleTheme();
        };
        badgesStack.Children.Add(_themePill);

        SetColumn(badgesStack, 1);
        Children.Add(badgesStack);

        var winControls = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            VerticalAlignment = VerticalAlignment.Stretch
        };

        (_minBtn, _minIcon) = CreateWindowControlButton(AuroraIconKind.WindowMinimize, () =>
        {
            var w = _hostWindow ?? VisualRoot as Window;
            if (w != null) w.WindowState = WindowState.Minimized;
        }, false);
        (_maxBtn, _maxIcon) = CreateWindowControlButton(AuroraIconKind.WindowMaximize, ToggleMaximize, false);
        (_closeBtn, _closeIcon) = CreateWindowControlButton(AuroraIconKind.WindowClose, () =>
        {
            (_hostWindow ?? VisualRoot as Window)?.Close();
        }, true);

        _closeBtn.PointerEntered += (_, _) =>
        {
            _isCloseHovered = true;
            _closeIcon.CustomColorOverride = Brushes.White;
        };
        _closeBtn.PointerExited += (_, _) =>
        {
            _isCloseHovered = false;
            _closeIcon.CustomColorOverride = null;
        };

        winControls.Children.Add(_minBtn);
        winControls.Children.Add(_maxBtn);
        winControls.Children.Add(_closeBtn);
        SetColumn(winControls, 3);
        Children.Add(winControls);

        PointerPressed += OnTitleBarPointerPressed;
        DoubleTapped += OnTitleBarDoubleTapped;

        AttachedToVisualTree += (_, _) =>
        {
            AuroraThemeManager.Instance.ThemeChanged -= OnThemeChanged;
            AuroraThemeManager.Instance.ThemeChanged += OnThemeChanged;
            GrafxLoc.LanguageChanged -= OnLanguageChanged;
            GrafxLoc.LanguageChanged += OnLanguageChanged;
            StormGrafxUiState.Instance.Emulator.FrameCompleted -= OnFrameCompleted;
            StormGrafxUiState.Instance.Emulator.FrameCompleted += OnFrameCompleted;
            StormGrafxUiState.Instance.EmulationStarted -= OnEmulationStarted;
            StormGrafxUiState.Instance.EmulationStarted += OnEmulationStarted;
            StormGrafxUiState.Instance.EmulationStopped -= OnEmulationStopped;
            StormGrafxUiState.Instance.EmulationStopped += OnEmulationStopped;
            StormGrafxUiState.Instance.SettingsSaved -= OnSettingsSaved;
            StormGrafxUiState.Instance.SettingsSaved += OnSettingsSaved;
            ApplyTheme(AuroraThemeManager.Instance.CurrentTheme);
            RefreshEmulationStatus();
        };

        DetachedFromVisualTree += (_, _) =>
        {
            AuroraThemeManager.Instance.ThemeChanged -= OnThemeChanged;
            GrafxLoc.LanguageChanged -= OnLanguageChanged;
            StormGrafxUiState.Instance.Emulator.FrameCompleted -= OnFrameCompleted;
            StormGrafxUiState.Instance.EmulationStarted -= OnEmulationStarted;
            StormGrafxUiState.Instance.EmulationStopped -= OnEmulationStopped;
            StormGrafxUiState.Instance.SettingsSaved -= OnSettingsSaved;
        };

        ApplyTheme(AuroraThemeManager.Instance.CurrentTheme);
        RefreshEmulationStatus();
    }

    public void UpdateMaximizeIcon(bool isMaximized)
    {
        _maxIcon.Kind = isMaximized ? AuroraIconKind.WindowRestore : AuroraIconKind.WindowMaximize;
    }

    private void OnTitleBarPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        if (!e.GetCurrentPoint(this).Properties.IsLeftButtonPressed) return;
        if (IsInteractiveSource(e.Source as Visual)) return;

        if (e.ClickCount >= 2)
        {
            ToggleMaximize();
            e.Handled = true;
        }
        else
        {
            (_hostWindow ?? VisualRoot as Window)?.BeginMoveDrag(e);
        }
    }

    private void OnTitleBarDoubleTapped(object? sender, TappedEventArgs e)
    {
        if (IsInteractiveSource(e.Source as Visual)) return;
        ToggleMaximize();
        e.Handled = true;
    }

    private bool IsInteractiveSource(Visual? source)
    {
        return IsDescendantOrSelf(source, _themePill)
            || IsDescendantOrSelf(source, _minBtn)
            || IsDescendantOrSelf(source, _maxBtn)
            || IsDescendantOrSelf(source, _closeBtn);
    }

    private static bool IsDescendantOrSelf(Visual? node, Visual target)
    {
        while (node != null)
        {
            if (ReferenceEquals(node, target)) return true;
            node = node.GetVisualParent();
        }
        return false;
    }

    private void OnLanguageChanged(string _)
    {
        Dispatcher.UIThread.Post(() =>
        {
            if (_isIdleReady || !StormGrafxUiState.Instance.IsEmulationActive)
            {
                RefreshEmulationStatus();
            }
        });
    }

    private void OnThemeChanged(AuroraThemeDefinition theme)
    {
        Dispatcher.UIThread.Post(() => ApplyTheme(theme));
    }

    private void ApplyTheme(AuroraThemeDefinition theme)
    {
        _themeLabelText.Text = theme.DisplayName;
        _themeLabelText.Foreground = StormThemeBrushes.PrimaryText;
        _coreText.Foreground = StormThemeBrushes.PrimaryText;
        _fpsText.Foreground = theme.IsDark
            ? new SolidColorBrush(Color.Parse("#22D3EE"))
            : new SolidColorBrush(Color.Parse("#0369A1"));
        _titleBrand.Foreground = StormThemeBrushes.Accent;
        _versionLabel.Foreground = StormThemeBrushes.SecondaryText;

        UpdatePillChrome(_corePill, Color.Parse("#10B981"), theme.IsDark);
        UpdatePillChrome(_fpsPill, Color.Parse("#06B6D4"), theme.IsDark);
        UpdatePillChrome(_themePill, Color.Parse("#A855F7"), theme.IsDark);

        var captionHover = new SolidColorBrush(theme.IsDark ? Color.Parse("#22FFFFFF") : Color.Parse("#16000000"));
        var captionPressed = new SolidColorBrush(theme.IsDark ? Color.Parse("#33FFFFFF") : Color.Parse("#24000000"));
        ApplyCaptionButtonBrushes(_minBtn, captionHover, captionPressed);
        ApplyCaptionButtonBrushes(_maxBtn, captionHover, captionPressed);
        ApplyCaptionButtonBrushes(_closeBtn, new SolidColorBrush(Color.Parse("#E81123")), new SolidColorBrush(Color.Parse("#C40E1D")));

        _minIcon.CustomColorOverride = null;
        _maxIcon.CustomColorOverride = null;
        _closeIcon.CustomColorOverride = _isCloseHovered ? Brushes.White : null;
    }

    private static void UpdatePillChrome(Border pill, Color accent, bool isDark)
    {
        pill.Background = new SolidColorBrush(Color.FromArgb(isDark ? (byte)35 : (byte)24, accent.R, accent.G, accent.B));
        pill.BorderBrush = new SolidColorBrush(Color.FromArgb(isDark ? (byte)90 : (byte)115, accent.R, accent.G, accent.B));
    }

    private static void ApplyCaptionButtonBrushes(Button btn, IBrush hover, IBrush pressed)
    {
        btn.Background = Brushes.Transparent;
        btn.Resources["ButtonBackground"] = Brushes.Transparent;
        btn.Resources["ButtonBackgroundPointerOver"] = hover;
        btn.Resources["ButtonBackgroundPressed"] = pressed;
    }

    private void OnEmulationStarted(GrafxRomRecord _)
    {
        Dispatcher.UIThread.Post(RefreshEmulationStatus);
    }

    private void OnEmulationStopped()
    {
        Dispatcher.UIThread.Post(RefreshEmulationStatus);
    }

    private void OnSettingsSaved()
    {
        Dispatcher.UIThread.Post(RefreshEmulationStatus);
    }

    private void OnFrameCompleted(GrafxFrameMetrics metrics)
    {
        long now = Environment.TickCount64;
        long prev = Interlocked.Read(ref _lastFpsPostTickMs);
        if (now - prev < 240) return;
        if (Interlocked.CompareExchange(ref _lastFpsPostTickMs, now, prev) != prev) return;

        Dispatcher.UIThread.Post(() =>
        {
            if (!StormGrafxUiState.Instance.IsEmulationActive) return;
            _isIdleReady = false;
            _fpsText.Text = metrics.MeasuredFps > 0.1 ? $"{metrics.MeasuredFps:0.0} FPS" : "59.9 FPS";
            _coreText.Text = FormatActiveCoreSummary(metrics);
        });
    }

    private void RefreshEmulationStatus()
    {
        if (StormGrafxUiState.Instance.IsEmulationActive)
        {
            _isIdleReady = false;
            var m = StormGrafxUiState.Instance.LastMetrics;
            _fpsText.Text = m.MeasuredFps > 0.1 ? $"{m.MeasuredFps:0.0} FPS" : "59.9 FPS";
            _coreText.Text = string.IsNullOrWhiteSpace(m.ActiveCore)
                ? FormatIdleCoreSummary()
                : FormatActiveCoreSummary(m);
        }
        else
        {
            _isIdleReady = true;
            _fpsText.Text = GrafxLoc.T("StatusReady");
            _coreText.Text = FormatIdleCoreSummary();
        }
    }

    private static string FormatIdleCoreSummary()
    {
        var s = StormGrafxUiState.Instance.Settings;
        string compTag = s.EnableStormCompiler ? $"STORM COMPILER M{Math.Clamp(s.StormCompilerMode, 0, 4)}" : "Interpreter";
        string kbTag = s.NecKeyboardPassThrough ? "KB" : "Pad";
        return $"NEC 13-Sys | {compTag} | {kbTag}";
    }

    private static string FormatActiveCoreSummary(GrafxFrameMetrics metrics)
    {
        var emu = StormGrafxUiState.Instance.Emulator;
        var s = StormGrafxUiState.Instance.Settings;
        string plat = emu.ActivePlatform != StormPlatform.None ? GrafxRomRecord.GetPlatformFullName(emu.ActivePlatform) : "NEC System";
        string coreLabel = "STORM CORE";
        string comp = metrics.CompilerStats.native_jit_active != 0 ? "STORM COMPILER" : (s.EnableStormCompiler ? $"STORM COMPILER C{metrics.CompilerStats.active_mode}" : "INT");
        string kb = emu.ActivePlatform is StormPlatform.Pc6001 or StormPlatform.Pc6601 or StormPlatform.Pc8001
            or StormPlatform.Pc8801 or StormPlatform.Pc9801 or StormPlatform.Pc9821
            ? (s.NecKeyboardPassThrough ? " | KB" : "")
            : "";
        return $"{plat} | {coreLabel} | {metrics.Width}x{metrics.Height} | {comp}{kb}";
    }

    protected override void OnPropertyChanged(AvaloniaPropertyChangedEventArgs change)
    {
        base.OnPropertyChanged(change);
        if (change.Property == BoundsProperty && Bounds.Width > 0)
        {
            _corePill.IsVisible = Bounds.Width >= 780;
        }
    }

    private void ToggleMaximize()
    {
        var w = _hostWindow ?? VisualRoot as Window;
        if (w == null) return;
        w.WindowState = w.WindowState == WindowState.Maximized ? WindowState.Normal : WindowState.Maximized;
    }

    private static void CycleTheme()
    {
        string[] themes =
        [
            AuroraThemeManager.ThemeMidnight,
            AuroraThemeManager.ThemeNight,
            AuroraThemeManager.ThemeDark,
            AuroraThemeManager.ThemeDay,
            AuroraThemeManager.ThemeFantasy,
            AuroraThemeManager.ThemeCyberpunk,
            AuroraThemeManager.ThemeWarhammer40K,
            AuroraThemeManager.ThemeElemental,
            AuroraThemeManager.ThemeMatrix,
            AuroraThemeManager.ThemeGothic,
            AuroraThemeManager.ThemeFlagship
        ];
        int idx = Array.IndexOf(themes, AuroraThemeManager.Instance.CurrentTheme.Id);
        string next = themes[(idx + 1 + themes.Length) % themes.Length];
        AuroraThemeManager.Instance.ApplyTheme(next);
        StormGrafxUiState.Instance.Settings.Theme = next;
        StormGrafxUiState.Instance.SaveSettings();
    }

    private static Border CreateCustomPill(AuroraIconKind icon, Control textControl, Color accent)
    {
        var border = new Border
        {
            Background = new SolidColorBrush(Color.FromArgb(35, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(90, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(12),
            Padding = new Thickness(8, 3),
            VerticalAlignment = VerticalAlignment.Center
        };
        var stack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        stack.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        stack.Children.Add(textControl);
        border.Child = stack;
        return border;
    }

    private static (Button Button, AuroraVectorIcon Icon) CreateWindowControlButton(AuroraIconKind iconKind, Action action, bool isClose)
    {
        var icon = new AuroraVectorIcon { Kind = iconKind, Size = 12 };
        var btn = new Button
        {
            Width = 42,
            Height = 32,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(0),
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            CornerRadius = new CornerRadius(0),
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalContentAlignment = HorizontalAlignment.Center,
            VerticalContentAlignment = VerticalAlignment.Center,
            Content = icon
        };
        btn.PointerEntered += (_, _) =>
        {
            var isDark = AuroraThemeManager.Instance.CurrentTheme.IsDark;
            btn.Background = isClose
                ? new SolidColorBrush(Color.Parse("#E81123"))
                : new SolidColorBrush(isDark ? Color.Parse("#22FFFFFF") : Color.Parse("#16000000"));
        };
        btn.PointerExited += (_, _) => btn.Background = Brushes.Transparent;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            action();
        };
        return (btn, icon);
    }
}
