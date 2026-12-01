// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormGrafx.Core.Engine;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Configuration;
using StormGrafx.UI.Common;

namespace StormGrafx.UI.Views.StatusBar;

public class StormStatusBar : Border
{
    private readonly TextBlock _countText;
    private readonly TextBlock _audioText;
    private readonly TextBlock _hardwareText;
    private readonly TextBlock _statusText;
    private readonly TextBlock _clockText;
    private readonly DispatcherTimer _timer;
    private long _lastMetricsPostTickMs;
    private long _notificationUntilTickMs;

    public StormStatusBar()
    {
        Height = 28;
        BorderThickness = new Thickness(0, 1, 0, 0);
        Padding = new Thickness(14, 0);

        var grid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto") };

        var leftStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        leftStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.LibraryGrid, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _countText = new TextBlock { Text = GrafxLoc.FormatGamesCount(0), FontSize = 11, VerticalAlignment = VerticalAlignment.Center };
        leftStack.Children.Add(_countText);
        grid.Children.Add(leftStack);

        var midStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 16,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };

        var audioRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4 };
        audioRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.AudioWaveDsp, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _audioText = new TextBlock { Text = GrafxLoc.T("StatusAudioDsp"), FontSize = 10.5, VerticalAlignment = VerticalAlignment.Center };
        audioRow.Children.Add(_audioText);
        midStack.Children.Add(audioRow);

        var hwRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4 };
        hwRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.SettingsCore, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _hardwareText = new TextBlock { Text = BuildHardwareIndicatorText(), FontSize = 10.5, VerticalAlignment = VerticalAlignment.Center };
        hwRow.Children.Add(_hardwareText);
        midStack.Children.Add(hwRow);

        var msgRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4 };
        msgRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ShieldVerified, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        _statusText = new TextBlock { Text = GrafxLoc.T("StatusCoresReady"), FontSize = 10.5, VerticalAlignment = VerticalAlignment.Center };
        msgRow.Children.Add(_statusText);
        midStack.Children.Add(msgRow);

        grid.Children.Add(midStack);
        Grid.SetColumn(midStack, 1);

        _clockText = new TextBlock
        {
            Text = $"{DateTime.Now:dd.MM.yyyy HH:mm}",
            FontSize = 11,
            VerticalAlignment = VerticalAlignment.Center
        };
        grid.Children.Add(_clockText);
        Grid.SetColumn(_clockText, 2);

        Child = grid;

        _timer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(1) };
        _timer.Tick += (_, _) => _clockText.Text = $"{DateTime.Now:dd.MM.yyyy HH:mm}";
        _timer.Start();

        StormGrafxUiState.Instance.Library.LibraryChanged += UpdateCount;
        StormGrafxUiState.Instance.FilterChanged += UpdateCount;
        StormGrafxUiState.Instance.StatusNotification += msg =>
        {
            if (!string.IsNullOrWhiteSpace(msg))
            {
                Dispatcher.UIThread.Post(() =>
                {
                    _notificationUntilTickMs = Environment.TickCount64 + 4000;
                    _statusText.Text = msg;
                    DispatcherTimer.RunOnce(() =>
                    {
                        if (Environment.TickCount64 >= _notificationUntilTickMs)
                        {
                            ResetIdleStatusText();
                        }
                    }, TimeSpan.FromSeconds(4));
                });
            }
        };

        AttachedToVisualTree += (_, _) =>
        {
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
            StormGrafxUiState.Instance.RomSelected -= OnRomSelected;
            StormGrafxUiState.Instance.RomSelected += OnRomSelected;
            ApplyLocalization();
        };

        DetachedFromVisualTree += (_, _) =>
        {
            GrafxLoc.LanguageChanged -= OnLanguageChanged;
            StormGrafxUiState.Instance.Emulator.FrameCompleted -= OnFrameCompleted;
            StormGrafxUiState.Instance.EmulationStarted -= OnEmulationStarted;
            StormGrafxUiState.Instance.EmulationStopped -= OnEmulationStopped;
            StormGrafxUiState.Instance.SettingsSaved -= OnSettingsSaved;
            StormGrafxUiState.Instance.RomSelected -= OnRomSelected;
        };

        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.ChromeSurface;
            BorderBrush = StormThemeBrushes.SubtleBorder;
            _countText.Foreground = StormThemeBrushes.BodyText;
            _audioText.Foreground = StormThemeBrushes.IsDark
                ? StormThemeBrushes.Accent
                : new SolidColorBrush(Color.Parse("#0369A1"));
            _hardwareText.Foreground = StormThemeBrushes.SecondaryText;
            _statusText.Foreground = StormThemeBrushes.IsDark
                ? StormThemeBrushes.AccentSecondary
                : StormThemeBrushes.PrimaryText;
            _clockText.Foreground = StormThemeBrushes.SecondaryText;
        });

        UpdateCount();
    }

    private void OnSettingsSaved() => Dispatcher.UIThread.Post(RefreshHardwareIndicator);
    private void OnRomSelected(GrafxRomRecord? _) => Dispatcher.UIThread.Post(RefreshHardwareIndicator);

    private void RefreshHardwareIndicator()
    {
        _hardwareText.Text = BuildHardwareIndicatorText();
    }

    private static string BuildHardwareIndicatorText()
    {
        var state = StormGrafxUiState.Instance;
        var s = state.Settings;
        var plat = state.IsEmulationActive && state.Emulator.ActivePlatform != StormPlatform.None
            ? state.Emulator.ActivePlatform
            : (state.SelectedRom?.Platform ?? StormPlatform.Tg16);
        var bios = BiosInspection.InspectSystem(plat, s.BiosDirectoryPath);
        string biosTag = bios.LaunchBlocked
            ? "BIOS!"
            : (bios.Policy == BiosPolicy.NotRequired ? "BIOS: N/A" : "BIOS: OK");
        string compTag = s.EnableStormCompiler ? $"JIT M{Math.Clamp(s.StormCompilerMode, 0, 3)}" : "INT";
        string kbTag = s.NecKeyboardPassThrough ? "KB: ON" : "KB: OFF";
        return $"{GrafxRomRecord.GetPlatformShortLabel(plat)} | {biosTag} | {compTag} | {kbTag}";
    }

    private void OnEmulationStarted(GrafxRomRecord _)
    {
        Dispatcher.UIThread.Post(() =>
        {
            RefreshHardwareIndicator();
            ResetIdleStatusText();
        });
    }

    private void OnEmulationStopped()
    {
        Dispatcher.UIThread.Post(() =>
        {
            RefreshHardwareIndicator();
            ResetIdleStatusText();
        });
    }

    private void OnFrameCompleted(GrafxFrameMetrics metrics)
    {
        if (Environment.TickCount64 < _notificationUntilTickMs) return;
        long now = Environment.TickCount64;
        long prev = Interlocked.Read(ref _lastMetricsPostTickMs);
        if (now - prev < 240) return;
        if (Interlocked.CompareExchange(ref _lastMetricsPostTickMs, now, prev) != prev) return;

        Dispatcher.UIThread.Post(() =>
        {
            if (!StormGrafxUiState.Instance.IsEmulationActive || Environment.TickCount64 < _notificationUntilTickMs) return;
            _statusText.Text = GrafxLoc.Format("StatusMetricsFmt", metrics.ActiveCore, metrics.MeasuredFps, metrics.FrameTimeMs);
        });
    }

    private void OnLanguageChanged(string _) => ApplyLocalization();

    private void ApplyLocalization()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        UpdateCount();
        _audioText.Text = GrafxLoc.T("StatusAudioDsp");
        if (Environment.TickCount64 >= _notificationUntilTickMs)
        {
            ResetIdleStatusText();
        }
    }

    private void ResetIdleStatusText()
    {
        if (StormGrafxUiState.Instance.IsEmulationActive)
        {
            var m = StormGrafxUiState.Instance.LastMetrics;
            if (!string.IsNullOrWhiteSpace(m.ActiveCore))
            {
                _statusText.Text = GrafxLoc.Format("StatusMetricsFmt", m.ActiveCore, m.MeasuredFps, m.FrameTimeMs);
                return;
            }
        }
        _statusText.Text = GrafxLoc.T("StatusCoresReady");
    }

    private void UpdateCount()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(UpdateCount);
            return;
        }
        int count = StormGrafxUiState.Instance.GetFilteredRoms().Count;
        _countText.Text = GrafxLoc.FormatGamesCount(count);
    }
}
