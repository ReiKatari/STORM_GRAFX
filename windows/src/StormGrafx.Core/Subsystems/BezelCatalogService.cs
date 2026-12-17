// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using SkiaSharp;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;

namespace StormGrafx.Core.Subsystems;

public sealed class BezelEntry
{
    public string Id { get; set; } = string.Empty;
    public string System { get; set; } = "ALL";
    public string VariantStyle { get; set; } = "side_art";
    public string Title { get; set; } = string.Empty;
    public string AssetFile { get; set; } = string.Empty;
    public string PortraitAssetFile { get; set; } = string.Empty;
    public int CutLeft { get; set; }
    public int CutTop { get; set; }
    public int CutRight { get; set; }
    public int CutBottom { get; set; }
    public int CanvasW { get; set; } = 1280;
    public int CanvasH { get; set; } = 720;
    public string AccentHex { get; set; } = "#38BDF8";
    public int PortraitCutLeft { get; set; }
    public int PortraitCutTop { get; set; }
    public int PortraitCutRight { get; set; }
    public int PortraitCutBottom { get; set; }
    public int PortraitCanvasW { get; set; } = 1080;
    public int PortraitCanvasH { get; set; } = 2400;

    [JsonIgnore]
    public bool IsCustom { get; set; }

    [JsonIgnore]
    public string FullPath { get; set; } = string.Empty;

    [JsonIgnore]
    public string PortraitFullPath { get; set; } = string.Empty;
}

[JsonSourceGenerationOptions(PropertyNameCaseInsensitive = true)]
[JsonSerializable(typeof(List<BezelEntry>))]
internal partial class BezelCatalogJsonContext : JsonSerializerContext
{
}

/// <summary>
/// Loads bundled artistic NEC bezels from assets/bezels/bezels_catalog.json and custom user
/// .png/.webp/.cfg bezels from StormGrafxPaths.OverlaysDirectory/custom_bezels with automatic
/// transparent alpha cutout scanning and RetroArch .cfg overlay0_overlay parsing.
/// </summary>
public sealed class BezelCatalogService
{
    private static readonly Lazy<BezelCatalogService> s_instance = new(() => new BezelCatalogService());
    public static BezelCatalogService Instance => s_instance.Value;

    private static readonly Regex s_cfgOverlayRegex = new(
        @"^\s*overlay0_overlay\s*=\s*""?([^""\r\n]+)""?",
        RegexOptions.IgnoreCase | RegexOptions.Compiled | RegexOptions.Multiline);

    private readonly object _lock = new();
    private readonly List<BezelEntry> _entries = [];
    private readonly Dictionary<string, SKBitmap?> _bitmapCache = new(StringComparer.OrdinalIgnoreCase);
    private bool _loaded;

    private BezelCatalogService()
    {
    }

    public IReadOnlyList<BezelEntry> GetAllBezels()
    {
        EnsureLoaded();
        lock (_lock)
        {
            return [.. _entries];
        }
    }

    public IReadOnlyList<BezelEntry> GetBezelsForPlatform(StormPlatform platform)
    {
        EnsureLoaded();
        string sysCode = MapPlatformCode(platform);
        lock (_lock)
        {
            var platMatches = _entries.Where(e => !e.IsCustom && string.Equals(e.System, sysCode, StringComparison.OrdinalIgnoreCase)).ToList();
            var custom = _entries.Where(e => e.IsCustom).ToList();
            if (platMatches.Count > 0)
            {
                var exactResult = new List<BezelEntry>(platMatches.Count + custom.Count);
                exactResult.AddRange(platMatches);
                foreach (var c in custom)
                {
                    if (!exactResult.Any(r => string.Equals(r.Id, c.Id, StringComparison.OrdinalIgnoreCase)))
                        exactResult.Add(c);
                }
                return exactResult;
            }
            var universal = _entries.Where(e => !e.IsCustom && string.Equals(e.System, "ALL", StringComparison.OrdinalIgnoreCase)).ToList();
            var result = new List<BezelEntry>(universal.Count + custom.Count);
            foreach (var u in universal)
            {
                if (!result.Any(r => string.Equals(r.Id, u.Id, StringComparison.OrdinalIgnoreCase)))
                    result.Add(u);
            }
            foreach (var c in custom)
            {
                if (!result.Any(r => string.Equals(r.Id, c.Id, StringComparison.OrdinalIgnoreCase)))
                    result.Add(c);
            }
            return result;
        }
    }

    public bool IsImageBezelKey(string? key)
    {
        if (string.IsNullOrWhiteSpace(key) || string.Equals(key.Trim(), "none", StringComparison.OrdinalIgnoreCase))
        {
            return false;
        }

        EnsureLoaded();
        string trimmed = key.Trim();
        lock (_lock)
        {
            if (_entries.Any(e => string.Equals(e.Id, trimmed, StringComparison.OrdinalIgnoreCase)))
                return true;
        }
        return File.Exists(trimmed);
    }

    public BezelEntry? FindBezel(string? key)
    {
        if (string.IsNullOrWhiteSpace(key) || string.Equals(key.Trim(), "none", StringComparison.OrdinalIgnoreCase))
        {
            return null;
        }

        EnsureLoaded();
        string trimmed = key.Trim();
        lock (_lock)
        {
            var found = _entries.FirstOrDefault(e => string.Equals(e.Id, trimmed, StringComparison.OrdinalIgnoreCase));
            if (found != null) return found;
            found = _entries.FirstOrDefault(e => e.Id.EndsWith("__" + trimmed, StringComparison.OrdinalIgnoreCase));
            if (found != null) return found;
            found = _entries.FirstOrDefault(e => string.Equals(e.FullPath, trimmed, StringComparison.OrdinalIgnoreCase));
            if (found != null) return found;
        }

        if (File.Exists(trimmed))
        {
            var adhoc = BuildCustomEntryFromFile(trimmed);
            if (adhoc != null)
            {
                lock (_lock)
                {
                    if (!_entries.Any(e => string.Equals(e.Id, adhoc.Id, StringComparison.OrdinalIgnoreCase)))
                        _entries.Add(adhoc);
                }
            }
            return adhoc;
        }

        return null;
    }

    public SKBitmap? LoadBezelBitmap(string key, bool isPortrait = false)
    {
        if (string.IsNullOrWhiteSpace(key) || string.Equals(key.Trim(), "none", StringComparison.OrdinalIgnoreCase))
        {
            return null;
        }

        var entry = FindBezel(key);
        string path = isPortrait && !string.IsNullOrEmpty(entry?.PortraitFullPath) && File.Exists(entry.PortraitFullPath)
            ? entry.PortraitFullPath
            : (entry?.FullPath ?? (File.Exists(key) ? key : string.Empty));
        if (string.IsNullOrEmpty(path) || !File.Exists(path))
        {
            return null;
        }

        lock (_lock)
        {
            if (_bitmapCache.TryGetValue(path, out var cached))
            {
                return cached;
            }
        }

        SKBitmap? bmp = null;
        try
        {
            bmp = SKBitmap.Decode(path);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[BezelCatalogService] Failed to decode bezel '{path}': {ex.Message}");
        }

        lock (_lock)
        {
            if (_bitmapCache.TryGetValue(path, out var existing))
            {
                bmp?.Dispose();
                return existing;
            }
            _bitmapCache[path] = bmp;
            return bmp;
        }
    }

    public BezelEntry? ImportCustomBezel(string sourceFilePath)
    {
        if (string.IsNullOrWhiteSpace(sourceFilePath) || !File.Exists(sourceFilePath))
        {
            return null;
        }

        StormGrafxPaths.EnsureDirectories();
        string customDir = StormGrafxPaths.CustomBezelsDirectory;
        string ext = Path.GetExtension(sourceFilePath).ToLowerInvariant();
        string destPath = Path.Combine(customDir, Path.GetFileName(sourceFilePath));

        try
        {
            if (ext == ".cfg")
            {
                string cfgText = File.ReadAllText(sourceFilePath);
                File.Copy(sourceFilePath, destPath, overwrite: true);
                string? overlayRel = ParseCfgOverlayImagePath(cfgText);
                if (!string.IsNullOrWhiteSpace(overlayRel))
                {
                    string srcDir = Path.GetDirectoryName(sourceFilePath) ?? string.Empty;
                    string resolvedImg = Path.IsPathRooted(overlayRel)
                        ? overlayRel
                        : Path.GetFullPath(Path.Combine(srcDir, overlayRel));
                    if (File.Exists(resolvedImg))
                    {
                        string imgDest = Path.Combine(customDir, Path.GetFileName(resolvedImg));
                        File.Copy(resolvedImg, imgDest, overwrite: true);
                        if (!string.Equals(Path.GetFileName(resolvedImg), overlayRel, StringComparison.Ordinal))
                        {
                            string rewritten = s_cfgOverlayRegex.Replace(cfgText, $"overlay0_overlay = \"{Path.GetFileName(resolvedImg)}\"");
                            File.WriteAllText(destPath, rewritten);
                        }
                    }
                }
            }
            else if (ext is ".png" or ".webp" or ".jpg" or ".jpeg")
            {
                File.Copy(sourceFilePath, destPath, overwrite: true);
            }
            else
            {
                return null;
            }

            ReloadCatalog();
            string expectedKey = "custom:" + Path.GetFileNameWithoutExtension(destPath);
            return FindBezel(expectedKey)
                ?? _entries.FirstOrDefault(e => e.IsCustom && string.Equals(Path.GetFileNameWithoutExtension(e.FullPath), Path.GetFileNameWithoutExtension(destPath), StringComparison.OrdinalIgnoreCase));
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[BezelCatalogService] Failed importing bezel '{sourceFilePath}': {ex.Message}");
            return null;
        }
    }

    public void ReloadCatalog()
    {
        lock (_lock)
        {
            _loaded = false;
            foreach (var bmp in _bitmapCache.Values)
            {
                bmp?.Dispose();
            }
            _bitmapCache.Clear();
            _entries.Clear();
        }
        EnsureLoaded();
    }

    private void EnsureLoaded()
    {
        lock (_lock)
        {
            if (_loaded) return;
            _loaded = true;
            LoadBundledCatalogLocked();
            LoadCustomBezelsLocked();
        }
    }

    private void LoadBundledCatalogLocked()
    {
        string? assetsDir = ResolveBundledBezelsDir();
        if (string.IsNullOrEmpty(assetsDir)) return;

        string catalogPath = Path.Combine(assetsDir, "bezels_catalog.json");
        if (!File.Exists(catalogPath)) return;

        try
        {
            string json = File.ReadAllText(catalogPath);
            var list = JsonSerializer.Deserialize(json, BezelCatalogJsonContext.Default.ListBezelEntry);
            if (list == null) return;

            string assetsRoot = Directory.GetParent(assetsDir)?.FullName ?? assetsDir;
            foreach (var item in list)
            {
                if (string.IsNullOrWhiteSpace(item.Id) || string.IsNullOrWhiteSpace(item.AssetFile))
                    continue;
                string full = ResolveAssetPath(assetsRoot, assetsDir, item.AssetFile);
                if (File.Exists(full))
                {
                    item.FullPath = full;
                    string pRel = !string.IsNullOrWhiteSpace(item.PortraitAssetFile)
                        ? item.PortraitAssetFile
                        : DerivePortraitAssetRel(item.AssetFile);
                    if (!string.IsNullOrWhiteSpace(pRel))
                    {
                        string pFull = ResolveAssetPath(assetsRoot, assetsDir, pRel);
                        if (File.Exists(pFull))
                            item.PortraitFullPath = pFull;
                    }
                    item.IsCustom = false;
                    _entries.Add(item);
                }
            }
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[BezelCatalogService] Failed reading bezels_catalog.json: {ex.Message}");
        }
    }

    private void LoadCustomBezelsLocked()
    {
        var scanDirs = new[]
        {
            StormGrafxPaths.CustomBezelsDirectory,
            StormGrafxPaths.OverlaysDirectory
        };

        var claimedImages = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

        foreach (string dir in scanDirs)
        {
            if (!Directory.Exists(dir)) continue;

            foreach (string cfgFile in Directory.EnumerateFiles(dir, "*.cfg", SearchOption.TopDirectoryOnly))
            {
                try
                {
                    string cfgText = File.ReadAllText(cfgFile);
                    string? overlayRel = ParseCfgOverlayImagePath(cfgText);
                    if (string.IsNullOrWhiteSpace(overlayRel)) continue;

                    string imgPath = Path.IsPathRooted(overlayRel)
                        ? overlayRel
                        : Path.GetFullPath(Path.Combine(dir, overlayRel));
                    if (!File.Exists(imgPath)) continue;

                    claimedImages.Add(imgPath);
                    var entry = BuildCustomEntryFromFile(imgPath, Path.GetFileNameWithoutExtension(cfgFile));
                    if (entry != null && !_entries.Any(e => string.Equals(e.Id, entry.Id, StringComparison.OrdinalIgnoreCase)))
                    {
                        _entries.Add(entry);
                    }
                }
                catch
                {
                }
            }

            foreach (string imgFile in Directory.EnumerateFiles(dir, "*.*", SearchOption.TopDirectoryOnly)
                .Where(f => f.EndsWith(".png", StringComparison.OrdinalIgnoreCase)
                         || f.EndsWith(".webp", StringComparison.OrdinalIgnoreCase)))
            {
                if (claimedImages.Contains(imgFile)) continue;
                var entry = BuildCustomEntryFromFile(imgFile);
                if (entry != null && !_entries.Any(e => string.Equals(e.Id, entry.Id, StringComparison.OrdinalIgnoreCase)))
                {
                    _entries.Add(entry);
                }
            }
        }
    }

    private static string? ParseCfgOverlayImagePath(string cfgText)
    {
        var m = s_cfgOverlayRegex.Match(cfgText);
        return m.Success ? m.Groups[1].Value.Trim() : null;
    }

    private static BezelEntry? BuildCustomEntryFromFile(string imagePath, string? titleOverride = null)
    {
        try
        {
            using var bmp = SKBitmap.Decode(imagePath);
            if (bmp == null || bmp.Width < 32 || bmp.Height < 32) return null;

            ScanTransparentCutout(bmp, out int cutL, out int cutT, out int cutR, out int cutB);
            string stem = titleOverride ?? Path.GetFileNameWithoutExtension(imagePath);
            return new BezelEntry
            {
                Id = "custom:" + stem,
                System = "ALL",
                VariantStyle = "custom",
                Title = stem.Replace('_', ' ').Replace('-', ' '),
                AssetFile = Path.GetFileName(imagePath),
                CutLeft = cutL,
                CutTop = cutT,
                CutRight = cutR,
                CutBottom = cutB,
                CanvasW = bmp.Width,
                CanvasH = bmp.Height,
                AccentHex = "#38BDF8",
                IsCustom = true,
                FullPath = imagePath
            };
        }
        catch
        {
            return null;
        }
    }

    /// <summary>
    /// Scans the central region of a bezel bitmap for its transparent cutout rectangle (alpha &lt; 24).
    /// Falls back to a centered 4:3 cutout if the image has no transparent window.
    /// </summary>
    private static void ScanTransparentCutout(SKBitmap bmp, out int cutL, out int cutT, out int cutR, out int cutB)
    {
        int w = bmp.Width;
        int h = bmp.Height;
        int cx = w / 2;
        int cy = h / 2;

        // Seed search around center (with small grid fallback in case center has an overlay watermark)
        int seedX = -1, seedY = -1;
        for (int dy = -h / 8; dy <= h / 8 && seedX < 0; dy += Math.Max(1, h / 32))
        {
            for (int dx = -w / 8; dx <= w / 8; dx += Math.Max(1, w / 32))
            {
                int px = Math.Clamp(cx + dx, 0, w - 1);
                int py = Math.Clamp(cy + dy, 0, h - 1);
                if (bmp.GetPixel(px, py).Alpha < 24)
                {
                    seedX = px;
                    seedY = py;
                    break;
                }
            }
        }

        if (seedX >= 0)
        {
            int left = seedX;
            while (left > 0 && bmp.GetPixel(left - 1, seedY).Alpha < 24) left--;
            int right = seedX;
            while (right < w - 1 && bmp.GetPixel(right + 1, seedY).Alpha < 24) right++;

            int top = seedY;
            while (top > 0 && bmp.GetPixel(seedX, top - 1).Alpha < 24) top--;
            int bottom = seedY;
            while (bottom < h - 1 && bmp.GetPixel(seedX, bottom + 1).Alpha < 24) bottom++;

            if (right - left >= w * 0.25 && bottom - top >= h * 0.25)
            {
                cutL = left;
                cutT = top;
                cutR = right + 1;
                cutB = bottom + 1;
                return;
            }
        }

        int fallbackH = Math.Max(32, h - 20);
        int fallbackW = Math.Min(w - 20, (int)Math.Round(fallbackH * (4.0 / 3.0)));
        cutL = (w - fallbackW) / 2;
        cutT = (h - fallbackH) / 2;
        cutR = cutL + fallbackW;
        cutB = cutT + fallbackH;
    }

    private static string ResolveAssetPath(string assetsRoot, string assetsDir, string assetFile)
    {
        string rel = assetFile.Trim().TrimStart('.', '/', '\\')
            .Replace('/', Path.DirectorySeparatorChar)
            .Replace('\\', Path.DirectorySeparatorChar);
        string[] candidates =
        [
            Path.Combine(assetsRoot, rel),
            Path.Combine(assetsDir, rel),
            Path.Combine(assetsDir, Path.GetFileName(rel)),
        ];
        return candidates.FirstOrDefault(File.Exists) ?? candidates[0];
    }

    private static string DerivePortraitAssetRel(string assetFile)
    {
        string ext = Path.GetExtension(assetFile);
        if (string.IsNullOrEmpty(ext)) return string.Empty;
        return assetFile[..^ext.Length] + "_portrait" + ext;
    }

    private static string? ResolveBundledBezelsDir()
    {
        string[] candidates =
        [
            Path.Combine(AppContext.BaseDirectory, "assets", "bezels"),
            Path.Combine(AppContext.BaseDirectory, "bezels"),
            @"F:\STORM GRAFX\windows\src\StormGrafx.Desktop\assets\bezels",
            @"F:\STORM GRAFX\windows\assets\bezels",
            @"F:\STORM GRAFX\app\src\main\assets\bezels",
        ];
        return candidates.FirstOrDefault(Directory.Exists);
    }

    public static string MapPlatformCode(StormPlatform platform) => platform switch
    {
        StormPlatform.Tg16 => "TG16",
        StormPlatform.PcEngine => "PC_ENGINE",
        StormPlatform.TurboExpress => "TURBOEXPRESS",
        StormPlatform.TgCd => "TGCD",
        StormPlatform.PcEngineCd => "PC_ENGINE_CD",
        StormPlatform.Sgx => "SGFX",
        StormPlatform.Pcfx => "PCFX",
        StormPlatform.Pc6001 => "PC6001",
        StormPlatform.Pc6601 => "PC6601",
        StormPlatform.Pc8001 => "PC8001",
        StormPlatform.Pc8801 => "PC8801",
        StormPlatform.Pc9801 => "PC9801",
        StormPlatform.Pc9821 => "PC9821",
        _ => "TG16",
    };
}
