// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.IO.Compression;
using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Paths;

namespace StormGrafx.Core.Subsystems;

public sealed class ShaderCatalogEntry
{
    public string Id { get; set; } = string.Empty;
    public string Name { get; set; } = string.Empty;
    public string Category { get; set; } = "crt";
    public string PresetPath { get; set; } = string.Empty;
    public string Title { get; set; } = string.Empty;
    public string Group { get; set; } = string.Empty;
    public string Path { get; set; } = string.Empty;
    public string? SlangpFallback { get; set; }
    public int Passes { get; set; } = 1;
    public bool Featured { get; set; }
    public string Format { get; set; } = "slangp";

    [JsonIgnore]
    public bool IsCustom { get; set; }

    [JsonIgnore]
    public string FullPath { get; set; } = string.Empty;
}

public sealed record ShaderParameterDef(
    string Name,
    string Description,
    float DefaultValue,
    float MinValue,
    float MaxValue,
    float Step
);

public sealed class ShaderPassSpec
{
    public int Index { get; set; }
    public string ShaderPath { get; set; } = string.Empty;
    public string Alias { get; set; } = string.Empty;
    public bool? FilterLinear { get; set; }
    public string ScaleTypeX { get; set; } = "source";
    public string ScaleTypeY { get; set; } = "source";
    public float ScaleX { get; set; } = 1.0f;
    public float ScaleY { get; set; } = 1.0f;
    public string WrapMode { get; set; } = "clamp_to_edge";
    public bool SrgbFramebuffer { get; set; }
    public bool FloatFramebuffer { get; set; }
    public int FrameCountMod { get; set; }
    public string ResolvedSource { get; set; } = string.Empty;
}

public sealed class ShaderTextureSpec
{
    public string Name { get; set; } = string.Empty;
    public string Path { get; set; } = string.Empty;
    public bool Linear { get; set; } = true;
    public string WrapMode { get; set; } = "clamp_to_edge";
}

public sealed class ResolvedShaderPreset
{
    public string PresetPath { get; set; } = string.Empty;
    public string DisplayName { get; set; } = string.Empty;
    public List<ShaderPassSpec> Passes { get; } = [];
    public List<ShaderTextureSpec> Textures { get; } = [];
    public List<ShaderParameterDef> Parameters { get; } = [];
    public Dictionary<string, float> PresetParamOverrides { get; } = new(StringComparer.OrdinalIgnoreCase);
}

[JsonSourceGenerationOptions(PropertyNameCaseInsensitive = true)]
[JsonSerializable(typeof(List<ShaderCatalogEntry>))]
internal partial class ShaderCatalogJsonContext : JsonSerializerContext
{
}

/// <summary>
/// Manages RetroArch shader presets (.glsl/.glslp/.slang/.slangp/.zip), bundled shaders_catalog.json,
/// #pragma parameter metadata, #include expansion, multi-pass preset parsing, and async official
/// libretro/slang-shaders + libretro/glsl-shaders pack download.
/// </summary>
public sealed class RetroArchShaderCatalogService
{
    private static readonly Lazy<RetroArchShaderCatalogService> s_instance = new(() => new RetroArchShaderCatalogService());
    public static RetroArchShaderCatalogService Instance => s_instance.Value;

    private static readonly Regex s_pragmaParamRegex = new(
        @"^\s*#pragma\s+parameter\s+([^\s""]+)\s+""([^""]*)""\s+([+-]?(?:\d+\.?\d*|\.\d+))\s+([+-]?(?:\d+\.?\d*|\.\d+))\s+([+-]?(?:\d+\.?\d*|\.\d+))(?:\s+([+-]?(?:\d+\.?\d*|\.\d+)))?",
        RegexOptions.Compiled | RegexOptions.Multiline);

    private static readonly Regex s_includeRegex = new(
        @"^\s*#include\s+""([^""]+)""\s*$",
        RegexOptions.Compiled | RegexOptions.Multiline);

    private static readonly HttpClient s_http = new() { Timeout = TimeSpan.FromMinutes(3) };

    private readonly object _lock = new();
    private readonly List<ShaderCatalogEntry> _entries = [];
    private readonly List<string> _singleShaders = [];
    private bool _loaded;

    private RetroArchShaderCatalogService()
    {
        if (!s_http.DefaultRequestHeaders.UserAgent.Any())
        {
            s_http.DefaultRequestHeaders.UserAgent.ParseAdd("STORM-GRAFX/1.10.15");
        }
    }

    public IReadOnlyList<ShaderCatalogEntry> GetPresets()
    {
        EnsureLoaded();
        lock (_lock)
        {
            return [.. _entries];
        }
    }

    public IReadOnlyList<string> GetAvailableSingleShaders()
    {
        EnsureLoaded();
        lock (_lock)
        {
            return [.. _singleShaders];
        }
    }

    public ShaderCatalogEntry? FindPreset(string? keyOrPath)
    {
        if (string.IsNullOrWhiteSpace(keyOrPath)) return null;
        EnsureLoaded();
        string norm = NormalizePathKey(keyOrPath);
        bool bareFileName = !norm.Contains('/');
        lock (_lock)
        {
            return _entries.FirstOrDefault(e => string.Equals(e.Id, keyOrPath.Trim(), StringComparison.OrdinalIgnoreCase))
                ?? _entries.FirstOrDefault(e => string.Equals(NormalizePathKey(e.PresetPath), norm, StringComparison.OrdinalIgnoreCase))
                ?? _entries.FirstOrDefault(e => string.Equals(NormalizePathKey(e.FullPath), norm, StringComparison.OrdinalIgnoreCase))
                ?? (bareFileName
                    ? _entries.FirstOrDefault(e => string.Equals(Path.GetFileName(e.FullPath), Path.GetFileName(norm), StringComparison.OrdinalIgnoreCase))
                    : null);
        }
    }

    public static string NormalizePathKey(string? path)
    {
        if (string.IsNullOrWhiteSpace(path)) return string.Empty;
        string p = path.Trim().Replace('\\', '/');
        while (p.Contains("//", StringComparison.Ordinal))
        {
            p = p.Replace("//", "/", StringComparison.Ordinal);
        }
        return p;
    }

    public string ResolveShaderFullPath(string? pathOrRel)
    {
        if (string.IsNullOrWhiteSpace(pathOrRel)) return string.Empty;
        string raw = pathOrRel.Trim();
        if (File.Exists(raw)) return Path.GetFullPath(raw);

        string relOs = raw.Replace('/', Path.DirectorySeparatorChar).Replace('\\', Path.DirectorySeparatorChar);
        foreach (string root in GetSearchRoots())
        {
            string candidate = Path.Combine(root, relOs);
            if (File.Exists(candidate)) return Path.GetFullPath(candidate);
        }

        return string.Empty;
    }

    public ResolvedShaderPreset? ResolvePreset(string? presetOrShaderPath, IReadOnlyList<ShaderPassConfigRecord>? customOverrides = null)
    {
        bool hasCustomPasses = customOverrides != null && customOverrides.Count > 0;
        string full = ResolveShaderFullPath(presetOrShaderPath);
        if (string.IsNullOrEmpty(full) && !hasCustomPasses)
        {
            return null;
        }

        var result = new ResolvedShaderPreset
        {
            PresetPath = !string.IsNullOrEmpty(full) ? full : "custom_chain",
            DisplayName = !string.IsNullOrEmpty(full) ? Path.GetFileName(full) : "Custom Shader Chain",
        };

        if (!string.IsNullOrEmpty(full))
        {
            string ext = Path.GetExtension(full).ToLowerInvariant();
            if (ext is ".slangp" or ".glslp")
            {
                ParsePresetFile(full, result);
            }
            else if (ext is ".slang" or ".glsl")
            {
                result.Passes.Add(new ShaderPassSpec
                {
                    Index = 0,
                    ShaderPath = full,
                    FilterLinear = false,
                    ScaleTypeX = "viewport",
                    ScaleTypeY = "viewport",
                    ScaleX = 1.0f,
                    ScaleY = 1.0f,
                });
            }
        }

        if (hasCustomPasses)
        {
            result.Passes.Clear();
            for (int i = 0; i < customOverrides!.Count; i++)
            {
                var rec = customOverrides[i];
                string passFile = ResolveShaderFullPath(rec.ShaderPath);
                if (string.IsNullOrEmpty(passFile)) continue;
                bool isLast = i == customOverrides.Count - 1;
                string st = string.IsNullOrWhiteSpace(rec.ScaleType) ? (isLast ? "viewport" : "source") : rec.ScaleType.Trim().ToLowerInvariant();
                float sc = rec.Scale <= 0.05f ? 1.0f : rec.Scale;
                result.Passes.Add(new ShaderPassSpec
                {
                    Index = i,
                    ShaderPath = passFile,
                    FilterLinear = rec.FilterLinear,
                    ScaleTypeX = st,
                    ScaleTypeY = st,
                    ScaleX = sc,
                    ScaleY = sc,
                });
            }
        }

        // Fallback if .slangp failed to yield valid files but catalog entry had a fallback
        if (result.Passes.Count == 0 && !string.IsNullOrEmpty(presetOrShaderPath))
        {
            var entry = FindPreset(presetOrShaderPath);
            if (entry?.SlangpFallback != null)
            {
                string fb = ResolveShaderFullPath(entry.SlangpFallback);
                if (!string.IsNullOrEmpty(fb))
                {
                    return ResolvePreset(fb, null);
                }
            }
            return null;
        }

        var seenParams = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (var pass in result.Passes)
        {
            if (!File.Exists(pass.ShaderPath)) continue;
            string expanded = ExpandIncludes(pass.ShaderPath, 0, []);
            pass.ResolvedSource = expanded;

            foreach (Match m in s_pragmaParamRegex.Matches(expanded))
            {
                string pName = m.Groups[1].Value.Trim();
                string pDesc = m.Groups[2].Value.Trim();
                if (!float.TryParse(m.Groups[3].Value, NumberStyles.Float, CultureInfo.InvariantCulture, out float defVal)) continue;
                if (!float.TryParse(m.Groups[4].Value, NumberStyles.Float, CultureInfo.InvariantCulture, out float minVal)) minVal = defVal;
                if (!float.TryParse(m.Groups[5].Value, NumberStyles.Float, CultureInfo.InvariantCulture, out float maxVal)) maxVal = defVal;
                float stepVal = m.Groups[6].Success && float.TryParse(m.Groups[6].Value, NumberStyles.Float, CultureInfo.InvariantCulture, out float stVal)
                    ? stVal
                    : Math.Max(0.01f, (maxVal - minVal) / 100f);

                if (result.PresetParamOverrides.TryGetValue(pName, out float presetOverride))
                {
                    defVal = presetOverride;
                }

                if (maxVal > minVal && seenParams.Add(pName))
                {
                    result.Parameters.Add(new ShaderParameterDef(pName, string.IsNullOrWhiteSpace(pDesc) ? pName : pDesc, defVal, minVal, maxVal, Math.Max(0.001f, stepVal)));
                }
            }
        }

        return result;
    }

    public static string ExpandIncludes(string filePath, int depth, HashSet<string> stack)
    {
        if (depth > 16 || !File.Exists(filePath)) return string.Empty;
        string full = Path.GetFullPath(filePath);
        if (!stack.Add(full)) return string.Empty;

        try
        {
            string dir = Path.GetDirectoryName(full) ?? string.Empty;
            string text = File.ReadAllText(full);
            string expanded = s_includeRegex.Replace(text, m =>
            {
                string rel = m.Groups[1].Value.Trim().Replace('/', Path.DirectorySeparatorChar).Replace('\\', Path.DirectorySeparatorChar);
                string incPath = Path.GetFullPath(Path.Combine(dir, rel));
                if (!File.Exists(incPath))
                {
                    return $"// missing include: {m.Groups[1].Value}";
                }
                return ExpandIncludes(incPath, depth + 1, stack);
            });
            return expanded;
        }
        finally
        {
            stack.Remove(full);
        }
    }

    public async Task<string?> ImportShaderAsync(string sourceFilePath)
    {
        if (string.IsNullOrWhiteSpace(sourceFilePath) || !File.Exists(sourceFilePath))
            return null;

        StormGrafxPaths.EnsureDirectories();
        string ext = Path.GetExtension(sourceFilePath).ToLowerInvariant();
        string customRoot = StormGrafxPaths.CustomShadersDirectory;

        try
        {
            if (ext == ".zip")
            {
                string stem = StormGrafxPaths.SanitizeFileKey(Path.GetFileNameWithoutExtension(sourceFilePath));
                string destDir = Path.Combine(customRoot, stem);
                if (Directory.Exists(destDir)) Directory.Delete(destDir, recursive: true);
                Directory.CreateDirectory(destDir);
                await Task.Run(() => ZipFile.ExtractToDirectory(sourceFilePath, destDir, overwriteFiles: true));
                ReloadCatalog();

                string? firstPreset = Directory.EnumerateFiles(destDir, "*.slangp", SearchOption.AllDirectories)
                    .Concat(Directory.EnumerateFiles(destDir, "*.glslp", SearchOption.AllDirectories))
                    .Concat(Directory.EnumerateFiles(destDir, "*.slang", SearchOption.AllDirectories))
                    .Concat(Directory.EnumerateFiles(destDir, "*.glsl", SearchOption.AllDirectories))
                    .FirstOrDefault();
                return firstPreset;
            }

            if (ext is ".slangp" or ".glslp")
            {
                string srcDir = Path.GetDirectoryName(sourceFilePath) ?? string.Empty;
                string stem = StormGrafxPaths.SanitizeFileKey(Path.GetFileNameWithoutExtension(sourceFilePath));
                string destDir = Path.Combine(customRoot, stem);
                Directory.CreateDirectory(destDir);
                string destPreset = Path.Combine(destDir, Path.GetFileName(sourceFilePath));
                string rawPreset = await File.ReadAllTextAsync(sourceFilePath);
                await File.WriteAllTextAsync(destPreset, rawPreset);

                // Copy referenced shader files & textures preserving relative layout
                var kv = ParseIniPairs(rawPreset);
                foreach (var pair in kv)
                {
                    if (pair.Key.StartsWith("shader", StringComparison.OrdinalIgnoreCase) && !string.Equals(pair.Key, "shaders", StringComparison.OrdinalIgnoreCase)
                        || pair.Value.EndsWith(".png", StringComparison.OrdinalIgnoreCase)
                        || pair.Value.EndsWith(".jpg", StringComparison.OrdinalIgnoreCase)
                        || pair.Value.EndsWith(".webp", StringComparison.OrdinalIgnoreCase))
                    {
                        CopyReferencedRelativeAsset(srcDir, destDir, pair.Value);
                    }
                }
                ReloadCatalog();
                return destPreset;
            }

            if (ext is ".slang" or ".glsl")
            {
                string destFile = Path.Combine(customRoot, Path.GetFileName(sourceFilePath));
                File.Copy(sourceFilePath, destFile, overwrite: true);
                string srcDir = Path.GetDirectoryName(sourceFilePath) ?? string.Empty;
                string content = await File.ReadAllTextAsync(sourceFilePath);
                foreach (Match m in s_includeRegex.Matches(content))
                {
                    CopyReferencedRelativeAsset(srcDir, customRoot, m.Groups[1].Value.Trim());
                }
                ReloadCatalog();
                return destFile;
            }
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[RetroArchShaderCatalogService] Import failed '{sourceFilePath}': {ex.Message}");
        }

        return null;
    }

    public async Task<(bool Ok, string Message)> DownloadRetroArchShaderPacksAsync(IProgress<string>? progress = null, CancellationToken ct = default)
    {
        StormGrafxPaths.EnsureDirectories();
        string packDir = StormGrafxPaths.RetroArchPackDirectory;

        var packs = new (string Name, string Url, string Folder)[]
        {
            ("libretro/slang-shaders", "https://github.com/libretro/slang-shaders/archive/refs/heads/master.zip", Path.Combine(packDir, "slang-shaders")),
            ("libretro/glsl-shaders", "https://github.com/libretro/glsl-shaders/archive/refs/heads/master.zip", Path.Combine(packDir, "glsl-shaders")),
        };

        int downloaded = 0;
        foreach (var pack in packs)
        {
            ct.ThrowIfCancellationRequested();
            progress?.Report($"Downloading {pack.Name}...");
            string tmpZip = Path.Combine(StormGrafxPaths.CacheDirectory, $"{StormGrafxPaths.SanitizeFileKey(pack.Name)}.zip");
            try
            {
                using var resp = await s_http.GetAsync(pack.Url, HttpCompletionOption.ResponseHeadersRead, ct);
                resp.EnsureSuccessStatusCode();
                await using (var fs = File.Create(tmpZip))
                await using (var net = await resp.Content.ReadAsStreamAsync(ct))
                {
                    await net.CopyToAsync(fs, ct);
                }

                progress?.Report($"Extracting {pack.Name}...");
                if (Directory.Exists(pack.Folder))
                {
                    Directory.Delete(pack.Folder, recursive: true);
                }
                Directory.CreateDirectory(pack.Folder);
                await Task.Run(() => ZipFile.ExtractToDirectory(tmpZip, pack.Folder, overwriteFiles: true), ct);
                downloaded++;
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine($"[RetroArchShaderCatalogService] Pack download '{pack.Name}' error: {ex.Message}");
            }
            finally
            {
                try { if (File.Exists(tmpZip)) File.Delete(tmpZip); } catch { }
            }
        }

        ReloadCatalog();
        if (downloaded == 0)
        {
            return (false, "Download failed");
        }
        return (true, $"Installed {downloaded} RetroArch packs ({_entries.Count} presets)");
    }

    public void ReloadCatalog()
    {
        lock (_lock)
        {
            _loaded = false;
            _entries.Clear();
            _singleShaders.Clear();
        }
        EnsureLoaded();
    }

    private void EnsureLoaded()
    {
        lock (_lock)
        {
            if (_loaded) return;
            _loaded = true;
            LoadCatalogLocked();
        }
    }

    private void LoadCatalogLocked()
    {
        string? bundledDir = ResolveBundledShadersDir();
        bool bundledCatalogLoaded = false;
        var seenIds = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var seenPresetPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        if (!string.IsNullOrEmpty(bundledDir))
        {
            string catFile = Path.Combine(bundledDir, "shaders_catalog.json");
            if (File.Exists(catFile))
            {
                try
                {
                    string json = File.ReadAllText(catFile);
                    var items = JsonSerializer.Deserialize(json, ShaderCatalogJsonContext.Default.ListShaderCatalogEntry);
                    if (items != null)
                    {
                        bundledCatalogLoaded = items.Count > 0;
                        foreach (var item in items)
                        {
                            if (string.IsNullOrWhiteSpace(item.Name) && !string.IsNullOrWhiteSpace(item.Title)) item.Name = item.Title;
                            if (string.IsNullOrWhiteSpace(item.PresetPath) && !string.IsNullOrWhiteSpace(item.Path)) item.PresetPath = item.Path;
                            if (!string.IsNullOrWhiteSpace(item.Group) && (string.IsNullOrWhiteSpace(item.Category) || string.Equals(item.Category, "crt", StringComparison.OrdinalIgnoreCase) && !string.Equals(item.Group, "crt", StringComparison.OrdinalIgnoreCase)))
                            {
                                item.Category = item.Group;
                            }
                            string resolved = string.Empty;
                            if (item.PresetPath.EndsWith(".glsl", StringComparison.OrdinalIgnoreCase)
                                && !string.IsNullOrWhiteSpace(item.SlangpFallback))
                            {
                                resolved = ResolveShaderFullPath(item.SlangpFallback);
                                if (!string.IsNullOrEmpty(resolved))
                                {
                                    item.PresetPath = item.SlangpFallback;
                                    item.Format = "slangp";
                                }
                            }
                            if (string.IsNullOrEmpty(resolved))
                            {
                                resolved = ResolveShaderFullPath(item.PresetPath);
                            }
                            if (string.IsNullOrEmpty(resolved) && !string.IsNullOrWhiteSpace(item.SlangpFallback))
                            {
                                resolved = ResolveShaderFullPath(item.SlangpFallback);
                                if (!string.IsNullOrEmpty(resolved))
                                {
                                    item.PresetPath = item.SlangpFallback;
                                }
                            }
                            if (!string.IsNullOrEmpty(resolved))
                            {
                                string normFull = Path.GetFullPath(resolved);
                                if (!string.IsNullOrWhiteSpace(item.Id) && !seenIds.Add(item.Id.Trim())) continue;
                                if (!seenPresetPaths.Add(normFull)) continue;
                                item.FullPath = normFull;
                                item.IsCustom = false;
                                _entries.Add(item);
                            }
                        }
                    }
                }
                catch (Exception ex)
                {
                    Console.Error.WriteLine($"[RetroArchShaderCatalogService] Failed reading shaders_catalog.json: {ex.Message}");
                }
            }
        }

        // Scan user custom shaders and downloaded RetroArch packs (skip extra preset scan on bundledDir when catalog JSON loaded)
        var seenSingle = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

        foreach (string root in GetSearchRoots())
        {
            if (!Directory.Exists(root)) continue;
            bool isBundled = !string.IsNullOrEmpty(bundledDir) &&
                string.Equals(Path.GetFullPath(root), Path.GetFullPath(bundledDir), StringComparison.OrdinalIgnoreCase);
            bool isUserDir = root.StartsWith(StormGrafxPaths.ShadersDirectory, StringComparison.OrdinalIgnoreCase);

            foreach (string file in Directory.EnumerateFiles(root, "*.*", SearchOption.AllDirectories))
            {
                string ext = Path.GetExtension(file).ToLowerInvariant();
                if (ext is ".slang" or ".glsl")
                {
                    string full = Path.GetFullPath(file);
                    if (seenSingle.Add(full))
                    {
                        _singleShaders.Add(full);
                    }
                    if (isUserDir && seenPresetPaths.Add(full))
                    {
                        string uid = "user:" + Path.GetRelativePath(root, full).Replace('\\', '/');
                        if (seenIds.Add(uid))
                        {
                            _entries.Add(new ShaderCatalogEntry
                            {
                                Id = uid,
                                Name = Path.GetFileName(full),
                                Category = "custom",
                                PresetPath = full,
                                Passes = 1,
                                Format = ext.TrimStart('.'),
                                IsCustom = true,
                                FullPath = full
                            });
                        }
                    }
                }
                else if (ext is ".slangp" or ".glslp")
                {
                    if (isBundled && bundledCatalogLoaded) continue;
                    string full = Path.GetFullPath(file);
                    if (seenPresetPaths.Add(full))
                    {
                        string pid = (isUserDir ? "user:" : "extra:") + Path.GetRelativePath(root, full).Replace('\\', '/');
                        if (seenIds.Add(pid))
                        {
                            _entries.Add(new ShaderCatalogEntry
                            {
                                Id = pid,
                                Name = Path.GetFileNameWithoutExtension(full),
                                Category = isUserDir ? "custom" : InferCategory(full),
                                PresetPath = full,
                                Passes = 1,
                                Format = ext.TrimStart('.'),
                                IsCustom = isUserDir,
                                FullPath = full
                            });
                        }
                    }
                }
            }
        }

        _singleShaders.Sort(StringComparer.OrdinalIgnoreCase);
    }

    private static void ParsePresetFile(string presetFile, ResolvedShaderPreset result)
    {
        string dir = Path.GetDirectoryName(presetFile) ?? string.Empty;
        string content = File.ReadAllText(presetFile);
        var kv = ParseIniPairs(content);

        int count = 0;
        if (kv.TryGetValue("shaders", out string? countStr) && int.TryParse(countStr, out int parsedCount))
        {
            count = Math.Clamp(parsedCount, 0, 16);
        }
        else
        {
            for (int k = 0; k < 16; k++)
            {
                if (kv.ContainsKey($"shader{k}")) count = k + 1;
            }
        }

        for (int i = 0; i < count; i++)
        {
            if (!kv.TryGetValue($"shader{i}", out string? relPath) || string.IsNullOrWhiteSpace(relPath))
                continue;

            string passPath = ResolveRelativeFile(dir, relPath);
            if (string.IsNullOrEmpty(passPath)) continue;

            var spec = new ShaderPassSpec
            {
                Index = i,
                ShaderPath = passPath,
                Alias = kv.TryGetValue($"alias{i}", out string? al) ? al : string.Empty,
                FilterLinear = kv.TryGetValue($"filter_linear{i}", out string? fl) ? ParseBool(fl) : null,
                WrapMode = kv.TryGetValue($"wrap_mode{i}", out string? wm) ? wm.ToLowerInvariant() : "clamp_to_edge",
                SrgbFramebuffer = kv.TryGetValue($"srgb_framebuffer{i}", out string? srgb) && ParseBool(srgb),
                FloatFramebuffer = kv.TryGetValue($"float_framebuffer{i}", out string? ffb) && ParseBool(ffb),
                FrameCountMod = kv.TryGetValue($"frame_count_mod{i}", out string? fcm) && int.TryParse(fcm, out int mod) ? mod : 0,
            };

            string defaultScaleType = kv.TryGetValue($"scale_type{i}", out string? st) ? st.ToLowerInvariant() : (i == count - 1 ? "viewport" : "source");
            spec.ScaleTypeX = kv.TryGetValue($"scale_type_x{i}", out string? stx) ? stx.ToLowerInvariant() : defaultScaleType;
            spec.ScaleTypeY = kv.TryGetValue($"scale_type_y{i}", out string? sty) ? sty.ToLowerInvariant() : defaultScaleType;

            float defaultScale = kv.TryGetValue($"scale{i}", out string? sc) && TryParseFloat(sc, out float fsc) ? fsc : 1.0f;
            spec.ScaleX = kv.TryGetValue($"scale_x{i}", out string? scx) && TryParseFloat(scx, out float fscx) ? fscx : defaultScale;
            spec.ScaleY = kv.TryGetValue($"scale_y{i}", out string? scy) && TryParseFloat(scy, out float fscy) ? fscy : defaultScale;

            result.Passes.Add(spec);
        }

        if (kv.TryGetValue("textures", out string? texList) && !string.IsNullOrWhiteSpace(texList))
        {
            foreach (string rawName in texList.Split(';', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
            {
                if (kv.TryGetValue(rawName, out string? texRel))
                {
                    string texPath = ResolveRelativeFile(dir, texRel);
                    if (!string.IsNullOrEmpty(texPath))
                    {
                        result.Textures.Add(new ShaderTextureSpec
                        {
                            Name = rawName,
                            Path = texPath,
                            Linear = !kv.TryGetValue($"{rawName}_linear", out string? lin) || ParseBool(lin),
                            WrapMode = kv.TryGetValue($"{rawName}_wrap_mode", out string? wm) ? wm.ToLowerInvariant() : "clamp_to_edge"
                        });
                    }
                }
            }
        }

        // Capture any parameter overrides in the preset file
        foreach (var pair in kv)
        {
            if (TryParseFloat(pair.Value, out float pVal)
                && !pair.Key.StartsWith("shader", StringComparison.OrdinalIgnoreCase)
                && !pair.Key.StartsWith("scale", StringComparison.OrdinalIgnoreCase)
                && !pair.Key.StartsWith("filter_linear", StringComparison.OrdinalIgnoreCase)
                && !pair.Key.StartsWith("frame_count_mod", StringComparison.OrdinalIgnoreCase))
            {
                result.PresetParamOverrides[pair.Key] = pVal;
            }
        }
    }

    private static Dictionary<string, string> ParseIniPairs(string content)
    {
        var dict = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        using var sr = new StringReader(content);
        string? line;
        while ((line = sr.ReadLine()) != null)
        {
            string trimmed = line.Trim();
            if (string.IsNullOrEmpty(trimmed) || trimmed.StartsWith('#') || trimmed.StartsWith("//") || trimmed.StartsWith(';'))
                continue;
            int eq = trimmed.IndexOf('=');
            if (eq <= 0) continue;

            string key = trimmed[..eq].Trim();
            string val = trimmed[(eq + 1)..].Trim();
            if (val.StartsWith('"'))
            {
                int endQ = val.IndexOf('"', 1);
                val = endQ > 0 ? val[1..endQ] : val.Trim('"');
            }
            else
            {
                int commentIdx = val.IndexOf('#');
                if (commentIdx >= 0) val = val[..commentIdx].Trim();
                int slComment = val.IndexOf("//", StringComparison.Ordinal);
                if (slComment >= 0) val = val[..slComment].Trim();
            }
            dict[key] = val.Trim();
        }
        return dict;
    }

    private static string ResolveRelativeFile(string baseDir, string rel)
    {
        string osRel = rel.Replace('/', Path.DirectorySeparatorChar).Replace('\\', Path.DirectorySeparatorChar);
        string direct = Path.IsPathRooted(osRel) ? osRel : Path.GetFullPath(Path.Combine(baseDir, osRel));
        if (File.Exists(direct)) return direct;
        return Instance.ResolveShaderFullPath(rel);
    }

    private static void CopyReferencedRelativeAsset(string srcDir, string destDir, string relPath)
    {
        try
        {
            string cleanRel = relPath.Replace('/', Path.DirectorySeparatorChar).Replace('\\', Path.DirectorySeparatorChar).TrimStart(Path.DirectorySeparatorChar);
            string srcFile = Path.GetFullPath(Path.Combine(srcDir, cleanRel));
            if (!File.Exists(srcFile)) return;
            string dstFile = Path.GetFullPath(Path.Combine(destDir, cleanRel));
            if (!dstFile.StartsWith(destDir, StringComparison.OrdinalIgnoreCase))
            {
                dstFile = Path.Combine(destDir, Path.GetFileName(srcFile));
            }
            Directory.CreateDirectory(Path.GetDirectoryName(dstFile)!);
            File.Copy(srcFile, dstFile, overwrite: true);
        }
        catch
        {
        }
    }

    private static bool ParseBool(string val) =>
        string.Equals(val, "true", StringComparison.OrdinalIgnoreCase)
        || string.Equals(val, "1", StringComparison.OrdinalIgnoreCase);

    private static bool TryParseFloat(string val, out float result) =>
        float.TryParse(val, NumberStyles.Float, CultureInfo.InvariantCulture, out result);

    private static string InferCategory(string path)
    {
        string p = path.Replace('\\', '/').ToLowerInvariant();
        if (p.Contains("/crt/")) return "crt";
        if (p.Contains("/handheld/") || p.Contains("dot.")) return "handheld";
        if (p.Contains("/pixel") || p.Contains("nearest") || p.Contains("sharp-bilinear") || p.Contains("pixellate")) return "pixel";
        if (p.Contains("/edge-smoothing/") || p.Contains("/anti-aliasing/") || p.Contains("/sharpen/") || p.Contains("xbr") || p.Contains("hq") || p.Contains("fsr") || p.Contains("scalefx")) return "upscale_aa";
        if (p.Contains("/ntsc/") || p.Contains("/vhs/") || p.Contains("ntsc") || p.Contains("vhs") || p.Contains("bloom")) return "analog_fx";
        return "analog_fx";
    }

    private static IEnumerable<string> GetSearchRoots()
    {
        string? bundled = ResolveBundledShadersDir();
        if (!string.IsNullOrEmpty(bundled)) yield return bundled;
        if (Directory.Exists(StormGrafxPaths.CustomShadersDirectory)) yield return StormGrafxPaths.CustomShadersDirectory;
        if (Directory.Exists(StormGrafxPaths.RetroArchPackDirectory)) yield return StormGrafxPaths.RetroArchPackDirectory;
        if (Directory.Exists(StormGrafxPaths.ShadersDirectory)) yield return StormGrafxPaths.ShadersDirectory;
    }

    private static string? ResolveBundledShadersDir()
    {
        string[] candidates =
        [
            Path.Combine(AppContext.BaseDirectory, "assets", "shaders"),
            Path.Combine(AppContext.BaseDirectory, "shaders"),
            @"F:\STORM GRAFX\windows\src\StormGrafx.Desktop\assets\shaders",
            @"F:\STORM GRAFX\windows\assets\shaders",
        ];
        return candidates.FirstOrDefault(Directory.Exists);
    }
}
