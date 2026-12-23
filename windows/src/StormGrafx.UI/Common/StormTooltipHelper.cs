// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Controls;
using StormGrafx.Core.Localization;

namespace StormGrafx.UI.Common;

/// <summary>
/// Standardized tooltip helper for STORM GRAFX Windows controls (350 ms delay, top placement).
/// </summary>
public static class StormTooltipHelper
{
    public const int DefaultShowDelayMs = 350;

    public static T WithTooltip<T>(
        this T control,
        string? text,
        PlacementMode placement = PlacementMode.Top,
        int showDelayMs = DefaultShowDelayMs) where T : Control
    {
        Apply(control, text, placement, showDelayMs);
        return control;
    }

    public static void Apply(
        Control? control,
        string? text,
        PlacementMode placement = PlacementMode.Top,
        int showDelayMs = DefaultShowDelayMs)
    {
        if (control == null) return;
        if (string.IsNullOrWhiteSpace(text))
        {
            ToolTip.SetTip(control, null);
            return;
        }
        ToolTip.SetTip(control, text.Trim());
        ToolTip.SetShowDelay(control, showDelayMs);
        ToolTip.SetPlacement(control, placement);
    }

    public static void ApplyLoc(
        Control? control,
        string locKey,
        PlacementMode placement = PlacementMode.Top,
        int showDelayMs = DefaultShowDelayMs)
    {
        if (control == null || string.IsNullOrWhiteSpace(locKey)) return;
        string text = GrafxLoc.T(locKey);
        if (!string.IsNullOrWhiteSpace(text) && !string.Equals(text, locKey, StringComparison.Ordinal))
        {
            Apply(control, text, placement, showDelayMs);
        }
    }
}
