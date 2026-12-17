package com.stormgrafx.emulator.data

import android.content.Context
import com.stormgrafx.emulator.model.ConsoleSystem
import com.stormgrafx.emulator.model.RomEntry
import com.stormgrafx.emulator.sgw.SgwApiClient
import com.stormgrafx.emulator.sgw.SgwSmartDns
import com.stormgrafx.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.sync.Mutex
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

abstract class BoxArtRepositoryBase {

    protected val TAG = "BoxArtRepository"

    protected val USER_AGENT = "STORM-GRAFX/1.7.1 (Android)"

    protected val FUZZY_MATCH_THRESHOLD = 0.58

    protected val REPO_TG16 = "NEC_-_PC_Engine_-_TurboGrafx_16"

    protected val REPO_TGCD = "NEC_-_PC_Engine_CD_-_TurboGrafx-CD"

    protected val REPO_SGFX = "NEC_-_PC_Engine_SuperGrafx"

    protected val REPO_PCFX = "NEC_-_PC-FX"

    protected val REPO_PC6001 = "NEC_-_PC-88"

    protected val REPO_PC8001 = "NEC_-_PC-88"

    protected val REPO_PC8801 = "NEC_-_PC-88"

    protected val REPO_PC98 = "NEC_-_PC-98"

    protected data class IndexEntry(
        val fileName: String,
        val normalized: String,
        val tokens: Set<String>,
        val regionScore: Int,
        val regionTags: Set<String>,
        val isSecondaryRelease: Boolean,
    )

    protected val client: OkHttpClient by lazy {
        SgwSmartDns.createFastHttpClient(
            connectTimeoutSec = 8L,
            readTimeoutSec = 12L,
            writeTimeoutSec = 12L,
            callTimeoutSec = 18L,
            maxRequestsPerHost = 12,
        )
    }

    protected val indexMutexes = ConsoleSystem.entries.associateWith { Mutex() }

    protected val indexCache = ConcurrentHashMap<ConsoleSystem, List<IndexEntry>>()

    protected val exactIndexMultiMap = ConcurrentHashMap<ConsoleSystem, Map<String, MutableList<IndexEntry>>>()

    protected val sgwCoverUrlCache = ConcurrentHashMap<String, String>()

    protected val failedLibretro = ConcurrentHashMap<String, Long>()

    protected val failedRa = ConcurrentHashMap<String, Long>()

    protected fun libretroCacheDir(context: Context): File =
        File(context.filesDir, "boxart").apply { mkdirs() }

    protected fun sgwCoverCacheDir(context: Context): File =
        File(context.cacheDir, "sgw_covers").apply { mkdirs() }

    protected fun raCacheDir(context: Context): File =
        File(context.filesDir, "ra_boxart").apply { mkdirs() }

    protected fun customDir(context: Context): File =
        File(context.filesDir, "custom_covers").apply { mkdirs() }

    protected fun downloadedIndexFile(context: Context, system: ConsoleSystem): File =
        File(libretroCacheDir(context), "gh_index_${system.name.lowercase()}_v2.txt")

    protected fun coverKey(rom: RomEntry): String {
        val base = rom.md5.ifBlank { rom.crc32.toString(16) }.ifBlank { rom.fileName.hashCode().toString() }
        return "${rom.consoleSystem.name.lowercase()}_${base.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
    }

    protected fun repoNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.TG16, ConsoleSystem.PC_ENGINE, ConsoleSystem.TURBOEXPRESS -> REPO_TG16
        ConsoleSystem.TGCD, ConsoleSystem.PC_ENGINE_CD -> REPO_TGCD
        ConsoleSystem.SGFX -> REPO_SGFX
        ConsoleSystem.PCFX -> REPO_PCFX
        ConsoleSystem.PC6001, ConsoleSystem.PC6601 -> REPO_PC6001
        ConsoleSystem.PC8001 -> REPO_PC8001
        ConsoleSystem.PC8801 -> REPO_PC8801
        ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> REPO_PC98
    }

    protected fun branchForRepo(repo: String): String =
        if (repo == REPO_PC8801) "main" else "master"

    protected fun assetNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.TG16, ConsoleSystem.PC_ENGINE, ConsoleSystem.TURBOEXPRESS -> "boxart_index/pce.txt"
        ConsoleSystem.TGCD, ConsoleSystem.PC_ENGINE_CD -> "boxart_index/pcecd.txt"
        ConsoleSystem.SGFX -> "boxart_index/sgx.txt"
        ConsoleSystem.PCFX -> "boxart_index/pcfx.txt"
        ConsoleSystem.PC6001, ConsoleSystem.PC6601, ConsoleSystem.PC8001, ConsoleSystem.PC8801 -> "boxart_index/pc88.txt"
        ConsoleSystem.PC9801, ConsoleSystem.PC9821 -> "boxart_index/pc98.txt"
    }

    protected fun buildImageUrls(system: ConsoleSystem, fileName: String, folder: String = "Named_Boxarts"): List<String> {
        val repo = repoNameFor(system)
        val branch = branchForRepo(repo)
        val encoded = encodePathSegment(fileName)
        val thumbnailsRepo = repo.replace("_", "%20")
        return listOf(
            "https://raw.githubusercontent.com/libretro-thumbnails/$repo/$branch/$folder/$encoded",
            "https://thumbnails.libretro.com/$thumbnailsRepo/$folder/$encoded",
            "https://cdn.jsdelivr.net/gh/libretro-thumbnails/$repo@$branch/$folder/$encoded",
            "https://fastly.jsdelivr.net/gh/libretro-thumbnails/$repo@$branch/$folder/$encoded",
        )
    }

    protected fun encodePathSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8")
            .replace("+", "%20")
            .replace("%28", "(")
            .replace("%29", ")")
            .replace("%2C", ",")
            .replace("%27", "'")
    }

    /**
     * Maps SGW / No-Intro region tokens (including comma/slash-separated strings like "US, EU")
     * to canonical Libretro region tags: USA, EUROPE, JAPAN, AUSTRALIA, WORLD, RUSSIA.
     */
    internal fun mapRegionsToLibretro(regions: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (raw in regions) {
            for (part in raw.split(Regex("[,/|]+"))) {
                when (part.trim().uppercase(Locale.ROOT)) {
                    "US", "USA", "U" -> out.add("USA")
                    "EU", "EUR", "EUROPE", "E",
                    "FR", "FRA", "FRANCE",
                    "DE", "GER", "DEU", "GERMANY",
                    "ES", "SPA", "ESP", "SPAIN",
                    "IT", "ITA", "ITALY",
                    "NL", "NETHERLANDS", "SE", "SWEDEN", "UK", "GB" -> out.add("EUROPE")
                    "JP", "JPN", "JAPAN", "J" -> out.add("JAPAN")
                    "KR", "KOR", "KOREA" -> out.add("KOREA")
                    "CN", "CHN", "CHINA", "TW", "TWN", "TAIWAN", "HK", "HKG" -> out.add("ASIA")
                    "AU", "AUS", "AUSTRALIA" -> out.add("AUSTRALIA")
                    "WW", "WORLD", "W", "WLD" -> out.add("WORLD")
                    "RU", "RUS", "RUSSIA" -> out.add("RUSSIA")
                }
            }
        }
        return out.toList()
    }

    protected fun systemsWithFallback(platform: ConsoleSystem): List<ConsoleSystem> = when (platform) {
        ConsoleSystem.TG16, ConsoleSystem.PC_ENGINE, ConsoleSystem.TURBOEXPRESS -> listOf(ConsoleSystem.TG16, ConsoleSystem.SGFX, ConsoleSystem.TGCD)
        ConsoleSystem.TGCD, ConsoleSystem.PC_ENGINE_CD -> listOf(ConsoleSystem.TGCD, ConsoleSystem.TG16)
        ConsoleSystem.SGFX -> listOf(ConsoleSystem.SGFX, ConsoleSystem.TG16)
        ConsoleSystem.PCFX -> listOf(ConsoleSystem.PCFX)
        ConsoleSystem.PC6001, ConsoleSystem.PC6601 -> listOf(ConsoleSystem.PC6001)
        ConsoleSystem.PC8001 -> listOf(ConsoleSystem.PC8001, ConsoleSystem.PC8801)
        ConsoleSystem.PC8801 -> listOf(ConsoleSystem.PC8801, ConsoleSystem.PC8001, ConsoleSystem.PC9801)
        ConsoleSystem.PC9801 -> listOf(ConsoleSystem.PC9801, ConsoleSystem.PC9821)
        ConsoleSystem.PC9821 -> listOf(ConsoleSystem.PC9821, ConsoleSystem.PC9801)
    }

    protected fun extractPreferredRegionsForRom(rom: RomEntry): List<String> {
        val extracted = SgwVersionMatcher.extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
        val mappedExtracted = mapRegionsToLibretro(extracted)
        if (mappedExtracted.isNotEmpty()) {
            return mappedExtracted
        }
        val fromRomField = mapRegionsToLibretro(listOf(rom.region))
        return fromRomField.filter { it != "WORLD" }
    }

    protected suspend fun fetchRaBoxArt(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedRa[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 5L * 60 * 1000) {
                return null
            }
        }
        val hash = rom.md5.trim().lowercase(Locale.ROOT)
        if (hash.length != 32) return null

        val outFile = File(raCacheDir(context), "$key.png")
        val artUrl = RetroAchievementsClient.resolveGameBoxArtUrl(context, hash) ?: run {
            failedRa[key] = System.currentTimeMillis()
            return null
        }
        val saved = downloadImageToFile(artUrl, outFile)
        if (saved == null) {
            failedRa[key] = System.currentTimeMillis()
        }
        return saved
    }

    protected fun parseIndex(system: ConsoleSystem, raw: String): List<IndexEntry> {
        val exactMulti = HashMap<String, MutableList<IndexEntry>>(4096)
        val entries = ArrayList<IndexEntry>(4096)
        val parenGroupRegex = Regex("""\(([^)]+)\)""")

        raw.lineSequence().forEach { line ->
            val fileName = line.trim()
            if (fileName.isEmpty() || !fileName.endsWith(".png", ignoreCase = true)) return@forEach

            val regionTags = LinkedHashSet<String>()
            for (m in parenGroupRegex.findAll(fileName)) {
                val inner = m.groupValues[1]
                for (token in inner.split(Regex("""[,/]+"""))) {
                    when (token.trim().uppercase(Locale.ROOT)) {
                        "USA" -> regionTags.add("USA")
                        "EUROPE" -> regionTags.add("EUROPE")
                        "JAPAN" -> regionTags.add("JAPAN")
                        "AUSTRALIA" -> regionTags.add("AUSTRALIA")
                        "WORLD" -> regionTags.add("WORLD")
                    }
                }
            }

            val regionScore = when {
                fileName.contains("(USA, Europe", ignoreCase = true) -> 5
                "USA" in regionTags -> 4
                "WORLD" in regionTags -> 3
                "EUROPE" in regionTags -> 2
                "AUSTRALIA" in regionTags -> 2
                "JAPAN" in regionTags -> 1
                else -> 0
            }
            val isSecondary = fileName.contains("(Virtual Console", ignoreCase = true) ||
                fileName.contains("(Beta", ignoreCase = true) ||
                fileName.contains("(Proto", ignoreCase = true) ||
                fileName.contains("(Sample", ignoreCase = true) ||
                fileName.contains("(Demo", ignoreCase = true)

            val clean = fileName.removeSuffix(".png").substringBefore(" (").substringBefore(" [")
            val norm = normalize(clean)
            if (norm.isNotEmpty()) {
                val toks = norm.split(' ').filter { it.isNotEmpty() }.toSet()
                val entry = IndexEntry(
                    fileName = fileName,
                    normalized = norm,
                    tokens = toks,
                    regionScore = regionScore,
                    regionTags = regionTags,
                    isSecondaryRelease = isSecondary,
                )
                entries.add(entry)
                exactMulti.getOrPut(norm) { ArrayList(2) }.add(entry)
            }
        }

        exactIndexMultiMap[system] = exactMulti
        indexCache[system] = entries
        return entries
    }

    protected fun regionMatchRank(entry: IndexEntry, preferredRegions: List<String>): Int {
        if (preferredRegions.isEmpty()) return 0
        if ("RUSSIA" in preferredRegions &&
            preferredRegions.none { it == "USA" || it == "EUROPE" || it == "JAPAN" || it == "AUSTRALIA" }
        ) {
            return when {
                "USA" in entry.regionTags -> 3
                "EUROPE" in entry.regionTags -> 2
                "WORLD" in entry.regionTags -> 1
                else -> 0
            }
        }
        val primary = preferredRegions.first()
        return when {
            entry.regionTags.size == 1 && entry.regionTags.first() == primary -> 5
            preferredRegions.all { it in entry.regionTags } -> 4
            entry.regionTags.any { it in preferredRegions } -> 3
            "WORLD" in entry.regionTags -> 2
            "WORLD" in preferredRegions -> 1
            else -> 0
        }
    }

    protected fun compareEntriesByRegion(a: IndexEntry, b: IndexEntry, preferredRegions: List<String>): Int {
        val rankCmp = regionMatchRank(a, preferredRegions).compareTo(regionMatchRank(b, preferredRegions))
        if (rankCmp != 0) return rankCmp
        val primaryReleaseCmp = (!a.isSecondaryRelease).compareTo(!b.isSecondaryRelease)
        if (primaryReleaseCmp != 0) return primaryReleaseCmp
        return a.regionScore.compareTo(b.regionScore)
    }

    protected fun downloadImageToFile(
        url: String,
        outFile: File,
        httpClientOverride: OkHttpClient? = null,
    ): String? {
        val parent = outFile.parentFile ?: return null
        parent.mkdirs()
        val tmpFile = File(parent, "${outFile.name}.tmp_${System.nanoTime()}")
        return try {
            val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
            val ua = if (host == "retroachievements.org" || host.endsWith(".retroachievements.org")) {
                RetroAchievementsClient.buildUserAgent()
            } else {
                USER_AGENT
            }
            val activeClient = httpClientOverride ?: if (
                host == "stormgamesworld.ru" || host.endsWith(".stormgamesworld.ru")
            ) {
                SgwApiClient.imageHttpClient
            } else {
                client
            }
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .build()
            activeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (!isValidImageBytes(bytes)) return null
                FileOutputStream(tmpFile, false).use {
                    it.write(bytes)
                    it.flush()
                }
                if (outFile.exists() && !outFile.delete()) {
                    return null
                }
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                }
                if (outFile.isFile && outFile.length() > 128L) outFile.absolutePath else null
            }
        } catch (_: Throwable) {
            null
        } finally {
            if (tmpFile.exists()) {
                runCatching { tmpFile.delete() }
            }
        }
    }

    protected fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 256) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isWebp = bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte()
        return isPng || isJpg || isWebp
    }

    protected val japanRomajiAliases: Map<String, List<String>> = mapOf(
        "golden sun" to listOf("ougon no taiyou hirakareshi fuuin"),
        "golden sun the lost age" to listOf("ougon no taiyou ushinawareshi toki"),
        "final fantasy tactics advance" to listOf("final fantasy tactics advance"),
        "fire emblem" to listOf("fire emblem rekka no ken"),
        "fire emblem the blazing blade" to listOf("fire emblem rekka no ken"),
        "fire emblem the binding blade" to listOf("fire emblem fuuin no tsurugi"),
        "fire emblem the sacred stones" to listOf("fire emblem seima no kouseki"),
        "the legend of zelda the minish cap" to listOf("zelda no densetsu fushigi no boushi"),
        "legend of zelda the the minish cap" to listOf("zelda no densetsu fushigi no boushi"),
        "the legend of zelda links awakening dx" to listOf("zelda no densetsu yume o miru shima dx"),
        "legend of zelda the links awakening dx" to listOf("zelda no densetsu yume o miru shima dx"),
        "the legend of zelda oracle of seasons" to listOf("zelda no densetsu fushigi no ki no mi daichi no shou"),
        "the legend of zelda oracle of ages" to listOf("zelda no densetsu fushigi no ki no mi jikuu no shou"),
        "castlevania aria of sorrow" to listOf("castlevania akatsuki no minuet"),
        "castlevania harmony of dissonance" to listOf("castlevania byakuya no concerto"),
        "castlevania circle of the moon" to listOf("akumajou dracula circle of the moon"),
        "advance wars" to listOf("game boy wars advance 1 2"),
        "advance wars 2 black hole rising" to listOf("game boy wars advance 1 2"),
        "mario and luigi superstar saga" to listOf("mario and luigi rpg"),
        "mario kart super circuit" to listOf("mario kart advance"),
        "kirby nightmare in dream land" to listOf("hoshi no kirby yume no izumi deluxe"),
        "kirby and the amazing mirror" to listOf("hoshi no kirby kagami no daimeikyuu"),
        "tactics ogre the knight of lodis" to listOf("tactics ogre gaiden the knight of lodis"),
        "mega man battle network" to listOf("battle network rockman exe"),
        "mega man zero" to listOf("rockman zero"),
        "mega man zero 2" to listOf("rockman zero 2"),
        "mega man zero 3" to listOf("rockman zero 3"),
        "mega man zero 4" to listOf("rockman zero 4"),
        "pokemon red" to listOf("pocket monsters aka"),
        "pokemon blue" to listOf("pocket monsters ao"),
        "pokemon yellow" to listOf("pocket monsters pikachu"),
        "pokemon gold" to listOf("pocket monsters kin"),
        "pokemon silver" to listOf("pocket monsters gin"),
    )

    protected fun buildSgwTitleVariants(
        title: String,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = title.trim()
        if (raw.isEmpty()) return emptyList()
        val stripped = raw
            .replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace("_", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val res = LinkedHashSet<String>()
        if ("JAPAN" in preferredRegions) {
            val lookupKeys = listOf(normalize(stripped), normalize(raw)).filter { it.isNotBlank() }.distinct()
            for (key in lookupKeys) {
                japanRomajiAliases[key]?.forEach(res::add)
            }
        }
        if (stripped.isNotBlank()) {
            res.add(stripped)
            if (stripped.startsWith("The ", ignoreCase = true)) {
                val tail = stripped.drop(4)
                val colonIdx = tail.indexOf(':')
                if (colonIdx > 0) {
                    val mainPart = tail.substring(0, colonIdx).trim()
                    val subPart = tail.substring(colonIdx + 1).trim()
                    res.add("$mainPart, The - $subPart")
                }
                res.add("$tail, The")
            }
            if (stripped.contains(":")) {
                res.add(stripped.replace(": ", " - ").replace(":", " -"))
            }
            if (stripped.contains(" - ")) {
                res.add(stripped.substringBefore(" - ").trim())
            }
            val noVer = stripped.replace(
                Regex("""\b(v\d[\d.]*|rev\s*\d+|rus|eng|mod|m\.\s*rus|hack|patched|gb|gbc|gba)\b""", RegexOption.IGNORE_CASE),
                " ",
            ).replace(Regex("""\s+"""), " ").trim()
            if (noVer.isNotBlank()) res.add(noVer)
        }
        res.add(raw)
        if (raw.contains(":")) {
            res.add(raw.replace(": ", " - ").replace(":", " -"))
        }
        return res.filter { it.isNotBlank() }
    }

    protected fun buildCandidates(
        rom: RomEntry,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = rom.fileName.substringBeforeLast('.')
        val res = LinkedHashSet<String>(buildSgwTitleVariants(raw, preferredRegions))
        if (rom.internalTitle.isNotBlank() && rom.internalTitle.length >= 3) {
            res.add(rom.internalTitle.trim())
        }
        return res.toList()
    }

    protected fun directProbeNames(rom: RomEntry, preferredRegions: List<String>): List<String> {
        val raw = rom.fileName.substringBeforeLast('.').trim()
        val clean = raw.replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replace(":", " -")
        val out = LinkedHashSet<String>()
        out.add(raw)
        for (reg in preferredRegions) {
            when (reg) {
                "USA" -> {
                    out.add("$clean (USA)")
                    out.add("$clean (USA, Europe)")
                }
                "EUROPE" -> out.add("$clean (Europe)")
                "JAPAN" -> out.add("$clean (Japan)")
                "AUSTRALIA" -> out.add("$clean (Australia)")
                "WORLD" -> out.add("$clean (World)")
            }
        }
        out.add("$clean (USA, Europe)")
        out.add("$clean (USA)")
        out.add("$clean (Europe)")
        out.add("$clean (World)")
        out.add("$clean (Japan)")
        return out.filter { it.isNotBlank() }
    }

    protected fun sanitizeLibretroFileName(name: String): String {
        val sb = StringBuilder(name.length)
        for (c in name) {
            sb.append(if (c in "&*/:`<>?\\|") '_' else c)
        }
        return sb.toString().trim()
    }

    protected fun sha1Hex24(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    protected fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("""\p{M}+"""), "")
            .lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace("'", "")
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
            .replace(Regex("""\b(19\d\d|20\d\d)\b"""), " ")
            .replace(Regex("""\biii\b"""), "3")
            .replace(Regex("""\bii\b"""), "2")
            .replace(Regex("""\biv\b"""), "4")
            .replace(Regex("""\bvi\b"""), "6")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
            .replace(Regex("""\s+"""), " ")
    }
}
