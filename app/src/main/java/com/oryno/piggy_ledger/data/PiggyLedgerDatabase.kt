package com.oryno.piggy_ledger.data

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import java.io.File

@Database(entities = [Goal::class, Transaction::class, Loan::class, LoanPayment::class, Account::class, AccountTransaction::class, PendingTransaction::class, AiChatMessage::class, AiConversation::class, UserPreferencesEntity::class, StreakDateEntity::class, OnboardingAnswer::class, JournalEntryEntity::class, PostingEntity::class, SubscriptionEntity::class, AssetEntity::class, LiveMarketRatesEntity::class, PortfolioHistoryEntity::class, SyncRejectionEntity::class], version = 30, exportSchema = true)
abstract class PiggyLedgerDatabase : RoomDatabase() {

    companion object {
        @Volatile
        private var INSTANCE: PiggyLedgerDatabase? = null

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 1") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN reminderLeadDays INTEGER NOT NULL DEFAULT 2") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN reminderDailyRepeat INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
            }
        }

        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE postings ADD COLUMN userId TEXT NOT NULL DEFAULT ''")
                db.execSQL("""
                    UPDATE postings SET userId = COALESCE((
                        SELECT userId FROM journal_entries
                        WHERE journal_entries.id = postings.journalEntryId
                    ), '')
                """)
            }
        }

        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pending_transactions ADD COLUMN source TEXT NOT NULL DEFAULT 'AUTOMATIC_SMS'")
                db.execSQL("ALTER TABLE pending_transactions ADD COLUMN notificationPackage TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE pending_transactions ADD COLUMN sourceKey TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE pending_transactions ADD COLUMN reference TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE pending_transactions ADD COLUMN duplicateGroupId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE pending_transactions ADD COLUMN needsReview INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE account_transactions ADD COLUMN sourceKey TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE account_transactions ADD COLUMN reference TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE account_transactions ADD COLUMN duplicateGroupId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE account_transactions ADD COLUMN needsReview INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `sync_rejections` (
                        `tableName` TEXT NOT NULL,
                        `rowId` TEXT NOT NULL,
                        `rejectedUpdatedAt` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `rejectedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`tableName`, `rowId`)
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `live_market_rates` ADD COLUMN `currency` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `live_market_rates` ADD COLUMN `countryCode` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN category TEXT NOT NULL DEFAULT 'subscriptions'") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN hasFreeTrial INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN trialDays INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN trialEndsAt INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN totalPaidCount INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE subscriptions ADD COLUMN totalSpent REAL NOT NULL DEFAULT 0.0") } catch(e: Exception) {}
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE loans ADD COLUMN accountId TEXT") } catch(e: Exception) {}
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `assets` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL DEFAULT '',
                        `type` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `weightGrams` REAL NOT NULL DEFAULT 0.0,
                        `purity` TEXT NOT NULL DEFAULT '21k',
                        `principalAmount` REAL NOT NULL DEFAULT 0.0,
                        `annualRate` REAL NOT NULL DEFAULT 0.0,
                        `purchasePrice` REAL NOT NULL DEFAULT 0.0,
                        `startDate` INTEGER NOT NULL,
                        `maturityDate` INTEGER,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        `isSynced` INTEGER NOT NULL DEFAULT 0,
                        `is_deleted` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `live_market_rates` (
                        `id` TEXT NOT NULL,
                        `gold24k` REAL NOT NULL,
                        `gold21k` REAL NOT NULL,
                        `gold18k` REAL NOT NULL,
                        `silver999` REAL NOT NULL,
                        `silver925` REAL NOT NULL,
                        `silver900` REAL NOT NULL,
                        `lastUpdated` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `portfolio_history` (
                        `id` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `totalPortfolioValue` REAL NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `journal_entries` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL DEFAULT '',
                        `date` INTEGER NOT NULL,
                        `description` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        `isSynced` INTEGER NOT NULL DEFAULT 0,
                        `is_deleted` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `postings` (
                        `id` TEXT NOT NULL,
                        `journalEntryId` TEXT NOT NULL,
                        `accountId` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `isDebit` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        `isSynced` INTEGER NOT NULL DEFAULT 0,
                        `is_deleted` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_postings_journalEntryId` ON `postings` (`journalEntryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_postings_accountId` ON `postings` (`accountId`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `subscriptions` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL DEFAULT '',
                        `name` TEXT NOT NULL,
                        `logoUrl` TEXT,
                        `amount` REAL NOT NULL,
                        `currency` TEXT NOT NULL DEFAULT 'EGP',
                        `billingCycle` TEXT NOT NULL DEFAULT 'MONTHLY',
                        `nextRenewalDate` INTEGER NOT NULL,
                        `accountId` TEXT NOT NULL DEFAULT '',
                        `autoDebit` INTEGER NOT NULL DEFAULT 0,
                        `isActive` INTEGER NOT NULL DEFAULT 1,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        `isSynced` INTEGER NOT NULL DEFAULT 0,
                        `is_deleted` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_accountId` ON `subscriptions` (`accountId`)")

                try { db.execSQL("ALTER TABLE goals ADD COLUMN backedByAssetId TEXT") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE accounts ADD COLUMN goldWeightGrams REAL") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE accounts ADD COLUMN goldKarat INTEGER") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE accounts ADD COLUMN isAutoUpdateGoldPrice INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE accounts ADD COLUMN certificatePrincipal REAL") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE accounts ADD COLUMN certificateInterestRate REAL") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE accounts ADD COLUMN certificatePayoutFrequency TEXT") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE accounts ADD COLUMN isSystemAccount INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `onboarding_answers_new` (
                        `id` TEXT NOT NULL, 
                        `userId` TEXT, 
                        `key` TEXT NOT NULL DEFAULT '', 
                        `value` TEXT NOT NULL DEFAULT '', 
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0, 
                        `isSynced` INTEGER NOT NULL DEFAULT 0, 
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `onboarding_answers_new` (`id`, `userId`, `key`, `value`, `createdAt`, `updatedAt`, `isSynced`)
                    SELECT `id`, `userId`, `key`, `value`, 0, `updatedAt`, `isSynced` FROM `onboarding_answers`
                """.trimIndent())
                db.execSQL("DROP TABLE `onboarding_answers`")
                db.execSQL("ALTER TABLE `onboarding_answers_new` RENAME TO `onboarding_answers`")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `account_transactions_new` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL DEFAULT '',
                        `account_id` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `merchant` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        `isSynced` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`account_id`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `account_transactions_new` (`id`, `userId`, `account_id`, `amount`, `merchant`, `timestamp`, `source`, `createdAt`, `updatedAt`, `isSynced`)
                    SELECT `id`, `userId`, `account_id`, `amount`, `merchant`, `timestamp`, `source`, `createdAt`, `updatedAt`, `isSynced` FROM `account_transactions`
                """.trimIndent())
                db.execSQL("DROP TABLE `account_transactions` ")
                db.execSQL("ALTER TABLE `account_transactions_new` RENAME TO `account_transactions` ")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_account_id` ON `account_transactions` (`account_id`)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `onboarding_answers`")
                db.execSQL("CREATE TABLE IF NOT EXISTS `onboarding_answers` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL DEFAULT '', `key` TEXT NOT NULL DEFAULT '', `value` TEXT NOT NULL DEFAULT '', `updatedAt` INTEGER NOT NULL DEFAULT 0, `isSynced` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `onboarding_answers` (`key` TEXT NOT NULL, `value` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ai_conversations ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `ai_conversations` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("ALTER TABLE ai_chat_messages ADD COLUMN conversationId TEXT NOT NULL DEFAULT 'default'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `ai_chat_messages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `role` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE loans ADD COLUMN deadline INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE loans ADD COLUMN email TEXT")
                db.execSQL("ALTER TABLE loans ADD COLUMN photoUri TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `icon_color` TEXT NOT NULL, `currency` TEXT NOT NULL, `starting_balance` REAL NOT NULL, `current_balance` REAL NOT NULL, `exclude_from_all` INTEGER NOT NULL, `credit_limit` REAL, `available_credit` REAL, `payment_due_day` INTEGER, `card_numbers` TEXT, `bank_account_no` TEXT, `provider` TEXT, `insta_pay_fee` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `account_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `account_id` INTEGER NOT NULL, `amount` REAL NOT NULL, `merchant` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `source` TEXT NOT NULL, FOREIGN KEY(`account_id`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_account_id` ON `account_transactions` (`account_id`)")
            }
        }
        
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN icon_name TEXT NOT NULL DEFAULT 'AccountBalance'")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN logo_url TEXT")
                db.execSQL("ALTER TABLE accounts ADD COLUMN local_logo_path TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_transactions` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`amount` REAL NOT NULL, " +
                    "`merchant` TEXT NOT NULL, " +
                    "`raw_sms_body` TEXT NOT NULL, " +
                    "`sender` TEXT NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `loan_payments` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`loanId` TEXT NOT NULL, " +
                    "`amount` REAL NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL, " +
                    "`note` TEXT, " +
                    "FOREIGN KEY(`loanId`) REFERENCES `loans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_loanId` ON `loan_payments` (`loanId`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN label TEXT")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Empty migration just in case a user is on version 9
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val tables = listOf("goals", "transactions", "loans", "loan_payments", "accounts", "account_transactions", "pending_transactions", "ai_conversations", "ai_chat_messages")
                for (table in tables) {
                    try { db.execSQL("ALTER TABLE $table ADD COLUMN userId TEXT NOT NULL DEFAULT ''") } catch(e: Exception) {}
                    try { db.execSQL("ALTER TABLE $table ADD COLUMN isSynced INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                    try { db.execSQL("ALTER TABLE $table ADD COLUMN createdAt INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                    try { db.execSQL("ALTER TABLE $table ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                }
                db.execSQL("CREATE TABLE IF NOT EXISTS `user_preferences` (`userId` TEXT NOT NULL, `hasOnboarded` INTEGER NOT NULL, `hasLanguageSelected` INTEGER NOT NULL, `hasHeardAboutUs` INTEGER NOT NULL, `personalizedIntent` INTEGER NOT NULL, `personalizedIntensity` INTEGER NOT NULL, `savingMode` TEXT NOT NULL, `customIdentifiersJson` TEXT NOT NULL, `isBiometricLockEnabled` INTEGER NOT NULL, `isScreenshotProtectionEnabled` INTEGER NOT NULL, `isPremium` INTEGER NOT NULL, `appCurrency` TEXT NOT NULL DEFAULT 'USD', `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, PRIMARY KEY(`userId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `streak_dates` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `dateStr` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val tables = listOf("goals", "transactions", "loans", "loan_payments", "accounts", "account_transactions", "pending_transactions", "ai_conversations", "ai_chat_messages", "user_preferences", "streak_dates", "onboarding_answers")
                for (table in tables) {
                    try { db.execSQL("ALTER TABLE $table ADD COLUMN is_deleted INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                }
                try { db.execSQL("ALTER TABLE user_preferences ADD COLUMN premiumExpiryTimestamp INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE user_preferences ADD COLUMN isLifetimePremium INTEGER NOT NULL DEFAULT 0") } catch(e: Exception) {}
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try { db.execSQL("ALTER TABLE user_preferences ADD COLUMN preferredAccountId TEXT") } catch(e: Exception) {}
                try { db.execSQL("ALTER TABLE user_preferences ADD COLUMN appCurrency TEXT NOT NULL DEFAULT 'USD'") } catch(e: Exception) {}
            }
        }

        // FIX(first-install-crash): version 21 shipped as a version bump with no
        // entity change and no migration, so every v20 user upgrading via Play
        // hit fallbackToDestructiveMigration (silent total data wipe). The empty
        // migration preserves user data on 20 -> 21.
        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // No schema change in v21; marker only.
            }
        }

        private const val DB_NAME = "piggy_ledger_db"
        private const val TAG = "PiggyLedgerDB"

        internal fun buildInstance(
            appContext: Context,
            dbName: String = DB_NAME,
            allowMainThreadQueries: Boolean = false
        ): PiggyLedgerDatabase {
            return Room.databaseBuilder(
                appContext,
                PiggyLedgerDatabase::class.java,
                dbName
            )
                .openHelperFactory(QuarantineAwareOpenHelperFactory())
                .apply { if (allowMainThreadQueries) allowMainThreadQueries() }
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30)
                // Do NOT re-add fallbackToDestructiveMigration — local writes are unrecoverable. A migration crash is better than silent data loss.
                .build()
        }

        private class QuarantineAwareOpenHelperFactory(
            private val delegate: SupportSQLiteOpenHelper.Factory = FrameworkSQLiteOpenHelperFactory()
        ) : SupportSQLiteOpenHelper.Factory {
            override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
                val originalCallback = configuration.callback
                val wrappedCallback = object : SupportSQLiteOpenHelper.Callback(originalCallback.version) {
                    override fun onConfigure(db: SupportSQLiteDatabase) {
                        originalCallback.onConfigure(db)
                    }

                    override fun onCreate(db: SupportSQLiteDatabase) {
                        originalCallback.onCreate(db)
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        originalCallback.onUpgrade(db, oldVersion, newVersion)
                    }

                    override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        originalCallback.onDowngrade(db, oldVersion, newVersion)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        originalCallback.onOpen(db)
                    }

                    override fun onCorruption(db: SupportSQLiteDatabase) {
                        // Do NOT call super.onCorruption(db), which deletes the file in-place.
                        // Propagating SQLiteDatabaseCorruptException lets openOrRecoverDatabase()
                        // move the corrupt file and its sidecars aside before recreating.
                        try {
                            db.close()
                        } catch (_: Exception) {
                        }
                        throw SQLiteDatabaseCorruptException("Database corruption detected for ${db.path}")
                    }
                }
                val wrappedConfig = SupportSQLiteOpenHelper.Configuration.builder(configuration.context)
                    .name(configuration.name)
                    .callback(wrappedCallback)
                    .noBackupDirectory(configuration.useNoBackupDirectory)
                    .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
                    .build()
                return delegate.create(wrappedConfig)
            }
        }

        internal fun isCorruptionException(throwable: Throwable): Boolean {
            return generateSequence(throwable) { it.cause }.any { cause ->
                cause is SQLiteDatabaseCorruptException ||
                    (cause is SQLiteException && (
                        cause.message?.contains("file is not a database", ignoreCase = true) == true ||
                            cause.message?.contains("malformed", ignoreCase = true) == true
                        ))
            }
        }

        internal fun quarantineCorruptDatabaseFiles(
            appContext: Context,
            dbName: String = DB_NAME,
            timestampMs: Long = System.currentTimeMillis()
        ): File? {
            val dbFile = appContext.getDatabasePath(dbName)
            val parentDir = dbFile.parentFile ?: return null
            val sidecarNames = listOf(dbName, "$dbName-wal", "$dbName-shm", "$dbName-journal")
            val existingFiles = sidecarNames.map { File(parentDir, it) }.filter { it.exists() }
            if (existingFiles.isEmpty()) return null

            val backupDir = File(appContext.noBackupFilesDir, "corrupt_db_backups").apply { mkdirs() }
            var attempt = 0
            var suffix = "corrupt.$timestampMs"
            while (sidecarNames.any { File(backupDir, "$it.$suffix").exists() }) {
                attempt++
                suffix = "corrupt.${timestampMs}_$attempt"
            }

            var movedMain: File? = null
            for (file in existingFiles) {
                val backupFile = File(backupDir, "${file.name}.$suffix")
                val moved = if (file.renameTo(backupFile)) {
                    true
                } else {
                    try {
                        file.copyTo(backupFile, overwrite = false)
                        if (!file.delete()) {
                            Log.e(TAG, "Failed to delete original corrupt database file ${file.name} after copy")
                            backupFile.delete()
                            false
                        } else {
                            true
                        }
                    } catch (copyErr: Exception) {
                        Log.e(TAG, "Failed to move corrupt database file ${file.name}", copyErr)
                        false
                    }
                }
                if (moved && file.name == dbName) {
                    movedMain = backupFile
                }
            }
            return movedMain
        }

        internal fun openOrRecoverDatabase(
            appContext: Context,
            dbName: String = DB_NAME,
            factory: () -> PiggyLedgerDatabase = { buildInstance(appContext, dbName) }
        ): PiggyLedgerDatabase {
            val built = factory()
            return try {
                built.openHelper.writableDatabase
                built
            } catch (e: Exception) {
                try { built.close() } catch (_: Exception) {}
                if (!isCorruptionException(e)) {
                    throw e
                }
                val movedTo = quarantineCorruptDatabaseFiles(appContext, dbName)
                Log.e(TAG, "Database file corrupted; moved aside to ${movedTo?.name} and recreating DB", e)
                val recovered = factory()
                recovered.openHelper.writableDatabase
                recovered
            }
        }

        fun getInstance(context: Context): PiggyLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                val cached = INSTANCE
                if (cached != null) {
                    cached
                } else {
                    val appContext = context.applicationContext
                    val verified = openOrRecoverDatabase(appContext, DB_NAME)
                    INSTANCE = verified
                    verified
                }
            }
        }
    }
    abstract fun piggyLedgerDao(): PiggyLedgerDao
}
