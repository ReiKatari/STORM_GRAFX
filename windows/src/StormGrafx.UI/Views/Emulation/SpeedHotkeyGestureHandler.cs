// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Interactivity;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using StormGrafx.Core.Localization;

namespace StormGrafx.UI.Views.Emulation;

/// <summary>
/// Unified 3-gesture state machine for Fast-Forward & Rewind hotkeys on Windows (Rule 27):
/// - Single short tap (< 260ms) -> Toggle ON / OFF immediately on release.
/// - Press-and-hold (>= 260ms) -> Momentary active while held, turns OFF on release (never opens wheel).
/// - Fast Double-Tap (2nd down <= 280ms after 1st short tap up) -> Restores pre-tap toggle state
///   cleanly and opens the Circular Speed Radial Wheel.
/// </summary>
public sealed class SpeedHotkeyGestureHandler
{
    public const long HoldThresholdMs = 260;
    public const long DoubleTapWindowMs = 280;

    private readonly Func<bool> _isActive;
    private readonly Action<bool> _onSetActive;
    private readonly Action _onOpenSpeedWheel;

    private bool _isPressed;
    private long _pressDownMs;
    private bool _preTapActiveState;
    private bool _holdActivated;
    private bool _awaitingSecondTap;
    private long _firstTapUpMs;
    private bool _suppressUntilUp;

    public SpeedHotkeyGestureHandler(
        Func<bool> isActive,
        Action<bool> onSetActive,
        Action onOpenSpeedWheel)
    {
        _isActive = isActive;
        _onSetActive = onSetActive;
        _onOpenSpeedWheel = onOpenSpeedWheel;
    }

    public bool OnPressDown(long nowMs)
    {
        _isPressed = true;
        _pressDownMs = nowMs;
        _holdActivated = false;

        if (_awaitingSecondTap && (nowMs - _firstTapUpMs) <= DoubleTapWindowMs)
        {
            _awaitingSecondTap = false;
            _suppressUntilUp = true;
            _onSetActive(_preTapActiveState);
            _onOpenSpeedWheel();
            return false;
        }

        _awaitingSecondTap = false;
        _suppressUntilUp = false;
        _preTapActiveState = _isActive();
        return true;
    }

    public void OnHoldTimerFired(long nowMs)
    {
        if (!_isPressed || _suppressUntilUp || _holdActivated) return;
        if ((nowMs - _pressDownMs) >= HoldThresholdMs)
        {
            _holdActivated = true;
            _awaitingSecondTap = false;
            _onSetActive(true);
        }
    }

    public void OnRelease(long nowMs)
    {
        if (!_isPressed) return;
        _isPressed = false;
        if (_suppressUntilUp)
        {
            _suppressUntilUp = false;
            return;
        }
        if (_holdActivated || (nowMs - _pressDownMs) >= HoldThresholdMs)
        {
            _holdActivated = false;
            _awaitingSecondTap = false;
            _onSetActive(false);
            return;
        }

        bool next = !_preTapActiveState;
        _onSetActive(next);
        _awaitingSecondTap = true;
        _firstTapUpMs = nowMs;
    }

    public void OnCancel()
    {
        bool wasHold = _holdActivated;
        _isPressed = false;
        _holdActivated = false;
        _suppressUntilUp = false;
        if (wasHold)
        {
            _onSetActive(false);
        }
    }

    public static void AttachToButton(
        Button button,
        SpeedHotkeyGestureHandler handler)
    {
        DispatcherTimer? holdTimer = null;

        void StopTimer()
        {
            if (holdTimer != null)
            {
                holdTimer.Stop();
                holdTimer = null;
            }
        }

        button.AddHandler(InputElement.PointerPressedEvent, (_, e) =>
        {
            if (!button.IsEnabled) return;
            if (!e.GetCurrentPoint(button).Properties.IsLeftButtonPressed) return;
            StopTimer();
            long now = Environment.TickCount64;
            if (handler.OnPressDown(now))
            {
                holdTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(HoldThresholdMs) };
                holdTimer.Tick += (_, _) =>
                {
                    StopTimer();
                    handler.OnHoldTimerFired(Environment.TickCount64);
                };
                holdTimer.Start();
            }
        }, RoutingStrategies.Tunnel);

        button.AddHandler(InputElement.PointerReleasedEvent, (_, _) =>
        {
            StopTimer();
            handler.OnRelease(Environment.TickCount64);
        }, RoutingStrategies.Tunnel);

        button.PointerCaptureLost += (_, _) =>
        {
            StopTimer();
            handler.OnCancel();
        };
    }
}

/// <summary>
/// Circular Radial Speed Wheel overlay for Fast-Forward (1.5x..8x / MAX) and Rewind (0.5x..4x).
/// </summary>
public sealed class StormSpeedRadialWheelOverlay : Grid
{
    public static readonly (float Value, string Label)[] FastForwardOptions =
    [
        (1.5f, "1.5x"),
        (2.0f, "2x"),
        (3.0f, "3x"),
        (4.0f, "4x"),
        (8.0f, "8x"),
        (0.0f, "MAX"),
    ];

    public static readonly (float Value, string Label)[] RewindOptions =
    [
        (0.5f, "0.5x"),
        (1.0f, "1x"),
        (1.5f, "1.5x"),
        (2.0f, "2x"),
        (3.0f, "3x"),
        (4.0f, "4x"),
    ];

    private readonly Canvas _wheelCanvas;

    public StormSpeedRadialWheelOverlay()
    {
        IsVisible = false;
        Background = new SolidColorBrush(Color.FromArgb(115, 4, 7, 15));
        _wheelCanvas = new Canvas { HorizontalAlignment = HorizontalAlignment.Stretch, VerticalAlignment = VerticalAlignment.Stretch };
        Children.Add(_wheelCanvas);

        PointerPressed += (_, e) =>
        {
            if (e.Source == this || e.Source == _wheelCanvas)
            {
                IsVisible = false;
                e.Handled = true;
            }
        };
    }

    public void Show(
        bool isRewind,
        Point anchor,
        double containerW,
        double containerH,
        float currentSpeed,
        Action<float> onSelectSpeed)
    {
        _wheelCanvas.Children.Clear();
        double w = Math.Max(280.0, containerW);
        double h = Math.Max(280.0, containerH);
        const double wheelRadius = 92.0;
        const double nodeSize = 46.0;
        const double centerSize = 70.0;
        double pad = wheelRadius + nodeSize * 0.5 + 14.0;
        double cx = Math.Clamp(anchor.X, pad, Math.Max(pad, w - pad));
        double cy = Math.Clamp(anchor.Y, pad, Math.Max(pad, h - pad));

        Color accent = isRewind ? Color.Parse("#38BDF8") : Color.Parse("#F59E0B");
        var options = isRewind ? RewindOptions : FastForwardOptions;
        string title = GrafxLoc.T(isRewind ? "HudRewindBtn" : "SetFastForwardLabel").TrimEnd(':');

        var ring = new Border
        {
            Width = wheelRadius * 2.0 + nodeSize,
            Height = wheelRadius * 2.0 + nodeSize,
            CornerRadius = new CornerRadius((wheelRadius * 2.0 + nodeSize) * 0.5),
            Background = new SolidColorBrush(Color.FromArgb(228, 10, 14, 26)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(120, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1.5),
        };
        Canvas.SetLeft(ring, cx - ring.Width * 0.5);
        Canvas.SetTop(ring, cy - ring.Height * 0.5);
        _wheelCanvas.Children.Add(ring);

        var centerHub = new Border
        {
            Width = centerSize,
            Height = centerSize,
            CornerRadius = new CornerRadius(centerSize * 0.5),
            Background = new SolidColorBrush(Color.FromArgb(245, 18, 24, 42)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1.5),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock
            {
                Text = title,
                FontSize = 9.5,
                FontWeight = FontWeight.Bold,
                Foreground = Brushes.White,
                TextAlignment = TextAlignment.Center,
                TextTrimming = TextTrimming.CharacterEllipsis,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center,
                MaxWidth = centerSize - 10,
            }
        };
        centerHub.PointerPressed += (_, e) =>
        {
            IsVisible = false;
            e.Handled = true;
        };
        Canvas.SetLeft(centerHub, cx - centerSize * 0.5);
        Canvas.SetTop(centerHub, cy - centerSize * 0.5);
        _wheelCanvas.Children.Add(centerHub);

        for (int i = 0; i < options.Length; i++)
        {
            var (val, label) = options[i];
            double angle = -Math.PI / 2.0 + (2.0 * Math.PI * i / options.Length);
            double nx = cx + wheelRadius * Math.Cos(angle);
            double ny = cy + wheelRadius * Math.Sin(angle);
            bool selected = !isRewind && val <= 0f
                ? (currentSpeed <= 0f || currentSpeed >= 12f)
                : Math.Abs(currentSpeed - val) < (isRewind ? 0.12f : 0.25f);

            var node = new Border
            {
                Width = nodeSize,
                Height = nodeSize,
                CornerRadius = new CornerRadius(nodeSize * 0.5),
                Background = new SolidColorBrush(selected ? accent : Color.FromArgb(242, 24, 32, 54)),
                BorderBrush = new SolidColorBrush(selected ? Colors.White : Color.FromArgb(145, accent.R, accent.G, accent.B)),
                BorderThickness = new Thickness(selected ? 2 : 1.2),
                Cursor = new Cursor(StandardCursorType.Hand),
                Child = new TextBlock
                {
                    Text = label,
                    FontSize = label.Length >= 4 ? 10 : 11.5,
                    FontWeight = FontWeight.ExtraBold,
                    Foreground = new SolidColorBrush(selected ? Color.Parse("#060912") : Colors.White),
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center,
                }
            };
            node.PointerPressed += (_, e) =>
            {
                onSelectSpeed(val);
                IsVisible = false;
                e.Handled = true;
            };
            Canvas.SetLeft(node, nx - nodeSize * 0.5);
            Canvas.SetTop(node, ny - nodeSize * 0.5);
            _wheelCanvas.Children.Add(node);
        }

        IsVisible = true;
    }
}
