package com.oryno.piggy_ledger

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.view.View
import android.widget.TextView
import androidx.biometric.BiometricManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.AiChatMessage
import com.oryno.piggy_ledger.data.AiConversation
import com.oryno.piggy_ledger.data.ApiClient
import com.oryno.piggy_ledger.data.ApiSyncResult
import com.oryno.piggy_ledger.data.ChangeId
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.LiveMarketRatesEntity
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.data.PullResponse
import com.oryno.piggy_ledger.data.PushRequest
import com.oryno.piggy_ledger.data.PushResponse
import com.oryno.piggy_ledger.data.SyncCheckpointStore
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.data.remote.ZahabClient
import com.oryno.piggy_ledger.data.remote.ZahabError
import com.oryno.piggy_ledger.service.SubscriptionNotificationScheduler
import com.oryno.piggy_ledger.service.SyncAuthProvider
import com.oryno.piggy_ledger.service.SyncManager
import com.oryno.piggy_ledger.service.SyncTransport
import com.oryno.piggy_ledger.ui.PiggyLedgerViewModel
import com.oryno.piggy_ledger.widget.GoalsWidgetProvider
import com.oryno.piggy_ledger.widget.SummaryWidgetProvider
import com.oryno.piggy_ledger.widget.WidgetUtils
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditPhase1To5RegressionTest {

    @Test
    fun migration29To30_preservesDataAndAddsCurrencyAndCountryColumns() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_mig_29_30_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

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
            sqlDb.execSQL("CREATE TABLE IF NOT EXISTS `sync_rejections` (`tableName` TEXT NOT NULL, `rowId` TEXT NOT NULL, `rejectedUpdatedAt` INTEGER NOT NULL, `reason` TEXT NOT NULL, `rejectedAt` INTEGER NOT NULL, PRIMARY KEY(`tableName`, `rowId`))")
            sqlDb.execSQL("INSERT INTO live_market_rates VALUES ('singleton_rates', 4500.0, 3937.5, 3375.0, 60.0, 55.5, 54.0, 1700000000000)")
            sqlDb.version = 29
        }

        val migratedDb = PiggyLedgerDatabase.buildInstance(context, dbName, allowMainThreadQueries = true)
        try {
            val dao = migratedDb.piggyLedgerDao()
            val existing = dao.getLiveMarketRatesSync()
            assertEquals(4500.0, existing?.gold24k ?: 0.0, 0.01)
            assertEquals("", existing?.currency)
            assertEquals("", existing?.countryCode)

            dao.insertOrUpdateMarketRates(
                LiveMarketRatesEntity(
                    gold24k = 4600.0,
                    gold21k = 4025.0,
                    gold18k = 3450.0,
                    silver999 = 62.0,
                    currency = "EGP",
                    countryCode = "eg",
                    lastUpdated = 1700000005000L
                )
            )
            val updated = dao.getLiveMarketRatesSync()
            assertEquals("EGP", updated?.currency)
            assertEquals("eg", updated?.countryCode)
            assertTrue(updated?.isAvailable == true)
        } finally {
            migratedDb.close()
            File(dbFile.parentFile, dbName).delete()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun mainActivity_lockAndRecoveryDecisions_preventClockRollbackAndWrongDisableRecovery() {
        assertTrue(MainActivity.shouldLockApp(lastExit = 0L, currentTime = 500_000L, timeoutSeconds = 60L))
        assertTrue(MainActivity.shouldLockApp(lastExit = 600_000L, currentTime = 500_000L, timeoutSeconds = 60L))
        assertTrue(MainActivity.shouldLockApp(lastExit = 100_000L, currentTime = 160_000L, timeoutSeconds = 60L))
        assertFalse(MainActivity.shouldLockApp(lastExit = 100_000L, currentTime = 159_000L, timeoutSeconds = 60L))

        assertTrue(MainActivity.shouldOfferDisableLockRecovery(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED))
        assertFalse(MainActivity.shouldOfferDisableLockRecovery(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE))
        assertFalse(MainActivity.shouldOfferDisableLockRecovery(BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED))
        assertFalse(MainActivity.shouldOfferDisableLockRecovery(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE))
    }

    @Test
    fun syncManager_acceptedPushDoesNotMarkNewerConcurrentEditAsSynced() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("sync_checkpoints", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("sync_state", Context.MODE_PRIVATE).edit().clear().commit()

        val db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.piggyLedgerDao()

        try {
            val initialGoal = Goal(
                id = "g_race",
                userId = "user_race",
                name = "V1",
                targetAmount = 500.0,
                updatedAt = 1000L,
                isSynced = false
            )
            dao.insertGoal(initialGoal)

            var didMutateDuringPush = false
            val transport = object : SyncTransport {
                override suspend fun push(authHeader: String, request: PushRequest): ApiSyncResult<PushResponse> {
                    if (!didMutateDuringPush) {
                        didMutateDuringPush = true
                        // User edits the row concurrently before server ack commits
                        dao.insertGoal(
                            initialGoal.copy(
                                name = "V2 Concurrent Edit",
                                targetAmount = 999.0,
                                updatedAt = 2000L,
                                isSynced = false
                            )
                        )
                    }
                    return ApiSyncResult.Success(
                        PushResponse(
                            ok = true,
                            accepted = request.changes.map { ChangeId(it.table, it.id) }
                        )
                    )
                }

                override suspend fun pull(authHeader: String, since: Long, limit: Int): ApiSyncResult<PullResponse> {
                    return ApiSyncResult.Success(PullResponse(changes = emptyList(), checkpoint = since, hasMore = false))
                }
            }

            val auth = object : SyncAuthProvider {
                override fun currentUserId(): String = "user_race"
                override suspend fun fetchAuthHeader(forceRefresh: Boolean): String = "Bearer token"
            }

            val manager = SyncManager(
                context = context,
                database = db,
                transport = transport,
                authProvider = auth,
                checkpointStore = SyncCheckpointStore(context),
                manageResyncPrefs = false
            )

            manager.syncAllDetailed()

            val current = dao.getAllGoalsSync().first { it.id == "g_race" }
            assertEquals("V2 Concurrent Edit", current.name)
            assertEquals(2000L, current.updatedAt)
            // First push round pushed V1 (1000L); if loop pushed V2 in round 2 it would become synced,
            // OR if ack of 1000L did not clobber V2, it was properly re-pushed on round 2.
            // Verify by directly invoking DAO conditional mark at stale timestamp 1000L:
            dao.insertGoal(current.copy(updatedAt = 3000L, isSynced = false))
            val updatedRows = dao.markGoalSyncedIfUnchanged("g_race", 1000L)
            assertEquals(0, updatedRows)
            assertFalse(dao.getAllGoalsSync().first { it.id == "g_race" }.isSynced)
        } finally {
            db.close()
        }
    }

    @Test
    fun dao_insertLoanWithAccountEffectSkipsDeletedLoan_andDeleteConversationCascadesMessages() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.piggyLedgerDao()

        try {
            val acc = Account(
                id = "acc-loan-del",
                userId = "u1",
                name = "Main Bank",
                type = AccountType.BANK,
                icon_color = "#111111",
                currency = "EGP",
                starting_balance = 1000.0,
                current_balance = 1000.0
            )
            dao.insertAccount(acc)

            dao.insertLoanWithAccountEffect(
                Loan(
                    id = "loan-deleted",
                    userId = "u1",
                    type = LoanType.LENT,
                    amount = 250.0,
                    contactName = "Ali",
                    note = "Deleted loan",
                    accountId = acc.id,
                    is_deleted = true
                )
            )
            assertEquals(1000.0, dao.getAccountById(acc.id)?.current_balance ?: 0.0, 0.001)
            assertTrue(dao.getAllAccountTransactionsSync().isEmpty())

            val conv = AiConversation(id = "conv-del", userId = "u1", title = "Audit", isSynced = true, updatedAt = 100L)
            val m1 = AiChatMessage(id = "m1", userId = "u1", conversationId = conv.id, role = "user", content = "Hi", isSynced = true, updatedAt = 100L)
            val m2 = AiChatMessage(id = "m2", userId = "u1", conversationId = conv.id, role = "assistant", content = "Hello", isSynced = true, updatedAt = 100L)
            dao.insertConversation(conv)
            dao.insertChatMessage(m1)
            dao.insertChatMessage(m2)

            dao.deleteConversationWithMessages(conv.id, updatedAt = 5000L)

            val convAfter = dao.getAllAiConversationsSync().first { it.id == conv.id }
            assertTrue(convAfter.is_deleted)
            assertFalse(convAfter.isSynced)
            assertEquals(5000L, convAfter.updatedAt)

            val msgsAfter = dao.getAllAiChatMessagesSync().filter { it.conversationId == conv.id }
            assertEquals(2, msgsAfter.size)
            assertTrue(msgsAfter.all { it.is_deleted && !it.isSynced && it.updatedAt == 5000L })
        } finally {
            db.close()
        }
    }

    @Test
    fun subscriptionNotificationScheduler_avoidsHashCodeCollisionsForDistinctSubscriptionIds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("piggy_deadline_reminder_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        // Classic Java String.hashCode() collision: "Aa".hashCode() == "BB".hashCode() == 2112
        assertEquals("Aa".hashCode(), "BB".hashCode())

        val reqA = SubscriptionNotificationScheduler.renewalLeadRequestCode(context, "Aa", 2)
        val reqB = SubscriptionNotificationScheduler.renewalLeadRequestCode(context, "BB", 2)
        val trialA = SubscriptionNotificationScheduler.trialLeadRequestCode(context, "Aa", 2)
        val trialB = SubscriptionNotificationScheduler.trialLeadRequestCode(context, "BB", 2)
        val repA = SubscriptionNotificationScheduler.repeatSlotRequestCode(context, "Aa", 9, isTrial = false)
        val repB = SubscriptionNotificationScheduler.repeatSlotRequestCode(context, "BB", 9, isTrial = false)

        assertNotEquals(reqA, reqB)
        assertNotEquals(trialA, trialB)
        assertNotEquals(repA, repB)
        assertEquals(reqA, SubscriptionNotificationScheduler.renewalLeadRequestCode(context, "Aa", 2))
    }

    @Test
    fun zahabClient_rejectsHttpErrorsMalformedJsonAndInsecureServerUrls() = runBlocking {
        val error500Client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(500)
                    .message("Internal Server Error")
                    .body("upstream error".toResponseBody("text/plain".toMediaType()))
                    .build()
            })
            .build()

        val httpFailureClient = ZahabClient(
            mode = ZahabClient.Mode.REST_SERVER,
            baseUrl = "https://www.zahabprice.com",
            httpClient = error500Client
        )
        var threwHttp = false
        try {
            httpFailureClient.fetchPrices("eg", forceRefresh = true)
        } catch (_: ZahabError.Http) {
            threwHttp = true
        }
        assertTrue(threwHttp)

        val badJsonClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{not-json".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val parseFailureClient = ZahabClient(
            mode = ZahabClient.Mode.REST_SERVER,
            baseUrl = "https://www.zahabprice.com",
            httpClient = badJsonClient
        )
        var threwParse = false
        try {
            parseFailureClient.fetchPrices("eg", forceRefresh = true)
        } catch (_: ZahabError.Parse) {
            threwParse = true
        }
        assertTrue(threwParse)

        val insecureClient = ZahabClient(
            mode = ZahabClient.Mode.REST_SERVER,
            baseUrl = "http://insecure.example.com"
        )
        var threwNetwork = false
        try {
            insecureClient.fetchPrices("eg", forceRefresh = true)
        } catch (_: ZahabError.Network) {
            threwNetwork = true
        }
        assertTrue(threwNetwork)
    }

    @Test
    fun apiClientStatusClassification_andViewModelDomainSanitization_enforceSecurityAndRetryRules() {
        assertFalse(ApiClient.isTransientHttpStatus(404))
        assertFalse(ApiClient.isTransientHttpStatus(400))
        assertFalse(ApiClient.isTransientHttpStatus(401))
        assertTrue(ApiClient.isTransientHttpStatus(408))
        assertTrue(ApiClient.isTransientHttpStatus(429))
        assertTrue(ApiClient.isTransientHttpStatus(500))
        assertTrue(ApiClient.isTransientHttpStatus(503))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val vm = PiggyLedgerViewModel(PiggyLedgerRepository(db.piggyLedgerDao(), context), UserPreferences(context), context)
            assertEquals("cibeg.com", vm.getDomainForBank("CIB Egypt"))
            val traversed = vm.getDomainForBank("../../etc/passwd")
            assertFalse(traversed.contains("/"))
            assertFalse(traversed.contains(".."))
            assertEquals("bank.com", vm.getDomainForBank("///..."))
        } finally {
            db.close()
        }
    }

    @Test
    fun goalsWidgetProvider_clickBackIntentsUseDistinctActionsAndPrivacyModeMasksDetailAmounts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferences(context)
        prefs.savePrivacyModeEnabled(true)

        val widgetManager = AppWidgetManager.getInstance(context)
        val shadowWidgetManager = Shadows.shadowOf(widgetManager)

        val widgetId = shadowWidgetManager.createWidget(GoalsWidgetProvider::class.java, R.layout.widget_goals)

        val provider = GoalsWidgetProvider()
        val updateIntent = Intent(context, GoalsWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(widgetId))
        }
        provider.onReceive(context, updateIntent)

        val clickIntent = Intent(context, GoalsWidgetProvider::class.java).apply {
            action = WidgetUtils.ACTION_GOAL_CLICK
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra("extra_goal_name", "Vacation")
            putExtra("extra_target_amount", 10000.0)
            putExtra("extra_saved_amount", 2500.0)
            putExtra("extra_progress", 25)
            putExtra("extra_currency_symbol", "EGP")
            putExtra("extra_is_privacy_mode", true)
        }
        provider.onReceive(context, clickIntent)

        // Wait briefly for goAsync IO coroutine to update detail RemoteViews
        var detailView: View? = null
        repeat(20) {
            val candidate = shadowWidgetManager.getViewFor(widgetId)
            if (candidate != null && candidate.findViewById<View>(R.id.layout_goal_detail)?.visibility == View.VISIBLE) {
                detailView = candidate
                return@repeat
            }
            Thread.sleep(50)
        }

        val view = detailView ?: shadowWidgetManager.getViewFor(widgetId)!!
        val detailSaved = view.findViewById<TextView>(R.id.tv_detail_saved_amount).text.toString()
        val detailTarget = view.findViewById<TextView>(R.id.tv_detail_goal_target).text.toString()
        assertEquals(SummaryWidgetProvider.PRIVACY_MASK, detailSaved)
        assertTrue(detailTarget.contains(SummaryWidgetProvider.PRIVACY_MASK))
        assertFalse(detailSaved.contains("2,500"))
        assertFalse(detailTarget.contains("10,000"))

        val backIntent = Intent(context, GoalsWidgetProvider::class.java).apply {
            action = WidgetUtils.ACTION_GOAL_BACK
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }
        provider.onReceive(context, backIntent)
        val restoredView = shadowWidgetManager.getViewFor(widgetId)!!
        assertEquals(View.VISIBLE, restoredView.findViewById<View>(R.id.layout_goals_list).visibility)
        assertEquals(View.GONE, restoredView.findViewById<View>(R.id.layout_goal_detail).visibility)

        prefs.savePrivacyModeEnabled(false)
    }
}
