package com.gamesbacklog.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Transaction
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
    @ColumnInfo(name = "igdb_id") val igdbId: Long? = null,
    @ColumnInfo(name = "time_to_beat") val timeToBeat: Double? = null,
    @ColumnInfo(name = "release_date") val releaseDate: Long? = null,
    val franchise: String? = null,
    @ColumnInfo(defaultValue = "0") val dropped: Boolean = false,
) {
    fun toGame() = Game(
        id, title, coverUrl, score, platform, played, platinumed, genres, themes, scoreDetails,
        playing, finishedAt, hours, addedAt, wishlist, igdbId, timeToBeat, releaseDate, franchise, dropped,
    )

    companion object {
        fun from(g: Game) = GameEntity(
            g.id, g.title, g.coverUrl, g.score, g.platform, g.played, g.platinumed, g.genres, g.themes, g.scoreDetails,
            g.playing, g.finishedAt, g.hours, g.addedAt, g.wishlist, g.igdbId, g.timeToBeat, g.releaseDate, g.franchise, g.dropped,
        )
    }
}

@Entity(tableName = "ignored_recommendations")
data class IgnoredEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/** No foreign key: undoing a game deletion re-inserts it with the same id, so its collections come back. */
@Entity(tableName = "collection_games", primaryKeys = ["collection_id", "game_id"])
data class CollectionGameEntity(
    @ColumnInfo(name = "collection_id") val collectionId: Long,
    @ColumnInfo(name = "game_id") val gameId: Long,
)

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<CollectionEntity>>

    /** Only games that still exist (a deleted game keeps its rows for undo). */
    @Query("SELECT * FROM collection_games WHERE game_id IN (SELECT id FROM games)")
    fun observeMembers(): Flow<List<CollectionGameEntity>>

    @Query("SELECT * FROM collections")
    suspend fun all(): List<CollectionEntity>

    @Query("SELECT * FROM collection_games WHERE game_id IN (SELECT id FROM games)")
    suspend fun members(): List<CollectionGameEntity>

    @Insert
    suspend fun insert(collection: CollectionEntity): Long

    @Query("UPDATE collections SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: Long)

    @Query("DELETE FROM collection_games WHERE collection_id = :id")
    suspend fun clear(id: Long)

    @Transaction
    suspend fun delete(id: Long) {
        clear(id)
        deleteCollection(id)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(members: List<CollectionGameEntity>)

    @Query("DELETE FROM collection_games WHERE collection_id = :collectionId AND game_id = :gameId")
    suspend fun remove(collectionId: Long, gameId: Long)

    @Transaction
    suspend fun setGames(id: Long, gameIds: Set<Long>) {
        clear(id)
        add(gameIds.map { CollectionGameEntity(id, it) })
    }
}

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

    /** Fills IGDB data without touching what the user edits (status, score, hours...). */
    @Query(
        "UPDATE games SET igdb_id = :igdbId, release_date = :releaseDate, " +
            "genres = COALESCE(genres, :genres), themes = COALESCE(themes, :themes), " +
            "cover_url = COALESCE(NULLIF(cover_url, ''), :coverUrl) WHERE id = :id",
    )
    suspend fun setIgdbMatch(id: Long, igdbId: Long, releaseDate: Long?, genres: String?, themes: String?, coverUrl: String?)

    /** Games added since [since] without a cover are looked up on IGDB again (the background update fills the cover). */
    @Query("UPDATE games SET igdb_id = NULL WHERE (cover_url IS NULL OR cover_url = '') AND added_at >= :since")
    suspend fun rematchWithoutCover(since: Long): Int

    @Query("UPDATE OR IGNORE collection_games SET game_id = :keep WHERE game_id = :drop")
    suspend fun moveCollections(drop: Long, keep: Long)

    @Query("DELETE FROM collection_games WHERE game_id = :id")
    suspend fun deleteCollections(id: Long)

    @Query("UPDATE play_sessions SET game_id = :keep WHERE game_id = :drop")
    suspend fun moveSessions(drop: Long, keep: Long)

    @Query("UPDATE game_photos SET game_id = :keep WHERE game_id = :drop")
    suspend fun movePhotos(drop: Long, keep: Long)

    @Query("UPDATE OR IGNORE game_notes SET game_id = :keep WHERE game_id = :drop")
    suspend fun moveNote(drop: Long, keep: Long)

    @Query("DELETE FROM game_notes WHERE game_id = :id")
    suspend fun deleteNote(id: Long)

    @Query("SELECT COUNT(*) FROM trophy_lists WHERE game_id = :id")
    suspend fun hasTrophyList(id: Long): Int

    @Query("UPDATE trophy_lists SET game_id = :keep WHERE game_id = :drop")
    suspend fun moveTrophyList(drop: Long, keep: Long)

    @Query("UPDATE trophies SET game_id = :keep WHERE game_id = :drop")
    suspend fun moveTrophies(drop: Long, keep: Long)

    @Query("DELETE FROM trophy_lists WHERE game_id = :id")
    suspend fun deleteTrophyList(id: Long)

    @Query("DELETE FROM trophies WHERE game_id = :id")
    suspend fun deleteTrophies(id: Long)

    /**
     * Folds the duplicate [drop] into [keep]: its collections, sessions, photos and "onde parei" note move
     * over; its trophy list too when [keep] has none (else [keep]'s list stays and the next sync marks
     * what was earned). Then [drop] is deleted and [keep] saved.
     */
    @Transaction
    suspend fun mergeInto(keep: GameEntity, drop: Long) {
        moveCollections(drop, keep.id)
        deleteCollections(drop)
        moveSessions(drop, keep.id)
        movePhotos(drop, keep.id)
        moveNote(drop, keep.id)
        deleteNote(drop)
        if (hasTrophyList(keep.id) == 0 && hasTrophyList(drop) > 0) {
            moveTrophyList(drop, keep.id)
            moveTrophies(drop, keep.id)
        } else {
            deleteTrophyList(drop)
            deleteTrophies(drop)
        }
        delete(drop)
        update(keep)
    }

    @Query("UPDATE games SET time_to_beat = :hours WHERE id = :id")
    suspend fun setTimeToBeat(id: Long, hours: Double)

    @Query("UPDATE games SET franchise = :franchise WHERE id = :id")
    suspend fun setFranchise(id: Long, franchise: String)

    @Query("UPDATE games SET release_date = :releaseDate WHERE id = :id")
    suspend fun setReleaseDate(id: Long, releaseDate: Long)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun ignore(entity: IgnoredEntity)

    @Query("DELETE FROM ignored_recommendations WHERE title = :title")
    suspend fun unignore(title: String)

    @Query("SELECT title FROM ignored_recommendations")
    suspend fun ignoredTitles(): List<String>
}

@Database(
    entities = [GameEntity::class, IgnoredEntity::class, SessionEntity::class, CollectionEntity::class, CollectionGameEntity::class, PhotoEntity::class, TrophyListEntity::class, TrophyEntity::class, NoteEntity::class],
    version = 12,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun sessionDao(): SessionDao
    abstract fun collectionDao(): CollectionDao
    abstract fun photoDao(): PhotoDao
    abstract fun trophyDao(): TrophyDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "backlog.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_SESSIONS, MIGRATION_4_5, MIGRATION_COLLECTIONS, MIGRATION_FRANCHISE, MIGRATION_FRANCHISE_NAMES, MIGRATION_DIARY, MIGRATION_TROPHIES, MIGRATION_NOTES, MIGRATION_DROPPED)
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

        /** IGDB id, tempo para zerar e data de lançamento. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN igdb_id INTEGER")
                db.execSQL("ALTER TABLE games ADD COLUMN time_to_beat REAL")
                db.execSQL("ALTER TABLE games ADD COLUMN release_date INTEGER")
            }
        }

        /** Franchise of each game (filled from IGDB in the background). */
        private val MIGRATION_FRANCHISE = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN franchise TEXT")
            }
        }

        /** Franchise now keeps every IGDB name of the game: looked up again in the background. */
        private val MIGRATION_FRANCHISE_NAMES = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE games SET franchise = NULL")
            }
        }

        /** Game diary photos: only creates the table. */
        private val MIGRATION_DIARY = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(PhotoEntity.CREATE_SQL)
                db.execSQL(PhotoEntity.INDEX_SQL)
            }
        }

        /** Trophy lists marked by hand: only creates the tables. */
        private val MIGRATION_TROPHIES = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(TrophyListEntity.CREATE_SQL)
                db.execSQL(TrophyEntity.CREATE_SQL)
                db.execSQL(TrophyEntity.INDEX_SQL)
            }
        }

        /** "Onde parei" notes: only creates the table. */
        /** "Abandonado" status. */
        private val MIGRATION_DROPPED = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE games ADD COLUMN dropped INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_NOTES = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(NoteEntity.CREATE_SQL)
            }
        }

        /** Collections. Only creates tables, so it can move to a later version number without touching data. */
        private val MIGRATION_COLLECTIONS = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `collections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `created_at` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `collection_games` (`collection_id` INTEGER NOT NULL, " +
                        "`game_id` INTEGER NOT NULL, PRIMARY KEY(`collection_id`, `game_id`))",
                )
            }
        }
    }
}
