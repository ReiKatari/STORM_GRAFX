// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Templates;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using StormGrafx.Core.Native;

namespace StormGrafx.UI.Common;

public sealed record DropdownOptionItem(string Label, string IconFile)
{
    public override string ToString() => Label;
}

public static class StormDropdownIcons
{
    private static readonly Dictionary<string, Bitmap?> Cache = new(StringComparer.OrdinalIgnoreCase);

    public static string ForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.Tg16 => "ic_plat_tg16.png",
        StormPlatform.PcEngine => "ic_plat_pc_engine.png",
        StormPlatform.Sgx => "ic_plat_supergrafx.png",
        StormPlatform.TgCd => "ic_plat_tgcd.png",
        StormPlatform.PcEngineCd => "ic_plat_pce_cd.png",
        StormPlatform.TurboExpress => "ic_plat_turboexpress.png",
        StormPlatform.Pcfx => "ic_plat_pcfx.png",
        StormPlatform.Pc6001 => "ic_plat_pc6001.png",
        StormPlatform.Pc6601 => "ic_plat_pc6601.png",
        StormPlatform.Pc8001 => "ic_plat_pc8001.png",
        StormPlatform.Pc8801 => "ic_plat_pc8801.png",
        StormPlatform.Pc9801 => "ic_plat_pc9801.png",
        StormPlatform.Pc9821 => "ic_plat_pc9821.png",
        _ => "ic_plat_all.png",
    };

    public static string ForSgwRegion(string? regionCode) => (regionCode?.Trim().ToUpperInvariant()) switch
    {
        null or "" or "ALL" => "ic_reg_all.png",
        "USA" or "US" => "ic_reg_usa.png",
        "EUR" or "EU" => "ic_reg_eur.png",
        "JPN" or "JP" => "ic_reg_jpn.png",
        "WW" or "WORLD" => "ic_reg_ww.png",
        "BRA" or "BR" or "BRAZIL" => "ic_reg_bra.png",
        "KOR" or "KR" or "KOREA" => "ic_reg_kor.png",
        _ => "ic_reg_ww.png",
    };

    public static string ForSgwSource(string? sourceKeyOrTeam) => (sourceKeyOrTeam?.Trim().ToUpperInvariant()) switch
    {
        null or "" or "ALL" => "ic_src_all.png",
        "STORM_TEAM" or "STORM TEAM" => "ic_src_storm_team.png",
        "TRANSLATIONS" => "ic_cat_translations.png",
        "INSTALLED" => "ic_src_installed.png",
        _ => "ic_src_other_team.png",
    };

    public static Bitmap? Load(string iconFile)
    {
        if (string.IsNullOrWhiteSpace(iconFile)) return null;
        if (Cache.TryGetValue(iconFile, out var cached)) return cached;
        try
        {
            var uri = new Uri($"avares://StormGrafx.UI/Assets/Icons/Dropdowns/{iconFile}");
            if (AssetLoader.Exists(uri))
            {
                using var stream = AssetLoader.Open(uri);
                var bmp = new Bitmap(stream);
                Cache[iconFile] = bmp;
                return bmp;
            }
        }
        catch { }
        Cache[iconFile] = null;
        return null;
    }

    public static readonly IDataTemplate ItemTemplate = new FuncDataTemplate<DropdownOptionItem>((item, _) =>
    {
        var row = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 8,
            VerticalAlignment = VerticalAlignment.Center
        };
        if (item != null)
        {
            var bmp = Load(item.IconFile);
            if (bmp != null)
            {
                row.Children.Add(new Image
                {
                    Source = bmp,
                    Width = 18,
                    Height = 18,
                    Stretch = Stretch.Uniform,
                    VerticalAlignment = VerticalAlignment.Center
                });
            }
            row.Children.Add(new TextBlock
            {
                Text = item.Label,
                VerticalAlignment = VerticalAlignment.Center,
                TextTrimming = TextTrimming.CharacterEllipsis
            });
        }
        return row;
    }, supportsRecycling: false);
}
