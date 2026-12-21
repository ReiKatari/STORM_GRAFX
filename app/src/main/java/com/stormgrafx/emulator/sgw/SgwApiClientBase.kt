package com.stormgrafx.emulator.sgw

import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.TimeUnit

abstract class SgwApiClientBase : SgwApiClientCoreBase() {

    protected val FULL_PAREN_META_REGEX = Regex(
        """\([^()]*?\s-\s((?:PCE|SGFX|PCFX|NECD|NEC|TG16|TCD|FXCD)-[A-Za-z0-9]{3,5}(?:-[A-Za-z0-9]{2,4})?)\s-\s([0-9A-Fa-f]{4,16})\)""",
        RegexOption.IGNORE_CASE,
    )

    protected val CODE_NAME_REGEX = Regex(
        """\b((?:PCE|SGFX|PCFX|NECD|NEC|TG16|TCD|FXCD)-[A-Za-z0-9]{3,5}(?:-[A-Za-z0-9]{2,4})?)\b""",
        RegexOption.IGNORE_CASE,
    )

    internal fun isCoverConflictingWithRegions(coverUrl: String, regions: List<String>): Boolean {
        if (coverUrl.isBlank() || regions.isEmpty()) return false
        val entryRegions = normalizeRegionSet(regions)
        if (entryRegions.isEmpty() || "WW" in entryRegions) return false

        val rawTail = coverUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val fileName = runCatching { URLDecoder.decode(rawTail, "UTF-8") }.getOrDefault(rawTail)
        val coverRegions = LinkedHashSet<String>()
        for (match in COVER_BRACKET_GROUP_REGEX.findAll(fileName)) {
            val tokens = match.groupValues[1].split(Regex("""[,/|]+"""))
            for (tok in tokens) {
                mapExplicitBracketRegionToken(tok)?.let(coverRegions::add)
            }
        }
        if (coverRegions.isEmpty() || "WW" in coverRegions) return false
        return coverRegions.none { it in entryRegions }
    }

    protected fun normalizeRegionSet(regions: List<String>): Set<String> {
        val out = LinkedHashSet<String>()
        for (r in regions) {
            for (part in r.split(Regex("""[,/|]+"""))) {
                mapExplicitBracketRegionToken(part)?.let(out::add)
            }
        }
        return out
    }

    protected fun mapExplicitBracketRegionToken(raw: String): String? {
        return when (raw.trim().uppercase(Locale.ROOT)) {
            "US", "USA", "U" -> "USA"
            "EU", "EUR", "EUROPE", "E" -> "EUR"
            "JP", "JPN", "JAPAN", "J" -> "JPN"
            "WW", "WORLD", "W", "WLD" -> "WW"
            "AU", "AUS", "AUSTRALIA" -> "AUS"
            "RU", "RUS", "RUSSIA" -> "RUS"
            "KR", "KOR", "KOREA" -> "KOR"
            "CN", "CHN", "CHINA" -> "CHN"
            "DE", "GER", "DEU", "GERMANY" -> "GER"
            "FR", "FRA", "FRANCE" -> "FRA"
            "IT", "ITA", "ITALY" -> "ITA"
            "ES", "SPA", "ESP", "SPAIN" -> "SPA"
            "TW", "TWN", "TAIWAN" -> "TWN"
            else -> null
        }
    }

    internal fun stripHtmlTagsAndEntities(raw: String): String {
        if (raw.isBlank()) return ""
        var text = HTML_LINE_BREAK_REGEX.replace(raw, "\n")
        text = HTML_LIST_ITEM_REGEX.replace(text, "- ")
        text = HTML_TAG_REGEX.replace(text, "")
        text = text
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&ndash;", "-", ignoreCase = true)
            .replace("&mdash;", "-", ignoreCase = true)
        text = NUMERIC_ENTITY_DEC_REGEX.replace(text) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) {
                if (code in 0x2012..0x2015) "-" else String(Character.toChars(code))
            } else {
                match.value
            }
        }
        text = NUMERIC_ENTITY_HEX_REGEX.replace(text) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) {
                if (code in 0x2012..0x2015) "-" else String(Character.toChars(code))
            } else {
                match.value
            }
        }
        return text
            .replace(Regex("""[\u2012\u2013\u2014\u2015]"""), "-")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    internal fun extractCodeNameAndSerialId(finalTitle: String): Pair<String?, String?> {
        if (finalTitle.isBlank()) return null to null
        val fullMatch = FULL_PAREN_META_REGEX.find(finalTitle)
        if (fullMatch != null) {
            val code = fullMatch.groupValues[1].trim().uppercase()
            val hex = fullMatch.groupValues[2].trim().uppercase()
            return code to hex
        }
        val code = CODE_NAME_REGEX.find(finalTitle)?.groupValues?.getOrNull(1)?.trim()?.uppercase()
        val serial = PAREN_SERIAL_HEX_REGEX.find(finalTitle)?.groupValues?.getOrNull(1)?.trim()?.uppercase()
        return code to serial
    }

    protected val jsonClient: OkHttpClient by lazy {
        SgwSmartDns.createHttpClient()
            .newBuilder()
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    protected val platformResolveClient: OkHttpClient by lazy {
        jsonClient.newBuilder()
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    protected data class ParsedTranslationRelease(
        val release: SgwTranslationRelease,
        val isCurrent: Boolean,
        val internalBuild: Int,
    )

    protected fun parseProgressPercent(o: JSONObject): Int? {
        if (!o.has("progress") || o.isNull("progress")) return null
        val raw = o.opt("progress")
        return when (raw) {
            is Number -> raw.toInt().takeIf { it in 0..100 }
            is String -> raw.trim().removeSuffix("%").trim().toIntOrNull()?.takeIf { it in 0..100 }
            else -> null
        }
    }

    protected suspend fun executeGetString(url: String, client: OkHttpClient = jsonClient): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val call = client.newCall(request)
        val completionHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            call.cancel()
        }
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("${StormGrafxApplication.appString(R.string.err_http_fmt, response.code)} ($url)")
                }
                response.body?.string().orEmpty()
            }
        } finally {
            completionHandle?.dispose()
        }
    }

    protected fun parseGamesPageResponse(
        raw: String,
        platform: SgwPlatform,
        sourceKind: SgwSourceKind,
    ): Pair<List<SgwGameEntry>, String?> {
        val trimmed = raw.trim()
        val arr: JSONArray
        var nextCursor: String? = null
        if (trimmed.startsWith("[")) {
            arr = JSONArray(trimmed)
        } else if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            arr = extractArrayFromObject(obj, "games", "items", "data")
            nextCursor = obj.optCleanString("nextCursor")
                .ifBlank { obj.optJSONObject("pagination")?.optCleanString("nextCursor").orEmpty() }
                .takeIf { it.isNotBlank() }
        } else {
            throw IOException(StormGrafxApplication.appString(R.string.err_unexpected_sgw_json))
        }
        val out = ArrayList<SgwGameEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            parseGameObject(o, platform, sourceKind)?.let(out::add)
        }
        return out to nextCursor
    }

    protected fun parseGameObject(o: JSONObject, platform: SgwPlatform, sourceKind: SgwSourceKind): SgwGameEntry? {
        if (sourceKind == SgwSourceKind.MAIN_CATALOG && o.has("fileExists") && !o.optBoolean("fileExists", true)) {
            return null
        }
        val id = o.optInt("id", 0)
        val title = o.optCleanString("title")
            .ifBlank { o.optCleanString("correctTitle") }
            .ifBlank { o.optCleanString("correctTitle2") }
            .ifBlank { o.optCleanString("name") }
            .ifBlank { o.optCleanString("finalTitle") }
        if (id <= 0 || title.isBlank()) return null

        val finalTitle = o.optCleanString("finalTitle").ifBlank { title }
        val regions = extractRegions(o, finalTitle)
        val (parsedCodeName, parsedSerialId) = extractCodeNameAndSerialId(finalTitle)
        val codeName = o.optCleanString("codeName").ifBlank { parsedCodeName.orEmpty() }.takeIf { it.isNotBlank() }
        val serialId = o.optCleanString("serialId").ifBlank { parsedSerialId.orEmpty() }.takeIf { it.isNotBlank() }

        val rawCover = o.optCleanString("cover")
            .ifBlank { o.optCleanString("coverUrl") }
            .ifBlank { o.optCleanString("boxArtUrl") }
        val resolvedRawCover = rawCover
            .takeIf { it.isNotBlank() }
            ?.let(::resolveUrl)
        val coverUrl = resolvedRawCover
            ?.takeUnless { isCoverConflictingWithRegions(it, regions) }

        val version = stripVersionPrefix(o.optCleanString("version"))
        val gameVersion = stripVersionPrefix(o.optCleanString("gameVersion"))
            .ifBlank { version }
            .takeIf { it.isNotBlank() }

        val size = o.optLong("fileSize", 0L).takeIf { it > 0L }
            ?: o.optLong("sizeBytes", 0L).takeIf { it > 0L }
            ?: o.optLong("fileSizeBytes", 0L).takeIf { it > 0L }
            ?: parseHumanSizeToBytes(o.optCleanString("size")).takeIf { it > 0L }
            ?: parseHumanSizeToBytes(o.optCleanString("size"))

        val modsArray = o.optJSONArray("mods")
        val hasMods = modsArray != null && modsArray.length() > 0
        val modTranslation = parseModsTranslationInfo(modsArray)

        val apiTranslator = o.optCleanString("translator")
            .ifBlank { o.optCleanString("team") }
            .ifBlank { o.optCleanString("author") }
            .takeIf { it.isNotBlank() }
        val translator = apiTranslator ?: modTranslation.translator

        val translationVersion = stripVersionPrefix(o.optCleanString("translationVersion"))
            .ifBlank { stripVersionPrefix(o.optCleanString("rusVersion")) }
            .takeIf { it.isNotBlank() }
            ?: modTranslation.version

        val hasRusTextLang = hasRussianTextLang(o.optJSONArray("textLangs"))
        val hasModTranslation = modTranslation.translator != null ||
            modTranslation.version != null ||
            !modTranslation.rawInfo.isNullOrBlank()
        val hasTrans = o.optBoolean("hasTranslation", false) ||
            sourceKind == SgwSourceKind.TRANSLATION ||
            translator != null ||
            hasModTranslation ||
            hasRusTextLang

        val releaseId = o.optInt("latestReleaseId", o.optInt("releaseId", 0)).takeIf { it > 0 }
        val fallbackStatic = o.optCleanString("fileUrl")
            .ifBlank { o.optCleanString("url") }
            .takeIf { it.isNotBlank() }
            ?.let(::resolveUrl)

        val primaryDl: String
        val fallbackUrls: List<String>
        if (sourceKind == SgwSourceKind.MAIN_CATALOG) {
            primaryDl = "${SgwApiClient.BASE_URL}/api/games/$id/download"
            fallbackUrls = listOfNotNull(
                fallbackStatic,
                if (hasTrans || hasMods) "${SgwApiClient.BASE_URL}/dl/game/$id" else null,
            ).filter { it.isNotBlank() && it != primaryDl }.distinct()
        } else {
            primaryDl = if (releaseId != null) {
                "${SgwApiClient.BASE_URL}/dl/$releaseId"
            } else {
                "${SgwApiClient.BASE_URL}/dl/game/$id"
            }
            fallbackUrls = listOfNotNull(
                fallbackStatic,
                "${SgwApiClient.BASE_URL}/dl/game/$id",
                "${SgwApiClient.BASE_URL}/api/games/$id/download",
            ).filter { it.isNotBlank() && it != primaryDl }.distinct()
        }

        val md5 = o.optCleanString("md5").takeIf { it.isNotBlank() }
        val crc = o.optCleanString("crc").takeIf { it.isNotBlank() }
        val chdSha1 = o.optCleanString("chdSha1").ifBlank { o.optCleanString("chd_sha1") }.takeIf { it.isNotBlank() }
        val fileName = o.optCleanString("fileName")
            .ifBlank { o.optCleanString("filename") }
            .takeIf { it.isNotBlank() }

        return SgwGameEntry(
            id = id,
            title = title,
            normalizedTitle = SgwVersionMatcher.normalizeTitle(title),
            platform = platform,
            version = version,
            releaseYear = extractReleaseYear(o, finalTitle),
            fileSizeBytes = size,
            coverUrl = coverUrl,
            rawCoverUrl = resolvedRawCover,
            downloadUrl = primaryDl,
            fallbackDownloadUrl = fallbackUrls.firstOrNull(),
            sourceKind = sourceKind,
            hasTranslation = hasTrans,
            translatorTeam = translator,
            translationReleaseId = releaseId,
            isStormTeam = translator?.contains("STORM", ignoreCase = true) == true,
            regions = regions,
            codeName = codeName,
            serialId = serialId,
            translationVersion = translationVersion,
            fallbackDownloadUrls = fallbackUrls,
            md5 = md5,
            crc = crc,
            fileName = fileName,
            gameVersion = gameVersion,
            chdSha1 = chdSha1,
        )
    }

    protected fun extractRegions(o: JSONObject, finalTitle: String): List<String> {
        val arr = o.optJSONArray("regions")
        if (arr != null && arr.length() > 0) {
            val fromArray = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty() && !item.equals("null", ignoreCase = true)) {
                    item.split(Regex("""[,/|]+"""))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                        .forEach { fromArray.add(it) }
                }
            }
            if (fromArray.isNotEmpty()) return fromArray.distinct()
        }
        val regionLabel = o.optCleanString("regionLabel")
        if (regionLabel.isNotBlank()) {
            val split = regionLabel.split(Regex("""[,/|]+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                .distinct()
            if (split.isNotEmpty()) return split
        }
        if (finalTitle.isNotBlank()) {
            val tags = REGION_TAG_REGEX.findAll(finalTitle)
                .map { it.groupValues[1].uppercase() }
                .distinct()
                .toList()
            if (tags.isNotEmpty()) return tags
        }
        return emptyList()
    }

    fun parseHumanSizeToBytes(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val s = raw.trim().lowercase(Locale.ROOT)
        val m = Regex("^([0-9]+(?:[.,][0-9]+)?)\\s*([a-zа-яё]+)?").find(s) ?: return 0L
        val num = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return 0L
        val unit = m.groupValues.getOrElse(2) { "" }
        val mult = when (unit) {
            "гб", "gb", "gib" -> 1024.0 * 1024.0 * 1024.0
            "мб", "mb", "mib" -> 1024.0 * 1024.0
            "кб", "kb", "kib" -> 1024.0
            "б", "b", "" -> 1.0
            else -> 1.0
        }
        return (num * mult).toLong().coerceAtLeast(0L)
    }

    protected fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
        return optCleanStringStatic(this, key, fallback)
    }

    protected fun resolveUrl(raw: String): String {
        val trimmed = raw.trim().let { u ->
            val qIdx = u.indexOf('?')
            val pathPart = if (qIdx >= 0) u.substring(0, qIdx) else u
            val queryPart = if (qIdx >= 0) u.substring(qIdx) else ""
            pathPart.replace(" ", "%20").replace("[", "%5B").replace("]", "%5D").replace("#", "%23") + queryPart.replace(" ", "%20")
        }
        return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "$SgwApiClient.BASE_URL${if (trimmed.startsWith("/")) trimmed else "/$trimmed"}"
        }
    }

    protected fun hasRussianTextLang(arr: JSONArray?): Boolean {
        if (arr == null || arr.length() == 0) return false
        for (i in 0 until arr.length()) {
            val lang = arr.optString(i, "").trim().uppercase(Locale.ROOT)
            if (lang == "RUS" || lang == "RU" || lang == "RUSSIAN") {
                return true
            }
        }
        return false
    }

    protected fun extractReleaseYear(o: JSONObject, finalTitle: String): Int? {
        val directYear = o.optInt("year", 0)
        if (directYear in 1985..2099) return directYear

        val releaseDate = o.optCleanString("releaseDate")
        if (releaseDate.isNotBlank()) {
            val m = Regex("""\b((?:19|20)\d{2})\b""").find(releaseDate)
            val parsed = m?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (parsed != null && parsed in 1985..2099) return parsed
        }

        if (finalTitle.isNotBlank()) {
            val m = Regex("""\(((?:19|20)\d{2})\)""").find(finalTitle)
                ?: Regex("""\[((?:19|20)\d{2})\]""").find(finalTitle)
            val parsed = m?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (parsed != null && parsed in 1985..2099) return parsed
        }
        return null
    }

    protected fun extractArrayFromObject(obj: JSONObject, vararg keys: String): JSONArray {
        for (k in keys) {
            val arr = obj.optJSONArray(k)
            if (arr != null) return arr
        }
        for (nestedKey in arrayOf("data", "result")) {
            val nested = obj.optJSONObject(nestedKey) ?: continue
            for (k in keys) {
                val arr = nested.optJSONArray(k)
                if (arr != null) return arr
            }
        }
        return JSONArray()
    }

    protected fun extractArray(raw: String, vararg keys: String): JSONArray {
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            return extractArrayFromObject(obj, *keys)
        }
        throw IOException(StormGrafxApplication.appString(R.string.err_unexpected_sgw_json))
    }

    protected fun parseFileNameFromHeaders(xFilename: String?, contentDisposition: String?): String? {
        if (!xFilename.isNullOrBlank()) {
            val decoded = runCatching { URLDecoder.decode(xFilename.trim(), "UTF-8") }.getOrDefault(xFilename.trim())
            if (decoded.isNotBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        if (contentDisposition.isNullOrBlank()) return null
        val utf8Match = Regex("""filename\*\s*=\s*(?:UTF-8''|utf-8'')([^;\r\n]+)""").find(contentDisposition)
        if (utf8Match != null) {
            val decoded = runCatching { URLDecoder.decode(utf8Match.groupValues[1].trim().trim('"'), "UTF-8") }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        val match = Regex("""filename\*?=(?:UTF-8'')?"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE).find(contentDisposition)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    protected fun inferFilenameFromUrl(url: String, entry: SgwGameEntry): String {
        val tail = url.substringBefore('?').substringAfterLast('/').trim()
        val necArchiveExts = setOf("pce", "sgx", "cue", "chd", "ccd", "iso", "p6", "cas", "d88", "t88", "cmt", "fdi", "hdi", "nhd", "d98", "xdf", "nfd", "rom", "bin", "zip", "7z")
        if (tail.substringAfterLast('.', "").lowercase() in necArchiveExts) {
            return tail
        }
        entry.fileName?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
            val clean = raw.substringAfterLast('/').substringAfterLast('\\').trim()
            if (clean.isNotBlank()) return clean
        }
        val safeBase = entry.title.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "game_${entry.id}" }
        val ext = when (entry.platform) {
            SgwPlatform.TG16, SgwPlatform.PC_ENGINE, SgwPlatform.TURBOEXPRESS -> "pce"
            SgwPlatform.SGFX -> "sgx"
            SgwPlatform.TGCD, SgwPlatform.PC_ENGINE_CD, SgwPlatform.PCFX -> "chd"
            SgwPlatform.PC6001, SgwPlatform.PC6601 -> "p6"
            SgwPlatform.PC8001, SgwPlatform.PC8801 -> "d88"
            SgwPlatform.PC9801, SgwPlatform.PC9821 -> "hdi"
        }
        return "$safeBase.$ext"
    }
}
