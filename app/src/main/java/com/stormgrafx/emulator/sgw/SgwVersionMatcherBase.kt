package com.stormgrafx.emulator.sgw

import com.stormgrafx.emulator.model.RomEntry
import java.util.Locale

abstract class SgwVersionMatcherBase {

    protected val PAREN_OR_BRACKET = Regex("""\([^)]*\)|\[[^\]]*]""")

    protected val PAREN_OR_BRACKET_CAPTURE = Regex("""\(([^)]+)\)|\[([^\]]+)\]""")

    protected val EM_EN_DASH_REGEX = Regex("""[\u2012\u2013\u2014\u2015]""")

    protected val APOSTROPHE_REGEX = Regex("""['\u2018\u2019`]""")

    protected val LEADING_V_PREFIX_REGEX = Regex("""^[vV]+(?:\s+|\.(?=\d)|(?=\d))""")

    protected val DATE_DD_MM_YYYY_REGEX = Regex("""\b\d{1,2}\.\d{1,2}\.\d{4}\b""")

    protected val DATE_YYYY_MM_DD_REGEX = Regex("""\b\d{4}\.\d{2}\.\d{2}\b""")

    protected val YEAR_4_DIGITS_REGEX = Regex("""^(?:19|20)\d{2}$""")

    protected val EXPLICIT_VERSION_REGEX = Regex("""(?i)(?:^|[\s._\-\[\(])(?:v|ver\.?|rev\.?|build)[\s._-]*\d+(?:\.\d+)*""")

    protected val EXTRACT_TRANS_VERSION_REGEX = Regex(
        """(?i)(?:^|[\s._\-\(\[])(?:rus|ru|russian|перевод|русификатор|storm[\s._-]*team)[^)\]]{0,24}?(?:v|ver\.?|rev\.?)?[\s._-]*(\d+\.\d+(?:\.\d+)?)(?=$|[\s._\-\]\)\+,a-zA-Z])"""
    )

    protected val EXTRACT_BRACKETED_VERSION_REGEX = Regex(
        """(?i)[\(\[]\s*(?:v|ver\.?)?\s*(\d+\.\d+(?:\.\d+)?)\s*[\)\]]"""
    )

    protected val EXTRACT_EXPLICIT_VERSION_REGEX = Regex(
        """(?i)(?:^|[\s._\-\(\[])(?:v|ver\.?|rev\.?|build)[\s._-]*(\d+(?:\.\d+)*)(?=$|[\s._\-\]\)\+,a-zA-Z])"""
    )

    protected val EXTRACT_DOTTED_VERSION_REGEX = Regex(
        """(?:^|[\s._\-\(\[])(\d+\.\d+(?:\.\d+)*)(?=$|[\s._\-\]\)\+,])"""
    )

    protected val TRANSLATION_TAG_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(\{+,/])(?:rus|ru|russian|rusub|перевод|русификатор|storm[\s._-]*team)(?:$|[\s._\-\]\)\}+,/])"""
    )

    protected val MOD_RUS_TAG_REGEX = Regex(
        """(?i)[\[\(]\s*MOD\s*-\s*(?:M\.\s*)?RUS\b"""
    )

    protected val STORM_TEAM_TAG_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(\{+,/])storm[\s._-]*team(?:$|[\s._\-\]\)\}+,/])"""
    )

    protected val PRODUCT_CODE_REGION_REGEX = Regex(
        """(?:^|[^A-Za-z0-9])(?:PCE|SGFX|PCFX|NECD|NEC|TG16|TCD|FXCD)-[A-Za-z0-9]{3,5}-(USA|EUR|JPN|AUS|WLD)\b""",
        RegexOption.IGNORE_CASE,
    )

    protected val SUFFIX_REGION_IN_CODE_REGEX = Regex(
        """-(USA|EUR|JPN|AUS|WLD)\b""",
        RegexOption.IGNORE_CASE,
    )

    protected val REGION_SPLIT_REGEX = Regex("""[,/|+;]+""")

    protected val CYRILLIC_REGEX = Regex("""[\u0400-\u04FF]""")

    protected val FOUR_CHAR_GAME_CODE_REGEX = Regex("""(?:^|-)\s*([A-Z0-9]{4})\s*(?:-|$)""")

    protected val KNOWN_THIRD_PARTY_TEAMS: List<Pair<Regex, String>> = listOf(
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])shedevr(?:$|[\s._\-\]\)\}+,/])""") to "Shedevr",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])chief[\s._-]*net(?:$|[\s._\-\]\)\}+,/])""") to "Chief-NET",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])magic[\s._-]*team(?:$|[\s._\-\]\)\}+,/])""") to "Magic Team",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])kudos(?:$|[\s._\-\]\)\}+,/])""") to "Kudos",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])vector(?:$|[\s._\-\]\)\}+,/])""") to "Vector",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])paradox(?:$|[\s._\-\]\)\}+,/])""") to "Paradox",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])rgr(?:$|[\s._\-\]\)\}+,/])""") to "RGR",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])lupus(?:$|[\s._\-\]\)\}+,/])""") to "Lupus",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])griever(?:$|[\s._\-\]\)\}+,/])""") to "Griever",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])golden[\s._-]*leon(?:$|[\s._\-\]\)\}+,/])""") to "Golden Leon",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])new[\s._-]*game(?:$|[\s._\-\]\)\}+,/])""") to "NewGame",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])russian[\s._-]*studio(?:$|[\s._\-\]\)\}+,/])""") to "Russian Studio",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])pilgrim(?:$|[\s._\-\]\)\}+,/])""") to "Pilgrim",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])siberian(?:$|[\s._\-\]\)\}+,/])""") to "Siberian",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])guyver(?:$|[\s._\-\]\)\}+,/])""") to "Guyver",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])gbatemp(?:$|[\s._\-\]\)\}+,/])""") to "GBAtemp",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])exclusive(?:$|[\s._\-\]\)\}+,/])""") to "Exclusive",
    )

    fun stripVersionPrefix(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val noDash = EM_EN_DASH_REGEX.replace(raw, "-")
        return noDash.trim().replaceFirst(LEADING_V_PREFIX_REGEX, "").trim()
    }

    fun normalizeTitle(rawTitle: String): String {
        val withoutExt = rawTitle.replace(
            Regex("""(?i)\.(pce|sgx|cue|chd|ccd|iso|cso|bin|img|d88|d77|88d|t88|fdi|hdi|nhd|fdd|cas|cmt|rom|zip|7z|rar)$"""),
            "",
        )
        val strippedMeta = PAREN_OR_BRACKET.replace(withoutExt, " ")
        val withoutVer = EXPLICIT_VERSION_REGEX.replace(strippedMeta, " ")
        val withoutApostrophes = APOSTROPHE_REGEX.replace(withoutVer, "")
        val normalizedAmp = withoutApostrophes.replace("&", " and ")
        return normalizedAmp
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
    }

    private val BASE_ROM_TUPLE_REGEX = Regex("""\(\s*\d+(?:\.\d+)*\s*-\s*[A-Za-z0-9]{1,8}(?:[-_][A-Za-z0-9]{1,8})*\s*-\s*[0-9A-Fa-f]{6,12}\s*\)""")

    fun readChdV5Sha1(file: java.io.File): String? {
        if (!file.isFile || !file.canRead() || file.length() < 124L) return null
        return runCatching {
            java.io.RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(124)
                raf.readFully(header)
                val magic = String(header, 0, 8, Charsets.US_ASCII)
                if (magic != "MComprHD") return@use null
                val headerLen = ((header[8].toInt() and 0xFF) shl 24) or
                    ((header[9].toInt() and 0xFF) shl 16) or
                    ((header[10].toInt() and 0xFF) shl 8) or
                    (header[11].toInt() and 0xFF)
                val version = ((header[12].toInt() and 0xFF) shl 24) or
                    ((header[13].toInt() and 0xFF) shl 16) or
                    ((header[14].toInt() and 0xFF) shl 8) or
                    (header[15].toInt() and 0xFF)
                if (version != 5 || headerLen < 124) return@use null
                val sb = StringBuilder(40)
                for (i in 84 until 104) {
                    val b = header[i].toInt() and 0xFF
                    sb.append(Character.forDigit(b ushr 4, 16))
                    sb.append(Character.forDigit(b and 0x0F, 16))
                }
                sb.toString().lowercase(Locale.ROOT)
            }
        }.getOrNull()
    }

    fun extractVersion(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val sanitized = EM_EN_DASH_REGEX.replace(raw, "-")
            .let { DATE_DD_MM_YYYY_REGEX.replace(it, " ") }
            .let { DATE_YYYY_MM_DD_REGEX.replace(it, " ") }

        // 1) Explicit translation version tag
        for (match in EXTRACT_TRANS_VERSION_REGEX.findAll(sanitized)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(candidate)) {
                return candidate
            }
        }
        // 2) Standalone parenthesized/bracketed version (last match wins, e.g. "(1.0 - AGB-...) (1.4)")
        EXTRACT_BRACKETED_VERSION_REGEX.findAll(sanitized)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim()?.takeIf { v -> v.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(v) } }
            .lastOrNull()
            ?.let { return it }

        // 3) Explicit v/ver/rev tags
        for (match in EXTRACT_EXPLICIT_VERSION_REGEX.findAll(sanitized)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(candidate)) {
                return candidate
            }
        }
        // 4) Fallback dotted version (strip base-ROM tuples like "(1.0 - T-32094 - 1DF4ADA9)")
        val sanitizedNoBaseTuple = BASE_ROM_TUPLE_REGEX.replace(sanitized, " ")
        for (match in EXTRACT_DOTTED_VERSION_REGEX.findAll(sanitizedNoBaseTuple)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank()) {
                return candidate
            }
        }
        return null
    }

    fun hasTranslationMarker(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return MOD_RUS_TAG_REGEX.containsMatchIn(raw) ||
            TRANSLATION_TAG_REGEX.containsMatchIn(raw) ||
            CYRILLIC_REGEX.containsMatchIn(raw)
    }

    fun isTranslatedCatalogEntry(entry: SgwGameEntry): Boolean {
        return entry.hasTranslation ||
            entry.sourceKind == SgwSourceKind.TRANSLATION ||
            !entry.translationVersion.isNullOrBlank() ||
            !entry.translatorTeam.isNullOrBlank()
    }

    fun baseGameVersion(entry: SgwGameEntry): String {
        return stripVersionPrefix(entry.gameVersion)
            .ifBlank { stripVersionPrefix(entry.version) }
    }

    fun effectiveVersion(entry: SgwGameEntry): String {
        return if (isTranslatedCatalogEntry(entry)) {
            stripVersionPrefix(entry.translationVersion)
                .ifBlank { stripVersionPrefix(entry.version) }
        } else {
            baseGameVersion(entry)
        }
    }

    fun extractRegionsFromRom(gameCode: String?, fileName: String?, displayName: String?): List<String> {
        val out = LinkedHashSet<String>()
        for (source in listOfNotNull(fileName, displayName)) {
            if (source.isBlank()) continue
            for (match in PAREN_OR_BRACKET_CAPTURE.findAll(source)) {
                val inner = match.groupValues[1].ifBlank { match.groupValues[2] }
                for (token in inner.split(REGION_SPLIT_REGEX)) {
                    val trimmedToken = token.trim()
                    if (trimmedToken.isBlank()) continue
                    mapExplicitRegionToken(trimmedToken)?.let(out::add)
                    for (codeMatch in PRODUCT_CODE_REGION_REGEX.findAll(trimmedToken)) {
                        mapExplicitRegionToken(codeMatch.groupValues[1])?.let(out::add)
                    }
                    for (suffixMatch in SUFFIX_REGION_IN_CODE_REGEX.findAll(trimmedToken)) {
                        mapExplicitRegionToken(suffixMatch.groupValues[1])?.let(out::add)
                    }
                }
            }
        }
        if (out.isEmpty()) {
            val cleanCode = gameCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
            val code4 = FOUR_CHAR_GAME_CODE_REGEX.find(cleanCode)?.groupValues?.getOrNull(1)
                ?: cleanCode.takeIf { it.length == 4 }
            if (code4 != null && code4.length == 4) {
                val codeRegion = when (code4[3]) {
                    'E' -> "US"
                    'P', 'D', 'F', 'I', 'S', 'U', 'X', 'Y', 'H', 'V' -> "EU"
                    'J' -> "JP"
                    'W' -> "WW"
                    else -> null
                }
                if (codeRegion != null) {
                    out.add(codeRegion)
                }
            }
        }
        return out.toList()
    }

    fun compareVersions(a: String?, b: String?): Int {
        val aParts = parseVersionParts(a)
        val bParts = parseVersionParts(b)
        if (aParts.isEmpty() && bParts.isEmpty()) return 0
        if (aParts.isEmpty()) return -1
        if (bParts.isEmpty()) return 1

        val len = maxOf(aParts.size, bParts.size)
        for (i in 0 until len) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isRemoteNewer(localVer: String?, remoteVer: String?): Boolean {
        if (parseVersionParts(remoteVer).isEmpty()) return false
        if (localVer.isNullOrBlank()) {
            return compareVersions("1.0", remoteVer) < 0
        }
        return compareVersions(localVer, remoteVer) < 0
    }

    protected fun parseVersionParts(ver: String?): List<Int> {
        if (ver.isNullOrBlank()) return emptyList()
        val clean = stripVersionPrefix(ver)
        return Regex("""\d+""").findAll(clean).mapNotNull { it.value.toIntOrNull() }.toList()
    }

    protected data class RemoteTargetKey(
        val platform: SgwPlatform,
        val targetIdKey: String,
        val isTranslated: Boolean,
        val translationReleaseId: Int,
    )

    protected data class UpdateObservation(
        val rom: RomEntry,
        val localMeta: SgwInstalledMeta?,
        val localVer: String?,
        val remoteEntry: SgwGameEntry,
        val isAlreadyUpToDate: Boolean,
        val candidate: SgwUpdateCandidate?,
    )

    protected fun remoteTargetKey(entry: SgwGameEntry): RemoteTargetKey {
        val translated = isTranslatedCatalogEntry(entry)
        val targetIdKey = if (entry.id > 0) {
            "id:${entry.id}"
        } else {
            "title:${entry.normalizedTitle.ifBlank { normalizeTitle(entry.title) }}"
        }
        return RemoteTargetKey(
            platform = entry.platform,
            targetIdKey = targetIdKey,
            isTranslated = translated,
            translationReleaseId = if (translated) (entry.translationReleaseId ?: 0) else 0,
        )
    }

    protected fun regionMatchScore(localRegions: List<String>, entryRegions: List<String>): Int {
        if (localRegions.isNotEmpty() && entryRegions.isNotEmpty()) {
            if (localRegions.any { it in entryRegions }) return 2
            return 0
        }
        return if (entryRegions.isEmpty()) 1 else 0
    }

    protected fun isAlreadyUpToDate(
        rom: RomEntry,
        localMeta: SgwInstalledMeta?,
        localVer: String?,
        localTranslated: Boolean,
        match: SgwGameEntry,
    ): Boolean {
        val matchTranslated = isTranslatedCatalogEntry(match)
        val targetVer = effectiveVersion(match)
        if (localMeta != null && localMeta.gameId == match.id && localMeta.isTranslated == matchTranslated &&
            (!matchTranslated || localMeta.releaseId <= 0 || match.translationReleaseId == null || match.translationReleaseId <= 0 || localMeta.releaseId == match.translationReleaseId)
        ) {
            val metaEffectiveVer = if (matchTranslated) {
                metaEffectiveVersion(localMeta)
            } else {
                stripVersionPrefix(localMeta.version)
            }
            if (!isRemoteNewer(metaEffectiveVer, targetVer)) {
                return true
            }
        }
        if (localVer.isNullOrBlank() && (targetVer.isBlank() || compareVersions("1.0", targetVer) == 0)) {
            return true
        }
        if (rom.romSize > 0L && match.fileSizeBytes > 0L && rom.romSize == match.fileSizeBytes &&
            compareVersions(localVer ?: "1.0", targetVer.ifBlank { "1.0" }) == 0 &&
            localTranslated == matchTranslated
        ) {
            return true
        }
        if (localTranslated == matchTranslated && matchesExactFileHash(rom, match)) {
            return true
        }
        return false
    }

    protected fun matchesExactFileHash(rom: RomEntry, remote: SgwGameEntry): Boolean {
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        val remoteMd5 = remote.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (localMd5.isNotBlank() && remoteMd5.isNotBlank() && localMd5 == remoteMd5) {
            return true
        }
        val remoteCrc = remote.crc?.trim()?.lowercase(Locale.ROOT)?.padStart(8, '0').orEmpty()
        val localCrc = romCrcHex(rom)
        if (localCrc.isNotBlank() && remoteCrc.isNotBlank() && remoteCrc != "00000000" && localCrc == remoteCrc) {
            return true
        }
        return false
    }

    protected fun regionsCompatibleForExactMatch(localRegions: List<String>, entryRegions: List<String>): Boolean {
        if (entryRegions == listOf("WW") && localRegions.any { it != "WW" }) {
            return false
        }
        if (localRegions.isNotEmpty() && entryRegions.isNotEmpty()) {
            return localRegions.any { it in entryRegions }
        }
        return true
    }

    protected fun isRomTranslated(rom: RomEntry, meta: SgwInstalledMeta?): Boolean {
        return (meta?.isTranslated == true) ||
            (meta?.isRussian == true) ||
            (meta?.isStormTeam == true) ||
            rom.region.equals("Russia", ignoreCase = true) ||
            hasTranslationMarker(rom.fileName) ||
            hasTranslationMarker(rom.displayTitle) ||
            hasTranslationMarker(rom.internalTitle) ||
            rom.softPatchUri.isNotBlank()
    }

    protected fun mentionsStormTeam(vararg sources: String?): Boolean {
        return sources.any { !it.isNullOrBlank() && STORM_TEAM_TAG_REGEX.containsMatchIn(it) }
    }

    protected fun extractKnownThirdPartyTeam(vararg sources: String?): String? {
        for (source in sources) {
            if (source.isNullOrBlank()) continue
            for ((regex, canonical) in KNOWN_THIRD_PARTY_TEAMS) {
                if (regex.containsMatchIn(source)) {
                    return canonical
                }
            }
        }
        return null
    }

    protected fun metaEffectiveVersion(meta: SgwInstalledMeta): String {
        return stripVersionPrefix(meta.translationVersion)
            .ifBlank { stripVersionPrefix(meta.version) }
    }

    protected fun localVersionForRom(rom: RomEntry, meta: SgwInstalledMeta?): String? {
        val fromMeta = meta?.let(::metaEffectiveVersion)?.takeIf { it.isNotBlank() }
        if (fromMeta != null) return fromMeta
        return extractVersion(rom.fileName) ?: extractVersion(rom.internalTitle)
    }

    protected fun resolveLocalRegions(rom: RomEntry, meta: SgwInstalledMeta?): List<String> {
        val extracted = extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
        if (extracted.isNotEmpty()) return normalizeRegions(extracted)
        return normalizeRegions(meta?.regions.orEmpty())
    }

    protected fun buildMetaByFileName(installedMetaByUri: Map<String, SgwInstalledMeta>): Map<String, SgwInstalledMeta> {
        val map = HashMap<String, SgwInstalledMeta>()
        for (meta in installedMetaByUri.values) {
            val name = meta.fileName.trim().lowercase(Locale.ROOT)
            if (name.isNotBlank()) {
                map[name] = meta
            }
        }
        return map
    }

    protected fun indexByCode(entries: List<SgwGameEntry>): Map<Pair<SgwPlatform, String>, List<SgwGameEntry>> {
        val map = HashMap<Pair<SgwPlatform, String>, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            val codeName = entry.codeName?.uppercase(Locale.ROOT).orEmpty()
            if (codeName.isBlank()) continue
            val m = FOUR_CHAR_GAME_CODE_REGEX.find(codeName)
            val code4 = m?.groupValues?.getOrNull(1) ?: codeName.takeIf { it.length == 4 }
            if (!code4.isNullOrBlank()) {
                map.getOrPut(entry.platform to code4) { ArrayList() }.add(entry)
            }
        }
        return map
    }

    protected fun indexByHash(entries: List<SgwGameEntry>): Map<Pair<SgwPlatform, String>, List<SgwGameEntry>> {
        val map = HashMap<Pair<SgwPlatform, String>, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            val serial = entry.serialId?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (serial.isNotBlank()) {
                val normSerial = if (serial.length <= 8) serial.padStart(8, '0') else serial
                map.getOrPut(entry.platform to normSerial) { ArrayList() }.add(entry)
            }
            val crc = entry.crc?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (crc.isNotBlank() && crc != "00000000") {
                map.getOrPut(entry.platform to crc.padStart(8, '0')) { ArrayList() }.add(entry)
            }
            val md5 = entry.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (md5.isNotBlank()) {
                map.getOrPut(entry.platform to md5) { ArrayList() }.add(entry)
            }
        }
        return map
    }

    protected fun romCrcHex(rom: RomEntry): String {
        if (rom.crc32 == 0L) return ""
        return rom.crc32.toString(16).lowercase(Locale.ROOT).padStart(8, '0')
    }

    internal fun normalizeRegions(regions: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (item in regions) {
            for (part in item.split(REGION_SPLIT_REGEX)) {
                mapExplicitRegionToken(part)?.let(out::add)
            }
        }
        return out.toList()
    }

    protected fun mapExplicitRegionToken(raw: String): String? {
        return when (raw.trim().uppercase(Locale.ROOT)) {
            "US", "USA", "U" -> "US"
            "EU", "EUR", "EUROPE", "E" -> "EU"
            "JP", "JPN", "JAPAN", "J" -> "JP"
            "WW", "WORLD", "W", "WLD" -> "WW"
            "AU", "AUS", "AUSTRALIA" -> "AU"
            "RU", "RUS", "RUSSIA" -> "RU"
            else -> null
        }
    }
}
