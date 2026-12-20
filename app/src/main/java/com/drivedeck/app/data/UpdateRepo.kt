package com.drivedeck.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tag: String,
    val versionName: String,
    val build: Int,
    val apkUrl: String,
    val apkName: String,
    val sizeBytes: Long,
    val pageUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class Downloaded(val release: ReleaseInfo, val file: File) : UpdateState
    data class Failed(val reason: Reason) : UpdateState
    enum class Reason { OFFLINE, NOT_REACHABLE, NO_APK, DOWNLOAD }
}

/**
 * Optional update check against this app's GitHub Releases. Nothing is downloaded
 * or installed without the user confirming, and Android's installer asks again.
 */
object UpdateRepo {
    const val REPO = "itzAbrar93/DriveDeck"
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state

    /** "v1.1.0-build1012" → ("1.1.0", 1012). Unknown formats return build 0. */
    fun parseTag(tag: String): Pair<String, Int> {
        val m = Regex("""^v?(\d+(?:\.\d+)*)(?:-build(\d+))?""").find(tag.trim())
            ?: return tag to 0
        return m.groupValues[1] to (m.groupValues[2].toIntOrNull() ?: 0)
    }

    /** Positive when (nameA, buildA) is newer than (nameB, buildB). */
    fun compare(nameA: String, buildA: Int, nameB: String, buildB: Int): Int {
        val a = nameA.split('.').map { it.toIntOrNull() ?: 0 }
        val b = nameB.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d
        }
        return buildA - buildB
    }

    suspend fun check(installedName: String, installedCode: Int) = withContext(Dispatchers.IO) {
        _state.value = UpdateState.Checking
        _state.value = try {
            val conn = (URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                // 404 also covers a private repository, which the app cannot read without a token.
                return@withContext run { _state.value = UpdateState.Failed(UpdateState.Reason.NOT_REACHABLE) }
            }
            val j = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            conn.disconnect()
            val tag = j.getString("tag_name")
            val (name, build) = parseTag(tag)
            val assets = j.getJSONArray("assets")
            var apk: JSONObject? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) { apk = a; break }
            }
            when {
                apk == null -> UpdateState.Failed(UpdateState.Reason.NO_APK)
                compare(name, build, installedName, installedCode) <= 0 -> UpdateState.UpToDate
                else -> UpdateState.Available(ReleaseInfo(
                    tag = tag, versionName = name, build = build,
                    apkUrl = apk.getString("browser_download_url"), apkName = apk.getString("name"),
                    sizeBytes = apk.optLong("size"), pageUrl = j.optString("html_url"),
                ))
            }
        } catch (_: java.io.IOException) {
            UpdateState.Failed(UpdateState.Reason.OFFLINE)
        } catch (_: Exception) {
            UpdateState.Failed(UpdateState.Reason.NOT_REACHABLE)
        }
    }

    /** Only after the user confirmed in the UI. */
    suspend fun download(ctx: Context, r: ReleaseInfo) = withContext(Dispatchers.IO) {
        try {
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val out = File(dir, "Shalaby-update.apk")
            val conn = URL(r.apkUrl).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = true
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: r.sizeBytes
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024); var done = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        output.write(buf, 0, n); done += n
                        if (total > 0) _state.value = UpdateState.Downloading(r, done.toFloat() / total)
                    }
                }
            }
            conn.disconnect()
            _state.value = UpdateState.Downloaded(r, out)
        } catch (_: Exception) {
            _state.value = UpdateState.Failed(UpdateState.Reason.DOWNLOAD)
        }
    }

    /** Hands the APK to Android's package installer, which shows its own confirmation. */
    fun install(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun reset() { _state.value = UpdateState.Idle }
}
