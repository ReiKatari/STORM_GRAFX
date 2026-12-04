package com.stormgrafx.emulator.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import java.io.File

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
)

object RemovableStorageHelper {

    fun listStorageVolumes(context: Context): List<StorageVolumeDescriptor> {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val result = mutableListOf<StorageVolumeDescriptor>()
        val internalDir = Environment.getExternalStorageDirectory()
        val primaryUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val intent = storageManager?.primaryStorageVolume?.createOpenDocumentTreeIntent()
                @Suppress("DEPRECATION")
                intent?.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI)
            }.getOrNull()
        } else {
            DocumentsContract.buildTreeDocumentUri(
                "com.android.externalstorage.documents",
                "primary:",
            )
        }
        result += StorageVolumeDescriptor(
            kind = StorageVolumeKind.INTERNAL,
            label = "Internal Storage",
            path = internalDir?.absolutePath,
            uuid = "primary",
            rootTreeUri = primaryUri,
        )

        val seenPaths = HashSet<String>()
        internalDir?.absolutePath?.let { seenPaths.add(it) }

        if (storageManager != null) {
            for (volume in storageManager.storageVolumes) {
                if (!volume.isRemovable) continue
                val state = volume.state
                if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    continue
                }
                val uuid = volume.uuid ?: continue
                val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    volume.directory
                } else {
                    runCatching {
                        val m = volume.javaClass.getMethod("getPathFile")
                        m.invoke(volume) as? File
                    }.getOrNull()
                }
                if (dir != null) seenPaths.add(dir.absolutePath)
                val desc = runCatching { volume.getDescription(context) }.getOrNull().orEmpty()
                val lowerDesc = desc.lowercase()
                val kind = if ("usb" in lowerDesc || "otg" in lowerDesc || "flash" in lowerDesc) {
                    StorageVolumeKind.USB_OTG
                } else {
                    StorageVolumeKind.MICRO_SD
                }
                val treeUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching {
                        val intent = volume.createOpenDocumentTreeIntent()
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI)
                    }.getOrNull()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching {
                        val intent = volume.createOpenDocumentTreeIntent()
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI)
                    }.getOrNull() ?: DocumentsContract.buildRootUri(
                        "com.android.externalstorage.documents",
                        uuid,
                    )
                } else {
                    DocumentsContract.buildTreeDocumentUri(
                        "com.android.externalstorage.documents",
                        "$uuid:",
                    )
                }
                result += StorageVolumeDescriptor(
                    kind = kind,
                    label = desc.ifBlank { if (kind == StorageVolumeKind.USB_OTG) "USB Storage" else "MicroSD ($uuid)" },
                    path = dir?.absolutePath,
                    uuid = uuid,
                    rootTreeUri = treeUri,
                )
            }
        }

        // Also scan /storage/* mount points for direct All-Files access on USB/SD
        runCatching {
            File("/storage").listFiles()?.forEach { f ->
                if (!f.isDirectory || f.name in setOf("self", "emulated")) return@forEach
                val abs = f.absolutePath
                if (seenPaths.add(abs) && f.canRead()) {
                    val isUsb = f.name.lowercase().contains("usb")
                    val treeUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        null
                    } else {
                        DocumentsContract.buildTreeDocumentUri(
                            "com.android.externalstorage.documents",
                            "${f.name}:",
                        )
                    }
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
        return result
    }
}
