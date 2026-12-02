// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Native;

namespace StormGrafx.UI.Views.Emulation;

public sealed record ButtonStylePalette(
    string DisplayName,
    SKColor DeckFill,
    SKColor DpadColor,
    SKColor Button1Fill,
    SKColor Button2Fill,
    SKColor AuxButtonFill,
    SKColor RunSelectFill,
    SKColor GlyphColor,
    SKColor GlowColor
);

public enum OverlayQuickAction
{
    None = 0,
    Pause,
    FastForward,
    Rewind,
    QuickSave,
    QuickLoad,
    Screenshot,
    SixButtonToggle,
    MouseToggle,
    KeyboardToggle,
    DiscSwap
}

public readonly record struct OverlayHitbox(StormKeyMask Key, Rect Bounds);

public readonly record struct OverlayActionHitbox(OverlayQuickAction Action, Rect Bounds);

/// <summary>
/// Per-System NEC Overlay &amp; Interactive Button Deck renderer using SkiaSharp.
/// Supports TurboPad (I/II, RUN/SELECT), 6-Button Avenue Pad 6 / FX-PAD (I..VI),
/// TurboExpress handheld switches (T-I/T-II), quick-action top bar pills,
/// R-STICK analog dome indicator, and NEC Computer Hybrid bezels.
/// </summary>
public static class GrafxOverlayRenderer
{
    private static readonly (OverlayQuickAction Action, string Label)[] s_quickActions =
    [
        (OverlayQuickAction.Pause, "PAUSE"),
        (OverlayQuickAction.FastForward, "FF"),
        (OverlayQuickAction.Rewind, "REW"),
        (OverlayQuickAction.QuickSave, "SAVE"),
        (OverlayQuickAction.QuickLoad, "LOAD"),
        (OverlayQuickAction.Screenshot, "CAM"),
        (OverlayQuickAction.SixButtonToggle, "6B"),
        (OverlayQuickAction.MouseToggle, "MOUSE"),
        (OverlayQuickAction.KeyboardToggle, "KBD"),
        (OverlayQuickAction.DiscSwap, "DISC"),
    ];

    public static ButtonStylePalette GetButtonPalette(OverlayButtonStyle style) => style switch
    {
        OverlayButtonStyle.Tg16Charcoal => new("NEC TurboGrafx-16 Charcoal", new SKColor(24, 27, 34, 165), SKColor.Parse("#1F232B"), SKColor.Parse("#FF5500"), SKColor.Parse("#FF5500"), SKColor.Parse("#374151"), SKColor.Parse("#4B5563"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#FF5500")),
        OverlayButtonStyle.PceWhite => new("PC Engine White", new SKColor(232, 228, 218, 160), SKColor.Parse("#334155"), SKColor.Parse("#E11D48"), SKColor.Parse("#E11D48"), SKColor.Parse("#475569"), SKColor.Parse("#64748B"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#FB7185")),
        OverlayButtonStyle.CoreGrafxCyan => new("CoreGrafx Cyan", new SKColor(26, 32, 44, 165), SKColor.Parse("#1E293B"), SKColor.Parse("#00B4D8"), SKColor.Parse("#00B4D8"), SKColor.Parse("#0369A1"), SKColor.Parse("#334155"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.TurboDuoBlue => new("TurboDuo Blue", new SKColor(18, 24, 38, 165), SKColor.Parse("#1E293B"), SKColor.Parse("#2563EB"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#475569"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.SuperGrafxViolet => new("SuperGrafx Violet", new SKColor(28, 20, 48, 165), SKColor.Parse("#2E1065"), SKColor.Parse("#7C3AED"), SKColor.Parse("#A855F7"), SKColor.Parse("#4C1D95"), SKColor.Parse("#3B0764"), SKColor.Parse("#F3E8FF"), SKColor.Parse("#C084FC")),
        OverlayButtonStyle.PcfxIndigo => new("PC-FX Indigo", new SKColor(24, 26, 48, 165), SKColor.Parse("#1E1B4B"), SKColor.Parse("#4F46E5"), SKColor.Parse("#6366F1"), SKColor.Parse("#EC4899"), SKColor.Parse("#312E81"), SKColor.Parse("#EEF2FF"), SKColor.Parse("#818CF8")),
        OverlayButtonStyle.NecComputerBeige => new("NEC Computer Beige", new SKColor(46, 43, 38, 165), SKColor.Parse("#57534E"), SKColor.Parse("#D97706"), SKColor.Parse("#10B981"), SKColor.Parse("#78716C"), SKColor.Parse("#44403C"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B")),
        OverlayButtonStyle.StormNeon => new("STORM NEON", new SKColor(14, 16, 32, 155), SKColor.Parse("#1E293B"), SKColor.Parse("#06B6D4"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
        OverlayButtonStyle.MatteDark => new("Matte Dark", new SKColor(18, 20, 26, 170), SKColor.Parse("#272A35"), SKColor.Parse("#323644"), SKColor.Parse("#323644"), SKColor.Parse("#272A35"), SKColor.Parse("#1F222D"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8")),
        OverlayButtonStyle.CrystalGlass => new("Crystal Glass", new SKColor(255, 255, 255, 90), new SKColor(226, 232, 240, 135), new SKColor(56, 189, 248, 150), new SKColor(168, 85, 247, 150), new SKColor(203, 213, 225, 135), new SKColor(148, 163, 184, 135), SKColor.Parse("#FFFFFF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.Cyberpunk => new("Cyberpunk", new SKColor(16, 12, 28, 165), SKColor.Parse("#1F1A38"), SKColor.Parse("#FCEE09"), SKColor.Parse("#FF007F"), SKColor.Parse("#00F0FF"), SKColor.Parse("#312E81"), SKColor.Parse("#0B0A10"), SKColor.Parse("#FF007F")),
        _ => new("STORM NEON", new SKColor(14, 16, 32, 155), SKColor.Parse("#1E293B"), SKColor.Parse("#06B6D4"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
    };

    public static List<OverlayHitbox> ComputeHitboxes(int width, int height, SystemOverlayProfile profile)
    {
        var boxes = new List<OverlayHitbox>();
        if (!profile.ShowControlsDeck || width < 120 || height < 120) return boxes;

        double s = Math.Clamp(profile.Scale, 0.5, 2.0);
        double deckH = Math.Clamp(height * 0.22 * s, 88, 195);
        double cy = height - deckH * 0.52;

        // D-Pad on left
        double dpadR = Math.Clamp(deckH * 0.36, 30, 64);
        double dpadCx = Math.Clamp(width * 0.085, dpadR + 14, 150);
        double arm = dpadR * 0.72;
        boxes.Add(new(StormKeyMask.Up, new Rect(dpadCx - arm * 0.5, cy - dpadR, arm, arm)));
        boxes.Add(new(StormKeyMask.Down, new Rect(dpadCx - arm * 0.5, cy + dpadR - arm, arm, arm)));
        boxes.Add(new(StormKeyMask.Left, new Rect(dpadCx - dpadR, cy - arm * 0.5, arm, arm)));
        boxes.Add(new(StormKeyMask.Right, new Rect(dpadCx + dpadR - arm, cy - arm * 0.5, arm, arm)));

        // NEC Face Buttons (II & I bottom-right; III/IV/V/VI upper row when ShowSixButtons is enabled)
        double btnR = Math.Clamp(deckH * (profile.ShowSixButtons ? 0.195 : 0.235), 18, 38);
        double spacingFactor = Math.Clamp(profile.ButtonSpacingPercent, 95, 200) / 100.0;
        double distX = btnR * (profile.SeparateFaceButtons ? 2.65 : 2.35) * spacingFactor;
        double rightMargin = Math.Clamp(width * 0.11, btnR * 3.0 + 18, 195);
        double baseCx = width - rightMargin;

        if (profile.ShowSixButtons)
        {
            double rowGap = btnR * 2.15;
            double bottomY = cy + btnR * 0.45;
            double topY = bottomY - rowGap;
            double stepX = btnR * 2.25 * Math.Max(1.0, spacingFactor * 0.85);

            // Bottom row: III, II, I
            double x1 = baseCx + stepX * 0.9;
            double x2 = x1 - stepX;
            double x3 = x2 - stepX;
            boxes.Add(new(StormKeyMask.ButtonIII, new Rect(x3 - btnR, bottomY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.ButtonII, new Rect(x2 - btnR, bottomY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.ButtonI, new Rect(x1 - btnR, bottomY - btnR, btnR * 2, btnR * 2)));

            // Top row: IV, V, VI
            boxes.Add(new(StormKeyMask.ButtonIV, new Rect(x3 - btnR, topY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.ButtonV, new Rect(x2 - btnR, topY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.ButtonVI, new Rect(x1 - btnR, topY - btnR, btnR * 2, btnR * 2)));
        }
        else
        {
            double b2Cx = baseCx - distX * 0.55;
            double b1Cx = baseCx + distX * 0.45;
            double b2Cy = profile.SeparateFaceButtons ? cy + btnR * 0.25 : cy + btnR * 0.30;
            double b1Cy = profile.SeparateFaceButtons ? cy - btnR * 0.50 : cy - btnR * 0.40;
            boxes.Add(new(StormKeyMask.ButtonII, new Rect(b2Cx - btnR, b2Cy - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.ButtonI, new Rect(b1Cx - btnR, b1Cy - btnR, btnR * 2, btnR * 2)));
        }

        // SELECT & RUN pills in center-bottom
        double pillW = Math.Clamp(64 * s, 48, 96);
        double pillH = Math.Clamp(22 * s, 16, 30);
        double midX = width * 0.5;
        double pillY = height - pillH - 10;
        boxes.Add(new(StormKeyMask.Select, new Rect(midX - pillW - 8, pillY, pillW, pillH)));
        boxes.Add(new(StormKeyMask.Run, new Rect(midX + 8, pillY, pillW, pillH)));

        // Optional Turbo Switches (T-II / T-I) above Select/Run
        if (profile.ShowTurboSwitches)
        {
            double swW = Math.Clamp(50 * s, 38, 74);
            double swH = Math.Clamp(18 * s, 14, 24);
            double swY = pillY - swH - 6;
            boxes.Add(new(StormKeyMask.TurboII, new Rect(midX - swW - 6, swY, swW, swH)));
            boxes.Add(new(StormKeyMask.TurboI, new Rect(midX + 6, swY, swW, swH)));
        }

        return boxes;
    }

    public static List<OverlayActionHitbox> ComputeQuickActionHitboxes(int width, int height, SystemOverlayProfile profile)
    {
        var boxes = new List<OverlayActionHitbox>();
        if (!profile.ShowControlsDeck || width < 160 || height < 140) return boxes;

        double s = Math.Clamp(profile.Scale, 0.5, 2.0);
        double pillH = Math.Clamp(22 * s, 18, 28);
        double idealW = Math.Clamp(52 * s, 40, 68);
        double padX = 12.0;
        double topY = 8.0;
        double availW = width - padX * 2;
        int count = s_quickActions.Length;

        double singleGap = 6.0;
        if (count * idealW + (count - 1) * singleGap <= availW)
        {
            double totalW = count * idealW + (count - 1) * singleGap;
            double startX = (width - totalW) * 0.5;
            for (int i = 0; i < count; i++)
            {
                double x = startX + i * (idealW + singleGap);
                boxes.Add(new(s_quickActions[i].Action, new Rect(x, topY, idealW, pillH)));
            }
        }
        else if (count * 36.0 + (count - 1) * 4.0 <= availW)
        {
            double compactGap = 4.0;
            double compactW = (availW - (count - 1) * compactGap) / count;
            double startX = padX;
            for (int i = 0; i < count; i++)
            {
                double x = startX + i * (compactW + compactGap);
                boxes.Add(new(s_quickActions[i].Action, new Rect(x, topY, compactW, pillH)));
            }
        }
        else
        {
            int cols = 5;
            double rowGap = 5.0;
            double colGap = 5.0;
            double cellW = Math.Min(idealW, (availW - (cols - 1) * colGap) / cols);
            double rowTotalW = cols * cellW + (cols - 1) * colGap;
            double startX = (width - rowTotalW) * 0.5;
            for (int i = 0; i < count; i++)
            {
                int row = i / cols;
                int col = i % cols;
                double x = startX + col * (cellW + colGap);
                double y = topY + row * (pillH + rowGap);
                boxes.Add(new(s_quickActions[i].Action, new Rect(x, y, cellW, pillH)));
            }
        }

        return boxes;
    }

    public static WriteableBitmap RenderOverlayBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile,
        uint pressedMask,
        IReadOnlySet<OverlayQuickAction>? activeQuickActions,
        float rightStickX = 0f,
        float rightStickY = 0f)
    {
        uint mask = 0;
        if (activeQuickActions != null)
        {
            foreach (var action in activeQuickActions)
            {
                mask |= 1u << ((int)action & 31);
            }
        }
        return RenderOverlayBitmap(width, height, screenRect, platform, profile, pressedMask, mask, rightStickX, rightStickY);
    }

    public static WriteableBitmap RenderOverlayBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile,
        uint pressedMask,
        uint activeQuickActions = 0,
        float rightStickX = 0f,
        float rightStickY = 0f)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        byte alpha = (byte)Math.Clamp((int)(profile.Opacity * 255f), 25, 255);
        var pal = GetButtonPalette(profile.ButtonStyle);

        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, alpha);

        if (profile.ShowControlsDeck)
        {
            var hitboxes = ComputeHitboxes(w, h, profile);
            DrawButtonDeck(canvas, w, h, profile, pal, hitboxes, pressedMask, alpha);

            var quickHitboxes = ComputeQuickActionHitboxes(w, h, profile);
            DrawQuickActionBar(canvas, pal, quickHitboxes, activeQuickActions, alpha);

            if (MathF.Abs(rightStickX) > 0.01f || MathF.Abs(rightStickY) > 0.01f)
            {
                DrawRightStickIndicator(canvas, w, h, profile, pal, rightStickX, rightStickY, alpha);
            }
        }

        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(int width, int height, StormPlatform platform, SystemOverlayProfile profile)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        var pal = GetButtonPalette(profile.ButtonStyle);
        var screenRect = new Rect(18, 10, width - 36, height * 0.48);
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, 240);

        if (profile.ShowControlsDeck)
        {
            var miniProfile = new SystemOverlayProfile
            {
                OverlayLayout = profile.OverlayLayout,
                ButtonStyle = profile.ButtonStyle,
                Opacity = profile.Opacity,
                Scale = 0.72f,
                ShowControlsDeck = true,
                ShowSixButtons = profile.ShowSixButtons,
                ShowTurboSwitches = profile.ShowTurboSwitches,
                SeparateFaceButtons = profile.SeparateFaceButtons,
                ButtonSpacingPercent = profile.ButtonSpacingPercent
            };
            var hitboxes = ComputeHitboxes(width, height, miniProfile);
            DrawButtonDeck(canvas, width, height, miniProfile, pal, hitboxes, (uint)(StormKeyMask.ButtonI | StormKeyMask.Right), 240);
        }

        canvas.Flush();
        return wb;
    }

    private static void DrawBezelOverlay(SKCanvas canvas, Rect screenRect, OverlayBezelStyle style, ButtonStylePalette pal, byte alpha)
    {
        if (style == OverlayBezelStyle.None) return;

        var r = new SKRect((float)screenRect.X - 4, (float)screenRect.Y - 4, (float)screenRect.Right + 4, (float)screenRect.Bottom + 4);
        var rr = new SKRoundRect(r, 8f, 8f);

        using var stroke = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid or OverlayBezelStyle.TrinitronBezel ? 2.4f : 1.5f,
            Color = (style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? pal.GlowColor : SKColor.Parse("#94A3B8")).WithAlpha(alpha),
            IsAntialias = true
        };
        canvas.DrawRoundRect(rr, stroke);

        if (style == OverlayBezelStyle.StormNeonDeck)
        {
            using var glow = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 4f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha / 3)),
                MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f),
                IsAntialias = true
            };
            canvas.DrawRoundRect(rr, glow);
        }
        else if (style is OverlayBezelStyle.CyberGrid or OverlayBezelStyle.TrinitronBezel)
        {
            using var cornerPaint = new SKPaint { Color = pal.GlowColor.WithAlpha(alpha), StrokeWidth = 3f, IsAntialias = true };
            float cl = 14f;
            canvas.DrawLine(r.Left, r.Top, r.Left + cl, r.Top, cornerPaint);
            canvas.DrawLine(r.Left, r.Top, r.Left, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Top, r.Right, r.Top, cornerPaint);
            canvas.DrawLine(r.Right, r.Top, r.Right, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom, r.Left + cl, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom - cl, r.Left, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Bottom, r.Right, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right, r.Bottom - cl, r.Right, r.Bottom, cornerPaint);
        }
    }

    private static void DrawButtonDeck(
        SKCanvas canvas,
        int w,
        int h,
        SystemOverlayProfile profile,
        ButtonStylePalette pal,
        List<OverlayHitbox> hitboxes,
        uint pressedMask,
        byte alpha)
    {
        if (profile.OverlayLayout is OverlayBezelStyle.GlassDeck or OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.RetroPlastic or OverlayBezelStyle.TrinitronBezel)
        {
            float deckH = (float)Math.Clamp(h * 0.22 * profile.Scale, 88, 195);
            var deckRect = new SKRect(10, h - deckH - 4, w - 10, h - 4);
            var deckColor = pal.DeckFill.WithAlpha((byte)Math.Clamp((int)(pal.DeckFill.Alpha * (alpha / 255f)), 25, 210));
            using var deckPaint = new SKPaint { Color = deckColor, IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), deckPaint);

            using var rim = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 1.2f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha * 0.45)),
                IsAntialias = true
            };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), rim);
        }

        foreach (var box in hitboxes)
        {
            bool pressed = (pressedMask & (uint)box.Key) != 0;
            var r = new SKRect((float)box.Bounds.X, (float)box.Bounds.Y, (float)box.Bounds.Right, (float)box.Bounds.Bottom);

            switch (box.Key)
            {
                case StormKeyMask.ButtonI:
                case StormKeyMask.ButtonII:
                case StormKeyMask.ButtonIII:
                case StormKeyMask.ButtonIV:
                case StormKeyMask.ButtonV:
                case StormKeyMask.ButtonVI:
                {
                    SKColor fill = box.Key == StormKeyMask.ButtonI
                        ? pal.Button1Fill
                        : (box.Key == StormKeyMask.ButtonII ? pal.Button2Fill : pal.AuxButtonFill);
                    if (pressed) fill = pal.GlowColor;
                    string label = box.Key switch
                    {
                        StormKeyMask.ButtonI => "I",
                        StormKeyMask.ButtonII => "II",
                        StormKeyMask.ButtonIII => "III",
                        StormKeyMask.ButtonIV => "IV",
                        StormKeyMask.ButtonV => "V",
                        _ => "VI",
                    };
                    DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
                    break;
                }
                case StormKeyMask.Run:
                case StormKeyMask.Select:
                {
                    SKColor fill = pressed ? pal.GlowColor : pal.RunSelectFill;
                    string label = box.Key == StormKeyMask.Run ? "RUN" : "SELECT";
                    DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
                    break;
                }
                case StormKeyMask.TurboI:
                case StormKeyMask.TurboII:
                {
                    SKColor fill = pressed ? pal.GlowColor : pal.AuxButtonFill;
                    string label = box.Key == StormKeyMask.TurboI ? "T-I" : "T-II";
                    DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
                    break;
                }
                default:
                {
                    SKColor fill = pressed ? pal.GlowColor : pal.DpadColor;
                    string arrow = box.Key switch
                    {
                        StormKeyMask.Up => "^",
                        StormKeyMask.Down => "v",
                        StormKeyMask.Left => "<",
                        _ => ">",
                    };
                    DrawDpadSegment(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), arrow, pressed);
                    break;
                }
            }
        }
    }

    private static void DrawQuickActionBar(
        SKCanvas canvas,
        ButtonStylePalette pal,
        List<OverlayActionHitbox> hitboxes,
        uint activeQuickActions,
        byte alpha)
    {
        if (hitboxes.Count == 0) return;
        byte pillAlpha = (byte)Math.Clamp((int)(alpha * 0.85f), 45, 225);

        foreach (var box in hitboxes)
        {
            uint bit = 1u << (int)box.Action;
            bool active = (activeQuickActions & bit) != 0;
            var r = new SKRect((float)box.Bounds.X, (float)box.Bounds.Y, (float)box.Bounds.Right, (float)box.Bounds.Bottom);
            string label = GetQuickActionLabel(box.Action);
            SKColor fill = active
                ? pal.GlowColor.WithAlpha(alpha)
                : pal.RunSelectFill.WithAlpha(pillAlpha);
            DrawPillButton(canvas, r, fill, pal.GlyphColor.WithAlpha(alpha), label, active, pal.GlowColor);
        }
    }

    private static string GetQuickActionLabel(OverlayQuickAction action) => action switch
    {
        OverlayQuickAction.Pause => "PAUSE",
        OverlayQuickAction.FastForward => "FF",
        OverlayQuickAction.Rewind => "REW",
        OverlayQuickAction.QuickSave => "SAVE",
        OverlayQuickAction.QuickLoad => "LOAD",
        OverlayQuickAction.Screenshot => "CAM",
        OverlayQuickAction.SixButtonToggle => "6B",
        OverlayQuickAction.MouseToggle => "MOUSE",
        OverlayQuickAction.KeyboardToggle => "KBD",
        OverlayQuickAction.DiscSwap => "DISC",
        _ => string.Empty,
    };

    private static void DrawRightStickIndicator(
        SKCanvas canvas,
        int w,
        int h,
        SystemOverlayProfile profile,
        ButtonStylePalette pal,
        float rightStickX,
        float rightStickY,
        byte alpha)
    {
        double s = Math.Clamp(profile.Scale, 0.5, 2.0);
        double deckH = Math.Clamp(h * 0.22 * s, 88, 195);
        double cy = h - deckH * 0.52;
        double btnR = Math.Clamp(deckH * (profile.ShowSixButtons ? 0.195 : 0.235), 18, 38);
        double rightMargin = Math.Clamp(w * 0.11, btnR * 3.0 + 18, 195);
        double baseCx = w - rightMargin;

        float stickCx = (float)(baseCx - btnR * (profile.ShowSixButtons ? 5.2 : 3.8));
        stickCx = Math.Max((float)(w * 0.5 + 110.0), stickCx);
        float stickCy = (float)cy;
        float domeR = (float)Math.Clamp(deckH * 0.24, 20, 38);

        float rx = Math.Clamp(rightStickX, -1f, 1f);
        float ry = Math.Clamp(rightStickY, -1f, 1f);
        float mag = MathF.Sqrt(rx * rx + ry * ry);
        if (mag > 1f)
        {
            rx /= mag;
            ry /= mag;
        }

        // Ambient glow behind R-STICK dome
        using (var glow = new SKPaint
        {
            Color = pal.GlowColor.WithAlpha((byte)(alpha * 0.42f)),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 6f),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(stickCx, stickCy, domeR + 3f, glow);
        }

        // Dome socket
        using (var socket = new SKPaint
        {
            Color = pal.DeckFill.WithAlpha((byte)Math.Clamp((int)(alpha * 0.90f), 60, 230)),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(stickCx, stickCy, domeR, socket);
        }

        using (var rim = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = 1.5f,
            Color = pal.GlowColor.WithAlpha(alpha),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(stickCx, stickCy, domeR, rim);
        }

        // Subtle crosshairs
        using (var cross = new SKPaint
        {
            Color = pal.GlyphColor.WithAlpha((byte)(alpha * 0.28f)),
            StrokeWidth = 1f,
            IsAntialias = true
        })
        {
            canvas.DrawLine(stickCx - domeR * 0.7f, stickCy, stickCx + domeR * 0.7f, stickCy, cross);
            canvas.DrawLine(stickCx, stickCy - domeR * 0.7f, stickCx, stickCy + domeR * 0.7f, cross);
        }

        // Movable analog cap
        float capR = domeR * 0.44f;
        float capX = stickCx + rx * (domeR * 0.56f);
        float capY = stickCy + ry * (domeR * 0.56f);
        SKColor capFill = pal.Button1Fill.WithAlpha(alpha);
        using (var capPaint = new SKPaint
        {
            Shader = SKShader.CreateRadialGradient(
                new SKPoint(capX - capR * 0.25f, capY - capR * 0.25f),
                capR * 1.3f,
                [pal.GlowColor.WithAlpha(alpha), capFill],
                SKShaderTileMode.Clamp),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(capX, capY, capR, capPaint);
        }

        using (var capBorder = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = 1.2f,
            Color = new SKColor(255, 255, 255, (byte)(alpha * 0.75f)),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(capX, capY, capR, capBorder);
        }

        // Micro label R-STICK below dome
        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(domeR * 0.34f, 7.5f, 10.5f));
        using var tp = new SKPaint { Color = pal.GlyphColor.WithAlpha(alpha), IsAntialias = true };
        var fm = font.Metrics;
        float labelY = stickCy + domeR + Math.Abs(fm.Ascent) + 2f;
        canvas.DrawText("R-STICK", stickCx, labelY, SKTextAlign.Center, font, tp);
    }

    private static void DrawRoundButton(SKCanvas canvas, float cx, float cy, float radius, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(160), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 6f), IsAntialias = true };
            canvas.DrawCircle(cx, cy, radius + 3f, gp);
        }
        using (var p = new SKPaint
        {
            Shader = SKShader.CreateRadialGradient(new SKPoint(cx - radius * 0.25f, cy - radius * 0.25f), radius * 1.3f, [fill, new SKColor((byte)(fill.Red * 0.65), (byte)(fill.Green * 0.65), (byte)(fill.Blue * 0.65), fill.Alpha)], SKShaderTileMode.Clamp),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(cx, cy, radius, p);
        }
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.4f, Color = new SKColor(255, 255, 255, 140), IsAntialias = true };
        canvas.DrawCircle(cx, cy, radius, border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Max(9f, radius * (text.Length > 1 ? 0.72f : 0.90f)));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = cy - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, cx, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawPillButton(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(150), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), gp);
        }
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.1f, Color = new SKColor(255, 255, 255, 130), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.54f, 8.5f, 12f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawDpadSegment(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string arrow, bool pressed)
    {
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = pressed ? 1.6f : 1.0f, Color = new SKColor(255, 255, 255, 110), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), border);

        using var tf = SKTypeface.FromFamilyName("Consolas", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 9f, 13f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(arrow, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }
}
