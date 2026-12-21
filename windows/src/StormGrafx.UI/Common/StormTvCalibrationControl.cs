// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform;
using Avalonia.Rendering.SceneGraph;
using Avalonia.Skia;
using Avalonia.Threading;
using StormGrafx.Core.Localization;
using SkiaSharp;

namespace StormGrafx.UI.Common;

public enum StormTvCalibrationMode
{
    Off = 0,
    WhiteSnow = 1,
    Ueit = 2,
    Tit0249 = 3,
    Smpte = 4,
    Pm5544 = 5,
    Ebu = 6,
    Fubk = 7,
    IndianHead = 8,
}

public static class StormTvCalibrationModeHelper
{
    public static readonly StormTvCalibrationMode[] AllModes =
    [
        StormTvCalibrationMode.Off,
        StormTvCalibrationMode.WhiteSnow,
        StormTvCalibrationMode.Ueit,
        StormTvCalibrationMode.Tit0249,
        StormTvCalibrationMode.Smpte,
        StormTvCalibrationMode.Pm5544,
        StormTvCalibrationMode.Ebu,
        StormTvCalibrationMode.Fubk,
        StormTvCalibrationMode.IndianHead,
    ];

    public static readonly StormTvCalibrationMode[] ViewerModes =
    [
        StormTvCalibrationMode.WhiteSnow,
        StormTvCalibrationMode.Ueit,
        StormTvCalibrationMode.Tit0249,
        StormTvCalibrationMode.Smpte,
        StormTvCalibrationMode.Pm5544,
        StormTvCalibrationMode.Ebu,
        StormTvCalibrationMode.Fubk,
        StormTvCalibrationMode.IndianHead,
    ];

    public static string ToId(StormTvCalibrationMode mode) => mode switch
    {
        StormTvCalibrationMode.WhiteSnow => "white_snow",
        StormTvCalibrationMode.Ueit => "ueit",
        StormTvCalibrationMode.Tit0249 => "tit_0249",
        StormTvCalibrationMode.Smpte => "smpte",
        StormTvCalibrationMode.Pm5544 => "pm5544",
        StormTvCalibrationMode.Ebu => "ebu",
        StormTvCalibrationMode.Fubk => "fubk",
        StormTvCalibrationMode.IndianHead => "indian_head",
        _ => "off",
    };

    public static StormTvCalibrationMode FromId(string? id) => (id ?? string.Empty).Trim().ToLowerInvariant() switch
    {
        "white_snow" => StormTvCalibrationMode.WhiteSnow,
        "ueit" => StormTvCalibrationMode.Ueit,
        "tit_0249" => StormTvCalibrationMode.Tit0249,
        "smpte" => StormTvCalibrationMode.Smpte,
        "pm5544" => StormTvCalibrationMode.Pm5544,
        "ebu" => StormTvCalibrationMode.Ebu,
        "fubk" => StormTvCalibrationMode.Fubk,
        "indian_head" => StormTvCalibrationMode.IndianHead,
        _ => StormTvCalibrationMode.Off,
    };

    public static string GetDisplayName(StormTvCalibrationMode mode, bool isRussian) => mode switch
    {
        StormTvCalibrationMode.Off => GrafxLoc.T("TvCalibOff"),
        StormTvCalibrationMode.WhiteSnow => GrafxLoc.T("TvModeSnow"),
        StormTvCalibrationMode.Ueit => GrafxLoc.T("TvModeUeit"),
        StormTvCalibrationMode.Tit0249 => GrafxLoc.T("TvModeTit0249"),
        StormTvCalibrationMode.Smpte => "SMPTE RP 219",
        StormTvCalibrationMode.Pm5544 => "Philips PM5544",
        StormTvCalibrationMode.Ebu => GrafxLoc.T("TvModeEbu"),
        StormTvCalibrationMode.Fubk => "Telefunken FuBK",
        StormTvCalibrationMode.IndianHead => GrafxLoc.T("TvModeIndianHead"),
        _ => GrafxLoc.T("TvCalibOff"),
    };
}

/// <summary>
/// Live SkiaSharp TV calibration &amp; authentic test card renderer (E302 + E307).
/// Supports background mode (0.52 dark / 0.38 light opacity) and fullscreen viewer mode.
/// </summary>
public sealed class StormTvCalibrationControl : Control
{
    private const string IndianHeadAssetUri = "avares://StormGrafx.UI/Assets/tv_card_indian_head.png";

    private static readonly object s_imgLock = new();
    private static SKBitmap? s_indianHeadBitmap;
    private static bool s_indianHeadTried;

    private StormTvCalibrationMode _mode = StormTvCalibrationMode.Off;
    private bool _backgroundMode;
    private bool _isDarkTheme = true;
    private uint _snowSeed = 0x51A92F3Du;
    private DispatcherTimer? _snowTimer;

    public StormTvCalibrationControl()
    {
        IsHitTestVisible = false;
        ClipToBounds = true;
    }

    public StormTvCalibrationMode Mode
    {
        get => _mode;
        set
        {
            if (_mode == value) return;
            _mode = value;
            UpdateTimer();
            InvalidateVisual();
        }
    }

    public bool BackgroundMode
    {
        get => _backgroundMode;
        set
        {
            if (_backgroundMode == value) return;
            _backgroundMode = value;
            InvalidateVisual();
        }
    }

    public bool IsDarkTheme
    {
        get => _isDarkTheme;
        set
        {
            if (_isDarkTheme == value) return;
            _isDarkTheme = value;
            InvalidateVisual();
        }
    }

    public void ApplyState(string? modeId, bool enabled, bool isDarkTheme)
    {
        _mode = enabled ? StormTvCalibrationModeHelper.FromId(modeId) : StormTvCalibrationMode.Off;
        _backgroundMode = true;
        _isDarkTheme = isDarkTheme;
        IsVisible = _mode != StormTvCalibrationMode.Off;
        UpdateTimer();
        InvalidateVisual();
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        StopTimer();
        base.OnDetachedFromVisualTree(e);
    }

    private void UpdateTimer()
    {
        if (_mode == StormTvCalibrationMode.WhiteSnow && IsVisible)
        {
            if (_snowTimer == null)
            {
                _snowTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(55) };
                _snowTimer.Tick += (_, _) =>
                {
                    _snowSeed = _snowSeed * 1664525u + 1013904223u;
                    InvalidateVisual();
                };
            }
            if (!_snowTimer.IsEnabled) _snowTimer.Start();
        }
        else
        {
            StopTimer();
        }
    }

    private void StopTimer()
    {
        if (_snowTimer != null && _snowTimer.IsEnabled)
        {
            _snowTimer.Stop();
        }
    }

    public override void Render(DrawingContext context)
    {
        base.Render(context);
        if (_mode == StormTvCalibrationMode.Off || Bounds.Width <= 1 || Bounds.Height <= 1) return;

        float opacity = _backgroundMode ? (_isDarkTheme ? 0.52f : 0.38f) : 1.0f;
        float scrimAlpha = _backgroundMode ? (_isDarkTheme ? 0.22f : 0.30f) : 0.0f;
        context.Custom(new TvCardDrawOp(new Rect(Bounds.Size), _mode, opacity, scrimAlpha, _isDarkTheme, _snowSeed));
    }

    private static SKBitmap? LoadIndianHeadBitmap()
    {
        lock (s_imgLock)
        {
            if (s_indianHeadTried) return s_indianHeadBitmap;
            s_indianHeadTried = true;
            try
            {
                using var stream = AssetLoader.Open(new Uri(IndianHeadAssetUri));
                s_indianHeadBitmap = SKBitmap.Decode(stream);
            }
            catch
            {
                s_indianHeadBitmap = null;
            }
            return s_indianHeadBitmap;
        }
    }

    private sealed class TvCardDrawOp : ICustomDrawOperation
    {
        private readonly Rect _bounds;
        private readonly StormTvCalibrationMode _mode;
        private readonly float _opacity;
        private readonly float _scrimAlpha;
        private readonly bool _isDark;
        private readonly uint _seed;

        public TvCardDrawOp(Rect bounds, StormTvCalibrationMode mode, float opacity, float scrimAlpha, bool isDark, uint seed)
        {
            _bounds = bounds;
            _mode = mode;
            _opacity = opacity;
            _scrimAlpha = scrimAlpha;
            _isDark = isDark;
            _seed = seed;
        }

        public Rect Bounds => _bounds;
        public void Dispose() { }
        public bool Equals(ICustomDrawOperation? other) => false;
        public bool HitTest(Point p) => false;

        public void Render(ImmediateDrawingContext context)
        {
            var leaseFeature = context.TryGetFeature<ISkiaSharpApiLeaseFeature>();
            if (leaseFeature == null) return;
            using var lease = leaseFeature.Lease();
            var canvas = lease.SkCanvas;
            float w = (float)_bounds.Width;
            float h = (float)_bounds.Height;
            if (w <= 1f || h <= 1f) return;

            canvas.Save();
            if (_opacity < 0.999f)
            {
                using var layerPaint = new SKPaint { Color = new SKColor(255, 255, 255, (byte)Math.Clamp((int)(_opacity * 255f), 0, 255)) };
                canvas.SaveLayer(new SKRect(0, 0, w, h), layerPaint);
            }

            if (_mode == StormTvCalibrationMode.WhiteSnow)
            {
                DrawWhiteSnow(canvas, w, h, _seed);
            }
            else
            {
                using var bgPaint = new SKPaint { Color = new SKColor(12, 12, 16) };
                canvas.DrawRect(0, 0, w, h, bgPaint);

                // Aspect-correct 4:3 broadcast frame
                float targetAspect = 4f / 3f;
                float fw = w;
                float fh = fw / targetAspect;
                if (fh > h)
                {
                    fh = h;
                    fw = fh * targetAspect;
                }
                float ox = (w - fw) * 0.5f;
                float oy = (h - fh) * 0.5f;
                var frame = new SKRect(ox, oy, ox + fw, oy + fh);

                canvas.Save();
                canvas.ClipRect(frame);
                switch (_mode)
                {
                    case StormTvCalibrationMode.Ueit: DrawUeit(canvas, frame); break;
                    case StormTvCalibrationMode.Tit0249: DrawTit0249(canvas, frame); break;
                    case StormTvCalibrationMode.Smpte: DrawSmpte(canvas, frame); break;
                    case StormTvCalibrationMode.Pm5544: DrawPm5544(canvas, frame); break;
                    case StormTvCalibrationMode.Ebu: DrawEbu(canvas, frame); break;
                    case StormTvCalibrationMode.Fubk: DrawFubk(canvas, frame); break;
                    case StormTvCalibrationMode.IndianHead: DrawIndianHead(canvas, frame); break;
                }
                canvas.Restore();
            }

            if (_opacity < 0.999f)
            {
                canvas.Restore();
            }
            if (_scrimAlpha > 0.001f)
            {
                byte a = (byte)Math.Clamp((int)(_scrimAlpha * 255f), 0, 255);
                using var scrim = new SKPaint { Color = _isDark ? new SKColor(6, 9, 16, a) : new SKColor(246, 248, 252, a) };
                canvas.DrawRect(0, 0, w, h, scrim);
            }
            canvas.Restore();
        }
    }

    private static void DrawWhiteSnow(SKCanvas c, float w, float h, uint seed)
    {
        const int nw = 240;
        const int nh = 135;
        var pixels = new uint[nw * nh];
        uint state = seed == 0 ? 1u : seed;
        for (int i = 0; i < pixels.Length; i++)
        {
            state ^= state << 13;
            state ^= state >> 17;
            state ^= state << 5;
            uint v = state & 0xFFu;
            uint g = v;
            uint r = Math.Min(255u, v + 2u);
            uint b = v > 2u ? v - 2u : 0u;
            pixels[i] = 0xFF000000u | (r << 16) | (g << 8) | b;
        }
        using var bmp = new SKBitmap(nw, nh, SKColorType.Bgra8888, SKAlphaType.Opaque);
        unsafe
        {
            fixed (uint* src = pixels)
            {
                Buffer.MemoryCopy(src, (void*)bmp.GetPixels(), pixels.Length * 4L, pixels.Length * 4L);
            }
        }
        using var p = new SKPaint();
        c.DrawBitmap(bmp, new SKRect(0, 0, w, h), p);
        using var scan = new SKPaint { Color = new SKColor(0, 0, 0, 38) };
        for (float y = 0; y < h; y += 3f)
        {
            c.DrawRect(0, y, w, 1f, scan);
        }
    }

    private static void DrawEbu(SKCanvas c, SKRect f)
    {
        SKColor[] bars =
        [
            new(255, 255, 255), new(255, 255, 0), new(0, 255, 255), new(0, 255, 0),
            new(255, 0, 255), new(255, 0, 0), new(0, 0, 255), new(0, 0, 0),
        ];
        float bw = f.Width / bars.Length;
        using var p = new SKPaint();
        for (int i = 0; i < bars.Length; i++)
        {
            p.Color = bars[i];
            c.DrawRect(f.Left + i * bw, f.Top, bw + 1f, f.Height, p);
        }
    }

    private static void DrawSmpte(SKCanvas c, SKRect f)
    {
        SKColor[] top =
        [
            new(192, 192, 192), new(192, 192, 0), new(0, 192, 192), new(0, 192, 0),
            new(192, 0, 192), new(192, 0, 0), new(0, 0, 192),
        ];
        SKColor[] mid =
        [
            new(0, 0, 192), new(19, 19, 19), new(192, 0, 192), new(19, 19, 19),
            new(0, 192, 192), new(19, 19, 19), new(192, 192, 192),
        ];
        float h1 = f.Height * 0.67f;
        float h2 = f.Height * 0.08f;
        float y2 = f.Top + h1;
        float y3 = y2 + h2;
        float h3 = f.Bottom - y3;
        float bw = f.Width / 7f;
        using var p = new SKPaint();
        for (int i = 0; i < 7; i++)
        {
            p.Color = top[i];
            c.DrawRect(f.Left + i * bw, f.Top, bw + 1f, h1 + 1f, p);
            p.Color = mid[i];
            c.DrawRect(f.Left + i * bw, y2, bw + 1f, h2 + 1f, p);
        }
        p.Color = new(0, 33, 76); c.DrawRect(f.Left, y3, f.Width * (1.25f / 7f), h3, p);
        p.Color = new(255, 255, 255); c.DrawRect(f.Left + f.Width * (1.25f / 7f), y3, f.Width * (1.25f / 7f), h3, p);
        p.Color = new(50, 0, 106); c.DrawRect(f.Left + f.Width * (2.5f / 7f), y3, f.Width * (1.25f / 7f), h3, p);
        p.Color = new(19, 19, 19); c.DrawRect(f.Left + f.Width * (3.75f / 7f), y3, f.Width * (3.25f / 7f), h3, p);
    }

    private static void DrawGrid(SKCanvas c, SKRect f, SKColor bg, SKColor line, int cols, int rows)
    {
        using var p = new SKPaint { Color = bg };
        c.DrawRect(f, p);
        p.Color = line;
        p.StrokeWidth = Math.Max(1f, f.Height * 0.004f);
        float dx = f.Width / cols;
        float dy = f.Height / rows;
        for (int i = 0; i <= cols; i++) c.DrawLine(f.Left + i * dx, f.Top, f.Left + i * dx, f.Bottom, p);
        for (int j = 0; j <= rows; j++) c.DrawLine(f.Left, f.Top + j * dy, f.Right, f.Top + j * dy, p);
    }

    private static void DrawUeit(SKCanvas c, SKRect f)
    {
        DrawGrid(c, f, new(112, 112, 112), new(240, 240, 240), 16, 12);
        float cx = f.MidX;
        float cy = f.MidY;
        float r = Math.Min(f.Width, f.Height) * 0.42f;
        using var p = new SKPaint { IsAntialias = true };
        c.Save();
        var circle = new SKPath();
        circle.AddCircle(cx, cy, r);
        c.ClipPath(circle);

        // Top color bars (75% light gray first bar)
        SKColor[] bars =
        [
            new(191, 191, 191), new(191, 191, 0), new(0, 191, 191), new(0, 191, 0),
            new(191, 0, 191), new(191, 0, 0), new(0, 0, 191), new(16, 16, 16),
        ];
        float by = cy - r * 0.62f;
        float bh = r * 0.42f;
        float bw = (r * 2f) / bars.Length;
        for (int i = 0; i < bars.Length; i++)
        {
            p.Color = bars[i];
            c.DrawRect(cx - r + i * bw, by, bw + 1f, bh, p);
        }
        // Center white cross & multiburst
        p.Color = new(24, 24, 24);
        c.DrawRect(cx - r, cy - r * 0.20f, r * 2f, r * 0.40f, p);
        p.Color = new(235, 235, 235);
        p.StrokeWidth = Math.Max(1.5f, r * 0.015f);
        c.DrawLine(cx - r, cy, cx + r, cy, p);
        c.DrawLine(cx, cy - r * 0.20f, cx, cy + r * 0.20f, p);
        // Grayscale strip
        float gy = cy + r * 0.20f;
        float gh = r * 0.28f;
        for (int i = 0; i < 6; i++)
        {
            byte g = (byte)(20 + i * 44);
            p.Color = new(g, g, g);
            c.DrawRect(cx - r + i * (r * 2f / 6f), gy, r * 2f / 6f + 1f, gh, p);
        }
        // Bottom dark blocks
        p.Color = new(30, 30, 30);
        c.DrawRect(cx - r, gy + gh, r * 2f, r * 0.52f, p);
        p.Color = new(215, 215, 215);
        c.DrawRect(cx - r * 0.28f, gy + gh + r * 0.08f, r * 0.56f, r * 0.22f, p);
        c.Restore();

        p.Style = SKPaintStyle.Stroke;
        p.Color = new(245, 245, 245);
        p.StrokeWidth = Math.Max(2f, r * 0.018f);
        c.DrawCircle(cx, cy, r, p);
    }

    private static void DrawTit0249(SKCanvas c, SKRect f)
    {
        DrawGrid(c, f, new(128, 128, 128), new(230, 230, 230), 16, 12);
        float cx = f.MidX;
        float cy = f.MidY;
        float r = f.Height * 0.44f;
        using var p = new SKPaint { IsAntialias = true };
        using var font = new SKFont(SKTypeface.Default, Math.Max(10f, f.Height * 0.042f));

        // 4 corner white circles
        float cr = f.Height * 0.118f;
        (float rx, float ry)[] corners = [(0.140f, 0.152f), (0.860f, 0.152f), (0.140f, 0.848f), (0.860f, 0.848f)];
        foreach (var (rx, ry) in corners)
        {
            p.Style = SKPaintStyle.Fill;
            p.Color = SKColors.White;
            c.DrawCircle(f.Left + f.Width * rx, f.Top + f.Height * ry, cr, p);
            p.Style = SKPaintStyle.Stroke;
            p.Color = SKColors.Black;
            p.StrokeWidth = Math.Max(1.5f, f.Height * 0.005f);
            c.DrawCircle(f.Left + f.Width * rx, f.Top + f.Height * ry, cr * 0.6f, p);
        }

        // Main central circle
        p.Style = SKPaintStyle.Fill;
        p.Color = new(240, 240, 240);
        c.DrawCircle(cx, cy, r, p);
        c.Save();
        var path = new SKPath();
        path.AddCircle(cx, cy, r);
        c.ClipPath(path);
        // Grayscale steps
        float gsY = cy - r * 0.45f;
        for (int i = 0; i < 6; i++)
        {
            byte v = (byte)(25 + i * 42);
            p.Color = new(v, v, v);
            c.DrawRect(cx - r * 0.72f + i * (r * 0.24f), gsY, r * 0.24f + 1f, r * 0.22f, p);
        }
        // Multiburst bars
        p.Color = SKColors.Black;
        for (int i = 0; i < 24; i += 2)
        {
            float bx = cx - r * 0.68f + i * (r * 0.056f);
            c.DrawRect(bx, cy + r * 0.10f, r * 0.028f, r * 0.34f, p);
        }
        p.Color = SKColors.Black;
        c.DrawText("\u0422\u0430\u0431\u043B\u0438\u0446\u0430 0249 \u0431\u0438\u0441", cx, cy + r * 0.01f, SKTextAlign.Center, font, p);
        c.Restore();

        p.Style = SKPaintStyle.Stroke;
        p.Color = SKColors.Black;
        p.StrokeWidth = Math.Max(2f, f.Height * 0.007f);
        c.DrawCircle(cx, cy, r, p);

        // Border labels 2..7 and Б,В,Г,Д clearly visible
        p.Style = SKPaintStyle.Fill;
        p.Color = SKColors.Black;
        using var lblFont = new SKFont(SKTypeface.Default, Math.Max(9f, f.Height * 0.036f));
        string[] nums = ["2", "3", "4", "5", "6", "7"];
        for (int i = 0; i < nums.Length; i++)
        {
            float x = f.Left + f.Width * (0.25f + i * 0.10f);
            c.DrawText(nums[i], x, f.Top + f.Height * 0.055f, SKTextAlign.Center, lblFont, p);
            c.DrawText(nums[i], x, f.Bottom - f.Height * 0.025f, SKTextAlign.Center, lblFont, p);
        }
        string[] lets = ["\u0411", "\u0412", "\u0413", "\u0414"];
        for (int i = 0; i < lets.Length; i++)
        {
            float y = f.Top + f.Height * (0.28f + i * 0.15f);
            c.DrawText(lets[i], f.Left + f.Width * 0.035f, y, SKTextAlign.Center, lblFont, p);
            c.DrawText(lets[i], f.Right - f.Width * 0.035f, y, SKTextAlign.Center, lblFont, p);
        }
    }

    private static void DrawPm5544(SKCanvas c, SKRect f)
    {
        DrawGrid(c, f, new(120, 120, 120), new(245, 245, 245), 16, 12);
        float cx = f.MidX;
        float cy = f.MidY;
        float r = Math.Min(f.Width, f.Height) * 0.43f;
        using var p = new SKPaint { IsAntialias = true };

        // PAL side blocks
        SKColor[] sideL = [new(180, 180, 0), new(0, 180, 180), new(180, 0, 180), new(0, 180, 0)];
        for (int i = 0; i < 4; i++)
        {
            p.Color = sideL[i];
            c.DrawRect(f.Left, f.Top + i * (f.Height * 0.25f), f.Width * 0.10f, f.Height * 0.25f + 1f, p);
            c.DrawRect(f.Right - f.Width * 0.10f, f.Top + i * (f.Height * 0.25f), f.Width * 0.10f, f.Height * 0.25f + 1f, p);
        }

        c.Save();
        var circle = new SKPath();
        circle.AddCircle(cx, cy, r);
        c.ClipPath(circle);
        p.Color = new(190, 190, 190);
        c.DrawRect(cx - r, cy - r, r * 2f, r * 2f, p);
        // Blank black ID boxes top and bottom
        p.Color = SKColors.Black;
        c.DrawRect(cx - r * 0.35f, cy - r * 0.72f, r * 0.70f, r * 0.16f, p);
        c.DrawRect(cx - r * 0.35f, cy + r * 0.56f, r * 0.70f, r * 0.16f, p);
        // 6 color bars
        SKColor[] bars = [new(210, 210, 0), new(0, 210, 210), new(0, 210, 0), new(210, 0, 210), new(210, 0, 0), new(0, 0, 210)];
        float bw = (r * 2f) / 6f;
        for (int i = 0; i < 6; i++)
        {
            p.Color = bars[i];
            c.DrawRect(cx - r + i * bw, cy - r * 0.48f, bw + 1f, r * 0.34f, p);
        }
        // Center cross
        p.Color = new(24, 24, 24);
        c.DrawRect(cx - r, cy - r * 0.14f, r * 2f, r * 0.24f, p);
        p.Color = SKColors.White;
        p.StrokeWidth = Math.Max(1.5f, r * 0.015f);
        c.DrawLine(cx - r, cy - r * 0.02f, cx + r, cy - r * 0.02f, p);
        c.DrawLine(cx, cy - r * 0.14f, cx, cy + r * 0.10f, p);
        // Multiburst + grayscale
        for (int i = 0; i < 6; i++)
        {
            byte g = (byte)(i * 51);
            p.Color = new(g, g, g);
            c.DrawRect(cx - r + i * bw, cy + r * 0.10f, bw + 1f, r * 0.18f, p);
        }
        p.Color = new(220, 220, 0);
        c.DrawRect(cx - r, cy + r * 0.28f, r * 2f, r * 0.72f, p);
        p.Color = new(210, 0, 0);
        c.DrawRect(cx - r * 0.18f, cy + r * 0.28f, r * 0.36f, r * 0.72f, p);
        c.Restore();
    }

    private static void DrawFubk(SKCanvas c, SKRect f)
    {
        DrawGrid(c, f, new(115, 115, 115), new(235, 235, 235), 16, 12);
        float cx = f.MidX;
        float cy = f.MidY;
        float r = Math.Min(f.Width, f.Height) * 0.43f;
        using var p = new SKPaint { IsAntialias = true };
        c.Save();
        var circle = new SKPath();
        circle.AddCircle(cx, cy, r);
        c.ClipPath(circle);
        SKColor[] bars =
        [
            new(191, 191, 191), new(191, 191, 0), new(0, 191, 191), new(0, 191, 0),
            new(191, 0, 191), new(191, 0, 0), new(0, 0, 191), new(16, 16, 16),
        ];
        float bw = (r * 2f) / bars.Length;
        for (int i = 0; i < bars.Length; i++)
        {
            p.Color = bars[i];
            c.DrawRect(cx - r + i * bw, cy - r, bw + 1f, r * 0.80f, p);
        }
        p.Color = new(18, 18, 18);
        c.DrawRect(cx - r, cy - r * 0.20f, r * 2f, r * 0.40f, p);
        p.Color = new(240, 240, 240);
        p.StrokeWidth = Math.Max(1.5f, r * 0.015f);
        c.DrawLine(cx - r, cy, cx + r, cy, p);
        c.DrawLine(cx, cy - r * 0.20f, cx, cy + r * 0.20f, p);
        for (int i = 0; i < 6; i++)
        {
            byte g = (byte)(i * 50);
            p.Color = new(g, g, g);
            c.DrawRect(cx - r + i * (r * 2f / 6f), cy + r * 0.20f, r * 2f / 6f + 1f, r * 0.35f, p);
        }
        p.Color = new(191, 191, 191);
        c.DrawRect(cx - r, cy + r * 0.55f, r * 2f, r * 0.45f, p);
        c.Restore();

        // Fine scanlines
        p.Color = new(0, 0, 0, 32);
        for (float y = f.Top; y < f.Bottom; y += 2f)
        {
            c.DrawRect(f.Left, y, f.Width, 1f, p);
        }
    }

    private static void DrawIndianHead(SKCanvas c, SKRect f)
    {
        var bmp = LoadIndianHeadBitmap();
        if (bmp != null)
        {
            using var p = new SKPaint { IsAntialias = true };
            c.DrawBitmap(bmp, f, p);
            return;
        }
        // Safe procedural fallback without invented branding
        DrawGrid(c, f, new(110, 110, 110), new(235, 235, 235), 12, 9);
        using var paint = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Stroke, Color = SKColors.White, StrokeWidth = Math.Max(2f, f.Height * 0.008f) };
        c.DrawCircle(f.MidX, f.MidY, f.Height * 0.40f, paint);
    }

    /// <summary>
    /// Builds the fullscreen authentic TV calibration viewer overlay modal.
    /// Persists BOTH TvCalibrationAsBackground=true AND TvCalibrationMode=currentMode when enabled.
    /// </summary>
    public static Control BuildFullscreenViewer(
        string initialModeId,
        bool backgroundEnabled,
        bool isRussian,
        Action<StormTvCalibrationMode> onSelectMode,
        Action<StormTvCalibrationMode, bool> onToggleBackground,
        Action onClose)
    {
        var modes = StormTvCalibrationModeHelper.ViewerModes;
        var current = StormTvCalibrationModeHelper.FromId(initialModeId);
        if (current == StormTvCalibrationMode.Off) current = StormTvCalibrationMode.Ueit;
        bool bgOn = backgroundEnabled;
        bool hudVisible = true;

        var root = new Grid { Focusable = true, Background = Brushes.Black };
        var canvas = new StormTvCalibrationControl { Mode = current, BackgroundMode = false, IsDarkTheme = true };
        root.Children.Add(canvas);

        var titleText = new TextBlock
        {
            Text = StormTvCalibrationModeHelper.GetDisplayName(current, isRussian),
            FontSize = 16,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center,
        };

        var bgBtn = new Button
        {
            Content = (bgOn ? "✓ " : string.Empty) + GrafxLoc.T("TvCalibUseAsBgShort"),
            Padding = new Thickness(12, 6),
        };
        bgBtn.Click += (_, _) =>
        {
            bgOn = !bgOn;
            bgBtn.Content = (bgOn ? "✓ " : string.Empty) + GrafxLoc.T("TvCalibUseAsBgShort");
            if (bgOn) onSelectMode(current);
            onToggleBackground(current, bgOn);
        };

        var closeBtn = new Button
        {
            Content = GrafxLoc.T("TvCalibClose"),
            Padding = new Thickness(12, 6),
        };
        closeBtn.Click += (_, _) => onClose();

        var modeStrip = new WrapPanel { Orientation = Orientation.Horizontal };
        void RefreshHud()
        {
            titleText.Text = StormTvCalibrationModeHelper.GetDisplayName(current, isRussian);
            canvas.Mode = current;
            modeStrip.Children.Clear();
            foreach (var m in modes)
            {
                var captured = m;
                bool active = captured == current;
                var b = new Button
                {
                    Content = StormTvCalibrationModeHelper.GetDisplayName(captured, isRussian),
                    Padding = new Thickness(10, 5),
                    Margin = new Thickness(3),
                    Background = active ? new SolidColorBrush(Color.Parse("#00E5A3")) : new SolidColorBrush(Color.FromArgb(150, 20, 24, 34)),
                    Foreground = active ? Brushes.Black : Brushes.White,
                };
                b.Click += (_, _) =>
                {
                    current = captured;
                    onSelectMode(current);
                    RefreshHud();
                };
                modeStrip.Children.Add(b);
            }
        }
        RefreshHud();

        var hudBar = new Border
        {
            Background = new SolidColorBrush(Color.FromArgb(190, 10, 14, 22)),
            CornerRadius = new CornerRadius(12),
            Padding = new Thickness(14, 10),
            Margin = new Thickness(20),
            VerticalAlignment = VerticalAlignment.Bottom,
            HorizontalAlignment = HorizontalAlignment.Center,
            Child = new StackPanel
            {
                Spacing = 8,
                Children =
                {
                    new StackPanel
                    {
                        Orientation = Orientation.Horizontal,
                        Spacing = 12,
                        HorizontalAlignment = HorizontalAlignment.Center,
                        Children = { titleText, bgBtn, closeBtn }
                    },
                    new ScrollViewer
                    {
                        HorizontalScrollBarVisibility = Avalonia.Controls.Primitives.ScrollBarVisibility.Disabled,
                        VerticalScrollBarVisibility = Avalonia.Controls.Primitives.ScrollBarVisibility.Auto,
                        MaxHeight = 140,
                        Content = modeStrip,
                    }
                }
            }
        };
        root.Children.Add(hudBar);

        root.PointerPressed += (_, _) =>
        {
            hudVisible = !hudVisible;
            hudBar.IsVisible = hudVisible;
        };
        root.KeyDown += (_, e) =>
        {
            if (e.Key == Key.Escape) { onClose(); e.Handled = true; }
            else if (e.Key is Key.Left or Key.A)
            {
                int idx = Array.IndexOf(modes, current);
                current = modes[(idx - 1 + modes.Length) % modes.Length];
                onSelectMode(current);
                RefreshHud();
                e.Handled = true;
            }
            else if (e.Key is Key.Right or Key.D)
            {
                int idx = Array.IndexOf(modes, current);
                current = modes[(idx + 1) % modes.Length];
                onSelectMode(current);
                RefreshHud();
                e.Handled = true;
            }
        };

        return root;
    }
}
