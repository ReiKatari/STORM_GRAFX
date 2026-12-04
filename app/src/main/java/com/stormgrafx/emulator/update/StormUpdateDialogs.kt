package com.stormgrafx.emulator.update

import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormgrafx.emulator.BuildConfig
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.ui.theme.SpaceGrotesk
import com.stormgrafx.emulator.ui.theme.WatermelonColors
import com.stormgrafx.emulator.ui.theme.WatermelonMono
import com.stormgrafx.emulator.ui.theme.watermelon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private const val GITHUB_REPO_URL = "https://github.com/ReiKatari/STORM_GRAFX"
private const val SGW_PROGRAMS_URL = "https://stormgamesworld.ru/programs?repo=STORM_GRAFX"

private sealed interface ReleaseNoteBlock {
    data class Heading(val text: String, val level: Int) : ReleaseNoteBlock
    data class Bullet(val text: String) : ReleaseNoteBlock
    data class TableRow(val cells: List<String>) : ReleaseNoteBlock
    data class Paragraph(val text: String) : ReleaseNoteBlock
    data object Divider : ReleaseNoteBlock
}

enum class StormUpdateInfoMode {
    UP_TO_DATE,
    ERROR,
}

private val HTML_TAG_REGEX = Regex("</?(?:details|summary|b|i|br\\s*/?)>", RegexOption.IGNORE_CASE)

private fun normalizeReleaseLocaleCode(raw: String): String {
    val clean = raw.trim().lowercase(Locale.ROOT).replace('_', '-')
    return when {
        clean == "in" || clean.startsWith("in-") -> "id" + clean.removePrefix("in")
        clean == "iw" || clean.startsWith("iw-") -> "he" + clean.removePrefix("iw")
        else -> clean
    }
}

private fun matchReleaseLanguageHeading(rawHeading: String): String? {
    val trimmed = rawHeading.trim()
        .removePrefix("###").removePrefix("##").removePrefix("#")
        .trim()
        .trim('[', ']', '(', ')')
        .lowercase(Locale.ROOT)
        .replace('_', '-')
    return when {
        trimmed == "ru" || trimmed.contains("русский") || trimmed.contains("russian") -> "ru"
        trimmed == "en" || trimmed.contains("english") || trimmed.contains("английск") -> "en"
        trimmed == "de" || trimmed.contains("deutsch") || trimmed.contains("german") -> "de"
        trimmed == "es" || trimmed.contains("español") || trimmed.contains("espanol") || trimmed.contains("spanish") -> "es"
        trimmed == "fr" || trimmed.contains("français") || trimmed.contains("francais") || trimmed.contains("french") -> "fr"
        trimmed == "id" || trimmed.contains("bahasa indonesia") || trimmed.contains("indonesian") -> "id"
        trimmed == "it" || trimmed.contains("italiano") || trimmed.contains("italian") -> "it"
        trimmed == "ja" || trimmed.contains("日本語") || trimmed.contains("japanese") -> "ja"
        trimmed == "ko" || trimmed.contains("한국어") || trimmed.contains("korean") -> "ko"
        trimmed == "hi" || trimmed.contains("हिन्दी") || trimmed.contains("हिंदी") || trimmed.contains("hindi") -> "hi"
        trimmed == "pt-br" || trimmed == "pt" || trimmed.contains("português") || trimmed.contains("portugues") || trimmed.contains("portuguese") ->
            if (trimmed.contains("br")) "pt-br" else "pt"
        trimmed == "zh-hans" || trimmed == "zh-cn" || trimmed == "zh" || trimmed.contains("简体中文") || trimmed.contains("中文") || trimmed.contains("chinese") ->
            if (trimmed.contains("hans") || trimmed.contains("cn") || trimmed.contains("简体")) "zh-hans" else "zh"
        else -> null
    }
}

internal fun selectLocalizedReleaseNotes(raw: String, locale: Locale = Locale.getDefault()): String {
    val normalized = raw.replace("\r\n", "\n")
    val lines = normalized.lines()
    val commentTagRegex = Regex("""<!--\s*lang\s*:\s*([a-zA-Z_-]+)\s*-->""", RegexOption.IGNORE_CASE)
    val commentEndRegex = Regex("""<!--\s*/lang\s*-->""", RegexOption.IGNORE_CASE)
    val htmlCommentLineRegex = Regex("""^\s*<!--.*-->\s*$""")

    // Pass 1: explicit <!-- lang:XX --> ... <!-- /lang --> blocks
    val markerSections = linkedMapOf<String, MutableList<String>>()
    var activeMarker: String? = null
    for (line in lines) {
        val startMatch = commentTagRegex.find(line)
        if (startMatch != null) {
            activeMarker = normalizeReleaseLocaleCode(startMatch.groupValues[1])
            markerSections.getOrPut(activeMarker) { mutableListOf() }
            val stripped = line.replace(commentTagRegex, "").replace(commentEndRegex, "").trimEnd()
            if (stripped.isNotBlank()) markerSections[activeMarker]?.add(stripped)
            if (commentEndRegex.containsMatchIn(line)) activeMarker = null
            continue
        }
        if (commentEndRegex.containsMatchIn(line)) {
            activeMarker = null
            continue
        }
        val current = activeMarker
        if (current != null && !htmlCommentLineRegex.matches(line)) {
            markerSections[current]?.add(line)
        }
    }

    // Pass 2: Markdown heading sections (## Русский / ## English / ...)
    val headingSections = linkedMapOf<String, MutableList<String>>()
    if (markerSections.size < 2) {
        var activeHeadingLang: String? = null
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("## ") || trimmed.startsWith("### ")) {
                val detected = matchReleaseLanguageHeading(trimmed)
                if (detected != null) {
                    activeHeadingLang = detected
                    headingSections.getOrPut(detected) { mutableListOf() }
                    continue
                }
            }
            val current = activeHeadingLang
            if (current != null && !htmlCommentLineRegex.matches(line)) {
                headingSections[current]?.add(line)
            }
        }
    }

    val chosenMap = when {
        markerSections.size >= 2 -> markerSections
        headingSections.size >= 2 -> headingSections
        else -> null
    }
    if (chosenMap == null) {
        return lines.filterNot { htmlCommentLineRegex.matches(it) }.joinToString("\n").trim()
    }

    val lang = normalizeReleaseLocaleCode(locale.language)
    val country = locale.country.lowercase(Locale.ROOT)
    val script = locale.script.lowercase(Locale.ROOT)
    val candidates = buildList {
        if (lang.isNotEmpty() && script.isNotEmpty()) add("$lang-$script")
        if (lang.isNotEmpty() && country.isNotEmpty()) add("$lang-$country")
        if (lang == "zh") {
            add("zh-hans")
            add("zh-cn")
        }
        if (lang.isNotEmpty()) add(lang)
        if (lang == "pt") add("pt-br")
        add("en")
        add("ru")
    }

    val picked = candidates.firstNotNullOfOrNull { key ->
        chosenMap[key]?.takeIf { list -> list.any { it.isNotBlank() } }
            ?: chosenMap.entries.firstOrNull { (k, list) ->
                k.substringBefore('-') == key.substringBefore('-') && list.any { it.isNotBlank() }
            }?.value
    } ?: chosenMap.values.firstOrNull { list -> list.any { it.isNotBlank() } }

    return picked
        ?.filterNot { htmlCommentLineRegex.matches(it) }
        ?.joinToString("\n")
        ?.trim()
        ?: normalized.trim()
}

private fun parseReleaseNotes(raw: String): List<ReleaseNoteBlock> {
    val lines = raw.replace("\r\n", "\n").lines()
    val result = mutableListOf<ReleaseNoteBlock>()
    for (line in lines) {
        var trimmed = HTML_TAG_REGEX.replace(line, "").trim()
        if (trimmed.startsWith(">")) {
            trimmed = trimmed.removePrefix(">").trim()
        }
        when {
            trimmed.isEmpty() -> continue
            trimmed.startsWith("<!--") && trimmed.endsWith("-->") -> continue
            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                result += ReleaseNoteBlock.Divider
            }
            trimmed.startsWith("### ") -> {
                result += ReleaseNoteBlock.Heading(trimmed.removePrefix("### ").trim(), 3)
            }
            trimmed.startsWith("## ") -> {
                result += ReleaseNoteBlock.Heading(trimmed.removePrefix("## ").trim(), 2)
            }
            trimmed.startsWith("# ") -> {
                result += ReleaseNoteBlock.Heading(trimmed.removePrefix("# ").trim(), 1)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                result += ReleaseNoteBlock.Bullet(trimmed.drop(2).trim())
            }
            trimmed.startsWith("|") && trimmed.endsWith("|") -> {
                val cells = trimmed.trim('|').split('|').map { it.trim() }
                val isAlignRow = cells.isNotEmpty() && cells.all { cell ->
                    cell.isNotEmpty() && cell.all { ch -> ch == '-' || ch == ':' || ch == ' ' }
                }
                if (!isAlignRow && cells.any { it.isNotEmpty() }) {
                    result += ReleaseNoteBlock.TableRow(cells)
                }
            }
            else -> {
                result += ReleaseNoteBlock.Paragraph(trimmed)
            }
        }
    }
    return result
}

private fun buildInlineStyledText(
    text: String,
    baseColor: Color,
    boldColor: Color,
    codeColor: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    withStyle(SpanStyle(color = baseColor)) { append("**") }
                    i += 2
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            color = codeColor,
                            fontFamily = WatermelonMono,
                            fontWeight = FontWeight.Medium,
                        )
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    withStyle(SpanStyle(color = baseColor)) { append('`') }
                    i += 1
                }
            }
            else -> {
                val nextBold = text.indexOf("**", i)
                val nextCode = text.indexOf('`', i)
                val nextSpecial = listOf(nextBold, nextCode).filter { it >= 0 }.minOrNull() ?: text.length
                val end = if (nextSpecial == i) i + 1 else nextSpecial
                withStyle(SpanStyle(color = baseColor)) {
                    append(text.substring(i, end))
                }
                i = end
            }
        }
    }
}

private fun formatPublishedDate(rawIso: String): String {
    val clean = rawIso.trim()
    if (clean.isBlank()) return ""
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd",
    )
    for (pattern in patterns) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.ROOT).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(clean)
        }.getOrNull()
        if (parsed != null) {
            return runCatching {
                SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(parsed)
            }.getOrDefault("")
        }
    }
    return ""
}

private fun stripVersionPrefix(version: String): String =
    version.trim().removePrefix("v").removePrefix("V")

@Composable
fun StormUpdateDialog(
    release: UpdateReleaseInfo,
    stormRelease: UpdateReleaseInfo? = null,
    githubRelease: UpdateReleaseInfo? = null,
    preferredSource: String = "ask",
    downloadState: UpdateDownloadState,
    onStartDownload: (UpdateReleaseInfo) -> Unit,
    onInstallApk: (File) -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit,
    onPreferredSourceChanged: ((UpdateDownloadSource) -> Unit)? = null,
) {
    val colors = watermelon
    val context = LocalContext.current
    val stormAvailable = stormRelease != null || (githubRelease == null && release.sourceLabel != "GitHub")
    val githubAvailable = githubRelease != null || (stormRelease == null && release.sourceLabel == "GitHub")

    var selectedSource by remember(release.version, preferredSource, stormRelease, githubRelease) {
        val initial = UpdateDownloadSource.fromPreference(preferredSource)
        mutableStateOf(
            when (initial) {
                UpdateDownloadSource.GITHUB -> if (githubAvailable) UpdateDownloadSource.GITHUB else UpdateDownloadSource.STORM_GAMES_WORLD
                UpdateDownloadSource.STORM_GAMES_WORLD -> if (stormAvailable) UpdateDownloadSource.STORM_GAMES_WORLD else UpdateDownloadSource.GITHUB
                UpdateDownloadSource.ASK -> if (release.sourceLabel.equals("GitHub", ignoreCase = true) && githubAvailable) {
                    UpdateDownloadSource.GITHUB
                } else if (stormAvailable) {
                    UpdateDownloadSource.STORM_GAMES_WORLD
                } else {
                    UpdateDownloadSource.GITHUB
                }
            },
        )
    }

    val activeRelease = when (selectedSource) {
        UpdateDownloadSource.GITHUB -> githubRelease ?: release
        UpdateDownloadSource.STORM_GAMES_WORLD -> stormRelease ?: release
        UpdateDownloadSource.ASK -> stormRelease ?: githubRelease ?: release
    }

    val cleanCur = stripVersionPrefix(BuildConfig.VERSION_NAME)
    val cleanNew = stripVersionPrefix(activeRelease.version)
    val sizeMb = (activeRelease.apkAsset?.sizeBytes ?: 0L) / (1024.0 * 1024.0)
    val sizeLabel = if (sizeMb > 0.0) stringResource(R.string.update_dialog_size_mb_fmt, sizeMb) else ""
    val dateLabel = remember(activeRelease.publishedAt) { formatPublishedDate(activeRelease.publishedAt) }
    val activePageUrl = remember(selectedSource, activeRelease.releasePageUrl, activeRelease.sourceLabel) {
        val raw = activeRelease.releasePageUrl.trim()
        if (raw.isNotBlank()) {
            raw
        } else if (selectedSource == UpdateDownloadSource.GITHUB || activeRelease.sourceLabel.equals("GitHub", ignoreCase = true)) {
            GITHUB_REPO_URL
        } else {
            SGW_PROGRAMS_URL
        }
    }

    val activeLocale = remember(context) {
        AppCompatDelegate.getApplicationLocales()[0]
            ?: context.resources.configuration.locales.let {
                if (!it.isEmpty) it[0] else Locale.getDefault()
            }
    }
    val parsedBlocks = remember(activeRelease.changelogMd, cleanNew, activeLocale) {
        val localized = selectLocalizedReleaseNotes(
            raw = activeRelease.changelogMd.ifBlank { "STORM GRAFX $cleanNew" },
            locale = activeLocale,
        ).ifBlank { "STORM GRAFX $cleanNew" }
        parseReleaseNotes(localized)
    }

    UpdateDialogCardShell(
        colors = colors,
        maxWidth = 560.dp,
        onDismissBackdrop = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.green.copy(alpha = 0.14f))
                            .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.update_dialog_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "STORM GRAFX",
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Version Transition Card: Current -> New (zero 'v' prefix)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        VersionBadgeColumn(
                            label = stringResource(R.string.update_dialog_current_label),
                            version = cleanCur,
                            accent = false,
                            colors = colors,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.green.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        VersionBadgeColumn(
                            label = stringResource(R.string.update_dialog_new_label),
                            version = cleanNew,
                            accent = true,
                            colors = colors,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // 2. Metadata Chips: Source, Size, Date in horizontally scrollable Row (1:1 STORM DS)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        MetadataChip(Icons.Filled.Public, activeRelease.sourceLabel, colors, highlighted = true)
                        if (sizeLabel.isNotBlank()) {
                            MetadataChip(Icons.Filled.Storage, sizeLabel, colors)
                        }
                        if (dateLabel.isNotBlank()) {
                            MetadataChip(Icons.Filled.CalendarToday, dateLabel, colors)
                        }
                    }

                    // 3. Changelog Section Label
                    Text(
                        text = stringResource(R.string.update_dialog_whats_new).uppercase(activeLocale),
                        color = colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                    )

                    // 4. Scrollable Structured Localized Changelog Card (min = 100.dp, max = 220.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 100.dp, max = 220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        parsedBlocks.forEach { block ->
                            when (block) {
                                is ReleaseNoteBlock.Divider -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .height(1.dp)
                                            .background(colors.line),
                                    )
                                }
                                is ReleaseNoteBlock.Heading -> {
                                    val topPad = if (block.level <= 2) 4.dp else 2.dp
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = topPad),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(14.dp)
                                                .clip(RoundedCornerShape(1.5.dp))
                                                .background(colors.green),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = buildInlineStyledText(block.text, colors.text, colors.text, colors.green),
                                            color = colors.text,
                                            fontFamily = SpaceGrotesk,
                                            fontSize = if (block.level <= 2) 13.5.sp else 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                is ReleaseNoteBlock.Bullet -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = "-",
                                            color = colors.green,
                                            fontFamily = WatermelonMono,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(end = 7.dp),
                                        )
                                        Text(
                                            text = buildInlineStyledText(block.text, colors.text2, colors.text, colors.green),
                                            fontFamily = SpaceGrotesk,
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                is ReleaseNoteBlock.TableRow -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surface2.copy(alpha = 0.65f))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = block.cells.joinToString(" | "),
                                            color = colors.text2,
                                            fontFamily = WatermelonMono,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                is ReleaseNoteBlock.Paragraph -> {
                                    Text(
                                        text = buildInlineStyledText(block.text, colors.text2, colors.text, colors.green),
                                        fontFamily = SpaceGrotesk,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp,
                                    )
                                }
                            }
                        }
                    }

                    // 5. UpdateDownloadSource Selector Pills BELOW Changelog Card (GitHub vs STORM GAMES WORLD - 1:1 STORM DS)
                    val controlsEnabled = downloadState !is UpdateDownloadState.Downloading
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.update_source_label).uppercase(activeLocale),
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            UpdateSourcePill(
                                label = "GitHub",
                                selected = selectedSource == UpdateDownloadSource.GITHUB,
                                enabled = githubAvailable && controlsEnabled,
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedSource = UpdateDownloadSource.GITHUB
                                    onPreferredSourceChanged?.invoke(UpdateDownloadSource.GITHUB)
                                },
                            )
                            UpdateSourcePill(
                                label = "STORM GAMES WORLD",
                                selected = selectedSource == UpdateDownloadSource.STORM_GAMES_WORLD,
                                enabled = stormAvailable && controlsEnabled,
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedSource = UpdateDownloadSource.STORM_GAMES_WORLD
                                    onPreferredSourceChanged?.invoke(UpdateDownloadSource.STORM_GAMES_WORLD)
                                },
                            )
                        }
                    }

                    if (downloadState is UpdateDownloadState.Error) {
                        Text(
                            text = stringResource(R.string.update_error_fmt, downloadState.message),
                            color = colors.red,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                        )
                    }

                    if (downloadState is UpdateDownloadState.Ready) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.green)
                                .clickable { onInstallApk(downloadState.apkFile) }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.update_install),
                                color = Color(0xFF07131A),
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        // 6. Primary Update CTA (1:1 STORM DS: Update Now)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.green)
                                .clickable(
                                    enabled = downloadState !is UpdateDownloadState.Downloading,
                                    onClick = { onStartDownload(activeRelease) },
                                )
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudDownload,
                                    contentDescription = null,
                                    tint = Color(0xFF07131A),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.update_dialog_update_now),
                                    color = Color(0xFF07131A),
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        // 7. Secondary Actions: Remind Later + Skip Version
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SecondaryActionButton(
                                text = stringResource(R.string.update_dialog_remind_later),
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = onDismiss,
                            )
                            SecondaryActionButton(
                                text = stringResource(R.string.update_dialog_skip_version),
                                colors = colors,
                                modifier = Modifier.weight(1f),
                                onClick = onSkipVersion,
                            )
                        }
                    }

                    // 8. Footer Link to Open Release Page
                    if (activePageUrl.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(activePageUrl))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.update_dialog_open_page),
                                color = colors.green,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
        }
    }
}

@Composable
fun StormUpdateProgressDialog(
    version: String,
    downloadState: UpdateDownloadState,
    onMoveToBackground: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
) {
    val colors = watermelon
    val cleanVer = stripVersionPrefix(version)
    var autoTriggeredPath by remember(cleanVer) { mutableStateOf<String?>(null) }

    var lastSampleMs by remember(cleanVer) { mutableLongStateOf(0L) }
    var lastSampleBytes by remember(cleanVer) { mutableLongStateOf(0L) }
    var sampledSpeedMbPerSec by remember(cleanVer) { mutableDoubleStateOf(0.0) }

    LaunchedEffect(downloadState) {
        when (downloadState) {
            is UpdateDownloadState.Ready -> {
                val path = downloadState.apkFile.absolutePath
                if (autoTriggeredPath != path) {
                    autoTriggeredPath = path
                    onInstallApk(downloadState.apkFile)
                }
            }
            is UpdateDownloadState.Downloading -> {
                if (downloadState.speedBytesPerSec > 0L) {
                    sampledSpeedMbPerSec = downloadState.speedBytesPerSec / (1024.0 * 1024.0)
                } else {
                    val now = System.currentTimeMillis()
                    if (lastSampleMs > 0L) {
                        val dt = now - lastSampleMs
                        val db = downloadState.bytesRead - lastSampleBytes
                        if (dt >= 350L && db >= 0L) {
                            val instantSpeed = (db.toDouble() / (1024.0 * 1024.0)) / (dt.toDouble() / 1000.0)
                            sampledSpeedMbPerSec = if (sampledSpeedMbPerSec <= 0.01) {
                                instantSpeed
                            } else {
                                sampledSpeedMbPerSec * 0.65 + instantSpeed * 0.35
                            }
                            lastSampleMs = now
                            lastSampleBytes = downloadState.bytesRead
                        }
                    } else {
                        lastSampleMs = now
                        lastSampleBytes = downloadState.bytesRead
                    }
                }
            }
            else -> {}
        }
    }

    UpdateDialogCardShell(
        colors = colors,
        maxWidth = 520.dp,
        onDismissBackdrop = onMoveToBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green.copy(alpha = 0.14f))
                        .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.update_progress_title),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                        Text(
                            text = "STORM GRAFX $cleanVer",
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .clickable(onClick = onMoveToBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        val hasTotal = downloadState.totalBytes > 0L
                        val progress = if (hasTotal) {
                            (downloadState.bytesRead.toFloat() / downloadState.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val dlMb = downloadState.bytesRead / (1024.0 * 1024.0)
                        val totMb = downloadState.totalBytes / (1024.0 * 1024.0)
                        val effectiveSpeedMb = if (downloadState.speedBytesPerSec > 0L) {
                            downloadState.speedBytesPerSec / (1024.0 * 1024.0)
                        } else {
                            sampledSpeedMbPerSec
                        }

                        if (hasTotal) {
                            LinearProgressIndicator(
                                progress = progress,
                                color = colors.green,
                                backgroundColor = colors.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        } else {
                            LinearProgressIndicator(
                                color = colors.green,
                                backgroundColor = colors.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    hasTotal -> String.format(
                                        Locale.US,
                                        "%.1f / %.1f %s",
                                        dlMb,
                                        totMb,
                                        stringResource(R.string.update_dialog_unit_mb),
                                    )
                                    downloadState.bytesRead > 0L -> stringResource(R.string.update_dialog_size_mb_fmt, dlMb)
                                    else -> stringResource(R.string.update_dialog_preparing)
                                },
                                color = colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 11.5.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (effectiveSpeedMb > 0.05) {
                                    Text(
                                        text = stringResource(R.string.update_dialog_speed_fmt, effectiveSpeedMb),
                                        color = colors.text2,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.5.sp,
                                    )
                                }
                                if (hasTotal) {
                                    Text(
                                        text = "${(progress * 100f).toInt()}%",
                                        color = colors.green,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        SecondaryActionButton(
                            text = stringResource(R.string.update_move_to_background),
                            colors = colors,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onMoveToBackground,
                        )
                    }

                    is UpdateDownloadState.Ready -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.green)
                                .clickable { onInstallApk(downloadState.apkFile) }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.update_install),
                                color = Color(0xFF07131A),
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    is UpdateDownloadState.Error -> {
                        Text(
                            text = stringResource(R.string.update_error_fmt, downloadState.message),
                            color = colors.red,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                        )
                        SecondaryActionButton(
                            text = stringResource(R.string.ok),
                            colors = colors,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onCancelDownload,
                        )
                    }

                    UpdateDownloadState.Idle -> {}
                }
        }
    }
}

@Composable
fun StormUpdateInfoDialog(
    mode: StormUpdateInfoMode,
    message: String? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cleanVer = stripVersionPrefix(BuildConfig.VERSION_NAME)
    val isError = mode == StormUpdateInfoMode.ERROR
    val accent = if (isError) colors.red else colors.green

    UpdateDialogCardShell(
        colors = colors,
        maxWidth = 460.dp,
        onDismissBackdrop = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(if (isError) R.string.update_error_title else R.string.update_up_to_date_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = colors.text2,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

                if (!isError) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.green.copy(alpha = 0.14f))
                            .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "STORM GRAFX $cleanVer",
                            color = colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                val bodyText = if (isError) {
                    message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.update_error_default)
                } else {
                    stringResource(R.string.update_up_to_date_msg, cleanVer)
                }
                Text(
                    text = bodyText,
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isError && onRetry != null) {
                        SecondaryActionButton(
                            text = stringResource(R.string.update_dialog_retry),
                            colors = colors,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onDismiss()
                                onRetry()
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.green)
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.ok),
                            color = Color(0xFF07131A),
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
        }
    }
}

@Composable
private fun UpdateDialogCardShell(
    colors: WatermelonColors,
    maxWidth: Dp = 560.dp,
    onDismissBackdrop: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissBackdrop,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.80f else 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onDismissBackdrop() },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.2.dp, colors.line, RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { },
            ) {
                content()
            }
        }
    }
}

@Composable
private fun VersionBadgeColumn(
    label: String,
    version: String,
    accent: Boolean,
    colors: WatermelonColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (accent) colors.green.copy(alpha = 0.14f) else colors.bg)
            .border(
                1.dp,
                if (accent) colors.green.copy(alpha = 0.48f) else colors.line,
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = version,
            color = if (accent) colors.green else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MetadataChip(
    icon: ImageVector,
    label: String,
    colors: WatermelonColors,
    highlighted: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (highlighted) colors.green.copy(alpha = 0.12f) else colors.surface2)
            .border(
                1.dp,
                if (highlighted) colors.green.copy(alpha = 0.40f) else colors.line,
                RoundedCornerShape(9.dp),
            )
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) colors.green else colors.text2,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            color = if (highlighted) colors.text else colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun UpdateSourcePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    colors: WatermelonColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    !enabled -> colors.surface2.copy(alpha = 0.45f)
                    selected -> colors.green.copy(alpha = 0.16f)
                    else -> colors.surface2
                }
            )
            .border(
                1.dp,
                when {
                    !enabled -> colors.line.copy(alpha = 0.45f)
                    selected -> colors.green
                    else -> colors.line
                },
                RoundedCornerShape(11.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> colors.text3
                selected -> colors.green
                else -> colors.text
            },
            fontFamily = SpaceGrotesk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SecondaryActionButton(
    text: String,
    colors: WatermelonColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
