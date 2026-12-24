// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;
using StormGrafx.Core.Subsystems;

namespace StormGrafx.Core.Library;

public enum GrafxPlatformFilter
{
    All = 0,
    Tg16 = 1,
    TgCd = 2,
    Sgx = 3,
    TurboExpress = 4,
    Pcfx = 5,
    Pc6001 = 6,
    Pc6601 = 7,
    Pc8001 = 8,
    Pc8801 = 9,
    Pc9801 = 10,
    Pc9821 = 11,
    PcEngine = 12,
    PcEngineCd = 13,
    Favorites = 100,
    RecentlyPlayed = 101,
    RusTranslations = 102,
    WithAchievements = 103,
}

public enum GrafxSortMode
{
    Title = 0,
    RecentlyPlayed = 1,
    MostPlayed = 2,
    FileSize = 3,
    Platform = 4,
}

public enum BiosPolicy
{
    NotRequired = 0,
    BuiltinCompatible = 1,
    Required = 2,
}

public enum BiosStatusKind
{
    NotRequired = 0,
    VerifiedReal = 1,
    BuiltinCompatible = 2,
    MissingRequired = 3,
    OptionalMissing = 4,
}

public sealed record BiosFileEntryReport(
    string Id,
    string ExpectedFile,
    string ExpectedMd5,
    uint ExpectedSize,
    bool Required,
    bool HasBuiltinFallback,
    BiosStatusKind Status,
    string FoundPath,
    string FoundMd5,
    ulong FoundSize,
    string Description
);

public sealed record SystemBiosReport(
    StormPlatform Platform,
    string PlatformName,
    BiosPolicy Policy,
    bool LaunchBlocked,
    bool HasBuiltinFallback,
    string Summary,
    IReadOnlyList<BiosFileEntryReport> Entries
)
{
    public bool IsReady => !LaunchBlocked;
    public IReadOnlyList<string> ExpectedFiles => Entries.Select(e => e.ExpectedFile).ToList();
    public IReadOnlyList<string> FoundFiles => Entries
        .Where(e => !string.IsNullOrWhiteSpace(e.FoundPath))
        .Select(e => Path.GetFileName(e.FoundPath))
        .ToList();
}

/// <summary>
/// Inspects and imports NEC BIOS files via storm_grafx_check_bios for all 11 NEC systems.
/// </summary>
public static class BiosInspection
{
    private static readonly Dictionary<string, string> s_knownMd5Map = new(StringComparer.OrdinalIgnoreCase)
    {
        ["ff1a674273fe3540ccef576376407d1d"] = "syscard3.pce",
        ["38179df8f4ac870017db21ebcbf53114"] = "syscard3.pce",
        ["522911257206792a6a2a8f635116380a"] = "syscard2.pce",
        ["2b5b75fe22f5dc7156f9220e88869d73"] = "syscard1.pce",
        ["08e36edbea28a017f79f8d4f7ff9b6d7"] = "pcfx.rom",
        ["e4be1f9e3cf46719a115e93fb8e3136b"] = "pcfxv101.bin",
    };

    public static BiosPolicy GetPolicy(StormPlatform platform) => platform switch
    {
        StormPlatform.TgCd or StormPlatform.Pcfx or StormPlatform.Pc8001 or StormPlatform.Pc8801 => BiosPolicy.Required,
        StormPlatform.Pc6001 or StormPlatform.Pc6601 or StormPlatform.Pc9801 or StormPlatform.Pc9821 => BiosPolicy.BuiltinCompatible,
        _ => BiosPolicy.NotRequired,
    };

    public static IReadOnlyList<string> ExpectedFilesFor(StormPlatform platform) => platform switch
    {
        StormPlatform.TgCd => ["syscard3.pce", "syscard2.pce", "syscard1.pce", "gexpress.pce"],
        StormPlatform.Pcfx => ["pcfx.rom", "pcfxv101.bin"],
        StormPlatform.Pc6001 => ["BASICROM.60", "CGROM60.60"],
        StormPlatform.Pc6601 => ["BASICROM.66", "CGROM66.66"],
        StormPlatform.Pc8001 => ["n88n.rom", "n80.rom", "disk.rom"],
        StormPlatform.Pc8801 => ["n88.rom", "n88_0.rom", "n88_1.rom", "n88_2.rom", "n88_3.rom", "disk.rom"],
        StormPlatform.Pc9801 => ["bios.rom", "font.bmp", "sound.rom"],
        StormPlatform.Pc9821 => ["bios9821.rom", "font.bmp", "sound.rom"],
        _ => [],
    };

    public static SystemBiosReport InspectSystem(StormPlatform platform, string? biosDir = null)
    {
        string effectiveDir = string.IsNullOrWhiteSpace(biosDir) ? StormGrafxPaths.BiosDirectory : biosDir.Trim();
        try { Directory.CreateDirectory(effectiveDir); } catch { }

        BiosPolicy policy = GetPolicy(platform);
        string platName = GrafxRomRecord.GetPlatformFullName(platform);

        if (NativeCoreBindings.IsAvailable)
        {
            int rc = NativeCoreBindings.CheckBiosJson(platform, effectiveDir, out string json);
            if (!string.IsNullOrWhiteSpace(json))
            {
                try
                {
                    using var doc = JsonDocument.Parse(json);
                    var root = doc.RootElement;
                    bool launchBlocked = root.TryGetProperty("launchBlocked", out var lbEl) && lbEl.ValueKind == JsonValueKind.True;
                    if (rc == NativeCoreBindings.StormErrBiosMissing) launchBlocked = true;
                    bool hasBuiltin = root.TryGetProperty("hasBuiltinFallback", out var hbEl) && hbEl.ValueKind == JsonValueKind.True;
                    string summary = root.TryGetProperty("summary", out var sumEl) ? (sumEl.GetString() ?? string.Empty) : string.Empty;

                    var entries = new List<BiosFileEntryReport>();
                    if (root.TryGetProperty("entries", out var arrEl) && arrEl.ValueKind == JsonValueKind.Array)
                    {
                        foreach (var e in arrEl.EnumerateArray())
                        {
                            string stStr = e.TryGetProperty("status", out var stEl) ? (stEl.GetString() ?? "NOT_REQUIRED") : "NOT_REQUIRED";
                            BiosStatusKind st = stStr switch
                            {
                                "VERIFIED_REAL" => BiosStatusKind.VerifiedReal,
                                "BUILTIN_COMPATIBLE" => BiosStatusKind.BuiltinCompatible,
                                "MISSING_REQUIRED" => BiosStatusKind.MissingRequired,
                                "OPTIONAL_MISSING" => BiosStatusKind.OptionalMissing,
                                _ => BiosStatusKind.NotRequired,
                            };
                            entries.Add(new BiosFileEntryReport(
                                Id: GetJsonString(e, "id"),
                                ExpectedFile: GetJsonString(e, "expectedFile"),
                                ExpectedMd5: GetJsonString(e, "expectedMd5"),
                                ExpectedSize: (uint)GetJsonLong(e, "expectedSize"),
                                Required: e.TryGetProperty("required", out var reqEl) && reqEl.ValueKind == JsonValueKind.True,
                                HasBuiltinFallback: e.TryGetProperty("hasBuiltinFallback", out var bfEl) && bfEl.ValueKind == JsonValueKind.True,
                                Status: st,
                                FoundPath: GetJsonString(e, "foundPath"),
                                FoundMd5: GetJsonString(e, "foundMd5"),
                                FoundSize: (ulong)GetJsonLong(e, "foundSize"),
                                Description: GetJsonString(e, "description")));
                        }
                    }

                    return new SystemBiosReport(
                        Platform: platform,
                        PlatformName: platName,
                        Policy: policy,
                        LaunchBlocked: launchBlocked,
                        HasBuiltinFallback: hasBuiltin,
                        Summary: summary,
                        Entries: entries);
                }
                catch
                {
                }
            }
        }

        return InspectManagedFallback(platform, platName, policy, effectiveDir);
    }

    public static IReadOnlyList<SystemBiosReport> InspectAllSystems(string? biosDir = null)
    {
        var list = new List<SystemBiosReport>(GrafxAppSettings.AllNecPlatforms.Length);
        foreach (var plat in GrafxAppSettings.AllNecPlatforms)
        {
            list.Add(InspectSystem(plat, biosDir));
        }
        return list;
    }

    public static (bool Success, string TargetFileName, string Md5, string TargetPath) ImportBiosFile(string sourceFilePath, string? biosDir = null)
    {
        if (string.IsNullOrWhiteSpace(sourceFilePath) || !File.Exists(sourceFilePath))
        {
            return (false, string.Empty, string.Empty, string.Empty);
        }

        string effectiveDir = string.IsNullOrWhiteSpace(biosDir) ? StormGrafxPaths.BiosDirectory : biosDir.Trim();
        Directory.CreateDirectory(effectiveDir);

        byte[] bytes = File.ReadAllBytes(sourceFilePath);
        string origName = Path.GetFileName(sourceFilePath);
        string md5 = Convert.ToHexStringLower(MD5.HashData(bytes));
        string targetName = ClassifyBiosFilename(origName, bytes.Length, md5);
        string destPath = Path.Combine(effectiveDir, targetName);
        File.WriteAllBytes(destPath, bytes);
        return (true, targetName, md5, destPath);
    }

    private static string ClassifyBiosFilename(string origName, int sizeBytes, string md5)
    {
        if (s_knownMd5Map.TryGetValue(md5, out string? mapped)) return mapped;
        string lower = origName.ToLowerInvariant();
        if (lower.Contains("pcfx") && sizeBytes >= 900_000) return "pcfx.rom";
        if ((lower.Contains("syscard") || lower.Contains("scd")) && sizeBytes is >= 200_000 and <= 300_000)
        {
            if (lower.Contains('1')) return "syscard1.pce";
            if (lower.Contains('2')) return "syscard2.pce";
            return "syscard3.pce";
        }
        if (sizeBytes == 1_048_576 && !lower.Contains("n88")) return "pcfx.rom";
        if (sizeBytes == 262_144 && (lower.EndsWith(".pce") || lower.EndsWith(".bin") || lower.Contains("card"))) return "syscard3.pce";
        return string.IsNullOrWhiteSpace(origName) ? $"bios_{md5[..8]}.rom" : origName;
    }

    private static SystemBiosReport InspectManagedFallback(StormPlatform platform, string platName, BiosPolicy policy, string effectiveDir)
    {
        var expected = ExpectedFilesFor(platform);
        var entries = new List<BiosFileEntryReport>(expected.Count);
        string[] existingFiles = Directory.Exists(effectiveDir)
            ? Directory.EnumerateFiles(effectiveDir, "*.*", new EnumerationOptions
            {
                RecurseSubdirectories = true,
                IgnoreInaccessible = true,
                AttributesToSkip = FileAttributes.System | FileAttributes.Hidden
            }).ToArray()
            : [];

        bool hasRequired = policy == BiosPolicy.Required;
        bool hasBuiltin = policy == BiosPolicy.BuiltinCompatible;
        int foundRequired = 0;

        foreach (string exp in expected)
        {
            string? match = existingFiles.FirstOrDefault(f => string.Equals(Path.GetFileName(f), exp, StringComparison.OrdinalIgnoreCase));
            bool found = !string.IsNullOrEmpty(match);
            if (found && hasRequired) foundRequired++;

            BiosStatusKind st = found
                ? BiosStatusKind.VerifiedReal
                : (hasBuiltin ? BiosStatusKind.BuiltinCompatible : (hasRequired ? BiosStatusKind.MissingRequired : BiosStatusKind.NotRequired));

            entries.Add(new BiosFileEntryReport(
                Id: exp,
                ExpectedFile: exp,
                ExpectedMd5: string.Empty,
                ExpectedSize: 0,
                Required: hasRequired,
                HasBuiltinFallback: hasBuiltin,
                Status: st,
                FoundPath: match ?? string.Empty,
                FoundMd5: string.Empty,
                FoundSize: found && match != null ? (ulong)new FileInfo(match).Length : 0UL,
                Description: exp));
        }

        bool blocked = hasRequired && foundRequired == 0;
        string summary = policy switch
        {
            BiosPolicy.NotRequired => "No BIOS required.",
            BiosPolicy.BuiltinCompatible => "Built-in compatible/HLE BIOS active.",
            BiosPolicy.Required => blocked ? $"Required BIOS missing for {platName}." : "Required BIOS verified.",
            _ => string.Empty,
        };

        return new SystemBiosReport(platform, platName, policy, blocked, hasBuiltin, summary, entries);
    }

    private static string GetJsonString(JsonElement el, string prop) =>
        el.TryGetProperty(prop, out var p) && p.ValueKind == JsonValueKind.String ? (p.GetString() ?? string.Empty) : string.Empty;

    private static long GetJsonLong(JsonElement el, string prop) =>
        el.TryGetProperty(prop, out var p) && p.ValueKind == JsonValueKind.Number && p.TryGetInt64(out long v) ? v : 0L;
}

/// <summary>
/// Scans user ROM folders for all 18+ NEC media extensions (.pce, .sgx, .hes, .pcfx, .cue, .ccd, .chd,
/// .iso, .toc, .p6, .cas, .wav, .d88, .t88, .n88, .fdi, .hdm, .xdf, .2hd, .nfd, .hdi, .nhd, .vhd, .zip, .7z),
/// suppresses CUE-companion .bin/.img/.iso files, detects NEC platform via extension + storm_grafx_inspect_rom_file,
/// and caches Libretro / RetroAchievements boxart.
/// </summary>
public sealed partial class GrafxRomLibrary
{
    public static readonly string[] NecMediaExtensions =
    [
        ".pce", ".sgx", ".hes", ".pcfx",
        ".cue", ".ccd", ".chd", ".iso", ".img", ".toc", ".m3u",
        ".p6", ".p6t", ".cas", ".wav",
        ".d88", ".88d", ".t88", ".n88", ".cmt", ".n80",
        ".fdi", ".hdm", ".xdf", ".2hd", ".nfd", ".hdi", ".nhd", ".vhd", ".d98", ".thd", ".fdd", ".nfdi",
        ".rom", ".bin",
    ];

    public static readonly string[] ArchiveExtensions = [".zip", ".7z"];

    private static readonly HashSet<string> s_necExtensionSet = new(NecMediaExtensions, StringComparer.OrdinalIgnoreCase);
    private static readonly HashSet<string> s_archiveExtensionSet = new(ArchiveExtensions, StringComparer.OrdinalIgnoreCase);

    private static readonly Regex s_parensTagRegex = new(@"\s*[\(\[][^\)\]]*[\)\]]", RegexOptions.Compiled);
    private static readonly Regex s_nonAlnumRegex = new(@"[^a-z0-9]+", RegexOptions.Compiled);
    private static readonly Regex s_yearRegex = new(@"\b(19\d\d|20\d\d)\b", RegexOptions.Compiled);

    public sealed record LibretroIndexEntry(
        string FileName,
        string NormalizedTitle,
        string[] Tokens,
        IReadOnlyList<string> RegionTags,
        int BaseRegionScore
    );

    public sealed class LibretroSystemIndex
    {
        public List<LibretroIndexEntry> Entries { get; } = [];
        public Dictionary<string, List<LibretroIndexEntry>> ByNormalizedTitle { get; } = new(StringComparer.Ordinal);
    }

    private readonly List<GrafxRomRecord> _roms = [];
    private readonly object _syncLock = new();
    private readonly HttpClient _httpClient = new() { Timeout = TimeSpan.FromSeconds(14) };
    private readonly Dictionary<string, List<string>> _indexCache = new(StringComparer.OrdinalIgnoreCase);
    private readonly Dictionary<string, LibretroSystemIndex> _regionalIndexCache = new(StringComparer.OrdinalIgnoreCase);
    private readonly SemaphoreSlim _indexLock = new(1, 1);
    private volatile bool _showLibretroCovers;
    private volatile bool _showRaCovers;
    private string _raUsername = string.Empty;
    private string _raToken = string.Empty;

    public event Action? LibraryChanged;
    public event Action<GrafxRomRecord>? CoverArtUpdated;
    public void NotifyCoverArtUpdated(GrafxRomRecord rom) => CoverArtUpdated?.Invoke(rom);

    public IReadOnlyList<GrafxRomRecord> AllRoms
    {
        get
        {
            lock (_syncLock) return _roms.ToList();
        }
    }

    public GrafxRomLibrary()
    {
        _httpClient.DefaultRequestHeaders.UserAgent.ParseAdd($"STORM-GRAFX/{NativeCoreBindings.CoreVersionString} (Windows)");
        try
        {
            var initial = GrafxSettingsStore.Load();
            ConfigureCoverSources(initial.ShowLibretroCovers, initial.ShowRaCovers, initial.RetroAchievementsUsername, initial.RetroAchievementsToken);
        }
        catch
        {
        }
        LoadCache();
    }

    public void ConfigureCoverSources(bool showLibretroCovers, bool showRaCovers, string? raUsername = null, string? raToken = null)
    {
        _showLibretroCovers = showLibretroCovers;
        _showRaCovers = showRaCovers;
        if (raUsername != null) _raUsername = raUsername;
        if (raToken != null) _raToken = raToken;
    }

    public Task RescanAsync(IEnumerable<string>? userFolders = null, CancellationToken ct = default)
        => ScanDirectoriesAsync(userFolders, ct);

    private static bool IsVolumeUnavailable(string? path)
    {
        if (string.IsNullOrWhiteSpace(path)) return false;
        try
        {
            string? root = Path.GetPathRoot(path);
            return !string.IsNullOrWhiteSpace(root) && !Directory.Exists(root);
        }
        catch
        {
            return false;
        }
    }

    private void LoadCache()
    {
        try
        {
            string path = StormGrafxPaths.LibraryCachePath;
            if (!File.Exists(path)) return;
            string json = File.ReadAllText(path);
            var list = JsonSerializer.Deserialize(json, GrafxJsonContext.Default.ListGrafxRomRecord);
            if (list != null)
            {
                lock (_syncLock)
                {
                    _roms.Clear();
                    _roms.AddRange(list.Where(r =>
                        !string.IsNullOrWhiteSpace(r.FilePath) &&
                        !r.IsCloudSgw &&
                        (File.Exists(r.FilePath) || IsVolumeUnavailable(r.FilePath))));
                }
            }
        }
        catch
        {
        }
    }

    public void SaveMetadata()
    {
        SaveCache();
        LibraryChanged?.Invoke();
    }

    private void SaveCache()
    {
        try
        {
            Directory.CreateDirectory(StormGrafxPaths.CacheDirectory);
            lock (_syncLock)
            {
                var localOnly = _roms.Where(r => !r.IsCloudSgw).ToList();
                string json = JsonSerializer.Serialize(localOnly, GrafxJsonContext.Default.ListGrafxRomRecord);
                File.WriteAllText(StormGrafxPaths.LibraryCachePath, json);
            }
        }
        catch
        {
        }
    }

    public static bool IsSupportedRomExtension(string filePath)
    {
        string ext = Path.GetExtension(filePath);
        return s_necExtensionSet.Contains(ext) || s_archiveExtensionSet.Contains(ext);
    }

    public static bool IsNecMediaExtension(string ext) => s_necExtensionSet.Contains(ext);

    private static HashSet<string> CollectHiddenDiscTracks(IEnumerable<string> dirFiles)
    {
        var hidden = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var cueRx = new Regex(@"^\s*FILE\s+(?:""([^""]+)""|(\S+))", RegexOptions.IgnoreCase);
        var gdiRx = new Regex(@"(?:""([^""]+)""|\s+(\S+\.\w+)\s+\d+\s*$)");
        foreach (string file in dirFiles)
        {
            string ext = Path.GetExtension(file).ToLowerInvariant();
            string? parent = Path.GetDirectoryName(file);
            if (string.IsNullOrEmpty(parent)) continue;
            try
            {
                if (ext == ".cue")
                {
                    foreach (string line in File.ReadLines(file))
                    {
                        var m = cueRx.Match(line);
                        if (!m.Success) continue;
                        string rel = !string.IsNullOrEmpty(m.Groups[1].Value) ? m.Groups[1].Value : m.Groups[2].Value;
                        string leaf = Path.GetFileName(rel.Replace('/', Path.DirectorySeparatorChar).Trim());
                        if (!string.IsNullOrEmpty(leaf)) hidden.Add(Path.GetFullPath(Path.Combine(parent, leaf)));
                    }
                }
                else if (ext == ".gdi")
                {
                    foreach (string line in File.ReadLines(file))
                    {
                        var m = gdiRx.Match(line);
                        if (!m.Success) continue;
                        string rel = !string.IsNullOrEmpty(m.Groups[1].Value) ? m.Groups[1].Value : m.Groups[2].Value;
                        string leaf = Path.GetFileName(rel.Replace('/', Path.DirectorySeparatorChar).Trim());
                        if (!string.IsNullOrEmpty(leaf)) hidden.Add(Path.GetFullPath(Path.Combine(parent, leaf)));
                    }
                }
                else if (ext == ".mds")
                {
                    hidden.Add(Path.GetFullPath(Path.Combine(parent, Path.GetFileNameWithoutExtension(file) + ".mdf")));
                }
                else if (ext == ".ccd")
                {
                    string stem = Path.GetFileNameWithoutExtension(file);
                    hidden.Add(Path.GetFullPath(Path.Combine(parent, stem + ".img")));
                    hidden.Add(Path.GetFullPath(Path.Combine(parent, stem + ".sub")));
                    hidden.Add(Path.GetFullPath(Path.Combine(parent, stem + ".cue")));
                }
                else if (ext == ".m3u")
                {
                    foreach (string rawLine in File.ReadLines(file))
                    {
                        string trimmed = rawLine.Trim();
                        if (trimmed.Length == 0 || trimmed.StartsWith('#')) continue;
                        hidden.Add(Path.GetFullPath(Path.Combine(parent, trimmed.Replace('/', Path.DirectorySeparatorChar))));
                    }
                }
            }
            catch { }
        }
        return hidden;
    }

    public static bool IsCompanionBinaryForCue(IReadOnlyCollection<string> dirFileNames, string fileName)
    {
        string ext = Path.GetExtension(fileName).ToLowerInvariant();
        if (ext is not (".bin" or ".img" or ".iso" or ".wav" or ".raw" or ".sub" or ".mdf")) return false;
        string baseName = Path.GetFileNameWithoutExtension(fileName).ToLowerInvariant();
        foreach (string f in dirFileNames)
        {
            string fLower = f.ToLowerInvariant();
            if (fLower.EndsWith(".cue", StringComparison.Ordinal) || fLower.EndsWith(".ccd", StringComparison.Ordinal) || fLower.EndsWith(".mds", StringComparison.Ordinal) || fLower.EndsWith(".gdi", StringComparison.Ordinal) || fLower.EndsWith(".m3u", StringComparison.Ordinal))
            {
                string cueStem = Path.GetFileNameWithoutExtension(fLower);
                if (!string.IsNullOrEmpty(cueStem) && baseName.StartsWith(cueStem, StringComparison.Ordinal))
                {
                    return true;
                }
            }
        }
        return false;
    }

    public static StormPlatform InferPlatformFromPath(string pathOrName)
    {
        if (string.IsNullOrWhiteSpace(pathOrName)) return StormPlatform.None;
        string low = pathOrName.ToLowerInvariant();
        string ext = Path.GetExtension(low);

        if (ext == ".sgx") return StormPlatform.Sgx;
        if (ext == ".pcfx") return StormPlatform.Pcfx;
        if (ext is ".pce" or ".hes")
        {
            if (low.Contains("supergrafx") || low.Contains("[sgx]")) return StormPlatform.Sgx;
            if (low.Contains("turboexpress") || low.Contains("pc engine gt")) return StormPlatform.TurboExpress;
            return StormPlatform.Tg16;
        }
        if (ext is ".p6" or ".p6t" or ".cas" or ".wav")
        {
            if (low.Contains("6601") || low.Contains("pc-66")) return StormPlatform.Pc6601;
            return StormPlatform.Pc6001;
        }
        if (ext == ".n80") return StormPlatform.Pc8001;
        if (ext is ".t88" or ".n88" or ".cmt" or ".88d")
        {
            if (low.Contains("8001") || low.Contains("pc-80")) return StormPlatform.Pc8001;
            return StormPlatform.Pc8801;
        }
        if (ext == ".d88")
        {
            if (low.Contains("6601") || low.Contains("pc-66")) return StormPlatform.Pc6601;
            if (low.Contains("6001") || low.Contains("pc-60")) return StormPlatform.Pc6001;
            if (low.Contains("8001") || low.Contains("pc-80")) return StormPlatform.Pc8001;
            if (low.Contains("9821")) return StormPlatform.Pc9821;
            if (low.Contains("9801") || low.Contains("pc-98") || low.Contains("pc98")) return StormPlatform.Pc9801;
            return StormPlatform.Pc8801;
        }
        if (ext is ".fdi" or ".hdm" or ".xdf" or ".2hd" or ".nfd" or ".hdi" or ".nhd" or ".vhd" or ".d98" or ".thd" or ".fdd" or ".nfdi")
        {
            if (low.Contains("9821") || low.Contains("pegc")) return StormPlatform.Pc9821;
            return StormPlatform.Pc9801;
        }
        if (ext == ".iso")
        {
            if (low.Contains("pc-fx") || low.Contains("pcfx")) return StormPlatform.Pcfx;
            if (low.Contains("turbografx") || low.Contains("pc engine") || low.Contains("tgcd") || low.Contains("pcecd")) return StormPlatform.TgCd;
            return StormPlatform.Pc9821;
        }
        if (ext is ".cue" or ".ccd" or ".chd" or ".toc" or ".m3u")
        {
            if (low.Contains("pc-fx") || low.Contains("pcfx")) return StormPlatform.Pcfx;
            if (low.Contains("pc-9821") || low.Contains("pc9821")) return StormPlatform.Pc9821;
            return StormPlatform.TgCd;
        }
        return StormPlatform.None;
    }

    public async Task ScanDirectoriesAsync(IEnumerable<string>? userFolders, CancellationToken ct = default)
    {
        var dirs = new List<string>();
        foreach (var d in StormGrafxPaths.DiscoverRomDirectories())
        {
            if (!dirs.Contains(d, StringComparer.OrdinalIgnoreCase)) dirs.Add(d);
        }
        if (userFolders != null)
        {
            foreach (var d in userFolders)
            {
                if (!string.IsNullOrWhiteSpace(d) && !dirs.Contains(d, StringComparer.OrdinalIgnoreCase))
                {
                    dirs.Add(d);
                }
            }
        }

        var discovered = new List<GrafxRomRecord>();
        var seenPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var unreachableDirs = new List<string>();

        await Task.Run(() =>
        {
            foreach (string dir in dirs)
            {
                if (ct.IsCancellationRequested) break;
                if (!Directory.Exists(dir))
                {
                    unreachableDirs.Add(dir);
                    continue;
                }

                try
                {
                    ScanDirectoryRecursive(dir, discovered, seenPaths, depth: 0, ct);
                }
                catch
                {
                }
            }
        }, ct).ConfigureAwait(false);

        lock (_syncLock)
        {
            var existingMap = _roms.ToDictionary(r => r.FilePath, StringComparer.OrdinalIgnoreCase);
            foreach (var rec in discovered)
            {
                if (existingMap.TryGetValue(rec.FilePath, out var prev))
                {
                    rec.IsFavorite = prev.IsFavorite;
                    rec.PlayCount = prev.PlayCount;
                    rec.LastPlayedUtc = prev.LastPlayedUtc;
                    rec.OverrideVideoFilter = prev.OverrideVideoFilter;
                    rec.OverrideScaleMode = prev.OverrideScaleMode;
                    rec.OverrideFastForwardMultiplier = prev.OverrideFastForwardMultiplier;
                    rec.OverrideRewindEnabled = prev.OverrideRewindEnabled;
                    if (string.IsNullOrWhiteSpace(rec.CoverLocalPath)) rec.CoverLocalPath = prev.CoverLocalPath;
                    if (string.IsNullOrWhiteSpace(rec.RaHash)) rec.RaHash = prev.RaHash;
                }
            }

            // Preserve cached ROMs from temporarily disconnected USB / MicroSD drives
            foreach (var prev in _roms)
            {
                if (prev.IsCloudSgw || seenPaths.Contains(prev.FilePath)) continue;
                bool underUnreachable = unreachableDirs.Any(d =>
                {
                    string prefix = d.TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;
                    return prev.FilePath.StartsWith(prefix, StringComparison.OrdinalIgnoreCase);
                });
                if (underUnreachable || IsVolumeUnavailable(prev.FilePath))
                {
                    discovered.Add(prev);
                    seenPaths.Add(prev.FilePath);
                }
            }

            _roms.Clear();
            _roms.AddRange(discovered);
        }

        SaveCache();
        LibraryChanged?.Invoke();
    }

    private void ScanDirectoryRecursive(
        string dir,
        List<GrafxRomRecord> discovered,
        HashSet<string> seenPaths,
        int depth,
        CancellationToken ct)
    {
        if (depth > 8 || ct.IsCancellationRequested) return;

        var enumOpts = new EnumerationOptions
        {
            RecurseSubdirectories = false,
            IgnoreInaccessible = true,
            AttributesToSkip = FileAttributes.System | FileAttributes.Hidden
        };

        string[] files;
        try
        {
            files = Directory.EnumerateFiles(dir, "*", enumOpts).ToArray();
        }
        catch
        {
            return;
        }

        var dirFileNames = files.Select(Path.GetFileName).OfType<string>().Where(n => !string.IsNullOrEmpty(n)).ToList();
        var hiddenTracks = CollectHiddenDiscTracks(files);
        foreach (string file in files)
        {
            if (ct.IsCancellationRequested) return;
            if (!IsSupportedRomExtension(file)) continue;
            string fullNorm = Path.GetFullPath(file);
            string leaf = Path.GetFileName(file);
            if (hiddenTracks.Contains(fullNorm) || IsCompanionBinaryForCue(dirFileNames, leaf)) continue;
            if (!seenPaths.Add(file)) continue;

            var rec = InspectRomFile(file);
            if (rec != null)
            {
                discovered.Add(rec);
            }
        }

        string[] subDirs;
        try
        {
            subDirs = Directory.EnumerateDirectories(dir, "*", enumOpts).ToArray();
        }
        catch
        {
            return;
        }

        foreach (string sub in subDirs)
        {
            if (ct.IsCancellationRequested) return;
            ScanDirectoryRecursive(sub, discovered, seenPaths, depth + 1, ct);
        }
    }

    public static bool TryExtractRomFromZip(string zipPath, out byte[] romBytes, out string innerEntryName)
    {
        romBytes = [];
        innerEntryName = string.Empty;
        const long maxRomBytes = 128L * 1024 * 1024;

        if (string.IsNullOrWhiteSpace(zipPath) || !File.Exists(zipPath)) return false;

        try
        {
            using var archive = ZipFile.OpenRead(zipPath);
            ZipArchiveEntry? match = null;
            foreach (var entry in archive.Entries)
            {
                if (string.IsNullOrEmpty(entry.Name) || entry.Length <= 0 || entry.Length > maxRomBytes) continue;
                string ext = Path.GetExtension(entry.Name);
                if (s_necExtensionSet.Contains(ext))
                {
                    match = entry;
                    break;
                }
            }

            if (match == null) return false;

            using var stream = match.Open();
            using var ms = new MemoryStream((int)Math.Min(match.Length, maxRomBytes));
            byte[] buf = new byte[81920];
            long total = 0;
            int read;
            while ((read = stream.Read(buf, 0, buf.Length)) > 0)
            {
                total += read;
                if (total > maxRomBytes) return false;
                ms.Write(buf, 0, read);
            }

            if (ms.Length == 0) return false;
            romBytes = ms.ToArray();
            innerEntryName = Path.GetFileName(match.Name);
            return true;
        }
        catch
        {
            romBytes = [];
            innerEntryName = string.Empty;
            return false;
        }
    }

    public unsafe GrafxRomRecord? InspectRomFile(string filePath)
    {
        if (string.IsNullOrWhiteSpace(filePath) || !File.Exists(filePath)) return null;

        bool isZip = string.Equals(Path.GetExtension(filePath), ".zip", StringComparison.OrdinalIgnoreCase);
        StormGrafxRomInfo info = default;
        string raHashFromZip = string.Empty;
        StormPlatform pathHint = InferPlatformFromPath(filePath);

        if (isZip)
        {
            if (!TryExtractRomFromZip(filePath, out byte[] romBytes, out string innerName)) return null;
            StormPlatform innerHint = InferPlatformFromPath(innerName);
            if (innerHint == StormPlatform.None) innerHint = pathHint;

            bool ok = false;
            if (NativeCoreBindings.IsAvailable)
            {
                fixed (byte* p = romBytes)
                {
                    int rc = NativeCoreBindings.storm_grafx_inspect_rom_buffer(p, (nuint)romBytes.Length, innerName, (int)innerHint, &info);
                    ok = rc == NativeCoreBindings.StormOk && info.platform != (int)StormPlatform.None;
                    if (ok)
                    {
                        byte* hbuf = stackalloc byte[33];
                        if (NativeCoreBindings.storm_grafx_compute_ra_hash_buffer(p, (nuint)romBytes.Length, info.platform, hbuf) == NativeCoreBindings.StormOk)
                        {
                            raHashFromZip = StormGrafxRomInfo.ReadFixedUtf8(hbuf, 33);
                        }
                    }
                }
            }

            if (!ok && !TryInspectFallbackBuffer(romBytes, innerName, innerHint, out info))
            {
                return null;
            }
        }
        else
        {
            if (NativeCoreBindings.IsAvailable)
            {
                int rc = NativeCoreBindings.storm_grafx_inspect_rom_file(filePath, (int)pathHint, &info);
                if (rc != NativeCoreBindings.StormOk || info.platform == (int)StormPlatform.None)
                {
                    if (!TryInspectFallbackFile(filePath, pathHint, out info)) return null;
                }
            }
            else if (!TryInspectFallbackFile(filePath, pathHint, out info))
            {
                return null;
            }
        }

        var platform = (StormPlatform)info.platform;
        if (platform == StormPlatform.None) return null;

        var rec = new GrafxRomRecord
        {
            FilePath = filePath,
            FileName = Path.GetFileName(filePath),
            Platform = platform,
            Title = info.GetTitle(),
            GameCode = info.GetGameCode(),
            Maker = info.GetMaker(),
            Region = info.GetRegion(),
            Crc32 = info.crc32,
            Md5 = info.GetMd5(),
            RomSize = info.rom_size,
            HardwareFlags = (StormHwFlags)info.hw_flags,
            ActiveCoreHint = info.GetActiveCore(),
            RaHash = raHashFromZip,
        };

        if (rec.RomSize == 0)
        {
            try { rec.RomSize = (ulong)new FileInfo(filePath).Length; } catch { }
        }

        string upperName = rec.FileName.ToUpperInvariant();
        if (upperName.Contains("[RUS]") || upperName.Contains("[M. RUS]") || upperName.Contains("(RU)") || upperName.Contains("[RU]") || upperName.Contains("(RUS)"))
        {
            rec.Region = "Russia";
        }
        else if (string.IsNullOrWhiteSpace(rec.Region) || rec.Region == "World")
        {
            if (upperName.Contains("[US]") || upperName.Contains("(USA")) rec.Region = "USA";
            else if (upperName.Contains("[EU]") || upperName.Contains("(EUROPE")) rec.Region = "Europe";
            else if (upperName.Contains("[JP]") || upperName.Contains("(JAPAN")) rec.Region = "Japan";
            else rec.Region = "World";
        }

        string cachedCover = GetExpectedCoverCachePath(rec);
        if (File.Exists(cachedCover) && new FileInfo(cachedCover).Length > 512)
        {
            rec.CoverLocalPath = cachedCover;
        }

        return rec;
    }

    private static unsafe bool TryInspectFallbackFile(string filePath, StormPlatform hint, out StormGrafxRomInfo info)
    {
        info = default;
        StormPlatform plat = hint != StormPlatform.None ? hint : InferPlatformFromPath(filePath);
        if (plat == StormPlatform.None) return false;

        info.platform = (int)plat;
        try { info.rom_size = (ulong)new FileInfo(filePath).Length; } catch { }
        fixed (byte* tPtr = info.title)
        {
            WriteUtf8(tPtr, 64, Path.GetFileNameWithoutExtension(filePath));
        }
        return true;
    }

    private static unsafe bool TryInspectFallbackBuffer(byte[] data, string innerName, StormPlatform hint, out StormGrafxRomInfo info)
    {
        info = default;
        if (data.Length == 0) return false;
        StormPlatform plat = hint != StormPlatform.None ? hint : InferPlatformFromPath(innerName);
        if (plat == StormPlatform.None) return false;

        info.platform = (int)plat;
        info.rom_size = (ulong)data.Length;
        info.crc32 = ComputeCrc32(data);
        string md5Hex = Convert.ToHexStringLower(MD5.HashData(data));
        fixed (byte* mPtr = info.md5)
        {
            WriteUtf8(mPtr, 33, md5Hex);
        }
        fixed (byte* tPtr = info.title)
        {
            WriteUtf8(tPtr, 64, Path.GetFileNameWithoutExtension(innerName));
        }
        return true;
    }

    private static unsafe void WriteUtf8(byte* dst, int cap, string? value)
    {
        new Span<byte>(dst, cap).Clear();
        if (string.IsNullOrWhiteSpace(value)) return;
        byte[] utf8 = Encoding.UTF8.GetBytes(value.Trim());
        int n = Math.Min(utf8.Length, cap - 1);
        utf8.AsSpan(0, n).CopyTo(new Span<byte>(dst, n));
    }

    private static uint ComputeCrc32(ReadOnlySpan<byte> data)
    {
        uint crc = 0xFFFFFFFFu;
        foreach (byte b in data)
        {
            crc ^= b;
            for (int k = 0; k < 8; k++)
            {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xEDB88320u : (crc >> 1);
            }
        }
        return crc ^ 0xFFFFFFFFu;
    }

    public GrafxRomRecord? ImportSingleFile(string filePath)
    {
        var rec = InspectRomFile(filePath);
        if (rec == null) return null;

        bool added = false;
        lock (_syncLock)
        {
            var existing = _roms.FirstOrDefault(r => string.Equals(r.FilePath, filePath, StringComparison.OrdinalIgnoreCase));
            if (existing != null) return existing;
            _roms.Add(rec);
            added = true;
        }
        if (added)
        {
            SaveCache();
            LibraryChanged?.Invoke();
        }
        return rec;
    }

    public GrafxRomRecord? ReplaceRomRecord(string oldFilePath, string newFilePath)
    {
        var rec = InspectRomFile(newFilePath);
        if (rec == null) return null;

        lock (_syncLock)
        {
            var old = _roms.FirstOrDefault(r => string.Equals(r.FilePath, oldFilePath, StringComparison.OrdinalIgnoreCase));
            if (old != null)
            {
                rec.IsFavorite = old.IsFavorite;
                rec.PlayCount = old.PlayCount;
                rec.LastPlayedUtc = old.LastPlayedUtc;
                rec.OverrideVideoFilter = old.OverrideVideoFilter;
                rec.OverrideScaleMode = old.OverrideScaleMode;
                rec.OverrideFastForwardMultiplier = old.OverrideFastForwardMultiplier;
                rec.OverrideRewindEnabled = old.OverrideRewindEnabled;
                if (string.IsNullOrWhiteSpace(rec.CoverLocalPath) && !string.IsNullOrWhiteSpace(old.CoverLocalPath) && File.Exists(old.CoverLocalPath))
                {
                    rec.CoverLocalPath = old.CoverLocalPath;
                }
                _roms.Remove(old);
            }
            _roms.RemoveAll(r => string.Equals(r.FilePath, newFilePath, StringComparison.OrdinalIgnoreCase));
            _roms.Add(rec);
        }

        SaveCache();
        LibraryChanged?.Invoke();
        return rec;
    }

    public IReadOnlyList<GrafxRomRecord> Query(
        string searchQuery,
        GrafxPlatformFilter filter,
        GrafxSortMode sortMode)
    {
        List<GrafxRomRecord> snapshot;
        lock (_syncLock) snapshot = _roms.ToList();
        return FilterAndSort(snapshot, searchQuery, filter, sortMode);
    }

    public static IReadOnlyList<GrafxRomRecord> FilterAndSort(
        IEnumerable<GrafxRomRecord> source,
        string searchQuery,
        GrafxPlatformFilter filter,
        GrafxSortMode sortMode)
    {
        IEnumerable<GrafxRomRecord> q = filter switch
        {
            GrafxPlatformFilter.Tg16 => source.Where(r => StormPlatform.Tg16.MatchesLinkedGroup(r.Platform)),
            GrafxPlatformFilter.PcEngine => source.Where(r => StormPlatform.PcEngine.MatchesLinkedGroup(r.Platform)),
            GrafxPlatformFilter.TgCd => source.Where(r => StormPlatform.TgCd.MatchesLinkedGroup(r.Platform)),
            GrafxPlatformFilter.PcEngineCd => source.Where(r => StormPlatform.PcEngineCd.MatchesLinkedGroup(r.Platform)),
            GrafxPlatformFilter.Sgx => source.Where(r => r.Platform == StormPlatform.Sgx),
            GrafxPlatformFilter.TurboExpress => source.Where(r => StormPlatform.TurboExpress.MatchesLinkedGroup(r.Platform)),
            GrafxPlatformFilter.Pcfx => source.Where(r => r.Platform == StormPlatform.Pcfx),
            GrafxPlatformFilter.Pc6001 => source.Where(r => StormPlatform.Pc6001.MatchesLinkedGroup(r.Platform)),
            GrafxPlatformFilter.Pc6601 => source.Where(r => StormPlatform.Pc6601.MatchesLinkedGroup(r.Platform)),
            GrafxPlatformFilter.Pc8001 => source.Where(r => r.Platform == StormPlatform.Pc8001),
            GrafxPlatformFilter.Pc8801 => source.Where(r => r.Platform == StormPlatform.Pc8801),
            GrafxPlatformFilter.Pc9801 => source.Where(r => r.Platform == StormPlatform.Pc9801),
            GrafxPlatformFilter.Pc9821 => source.Where(r => r.Platform == StormPlatform.Pc9821),
            GrafxPlatformFilter.Favorites => source.Where(r => r.IsFavorite),
            GrafxPlatformFilter.RecentlyPlayed => source.Where(r => r.LastPlayedUtc.HasValue).OrderByDescending(r => r.LastPlayedUtc),
            GrafxPlatformFilter.RusTranslations => source.Where(r => SgwCatalogService.HasRussianTranslationMarker(r)),
            GrafxPlatformFilter.WithAchievements => source.Where(r => r.RaGameId > 0 || !string.IsNullOrWhiteSpace(r.RaHash) || !string.IsNullOrWhiteSpace(r.Md5)),
            _ => source,
        };

        if (!string.IsNullOrWhiteSpace(searchQuery))
        {
            string s = searchQuery.Trim();
            q = q.Where(r =>
                r.GetDisplayTitle().Contains(s, StringComparison.OrdinalIgnoreCase) ||
                r.Title.Contains(s, StringComparison.OrdinalIgnoreCase) ||
                r.GameCode.Contains(s, StringComparison.OrdinalIgnoreCase) ||
                r.Crc32Hex.Contains(s, StringComparison.OrdinalIgnoreCase));
        }

        q = sortMode switch
        {
            GrafxSortMode.RecentlyPlayed => q.OrderByDescending(r => r.LastPlayedUtc ?? DateTime.MinValue),
            GrafxSortMode.MostPlayed => q.OrderByDescending(r => r.PlayCount),
            GrafxSortMode.FileSize => q.OrderByDescending(r => r.RomSize),
            GrafxSortMode.Platform => q.OrderBy(r => r.Platform).ThenBy(r => r.GetDisplayTitle(), StringComparer.OrdinalIgnoreCase),
            _ => q.OrderBy(r => r.GetDisplayTitle(), StringComparer.OrdinalIgnoreCase),
        };

        return q.ToList();
    }

    public (bool Success, string? ErrorMessage) DeleteRomFromDisk(GrafxRomRecord rom, GrafxAppSettings settings)
    {
        if (rom.IsCloudSgw || rom.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase))
        {
            return (false, "Cloud SGW entries cannot be deleted from disk.");
        }

        try
        {
            string fullPath = rom.FilePath;
            string ext = Path.GetExtension(fullPath).ToLowerInvariant();
            if (ext is ".cue" or ".ccd" or ".toc")
            {
                DeleteSafeCueCompanions(fullPath);
            }

            if (File.Exists(fullPath))
            {
                File.Delete(fullPath);
            }

            lock (_syncLock)
            {
                _roms.RemoveAll(r => string.Equals(r.FilePath, fullPath, StringComparison.OrdinalIgnoreCase));
            }
            settings.FavoriteRoms.RemoveAll(p => string.Equals(p, fullPath, StringComparison.OrdinalIgnoreCase));
            settings.RecentRoms.RemoveAll(p => string.Equals(p, fullPath, StringComparison.OrdinalIgnoreCase));
            SaveCache();
            GrafxSettingsStore.Save(settings);
            LibraryChanged?.Invoke();
            return (true, null);
        }
        catch (Exception ex)
        {
            return (false, ex.Message);
        }
    }

    private static void DeleteSafeCueCompanions(string descriptorPath)
    {
        try
        {
            string? dir = Path.GetDirectoryName(descriptorPath);
            if (string.IsNullOrWhiteSpace(dir) || !Directory.Exists(dir) || !File.Exists(descriptorPath)) return;

            var referenced = ParseCueReferencedFiles(descriptorPath);
            if (referenced.Count == 0) return;

            var otherRefs = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            foreach (string other in Directory.EnumerateFiles(dir))
            {
                if (string.Equals(other, descriptorPath, StringComparison.OrdinalIgnoreCase)) continue;
                string ext = Path.GetExtension(other).ToLowerInvariant();
                if (ext is not (".cue" or ".ccd" or ".toc" or ".m3u")) continue;
                foreach (string name in ParseCueReferencedFiles(other))
                {
                    otherRefs.Add(name);
                }
            }

            foreach (string fileName in referenced)
            {
                if (otherRefs.Contains(fileName)) continue;
                string compPath = Path.Combine(dir, fileName);
                if (File.Exists(compPath))
                {
                    try { File.Delete(compPath); } catch { }
                }
            }
        }
        catch
        {
        }
    }

    private static List<string> ParseCueReferencedFiles(string path)
    {
        var list = new List<string>();
        try
        {
            string cueFileName = Path.GetFileName(path);
            foreach (string rawLine in File.ReadLines(path))
            {
                string line = rawLine.Trim();
                if (line.StartsWith("FILE ", StringComparison.OrdinalIgnoreCase))
                {
                    int firstQuote = line.IndexOf('"');
                    int lastQuote = line.LastIndexOf('"');
                    string? extracted = firstQuote >= 0 && lastQuote > firstQuote
                        ? line.Substring(firstQuote + 1, lastQuote - firstQuote - 1)
                        : line.Split(' ', StringSplitOptions.RemoveEmptyEntries).Skip(1).FirstOrDefault();
                    if (!string.IsNullOrWhiteSpace(extracted))
                    {
                        string leaf = Path.GetFileName(extracted.Trim());
                        if (!string.IsNullOrWhiteSpace(leaf) && !string.Equals(leaf, cueFileName, StringComparison.OrdinalIgnoreCase))
                        {
                            list.Add(leaf);
                        }
                    }
                }
            }
        }
        catch
        {
        }
        return list;
    }

    public void SyncFavoritesAndRecents(GrafxAppSettings settings)
    {
        lock (_syncLock)
        {
            foreach (var r in _roms)
            {
                r.IsFavorite = settings.FavoriteRoms.Contains(r.FilePath, StringComparer.OrdinalIgnoreCase);
            }
        }
    }

    public void RecordPlay(GrafxRomRecord rom, GrafxAppSettings settings)
    {
        lock (_syncLock)
        {
            rom.PlayCount++;
            rom.LastPlayedUtc = DateTime.UtcNow;
        }
        settings.RecentRoms.RemoveAll(p => string.Equals(p, rom.FilePath, StringComparison.OrdinalIgnoreCase));
        settings.RecentRoms.Insert(0, rom.FilePath);
        if (settings.RecentRoms.Count > 40) settings.RecentRoms.RemoveAt(settings.RecentRoms.Count - 1);
        SaveCache();
    }

    public void ToggleFavorite(GrafxRomRecord rom, GrafxAppSettings settings)
    {
        lock (_syncLock)
        {
            rom.IsFavorite = !rom.IsFavorite;
            if (rom.IsFavorite)
            {
                if (!settings.FavoriteRoms.Contains(rom.FilePath, StringComparer.OrdinalIgnoreCase))
                {
                    settings.FavoriteRoms.Add(rom.FilePath);
                }
            }
            else
            {
                settings.FavoriteRoms.RemoveAll(p => string.Equals(p, rom.FilePath, StringComparison.OrdinalIgnoreCase));
            }
        }
        SaveCache();
        LibraryChanged?.Invoke();
    }

    public string GetExpectedCoverCachePath(GrafxRomRecord rom)
    {
        string key = !string.IsNullOrWhiteSpace(rom.Crc32Hex) && rom.Crc32 != 0
            ? $"{rom.PlatformShortName}_{rom.Crc32Hex}"
            : StormGrafxPaths.SanitizeFileKey($"{rom.PlatformShortName}_{rom.GetDisplayTitle()}");
        return Path.Combine(StormGrafxPaths.CoversDirectory, $"{key}.png");
    }

    public int ClearCoverCache()
    {
        int removed = 0;
        try
        {
            if (Directory.Exists(StormGrafxPaths.CoversDirectory))
            {
                foreach (var f in Directory.EnumerateFiles(StormGrafxPaths.CoversDirectory, "*.png"))
                {
                    try { File.Delete(f); removed++; } catch { }
                }
            }
            lock (_syncLock)
            {
                foreach (var r in _roms) r.CoverLocalPath = string.Empty;
            }
            SaveCache();
            LibraryChanged?.Invoke();
        }
        catch { }
        return removed;
    }

    public Task PreloadAllMissingCoversAsync(CancellationToken ct = default)
        => PreloadAllMissingCoversAsync(null, ct);

    public async Task PreloadAllMissingCoversAsync(GrafxAppSettings? settings, CancellationToken ct = default)
    {
        if (settings != null)
        {
            ConfigureCoverSources(settings.ShowLibretroCovers, settings.ShowRaCovers, settings.RetroAchievementsUsername, settings.RetroAchievementsToken);
        }
        if (!_showLibretroCovers && !_showRaCovers) return;

        List<GrafxRomRecord> pending;
        lock (_syncLock)
        {
            pending = _roms.Where(r => string.IsNullOrWhiteSpace(r.CoverLocalPath) || !File.Exists(r.CoverLocalPath)).ToList();
        }
        if (pending.Count == 0) return;

        using var sem = new SemaphoreSlim(4, 4);
        var tasks = pending.Select(async rom =>
        {
            await sem.WaitAsync(ct).ConfigureAwait(false);
            try
            {
                await EnsureCoverArtAsync(rom, settings, ct).ConfigureAwait(false);
            }
            catch
            {
            }
            finally
            {
                sem.Release();
            }
        });
        await Task.WhenAll(tasks).ConfigureAwait(false);
    }

    public Task<string?> EnsureCoverArtAsync(GrafxRomRecord rom, CancellationToken ct = default)
        => EnsureCoverArtAsync(rom, null, ct);

    public async Task<string?> EnsureCoverArtAsync(GrafxRomRecord rom, GrafxAppSettings? settings, CancellationToken ct = default)
    {
        bool useLibretro = settings?.ShowLibretroCovers ?? _showLibretroCovers;
        bool useRa = settings?.ShowRaCovers ?? _showRaCovers;
        string raUser = settings?.RetroAchievementsUsername ?? _raUsername;
        string raToken = settings?.RetroAchievementsToken ?? _raToken;

        string localPath = GetExpectedCoverCachePath(rom);
        if (File.Exists(localPath) && new FileInfo(localPath).Length > 512)
        {
            rom.CoverLocalPath = localPath;
            return localPath;
        }

        if (!useLibretro && !useRa)
        {
            return null;
        }

        Directory.CreateDirectory(StormGrafxPaths.CoversDirectory);

        if (useLibretro)
        {
            var systemsToTry = SystemsKeysForPlatform(rom.Platform);

            string rawName = Path.GetFileNameWithoutExtension(rom.FileName);
            string baseClean = s_parensTagRegex.Replace(rawName, string.Empty).Replace('_', ' ').Trim();
            var preferredRegions = ExtractRegionsFromRom(rom);
            var titleCandidates = new List<string>();
            if (!string.IsNullOrWhiteSpace(baseClean)) titleCandidates.Add(baseClean);
            if (!string.IsNullOrWhiteSpace(rawName)) titleCandidates.Add(rawName);
            if (!string.IsNullOrWhiteSpace(rom.Title) && rom.Title.Length >= 3) titleCandidates.Add(rom.Title);

            foreach (string sysKey in systemsToTry)
            {
                var regionalIndex = await GetOrLoadRegionalIndexAsync(sysKey, ct).ConfigureAwait(false);
                var matchedEntry = FindBestIndexEntry(regionalIndex, titleCandidates, preferredRegions);
                if (matchedEntry != null)
                {
                    foreach (string url in BuildLibretroImageUrls(sysKey, matchedEntry.FileName, "Named_Boxarts"))
                    {
                        if (await TryDownloadCoverAsync(url, localPath, ct).ConfigureAwait(false))
                        {
                            rom.CoverLocalPath = localPath;
                            SaveCache();
                            CoverArtUpdated?.Invoke(rom);
                            return localPath;
                        }
                    }
                    foreach (string url in BuildLibretroImageUrls(sysKey, matchedEntry.FileName, "Named_Titles"))
                    {
                        if (await TryDownloadCoverAsync(url, localPath, ct).ConfigureAwait(false))
                        {
                            rom.CoverLocalPath = localPath;
                            SaveCache();
                            CoverArtUpdated?.Invoke(rom);
                            return localPath;
                        }
                    }
                }
            }

            string primarySys = systemsToTry[0];
            var candidates = new List<string>();
            if (!string.IsNullOrWhiteSpace(rawName)) candidates.Add(rawName);
            if (!string.IsNullOrWhiteSpace(baseClean))
            {
                AppendRegionalProbeCandidates(candidates, baseClean, preferredRegions, includeAustraliaFallback: false);
            }

            foreach (string nameCandidate in candidates.Distinct(StringComparer.OrdinalIgnoreCase))
            {
                if (ct.IsCancellationRequested) break;
                string sanitized = SanitizeLibretroFileName(nameCandidate) + ".png";
                foreach (string url in BuildLibretroImageUrls(primarySys, sanitized))
                {
                    if (await TryDownloadCoverAsync(url, localPath, ct).ConfigureAwait(false))
                    {
                        rom.CoverLocalPath = localPath;
                        SaveCache();
                        CoverArtUpdated?.Invoke(rom);
                        return localPath;
                    }
                }
            }
        }

        if (useRa && await TryFetchRaCoverAsync(rom, localPath, raUser, raToken, ct).ConfigureAwait(false))
        {
            rom.CoverLocalPath = localPath;
            SaveCache();
            CoverArtUpdated?.Invoke(rom);
            return localPath;
        }

        return null;
    }

    private async Task<bool> TryFetchRaCoverAsync(GrafxRomRecord rom, string localPath, string raUser, string raToken, CancellationToken ct)
    {
        try
        {
            if (string.IsNullOrWhiteSpace(rom.RaHash))
            {
                rom.RaHash = ComputeRaHashSafe(rom);
            }

            string raUa = RetroAchievementsService.BuildUserAgent();
            if (rom.RaGameId <= 0 && !string.IsNullOrWhiteSpace(rom.RaHash))
            {
                using var idReq = new HttpRequestMessage(HttpMethod.Post, "https://retroachievements.org/dorequest.php");
                idReq.Headers.UserAgent.Clear();
                idReq.Headers.UserAgent.ParseAdd(raUa);
                idReq.Content = new FormUrlEncodedContent(new Dictionary<string, string>
                {
                    ["r"] = "gameid",
                    ["m"] = rom.RaHash,
                });
                using var idResp = await _httpClient.SendAsync(idReq, ct).ConfigureAwait(false);
                if (idResp.IsSuccessStatusCode)
                {
                    string idJson = await idResp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
                    using var idDoc = JsonDocument.Parse(idJson);
                    if (idDoc.RootElement.TryGetProperty("GameID", out var gidEl) && gidEl.TryGetInt32(out int gid) && gid > 0)
                    {
                        rom.RaGameId = gid;
                    }
                }
            }

            if (rom.RaGameId <= 0 || string.IsNullOrWhiteSpace(raUser) || string.IsNullOrWhiteSpace(raToken))
            {
                return false;
            }

            using var pReq = new HttpRequestMessage(HttpMethod.Post, "https://retroachievements.org/dorequest.php");
            pReq.Headers.UserAgent.Clear();
            pReq.Headers.UserAgent.ParseAdd(raUa);
            pReq.Content = new FormUrlEncodedContent(new Dictionary<string, string>
            {
                ["r"] = "patch",
                ["u"] = raUser,
                ["t"] = raToken,
                ["g"] = rom.RaGameId.ToString(CultureInfo.InvariantCulture),
            });
            using var pResp = await _httpClient.SendAsync(pReq, ct).ConfigureAwait(false);
            if (!pResp.IsSuccessStatusCode) return false;
            string pJson = await pResp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
            using var pDoc = JsonDocument.Parse(pJson);
            if (pDoc.RootElement.TryGetProperty("Success", out var okEl) && okEl.ValueKind == JsonValueKind.False) return false;
            if (!pDoc.RootElement.TryGetProperty("PatchData", out var patchData)) return false;

            string boxArt = patchData.TryGetProperty("ImageBoxArt", out var baEl) ? (baEl.GetString() ?? string.Empty) : string.Empty;
            string icon = patchData.TryGetProperty("ImageIcon", out var icEl) ? (icEl.GetString() ?? string.Empty) : string.Empty;

            foreach (string relPath in new[] { boxArt, icon })
            {
                if (string.IsNullOrWhiteSpace(relPath)) continue;
                string fullUrl = relPath.StartsWith("http", StringComparison.OrdinalIgnoreCase)
                    ? relPath
                    : $"https://media.retroachievements.org{relPath}";
                if (await TryDownloadCoverAsync(fullUrl, localPath, ct, raUa).ConfigureAwait(false))
                {
                    return true;
                }
            }
        }
        catch
        {
        }
        return false;
    }

    private static unsafe string ComputeRaHashSafe(GrafxRomRecord rom)
    {
        if (!NativeCoreBindings.IsAvailable || string.IsNullOrWhiteSpace(rom.FilePath) || !File.Exists(rom.FilePath))
        {
            return string.Empty;
        }

        byte* buf = stackalloc byte[33];
        if (string.Equals(Path.GetExtension(rom.FilePath), ".zip", StringComparison.OrdinalIgnoreCase))
        {
            if (TryExtractRomFromZip(rom.FilePath, out byte[] romBytes, out _))
            {
                fixed (byte* p = romBytes)
                {
                    if (NativeCoreBindings.storm_grafx_compute_ra_hash_buffer(p, (nuint)romBytes.Length, (int)rom.Platform, buf) == NativeCoreBindings.StormOk)
                    {
                        return StormGrafxRomInfo.ReadFixedUtf8(buf, 33);
                    }
                }
            }
            return string.Empty;
        }

        if (NativeCoreBindings.storm_grafx_compute_ra_hash(rom.FilePath, (int)rom.Platform, buf) == NativeCoreBindings.StormOk)
        {
            return StormGrafxRomInfo.ReadFixedUtf8(buf, 33);
        }
        return string.Empty;
    }

    private static string[] SystemsKeysForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.Tg16 or StormPlatform.PcEngine or StormPlatform.TurboExpress => ["tg16", "sgfx", "tgcd"],
        StormPlatform.TgCd or StormPlatform.PcEngineCd => ["tgcd", "tg16"],
        StormPlatform.Sgx => ["sgfx", "tg16"],
        StormPlatform.Pcfx => ["pcfx"],
        StormPlatform.Pc6001 or StormPlatform.Pc6601 => ["pc6001", "pc8801", "pc98"],
        StormPlatform.Pc8001 => ["pc8001", "pc8801", "pc98"],
        StormPlatform.Pc8801 => ["pc8801", "pc8001", "pc98"],
        StormPlatform.Pc9801 or StormPlatform.Pc9821 => ["pc98"],
        _ => ["tg16"],
    };

    private static string RepoNameForKey(string sysKey) => sysKey switch
    {
        "tg16" or "pce" => "NEC_-_PC_Engine_-_TurboGrafx_16",
        "tgcd" or "pcecd" => "NEC_-_PC_Engine_CD_-_TurboGrafx-CD",
        "sgfx" or "sgx" => "NEC_-_PC_Engine_SuperGrafx",
        "pcfx" => "NEC_-_PC-FX",
        "pc6001" or "pc8001" or "pc8801" or "pc88" => "NEC_-_PC-88",
        "pc98" or "pc9801" or "pc9821" => "NEC_-_PC-98",
        _ => "NEC_-_PC-98",
    };

    private static string BranchForRepo(string repo) => repo switch
    {
        "NEC_-_PC-88" => "main",
        _ => "master",
    };

    private static string IndexFileNameForKey(string sysKey) => sysKey switch
    {
        "tg16" or "pce" => "pce.txt",
        "tgcd" or "pcecd" => "pcecd.txt",
        "sgfx" or "sgx" => "sgx.txt",
        "pcfx" => "pcfx.txt",
        "pc6001" or "pc8001" or "pc8801" or "pc88" => "pc88.txt",
        "pc98" or "pc9801" or "pc9821" => "pc98.txt",
        _ => $"{sysKey}.txt",
    };

    private static string[] BuildLibretroImageUrls(string sysKey, string fileName, string folder = "Named_Boxarts")
    {
        string repo = RepoNameForKey(sysKey);
        string branch = BranchForRepo(repo);
        string encoded = Uri.EscapeDataString(fileName);
        return
        [
            $"https://raw.githubusercontent.com/libretro-thumbnails/{repo}/{branch}/{folder}/{encoded}",
            $"https://cdn.jsdelivr.net/gh/libretro-thumbnails/{repo}@{branch}/{folder}/{encoded}",
            $"https://fastly.jsdelivr.net/gh/libretro-thumbnails/{repo}@{branch}/{folder}/{encoded}"
        ];
    }

    private async Task<bool> TryDownloadCoverAsync(string url, string localPath, CancellationToken ct, string? userAgentOverride = null)
    {
        try
        {
            using var req = new HttpRequestMessage(HttpMethod.Get, url);
            if (!string.IsNullOrWhiteSpace(userAgentOverride))
            {
                req.Headers.UserAgent.Clear();
                req.Headers.UserAgent.ParseAdd(userAgentOverride);
            }
            using var resp = await _httpClient.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return false;
            byte[] bytes = await resp.Content.ReadAsByteArrayAsync(ct).ConfigureAwait(false);
            if (!IsValidImageBytes(bytes)) return false;
            await File.WriteAllBytesAsync(localPath, bytes, ct).ConfigureAwait(false);
            return true;
        }
        catch
        {
            return false;
        }
    }

    private static bool IsValidImageBytes(byte[] bytes)
    {
        if (bytes.Length < 256) return false;
        bool isPng = bytes[0] == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
        bool isJpg = bytes[0] == 0xFF && bytes[1] == 0xD8 && bytes[2] == 0xFF;
        bool isWebp = bytes[0] == 0x52 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x46;
        return isPng || isJpg || isWebp;
    }

    public async Task<IReadOnlyList<string>> ResolveRegionalLibretroBoxartUrlsAsync(
        StormPlatform platform,
        IEnumerable<string> titleCandidates,
        IEnumerable<string> preferredRegions,
        CancellationToken ct = default)
    {
        var systemsToTry = SystemsKeysForPlatform(platform);
        var normPreferred = NormalizeRegionList(preferredRegions);
        var cleanCandidates = titleCandidates
            .Where(t => !string.IsNullOrWhiteSpace(t))
            .Select(t => t.Trim())
            .Distinct(StringComparer.OrdinalIgnoreCase)
            .ToList();
        if (cleanCandidates.Count == 0) return [];

        var urls = new List<string>();
        foreach (string sysKey in systemsToTry)
        {
            var idx = await GetOrLoadRegionalIndexAsync(sysKey, ct).ConfigureAwait(false);
            var matched = FindBestIndexEntry(idx, cleanCandidates, normPreferred);
            if (matched != null)
            {
                urls.AddRange(BuildLibretroImageUrls(sysKey, matched.FileName, "Named_Boxarts"));
                urls.AddRange(BuildLibretroImageUrls(sysKey, matched.FileName, "Named_Titles"));
                break;
            }
        }

        if (urls.Count == 0)
        {
            string primarySys = systemsToTry[0];
            string baseClean = s_parensTagRegex.Replace(cleanCandidates[0], string.Empty).Replace('_', ' ').Trim();
            if (!string.IsNullOrWhiteSpace(baseClean))
            {
                var probes = new List<string>();
                AppendRegionalProbeCandidates(probes, baseClean, normPreferred, includeAustraliaFallback: false);
                foreach (string probe in probes.Distinct(StringComparer.OrdinalIgnoreCase))
                {
                    string sanitized = SanitizeLibretroFileName(probe) + ".png";
                    urls.AddRange(BuildLibretroImageUrls(primarySys, sanitized, "Named_Boxarts"));
                }
            }
        }

        return urls.Distinct(StringComparer.OrdinalIgnoreCase).ToList();
    }

    private static void AppendRegionalProbeCandidates(
        List<string> target,
        string baseClean,
        IReadOnlyList<string> preferredRegions,
        bool includeAustraliaFallback)
    {
        foreach (string reg in preferredRegions)
        {
            switch (reg)
            {
                case "US":
                    target.Add($"{baseClean} (USA)");
                    target.Add($"{baseClean} (USA, Europe)");
                    break;
                case "EU":
                    target.Add($"{baseClean} (Europe)");
                    target.Add($"{baseClean} (USA, Europe)");
                    break;
                case "JP":
                    target.Add($"{baseClean} (Japan)");
                    break;
                case "AU":
                    target.Add($"{baseClean} (Australia)");
                    break;
                case "WW":
                    target.Add($"{baseClean} (World)");
                    break;
            }
        }
        target.Add($"{baseClean} (USA)");
        target.Add($"{baseClean} (Japan)");
        target.Add($"{baseClean} (Europe)");
        target.Add($"{baseClean} (World)");
        if (includeAustraliaFallback)
        {
            target.Add($"{baseClean} (Australia)");
        }
    }

    public unsafe bool VerifyRomPayload(string filePath, string virtualFileName)
    {
        try
        {
            if (string.IsNullOrWhiteSpace(filePath) || !File.Exists(filePath)) return false;
            var fi = new FileInfo(filePath);
            if (fi.Length < 256 || fi.Length > 4L * 1024 * 1024 * 1024) return false;

            if (string.Equals(Path.GetExtension(virtualFileName), ".chd", StringComparison.OrdinalIgnoreCase) && fi.Length >= 76)
            {
                Span<byte> hdr = stackalloc byte[8];
                using var fs = File.OpenRead(filePath);
                if (fs.Read(hdr) == 8 && hdr.SequenceEqual("MComprHD"u8))
                {
                    return true;
                }
            }

            StormPlatform hint = InferPlatformFromPath(virtualFileName);
            if (NativeCoreBindings.IsAvailable)
            {
                StormGrafxRomInfo info = default;
                int rc = NativeCoreBindings.storm_grafx_inspect_rom_file(filePath, (int)hint, &info);
                if (rc == NativeCoreBindings.StormOk && info.platform != (int)StormPlatform.None)
                {
                    return true;
                }
            }

            return IsSupportedRomExtension(virtualFileName) || hint != StormPlatform.None;
        }
        catch
        {
            return false;
        }
    }

    private async Task<LibretroSystemIndex> GetOrLoadRegionalIndexAsync(string sysKey, CancellationToken ct)
    {
        await _indexLock.WaitAsync(ct).ConfigureAwait(false);
        try
        {
            if (_regionalIndexCache.TryGetValue(sysKey, out var regCached)) return regCached;

            List<string>? lines = _indexCache.TryGetValue(sysKey, out var cached) ? cached : null;
            if (lines == null)
            {
                string mappedFile = IndexFileNameForKey(sysKey);
                string[] bundledCandidates =
                [
                    Path.Combine(AppContext.BaseDirectory, "assets", "boxart_index", mappedFile),
                    Path.Combine(AppContext.BaseDirectory, "assets", "boxart_index", $"{sysKey}.txt"),
                    Path.Combine(AppContext.BaseDirectory, "boxart_index", mappedFile),
                    Path.Combine(AppContext.BaseDirectory, "boxart_index", $"{sysKey}.txt"),
                    Path.Combine(StormGrafxPaths.CacheDirectory, $"gh_idx_{sysKey}_v2.txt"),
                ];

                foreach (string path in bundledCandidates.Distinct(StringComparer.OrdinalIgnoreCase))
                {
                    if (File.Exists(path) && new FileInfo(path).Length > 0)
                    {
                        var readLines = (await File.ReadAllLinesAsync(path, ct).ConfigureAwait(false))
                            .Where(l => l.EndsWith(".png", StringComparison.OrdinalIgnoreCase))
                            .ToList();
                        if (readLines.Count > 0)
                        {
                            lines = readLines;
                            _indexCache[sysKey] = lines;
                            break;
                        }
                    }
                }
            }

            if (lines == null)
            {
                string repo = RepoNameForKey(sysKey);
                string branch = BranchForRepo(repo);
                string apiUrl = $"https://api.github.com/repos/libretro-thumbnails/{repo}/git/trees/{branch}?recursive=1";
                try
                {
                    string json = await _httpClient.GetStringAsync(apiUrl, ct).ConfigureAwait(false);
                    using var doc = JsonDocument.Parse(json);
                    var names = new List<string>(2048);
                    if (doc.RootElement.TryGetProperty("tree", out var tree))
                    {
                        foreach (var item in tree.EnumerateArray())
                        {
                            if (item.TryGetProperty("path", out var pEl))
                            {
                                string p = pEl.GetString() ?? "";
                                if (p.StartsWith("Named_Boxarts/", StringComparison.Ordinal) &&
                                    p.EndsWith(".png", StringComparison.OrdinalIgnoreCase))
                                {
                                    names.Add(p["Named_Boxarts/".Length..]);
                                }
                            }
                        }
                    }
                    if (names.Count > 0)
                    {
                        Directory.CreateDirectory(StormGrafxPaths.CacheDirectory);
                        string cacheFile = Path.Combine(StormGrafxPaths.CacheDirectory, $"gh_idx_{sysKey}_v2.txt");
                        await File.WriteAllLinesAsync(cacheFile, names, ct).ConfigureAwait(false);
                        lines = names;
                        _indexCache[sysKey] = lines;
                    }
                }
                catch
                {
                }
            }

            var built = BuildRegionalIndex(lines ?? []);
            _regionalIndexCache[sysKey] = built;
            return built;
        }
        finally
        {
            _indexLock.Release();
        }
    }

    private static LibretroSystemIndex BuildRegionalIndex(List<string> lines)
    {
        var idx = new LibretroSystemIndex();
        foreach (string line in lines)
        {
            string fileName = line.Trim();
            if (fileName.Length == 0 || !fileName.EndsWith(".png", StringComparison.OrdinalIgnoreCase)) continue;

            string stem = Path.GetFileNameWithoutExtension(fileName);
            string stemBase = s_parensTagRegex.Replace(stem, string.Empty).Trim();
            string norm = NormalizeTitle(stemBase);
            if (string.IsNullOrEmpty(norm)) continue;

            string[] tokens = norm.Split(' ', StringSplitOptions.RemoveEmptyEntries);
            if (tokens.Length == 0) continue;

            var regionTags = ExtractRegionTagsFromLibretroStem(stem);
            int baseScore = ComputeBaseRegionScore(stem);
            var entry = new LibretroIndexEntry(fileName, norm, tokens, regionTags, baseScore);
            idx.Entries.Add(entry);
            if (!idx.ByNormalizedTitle.TryGetValue(norm, out var list))
            {
                list = [];
                idx.ByNormalizedTitle[norm] = list;
            }
            list.Add(entry);
        }
        return idx;
    }

    private static List<string> ExtractRegionTagsFromLibretroStem(string stem)
    {
        var tags = new List<string>();
        if (stem.Contains("USA", StringComparison.OrdinalIgnoreCase)) tags.Add("US");
        if (stem.Contains("Europe", StringComparison.OrdinalIgnoreCase)) tags.Add("EU");
        if (stem.Contains("Japan", StringComparison.OrdinalIgnoreCase)) tags.Add("JP");
        if (stem.Contains("Australia", StringComparison.OrdinalIgnoreCase)) tags.Add("AU");
        if (stem.Contains("World", StringComparison.OrdinalIgnoreCase)) tags.Add("WW");
        if (stem.Contains("Russia", StringComparison.OrdinalIgnoreCase)) tags.Add("RU");
        return tags;
    }

    private static int ComputeBaseRegionScore(string stem)
    {
        if (stem.Contains("(USA, Europe", StringComparison.OrdinalIgnoreCase)) return 50;
        if (stem.Contains("(USA", StringComparison.OrdinalIgnoreCase)) return 40;
        if (stem.Contains("(World", StringComparison.OrdinalIgnoreCase)) return 30;
        if (stem.Contains("(Europe", StringComparison.OrdinalIgnoreCase)) return 20;
        if (stem.Contains("(Japan", StringComparison.OrdinalIgnoreCase)) return 10;
        if (stem.Contains("(Australia", StringComparison.OrdinalIgnoreCase)) return 5;
        return 0;
    }

    private static int ComputeRegionMatchRank(IReadOnlyList<string> entryRegions, IReadOnlyList<string> preferredRegions)
    {
        if (preferredRegions.Count == 0) return 0;
        string primary = preferredRegions[0];
        bool hasPrimary = entryRegions.Contains(primary, StringComparer.OrdinalIgnoreCase);
        if (hasPrimary)
        {
            return entryRegions.Count == 1 ? 100 : 90;
        }
        for (int i = 1; i < preferredRegions.Count; i++)
        {
            if (entryRegions.Contains(preferredRegions[i], StringComparer.OrdinalIgnoreCase))
            {
                return 75 - i;
            }
        }
        if (entryRegions.Contains("WW", StringComparer.OrdinalIgnoreCase)) return 40;
        if (entryRegions.Count == 0) return 20;
        return 0;
    }

    private static List<string> NormalizeRegionList(IEnumerable<string> rawRegions)
    {
        var result = new List<string>();
        foreach (string item in rawRegions)
        {
            if (string.IsNullOrWhiteSpace(item)) continue;
            foreach (string part in item.Split([',', '/', '|'], StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
            {
                string norm = NormalizeRegionTag(part);
                if (!string.IsNullOrEmpty(norm) && norm != "RU" && !result.Contains(norm, StringComparer.OrdinalIgnoreCase))
                {
                    result.Add(norm);
                }
            }
        }
        return result;
    }

    private static List<string> ExtractRegionsFromRom(GrafxRomRecord rom)
    {
        var regs = new List<string>();
        void AddReg(string r)
        {
            if (!string.IsNullOrEmpty(r) && r != "RU" && !regs.Contains(r, StringComparer.OrdinalIgnoreCase))
            {
                regs.Add(r);
            }
        }

        string upper = (rom.FileName ?? string.Empty).ToUpperInvariant();
        if (upper.Contains("[US]") || upper.Contains("(USA") || upper.Contains("(U)") || upper.Contains("[U]")) AddReg("US");
        if (upper.Contains("[EU]") || upper.Contains("(EUROPE") || upper.Contains("(EUR") || upper.Contains("(E)") || upper.Contains("[E]")) AddReg("EU");
        if (upper.Contains("[JP]") || upper.Contains("(JAPAN") || upper.Contains("(JPN") || upper.Contains("(J)") || upper.Contains("[J]")) AddReg("JP");
        if (upper.Contains("[AU]") || upper.Contains("(AUSTRALIA")) AddReg("AU");
        if (upper.Contains("[WW]") || upper.Contains("(WORLD")) AddReg("WW");

        string romReg = NormalizeRegionTag(rom.Region);
        if (!string.IsNullOrEmpty(romReg) && romReg != "WW" && romReg != "RU") AddReg(romReg);
        if (regs.Count == 0 && !string.IsNullOrEmpty(romReg)) AddReg(romReg);
        return regs;
    }

    private static string NormalizeRegionTag(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string u = raw.Trim().ToUpperInvariant();
        if (u is "USA" or "US" or "U") return "US";
        if (u is "EUROPE" or "EU" or "EUR" or "E") return "EU";
        if (u is "JAPAN" or "JP" or "JPN" or "J") return "JP";
        if (u is "AUSTRALIA" or "AU" or "AUS") return "AU";
        if (u is "WORLD" or "WW" or "W") return "WW";
        if (u is "RUSSIA" or "RU" or "RUS" or "R") return "RU";
        return u;
    }

    private static LibretroIndexEntry? FindBestIndexEntry(
        LibretroSystemIndex index,
        IEnumerable<string> candidates,
        IReadOnlyList<string> preferredRegions)
    {
        if (index.Entries.Count == 0) return null;

        var exactMatches = new List<LibretroIndexEntry>();
        foreach (string cand in candidates)
        {
            string targetNorm = NormalizeTitle(cand);
            if (string.IsNullOrEmpty(targetNorm)) continue;
            if (index.ByNormalizedTitle.TryGetValue(targetNorm, out var variants))
            {
                exactMatches.AddRange(variants);
            }
        }
        if (exactMatches.Count > 0)
        {
            return exactMatches
                .OrderByDescending(e => ComputeRegionMatchRank(e.RegionTags, preferredRegions))
                .ThenByDescending(e => e.BaseRegionScore)
                .First();
        }

        LibretroIndexEntry? bestMatch = null;
        int bestTier = 0;
        int bestRegRank = -1;
        double bestScore = 0.0;
        int bestBaseReg = -1;

        foreach (string cand in candidates)
        {
            string targetNorm = NormalizeTitle(cand);
            if (string.IsNullOrEmpty(targetNorm)) continue;

            string[] targetTokens = targetNorm.Split(' ', StringSplitOptions.RemoveEmptyEntries);
            if (targetTokens.Length == 0) continue;

            foreach (var entry in index.Entries)
            {
                int intersect = 0;
                foreach (string tt in targetTokens)
                {
                    if (entry.Tokens.Contains(tt)) intersect++;
                }
                if (intersect == 0) continue;

                double union = targetTokens.Length + entry.Tokens.Length - intersect;
                double jaccard = intersect / union;
                double contain = (double)intersect / Math.Min(targetTokens.Length, entry.Tokens.Length);
                double score = jaccard * 0.72 + contain * 0.28;
                if (entry.NormalizedTitle.StartsWith(targetNorm, StringComparison.Ordinal) ||
                    targetNorm.StartsWith(entry.NormalizedTitle, StringComparison.Ordinal))
                {
                    score += 0.08;
                }
                if (score < 0.58) continue;

                int tier = score >= 0.88 ? 3 : (score >= 0.74 ? 2 : 1);
                int regRank = ComputeRegionMatchRank(entry.RegionTags, preferredRegions);

                bool better = tier > bestTier
                    || (tier == bestTier && regRank > bestRegRank)
                    || (tier == bestTier && regRank == bestRegRank && score > bestScore + 0.001)
                    || (tier == bestTier && regRank == bestRegRank && Math.Abs(score - bestScore) <= 0.001 && entry.BaseRegionScore > bestBaseReg);

                if (better)
                {
                    bestTier = tier;
                    bestRegRank = regRank;
                    bestScore = score;
                    bestBaseReg = entry.BaseRegionScore;
                    bestMatch = entry;
                }
            }
        }

        return bestMatch;
    }

    private static string NormalizeTitle(string input)
    {
        if (string.IsNullOrWhiteSpace(input)) return string.Empty;
        string decomposed = input.Normalize(NormalizationForm.FormD);
        var sb = new StringBuilder(decomposed.Length);
        foreach (char c in decomposed)
        {
            if (CharUnicodeInfo.GetUnicodeCategory(c) != UnicodeCategory.NonSpacingMark)
                sb.Append(c);
        }
        string s = s_parensTagRegex.Replace(sb.ToString(), " ").ToLowerInvariant();
        s = s_yearRegex.Replace(s, " ");
        s = s.Replace("&", " and ").Replace("'", "").Replace("_", " ");
        s = Regex.Replace(s, @"\biii\b", "3");
        s = Regex.Replace(s, @"\bii\b", "2");
        s = Regex.Replace(s, @"\biv\b", "4");
        s = Regex.Replace(s, @"\bvi\b", "6");
        s = s_nonAlnumRegex.Replace(s, " ").Trim();
        return s;
    }

    private static string SanitizeLibretroFileName(string name)
    {
        var sb = new StringBuilder(name.Length);
        foreach (char c in name)
        {
            sb.Append(c is '&' or '*' or '/' or ':' or '`' or '<' or '>' or '?' or '\\' or '|' ? '_' : c);
        }
        return sb.ToString().Trim();
    }
}
