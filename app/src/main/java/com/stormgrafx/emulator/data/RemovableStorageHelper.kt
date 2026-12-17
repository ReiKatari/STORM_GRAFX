package com.stormgrafx.emulator.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.util.Locale

enum class StorageVolumeKind {
    INTERNAL,
    MICRO_SD,
    USB_OTG,
}

data class StorageVolumeDescriptor(
    val kind: StorageVolumeKind,
    val label: String,
    val path: String?,
    val uuid: String?,
    val rootTreeUri: Uri?,
    val openTreeIntent: Intent? = null,
)

data class UnreachableFolderScope(
    val rawFolderUri: String,
    val filePathPrefix: String? = null,
    val safTreePrefix: String? = null,
    val safTreeDocIdPrefix: String? = null,
)

object RemovableStorageHelper {
    private const val VOLUME_CACHE_TTL_MS = 10_000L
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    @Volatile private var cachedVolumes: List<StorageVolumeDescriptor>? = null
    @Volatile private var cachedVolumesAtMs: Long = 0L

    fun invalidateCache() {
        cachedVolumes = null
        cachedVolumesAtMs = 0L
    }

    fun takePersistableUriPermissionSafe(contentResolver: ContentResolver, uri: Uri) {
        val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val rwOk = runCatching {
            contentResolver.takePersistableUriPermission(uri, rwFlags)
        }.isSuccess
        if (!rwOk) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun buildOpenDocumentTreeIntent(initialUri: Uri?, openTreeIntent: Intent? = null): Intent {
        val intent = if (openTreeIntent != null) {
            Intent(openTreeIntent)
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        }
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && initialUri != null) {
            if (!intent.hasExtra(DocumentsContract.EXTRA_INITIAL_URI)) {
                intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
            }
        }
        return intent
    }

    fun resolveFallbackRootUri(uuid: String?, extractedInitialUri: Uri?): Uri? {
        if (extractedInitialUri != null) return extractedInitialUri
        val cleanUuid = uuid?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (cleanUuid.startsWith("usb_otg_", ignoreCase = true)) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { DocumentsContract.buildRootUri(EXTERNAL_STORAGE_AUTHORITY, cleanUuid) }.getOrNull()
        } else {
            runCatching { DocumentsContract.buildTreeDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "$cleanUuid:") }.getOrNull()
        }
    }

    fun resolveSafeVolumeUuid(
        rawUuid: String?,
        mediaStoreVolumeName: String?,
        dirName: String?,
        fallbackIndex: Int,
    ): String {
        rawUuid?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        mediaStoreVolumeName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        dirName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return "usb_otg_$fallbackIndex"
    }

    fun listStorageVolumes(context: Context, forceRefresh: Boolean = false): List<StorageVolumeDescriptor> {
        val now = System.currentTimeMillis()
        val cached = cachedVolumes
        if (!forceRefresh && cached != null && now - cachedVolumesAtMs < VOLUME_CACHE_TTL_MS) {
            return cached
        }
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val result = mutableListOf<StorageVolumeDescriptor>()
        val internalDir = Environment.getExternalStorageDirectory()
        val primaryTreeIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { storageManager?.primaryStorageVolume?.createOpenDocumentTreeIntent() }.getOrNull()
        } else {
            null
        }
        val primaryInitialUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            runCatching { primaryTreeIntent?.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI) }.getOrNull()
        } else {
            null
        }
        val primaryUri = resolveFallbackRootUri("primary", primaryInitialUri)
        result += StorageVolumeDescriptor(
            kind = StorageVolumeKind.INTERNAL,
            label = "Internal Storage",
            path = internalDir?.absolutePath,
            uuid = "primary",
            rootTreeUri = primaryUri,
            openTreeIntent = primaryTreeIntent,
        )

        val seenPaths = HashSet<String>()
        val seenUuids = HashSet<String>()
        internalDir?.absolutePath?.let { seenPaths.add(it) }
        seenUuids.add("primary")

        if (storageManager != null) {
            val volumes = runCatching { storageManager.storageVolumes }.getOrDefault(emptyList())
            volumes.forEachIndexed { idx, volume ->
                if (!volume.isRemovable) return@forEachIndexed
                val state = runCatching { volume.state }.getOrNull()
                if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    return@forEachIndexed
                }
                val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { volume.directory }.getOrNull()
                } else {
                    runCatching {
                        val m = volume.javaClass.getMethod("getPathFile")
                        m.invoke(volume) as? File
                    }.getOrNull()
                }
                val mediaStoreName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { volume.mediaStoreVolumeName }.getOrNull()
                } else {
                    null
                }
                val rawUuid = runCatching { volume.uuid }.getOrNull()
                val effectiveUuid = resolveSafeVolumeUuid(rawUuid, mediaStoreName, dir?.name, idx)
                if (dir != null) seenPaths.add(dir.absolutePath)
                seenUuids.add(effectiveUuid.lowercase(Locale.ROOT))

                val desc = runCatching { volume.getDescription(context) }.getOrNull().orEmpty()
                val lowerDesc = desc.lowercase(Locale.ROOT)
                val kind = if ("usb" in lowerDesc || "otg" in lowerDesc || "flash" in lowerDesc || rawUuid == null) {
                    StorageVolumeKind.USB_OTG
                } else {
                    StorageVolumeKind.MICRO_SD
                }
                val volIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { volume.createOpenDocumentTreeIntent() }.getOrNull()
                } else {
                    null
                }
                val extractedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    runCatching { volIntent?.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI) }.getOrNull()
                } else {
                    null
                }
                val treeUri = resolveFallbackRootUri(rawUuid ?: mediaStoreName, extractedUri)
                result += StorageVolumeDescriptor(
                    kind = kind,
                    label = desc.ifBlank {
                        if (kind == StorageVolumeKind.USB_OTG) "USB Storage" else "MicroSD ($effectiveUuid)"
                    },
                    path = dir?.absolutePath,
                    uuid = effectiveUuid,
                    rootTreeUri = treeUri,
                    openTreeIntent = volIntent,
                )
            }
        }

        // Also scan /storage/* mount points for direct All-Files access on USB/SD
        runCatching {
            File("/storage").listFiles()?.forEach { f ->
                if (!f.isDirectory || f.name in setOf("self", "emulated")) return@forEach
                val abs = f.absolutePath
                if (seenPaths.add(abs) && f.canRead()) {
                    val isUsb = f.name.lowercase(Locale.ROOT).contains("usb")
                    val treeUri = resolveFallbackRootUri(f.name, null)
                    result += StorageVolumeDescriptor(
                        kind = if (isUsb) StorageVolumeKind.USB_OTG else StorageVolumeKind.MICRO_SD,
                        label = f.name,
                        path = abs,
                        uuid = f.name,
                        rootTreeUri = treeUri,
                    )
                }
            }
        }
        cachedVolumes = result
        cachedVolumesAtMs = now
        return result
    }

    fun findUnreachableFolderPrefixes(
        context: Context,
        configuredFolders: Iterable<String>,
    ): List<UnreachableFolderScope> {
        val unreachable = ArrayList<UnreachableFolderScope>()
        for (folderStr in configuredFolders) {
            val uri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (uri.scheme == "file" || uri.scheme == null) {
                val path = uri.path ?: folderStr
                val dir = File(path)
                if (!dir.isDirectory || !dir.canRead()) {
                    unreachable += UnreachableFolderScope(
                        rawFolderUri = folderStr,
                        filePathPrefix = path.trimEnd('/', '\\'),
                    )
                }
            } else if (uri.scheme == "content") {
                val rootDoc = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
                val accessible = rootDoc != null &&
                    runCatching { rootDoc.exists() && rootDoc.isDirectory }.getOrDefault(false)
                if (!accessible) {
                    val treeId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
                    unreachable += UnreachableFolderScope(
                        rawFolderUri = folderStr,
                        safTreePrefix = folderStr.substringBefore('?').trimEnd('/'),
                        safTreeDocIdPrefix = treeId,
                    )
                }
            }
        }
        return unreachable
    }

    fun isUriUnderUnreachableFolder(
        uriString: String,
        unreachableFolders: List<UnreachableFolderScope>,
    ): Boolean {
        if (unreachableFolders.isEmpty() || uriString.isBlank()) return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
        val scheme = uri?.scheme ?: when {
            uriString.startsWith("file://", ignoreCase = true) -> "file"
            uriString.startsWith("content://", ignoreCase = true) -> "content"
            else -> null
        }
        if (scheme == "file" || (scheme == null && uriString.startsWith("/"))) {
            val rawPath = uri?.path ?: uriString.removePrefix("file://")
            val path = rawPath.replace('\\', '/')
            return unreachableFolders.any { scope ->
                val prefix = scope.filePathPrefix?.replace('\\', '/') ?: return@any false
                path.equals(prefix, ignoreCase = true) || path.startsWith("$prefix/", ignoreCase = true)
            }
        }
        if (scheme == "content") {
            val docId = uri?.let { runCatching { DocumentsContract.getDocumentId(it) }.getOrNull() }
            val cleanUri = uriString.substringBefore('?')
            return unreachableFolders.any { scope ->
                val treePrefix = scope.safTreePrefix
                if (!treePrefix.isNullOrBlank() && cleanUri.startsWith(treePrefix, ignoreCase = true)) {
                    return@any true
                }
                val treeDocId = scope.safTreeDocIdPrefix
                if (!treeDocId.isNullOrBlank() && !docId.isNullOrBlank()) {
                    val rootPrefix = if (treeDocId.endsWith(':')) treeDocId else "$treeDocId/"
                    docId.equals(treeDocId, ignoreCase = true) || docId.startsWith(rootPrefix, ignoreCase = true)
                } else {
                    false
                }
            }
        }
        return false
    }
}
