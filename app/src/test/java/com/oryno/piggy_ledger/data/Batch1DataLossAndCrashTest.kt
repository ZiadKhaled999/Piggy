package com.oryno.piggy_ledger.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch1DataLossAndCrashTest {

    @Test
    fun migration26To27_withOrphanedPostings_fillsEmptyUserIdAndOpensValidV28Db() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_26_28_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create a genuine v26 SQLite schema (before postings.userId in v27 and extra cols in v28)
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlDb ->
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `goals` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `targetAmount` REAL NOT NULL, `backedByAssetId` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `goalId` TEXT NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `deadline` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `loans` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `contactName` TEXT NOT NULL, `phone` TEXT, `email` TEXT, `photoUri` TEXT, `social` TEXT, `note` TEXT NOT NULL, `isPaidOff` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `deadline` INTEGER, `accountId` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `loan_payments` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `loanId` TEXT NOT NULL, `amount` REAL NOT NULL, `timestamp` INTEGER NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_loanId` ON `loan_payments` (`loanId`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `icon_color` TEXT NOT NULL, `icon_name` TEXT NOT NULL, `logo_url` TEXT, `local_logo_path` TEXT, `currency` TEXT NOT NULL, `starting_balance` REAL NOT NULL, `current_balance` REAL NOT NULL, `exclude_from_all` INTEGER NOT NULL, `credit_limit` REAL, `available_credit` REAL, `payment_due_day` INTEGER, `card_numbers` TEXT, `bank_account_no` TEXT, `provider` TEXT, `insta_pay_fee` INTEGER NOT NULL, `label` TEXT, `goldWeightGrams` REAL, `goldKarat` INTEGER, `isAutoUpdateGoldPrice` INTEGER NOT NULL, `certificatePrincipal` REAL, `certificateInterestRate` REAL, `certificatePayoutFrequency` TEXT, `isSystemAccount` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `account_transactions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `account_id` TEXT NOT NULL, `amount` REAL NOT NULL, `merchant` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `source` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`account_id`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_account_id` ON `account_transactions` (`account_id`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `pending_transactions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `amount` REAL NOT NULL, `merchant` TEXT NOT NULL, `raw_sms_body` TEXT NOT NULL, `sender` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `ai_chat_messages` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `conversationId` TEXT NOT NULL, `role` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `ai_conversations` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `title` TEXT NOT NULL, `isPinned` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `user_preferences` (`userId` TEXT NOT NULL, `hasOnboarded` INTEGER NOT NULL, `hasLanguageSelected` INTEGER NOT NULL, `hasHeardAboutUs` INTEGER NOT NULL, `personalizedIntent` INTEGER NOT NULL, `personalizedIntensity` INTEGER NOT NULL, `savingMode` TEXT NOT NULL, `customIdentifiersJson` TEXT NOT NULL, `isBiometricLockEnabled` INTEGER NOT NULL, `isScreenshotProtectionEnabled` INTEGER NOT NULL, `isPremium` INTEGER NOT NULL, `premiumExpiryTimestamp` INTEGER NOT NULL, `isLifetimePremium` INTEGER NOT NULL, `preferredAccountId` TEXT, `appCurrency` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`userId`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `streak_dates` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `dateStr` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `onboarding_answers` (`id` TEXT NOT NULL, `userId` TEXT, `key` TEXT NOT NULL, `value` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `journal_entries` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `date` INTEGER NOT NULL, `description` TEXT NOT NULL, `type` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `postings` (`id` TEXT NOT NULL, `journalEntryId` TEXT NOT NULL, `accountId` TEXT NOT NULL, `amount` REAL NOT NULL, `isDebit` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_postings_journalEntryId` ON `postings` (`journalEntryId`)")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_postings_accountId` ON `postings` (`accountId`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `subscriptions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `logoUrl` TEXT, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `billingCycle` TEXT NOT NULL, `nextRenewalDate` INTEGER NOT NULL, `accountId` TEXT NOT NULL, `autoDebit` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `category` TEXT NOT NULL, `status` TEXT NOT NULL, `hasFreeTrial` INTEGER NOT NULL, `trialDays` INTEGER NOT NULL, `trialEndsAt` INTEGER NOT NULL, `totalPaidCount` INTEGER NOT NULL, `totalSpent` REAL NOT NULL, `reminderEnabled` INTEGER NOT NULL, `reminderLeadDays` INTEGER NOT NULL, `reminderDailyRepeat` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_accountId` ON `subscriptions` (`accountId`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `assets` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `type` TEXT NOT NULL, `name` TEXT NOT NULL, `weightGrams` REAL NOT NULL, `purity` TEXT NOT NULL, `principalAmount` REAL NOT NULL, `annualRate` REAL NOT NULL, `purchasePrice` REAL NOT NULL, `startDate` INTEGER NOT NULL, `maturityDate` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `live_market_rates` (`id` TEXT NOT NULL, `gold24k` REAL NOT NULL, `gold21k` REAL NOT NULL, `gold18k` REAL NOT NULL, `silver999` REAL NOT NULL, `silver925` REAL NOT NULL, `silver900` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `portfolio_history` (`id` TEXT NOT NULL, `date` INTEGER NOT NULL, `totalPortfolioValue` REAL NOT NULL, PRIMARY KEY(`id`))")

            sqlDb.execSQL("INSERT INTO journal_entries VALUES ('je_1', 'user_abc', 1000, 'Parent', 'EXPENSE', 1000, 1000, 0, 0)")
            sqlDb.execSQL("INSERT INTO journal_entries VALUES ('je_deleted', 'user_abc', 1000, 'Deleted Parent', 'EXPENSE', 1000, 1000, 0, 1)")
            sqlDb.execSQL("INSERT INTO postings VALUES ('post_matched', 'je_1', 'acc_1', 100.0, 1, 1000, 1000, 0, 0)")
            sqlDb.execSQL("INSERT INTO postings VALUES ('post_missing_live', 'missing_je', 'acc_1', 50.0, 0, 1000, 1000, 0, 0)")
            sqlDb.execSQL("INSERT INTO postings VALUES ('post_missing_tomb', 'missing_je', 'acc_1', 25.0, 0, 1000, 1000, 0, 1)")
            sqlDb.execSQL("INSERT INTO postings VALUES ('post_del_parent_live', 'je_deleted', 'acc_1', 75.0, 1, 1000, 1000, 0, 0)")
            sqlDb.execSQL("INSERT INTO postings VALUES ('post_del_parent_tomb', 'je_deleted', 'acc_1', 35.0, 1, 1000, 1000, 0, 1)")
            sqlDb.version = 26
        }

        val migratedDb = PiggyLedgerDatabase.buildInstance(context, dbName, allowMainThreadQueries = true)

        try {
            val postings = migratedDb.piggyLedgerDao().getAllPostingsSync().associateBy { it.id }
            assertEquals("user_abc", postings["post_matched"]?.userId)
            assertEquals("", postings["post_missing_live"]?.userId)
            assertEquals("", postings["post_missing_tomb"]?.userId)
            assertEquals("user_abc", postings["post_del_parent_live"]?.userId)
            assertEquals("user_abc", postings["post_del_parent_tomb"]?.userId)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun openOrRecoverDatabase_movesCorruptDbAndSidecarsWithoutOverwritingEarlierBackup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_corrupt_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        val parent = dbFile.parentFile!!
        parent.mkdirs()

        try {
            // 1. Seed a genuinely corrupt DB file and recover via buildInstance + QuarantineAwareOpenHelperFactory
            dbFile.writeBytes("not a sqlite file at all".toByteArray())

            val factory = {
                PiggyLedgerDatabase.buildInstance(context, dbName, allowMainThreadQueries = true)
            }

            val recovered = PiggyLedgerDatabase.openOrRecoverDatabase(context, dbName, factory)
            try {
                assertTrue(recovered.openHelper.writableDatabase.isOpen)
                val backupDir = File(context.noBackupFilesDir, "corrupt_db_backups")
                val firstMainBackups = backupDir.listFiles { _, name -> name.startsWith("$dbName.corrupt.") }?.toList().orEmpty()
                assertEquals(1, firstMainBackups.size)
                assertTrue(firstMainBackups.first().readText().contains("not a sqlite file"))
            } finally {
                recovered.close()
            }

            // 2. Quarantine all sidecar files (-wal, -shm, -journal) with an explicit fixed timestamp,
            //    and verify a second quarantine at the exact same timestamp does not overwrite the first.
            val backupDir = File(context.noBackupFilesDir, "corrupt_db_backups")
            dbFile.writeText("first corrupt copy")
            File(parent, "$dbName-wal").writeBytes(byteArrayOf(1, 2, 3))
            File(parent, "$dbName-shm").writeBytes(byteArrayOf(4, 5, 6))
            File(parent, "$dbName-journal").writeBytes(byteArrayOf(7, 8, 9))
            val backup1 = PiggyLedgerDatabase.quarantineCorruptDatabaseFiles(context, dbName, timestampMs = 42_000L)

            assertNotNull(backup1)
            assertTrue(backup1!!.exists())
            assertFalse(File(parent, "$dbName-wal").exists())
            assertFalse(File(parent, "$dbName-shm").exists())
            assertFalse(File(parent, "$dbName-journal").exists())
            assertTrue(File(backupDir, "$dbName-wal.corrupt.42000").exists())
            assertTrue(File(backupDir, "$dbName-shm.corrupt.42000").exists())
            assertTrue(File(backupDir, "$dbName-journal.corrupt.42000").exists())

            dbFile.writeText("second corrupt copy")
            val backup2 = PiggyLedgerDatabase.quarantineCorruptDatabaseFiles(context, dbName, timestampMs = 42_000L)
            assertNotNull(backup2)
            assertTrue(backup1.exists())
            assertTrue(backup2!!.exists())
            assertFalse(backup1.name == backup2.name)
            assertEquals("first corrupt copy", backup1.readText())
            assertEquals("second corrupt copy", backup2.readText())
        } finally {
            parent.listFiles { _, name -> name.startsWith(dbName) }?.forEach { it.delete() }
            File(context.noBackupFilesDir, "corrupt_db_backups")
                .listFiles { _, name -> name.startsWith(dbName) }
                ?.forEach { it.delete() }
        }
    }

    @Test
    fun openOrRecoverDatabase_doesNotDeleteOnNonCorruptionFailure_andMatchesWrappedCorruption() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_noncorrupt_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        try {
            dbFile.writeText("precious-user-data")
            val fakeFailDb = Room.databaseBuilder(context, PiggyLedgerDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()

            var threw = false
            try {
                PiggyLedgerDatabase.openOrRecoverDatabase(context, dbName) {
                    throw IllegalStateException("Migration schema mismatch")
                }
            } catch (e: IllegalStateException) {
                threw = true
            } finally {
                fakeFailDb.close()
            }

            assertTrue(threw)
            assertTrue(dbFile.exists())
            assertEquals("precious-user-data", dbFile.readText())
            assertEquals(
                emptyList<File>(),
                dbFile.parentFile?.listFiles { _, name -> name.startsWith("$dbName.corrupt.") }?.toList().orEmpty()
            )

            // Wrapped SQLiteDatabaseCorruptException must still be recognized via cause chain
            val wrapped = RuntimeException("wrapper", IllegalStateException("mid", SQLiteDatabaseCorruptException("bad page")))
            assertTrue(PiggyLedgerDatabase.isCorruptionException(wrapped))
        } finally {
            dbFile.parentFile?.listFiles { _, name -> name.startsWith(dbName) }?.forEach { it.delete() }
        }
    }

    @Test
    fun softDeleteAccountAndDetach_clearsSubscriptionAccountIdToEmptyStringWithoutCrash() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.piggyLedgerDao()

        try {
            val acc = Account(
                id = "acc-del-1",
                userId = "u1",
                name = "Main Card",
                type = AccountType.CARD,
                icon_color = "#112233",
                currency = "EGP",
                starting_balance = 1000.0,
                current_balance = 1000.0,
                isSynced = true
            )
            dao.insertAccount(acc)
            dao.insertSubscription(
                SubscriptionEntity(
                    id = "sub-linked-1",
                    userId = "u1",
                    name = "Netflix",
                    amount = 200.0,
                    accountId = acc.id,
                    autoDebit = true,
                    isSynced = true
                )
            )
            dao.insertLoan(
                Loan(
                    id = "loan-linked-1",
                    userId = "u1",
                    type = LoanType.LENT,
                    amount = 300.0,
                    contactName = "Ali",
                    note = "",
                    accountId = acc.id,
                    isSynced = true
                )
            )

            dao.softDeleteAccountAndDetach(acc.id, updatedAt = 9999L)

            val subAfter = dao.getSubscriptionByIdSync("sub-linked-1")
            assertNotNull(subAfter)
            assertEquals("", subAfter!!.accountId)
            assertFalse(subAfter.autoDebit)
            assertFalse(subAfter.isSynced)

            val loanAfter = dao.getLoanById("loan-linked-1")
            assertNotNull(loanAfter)
            assertEquals(null, loanAfter!!.accountId)
            assertFalse(loanAfter.isSynced)

            val accAfter = dao.getAllAccountsSync().first { it.id == acc.id }
            assertTrue(accAfter.is_deleted)
            assertFalse(accAfter.isSynced)
        } finally {
            db.close()
        }
    }
}
