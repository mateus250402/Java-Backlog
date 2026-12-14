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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    @ColumnInfo(name = "score_details") val scoreDetails: String? = null,
    @ColumnInfo(defaultValue = "0") val playing: Boolean = false,
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null,
    val hours: Double? = null,
    @ColumnInfo(name = "added_at") val addedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val wishlist: Boolean = false,
) {
    fun toGame() = Game(
        id, title, coverUrl, score, platform, played, platinumed, genres, themes, scoreDetails,
        playing, finishedAt, hours, addedAt, wishlist,
    )

    companion object {
        fun from(g: Game) = GameEntity(
            g.id, g.title, g.coverUrl, g.score, g.platform, g.played, g.platinumed, g.genres, g.themes, g.scoreDetails,
            g.playing, g.finishedAt, g.hours, g.addedAt, g.wishlist,
        )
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

    @Query("SELECT * FROM games WHERE id = :id")
    fun observe(id: Long): Flow<GameEntity?>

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

@Database(entities = [GameEntity::class, IgnoredEntity::class, SessionEntity::class], version = 4)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun sessionDao(): SessionDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "backlog.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_SESSIONS)
                .build()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN score_details TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN playing INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE games ADD COLUMN finished_at INTEGER")
                db.execSQL("ALTER TABLE games ADD COLUMN hours REAL")
                db.execSQL("ALTER TABLE games ADD COLUMN added_at INTEGER")
                db.execSQL("ALTER TABLE games ADD COLUMN wishlist INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Sessões de jogo: só cria a tabela nova, nada nos jogos muda. */
        private val MIGRATION_SESSIONS = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(SessionEntity.CREATE_SQL)
                db.execSQL(SessionEntity.INDEX_SQL)
            }
        }
    }
}
