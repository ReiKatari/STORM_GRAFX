// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.Text;
using StormGrafx.Core.Configuration;
using StormGrafx.Core.Library;
using StormGrafx.Core.Localization;
using StormGrafx.Core.Native;
using StormGrafx.Core.Paths;

namespace StormGrafx.Core.Subsystems;

/// <summary>
/// Merges unmatched STORM GAMES WORLD catalog entries into the main library as virtual cloud ROMs
/// when sgw_direct_play_enabled is enabled, and streams/caches them on-demand into
/// cache/sgw_stream_cache (max 1 GB LRU) without saving into user ROM folders.
/// </summary>
public static class SgwDirectPlayService
{
    public const long MaxStreamCacheBytes = 1024L * 1024L * 1024L;

    public static string StreamCacheDirectory => Path.Combine(StormGrafxPaths.CacheDirectory, "sgw_stream_cache");

    public static IReadOnlyList<GrafxRomRecord> MergeCloudCatalogIntoLibrary(
        IReadOnlyList<GrafxRomRecord> localRoms,
        IReadOnlyList<SgwCatalogGame> catalogGames,
        SgwCatalogService catalogService,
        GrafxAppSettings settings)
    {
        if (catalogGames.Count == 0) return localRoms;

        var merged = new List<GrafxRomRecord>(localRoms.Count + catalogGames.Count);
        merged.AddRange(localRoms);

        var localKeys = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (var r in localRoms)
        {
            string norm = NormalizeCloudDedupTitle(r.GetCleanTitleBeforeYear());
            if (!string.IsNullOrEmpty(norm))
            {
                localKeys.Add($"{r.Platform}|{norm}");
            }
        }

        var favSet = new HashSet<string>(settings.FavoriteRoms, StringComparer.OrdinalIgnoreCase);

        foreach (var game in catalogGames)
        {
            if (game.GameId <= 0) continue;
            if (catalogService.IsCatalogGameInstalled(game, localRoms)) continue;

            string normTitle = NormalizeCloudDedupTitle(game.Title);
            if (!string.IsNullOrEmpty(normTitle) && localKeys.Contains($"{game.Platform}|{normTitle}"))
            {
                continue;
            }

            string virtualPath = $"sgw://{game.GameId}/{game.TranslationReleaseId}";
            string ext = SgwCatalogService.DefaultExtensionForPlatform(game.Platform);
            string baseFileName = SgwCatalogService.SanitizeFileName(
                !string.IsNullOrWhiteSpace(game.TranslationFileName)
                    ? game.TranslationFileName
                    : $"{game.Title}{ext}");

            string region = ResolveCloudRegion(game);
            string? coverPath = FindExistingCatalogCover(game);
            bool hasTrans = game.IsTranslationRelease || game.HasTranslation || game.IsRussianTranslation || game.IsStormTeam;
            StormHwFlags hwFlags = StormHwFlags.None;
            if (game.Platform is StormPlatform.TgCd or StormPlatform.PcEngineCd or StormPlatform.Pcfx)
                hwFlags |= StormHwFlags.CdRom;
            if (game.Platform is StormPlatform.TgCd or StormPlatform.Pcfx or StormPlatform.Pc8001 or StormPlatform.Pc8801)
                hwFlags |= StormHwFlags.BiosReq;
            if (game.Platform == StormPlatform.Sgx)
                hwFlags |= StormHwFlags.SuperGrafx;

            var rec = new GrafxRomRecord
            {
                FilePath = virtualPath,
                FileName = baseFileName,
                Platform = game.Platform,
                Title = game.Title,
                GameCode = !string.IsNullOrWhiteSpace(game.CodeName) ? game.CodeName : $"SGW-{game.GameId}",
                Region = region,
                RomSize = (ulong)Math.Max(0L, game.FileSizeBytes),
                HardwareFlags = hwFlags,
                ActiveCoreHint = "STORM CORE",
                CoverLocalPath = coverPath,
                IsFavorite = favSet.Contains(virtualPath),
                IsCloudSgw = true,
                SgwGameId = game.GameId,
                SgwReleaseId = game.TranslationReleaseId,
                SgwDownloadUrl = game.DownloadUrl,
                SgwFallbackUrls = game.FallbackDownloadUrls.ToList(),
                SgwCoverUrl = game.CoverUrl,
                SgwIsStormTeam = game.IsStormTeam,
                SgwTranslator = game.EffectiveTranslator,
                SgwVersion = !string.IsNullOrWhiteSpace(game.CleanTranslationVersion) ? game.CleanTranslationVersion : game.CleanVersion,
                SgwHasTranslation = hasTrans,
            };

            merged.Add(rec);
        }

        return merged;
    }

    public static string? FindCachedStreamedPath(GrafxRomRecord rom)
    {
        try
        {
            if (!Directory.Exists(StreamCacheDirectory)) return null;
            string prefix = $"sgw_{rom.SgwGameId}_{rom.SgwReleaseId}_";
            foreach (string f in Directory.EnumerateFiles(StreamCacheDirectory))
            {
                string name = Path.GetFileName(f);
                if (name.StartsWith(prefix, StringComparison.OrdinalIgnoreCase) &&
                    !name.EndsWith(".part", StringComparison.OrdinalIgnoreCase) &&
                    !name.EndsWith(".tmp", StringComparison.OrdinalIgnoreCase))
                {
                    var fi = new FileInfo(f);
                    if (fi.Exists && fi.Length >= 256)
                    {
                        try { File.SetLastWriteTimeUtc(f, DateTime.UtcNow); } catch { }
                        return f;
                    }
                }
            }
        }
        catch
        {
        }
        return null;
    }

    public static SgwCatalogGame ToCatalogGame(GrafxRomRecord rom) => new()
    {
        GameId = rom.SgwGameId,
        TranslationReleaseId = rom.SgwReleaseId,
        Platform = rom.Platform,
        PlatformName = rom.PlatformFullName,
        Title = rom.Title,
        Version = rom.SgwVersion,
        TranslationVersion = rom.SgwVersion,
        FileSizeBytes = (long)rom.RomSize,
        CoverUrl = rom.SgwCoverUrl,
        DownloadUrl = rom.SgwDownloadUrl,
        FallbackDownloadUrls = rom.SgwFallbackUrls.ToList(),
        TranslationFileName = rom.FileName,
        TranslationFileUrl = rom.SgwHasTranslation ? rom.SgwDownloadUrl : string.Empty,
        IsTranslationRelease = rom.SgwReleaseId > 0,
        HasTranslation = rom.SgwHasTranslation,
        IsRussianTranslation = rom.SgwHasTranslation,
        IsStormTeam = rom.SgwIsStormTeam,
        TranslatorTeam = rom.SgwTranslator,
        Regions = [rom.Region],
    };

    public static async Task<SgwDownloadResult> StreamAndPrepareRomAsync(
        GrafxRomRecord rom,
        SgwCatalogService catalogService,
        GrafxRomLibrary library,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
    {
        string? existing = FindCachedStreamedPath(rom);
        if (!string.IsNullOrWhiteSpace(existing))
        {
            rom.StreamedLocalPath = existing;
            return new SgwDownloadResult(true, rom, existing, null, 200);
        }

        var game = ToCatalogGame(rom);
        var candidates = SgwCatalogService.BuildDownloadCandidates(game);
        if (candidates.Count == 0)
        {
            return new SgwDownloadResult(false, null, string.Empty, GrafxLoc.T("SgwMissingDownloadUrl"));
        }

        if (game.HasTranslation && game.TranslationReleaseId > 0)
        {
            _ = catalogService.PingTranslationDownloadCountAsync(game.BaseHost, game.TranslationReleaseId);
        }

        Directory.CreateDirectory(StreamCacheDirectory);
        string tempRawPath = Path.Combine(StreamCacheDirectory, $"sgw_{game.GameId}_{Guid.NewGuid():N}.part");
        string? stagedPath = null;

        try
        {
            progress?.Report(new SgwDownloadProgress(0, Math.Max(1L, game.FileSizeBytes), 0.0, GrafxLoc.T("SgwStreamPreparing")));

            var (rankedUrls, probeMap) = await catalogService.ProbeCandidateUrlsAsync(candidates, ct).ConfigureAwait(false);
            string? headerFileName = null;
            bool downloaded = false;
            string? lastError = null;
            int? lastStatus = null;

            string? topParallel = rankedUrls.FirstOrDefault(u =>
                probeMap.TryGetValue(u, out var p) && p.Succeeded && p.SupportsRange && p.TotalBytes >= 2L * 1024L * 1024L);
            if (topParallel != null && probeMap.TryGetValue(topParallel, out var topProbe))
            {
                bool ok = await catalogService.TryDownloadParallelRangeAsync(topParallel, tempRawPath, topProbe.TotalBytes, progress, ct).ConfigureAwait(false);
                if (ok && File.Exists(tempRawPath) && new FileInfo(tempRawPath).Length == topProbe.TotalBytes)
                {
                    headerFileName = topProbe.FileName;
                    downloaded = true;
                }
                else if (File.Exists(tempRawPath))
                {
                    try { File.Delete(tempRawPath); } catch { }
                }
            }

            if (!downloaded)
            {
                foreach (string url in rankedUrls)
                {
                    ct.ThrowIfCancellationRequested();
                    try
                    {
                        var outcome = await catalogService.StreamDownloadWithResumeAsync(
                            url, tempRawPath, useRange: true, game.FileSizeBytes, progress, ct).ConfigureAwait(false);
                        lastStatus = outcome.StatusCode;
                        if (outcome.Success)
                        {
                            headerFileName = outcome.FileName;
                            downloaded = true;
                            break;
                        }
                        lastError = outcome.ErrorMessage ?? $"HTTP {outcome.StatusCode}";
                    }
                    catch (OperationCanceledException)
                    {
                        throw;
                    }
                    catch (Exception ex)
                    {
                        lastError = ex.Message;
                    }
                    if (File.Exists(tempRawPath)) { try { File.Delete(tempRawPath); } catch { } }
                }
            }

            if (!downloaded || !File.Exists(tempRawPath) || new FileInfo(tempRawPath).Length == 0)
            {
                return new SgwDownloadResult(false, null, string.Empty, lastError ?? GrafxLoc.T("CommonError"), lastStatus);
            }
            if (SgwCatalogService.LooksLikeHtmlResponse(tempRawPath))
            {
                return new SgwDownloadResult(false, null, string.Empty, GrafxLoc.T("SgwHtmlInsteadOfRom"));
            }

            string preferredExt = SgwCatalogService.DefaultExtensionForPlatform(game.Platform);
            string baseFileName = SgwCatalogService.FirstNonEmpty(headerFileName, game.TranslationFileName, SgwCatalogService.SanitizeFileName(game.Title) + preferredExt);
            string finalFileName;
            stagedPath = Path.Combine(StreamCacheDirectory, $".sgw_stage_{Guid.NewGuid():N}.tmp");

            if (SgwCatalogService.IsZipArchiveMagic(tempRawPath))
            {
                progress?.Report(new SgwDownloadProgress(1, 1, 0, GrafxLoc.T("SgwExtractingArchive")));
                if (!SgwCatalogService.ExtractFirstRomEntrySafe(tempRawPath, stagedPath, StreamCacheDirectory, out string extracted))
                {
                    return new SgwDownloadResult(false, null, string.Empty, GrafxLoc.T("SgwArchiveNoValidRom"));
                }
                finalFileName = SgwCatalogService.SanitizeFileName(extracted);
            }
            else if (SgwCatalogService.IsSevenZMagic(tempRawPath) || SgwCatalogService.IsRarMagic(tempRawPath) ||
                     baseFileName.EndsWith(".7z", StringComparison.OrdinalIgnoreCase) ||
                     baseFileName.EndsWith(".rar", StringComparison.OrdinalIgnoreCase))
            {
                progress?.Report(new SgwDownloadProgress(1, 1, 0, GrafxLoc.T("SgwExtractingArchive")));
                if (!SgwCatalogService.ExtractFirstRomFromExternalArchive(tempRawPath, stagedPath, StreamCacheDirectory, StreamCacheDirectory, out string extracted))
                {
                    return new SgwDownloadResult(false, null, string.Empty, GrafxLoc.T("SgwArchiveNoValidRom"));
                }
                finalFileName = SgwCatalogService.SanitizeFileName(extracted);
            }
            else
            {
                finalFileName = SgwCatalogService.SanitizeFileName(baseFileName);
                string ext = Path.GetExtension(finalFileName).ToLowerInvariant();
                if (SgwCatalogService.IsChdMagic(tempRawPath) && ext != ".chd")
                {
                    finalFileName = Path.GetFileNameWithoutExtension(finalFileName) + ".chd";
                }
                else if (!GrafxRomLibrary.IsNecMediaExtension(ext))
                {
                    finalFileName = Path.GetFileNameWithoutExtension(finalFileName) + preferredExt;
                }
                File.Move(tempRawPath, stagedPath, overwrite: true);
            }

            if (!File.Exists(stagedPath) || SgwCatalogService.LooksLikeHtmlResponse(stagedPath) || !library.VerifyRomPayload(stagedPath, finalFileName))
            {
                return new SgwDownloadResult(false, null, string.Empty, GrafxLoc.T("SgwStagedVerifyFailed"));
            }

            string cacheDestName = $"sgw_{rom.SgwGameId}_{rom.SgwReleaseId}_{finalFileName}";
            string finalPath = Path.Combine(StreamCacheDirectory, cacheDestName);
            if (File.Exists(finalPath)) File.Delete(finalPath);
            File.Move(stagedPath, finalPath, overwrite: true);
            stagedPath = null;

            EnforceLruQuota(StreamCacheDirectory, MaxStreamCacheBytes);
            rom.StreamedLocalPath = finalPath;
            return new SgwDownloadResult(true, rom, finalPath, null, 200);
        }
        finally
        {
            try { if (File.Exists(tempRawPath)) File.Delete(tempRawPath); } catch { }
            try { if (!string.IsNullOrEmpty(stagedPath) && File.Exists(stagedPath)) File.Delete(stagedPath); } catch { }
        }
    }

    public static void EnforceLruQuota(string cacheDir, long maxBytes = MaxStreamCacheBytes)
    {
        try
        {
            if (!Directory.Exists(cacheDir)) return;
            var files = new DirectoryInfo(cacheDir)
                .GetFiles("*", SearchOption.TopDirectoryOnly)
                .Where(f => !f.Name.StartsWith(".sgw_stage_", StringComparison.OrdinalIgnoreCase) &&
                            !f.Name.EndsWith(".part", StringComparison.OrdinalIgnoreCase))
                .OrderBy(f => f.LastWriteTimeUtc)
                .ToList();

            long total = files.Sum(f => f.Length);
            int idx = 0;
            while (total > maxBytes && idx < files.Count)
            {
                long len = files[idx].Length;
                try
                {
                    files[idx].Delete();
                    total -= len;
                }
                catch
                {
                }
                idx++;
            }
        }
        catch
        {
        }
    }

    private static string ResolveCloudRegion(SgwCatalogGame game)
    {
        if (game.IsRussianTranslation || game.IsTranslationRelease) return "Russia";
        if (game.Regions.Count > 0 && !string.IsNullOrWhiteSpace(game.Regions[0])) return game.Regions[0];
        return "World";
    }

    private static string? FindExistingCatalogCover(SgwCatalogGame game)
    {
        try
        {
            string dir = StormGrafxPaths.CatalogCoversDirectory;
            if (!Directory.Exists(dir) || game.GameId <= 0) return null;
            foreach (string f in Directory.EnumerateFiles(dir, $"sgw_{game.GameId}_*.img"))
            {
                if (new FileInfo(f).Length > 256) return f;
            }
        }
        catch
        {
        }
        return null;
    }

    private static string NormalizeCloudDedupTitle(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        var sb = new StringBuilder(raw.Length);
        foreach (char c in raw.ToLowerInvariant())
        {
            if (char.IsLetterOrDigit(c)) sb.Append(c);
        }
        return sb.ToString();
    }
}
