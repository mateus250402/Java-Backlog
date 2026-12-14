package com.gamesbacklog.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gamesbacklog.app.BacklogApp
import com.gamesbacklog.core.Backup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Backup automático: grava o mesmo .json do "Exportar" num destino escolhido pelo usuário (SAF, sem login).
 * - Pasta (OPEN_DOCUMENT_TREE): um arquivo novo por backup, mantendo os últimos [AutoBackupConfig.keep].
 * - Arquivo (CREATE_DOCUMENT): sobrescreve sempre o mesmo arquivo. É o modo que funciona com o Google Drive,
 *   cujo app não deixa escolher pastas pelo seletor do Android (o Drive guarda as versões anteriores).
 */
enum class BackupTarget { NONE, FOLDER, FILE }

data class AutoBackupConfig(
    val target: BackupTarget = BackupTarget.NONE,
    val uri: String = "",
    val label: String = "",
    /** 0 = desligado. */
    val intervalDays: Int = 7,
    val keep: Int = 10,
    val lastAt: Long = 0,
    val lastCount: Int = 0,
    val lastError: String = "",
) {
    val enabled: Boolean get() = target != BackupTarget.NONE && uri.isNotBlank() && intervalDays > 0
}

private val Context.backupStore by preferencesDataStore(name = "auto_backup")

object AutoBackup {
    private const val PERIODIC = "auto-backup"
    private const val ONCE = "auto-backup-now"
    private const val FILE_PREFIX = "games-backlog-auto-"

    private val targetKey = stringPreferencesKey("target")
    private val uriKey = stringPreferencesKey("uri")
    private val labelKey = stringPreferencesKey("label")
    private val intervalKey = intPreferencesKey("interval_days")
    private val keepKey = intPreferencesKey("keep")
    private val lastAtKey = longPreferencesKey("last_at")
    private val lastCountKey = intPreferencesKey("last_count")
    private val lastErrorKey = stringPreferencesKey("last_error")

    fun config(context: Context): Flow<AutoBackupConfig> = context.backupStore.data.map { it.toConfig() }

    private fun Preferences.toConfig() = AutoBackupConfig(
        target = runCatching { BackupTarget.valueOf(this[targetKey] ?: "NONE") }.getOrDefault(BackupTarget.NONE),
        uri = this[uriKey].orEmpty(),
        label = this[labelKey].orEmpty(),
        intervalDays = this[intervalKey] ?: 7,
        keep = this[keepKey] ?: 10,
        lastAt = this[lastAtKey] ?: 0,
        lastCount = this[lastCountKey] ?: 0,
        lastError = this[lastErrorKey].orEmpty(),
    )

    suspend fun setTarget(context: Context, target: BackupTarget, uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(uri, flags)
        val old = config(context).first()
        if (old.uri.isNotBlank() && old.uri != uri.toString()) {
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(old.uri), flags) }
        }
        val label = when (target) {
            BackupTarget.FOLDER -> DocumentFile.fromTreeUri(context, uri)?.name
            else -> DocumentFile.fromSingleUri(context, uri)?.name
        } ?: uri.lastPathSegment.orEmpty()
        context.backupStore.edit {
            it[targetKey] = target.name
            it[uriKey] = uri.toString()
            it[labelKey] = label
            it[lastErrorKey] = ""
        }
        schedule(context)
        runNow(context)
    }

    suspend fun disable(context: Context) {
        val old = config(context).first()
        if (old.uri.isNotBlank()) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(old.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        context.backupStore.edit {
            it[targetKey] = BackupTarget.NONE.name
            it[uriKey] = ""
            it[labelKey] = ""
            it[lastErrorKey] = ""
        }
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
    }

    suspend fun setInterval(context: Context, days: Int) {
        context.backupStore.edit { it[intervalKey] = days }
        schedule(context)
    }

    suspend fun setKeep(context: Context, keep: Int) {
        context.backupStore.edit { it[keepKey] = keep }
    }

    /** Agenda (ou reagenda) o trabalho periódico conforme a configuração atual. */
    suspend fun schedule(context: Context) {
        val cfg = config(context).first()
        val wm = WorkManager.getInstance(context)
        if (!cfg.enabled) {
            wm.cancelUniqueWork(PERIODIC)
            return
        }
        val request = PeriodicWorkRequestBuilder<BackupWorker>(cfg.intervalDays.toLong(), TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun runNow(context: Context) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(ONCE, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<BackupWorker>().build())
    }

    /** Ao abrir o app: garante o agendamento e cobre aparelhos que adiam o trabalho periódico demais. */
    suspend fun onAppStart(context: Context) {
        val cfg = config(context).first()
        if (!cfg.enabled) return
        schedule(context)
        val overdue = System.currentTimeMillis() - cfg.lastAt > TimeUnit.DAYS.toMillis(cfg.intervalDays.toLong()) + TimeUnit.HOURS.toMillis(12)
        if (overdue) runNow(context)
    }

    /** Grava o backup no destino configurado. Devolve o número de jogos salvos. */
    suspend fun perform(context: Context, repo: BacklogRepository): Int {
        val cfg = config(context).first()
        if (cfg.target == BackupTarget.NONE || cfg.uri.isBlank()) return 0
        return try {
            val text = repo.exportBackup()
            val count = Backup.decode(text).games.size
            val uri = Uri.parse(cfg.uri)
            when (cfg.target) {
                BackupTarget.FOLDER -> writeToFolder(context, uri, text, cfg.keep)
                BackupTarget.FILE -> context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
                    ?: error("Não foi possível abrir o arquivo de backup.")
                BackupTarget.NONE -> Unit
            }
            context.backupStore.edit {
                it[lastAtKey] = System.currentTimeMillis()
                it[lastCountKey] = count
                it[lastErrorKey] = ""
            }
            count
        } catch (e: Exception) {
            val message = when (e) {
                is SecurityException -> "Sem acesso ao destino. Escolha a pasta ou o arquivo de novo."
                else -> e.message ?: "Falha ao salvar o backup."
            }
            context.backupStore.edit { it[lastErrorKey] = message }
            throw e
        }
    }

    private fun writeToFolder(context: Context, tree: Uri, text: String, keep: Int) {
        val dir = DocumentFile.fromTreeUri(context, tree) ?: error("Pasta de backup não encontrada.")
        if (!dir.canWrite()) throw SecurityException("no write")
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm"))
        val name = "$FILE_PREFIX$stamp.json"
        dir.findFile(name)?.delete()
        // Alguns provedores acrescentam ".json" sozinhos ao nome; o MIME genérico evita "x.json.json".
        val file = dir.createFile("application/octet-stream", name) ?: error("Não foi possível criar o arquivo na pasta.")
        context.contentResolver.openOutputStream(file.uri, "wt")?.use { it.write(text.toByteArray()) }
            ?: error("Não foi possível gravar o arquivo na pasta.")
        // O nome tem data e hora fixas, então a ordem alfabética é a cronológica.
        dir.listFiles()
            .filter { it.isFile && it.name.orEmpty().startsWith(FILE_PREFIX) }
            .sortedByDescending { it.name }
            .drop(keep.coerceAtLeast(1))
            .forEach { runCatching { DocumentsContract.deleteDocument(context.contentResolver, it.uri) } }
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as BacklogApp
        return try {
            AutoBackup.perform(app, app.repository)
            Result.success()
        } catch (e: SecurityException) {
            Result.failure()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
