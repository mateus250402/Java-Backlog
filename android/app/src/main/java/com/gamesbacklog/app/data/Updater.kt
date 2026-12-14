package com.gamesbacklog.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.gamesbacklog.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppRelease(
    val versionCode: Int,
    val versionName: String,
    val tag: String,
    /** O que muda desde a versão instalada, mais recente primeiro. */
    val notes: List<String> = emptyList(),
) {
    val apkUrl get() = "$BASE/$tag/games-backlog.apk"

    companion object {
        const val BASE = "https://github.com/mateus250402/Java-Backlog/releases/download"
    }
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float?) : UpdateState
    data class Ready(val release: AppRelease, val file: File) : UpdateState
    data class Failed(val message: String, val release: AppRelease?) : UpdateState
}

/**
 * Checks the GitHub release (version.json published by CI next to the APK), downloads the new APK
 * and hands it to the Android installer. Same signing key, so the update installs over and keeps data.
 */
class Updater(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Hidden for this session after "Agora não"; the check on the next app start asks again. */
    val dismissed = MutableStateFlow(false)

    private var job: Job? = null
    private var checkedOnStart = false

    private val prefs = context.getSharedPreferences("updater", Context.MODE_PRIVATE)

    /** Novidades da versão recém-instalada, mostradas uma vez depois de atualizar pelo app. */
    val whatsNew = MutableStateFlow<List<String>?>(null)

    init {
        val pending = prefs.getInt(PENDING_CODE, 0)
        if (pending in 1..BuildConfig.VERSION_CODE) {
            val notes = prefs.getString(PENDING_NOTES, "").orEmpty().split("\n").filter { it.isNotBlank() }
            if (notes.isNotEmpty()) whatsNew.value = notes
            prefs.edit().remove(PENDING_CODE).remove(PENDING_NOTES).apply()
        }
    }

    fun dismissWhatsNew() {
        whatsNew.value = null
    }

    val currentVersionCode get() = BuildConfig.VERSION_CODE
    val currentVersionName: String get() = BuildConfig.VERSION_NAME

    fun checkOnStart() {
        if (checkedOnStart) return
        checkedOnStart = true
        check(silent = true)
    }

    fun check(silent: Boolean = false) {
        if (job?.isActive == true) return
        dismissed.value = false
        job = scope.launch {
            _state.value = UpdateState.Checking
            _state.value = runCatching { findNewer() }.fold(
                onSuccess = { it?.let { r -> UpdateState.Available(r) } ?: UpdateState.UpToDate },
                onFailure = { if (silent) UpdateState.Idle else UpdateState.Failed("Não foi possível verificar. Confira a internet.", null) },
            )
        }
    }

    fun download(release: AppRelease) {
        if (job?.isActive == true) return
        prefs.edit()
            .putInt(PENDING_CODE, release.versionCode)
            .putString(PENDING_NOTES, release.notes.joinToString("\n"))
            .apply()
        job = scope.launch {
            _state.value = UpdateState.Downloading(release, null)
            _state.value = runCatching { fetchApk(release) }.fold(
                onSuccess = { UpdateState.Ready(release, it) },
                onFailure = { UpdateState.Failed("Falha no download. Tente de novo.", release) },
            )
        }
    }

    fun dismiss() {
        dismissed.value = true
    }

    /** True when Android still needs "Permitir desta fonte" for this app; opens that screen. */
    fun needsInstallPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(from: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        from.startActivity(intent)
    }

    fun install(from: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        from.startActivity(intent)
    }

    private suspend fun findNewer(): AppRelease? = withContext(Dispatchers.IO) {
        // Preview builds also look at the preview channel; whichever is newer wins.
        val tags = listOf("android-latest") + listOfNotNull(BuildConfig.UPDATE_CHANNEL.takeIf { it != "android-latest" })
        val releases = tags.mapNotNull { tag -> runCatching { fetchVersion(tag) }.getOrNull() }
        if (releases.isEmpty()) error("no release reachable")
        releases.filter { it.versionCode > currentVersionCode }.maxByOrNull { it.versionCode }
    }

    private fun fetchVersion(tag: String): AppRelease {
        val json = JSONObject(open("${AppRelease.BASE}/$tag/version.json").use { it.inputStream.bufferedReader().readText() })
        // "changes" traz as notas de cada versão; juntamos as de todas que o usuário ainda não tem.
        val changes = json.optJSONArray("changes")
        val notes = buildList {
            if (changes != null) for (i in 0 until changes.length()) {
                val entry = changes.optJSONObject(i) ?: continue
                if (entry.optInt("versionCode") <= currentVersionCode) continue
                val lines = entry.optJSONArray("notes") ?: continue
                for (j in 0 until lines.length()) lines.optString(j).takeIf { it.isNotBlank() }?.let(::add)
            }
        }.distinct()
        return AppRelease(json.getInt("versionCode"), json.optString("versionName"), tag, notes)
    }

    private fun fetchApk(release: AppRelease): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "games-backlog-${release.versionCode}.apk")
        open(release.apkUrl).use { conn ->
            val total = conn.contentLengthLong.takeIf { it > 0 }
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read = 0L
                    var lastEmit = 0L
                    while (scope.isActive) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        read += n
                        if (total != null && read - lastEmit > 256 * 1024) {
                            lastEmit = read
                            _state.value = UpdateState.Downloading(release, read.toFloat() / total)
                        }
                    }
                    if (total != null && read != total) error("incomplete download")
                }
            }
        }
        // Make sure it really is our app at the expected version before handing it to the installer.
        val info = context.packageManager.getPackageArchiveInfo(file.path, 0)
        val code = info?.let { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.longVersionCode.toInt() else @Suppress("DEPRECATION") it.versionCode }
        if (info?.packageName != context.packageName || code == null || code <= currentVersionCode) {
            file.delete()
            error("unexpected apk")
        }
        return file
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 30_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("Cache-Control", "no-cache")
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            error("HTTP ${conn.responseCode}")
        }
        return conn
    }
}

private const val PENDING_CODE = "pending_version_code"
private const val PENDING_NOTES = "pending_notes"

private inline fun <T> HttpURLConnection.use(block: (HttpURLConnection) -> T): T =
    try { block(this) } finally { disconnect() }
