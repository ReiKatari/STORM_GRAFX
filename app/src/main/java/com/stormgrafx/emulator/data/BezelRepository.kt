package com.stormgrafx.emulator.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import com.stormgrafx.emulator.StormGrafxApplication
import com.stormgrafx.emulator.model.ConsoleSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

@Serializable
data class BezelCutoutRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

@Serializable
data class ImageBezelDef(
    val id: String,
    val system: String,
    val variantStyle: String,
    val title: String,
    val assetFile: String,
    val portraitAssetFile: String = "",
    val cutLeft: Int,
    val cutTop: Int,
    val cutRight: Int,
    val cutBottom: Int,
    val canvasW: Int,
    val canvasH: Int,
    val accentHex: String = "#38BDF8",
    val portraitCutLeft: Int = 0,
    val portraitCutTop: Int = 0,
    val portraitCutRight: Int = 0,
    val portraitCutBottom: Int = 0,
    val portraitCanvasW: Int = 1080,
    val portraitCanvasH: Int = 2400,
    val cutoutLeft: Float? = null,
    val cutoutTop: Float? = null,
    val cutoutRight: Float? = null,
    val cutoutBottom: Float? = null,
    val portraitCutoutLeft: Float? = null,
    val portraitCutoutTop: Float? = null,
    val portraitCutoutRight: Float? = null,
    val portraitCutoutBottom: Float? = null,
    val cutout: BezelCutoutRect? = null,
    @Transient val isCustom: Boolean = false,
) {
    val key: String
        get() = if (isCustom) "custom_bezel:$id" else "bezel:$id"
}

@Serializable
private data class CustomBezelSidecar(
    val id: String,
    val title: String,
    val imageFile: String,
    val cutLeft: Int,
    val cutTop: Int,
    val cutRight: Int,
    val cutBottom: Int,
    val canvasW: Int,
    val canvasH: Int,
    val imageLastModified: Long = 0L,
)

object BezelRepository {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private const val CATALOG_ASSET_PATH = "bezels/bezels_catalog.json"
    private const val MANIFEST_ASSET_PATH = "bezels/bezel_manifest.json"

    @Volatile
    private var catalogCache: List<ImageBezelDef>? = null

    private val bitmapCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
    }

    private val thumbCache = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
    }

    fun isImageBezelKey(key: String?): Boolean =
        !key.isNullOrBlank() && (key.startsWith("bezel:") || key.startsWith("custom_bezel:"))

    fun getCustomBezelsDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "bezels")

    private fun parseManifestCutouts(context: Context): Map<String, JSONObject> = runCatching {
        val raw = context.assets.open(MANIFEST_ASSET_PATH).bufferedReader().use { it.readText() }
        val arr = JSONObject(raw).optJSONArray("bezels") ?: return@runCatching emptyMap()
        val out = HashMap<String, JSONObject>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isNotEmpty()) out[id.lowercase()] = obj
        }
        out
    }.getOrDefault(emptyMap())

    fun loadCatalog(context: Context): List<ImageBezelDef> {
        catalogCache?.let { return it }
        val manifestById = parseManifestCutouts(context)
        val parsed = runCatching {
            context.assets.open(CATALOG_ASSET_PATH).bufferedReader().use { reader ->
                json.decodeFromString<List<ImageBezelDef>>(reader.readText())
            }.map { item ->
                val mObj = manifestById[item.id.lowercase()]
                val mCutObj = mObj?.optJSONObject("cutout")
                val cL = item.cutout?.left ?: (mCutObj?.optDouble("left")?.toFloat()) ?: item.cutoutLeft ?: mObj?.optDouble("cutoutLeft")?.toFloat()
                val cT = item.cutout?.top ?: (mCutObj?.optDouble("top")?.toFloat()) ?: item.cutoutTop ?: mObj?.optDouble("cutoutTop")?.toFloat()
                val cR = item.cutout?.right ?: (mCutObj?.optDouble("right")?.toFloat()) ?: item.cutoutRight ?: mObj?.optDouble("cutoutRight")?.toFloat()
                val cB = item.cutout?.bottom ?: (mCutObj?.optDouble("bottom")?.toFloat()) ?: item.cutoutBottom ?: mObj?.optDouble("cutoutBottom")?.toFloat()
                val pL = item.portraitCutoutLeft ?: mObj?.optDouble("portraitCutoutLeft")?.toFloat()
                val pT = item.portraitCutoutTop ?: mObj?.optDouble("portraitCutoutTop")?.toFloat()
                val pR = item.portraitCutoutRight ?: mObj?.optDouble("portraitCutoutRight")?.toFloat()
                val pB = item.portraitCutoutBottom ?: mObj?.optDouble("portraitCutoutBottom")?.toFloat()
                val cw = item.canvasW.coerceAtLeast(1)
                val ch = item.canvasH.coerceAtLeast(1)
                val pw = item.portraitCanvasW.coerceAtLeast(1)
                val ph = item.portraitCanvasH.coerceAtLeast(1)
                item.copy(
                    cutLeft = if (cL != null && cL.isFinite() && cL in 0.01f..0.48f) (cL * cw).roundToInt() else item.cutLeft,
                    cutTop = if (cT != null && cT.isFinite() && cT in 0.0f..0.45f) (cT * ch).roundToInt() else item.cutTop,
                    cutRight = if (cR != null && cR.isFinite() && cR in 0.52f..0.99f) (cR * cw).roundToInt() else item.cutRight,
                    cutBottom = if (cB != null && cB.isFinite() && cB in 0.55f..1.0f) (cB * ch).roundToInt() else item.cutBottom,
                    portraitCutLeft = if (item.portraitCutLeft > 0) item.portraitCutLeft else if (pL != null && pL.isFinite()) (pL * pw).roundToInt() else 0,
                    portraitCutTop = if (item.portraitCutTop > 0) item.portraitCutTop else if (pT != null && pT.isFinite()) (pT * ph).roundToInt() else 0,
                    portraitCutRight = if (item.portraitCutRight > 0) item.portraitCutRight else if (pR != null && pR.isFinite()) (pR * pw).roundToInt() else 0,
                    portraitCutBottom = if (item.portraitCutBottom > 0) item.portraitCutBottom else if (pB != null && pB.isFinite()) (pB * ph).roundToInt() else 0,
                )
            }
        }.getOrDefault(emptyList())
        catalogCache = parsed
        return parsed
    }

    fun listCustomBezels(context: Context): List<ImageBezelDef> {
        val dir = getCustomBezelsDir(context)
        val allFiles = dir.listFiles()?.filter { it.isFile }.orEmpty()
        if (allFiles.isEmpty()) return emptyList()

        val result = mutableListOf<ImageBezelDef>()
        val claimedImages = HashSet<String>()

        // 1. RetroArch .cfg overlays referencing image files in custom_bezels/
        allFiles.filter { it.extension.equals("cfg", ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
            .forEach { cfgFile ->
                val resolved = resolveCfgBezel(dir, cfgFile)
                if (resolved != null) {
                    claimedImages.add(File(resolved.assetFile).name.lowercase())
                    result.add(resolved)
                }
            }

        // 2. Standalone .png / .webp / .jpg bezel images
        allFiles.filter {
            it.extension.lowercase() in setOf("png", "webp", "jpg", "jpeg") &&
                !claimedImages.contains(it.name.lowercase())
        }
            .sortedBy { it.name.lowercase() }
            .forEach { imgFile ->
                buildCustomBezelFromImage(dir, imgFile, idOverride = imgFile.nameWithoutExtension, titleOverride = null)?.let {
                    result.add(it)
                }
            }

        return result
    }

    fun forSystem(
        system: ConsoleSystem,
        context: Context = StormGrafxApplication.instance,
    ): List<ImageBezelDef> {
        val catalog = loadCatalog(context)
        val exactMatches = catalog.filter { it.system.equals(system.name, ignoreCase = true) }
        val custom = listCustomBezels(context)
        if (exactMatches.isNotEmpty()) {
            return exactMatches + custom
        }
        val linkedMatches = catalog.filter { bezel ->
            ConsoleSystem.entries.firstOrNull { it.name.equals(bezel.system, ignoreCase = true) }?.matchesLinkedGroup(system) == true
        }
        val universal = catalog.filter { it.system.equals("ALL", ignoreCase = true) }
        return linkedMatches + universal + custom
    }

    fun findByKey(
        key: String?,
        context: Context = StormGrafxApplication.instance,
    ): ImageBezelDef? {
        val nonNullKey = key?.takeIf { isImageBezelKey(it) } ?: return null
        return if (nonNullKey.startsWith("custom_bezel:")) {
            val id = nonNullKey.removePrefix("custom_bezel:")
            listCustomBezels(context).firstOrNull { it.id.equals(id, ignoreCase = true) }
        } else {
            val id = nonNullKey.removePrefix("bezel:")
            val catalog = loadCatalog(context)
            catalog.firstOrNull { it.id.equals(id, ignoreCase = true) }
                ?: catalog.firstOrNull { it.id.endsWith("__$id", ignoreCase = true) }
        }
    }

    private fun openBezelAsset(context: Context, assetPath: String): InputStream? {
        val norm = assetPath.trim().removePrefix("./").trimStart('/')
        if (norm.isEmpty()) return null
        runCatching { return context.assets.open(norm) }
        if (!norm.startsWith("bezels/", ignoreCase = true)) {
            runCatching { return context.assets.open("bezels/$norm") }
        }
        return null
    }

    private fun derivePortraitAssetPath(def: ImageBezelDef): String {
        if (def.portraitAssetFile.isNotBlank()) return def.portraitAssetFile
        if (def.isCustom || def.assetFile.isBlank()) return ""
        val dotIdx = def.assetFile.lastIndexOf('.')
        return if (dotIdx > 0) {
            "${def.assetFile.substring(0, dotIdx)}_portrait${def.assetFile.substring(dotIdx)}"
        } else {
            ""
        }
    }

    fun loadBezelBitmapForOrientation(context: Context, keyOrStorageId: String, isPortrait: Boolean): Bitmap? {
        if (isPortrait) {
            val def = findByKey(keyOrStorageId, context)
            val pFile = if (def != null) derivePortraitAssetPath(def) else ""
            if (pFile.isNotBlank()) {
                val ck = "port_${keyOrStorageId}"
                bitmapCache.get(ck)?.takeIf { !it.isRecycled }?.let { return it }
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = false
                }
                val bmp = runCatching {
                    openBezelAsset(context, pFile)?.use { BitmapFactory.decodeStream(it, null, opts) }
                }.getOrNull()
                if (bmp != null) {
                    bitmapCache.put(ck, bmp)
                    return bmp
                }
            }
        }
        return loadBezelBitmap(context, keyOrStorageId)
    }

    fun loadBezelBitmap(context: Context, key: String?): Bitmap? {
        val cacheKey = key?.takeIf { isImageBezelKey(it) } ?: return null
        bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return it }
        val def = findByKey(cacheKey, context) ?: return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = false
        }
        val bmp = runCatching {
            if (def.isCustom) {
                FileInputStream(File(def.assetFile)).use { BitmapFactory.decodeStream(it, null, opts) }
            } else {
                openBezelAsset(context, def.assetFile)?.use { BitmapFactory.decodeStream(it, null, opts) }
            }
        }.getOrNull() ?: return null
        bitmapCache.put(cacheKey, bmp)
        return bmp
    }

    fun loadBezelThumbnail(context: Context, key: String?, maxWidth: Int = 360): Bitmap? {
        val nonNullKey = key?.takeIf { isImageBezelKey(it) } ?: return null
        val tKey = "$nonNullKey@$maxWidth"
        thumbCache.get(tKey)?.takeIf { !it.isRecycled }?.let { return it }
        val def = findByKey(nonNullKey, context) ?: return null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            if (def.isCustom) {
                FileInputStream(File(def.assetFile)).use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            } else {
                openBezelAsset(context, def.assetFile)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            }
        }
        val srcW = boundsOpts.outWidth.coerceAtLeast(1)
        var sample = 1
        while (srcW / (sample * 2) >= maxWidth) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = runCatching {
            if (def.isCustom) {
                FileInputStream(File(def.assetFile)).use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            } else {
                openBezelAsset(context, def.assetFile)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            }
        }.getOrNull() ?: return null
        thumbCache.put(tKey, bmp)
        return bmp
    }

    suspend fun importCustomBezel(
        context: Context,
        uri: Uri,
        displayName: String?,
    ): ImageBezelDef? = importCustomBezels(context, listOf(uri to displayName))

    suspend fun importCustomBezels(
        context: Context,
        items: List<Pair<Uri, String?>>,
    ): ImageBezelDef? = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext null
        val dir = getCustomBezelsDir(context)
        val copiedFiles = mutableListOf<File>()

        for ((uri, displayName) in items) {
            val rawName = displayName?.takeIf { it.isNotBlank() }
                ?: (uri.lastPathSegment?.substringAfterLast('/') ?: "custom_bezel.png")
            val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val ext = safeName.substringAfterLast('.', "").lowercase()
            if (ext !in setOf("png", "webp", "jpg", "jpeg", "cfg")) continue

            val outFile = File(dir, safeName)
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { inp ->
                    FileOutputStream(outFile).use { out -> inp.copyTo(out) }
                    true
                } ?: false
            }.getOrDefault(false)
            if (copied) {
                copiedFiles.add(outFile)
            }
        }

        if (copiedFiles.isEmpty()) return@withContext null

        var lastDef: ImageBezelDef? = null
        val cfgFile = copiedFiles.firstOrNull { it.extension.equals("cfg", ignoreCase = true) }
        if (cfgFile != null) {
            lastDef = resolveCfgBezel(dir, cfgFile, forceRescan = true)
        }
        if (lastDef == null) {
            val imgFile = copiedFiles.firstOrNull {
                it.extension.lowercase() in setOf("png", "webp", "jpg", "jpeg")
            }
            if (imgFile != null) {
                lastDef = buildCustomBezelFromImage(
                    dir = dir,
                    imgFile = imgFile,
                    idOverride = imgFile.nameWithoutExtension,
                    titleOverride = null,
                    forceRescan = true,
                )
            }
        }
        if (lastDef != null) {
            evictCache(lastDef.key)
        }
        lastDef
    }

    private fun evictCache(key: String) {
        bitmapCache.remove(key)
        thumbCache.remove("$key@360")
        thumbCache.remove("$key@320")
    }

    private fun resolveCfgBezel(
        dir: File,
        cfgFile: File,
        forceRescan: Boolean = false,
    ): ImageBezelDef? {
        val text = runCatching { cfgFile.readText() }.getOrNull() ?: return null
        val overlayMatch = Regex("""overlay0_overlay\s*=\s*"?([^"\r\n]+)"?""", RegexOption.IGNORE_CASE).find(text)
        val rawOverlayRef = overlayMatch?.groupValues?.getOrNull(1)?.trim()?.replace('\\', '/')
        val refName = rawOverlayRef?.substringAfterLast('/')?.trim()

        val candidates = buildList {
            if (!refName.isNullOrBlank()) {
                add(File(dir, refName))
                add(File(dir, refName.replace(Regex("[^A-Za-z0-9._-]"), "_")))
            }
            val stem = cfgFile.nameWithoutExtension
            add(File(dir, "$stem.png"))
            add(File(dir, "$stem.webp"))
            add(File(dir, "$stem.jpg"))
        }
        val imgFile = candidates.firstOrNull { it.isFile } ?: return null
        val prettyTitle = cfgFile.nameWithoutExtension.replace('_', ' ').replace('-', ' ').trim()
            .ifBlank { imgFile.nameWithoutExtension }

        // Optional RetroArch normalized overlay0_rect = "x,y,w,h" or custom_viewport_*
        val baseDef = buildCustomBezelFromImage(
            dir = dir,
            imgFile = imgFile,
            idOverride = cfgFile.nameWithoutExtension,
            titleOverride = prettyTitle,
            forceRescan = forceRescan,
        ) ?: return null

        val vpX = parseCfgFloat(text, "custom_viewport_x")
        val vpY = parseCfgFloat(text, "custom_viewport_y")
        val vpW = parseCfgFloat(text, "custom_viewport_width")
        val vpH = parseCfgFloat(text, "custom_viewport_height")
        if (vpX != null && vpY != null && vpW != null && vpH != null && vpW > 16f && vpH > 16f) {
            val l = vpX.roundToInt().coerceIn(0, baseDef.canvasW - 2)
            val t = vpY.roundToInt().coerceIn(0, baseDef.canvasH - 2)
            val r = (vpX + vpW).roundToInt().coerceIn(l + 1, baseDef.canvasW)
            val b = (vpY + vpH).roundToInt().coerceIn(t + 1, baseDef.canvasH)
            return baseDef.copy(cutLeft = l, cutTop = t, cutRight = r, cutBottom = b)
        }
        return baseDef
    }

    private fun parseCfgFloat(cfgText: String, key: String): Float? {
        val m = Regex("""$key\s*=\s*"?([0-9.+-]+)"?""", RegexOption.IGNORE_CASE).find(cfgText)
        return m?.groupValues?.getOrNull(1)?.toFloatOrNull()
    }

    private fun buildCustomBezelFromImage(
        dir: File,
        imgFile: File,
        idOverride: String,
        titleOverride: String?,
        forceRescan: Boolean = false,
    ): ImageBezelDef? {
        val sidecarFile = File(dir, "${imgFile.name}.bezel.json")
        val lastMod = imgFile.lastModified()
        if (!forceRescan && sidecarFile.isFile) {
            val cached = runCatching {
                json.decodeFromString<CustomBezelSidecar>(sidecarFile.readText())
            }.getOrNull()
            if (cached != null && cached.imageLastModified == lastMod && cached.canvasW > 0 && cached.canvasH > 0) {
                return ImageBezelDef(
                    id = idOverride,
                    system = "ALL",
                    variantStyle = "custom",
                    title = titleOverride ?: cached.title,
                    assetFile = imgFile.absolutePath,
                    cutLeft = cached.cutLeft,
                    cutTop = cached.cutTop,
                    cutRight = cached.cutRight,
                    cutBottom = cached.cutBottom,
                    canvasW = cached.canvasW,
                    canvasH = cached.canvasH,
                    accentHex = "#38BDF8",
                    isCustom = true,
                )
            }
        }

        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bmp = runCatching {
            FileInputStream(imgFile).use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull() ?: return null

        val w = bmp.width.coerceAtLeast(16)
        val h = bmp.height.coerceAtLeast(16)
        val cutout = detectTransparentCutout(bmp)
        bmp.recycle()

        val title = titleOverride ?: imgFile.nameWithoutExtension.replace('_', ' ').replace('-', ' ').trim()
            .ifBlank { imgFile.name }

        val sidecar = CustomBezelSidecar(
            id = idOverride,
            title = title,
            imageFile = imgFile.name,
            cutLeft = cutout[0],
            cutTop = cutout[1],
            cutRight = cutout[2],
            cutBottom = cutout[3],
            canvasW = w,
            canvasH = h,
            imageLastModified = lastMod,
        )
        runCatching { sidecarFile.writeText(json.encodeToString(sidecar)) }

        return ImageBezelDef(
            id = idOverride,
            system = "ALL",
            variantStyle = "custom",
            title = title,
            assetFile = imgFile.absolutePath,
            cutLeft = cutout[0],
            cutTop = cutout[1],
            cutRight = cutout[2],
            cutBottom = cutout[3],
            canvasW = w,
            canvasH = h,
            accentHex = "#38BDF8",
            isCustom = true,
        )
    }

    private fun detectTransparentCutout(bmp: Bitmap): IntArray {
        val w = bmp.width
        val h = bmp.height
        val row = IntArray(w)
        val col = IntArray(h)

        fun scanWithThreshold(alphaCutoff: Int): IntArray? {
            val midY = h / 2
            val midX = w / 2
            val centerAlpha = (bmp.getPixel(midX, midY) ushr 24) and 0xFF
            if (centerAlpha >= alphaCutoff) return null

            val sampleYs = listOf((h * 0.35f).toInt(), midY, (h * 0.65f).toInt()).map { it.coerceIn(0, h - 1) }
            val lefts = mutableListOf<Int>()
            val rights = mutableListOf<Int>()
            for (y in sampleYs) {
                bmp.getPixels(row, 0, w, 0, y, w, 1)
                if (((row[midX] ushr 24) and 0xFF) >= alphaCutoff) continue
                var lx = midX
                while (lx > 0 && ((row[lx - 1] ushr 24) and 0xFF) < alphaCutoff) lx--
                var rx = midX
                while (rx < w - 1 && ((row[rx + 1] ushr 24) and 0xFF) < alphaCutoff) rx++
                lefts.add(lx)
                rights.add(rx + 1)
            }

            val sampleXs = listOf((w * 0.35f).toInt(), midX, (w * 0.65f).toInt()).map { it.coerceIn(0, w - 1) }
            val tops = mutableListOf<Int>()
            val bottoms = mutableListOf<Int>()
            for (x in sampleXs) {
                bmp.getPixels(col, 0, 1, x, 0, 1, h)
                if (((col[midY] ushr 24) and 0xFF) >= alphaCutoff) continue
                var ty = midY
                while (ty > 0 && ((col[ty - 1] ushr 24) and 0xFF) < alphaCutoff) ty--
                var by = midY
                while (by < h - 1 && ((col[by + 1] ushr 24) and 0xFF) < alphaCutoff) by++
                tops.add(ty)
                bottoms.add(by + 1)
            }

            if (lefts.isEmpty() || tops.isEmpty()) return null
            val cl = lefts.sorted()[lefts.size / 2]
            val cr = rights.sorted()[rights.size / 2]
            val ct = tops.sorted()[tops.size / 2]
            val cb = bottoms.sorted()[bottoms.size / 2]
            if (cr - cl < (w * 0.20f) || cb - ct < (h * 0.20f)) return null
            return intArrayOf(cl, ct, cr, cb)
        }

        scanWithThreshold(40)?.let { return it }
        scanWithThreshold(160)?.let { return it }

        val fallbackH = (h * 0.96f).roundToInt().coerceAtLeast(16)
        val fallbackW = (fallbackH * 4f / 3f).roundToInt().coerceIn(16, w)
        val l = ((w - fallbackW) / 2).coerceAtLeast(0)
        val t = ((h - fallbackH) / 2).coerceAtLeast(0)
        return intArrayOf(l, t, (l + fallbackW).coerceAtMost(w), (t + fallbackH).coerceAtMost(h))
    }
}
