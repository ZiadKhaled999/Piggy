package com.oryno.piggy_ledger.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.service.SyncManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch2DataLossTests {

    @Test
    fun migration28To29_createsSyncRejectionsTableAndOpensValidV29Db() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_28_29_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create genuine v28 schema (all 18 v28 tables)
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlDb ->
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `goals` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `targetAmount` REAL NOT NULL, `backedByAssetId` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `goalId` TEXT NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `deadline` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `loans` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `contactName` TEXT NOT NULL, `phone` TEXT, `email` TEXT, `photoUri` TEXT, `social` TEXT, `note` TEXT NOT NULL, `isPaidOff` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `deadline` INTEGER, `accountId` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `loan_payments` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `loanId` TEXT NOT NULL, `amount` REAL NOT NULL, `timestamp` INTEGER NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_loanId` ON `loan_payments` (`loanId`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `icon_color` TEXT NOT NULL, `icon_name` TEXT NOT NULL, `logo_url` TEXT, `local_logo_path` TEXT, `currency` TEXT NOT NULL, `starting_balance` REAL NOT NULL, `current_balance` REAL NOT NULL, `exclude_from_all` INTEGER NOT NULL, `credit_limit` REAL, `available_credit` REAL, `payment_due_day` INTEGER, `card_numbers` TEXT, `bank_account_no` TEXT, `provider` TEXT, `insta_pay_fee` INTEGER NOT NULL, `label` TEXT, `goldWeightGrams` REAL, `goldKarat` INTEGER, `isAutoUpdateGoldPrice` INTEGER NOT NULL, `certificatePrincipal` REAL, `certificateInterestRate` REAL, `certificatePayoutFrequency` TEXT, `isSystemAccount` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `account_transactions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `account_id` TEXT NOT NULL, `amount` REAL NOT NULL, `merchant` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `source` TEXT NOT NULL, `sourceKey` TEXT DEFAULT NULL, `reference` TEXT DEFAULT NULL, `duplicateGroupId` TEXT DEFAULT NULL, `needsReview` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`account_id`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_account_id` ON `account_transactions` (`account_id`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `pending_transactions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `amount` REAL NOT NULL, `merchant` TEXT NOT NULL, `raw_sms_body` TEXT NOT NULL, `sender` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `source` TEXT NOT NULL DEFAULT 'AUTOMATIC_SMS', `notificationPackage` TEXT DEFAULT NULL, `sourceKey` TEXT DEFAULT NULL, `reference` TEXT DEFAULT NULL, `duplicateGroupId` TEXT DEFAULT NULL, `needsReview` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `ai_chat_messages` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `conversationId` TEXT NOT NULL, `role` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `ai_conversations` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `title` TEXT NOT NULL, `isPinned` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `user_preferences` (`userId` TEXT NOT NULL, `hasOnboarded` INTEGER NOT NULL, `hasLanguageSelected` INTEGER NOT NULL, `hasHeardAboutUs` INTEGER NOT NULL, `personalizedIntent` INTEGER NOT NULL, `personalizedIntensity` INTEGER NOT NULL, `savingMode` TEXT NOT NULL, `customIdentifiersJson` TEXT NOT NULL, `isBiometricLockEnabled` INTEGER NOT NULL, `isScreenshotProtectionEnabled` INTEGER NOT NULL, `isPremium` INTEGER NOT NULL, `premiumExpiryTimestamp` INTEGER NOT NULL, `isLifetimePremium` INTEGER NOT NULL, `preferredAccountId` TEXT, `appCurrency` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`userId`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `streak_dates` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `dateStr` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `onboarding_answers` (`id` TEXT NOT NULL, `userId` TEXT, `key` TEXT NOT NULL, `value` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `journal_entries` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `date` INTEGER NOT NULL, `description` TEXT NOT NULL, `type` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `postings` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL DEFAULT '', `journalEntryId` TEXT NOT NULL, `accountId` TEXT NOT NULL, `amount` REAL NOT NULL, `isDebit` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_postings_journalEntryId` ON `postings` (`journalEntryId`)")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_postings_accountId` ON `postings` (`accountId`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `subscriptions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `logoUrl` TEXT, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `billingCycle` TEXT NOT NULL, `nextRenewalDate` INTEGER NOT NULL, `accountId` TEXT NOT NULL, `autoDebit` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `category` TEXT NOT NULL, `status` TEXT NOT NULL, `hasFreeTrial` INTEGER NOT NULL, `trialDays` INTEGER NOT NULL, `trialEndsAt` INTEGER NOT NULL, `totalPaidCount` INTEGER NOT NULL, `totalSpent` REAL NOT NULL, `reminderEnabled` INTEGER NOT NULL, `reminderLeadDays` INTEGER NOT NULL, `reminderDailyRepeat` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE INDEX IF NOT EXISTS `index_subscriptions_accountId` ON `subscriptions` (`accountId`)")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `assets` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `type` TEXT NOT NULL, `name` TEXT NOT NULL, `weightGrams` REAL NOT NULL, `purity` TEXT NOT NULL, `principalAmount` REAL NOT NULL, `annualRate` REAL NOT NULL, `purchasePrice` REAL NOT NULL, `startDate` INTEGER NOT NULL, `maturityDate` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, `is_deleted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `live_market_rates` (`id` TEXT NOT NULL, `gold24k` REAL NOT NULL, `gold21k` REAL NOT NULL, `gold18k` REAL NOT NULL, `silver999` REAL NOT NULL, `silver925` REAL NOT NULL, `silver900` REAL NOT NULL, `lastUpdated` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `portfolio_history` (`id` TEXT NOT NULL, `date` INTEGER NOT NULL, `totalPortfolioValue` REAL NOT NULL, PRIMARY KEY(`id`))")
            sqlDb.execSQL("INSERT INTO goals VALUES ('g_existing', 'user_1', 'Old Goal', 500.0, NULL, 100, 100, 1, 0)")
            sqlDb.version = 28
        }

        val migratedDb = PiggyLedgerDatabase.buildInstance(context, dbName, allowMainThreadQueries = true)
        try {
            val dao = migratedDb.piggyLedgerDao()
            assertEquals("Old Goal", dao.getAllGoalsSync().firstOrNull { it.id == "g_existing" }?.name)
            dao.upsertSyncRejections(
                listOf(
                    SyncRejectionEntity(
                        tableName = "goals",
                        rowId = "g_existing",
                        rejectedUpdatedAt = 100L,
                        reason = "invalid_target",
                        rejectedAt = 999L
                    )
                )
            )
            val stored = dao.getAllSyncRejectionsSync()
            assertEquals(1, stored.size)
            assertEquals("invalid_target", stored.first().reason)
        } finally {
            migratedDb.close()
            File(dbFile.parentFile, dbName).delete()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun logoutGuard_blocksPreferenceWriteBackAndLateCallbacks_andAllowsLocalUserAfterLogout() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.piggyLedgerDao()

        try {
            val userPrefs = UserPreferences(context)
            // Ensure clean state from any prior run
            UserPreferences.endLogout()

            val preLogoutEpoch = UserPreferences.authSessionEpoch.get()
            assertFalse(UserPreferences.isLogoutInProgress())
            assertFalse(UserPreferences.isWriteBlockedForSession(preLogoutEpoch))

            // Start logout: increments epoch and blocks syncPreferencesToDb
            UserPreferences.beginLogout()
            assertTrue(UserPreferences.isLogoutInProgress())
            assertTrue(UserPreferences.isWriteBlockedForSession(preLogoutEpoch))

            // Calling syncPreferencesToDb while logout is active must NOT write user_preferences
            userPrefs.saveAuthentication(false, "", "", syncToDb = false)
            userPrefs.syncPreferencesToDb(db)
            assertNull(dao.getUserPreferencesByUserId("local_user"))

            // Late callback from pre-logout epoch remains blocked even during/after logout
            val postEndEpoch = UserPreferences.authSessionEpoch.get()
            assertTrue(UserPreferences.isWriteBlockedForSession(preLogoutEpoch))

            UserPreferences.endLogout()
            assertFalse(UserPreferences.isLogoutInProgress())
            assertTrue(UserPreferences.isWriteBlockedForSession(preLogoutEpoch))
            assertFalse(UserPreferences.isWriteBlockedForSession(postEndEpoch))

            // Legitimate signed-out local user preference updates work normally after endLogout()
            userPrefs.syncPreferencesToDb(db)
            val localPrefs = dao.getUserPreferencesByUserId("local_user")
            assertEquals("local_user", localPrefs?.userId)

            // SyncManager.withSyncLock serializes concurrent sections
            val firstStarted = CompletableDeferred<Unit>()
            var secondRanWhileFirstHeld = false
            var firstCompleted = false

            val job1 = async {
                SyncManager.withSyncLock {
                    firstStarted.complete(Unit)
                    delay(80)
                    firstCompleted = true
                }
            }
            val job2 = async {
                firstStarted.await()
                SyncManager.withSyncLock {
                    secondRanWhileFirstHeld = !firstCompleted
                }
            }
            job1.await()
            job2.await()
            assertFalse(secondRanWhileFirstHeld)
        } finally {
            UserPreferences.endLogout()
            db.close()
        }
    }

    @Test
    fun csvRoundTrip_stripsFormulaGuardsWithoutCorruptingApostrophes() {
        val accounts = listOf(
            Account(
                id = "acc-1",
                name = "=SUM(A1:A2)",
                type = AccountType.CASH,
                icon_color = "#111111",
                currency = "EGP",
                starting_balance = 100.0,
                current_balance = 100.0
            )
        )
        val goals = listOf(
            Goal(id = "g-1", name = "O'Brien's 'Reserve'", targetAmount = 2500.0, createdAt = 1_700_000_000_000L)
        )
        val txs = listOf(
            Transaction(id = "tx-1", goalId = "g-1", amount = 150.0, note = "-Initial deposit", timestamp = 1_700_000_001_000L)
        )
        val loans = listOf(
            Loan(id = "l-1", type = LoanType.LENT, amount = 300.0, contactName = "@friend", phone = "+201001234567", note = "+Note")
        )
        val acctTxs = listOf(
            AccountTransaction(id = "at-1", account_id = "acc-1", amount = -50.0, merchant = "@cafe, downtown", timestamp = 1_700_000_002_000L, source = "MANUAL")
        )

        val csv = BackupHelper.generateFullCsv(
            goals = goals,
            transactions = txs,
            loans = loans,
            loanPayments = emptyList(),
            accounts = accounts,
            accountTransactions = acctTxs,
            pendingTransactions = emptyList(),
            streakDates = emptySet()
        )
        val parsed = BackupHelper.parseFullCsv(csv)

        assertEquals("=SUM(A1:A2)", parsed.accounts.single().name)
        assertEquals("O'Brien's 'Reserve'", parsed.goals.single().name)
        assertEquals("-Initial deposit", parsed.transactions.single().note)
        assertEquals("@friend", parsed.loans.single().contactName)
        assertEquals("+201001234567", parsed.loans.single().phone)
        assertEquals("+Note", parsed.loans.single().note)
        assertEquals("@cafe, downtown", parsed.accountTransactions.single().merchant)
    }

    @Test
    fun excelRoundTrip_preservesRawIdsAndEpochTimestampsAcrossDuplicateNames() {
        val accounts = listOf(
            Account(id = "acc-1", name = "Wallet", type = AccountType.CASH, icon_color = "#1", currency = "EGP", starting_balance = 500.0, current_balance = 500.0),
            Account(id = "acc-2", name = "Wallet", type = AccountType.BANK, icon_color = "#2", currency = "USD", starting_balance = 200.0, current_balance = 200.0)
        )
        val acctTxs = listOf(
            AccountTransaction(id = "at-2", account_id = "acc-2", amount = -45.5, merchant = "Coffee & Bagel", timestamp = 1_712_345_678_901L, source = "MANUAL")
        )
        val goals = listOf(
            Goal(id = "g-1", name = "Trip", targetAmount = 1000.0, createdAt = 1_700_000_000_123L),
            Goal(id = "g-2", name = "Trip", targetAmount = 2000.0, createdAt = 1_700_000_000_456L)
        )
        val goalTxs = listOf(
            Transaction(id = "gt-2", goalId = "g-2", amount = 120.0, note = "Savings", timestamp = 1_710_000_000_789L, deadline = 1_720_000_000_001L)
        )
        val loans = listOf(
            Loan(id = "loan-1", type = LoanType.BORROWED, amount = 400.0, contactName = "Sami", note = "Lunch", timestamp = 1_711_000_000_333L, deadline = 1_730_000_000_444L, accountId = "acc-1")
        )

        val xml = BackupHelper.generateBeautifulExcel(
            goals = goals,
            transactions = goalTxs,
            loans = loans,
            loanPayments = emptyList(),
            accounts = accounts,
            accountTransactions = acctTxs,
            pendingTransactions = emptyList(),
            streakDates = emptySet()
        )
        val parsed = BackupHelper.parseFullExcelXml(xml)

        assertFalse(parsed.isLossy)
        assertEquals(0, parsed.ambiguousMatchCount)
        assertTrue(parsed.warnings.isEmpty())

        assertEquals("acc-2", parsed.accountTransactions.single().account_id)
        assertEquals(1_712_345_678_901L, parsed.accountTransactions.single().timestamp)
        assertEquals("Coffee & Bagel", parsed.accountTransactions.single().merchant)

        assertEquals(1_700_000_000_456L, parsed.goals.first { it.id == "g-2" }.createdAt)
        assertEquals("g-2", parsed.transactions.single().goalId)
        assertEquals(1_710_000_000_789L, parsed.transactions.single().timestamp)
        assertEquals(1_720_000_000_001L, parsed.transactions.single().deadline)

        assertEquals("acc-1", parsed.loans.single().accountId)
        assertEquals(1_711_000_000_333L, parsed.loans.single().timestamp)
        assertEquals(1_730_000_000_444L, parsed.loans.single().deadline)
    }

    @Test
    fun excelLegacyImport_flagsLossyAndAmbiguousMatchesWithoutDanglingForeignKeys() {
        val legacyXml = """
            <?xml version="1.0"?>
            <Workbook xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
              <Worksheet ss:Name="Account Transactions">
                <Table>
                  <Row>
                    <Cell><Data ss:Type="String">ID</Data></Cell>
                    <Cell><Data ss:Type="String">Account Name</Data></Cell>
                    <Cell><Data ss:Type="String">Amount (EGP)</Data></Cell>
                    <Cell><Data ss:Type="String">Merchant / Description</Data></Cell>
                    <Cell><Data ss:Type="String">Date &amp; Time</Data></Cell>
                    <Cell><Data ss:Type="String">Source</Data></Cell>
                  </Row>
                  <Row>
                    <Cell><Data ss:Type="String">at-unique</Data></Cell>
                    <Cell><Data ss:Type="String">Unique Bank</Data></Cell>
                    <Cell><Data ss:Type="Number">100.0</Data></Cell>
                    <Cell><Data ss:Type="String">Salary</Data></Cell>
                    <Cell><Data ss:Type="String">2025-02-01 10:15:30</Data></Cell>
                    <Cell><Data ss:Type="String">MANUAL</Data></Cell>
                  </Row>
                  <Row>
                    <Cell><Data ss:Type="String">at-ambig</Data></Cell>
                    <Cell><Data ss:Type="String">Shared Cash</Data></Cell>
                    <Cell><Data ss:Type="Number">-20.0</Data></Cell>
                    <Cell><Data ss:Type="String">Snack</Data></Cell>
                    <Cell><Data ss:Type="String">2025-02-01 11:00:00</Data></Cell>
                    <Cell><Data ss:Type="String">MANUAL</Data></Cell>
                  </Row>
                </Table>
              </Worksheet>
              <Worksheet ss:Name="Accounts">
                <Table>
                  <Row>
                    <Cell><Data ss:Type="String">ID</Data></Cell>
                    <Cell><Data ss:Type="String">Account Name</Data></Cell>
                    <Cell><Data ss:Type="String">Type</Data></Cell>
                    <Cell><Data ss:Type="String">Currency</Data></Cell>
                    <Cell><Data ss:Type="String">Starting Balance</Data></Cell>
                    <Cell><Data ss:Type="String">Current Balance</Data></Cell>
                    <Cell><Data ss:Type="String">Excluded</Data></Cell>
                    <Cell><Data ss:Type="String">Account / Card No</Data></Cell>
                    <Cell><Data ss:Type="String">Provider</Data></Cell>
                    <Cell><Data ss:Type="String">InstaPay Fee</Data></Cell>
                  </Row>
                  <Row>
                    <Cell><Data ss:Type="String">acc-u</Data></Cell>
                    <Cell><Data ss:Type="String">Unique Bank</Data></Cell>
                    <Cell><Data ss:Type="String">BANK</Data></Cell>
                    <Cell><Data ss:Type="String">EGP</Data></Cell>
                    <Cell><Data ss:Type="Number">0</Data></Cell>
                    <Cell><Data ss:Type="Number">100</Data></Cell>
                    <Cell><Data ss:Type="String">No</Data></Cell>
                    <Cell><Data ss:Type="String">-</Data></Cell>
                    <Cell><Data ss:Type="String">-</Data></Cell>
                    <Cell><Data ss:Type="String">No</Data></Cell>
                  </Row>
                  <Row>
                    <Cell><Data ss:Type="String">acc-c1</Data></Cell>
                    <Cell><Data ss:Type="String">Shared Cash</Data></Cell>
                    <Cell><Data ss:Type="String">CASH</Data></Cell>
                    <Cell><Data ss:Type="String">EGP</Data></Cell>
                    <Cell><Data ss:Type="Number">0</Data></Cell>
                    <Cell><Data ss:Type="Number">50</Data></Cell>
                    <Cell><Data ss:Type="String">No</Data></Cell>
                    <Cell><Data ss:Type="String">-</Data></Cell>
                    <Cell><Data ss:Type="String">-</Data></Cell>
                    <Cell><Data ss:Type="String">No</Data></Cell>
                  </Row>
                  <Row>
                    <Cell><Data ss:Type="String">acc-c2</Data></Cell>
                    <Cell><Data ss:Type="String">Shared Cash</Data></Cell>
                    <Cell><Data ss:Type="String">CASH</Data></Cell>
                    <Cell><Data ss:Type="String">EGP</Data></Cell>
                    <Cell><Data ss:Type="Number">0</Data></Cell>
                    <Cell><Data ss:Type="Number">50</Data></Cell>
                    <Cell><Data ss:Type="String">No</Data></Cell>
                    <Cell><Data ss:Type="String">-</Data></Cell>
                    <Cell><Data ss:Type="String">-</Data></Cell>
                    <Cell><Data ss:Type="String">No</Data></Cell>
                  </Row>
                </Table>
              </Worksheet>
            </Workbook>
        """.trimIndent()

        val parsed = BackupHelper.parseFullExcelXml(legacyXml)
        assertTrue(parsed.isLossy)
        assertEquals(1, parsed.ambiguousMatchCount)
        assertEquals(1, parsed.warnings.size)
        // Unique match resolved even when Account Transactions appeared before Accounts in XML
        assertEquals(1, parsed.accountTransactions.size)
        assertEquals("acc-u", parsed.accountTransactions.single().account_id)
    }

    @Test
    fun restoreFullBackup_isAtomic_rollsBackAllTablesOnForeignKeyFailure() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.piggyLedgerDao()
        val repository = PiggyLedgerRepository(dao, context)

        try {
            val existingAcc = Account(
                id = "acc-existing",
                userId = "u1",
                name = "Existing",
                type = AccountType.CASH,
                icon_color = "#000000",
                currency = "EGP",
                starting_balance = 100.0,
                current_balance = 100.0
            )
            dao.insertAccount(existingAcc)

            val brokenBackup = FullBackupData(
                goals = listOf(Goal(id = "g-new", name = "Should Roll Back", targetAmount = 500.0)),
                transactions = emptyList(),
                loans = emptyList(),
                accounts = listOf(
                    Account(
                        id = "acc-new",
                        name = "New Account",
                        type = AccountType.BANK,
                        icon_color = "#111111",
                        currency = "EGP",
                        starting_balance = 200.0,
                        current_balance = 200.0
                    )
                ),
                // Fails foreign key constraint against accounts(id)
                accountTransactions = listOf(
                    AccountTransaction(
                        id = "at-bad-fk",
                        account_id = "non_existent_account_id",
                        amount = 25.0,
                        merchant = "Test",
                        timestamp = 1000L,
                        source = "MANUAL"
                    )
                ),
                pendingTransactions = emptyList(),
                streakDates = emptySet()
            )

            var threwConstraint = false
            try {
                repository.restoreFullBackup(brokenBackup)
            } catch (_: SQLiteConstraintException) {
                threwConstraint = true
            }

            assertTrue(threwConstraint)
            assertEquals(listOf("acc-existing"), dao.getAllAccountsSync().map { it.id })
            assertTrue(dao.getAllGoalsSync().isEmpty())
            assertTrue(dao.getAllAccountTransactionsSync().isEmpty())
        } finally {
            db.close()
        }
    }
}
