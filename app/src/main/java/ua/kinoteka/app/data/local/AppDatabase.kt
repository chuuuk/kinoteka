package ua.kinoteka.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FilmEntity::class, CustomListEntity::class, LocalNotificationEntity::class],
    version = 17,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun filmDao(): FilmDao
    abstract fun customListDao(): CustomListDao
    abstract fun localNotificationDao(): LocalNotificationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN overviewEn TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_lists ADD COLUMN isShared INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_lists ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE custom_lists ADD COLUMN sharedWithUids TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN isPersonal INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN collectionId INTEGER")
                db.execSQL("ALTER TABLE films ADD COLUMN collectionName TEXT")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN addedByUid TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN theatricalReleaseDate TEXT")
                db.execSQL("ALTER TABLE films ADD COLUMN digitalReleaseDate TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_notifications` (
                        `id` TEXT NOT NULL,
                        `tmdbId` INTEGER NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `titleUk` TEXT NOT NULL,
                        `posterUrl` TEXT,
                        `year` INTEGER,
                        `type` TEXT NOT NULL,
                        `releaseDate` TEXT NOT NULL,
                        `messageBody` TEXT NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE custom_lists ADD COLUMN listId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE custom_lists ADD COLUMN ownerEmail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE custom_lists ADD COLUMN sharedWithEmails TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE local_notifications ADD COLUMN isPriorityFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN vibeTags TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN themedEpisodesJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN director TEXT")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN seasonNumber INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE films ADD COLUMN episodeNumber INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN inWatchlist INTEGER NOT NULL DEFAULT 1")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN tasteRating INTEGER")
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE films ADD COLUMN parentTmdbId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE films ADD COLUMN parentImdbId TEXT")
                db.execSQL("ALTER TABLE films ADD COLUMN parentCanonicalKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE films ADD COLUMN episodeTitle TEXT")
                db.execSQL("ALTER TABLE films ADD COLUMN episodeAirYear INTEGER")
                db.execSQL("ALTER TABLE films ADD COLUMN seriesStackKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE films ADD COLUMN seriesStackId TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kinoteka_db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17
                    )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
