package com.stormgrafx.emulator.data

import android.os.Build
import com.stormgrafx.emulator.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import ru.stormgames.grafx.NativeCore
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

abstract class RetroAchievementsClientBase {

    protected val CONNECT_URL = "https://retroachievements.org/dorequest.php"

    protected val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()

    @Volatile
    var currentCoreName: String? = null

    protected val gameIdCache = ConcurrentHashMap<String, Int>()

    protected val boxArtCache = ConcurrentHashMap<String, String>()

    protected val queueLock = Any()

    protected val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .build()
    }

    /**
     * RetroAchievements Section C compliant 3-segment User-Agent:
     * STORM-GRAFX/<version> (Android <release>) <core>/<coreVersion>
     */
    fun buildUserAgent(activeCoreName: String? = currentCoreName): String {
        val cleanVersion = BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")
        @Suppress("UNUSED_PARAMETER") val unused = activeCoreName
        val coreSegment = "storm_core/$cleanVersion"
        return "STORM-GRAFX/$cleanVersion (Android ${Build.VERSION.RELEASE}) $coreSegment"
    }

    fun isLoggedIn(): Boolean =
        GrafxPrefs.isRaEnabled() && GrafxPrefs.getRaUsername().isNotBlank() && GrafxPrefs.getRaToken().isNotBlank()

    fun isHardcore(): Boolean = GrafxPrefs.isRaHardcore()

    fun isLeaderboardPopupsEnabled(): Boolean = GrafxPrefs.isLeaderboardPopupsEnabled()

    fun setLeaderboardPopupsEnabled(enabled: Boolean) {
        GrafxPrefs.setLeaderboardPopupsEnabled(enabled)
    }

    protected data class HttpPostOutcome(
        val reachable: Boolean,
        val httpCode: Int,
        val json: JSONObject?,
    )

    protected fun parseNativeRequest(rawRequest: Array<String>?): Pair<String, String>? {
        if (rawRequest == null || rawRequest.size < 2) return null
        val url = rawRequest[0].ifBlank { CONNECT_URL }
        val postData = rawRequest[1]
        if (postData.isBlank()) return null
        return url to postData
    }

    protected fun executeNativePost(rawRequest: Array<String>?, activeCoreName: String? = currentCoreName): HttpPostOutcome {
        val (url, postData) = parseNativeRequest(rawRequest) ?: return HttpPostOutcome(false, 0, null)
        val req = Request.Builder()
            .url(url)
            .post(postData.toRequestBody(FORM_MEDIA_TYPE))
            .header("User-Agent", buildUserAgent(activeCoreName))
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string() ?: "{}"
                val parsed = runCatching { JSONObject(text) }.getOrNull()
                HttpPostOutcome(resp.isSuccessful, resp.code, parsed)
            }
        }.getOrElse {
            HttpPostOutcome(false, 0, null)
        }
    }

    protected fun enqueuePendingItem(
        kind: String,
        id: Int,
        hardcore: Boolean,
        score: Int,
        hash: String,
    ) {
        synchronized(queueLock) {
            val arr = runCatching { JSONArray(GrafxPrefs.getRaPendingQueueJson()) }.getOrDefault(JSONArray())
            // Avoid exact duplicate queued item
            for (i in 0 until arr.length()) {
                val existing = arr.optJSONObject(i) ?: continue
                if (existing.optString("kind") == kind &&
                    existing.optInt("id") == id &&
                    existing.optBoolean("hardcore") == hardcore &&
                    existing.optInt("score") == score
                ) {
                    return
                }
            }
            arr.put(
                JSONObject().apply {
                    put("kind", kind)
                    put("id", id)
                    put("hardcore", hardcore)
                    put("score", score)
                    put("hash", hash)
                    put("timestamp", System.currentTimeMillis())
                },
            )
            GrafxPrefs.saveRaPendingQueueJson(arr.toString())
        }
    }

    suspend fun verifyRomHasAchievements(raHash: String): Boolean = withContext(Dispatchers.IO) {
        val clean = raHash.trim().lowercase()
        if (clean.length != 32) return@withContext false
        val persisted = GrafxPrefs.getCachedRaGameIds()
        persisted[clean]?.let { return@withContext it > 0 }
        val id = resolveGameId(clean)
        persisted[clean] = id
        GrafxPrefs.saveCachedRaGameIds(persisted)
        id > 0
    }

    fun getCachedProfile(): RaUserProfile {
        val u = GrafxPrefs.getRaUsername()
        val t = GrafxPrefs.getRaToken()
        if (u.isBlank() || t.isBlank()) return RaUserProfile(connected = false)
        return RaUserProfile(
            connected = true,
            username = u,
            points = GrafxPrefs.getRaPoints(),
            softcorePoints = GrafxPrefs.getRaSoftcorePoints(),
            rank = GrafxPrefs.getRaRank(),
            motto = GrafxPrefs.getRaMotto(),
            avatarUrl = "https://media.retroachievements.org/UserPic/${URLEncoder.encode(u, "UTF-8")}.png",
        )
    }

    suspend fun startSession(
        gameId: Int,
        gameHash: String,
        @Suppress("UNUSED_PARAMETER") hardcore: Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val user = GrafxPrefs.getRaUsername()
        val token = GrafxPrefs.getRaToken()
        if (user.isBlank() || token.isBlank() || gameId <= 0) return@withContext false
        val rawReq = NativeCore.raBuildStartSessionRequest(user, token, gameId, gameHash, hardcore)
        val outcome = executeNativePost(rawReq)
        val ok = outcome.reachable && (outcome.json?.optBoolean("Success", false) == true)
        if (ok) {
            flushPendingQueue()
        }
        ok
    }

    protected fun pendingItemFingerprint(item: JSONObject): String =
        "${item.optString("kind", "achievement")}|${item.optInt("id", 0)}|${item.optBoolean("hardcore", false)}|${item.optInt("score", 0)}|${item.optString("hash", "")}|${item.optLong("timestamp", 0L)}"

    suspend fun flushPendingQueue(): Int = withContext(Dispatchers.IO) {
        val user = GrafxPrefs.getRaUsername()
        val token = GrafxPrefs.getRaToken()
        if (user.isBlank() || token.isBlank()) return@withContext 0

        val snapshotItems: List<JSONObject> = synchronized(queueLock) {
            val arr = runCatching { JSONArray(GrafxPrefs.getRaPendingQueueJson()) }.getOrDefault(JSONArray())
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        }
        if (snapshotItems.isEmpty()) return@withContext 0

        val completedFingerprints = HashSet<String>()
        var flushed = 0
        for (item in snapshotItems) {
            val fp = pendingItemFingerprint(item)
            val kind = item.optString("kind", "achievement")
            val id = item.optInt("id", 0)
            val hardcore = item.optBoolean("hardcore", false)
            val score = item.optInt("score", 0)
            val hash = item.optString("hash", "")
            if (id <= 0 || (kind == "leaderboard" && !hardcore)) {
                completedFingerprints.add(fp)
                continue
            }

            val rawReq = when (kind) {
                "leaderboard" -> NativeCore.raBuildLboardRequest(user, token, id, score, hash)
                else -> NativeCore.raBuildAwardRequest(user, token, id, hardcore, hash)
            }

            val outcome = executeNativePost(rawReq)
            val json = outcome.json
            val isSuccess = outcome.reachable && json != null && json.optBoolean("Success", false)
            val errMsg = json?.takeIf { !it.isNull("Error") }?.optString("Error", "").orEmpty()
            val isAlreadyUnlocked = outcome.reachable && json != null &&
                errMsg.contains("already unlocked", ignoreCase = true)
            if (isSuccess || isAlreadyUnlocked) {
                completedFingerprints.add(fp)
                if (isSuccess) flushed++
            }
        }

        if (completedFingerprints.isNotEmpty()) {
            synchronized(queueLock) {
                val currentArr = runCatching { JSONArray(GrafxPrefs.getRaPendingQueueJson()) }.getOrDefault(JSONArray())
                val remaining = JSONArray()
                for (i in 0 until currentArr.length()) {
                    val curItem = currentArr.optJSONObject(i) ?: continue
                    if (!completedFingerprints.contains(pendingItemFingerprint(curItem))) {
                        remaining.put(curItem)
                    }
                }
                GrafxPrefs.saveRaPendingQueueJson(remaining.toString())
            }
        }
        flushed
    }

    suspend fun syncPendingSubmissions(): Int = flushPendingQueue()

    protected fun resolveGameId(raHash: String): Int {
        gameIdCache[raHash]?.let { return it }
        val body = FormBody.Builder()
            .add("r", "gameid")
            .add("m", raHash)
            .build()
        val req = Request.Builder()
            .url(CONNECT_URL)
            .post(body)
            .header("User-Agent", buildUserAgent())
            .build()
        val id = runCatching {
            client.newCall(req).execute().use { resp ->
                JSONObject(resp.body?.string() ?: "{}").optInt("GameID", 0)
            }
        }.getOrDefault(0)
        if (id > 0) gameIdCache[raHash] = id
        return id
    }

    protected fun fetchUnlockIds(user: String, token: String, gameId: Int, hardcore: Boolean): Set<Int> {
        val h = if (hardcore) "1" else "0"
        val body = FormBody.Builder()
            .add("r", "unlocks")
            .add("u", user)
            .add("t", token)
            .add("g", gameId.toString())
            .add("h", h)
            .build()
        val req = Request.Builder()
            .url(CONNECT_URL)
            .post(body)
            .header("User-Agent", buildUserAgent())
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                val obj = JSONObject(resp.body?.string() ?: "{}")
                val arr = obj.optJSONArray("UserUnlocks") ?: return@use emptySet()
                val out = HashSet<Int>(arr.length())
                for (i in 0 until arr.length()) out.add(arr.optInt(i))
                out
            }
        }.getOrDefault(emptySet())
    }
}
