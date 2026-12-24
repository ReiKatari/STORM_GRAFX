package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

internal object RomDiscCompanionHelper {
    const val ACTIVE_ROMS_LRU_QUOTA_BYTES = 1024L * 1024L * 1024L // 1 GB LRU quota (GRAFX-010)

    private val CUE_FILE_REGEX = Regex("""^\s*FILE\s+(?:"([^"]+)"|(\S+))""", RegexOption.IGNORE_CASE)
    private val TOC_FILE_REGEX = Regex("""^\s*(?:DATAFILE|AUDIOFILE|FILE)\s+"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val TRACK_EXTENSIONS = setOf("bin", "img", "iso", "wav", "ogg", "flac", "sub", "pcm", "raw")
    val DESCRIPTOR_EXTENSIONS = setOf("cue", "ccd", "toc", "m3u", "mds", "gdi")

    fun resolveDirectReadableFile(uri: Uri): File? {
        if (uri.scheme == "file") {
            val f = uri.path?.let { File(it) }
            if (f != null && f.isFile && f.canRead()) return f
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            if (docId.startsWith("primary:", ignoreCase = true)) {
                val rel = docId.substringAfter(':').trimStart('/')
                val f = if (rel.isEmpty()) File("/storage/emulated/0") else File("/storage/emulated/0", rel)
                if (f.isFile && f.canRead()) return f
            }
        }
        return null
    }

    fun canonicalPathKey(uriString: String): String {
        val trimmed = uriString.trim()
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
        val scheme = runCatching { uri?.scheme }.getOrNull()
            ?: trimmed.substringBefore("://", "").takeIf { trimmed.contains("://") }?.lowercase(Locale.ROOT)
        if (scheme == "file") {
            val rawPath = runCatching { uri?.path }.getOrNull()
                ?: runCatching { java.net.URI(trimmed).path }.getOrNull()
                ?: trimmed.removePrefix("file://")
            if (!rawPath.isNullOrBlank()) {
                val decoded = runCatching { java.net.URLDecoder.decode(rawPath, "UTF-8") }.getOrElse { rawPath }
                val canon = if (File(decoded).exists()) runCatching { File(decoded).canonicalPath }.getOrElse { decoded } else decoded
                return normalizeStoragePath(canon)
            }
        }
        val authority = runCatching { uri?.authority }.getOrNull()
            ?: if (trimmed.startsWith("content://", ignoreCase = true)) {
                trimmed.removePrefix("content://").substringBefore('/')
            } else {
                null
            }
        if (scheme == "content" && authority == "com.android.externalstorage.documents") {
            val docId = runCatching { uri?.let { DocumentsContract.getDocumentId(it) } }.getOrNull()
                ?: extractExternalStorageDocId(trimmed)
            if (!docId.isNullOrBlank() && docId.startsWith("primary:", ignoreCase = true)) {
                val rel = docId.substringAfter(':').trimStart('/')
                val abs = if (rel.isEmpty()) "/storage/emulated/0" else "/storage/emulated/0/$rel"
                return normalizeStoragePath(abs)
            }
        }
        return trimmed.lowercase(Locale.ROOT)
    }

    private fun extractExternalStorageDocId(uriString: String): String? {
        val marker = "/document/"
        val idx = uriString.lastIndexOf(marker)
        if (idx < 0) return null
        val encoded = uriString.substring(idx + marker.length).substringBefore('?').substringBefore('#')
        if (encoded.isBlank()) return null
        return runCatching { java.net.URLDecoder.decode(encoded, "UTF-8") }.getOrNull()
    }

    private fun normalizeStoragePath(path: String): String {
        val clean = path.replace('\\', '/').trimEnd('/')
        val unified = when {
            clean.startsWith("/sdcard/") -> "/storage/emulated/0/" + clean.removePrefix("/sdcard/")
            clean == "/sdcard" -> "/storage/emulated/0"
            else -> clean
        }
        return "local:" + unified.lowercase(Locale.ROOT)
    }

    fun normalizeRelativeRef(rawRef: String): String? {
        val trimmed = rawRef.trim().replace('\\', '/').trimStart('/')
        if (trimmed.isEmpty()) return null
        val segments = trimmed.split('/').filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty() || segments.any { it == ".." }) return null
        return segments.joinToString("/")
    }

    fun parseReferencedPathsFromLines(ext: String, lines: List<String>, descriptorName: String): Set<String> {
        val refs = linkedSetOf<String>()
        when (ext.lowercase(Locale.ROOT)) {
            "cue" -> {
                for (line in lines) {
                    val m = CUE_FILE_REGEX.find(line) ?: continue
                    val raw = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
                    normalizeRelativeRef(raw)?.let { refs.add(it) }
                }
            }
            "toc" -> {
                for (line in lines) {
                    val m = TOC_FILE_REGEX.find(line) ?: continue
                    normalizeRelativeRef(m.groupValues[1])?.let { refs.add(it) }
                }
            }
            "ccd" -> {
                val stem = descriptorName.substringBeforeLast('.')
                if (stem.isNotBlank()) {
                    refs.add("$stem.img")
                    refs.add("$stem.sub")
                    refs.add("$stem.cue")
                }
            }
            "mds" -> {
                val stem = descriptorName.substringBeforeLast('.')
                if (stem.isNotBlank()) refs.add("$stem.mdf")
            }
            "gdi" -> {
                val gdiRx = Regex("\"([^\"]+)\"|\\s+(\\S+\\.\\w+)\\s+\\d+\\s*$")
                for (line in lines) {
                    val m = gdiRx.find(line) ?: continue
                    val raw = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
                    normalizeRelativeRef(raw)?.let { refs.add(it) }
                }
            }
            "m3u" -> {
                for (line in lines) {
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                    normalizeRelativeRef(trimmed)?.let { refs.add(it) }
                }
            }
        }
        return refs
    }

    fun collectHiddenCompanionPathsLocal(dir: File): Set<String> {
        val hidden = hashSetOf<String>()
        val children = dir.listFiles() ?: return hidden
        val fileNamesLower = children.filter { it.isFile }.map { it.name.lowercase(Locale.ROOT) }.toSet()

        fun markFileAndDescendants(file: File, depth: Int) {
            if (depth > 3 || !file.isFile) return
            val ext = file.extension.lowercase(Locale.ROOT)
            if (ext !in DESCRIPTOR_EXTENSIONS) return
            val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrDefault(emptyList())
            val refs = parseReferencedPathsFromLines(ext, lines, file.name)
            for (rel in refs) {
                val target = File(file.parentFile, rel)
                val canon = runCatching { target.canonicalPath }.getOrElse { target.absolutePath }
                hidden.add(canon.lowercase(Locale.ROOT))
                hidden.add(target.name.lowercase(Locale.ROOT))
                if (ext == "m3u" && target.isFile) {
                    markFileAndDescendants(target, depth + 1)
                }
            }
        }

        for (child in children) {
            if (!child.isFile) continue
            val ext = child.extension.lowercase(Locale.ROOT)
            if (ext in DESCRIPTOR_EXTENSIONS) {
                markFileAndDescendants(child, 0)
            }
        }

        // Also catch prefix-matched tracks alongside .cue/.ccd/.toc
        val descriptorStems = fileNamesLower.mapNotNull { name ->
            val e = name.substringAfterLast('.', "")
            if (e in setOf("cue", "ccd", "toc")) name.substringBeforeLast('.') else null
        }
        if (descriptorStems.isNotEmpty()) {
            for (child in children) {
                if (!child.isFile) continue
                val ext = child.extension.lowercase(Locale.ROOT)
                if (ext in TRACK_EXTENSIONS) {
                    val stem = child.name.substringBeforeLast('.').lowercase(Locale.ROOT)
                    if (descriptorStems.any { stem == it || stem.startsWith(it) }) {
                        val canon = runCatching { child.canonicalPath }.getOrElse { child.absolutePath }
                        hidden.add(canon.lowercase(Locale.ROOT))
                        hidden.add(child.name.lowercase(Locale.ROOT))
                    }
                }
            }
        }
        return hidden
    }

    fun collectHiddenCompanionNamesSaf(context: Context, children: Array<DocumentFile>): Set<String> {
        val hidden = hashSetOf<String>()
        val descriptorStems = mutableListOf<String>()
        for (child in children) {
            if (!child.isFile) continue
            val name = child.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in DESCRIPTOR_EXTENSIONS) continue
            if (ext in setOf("cue", "ccd", "toc")) {
                descriptorStems.add(name.substringBeforeLast('.').lowercase(Locale.ROOT))
            }
            val lines = runCatching {
                context.contentResolver.openInputStream(child.uri)?.bufferedReader()?.use { it.readLines() }
            }.getOrNull().orEmpty()
            val refs = parseReferencedPathsFromLines(ext, lines, name)
            for (rel in refs) {
                hidden.add(rel.lowercase(Locale.ROOT))
                hidden.add(rel.substringAfterLast('/').lowercase(Locale.ROOT))
            }
        }
        if (descriptorStems.isNotEmpty()) {
            for (child in children) {
                if (!child.isFile) continue
                val name = child.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (ext in TRACK_EXTENSIONS) {
                    val stem = name.substringBeforeLast('.').lowercase(Locale.ROOT)
                    if (descriptorStems.any { stem == it || stem.startsWith(it) }) {
                        hidden.add(name.lowercase(Locale.ROOT))
                    }
                }
            }
        }
        return hidden
    }

    fun resolveDocumentRelative(parentDir: DocumentFile, relativePath: String): DocumentFile? {
        val clean = normalizeRelativeRef(relativePath) ?: return null
        val parts = clean.split('/')
        var cur: DocumentFile = parentDir
        for (i in 0 until parts.lastIndex) {
            val seg = parts[i]
            val next = cur.listFiles().firstOrNull { it.isDirectory && it.name.equals(seg, ignoreCase = true) }
                ?: return null
            cur = next
        }
        val targetName = parts.last()
        return cur.listFiles().firstOrNull { it.isFile && it.name.equals(targetName, ignoreCase = true) }
    }

    fun findParentDocumentForFile(
        context: Context,
        targetUriStr: String,
        targetFileName: String,
    ): DocumentFile? {
        val folders = GrafxPrefs.romFoldersState.value.mapNotNull {
            runCatching { DocumentFile.fromTreeUri(context, Uri.parse(it)) }.getOrNull()
        }
        fun search(dir: DocumentFile, depth: Int): DocumentFile? {
            if (depth > 5) return null
            val kids = dir.listFiles()
            if (kids.any { it.isFile && (it.uri.toString() == targetUriStr || it.name.equals(targetFileName, ignoreCase = true)) }) {
                return dir
            }
            for (k in kids) {
                if (k.isDirectory) {
                    search(k, depth + 1)?.let { return it }
                }
            }
            return null
        }
        for (folder in folders) {
            search(folder, 0)?.let { return it }
        }
        return null
    }

    fun copyDescriptorWithCompanionsSaf(
        context: Context,
        uri: Uri,
        fileName: String,
        destDir: File,
        parentDoc: DocumentFile?,
        depth: Int = 0,
    ): File? {
        if (depth > 3) return null
        destDir.mkdirs()
        val safeName = File(fileName.replace('\\', '/')).name.ifBlank { "disc.cue" }
        val outFile = File(destDir, safeName)
        val expectedLen = runCatching { DocumentFile.fromSingleUri(context, uri)?.length() ?: -1L }.getOrDefault(-1L)
        if (!outFile.isFile || outFile.length() == 0L || (expectedLen > 0L && outFile.length() != expectedLen)) {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output, 65536) }
            } ?: return null
        }

        val ext = safeName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val lines = runCatching { outFile.readLines(Charsets.UTF_8) }.getOrDefault(emptyList())
        val refs = parseReferencedPathsFromLines(ext, lines, safeName)
        if (parentDoc != null) {
            for (rel in refs) {
                val sibDoc = resolveDocumentRelative(parentDoc, rel) ?: continue
                val sibOut = File(destDir, rel)
                sibOut.parentFile?.mkdirs()
                val sibExt = sibOut.extension.lowercase(Locale.ROOT)
                if (sibExt in DESCRIPTOR_EXTENSIONS) {
                    copyDescriptorWithCompanionsSaf(
                        context = context,
                        uri = sibDoc.uri,
                        fileName = sibOut.name,
                        destDir = sibOut.parentFile ?: destDir,
                        parentDoc = sibDoc.parentFile ?: parentDoc,
                        depth = depth + 1,
                    )
                } else {
                    val sibLen = sibDoc.length()
                    if (!sibOut.isFile || (sibLen > 0L && sibOut.length() != sibLen)) {
                        context.contentResolver.openInputStream(sibDoc.uri)?.use { sin ->
                            FileOutputStream(sibOut).use { sout -> sin.copyTo(sout, 65536) }
                        }
                    }
                }
            }
        }
        return outFile
    }

    fun touchEntry(fileOrDir: File) {
        val now = System.currentTimeMillis()
        runCatching { fileOrDir.setLastModified(now) }
        fileOrDir.parentFile?.let { parent ->
            if (parent.name != "active_roms") {
                runCatching { parent.setLastModified(now) }
            }
        }
    }

    fun enforceLruQuota(cacheDir: File, protectedPath: String? = null, maxBytes: Long = ACTIVE_ROMS_LRU_QUOTA_BYTES) {
        if (!cacheDir.isDirectory) return
        val topEntries = cacheDir.listFiles()?.toList().orEmpty()
        if (topEntries.isEmpty()) return

        fun entrySize(f: File): Long {
            if (f.isFile) return f.length()
            return f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }

        fun entryMtime(f: File): Long {
            if (f.isFile) return f.lastModified()
            return f.walkTopDown().maxOfOrNull { it.lastModified() } ?: f.lastModified()
        }

        val protectedCanon = protectedPath?.let { path -> runCatching { File(path).canonicalPath }.getOrElse { path } }
        var total = topEntries.sumOf { entrySize(it) }
        if (total <= maxBytes) return

        val sortedOldest = topEntries.sortedBy { entryMtime(it) }
        for (entry in sortedOldest) {
            if (total <= maxBytes) break
            val entryCanon = runCatching { entry.canonicalPath }.getOrElse { entry.absolutePath }
            if (protectedCanon != null && (protectedCanon == entryCanon || protectedCanon.startsWith("$entryCanon/"))) {
                continue
            }
            val sz = entrySize(entry)
            if (entry.deleteRecursively()) {
                total -= sz
            }
        }
    }
}
