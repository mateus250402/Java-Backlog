package com.gamesbacklog.app.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

/** One photo in a game's diary. The image is a copy in filesDir/diary, so it survives the gallery losing it. */
data class GamePhoto(
    val id: Long,
    val gameId: Long,
    val file: File,
    /** When the photo was taken (epoch millis), from EXIF or the gallery; the import time when neither knows. */
    val takenAt: Long,
    val caption: String?,
)

/** No foreign key, like sessions: deleting a game keeps its photos, so "Desfazer" brings them back. */
@Entity(tableName = "game_photos", indices = [Index("game_id")])
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "game_id") val gameId: Long,
    /** File name inside filesDir/diary. */
    val file: String,
    @ColumnInfo(name = "taken_at") val takenAt: Long,
    val caption: String? = null,
) {
    companion object {
        const val CREATE_SQL =
            "CREATE TABLE IF NOT EXISTS `game_photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`game_id` INTEGER NOT NULL, `file` TEXT NOT NULL, `taken_at` INTEGER NOT NULL, `caption` TEXT)"
        const val INDEX_SQL = "CREATE INDEX IF NOT EXISTS `index_game_photos_game_id` ON `game_photos` (`game_id`)"
    }
}

/** "Onde parei": one short note per game, overwritten each time. Optional, never asked per session. */
@Entity(tableName = "game_notes")
data class NoteEntity(
    @PrimaryKey @ColumnInfo(name = "game_id") val gameId: Long,
    val text: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
) {
    companion object {
        const val CREATE_SQL =
            "CREATE TABLE IF NOT EXISTS `game_notes` (`game_id` INTEGER NOT NULL, `text` TEXT NOT NULL, " +
                "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`game_id`))"
    }
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM game_notes WHERE game_id = :gameId")
    fun observeNote(gameId: Long): Flow<NoteEntity?>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun putNote(note: NoteEntity)

    @Query("DELETE FROM game_notes WHERE game_id = :gameId")
    suspend fun clearNote(gameId: Long)

    @Query("SELECT * FROM game_photos WHERE game_id = :gameId ORDER BY taken_at DESC, id DESC")
    fun observeFor(gameId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM game_photos ORDER BY taken_at DESC, id DESC")
    fun observeAll(): Flow<List<PhotoEntity>>

    @Insert
    suspend fun insert(photo: PhotoEntity): Long

    @Query("UPDATE game_photos SET caption = :caption WHERE id = :id")
    suspend fun setCaption(id: Long, caption: String?)

    @Query("DELETE FROM game_photos WHERE id = :id")
    suspend fun delete(id: Long)
}

class DiaryStore(private val context: Context, private val dao: PhotoDao) {
    private val dir: File get() = File(context.filesDir, "diary").apply { mkdirs() }

    fun photos(gameId: Long): Flow<List<GamePhoto>> =
        dao.observeFor(gameId).map { list -> list.map { GamePhoto(it.id, it.gameId, File(dir, it.file), it.takenAt, it.caption) } }

    /** Every photo of every game, newest first (timeline). */
    val allPhotos: Flow<List<GamePhoto>> =
        dao.observeAll().map { list -> list.map { GamePhoto(it.id, it.gameId, File(dir, it.file), it.takenAt, it.caption) } }

    /** Copies the picked images into the diary. Returns how many were added. */
    suspend fun add(gameId: Long, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var added = 0
        for (uri in uris) {
            runCatching {
                val ext = when (context.contentResolver.getType(uri)) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    "image/heic", "image/heif" -> "heic"
                    else -> "jpg"
                }
                val name = "${UUID.randomUUID()}.$ext"
                val target = File(dir, name)
                context.contentResolver.openInputStream(uri)!!.use { input -> target.outputStream().use { input.copyTo(it) } }
                val takenAt = exifDate(target) ?: galleryDate(uri) ?: System.currentTimeMillis()
                dao.insert(PhotoEntity(gameId = gameId, file = name, takenAt = takenAt))
                added++
            }
        }
        added
    }

    fun note(gameId: Long): Flow<NoteEntity?> = dao.observeNote(gameId)

    suspend fun setNote(gameId: Long, text: String) {
        val t = text.trim()
        if (t.isEmpty()) dao.clearNote(gameId) else dao.putNote(NoteEntity(gameId, t, System.currentTimeMillis()))
    }

    suspend fun setCaption(photo: GamePhoto, caption: String) =
        dao.setCaption(photo.id, caption.trim().ifBlank { null })

    /** Removes the entry but keeps the file, so the snackbar can undo; call [purge] once it can't. */
    suspend fun remove(photo: GamePhoto) = dao.delete(photo.id)

    suspend fun restore(photo: GamePhoto) =
        dao.insert(PhotoEntity(photo.id, photo.gameId, photo.file.name, photo.takenAt, photo.caption))

    suspend fun purge(photo: GamePhoto) = withContext(Dispatchers.IO) { photo.file.delete() }

    private fun exifDate(file: File): Long? = runCatching {
        val exif = ExifInterface(file)
        val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
        raw?.let { SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(it)?.time }
    }.getOrNull()

    private fun galleryDate(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATE_TAKEN), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0).takeIf { it > 0 } else null
        }
    }.getOrNull()
}
