package com.stormgrafx.emulator.sgw

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicReference

abstract class SgwApiClientCoreBase {

    protected val USER_AGENT = "STORM-GRAFX/1.7.1 (Android)"

    protected val REGION_TAG_REGEX = Regex("""\[(US|USA|EU|EUR|JP|JPN|WW|WLD|AU|AUS|RU|RUS|KR|KOR|CN|CHN|DE|GER|FR|FRA|IT|ITA|ES|SPA|TW|TWN)\]""", RegexOption.IGNORE_CASE)

    protected val COVER_BRACKET_GROUP_REGEX = Regex("""\[([^\]]+)\]""")

    protected val EM_EN_DASH_REGEX = Regex("""[\u2012\u2013\u2014\u2015]""")

    protected val MOD_DIRECT_VERSION_REGEX = Regex("""(?i)^\s*(?:[vV]+\.?|ver\.?|rev\.?)?\s*(\d+(?:\.\d+)*(?:[a-zA-Z]{1,2})?)\s*$""")

    protected val PAREN_SERIAL_HEX_REGEX = Regex(
        """\([^()]*-\s*([0-9A-Fa-f]{6,16})\s*\)""",
        RegexOption.IGNORE_CASE,
    )

    protected val LEADING_TRANSLATION_PREFIX_REGEX = Regex("""(?i)^\s*(?:Перевод|Озвучка)\s*:\s*""")

    protected val DATE_DD_MM_YYYY_REGEX = Regex("""\b\d{2}\.\d{2}\.\d{4}\b""")

    protected val HTML_LINE_BREAK_REGEX = Regex("""(?i)<\s*(?:br\s*/?|/p|/div|/li)\s*>""")

    protected val HTML_LIST_ITEM_REGEX = Regex("""(?i)<\s*li(?:\s[^>]*)?>""")

    protected val HTML_TAG_REGEX = Regex("""<[^>]+>""")

    protected val NUMERIC_ENTITY_DEC_REGEX = Regex("""&#(\d+);""")

    protected val NUMERIC_ENTITY_HEX_REGEX = Regex("""&#[xX]([0-9A-Fa-f]+);""")

    internal data class ParsedModTranslation(
        val translator: String?,
        val version: String?,
        val rawInfo: String?,
    )

    internal data class ModEntryRaw(
        val name: String = "",
        val description: String = "",
        val type: String = "",
        val lang: String = "",
    )

    internal fun stripVersionPrefix(raw: String): String {
        return SgwVersionMatcher.stripVersionPrefix(raw)
    }

    internal fun parseModsTranslationInfo(modsArray: JSONArray?): ParsedModTranslation {
        if (modsArray == null || modsArray.length() == 0) {
            return ParsedModTranslation(null, null, null)
        }
        val entries = ArrayList<ModEntryRaw>(modsArray.length())
        for (i in 0 until modsArray.length()) {
            val modObj = modsArray.optJSONObject(i) ?: continue
            entries.add(
                ModEntryRaw(
                    name = optCleanStringStatic(modObj, "name"),
                    description = optCleanStringStatic(modObj, "description"),
                    type = optCleanStringStatic(modObj, "type"),
                    lang = optCleanStringStatic(modObj, "lang"),
                )
            )
        }
        return parseModsTranslationInfo(entries)
    }

    internal fun parseModsTranslationInfo(entries: List<ModEntryRaw>): ParsedModTranslation {
        if (entries.isEmpty()) {
            return ParsedModTranslation(null, null, null)
        }

        var legacyStubInfo: String? = null

        for (entry in entries) {
            val name = entry.name.trim()
            val desc = EM_EN_DASH_REGEX.replace(entry.description, "-").trim()
            val type = entry.type.trim()
            val lang = entry.lang.trim()

            val nameRelevant = name.contains("RUS", ignoreCase = true) ||
                name.contains("MOD", ignoreCase = true) ||
                name.contains("Перевод", ignoreCase = true) ||
                name.contains("Озвучка", ignoreCase = true)
            val isLegacyRusStub = lang.equals("RUS", ignoreCase = true) ||
                lang.equals("RU", ignoreCase = true)

            if (!nameRelevant && desc.isBlank() && !isLegacyRusStub) {
                continue
            }

            if (desc.isBlank()) {
                if (isLegacyRusStub || nameRelevant) {
                    val stubLabel = name.ifBlank {
                        listOf(type, lang).filter { it.isNotBlank() }.joinToString(" ")
                    }
                    if (legacyStubInfo == null && stubLabel.isNotBlank()) {
                        legacyStubInfo = stubLabel
                    }
                }
                continue
            }

            val cleaned = LEADING_TRANSLATION_PREFIX_REGEX.replace(desc, "").trim()
            if (cleaned.isBlank()) continue

            val sep = when {
                cleaned.contains(" - ") -> " - "
                cleaned.contains("-") -> "-"
                else -> null
            }

            if (sep != null) {
                val sepIdx = cleaned.indexOf(sep)
                val translator = cleaned.substring(0, sepIdx).trim().takeIf { it.isNotBlank() }
                val afterSep = cleaned.substring(sepIdx + sep.length).trim()
                val openParenIdx = afterSep.indexOf('(')
                val middleText = (if (openParenIdx >= 0) afterSep.substring(0, openParenIdx) else afterSep).trim()
                val parenText = if (openParenIdx >= 0) {
                    afterSep.substring(openParenIdx + 1).substringBefore(')').trim()
                } else {
                    ""
                }

                val version = when {
                    DATE_DD_MM_YYYY_REGEX.containsMatchIn(middleText) -> {
                        extractModVersionToken(parenText)
                    }
                    middleText.isNotBlank() -> {
                        extractModVersionToken(middleText) ?: extractModVersionToken(parenText)
                    }
                    else -> {
                        extractModVersionToken(parenText)
                    }
                }
                return ParsedModTranslation(
                    translator = translator,
                    version = version,
                    rawInfo = desc,
                )
            }

            val openParenIdx = cleaned.indexOf('(')
            if (openParenIdx >= 0) {
                val translator = cleaned.substring(0, openParenIdx).trim().takeIf { it.isNotBlank() }
                val parenText = cleaned.substring(openParenIdx + 1).substringBefore(')').trim()
                val version = extractModVersionToken(parenText)
                return ParsedModTranslation(
                    translator = translator,
                    version = version,
                    rawInfo = desc,
                )
            }

            return ParsedModTranslation(
                translator = cleaned,
                version = null,
                rawInfo = desc,
            )
        }

        if (legacyStubInfo != null) {
            return ParsedModTranslation(
                translator = null,
                version = null,
                rawInfo = legacyStubInfo,
            )
        }

        return ParsedModTranslation(null, null, null)
    }

    protected fun extractModVersionToken(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || DATE_DD_MM_YYYY_REGEX.containsMatchIn(trimmed)) return null
        val direct = MOD_DIRECT_VERSION_REGEX.matchEntire(trimmed)
        if (direct != null) {
            return stripVersionPrefix(direct.groupValues[1]).takeIf { it.isNotBlank() }
        }
        return SgwVersionMatcher.extractVersion(trimmed)?.let(::stripVersionPrefix)?.takeIf { it.isNotBlank() }
    }

    protected fun optCleanStringStatic(obj: JSONObject, key: String, fallback: String = ""): String {
        if (!obj.has(key) || obj.isNull(key)) return fallback
        val value = EM_EN_DASH_REGEX.replace(obj.optString(key, ""), "-").trim()
        return if (value.isEmpty() || value.equals("null", ignoreCase = true)) fallback else value
    }

    protected val resolvedIdToPlatformRef = AtomicReference<Map<Int, SgwPlatform>>(
        SgwPlatform.entries.associateBy { it.platformId },
    )
}
