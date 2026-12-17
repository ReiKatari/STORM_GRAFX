package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.model.RomEntry
import java.io.File
import java.util.Locale

sealed class RomDeleteResult {
    data class Deleted(val deletedCompanions: Int = 0) : RomDeleteResult()
    data object PermissionDenied : RomDeleteResult()
    data class Failed(val reason: String) : RomDeleteResult()
}

object RomDeletionHelper {

    fun deleteLocalRom(context: Context, rom: RomEntry): RomDeleteResult {
        if (rom.isCloudSgw) {
            return RomDeleteResult.Failed("Cloud SGW entry cannot be deleted")
        }
        val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull()
            ?: return RomDeleteResult.Failed("Invalid ROM URI")

        var companionCount = 0
        val deletedMain = if (uri.scheme == "file" || uri.scheme == null) {
            val file = uri.path?.let(::File) ?: File(rom.uriString)
            val ext = file.extension.lowercase(Locale.ROOT)
            val companionFiles = if (ext in RomDiscCompanionHelper.DESCRIPTOR_EXTENSIONS && file.parentFile != null) {
                collectSafeLocalCompanions(file)
            } else {
                emptyList()
            }
            val mainOk = !file.exists() || file.delete()
            if (!mainOk) {
                return RomDeleteResult.Failed("Unable to delete ${file.name}")
            }
            for (comp in companionFiles) {
                if (comp.isFile && runCatching { comp.delete() }.getOrDefault(false)) {
                    companionCount++
                }
            }
            true
        } else {
            val ext = rom.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val preReadLines = if (ext in RomDiscCompanionHelper.DESCRIPTOR_EXTENSIONS) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readLines() }
                }.getOrNull().orEmpty()
            } else {
                emptyList()
            }
            val parentDocBefore = if (preReadLines.isNotEmpty()) {
                RomDiscCompanionHelper.findParentDocumentForFile(context, rom.uriString, rom.fileName)
            } else {
                null
            }
            val safDeleted = deleteSafDocument(context, uri, rom)
            if (!safDeleted) {
                val hasWrite = hasPersistedWritePermission(context, uri)
                return if (!hasWrite) {
                    RomDeleteResult.PermissionDenied
                } else {
                    RomDeleteResult.Failed("Unable to delete ${rom.fileName}")
                }
            }
            if (preReadLines.isNotEmpty()) {
                companionCount = deleteSafeSafCompanions(context, rom, preReadLines, parentDocBefore)
            }
            true
        }

        if (!deletedMain) {
            return RomDeleteResult.Failed("Unable to delete ${rom.fileName}")
        }

        cleanupLibraryAndCaches(context, rom)
        return RomDeleteResult.Deleted(companionCount)
    }

    internal fun collectSafeLocalCompanions(descriptorFile: File): List<File> {
        val parent = descriptorFile.parentFile ?: return emptyList()
        val ext = descriptorFile.extension.lowercase(Locale.ROOT)
        val lines = runCatching { descriptorFile.readLines(Charsets.UTF_8) }.getOrDefault(emptyList())
        val ownRefs = RomDiscCompanionHelper.parseReferencedPathsFromLines(ext, lines, descriptorFile.name)
        if (ownRefs.isEmpty()) return emptyList()

        val otherRefsLower = HashSet<String>()
        parent.listFiles()?.forEach { sibling ->
            if (!sibling.isFile || sibling.absolutePath.equals(descriptorFile.absolutePath, ignoreCase = true)) {
                return@forEach
            }
            val sExt = sibling.extension.lowercase(Locale.ROOT)
            if (sExt in RomDiscCompanionHelper.DESCRIPTOR_EXTENSIONS) {
                val sLines = runCatching { sibling.readLines(Charsets.UTF_8) }.getOrDefault(emptyList())
                RomDiscCompanionHelper.parseReferencedPathsFromLines(sExt, sLines, sibling.name)
                    .forEach { rel ->
                        otherRefsLower += rel.lowercase(Locale.ROOT)
                        otherRefsLower += rel.substringAfterLast('/').lowercase(Locale.ROOT)
                    }
            }
        }

        val toDelete = ArrayList<File>()
        val parentCanon = runCatching { parent.canonicalPath }.getOrDefault(parent.absolutePath)
        for (rel in ownRefs) {
            val lowerRel = rel.lowercase(Locale.ROOT)
            val lowerLeaf = rel.substringAfterLast('/').lowercase(Locale.ROOT)
            if (lowerRel in otherRefsLower || lowerLeaf in otherRefsLower) continue
            val target = File(parent, rel)
            val targetCanon = runCatching { target.canonicalPath }.getOrDefault(target.absolutePath)
            if (targetCanon.startsWith(parentCanon, ignoreCase = true) && target.isFile) {
                toDelete += target
            }
        }
        return toDelete
    }

    private fun deleteSafeSafCompanions(
        context: Context,
        rom: RomEntry,
        lines: List<String>,
        preResolvedParent: DocumentFile? = null,
    ): Int {
        val parentDoc = preResolvedParent
            ?: RomDiscCompanionHelper.findParentDocumentForFile(context, rom.uriString, rom.fileName)
            ?: return 0
        val ext = rom.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val ownRefs = RomDiscCompanionHelper.parseReferencedPathsFromLines(ext, lines, rom.fileName)
            .map { it.substringAfterLast('/').lowercase(Locale.ROOT) }
            .toSet()
        if (ownRefs.isEmpty()) return 0

        val children = runCatching { parentDoc.listFiles() }.getOrDefault(emptyArray())
        val otherRefs = HashSet<String>()
        for (child in children) {
            val name = child.name ?: continue
            if (name.equals(rom.fileName, ignoreCase = true)) continue
            val cExt = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (cExt in RomDiscCompanionHelper.DESCRIPTOR_EXTENSIONS) {
                val cLines = runCatching {
                    context.contentResolver.openInputStream(child.uri)?.bufferedReader()?.use { it.readLines() }
                }.getOrNull().orEmpty()
                RomDiscCompanionHelper.parseReferencedPathsFromLines(cExt, cLines, name)
                    .forEach { otherRefs += it.substringAfterLast('/').lowercase(Locale.ROOT) }
            }
        }

        var count = 0
        for (child in children) {
            val name = child.name?.lowercase(Locale.ROOT) ?: continue
            if (name in ownRefs && name !in otherRefs) {
                val ok = runCatching {
                    DocumentsContract.deleteDocument(context.contentResolver, child.uri) || child.delete()
                }.getOrDefault(false)
                if (ok) count++
            }
        }
        return count
    }

    private fun deleteSafDocument(context: Context, uri: Uri, rom: RomEntry): Boolean {
        if (runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)) {
            return true
        }
        val single = runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
        if (single != null && runCatching { single.delete() }.getOrDefault(false)) {
            return true
        }
        val parentDoc = RomDiscCompanionHelper.findParentDocumentForFile(context, rom.uriString, rom.fileName)
        val targetId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        val matched = runCatching {
            parentDoc?.listFiles()?.firstOrNull { child ->
                child.uri == uri ||
                    (targetId != null && runCatching { DocumentsContract.getDocumentId(child.uri) }.getOrNull() == targetId) ||
                    child.name.equals(rom.fileName, ignoreCase = true)
            }
        }.getOrNull()
        if (matched != null && runCatching { matched.delete() }.getOrDefault(false)) {
            return true
        }
        return runCatching { DocumentFile.fromSingleUri(context, uri)?.exists() != true }.getOrDefault(false)
    }

    private fun hasPersistedWritePermission(context: Context, uri: Uri): Boolean {
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        val persisted = runCatching { context.contentResolver.persistedUriPermissions }.getOrDefault(emptyList())
        return persisted.any { perm ->
            if (!perm.isWritePermission) return@any false
            if (perm.uri == uri) return@any true
            val treeId = runCatching { DocumentsContract.getTreeDocumentId(perm.uri) }.getOrNull()
            if (treeId != null && docId != null) {
                val prefix = if (treeId.endsWith(':')) treeId else "$treeId/"
                docId == treeId || docId.startsWith(prefix, ignoreCase = true)
            } else {
                false
            }
        }
    }

    internal fun cleanupLibraryAndCaches(context: Context, rom: RomEntry) {
        val updated = GrafxPrefs.getCachedRoms().filterNot { it.uriString == rom.uriString }
        GrafxPrefs.saveCachedRoms(updated)
        GrafxPrefs.removeSgwInstalledMeta(rom.uriString)

        val safeBase = rom.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val activeDir = File(context.cacheDir, "active_roms")
        if (activeDir.isDirectory) {
            File(activeDir, safeBase).takeIf { it.exists() }?.deleteRecursively()
        }
        val stageDir = File(context.cacheDir, "sgw_stage")
        if (stageDir.isDirectory && safeBase.isNotBlank()) {
            File(stageDir, safeBase).takeIf { it.exists() }?.delete()
        }
    }
}
