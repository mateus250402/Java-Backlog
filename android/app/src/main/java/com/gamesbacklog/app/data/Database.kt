package com.gamesbacklog.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.gamesbacklog.core.Game
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "cover_url") val coverUrl: String?,
    val score: Double,
    val platform: String,
    @ColumnInfo(name = "jogado") val played: Boolean,
    @ColumnInfo(name = "platinado") val platinumed: Boolean,
    val genres: String?,
    val themes: String?,
) {
    fun toGame() = Game(id, title, coverUrl, score, platform, played, platinumed, genres, themes)

    companion object {
        fun from(g: Game) = GameEntity(g.id, g.title, g.coverUrl, g.score, g.platform, g.played, g.platinumed, g.genres, g.themes)
    }
}

@Entity(tableName = "ignored_recommendations")
data class IgnoredEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
)

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY id ASC")
    fun observeAll(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY id ASC")
    suspend fun all(): List<GameEntity>

    @Insert
    suspend fun insert(game: GameEntity): Long

    @Insert
    suspend fun insertAll(games: List<GameEntity>)

    @Update
    suspend fun update(game: GameEntity)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun ignore(entity: IgnoredEntity)

    @Query("DELETE FROM ignored_recommendations WHERE title = :title")
    suspend fun unignore(title: String)

    @Query("SELECT title FROM ignored_recommendations")
    suspend fun ignoredTitles(): List<String>
}

@Database(entities = [GameEntity::class, IgnoredEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "backlog.db").build()
    }
}
