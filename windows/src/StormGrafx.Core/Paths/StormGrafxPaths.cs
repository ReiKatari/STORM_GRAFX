// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

namespace StormGrafx.Core.Paths;

/// <summary>
/// Resolves user data directories for STORM GRAFX (%LOCALAPPDATA%\STORM GRAFX or portable mode).
/// </summary>
public static class StormGrafxPaths
{
    private const string AppFolderName = "STORM GRAFX";
    private const string PortableMarkerFileName = "portable.txt";

    private static readonly Lazy<string> s_rootDirectory = new(ResolveRootDirectory);

    public static string RootDirectory => s_rootDirectory.Value;
    public static string SettingsFilePath => Path.Combine(RootDirectory, "settings.json");

    public static string RomsDirectory => Path.Combine(RootDirectory, "roms");
    public static string BiosDirectory => Path.Combine(RootDirectory, "bios");
    public static string SavesDirectory => Path.Combine(RootDirectory, "saves");
    public static string StatesDirectory => Path.Combine(RootDirectory, "states");
    public static string ShadersDirectory => Path.Combine(RootDirectory, "shaders");
    public static string CustomShadersDirectory => Path.Combine(ShadersDirectory, "custom");
    public static string RetroArchPackDirectory => Path.Combine(ShadersDirectory, "retroarch_pack");
    public static string OverlaysDirectory => Path.Combine(RootDirectory, "overlays");
    public static string CustomBezelsDirectory => Path.Combine(OverlaysDirectory, "custom_bezels");
    public static string CatalogDirectory => Path.Combine(RootDirectory, "catalog");
    public static string PatchesDirectory => Path.Combine(RootDirectory, "patches");
    public static string CheatsDirectory => Path.Combine(RootDirectory, "cheats");
    public static string ConfigDirectory => Path.Combine(RootDirectory, "config");
    public static string CacheDirectory => Path.Combine(RootDirectory, "cache");
    public static string CoversDirectory => Path.Combine(CacheDirectory, "covers");
    public static string ScreenshotsDirectory => Path.Combine(RootDirectory, "screenshots");
    public static string LogsDirectory => Path.Combine(RootDirectory, "logs");

    public static string RetroAchievementsQueuePath => Path.Combine(ConfigDirectory, "ra_offline_queue.json");
    public static string LibraryCachePath => Path.Combine(CacheDirectory, "rom_library.json");
    public static string CatalogCachePath => Path.Combine(CatalogDirectory, "sgw_catalog.json");
    public static string CatalogCoversDirectory => Path.Combine(CatalogDirectory, "covers");
    public static string InstalledMetaPath => Path.Combine(CatalogDirectory, "sgw_installed_meta.json");

    public static void EnsureDirectories()
    {
        try
        {
            Directory.CreateDirectory(RootDirectory);
            Directory.CreateDirectory(RomsDirectory);
            Directory.CreateDirectory(BiosDirectory);
            Directory.CreateDirectory(SavesDirectory);
            Directory.CreateDirectory(StatesDirectory);
            Directory.CreateDirectory(ShadersDirectory);
            Directory.CreateDirectory(CustomShadersDirectory);
            Directory.CreateDirectory(RetroArchPackDirectory);
            Directory.CreateDirectory(OverlaysDirectory);
            Directory.CreateDirectory(CustomBezelsDirectory);
            Directory.CreateDirectory(CatalogDirectory);
            Directory.CreateDirectory(CatalogCoversDirectory);
            Directory.CreateDirectory(PatchesDirectory);
            Directory.CreateDirectory(CheatsDirectory);
            Directory.CreateDirectory(ConfigDirectory);
            Directory.CreateDirectory(CacheDirectory);
            Directory.CreateDirectory(CoversDirectory);
            Directory.CreateDirectory(ScreenshotsDirectory);
            Directory.CreateDirectory(LogsDirectory);
            SyncBundledBios();
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[StormGrafxPaths] Warning: Failed to create directories: {ex.Message}");
        }
    }

    public static void SyncBundledBios(string? targetBiosDir = null)
    {
        try
        {
            string bundledBios = Path.Combine(AppContext.BaseDirectory, "assets", "bios");
            if (!Directory.Exists(bundledBios)) return;
            string destRoot = string.IsNullOrWhiteSpace(targetBiosDir) ? BiosDirectory : targetBiosDir.Trim();
            Directory.CreateDirectory(destRoot);
            foreach (string srcFile in Directory.EnumerateFiles(bundledBios, "*", SearchOption.AllDirectories))
            {
                string rel = Path.GetRelativePath(bundledBios, srcFile);
                string dstFile = Path.Combine(destRoot, rel);
                if (!File.Exists(dstFile) || new FileInfo(dstFile).Length == 0)
                {
                    Directory.CreateDirectory(Path.GetDirectoryName(dstFile)!);
                    File.Copy(srcFile, dstFile, overwrite: true);
                }
            }
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[StormGrafxPaths] Warning: Failed syncing bundled BIOS: {ex.Message}");
        }
    }

    public static string GetSaveFilePath(string romPathOrKey)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(SavesDirectory, $"{safe}.sav");
    }

    public static string GetSaveStateFilePath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}");
    }

    public static string GetSaveStateThumbnailPath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}.png");
    }

    public static string GetCheatsFilePath(string romKey)
    {
        string safe = SanitizeFileKey(romKey);
        return Path.Combine(CheatsDirectory, $"{safe}.json");
    }

    public static string SanitizeFileKey(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return "STORM_ROM";
        char[] invalid = Path.GetInvalidFileNameChars();
        var chars = raw.Trim().ToCharArray();
        for (int i = 0; i < chars.Length; i++)
        {
            if (Array.IndexOf(invalid, chars[i]) >= 0) chars[i] = '_';
        }
        return new string(chars);
    }

    public static IReadOnlyList<string> DiscoverRomDirectories()
    {
        var discovered = new List<string> { RomsDirectory };

        if (OperatingSystem.IsWindows())
        {
            string userProfile = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            string documents = Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments);
            string downloads = Path.Combine(userProfile, "Downloads");

            string[] candidates =
            [
                Path.Combine(downloads, "NEC"),
                Path.Combine(downloads, "TG16"),
                Path.Combine(downloads, "TurboGrafx-16"),
                Path.Combine(downloads, "PC Engine"),
                Path.Combine(downloads, "PC-FX"),
                Path.Combine(downloads, "PC-88"),
                Path.Combine(downloads, "PC-98"),
                Path.Combine(downloads, "PC-6001"),
                Path.Combine(documents, "ROMs", "NEC"),
                Path.Combine(documents, "ROMs", "TG16"),
                Path.Combine(documents, "ROMs", "PCE"),
                Path.Combine(documents, "ROMs", "PCFX"),
                Path.Combine(documents, "ROMs", "PC88"),
                Path.Combine(documents, "ROMs", "PC98"),
                Path.Combine(userProfile, "Emulation", "roms", "pcengine"),
                Path.Combine(userProfile, "Emulation", "roms", "tg16"),
                Path.Combine(userProfile, "Emulation", "roms", "tgcd"),
                Path.Combine(userProfile, "Emulation", "roms", "supergrafx"),
                Path.Combine(userProfile, "Emulation", "roms", "pcfx"),
                Path.Combine(userProfile, "Emulation", "roms", "pc6001"),
                Path.Combine(userProfile, "Emulation", "roms", "pc88"),
                Path.Combine(userProfile, "Emulation", "roms", "pc98"),
                @"D:\ROMs\NEC",
                @"D:\ROMs\TG16",
                @"D:\ROMs\PCE",
                @"D:\ROMs\PCFX",
                @"D:\ROMs\PC88",
                @"D:\ROMs\PC98",
                @"E:\ROMs\NEC",
                @"F:\ROMs\NEC"
            ];

            foreach (string candidate in candidates)
            {
                if (Directory.Exists(candidate) && !discovered.Contains(candidate, StringComparer.OrdinalIgnoreCase))
                {
                    discovered.Add(candidate);
                }
            }
        }

        return discovered;
    }

    private static string ResolveRootDirectory()
    {
        string baseDirectory = AppContext.BaseDirectory;
        string dotPortableMarker = Path.Combine(baseDirectory, ".portable");
        if (File.Exists(dotPortableMarker))
        {
            return Path.Combine(baseDirectory, "data");
        }

        string portableMarker = Path.Combine(baseDirectory, PortableMarkerFileName);
        if (File.Exists(portableMarker))
        {
            return baseDirectory;
        }

        if (OperatingSystem.IsWindows())
        {
            string localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            return Path.Combine(localAppData, AppFolderName);
        }

        string home = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        return Path.Combine(home, ".local", "share", AppFolderName);
    }
}
