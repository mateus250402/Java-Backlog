package com.gamesbacklog.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.gamesbacklog.core.Game
import com.gamesbacklog.core.LegacyUser
import java.io.File

class LegacyBacklog(private val file: File) : AutoCloseable {

    private val db: SQLiteDatabase = try {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
    } catch (e: Exception) {
        file.delete()
        throw IllegalArgumentException("Esse arquivo não é um banco do Games Backlog.")
    }

    init {
        if (!hasTable("games")) {
            close()
            throw IllegalArgumentException("Esse arquivo não tem a tabela de jogos do Games Backlog.")
        }
    }

    private fun hasTable(name: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(name)).use { it.moveToFirst() }

    fun users(): List<LegacyUser> {
        if (!hasTable("users")) {
            val count = db.rawQuery("SELECT COUNT(*) FROM games", null).use { it.moveToFirst(); it.getInt(0) }
            return listOf(LegacyUser(-1, "Todos os jogos", count))
        }
        return db.rawQuery(
            "SELECT u.id, u.email, COUNT(g.id) FROM users u LEFT JOIN games g ON g.user_id = u.id GROUP BY u.id ORDER BY u.email",
            null,
        ).use { c ->
            buildList { while (c.moveToNext()) add(LegacyUser(c.getLong(0), c.getString(1), c.getInt(2))) }
        }
    }

    fun games(userId: Long): List<Game> {
        val where = if (userId >= 0) " WHERE user_id = ?" else ""
        val args = if (userId >= 0) arrayOf(userId.toString()) else null
        return db.rawQuery(
            "SELECT title, cover_url, score, platform, jogado, platinado, genres, themes FROM games$where ORDER BY id ASC",
            args,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Game(
                            title = c.getString(0).orEmpty(),
                            coverUrl = c.getString(1),
                            score = if (c.isNull(2)) 0.0 else c.getDouble(2),
                            platform = c.getString(3) ?: "PC",
                            played = c.getInt(4) == 1,
                            platinumed = c.getInt(5) == 1,
                            genres = c.getString(6),
                            themes = c.getString(7),
                        ),
                    )
                }
            }
        }
    }

    fun ignoredTitles(userId: Long): List<String> {
        if (!hasTable("ignored_recommendations")) return emptyList()
        val where = if (userId >= 0) " WHERE user_id = ?" else ""
        val args = if (userId >= 0) arrayOf(userId.toString()) else null
        return db.rawQuery("SELECT title FROM ignored_recommendations$where", args).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
    }

    override fun close() {
        db.close()
        file.delete()
    }

    companion object {
        fun open(context: Context, uri: Uri): LegacyBacklog {
            val file = File(context.cacheDir, "import.db")
            val input = context.contentResolver.openInputStream(uri) ?: throw IllegalArgumentException("Não foi possível abrir o arquivo.")
            input.use { src -> file.outputStream().use { src.copyTo(it) } }
            return LegacyBacklog(file)
        }
    }
}
