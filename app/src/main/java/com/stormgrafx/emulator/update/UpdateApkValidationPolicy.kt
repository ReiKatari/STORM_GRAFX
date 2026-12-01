package com.stormgrafx.emulator.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest
import java.util.Locale

enum class UpdateDownloadSource(val preferenceValue: String) {
    ASK("ask"),
    GITHUB("github"),
    STORM_GAMES_WORLD("storm_games_world");

    companion object {
        fun fromPreference(value: String?): UpdateDownloadSource = when (value?.trim()?.lowercase(Locale.ROOT)) {
            "github" -> GITHUB
            "storm", "storm_games_world", "sgw" -> STORM_GAMES_WORLD
            else -> ASK
        }
    }
}

data class UpdateApkMetadata(
    val packageName: String,
    val versionCode: Long,
    val versionName: String?,
    val signerDigests: Set<String>,
)

enum class UpdateApkRejectionReason {
    SIZE_MISMATCH,
    PACKAGE_MISMATCH,
    VERSION_CODE_NOT_NEWER,
    SIGNATURE_MISMATCH,
}

object UpdateApkValidationPolicy {
    const val EXPECTED_PACKAGE = "com.stormgrafx.emulator"

    fun verifyCandidateApk(context: Context, apkFile: File, expectedSize: Long): UpdateApkRejectionReason? {
        if (expectedSize > 0L && apkFile.length() != expectedSize) {
            return UpdateApkRejectionReason.SIZE_MISMATCH
        }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val candidateInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } ?: return UpdateApkRejectionReason.PACKAGE_MISMATCH

        val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, flags)
        }

        val candidateMeta = extractMetadata(candidateInfo)
        val installedMeta = extractMetadata(installedInfo)
        if (candidateMeta.packageName != EXPECTED_PACKAGE && candidateMeta.packageName != installedMeta.packageName) {
            return UpdateApkRejectionReason.PACKAGE_MISMATCH
        }
        if (candidateMeta.versionCode <= installedMeta.versionCode) {
            return UpdateApkRejectionReason.VERSION_CODE_NOT_NEWER
        }
        if (installedMeta.signerDigests.isNotEmpty() && candidateMeta.signerDigests.isNotEmpty()) {
            if (candidateMeta.signerDigests.intersect(installedMeta.signerDigests).isEmpty()) {
                return UpdateApkRejectionReason.SIGNATURE_MISMATCH
            }
        }
        return null
    }

    private fun extractMetadata(info: PackageInfo): UpdateApkMetadata {
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val si = info.signingInfo
            if (si == null) emptyList()
            else if (si.hasMultipleSigners()) si.apkContentsSigners.toList() else si.signingCertificateHistory.toList()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.toList().orEmpty()
        }
        val digests = sigs.map { sig ->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
        return UpdateApkMetadata(info.packageName, vCode, info.versionName, digests)
    }
}
