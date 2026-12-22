package com.stormgrafx.emulator.sgw

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.stormgrafx.emulator.R
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.data.BoxArtRepository
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.RomRepository
import com.stormgrafx.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

object RomFileReplacementManager : RomFileReplacementManagerBase() {

    suspend fun downloadNewRom(
        context: Context,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = withContext(Dispatchers.IO) {
        val targetDirDoc = resolveInstallDirectoryDoc(context)
            ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormGrafxApplication.appString(R.string.err_no_writable_rom_dir),
            )

        val workDir = File(context.cacheDir, "sgw_stage").apply { mkdirs() }
        val partFile = File(workDir, "entry_${entry.id}_${entry.translationReleaseId ?: 0}.part")
        var extractedTempFile: File? = null

        try {
            val outcome = SgwApiClient.downloadWithResume(entry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext SgwReplaceResult(
                    success = false,
                    httpStatusCode = outcome.httpStatusCode,
                    errorMessage = if (outcome.httpStatusCode == 404) {
                        StormGrafxApplication.appString(R.string.sgw_err_file_missing_on_server)
                    } else {
                        outcome.errorMessage ?: StormGrafxApplication.appString(R.string.err_download_failed)
                    },
                )
            }

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                )
            }

            val (romPayload, cleanTargetName) = prepareRomPayload(partFile, outcome.suggestedFileName, entry)
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null
            verifyRomPayload(romPayload, cleanTargetName)

            val hintId = entry.platform.toConsoleSystem().platformId
            val inspectedPayload = RomRepository.inspectUri(
                context,
                Uri.fromFile(romPayload),
                cleanTargetName,
                romPayload.absolutePath,
                hintId,
            )
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_invalid_rom),
                )

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                )
            }

            deleteMatchingFilesIgnoreCase(context, targetDirDoc, cleanTargetName)

            val writtenDoc = writeVerifiedFileDirectly(context, targetDirDoc, romPayload, cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_write_rom_failed),
                )

            val resolvedName = writtenDoc.name ?: cleanTargetName
            val inspected = (RomRepository.inspectUri(context, writtenDoc.uri, resolvedName) ?: inspectedPayload).copy(
                uriString = writtenDoc.uri.toString(),
                fileName = resolvedName,
            )

            val updatedCached = GrafxPrefs.getCachedRoms().toMutableList()
            val existingIdx = updatedCached.indexOfFirst { it.uriString == inspected.uriString }
            if (existingIdx >= 0) updatedCached[existingIdx] = inspected else updatedCached.add(inspected)
            GrafxPrefs.saveCachedRoms(updatedCached.distinctBy { it.uriString })

            saveInstalledMetaForEntry(inspected, resolvedName, entry)

            partFile.delete()
            extractedTempFile?.delete()
            RomRepository.scanFolders(context, forceRescan = true)

            SgwReplaceResult(
                success = true,
                newRomUri = writtenDoc.uri,
                newFileName = resolvedName,
            )
        } catch (t: Throwable) {
            SgwReplaceResult(success = false, errorMessage = t.message ?: t::class.java.simpleName)
        } finally {
            extractedTempFile?.takeIf { it.exists() }?.delete()
        }
    }

    suspend fun downloadAndReplaceRom(
        context: Context,
        oldRom: RomEntry,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = withContext(Dispatchers.IO) {
        val oldUri = runCatching { Uri.parse(oldRom.uriString) }.getOrNull()
        val parentDirDoc = resolveParentDirectoryForRom(context, oldUri)
            ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormGrafxApplication.appString(R.string.err_rom_dir_readonly),
            )

        val workDir = File(context.cacheDir, "sgw_stage").apply { mkdirs() }
        val partFile = File(workDir, "replace_${entry.id}_${entry.translationReleaseId ?: 0}.part")
        var extractedTempFile: File? = null

        try {
            // 1. Download to cacheDir/sgw_stage/...part with Range resume
            val outcome = SgwApiClient.downloadWithResume(entry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext SgwReplaceResult(
                    success = false,
                    httpStatusCode = outcome.httpStatusCode,
                    errorMessage = if (outcome.httpStatusCode == 404) {
                        StormGrafxApplication.appString(R.string.sgw_err_file_missing_on_server)
                    } else {
                        outcome.errorMessage ?: StormGrafxApplication.appString(R.string.err_download_failed)
                    },
                )
            }

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                )
            }

            // 2. Extract archive (ZIP/7z/RAR) into cache staging file with exact clean server/archive filename
            val (romPayload, cleanTargetName) = prepareRomPayload(partFile, outcome.suggestedFileName, entry)
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null

            // 3. Verify payload (>= 512 bytes, valid GB/GBC/GBA ROM, not HTML/JSON/archive)
            verifyRomPayload(romPayload, cleanTargetName)
            val hintId = entry.platform.toConsoleSystem().platformId
            val inspectedPayload = RomRepository.inspectUri(
                context,
                Uri.fromFile(romPayload),
                cleanTargetName,
                romPayload.absolutePath,
                hintId,
            )
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_invalid_replacement_rom),
                )

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                )
            }

            // 4. BEFORE deleting oldRom, migrate saves (.sav/.srm/.rtc), save states, cheats, covers, play stats
            val stagedRom = inspectedPayload.copy(
                fileName = cleanTargetName,
                isFavorite = oldRom.isFavorite,
                coreOverride = oldRom.coreOverride,
                softPatchUri = if (entry.hasTranslation) "" else oldRom.softPatchUri,
                lastPlayedEpochMs = oldRom.lastPlayedEpochMs,
                totalPlaySeconds = oldRom.totalPlaySeconds,
            )
            val (migratedSaves, migratedStates) = migrateRomData(context, oldRom, stagedRom, parentDirDoc)

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_cancelled),
                )
            }

            // 5. Delete oldRom AND any pre-existing file matching cleanTargetName BEFORE calling createFile
            if (oldUri != null) {
                var oldDeleted = deleteDocumentSafely(context, oldUri)
                if (!oldDeleted) {
                    val directOldFile = tryResolveDirectFile(oldUri)
                        ?: parentDirDoc.uri.takeIf { it.scheme == "file" }?.path?.let { File(it, oldRom.fileName) }
                    if (directOldFile != null) {
                        oldDeleted = runCatching { !directOldFile.exists() || directOldFile.delete() }.getOrDefault(false)
                    }
                }
                if (!oldDeleted && oldRom.fileName.equals(cleanTargetName, ignoreCase = true)) {
                    Log.w(TAG, "Primary delete failed for ${oldRom.uriString}, retrying via deleteMatchingFilesIgnoreCase")
                    deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)
                    oldDeleted = parentDirDoc.listFiles().none {
                        !it.isDirectory && it.name?.equals(cleanTargetName, ignoreCase = true) == true
                    }
                } else if (!oldDeleted) {
                    deleteMatchingFilesIgnoreCase(context, parentDirDoc, oldRom.fileName)
                }
                if (!oldDeleted) {
                    Log.w(TAG, "Failed to delete old ROM before replacement: ${oldRom.uriString}")
                }
            }
            deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)

            // 6. Write verified payload directly into cleanTargetName and verify length == payload.length()
            val finalDoc = writeVerifiedFileDirectly(context, parentDirDoc, romPayload, cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormGrafxApplication.appString(R.string.err_write_replacement_failed),
                )

            val resolvedNewName = finalDoc.name ?: cleanTargetName
            val finalRom = (RomRepository.inspectUri(context, finalDoc.uri, resolvedNewName) ?: inspectedPayload).copy(
                fileName = resolvedNewName,
                uriString = finalDoc.uri.toString(),
                isFavorite = oldRom.isFavorite,
                coreOverride = oldRom.coreOverride,
                softPatchUri = if (entry.hasTranslation) "" else oldRom.softPatchUri,
                lastPlayedEpochMs = oldRom.lastPlayedEpochMs,
                totalPlaySeconds = oldRom.totalPlaySeconds,
            )
            if (RomRepository.getRomStorageKey(finalRom) != RomRepository.getRomStorageKey(stagedRom)) {
                migrateRomData(context, stagedRom, finalRom, parentDirDoc)
            }

            // 7. Migrate URI-keyed metadata, update GrafxPrefs SgwInstalledMeta, remove oldUri, rescan
            val existingCached = GrafxPrefs.getCachedRoms().toMutableList()
            existingCached.removeAll { it.uriString == oldRom.uriString }
            val existingNewIdx = existingCached.indexOfFirst { it.uriString == finalRom.uriString }
            if (existingNewIdx >= 0) {
                existingCached[existingNewIdx] = finalRom
            } else {
                existingCached.add(finalRom)
            }
            GrafxPrefs.saveCachedRoms(existingCached.distinctBy { it.uriString })
            GrafxPrefs.removeSgwInstalledMeta(oldRom.uriString)
            saveInstalledMetaForEntry(finalRom, resolvedNewName, entry)

            partFile.delete()
            extractedTempFile?.delete()
            val rescanned = RomRepository.scanFolders(context, forceRescan = true)
            val staleUri = oldRom.uriString.takeIf { it != finalRom.uriString }
            if (staleUri != null) {
                val cleaned = rescanned
                    .filterNot { it.uriString == staleUri }
                    .let { list -> if (list.any { it.uriString == finalRom.uriString }) list else list + finalRom }
                    .distinctBy { it.uriString }
                if (cleaned != rescanned) {
                    GrafxPrefs.saveCachedRoms(cleaned)
                }
            }

            SgwReplaceResult(
                success = true,
                newRomUri = finalDoc.uri,
                newFileName = resolvedNewName,
                migratedSavesCount = migratedSaves,
                migratedStatesCount = migratedStates,
            )
        } catch (t: Throwable) {
            SgwReplaceResult(success = false, errorMessage = t.message ?: t::class.java.simpleName)
        } finally {
            extractedTempFile?.takeIf { it.exists() }?.delete()
        }
    }

    internal fun prepareRomPayload(partFile: File, suggestedName: String?, entry: SgwGameEntry): Pair<File, String> {
        val isZip = isZipFile(partFile) || (suggestedName?.endsWith(".zip", ignoreCase = true) == true)
        if (isZip) {
            ZipInputStream(FileInputStream(partFile).buffered()).use { zis ->
                var zipEntry = zis.nextEntry
                while (zipEntry != null) {
                    if (!zipEntry.isDirectory) {
                        val cleanName = sanitizeArchiveRomEntryName(zipEntry.name.orEmpty())
                        if (cleanName != null) {
                            val ext = cleanName.substringAfterLast('.').lowercase(Locale.ROOT)
                            val outTemp = File(partFile.parentFile, "extracted_${entry.id}_${entry.translationReleaseId ?: 0}.$ext")
                            FileOutputStream(outTemp, false).use { out ->
                                zis.copyTo(out)
                                out.flush()
                            }
                            if (outTemp.length() > 0L) {
                                return outTemp to cleanName
                            }
                        }
                    }
                    zipEntry = zis.nextEntry
                }
            }
            throw IllegalStateException(StormGrafxApplication.appString(R.string.err_zip_no_rom))
        }

        val is7z = isSevenZFile(partFile) || (suggestedName?.endsWith(".7z", ignoreCase = true) == true)
        if (is7z) {
            SevenZFile.builder().setFile(partFile).get().use { sevenZ ->
                var sevenZEntry = sevenZ.nextEntry
                while (sevenZEntry != null) {
                    if (!sevenZEntry.isDirectory) {
                        val cleanName = sanitizeArchiveRomEntryName(sevenZEntry.name.orEmpty())
                        if (cleanName != null) {
                            val ext = cleanName.substringAfterLast('.').lowercase(Locale.ROOT)
                            val outTemp = File(partFile.parentFile, "extracted_${entry.id}_${entry.translationReleaseId ?: 0}.$ext")
                            sevenZ.getInputStream(sevenZEntry).use { input ->
                                FileOutputStream(outTemp, false).use { out ->
                                    input.copyTo(out)
                                    out.flush()
                                }
                            }
                            if (outTemp.length() > 0L) {
                                return outTemp to cleanName
                            }
                        }
                    }
                    sevenZEntry = sevenZ.nextEntry
                }
            }
            throw IllegalStateException(StormGrafxApplication.appString(R.string.err_7z_no_rom))
        }

        val isRar = isRarFile(partFile) || (suggestedName?.endsWith(".rar", ignoreCase = true) == true)
        if (isRar) {
            extractRarPayloadIfSupported(partFile, entry)?.let { return it }
            throw IllegalStateException(StormGrafxApplication.appString(R.string.err_rar_unsupported))
        }

        val defaultExt = defaultExtFor(entry.platform)
        val rawCandidate = suggestedName?.trim()?.takeIf { it.isNotBlank() }
            ?: entry.fileName?.trim()?.takeIf { it.isNotBlank() }
            ?: "${entry.title}.$defaultExt"
        val cleanTargetName = normalizeRomFilename(rawCandidate, defaultExt)
        val targetExt = cleanTargetName.substringAfterLast('.', defaultExt).lowercase(Locale.ROOT).ifBlank { defaultExt }
        val renamed = File(partFile.parentFile, "${partFile.nameWithoutExtension}.$targetExt")
        return if (partFile.renameTo(renamed)) {
            renamed to cleanTargetName
        } else {
            partFile.copyTo(renamed, overwrite = true)
            renamed to cleanTargetName
        }
    }

    private fun extractRarPayloadIfSupported(partFile: File, entry: SgwGameEntry): Pair<File, String>? {
        return runCatching {
            val archiveClass = Class.forName("com.github.junrar.Archive")
            val archive = archiveClass.getConstructor(File::class.java).newInstance(partFile)
            try {
                val nextMethod = archiveClass.getMethod("nextFileHeader")
                val extractMethod = archiveClass.getMethod(
                    "extractFile",
                    Class.forName("com.github.junrar.rarfile.FileHeader"),
                    java.io.OutputStream::class.java,
                )
                while (true) {
                    val header = nextMethod.invoke(archive) ?: break
                    val isDir = header.javaClass.getMethod("isDirectory").invoke(header) as? Boolean ?: false
                    if (isDir) continue
                    val rawName = (header.javaClass.getMethod("getFileName").invoke(header) as? String).orEmpty()
                    val cleanName = sanitizeArchiveRomEntryName(rawName) ?: continue
                    val ext = cleanName.substringAfterLast('.').lowercase(Locale.ROOT)
                    val outTemp = File(partFile.parentFile, "extracted_${entry.id}_${entry.translationReleaseId ?: 0}.$ext")
                    FileOutputStream(outTemp, false).use { out ->
                        extractMethod.invoke(archive, header, out)
                        out.flush()
                    }
                    if (outTemp.length() > 0L) {
                        return@runCatching outTemp to cleanName
                    }
                }
                null
            } finally {
                runCatching { archiveClass.getMethod("close").invoke(archive) }
            }
        }.getOrNull()
    }

    private fun migrateRomData(
        context: Context,
        oldRom: RomEntry,
        newRom: RomEntry,
        parentDirDoc: DocumentFile? = null,
    ): Pair<Int, Int> {
        var migratedSaves = 0
        var migratedStates = 0
        val oldKey = RomRepository.getRomStorageKey(oldRom)
        val newKey = RomRepository.getRomStorageKey(newRom)

        if (oldKey != newKey) {
            val saveDir = RomRepository.getSaveDir(context)
            for (ext in listOf("sav", "srm", "rtc", "sav.rtc")) {
                val oldSave = File(saveDir, "$oldKey.$ext")
                val newSave = File(saveDir, "$newKey.$ext")
                if (oldSave.isFile && oldSave.length() > 0L) {
                    if (runCatching { oldSave.copyTo(newSave, overwrite = true) }.isSuccess) {
                        if (ext == "sav" || ext == "srm") migratedSaves++
                    }
                }
            }

            val stateDir = RomRepository.getStateDir(context)
            for (slot in 0..10) {
                val oldSs = File(stateDir, "${oldKey}_slot$slot.ss")
                val newSs = File(stateDir, "${newKey}_slot$slot.ss")
                if (oldSs.isFile && oldSs.length() > 0L) {
                    if (runCatching { oldSs.copyTo(newSs, overwrite = true) }.isSuccess) {
                        migratedStates++
                    }
                }
                val oldPng = File(stateDir, "${oldKey}_slot$slot.png")
                val newPng = File(stateDir, "${newKey}_slot$slot.png")
                if (oldPng.isFile) {
                    runCatching { oldPng.copyTo(newPng, overwrite = true) }
                }
                val oldRaProg = File(stateDir, "${oldKey}_slot$slot.ss.raprog")
                val newRaProg = File(stateDir, "${newKey}_slot$slot.ss.raprog")
                if (oldRaProg.isFile) {
                    runCatching { oldRaProg.copyTo(newRaProg, overwrite = true) }
                }
            }

            val oldCheats = GrafxPrefs.getCheatsForRom(oldKey)
            if (oldCheats.isNotEmpty()) {
                GrafxPrefs.saveCheatsForRom(newKey, oldCheats)
            }

            val oldCover = BoxArtRepository.getCustomCoverFile(context, oldRom)
            val newCover = BoxArtRepository.getCustomCoverFile(context, newRom)
            if (oldCover.isFile && oldCover.length() > 128L && oldCover.absolutePath != newCover.absolutePath) {
                runCatching { oldCover.copyTo(newCover, overwrite = true) }
            }
        }

        // Migrate sidecar save files in ROM folder (local file:// or SAF content://) if basename changed
        val oldBase = oldRom.fileName.substringBeforeLast('.').trim()
        val newBase = newRom.fileName.substringBeforeLast('.').trim()
        if (oldBase.isNotBlank() && newBase.isNotBlank() && oldBase != newBase && parentDirDoc != null) {
            val parentPath = parentDirDoc.uri.path
            if (parentDirDoc.uri.scheme == "file" && !parentPath.isNullOrBlank()) {
                val dir = File(parentPath)
                for (ext in listOf("sav", "srm", "rtc")) {
                    val oldSidecar = File(dir, "$oldBase.$ext")
                    val newSidecar = File(dir, "$newBase.$ext")
                    if (oldSidecar.isFile && oldSidecar.length() > 0L && oldSidecar.absolutePath != newSidecar.absolutePath) {
                        if (runCatching { oldSidecar.copyTo(newSidecar, overwrite = true) }.isSuccess) {
                            if (ext == "sav" || ext == "srm") migratedSaves++
                        }
                    }
                }
            } else {
                val children = runCatching { parentDirDoc.listFiles().toList() }.getOrDefault(emptyList())
                for (ext in listOf("sav", "srm", "rtc")) {
                    val oldName = "$oldBase.$ext"
                    val newName = "$newBase.$ext"
                    val oldSidecar = children.firstOrNull {
                        !it.isDirectory && it.name?.equals(oldName, ignoreCase = true) == true
                    } ?: continue
                    val bytes = runCatching {
                        context.contentResolver.openInputStream(oldSidecar.uri)?.use { it.readBytes() }
                    }.getOrNull() ?: continue
                    if (bytes.isEmpty()) continue
                    deleteMatchingFilesIgnoreCase(context, parentDirDoc, newName)
                    val newSidecar = parentDirDoc.createFile("application/octet-stream", newName) ?: continue
                    val out = runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "wt") }.getOrNull()
                        ?: runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "w") }.getOrNull()
                        ?: runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "rwt") }.getOrNull()
                    val copied = out?.use { stream ->
                        runCatching {
                            stream.write(bytes)
                            stream.flush()
                            true
                        }.getOrDefault(false)
                    } ?: false
                    if (copied) {
                        if (ext == "sav" || ext == "srm") migratedSaves++
                    } else {
                        runCatching { newSidecar.delete() }
                    }
                }
            }
        }

        return migratedSaves to migratedStates
    }
}
