package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TicketEntity::class, AlbumEntity::class], version = 7, exportSchema = false)
abstract class TicketDatabase : RoomDatabase() {
    abstract fun ticketDao(): TicketDao
    abstract fun albumDao(): AlbumDao

    companion object {
        @Volatile
        private var INSTANCE: TicketDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tickets ADD COLUMN voiceNotePath TEXT")
                db.execSQL("ALTER TABLE tickets ADD COLUMN voiceNoteDurationMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tickets ADD COLUMN backSideNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tickets ADD COLUMN stampsSerialized TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tickets ADD COLUMN remoteId TEXT")
                db.execSQL("ALTER TABLE tickets ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tickets ADD COLUMN deletedAtEpochMs INTEGER")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tickets ADD COLUMN albumId INTEGER")
                db.execSQL("ALTER TABLE tickets ADD COLUMN isUpcomingEvent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tickets ADD COLUMN eventDateEpochMs INTEGER")
                db.execSQL("ALTER TABLE tickets ADD COLUMN photoFilter TEXT NOT NULL DEFAULT 'ORIGINAL'")
                db.execSQL("ALTER TABLE tickets ADD COLUMN paperTexture TEXT NOT NULL DEFAULT 'SMOOTH'")
                db.execSQL("ALTER TABLE tickets ADD COLUMN edgeStyle TEXT NOT NULL DEFAULT 'NOTCHED'")
                db.execSQL("ALTER TABLE tickets ADD COLUMN washiSerialized TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS albums (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        remoteId TEXT,
                        name TEXT NOT NULL,
                        subtitle TEXT NOT NULL DEFAULT '',
                        accentInk TEXT NOT NULL DEFAULT 'ESPRESSO',
                        iconKey TEXT NOT NULL DEFAULT 'folder',
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tickets ADD COLUMN moodTag TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE tickets ADD COLUMN waxSeal TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE tickets ADD COLUMN waxEmblem TEXT NOT NULL DEFAULT 'HEART'")
                db.execSQL("ALTER TABLE tickets ADD COLUMN foilBorder TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE tickets ADD COLUMN doodlesSerialized TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tickets ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE tickets ADD COLUMN longitude REAL")
                db.execSQL("ALTER TABLE albums ADD COLUMN sharedAlbumId TEXT")
                db.execSQL("ALTER TABLE albums ADD COLUMN inviteCode TEXT")
                db.execSQL("ALTER TABLE albums ADD COLUMN isSharedOwner INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE albums ADD COLUMN memberCount INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tickets ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): TicketDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TicketDatabase::class.java,
                    "ticket_memories.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also {
                        INSTANCE = it
                    }
            }
        }
    }
}
