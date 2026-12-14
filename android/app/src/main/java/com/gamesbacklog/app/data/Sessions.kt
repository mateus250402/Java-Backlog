package com.gamesbacklog.app.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import com.gamesbacklog.core.PlaySession
import kotlinx.coroutines.flow.Flow

/**
 * "Joguei hoje". No foreign key on purpose: deleting a game keeps its sessions, so "Desfazer"
 * (which re-inserts the game with the same id) brings them back. Queries join on games to hide orphans.
 */
@Entity(tableName = "play_sessions", indices = [Index("game_id")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "game_id") val gameId: Long,
    /** Local epoch day (LocalDate.toEpochDay). */
    val day: Long,
    val minutes: Int,
) {
    fun toSession() = PlaySession(id, gameId, day, minutes)

    companion object {
        fun from(s: PlaySession) = SessionEntity(s.id, s.gameId, s.day, s.minutes)

        const val CREATE_SQL =
            "CREATE TABLE IF NOT EXISTS `play_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`game_id` INTEGER NOT NULL, `day` INTEGER NOT NULL, `minutes` INTEGER NOT NULL)"
        const val INDEX_SQL = "CREATE INDEX IF NOT EXISTS `index_play_sessions_game_id` ON `play_sessions` (`game_id`)"
    }
}

@Dao
interface SessionDao {
    @Query("SELECT s.* FROM play_sessions s JOIN games g ON g.id = s.game_id ORDER BY s.day DESC, s.id DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM play_sessions WHERE game_id = :gameId ORDER BY day DESC, id DESC")
    fun observeFor(gameId: Long): Flow<List<SessionEntity>>

    @Query("SELECT s.* FROM play_sessions s JOIN games g ON g.id = s.game_id")
    suspend fun all(): List<SessionEntity>

    @Query("SELECT COUNT(*) FROM play_sessions WHERE day = :day")
    suspend fun countOn(day: Long): Int

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Insert
    suspend fun insertAll(sessions: List<SessionEntity>)

    @Query("DELETE FROM play_sessions WHERE id = :id")
    suspend fun delete(id: Long)
}
