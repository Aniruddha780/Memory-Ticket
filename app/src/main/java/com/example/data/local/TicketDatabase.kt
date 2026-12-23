package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TicketEntity::class,
        AlbumEntity::class,
        E2eeMetaEntity::class,
        E2eeIdentityEntity::class,
        E2eePreKeyEntity::class,
        E2eeSignedPreKeyEntity::class,
        E2eeKyberPreKeyEntity::class,
        E2eeSessionEntity::class,
        E2eeSenderKeyEntity::class,
        LocalConversationEntity::class,
        LocalMessageEntity::class,
        OutboxEnvelopeEntity::class,
        ProcessedReceiptEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class TicketDatabase : RoomDatabase() {
    abstract fun ticketDao(): TicketDao
    abstract fun albumDao(): AlbumDao
    abstract fun chatE2eeDao(): ChatE2eeDao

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

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS e2ee_meta (
                        ownerUid TEXT NOT NULL PRIMARY KEY,
                        deviceId INTEGER NOT NULL,
                        registrationId INTEGER NOT NULL,
                        activeSignedPreKeyId INTEGER NOT NULL,
                        activeKyberPreKeyId INTEGER NOT NULL,
                        nextPreKeyId INTEGER NOT NULL,
                        lastKeyRotationMs INTEGER NOT NULL,
                        keyBundlePublished INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS e2ee_identities (
                        ownerUid TEXT NOT NULL,
                        remoteAddressName TEXT NOT NULL,
                        remoteDeviceId INTEGER NOT NULL,
                        encryptedKeyBytes BLOB NOT NULL,
                        isSelf INTEGER NOT NULL DEFAULT 0,
                        isVerified INTEGER NOT NULL DEFAULT 0,
                        identityChanged INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(ownerUid, remoteAddressName, remoteDeviceId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS e2ee_prekeys (
                        ownerUid TEXT NOT NULL,
                        preKeyId INTEGER NOT NULL,
                        encryptedRecord BLOB NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        PRIMARY KEY(ownerUid, preKeyId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS e2ee_signed_prekeys (
                        ownerUid TEXT NOT NULL,
                        signedPreKeyId INTEGER NOT NULL,
                        encryptedRecord BLOB NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        PRIMARY KEY(ownerUid, signedPreKeyId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS e2ee_kyber_prekeys (
                        ownerUid TEXT NOT NULL,
                        kyberPreKeyId INTEGER NOT NULL,
                        encryptedRecord BLOB NOT NULL,
                        isUsed INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL,
                        PRIMARY KEY(ownerUid, kyberPreKeyId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS e2ee_sessions (
                        ownerUid TEXT NOT NULL,
                        remoteAddressName TEXT NOT NULL,
                        remoteDeviceId INTEGER NOT NULL,
                        encryptedRecord BLOB NOT NULL,
                        updatedAtMs INTEGER NOT NULL,
                        PRIMARY KEY(ownerUid, remoteAddressName, remoteDeviceId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS e2ee_sender_keys (
                        ownerUid TEXT NOT NULL,
                        senderName TEXT NOT NULL,
                        senderDeviceId INTEGER NOT NULL,
                        distributionId TEXT NOT NULL,
                        encryptedRecord BLOB NOT NULL,
                        updatedAtMs INTEGER NOT NULL,
                        PRIMARY KEY(ownerUid, senderName, senderDeviceId, distributionId)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_conversations_local (
                        id TEXT NOT NULL PRIMARY KEY,
                        ownerUid TEXT NOT NULL,
                        isGroup INTEGER NOT NULL DEFAULT 0,
                        title TEXT NOT NULL DEFAULT 'Friend',
                        peerUid TEXT NOT NULL DEFAULT '',
                        peerPhotoUrl TEXT NOT NULL DEFAULT '',
                        memberUidsCsv TEXT NOT NULL DEFAULT '',
                        adminUidsCsv TEXT NOT NULL DEFAULT '',
                        memberNamesJson TEXT NOT NULL DEFAULT '{}',
                        distributionId TEXT NOT NULL DEFAULT '',
                        lastMessagePreview TEXT NOT NULL DEFAULT '',
                        lastMessageSenderUid TEXT NOT NULL DEFAULT '',
                        lastMessageAtMs INTEGER NOT NULL DEFAULT 0,
                        unreadCount INTEGER NOT NULL DEFAULT 0,
                        disappearingSeconds INTEGER NOT NULL DEFAULT 0,
                        isBlocked INTEGER NOT NULL DEFAULT 0,
                        isMuted INTEGER NOT NULL DEFAULT 0,
                        isVerified INTEGER NOT NULL DEFAULT 0,
                        identityChanged INTEGER NOT NULL DEFAULT 0,
                        peerOnline INTEGER NOT NULL DEFAULT 0,
                        peerLastSeenMs INTEGER NOT NULL DEFAULT 0,
                        typingUserName TEXT NOT NULL DEFAULT '',
                        typingUpdatedMs INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_conversations_local_ownerUid_lastMessageAtMs ON chat_conversations_local(ownerUid, lastMessageAtMs)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_messages_local (
                        id TEXT NOT NULL PRIMARY KEY,
                        ownerUid TEXT NOT NULL,
                        conversationId TEXT NOT NULL,
                        senderUid TEXT NOT NULL,
                        senderName TEXT NOT NULL DEFAULT '',
                        senderDeviceId INTEGER NOT NULL DEFAULT 1,
                        messageType TEXT NOT NULL DEFAULT 'TEXT',
                        bodyText TEXT NOT NULL DEFAULT '',
                        replyToMessageId TEXT,
                        replyPreviewText TEXT,
                        reactionsJson TEXT NOT NULL DEFAULT '{}',
                        localMediaPath TEXT,
                        ticketJson TEXT,
                        deliveryStatus TEXT NOT NULL DEFAULT 'QUEUED',
                        isEdited INTEGER NOT NULL DEFAULT 0,
                        isDeleted INTEGER NOT NULL DEFAULT 0,
                        expiresAtMs INTEGER,
                        createdAtMs INTEGER NOT NULL DEFAULT 0,
                        updatedAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_local_ownerUid_conversationId_createdAtMs ON chat_messages_local(ownerUid, conversationId, createdAtMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_local_expiresAtMs ON chat_messages_local(expiresAtMs)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_outbox (
                        envelopeId TEXT NOT NULL PRIMARY KEY,
                        ownerUid TEXT NOT NULL,
                        localMessageId TEXT NOT NULL,
                        conversationId TEXT NOT NULL,
                        recipientUid TEXT NOT NULL,
                        recipientDeviceId INTEGER NOT NULL,
                        envelopeKind TEXT NOT NULL,
                        ciphertextBase64 TEXT NOT NULL,
                        attachmentId TEXT,
                        memberUidsCsv TEXT NOT NULL DEFAULT '',
                        notifyGeneric INTEGER NOT NULL DEFAULT 0,
                        notifyKind TEXT NOT NULL DEFAULT 'CHAT_MESSAGE',
                        retryCount INTEGER NOT NULL DEFAULT 0,
                        nextRetryAtMs INTEGER NOT NULL DEFAULT 0,
                        lastError TEXT,
                        createdAtMs INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_outbox_ownerUid_nextRetryAtMs ON chat_outbox(ownerUid, nextRetryAtMs)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_processed_receipts (
                        envelopeId TEXT NOT NULL PRIMARY KEY,
                        ownerUid TEXT NOT NULL,
                        processedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): TicketDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TicketDatabase::class.java,
                    "ticket_memories.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also {
                        INSTANCE = it
                    }
            }
        }
    }
}
