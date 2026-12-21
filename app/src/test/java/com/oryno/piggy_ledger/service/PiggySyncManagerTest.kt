package com.oryno.piggy_ledger.service

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.AiChatMessage
import com.oryno.piggy_ledger.data.AiConversation
import com.oryno.piggy_ledger.data.ApiSyncResult
import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.ChangeId
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanPayment
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.data.PullResponse
import com.oryno.piggy_ledger.data.PushRequest
import com.oryno.piggy_ledger.data.PushResponse
import com.oryno.piggy_ledger.data.RejectedChange
import com.oryno.piggy_ledger.data.StreakDateEntity
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.data.SyncChange
import com.oryno.piggy_ledger.data.SyncCheckpointStore
import com.oryno.piggy_ledger.data.SyncRunStatus
import com.oryno.piggy_ledger.data.SystemAccountsHelper
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.UserPreferencesEntity
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PiggySyncManagerTest {

    private lateinit var context: Context
    private lateinit var db: PiggyLedgerDatabase
    private lateinit var dao: PiggyLedgerDao
    private lateinit var checkpointStore: SyncCheckpointStore
    private val appliedPrefsEntities = mutableListOf<UserPreferencesEntity>()
    private val rebuiltStreakSets = mutableListOf<Set<String>>()

    private val testJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private class FakeSyncAuthProvider(
        var userId: String? = "user_test_123",
        var initialToken: String? = "token_v1",
        var refreshedToken: String? = "token_v2"
    ) : SyncAuthProvider {
        var refreshCalls = 0
        override fun currentUserId(): String? = userId
        override suspend fun fetchAuthHeader(forceRefresh: Boolean): String? {
            if (forceRefresh) {
                refreshCalls++
                return refreshedToken?.let { "Bearer $it" }
            }
            return initialToken?.let { "Bearer $it" }
        }
    }

    private class FakeSyncTransport : SyncTransport {
        val pushRequests = mutableListOf<Pair<String, PushRequest>>()
        val pullCalls = mutableListOf<Triple<String, Long, Int>>()
        var pushHandler: (String, PushRequest) -> ApiSyncResult<PushResponse> = { _, req ->
            ApiSyncResult.Success(
                PushResponse(
                    ok = true,
                    accepted = req.changes.map { ChangeId(it.table, it.id) }
                )
            )
        }
        var pullHandler: (String, Long, Int) -> ApiSyncResult<PullResponse> = { _, since, _ ->
            ApiSyncResult.Success(
                PullResponse(
                    changes = emptyList(),
                    checkpoint = since,
                    hasMore = false
                )
            )
        }

        override suspend fun push(authHeader: String, request: PushRequest): ApiSyncResult<PushResponse> {
            pushRequests.add(authHeader to request)
            return pushHandler(authHeader, request)
        }

        override suspend fun pull(authHeader: String, since: Long, limit: Int): ApiSyncResult<PullResponse> {
            pullCalls.add(Triple(authHeader, since, limit))
            return pullHandler(authHeader, since, limit)
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("sync_checkpoints", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("sync_state", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.piggyLedgerDao()
        checkpointStore = SyncCheckpointStore(context)
        appliedPrefsEntities.clear()
        rebuiltStreakSets.clear()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createManager(
        transport: SyncTransport,
        authProvider: SyncAuthProvider = FakeSyncAuthProvider()
    ): SyncManager {
        return SyncManager(
            context = context,
            database = db,
            transport = transport,
            authProvider = authProvider,
            checkpointStore = checkpointStore,
            applyUserPreferencesToStore = { appliedPrefsEntities.add(it) },
            rebuildStreaksInPrefs = { rebuiltStreakSets.add(it) },
            refreshWidgets = {},
            manageResyncPrefs = false
        )
    }

    private inline fun <reified T> toJsonObj(value: T): JsonObject =
        testJson.encodeToJsonElement(value).jsonObject

    @Test
    fun push_ordersParentsBeforeChildren_attributesLocalUser_andExcludesSystemTemplates() = runBlocking {
        SystemAccountsHelper.ensureSystemAccountsCreated(dao)
        val goal = Goal(id = "g1", userId = "local_user", name = "Emergency Fund", targetAmount = 1000.0)
        val tx = Transaction(id = "t1", userId = "", goalId = "g1", amount = 250.0, note = "Deposit")
        val acc = Account(
            id = "a1", userId = "local_user", name = "Wallet",
            type = AccountType.CASH, icon_color = "#111111", currency = "EGP", starting_balance = 500.0
        )
        val asset = AssetEntity(id = "as1", userId = "local_user", type = AssetType.GOLD, name = "Bullion", weightGrams = 5.0, purchasePrice = 18000.0)
        val sub = SubscriptionEntity(id = "sub1", userId = "local_user", name = "Music", amount = 120.0, accountId = "a1")
        val je = JournalEntryEntity(id = "je1", userId = "local_user", description = "Buy Gold", type = JournalType.ASSET_BUY)
        val posting = PostingEntity(id = "post1", userId = "", journalEntryId = "je1", accountId = "as1", amount = 18000.0, isDebit = true)
        val conv = AiConversation(id = "conv1", userId = "local_user", title = "Budget Help")
        val msg = AiChatMessage(id = "msg1", userId = "local_user", conversationId = "conv1", role = "user", content = "Hello")

        dao.insertGoal(goal)
        dao.insertTransaction(tx)
        dao.insertAccount(acc)
        dao.insertAsset(asset)
        dao.insertSubscription(sub)
        dao.insertJournalEntry(je)
        dao.insertPosting(posting)
        dao.insertConversation(conv)
        dao.insertChatMessage(msg)

        val transport = FakeSyncTransport()
        val manager = createManager(transport)
        val result = manager.syncAllDetailed()

        assertTrue(result.ok)
        assertEquals(SyncRunStatus.SUCCESS, result.status)
        assertEquals(1, transport.pushRequests.size)

        val sentChanges = transport.pushRequests.first().second.changes
        val sentIds = sentChanges.map { "${it.table}:${it.id}" }

        // Fixed system template accounts must never be pushed
        assertFalse(sentIds.contains("accounts:${SystemAccountsHelper.SYS_UNCAT_EXPENSE_ID}"))
        assertFalse(sentIds.contains("accounts:${SystemAccountsHelper.SYS_UNCAT_INCOME_ID}"))
        assertFalse(sentIds.contains("accounts:${SystemAccountsHelper.SYS_OPENING_BALANCE_ID}"))

        // Parent before child guarantees
        assertTrue(sentIds.indexOf("goals:g1") < sentIds.indexOf("transactions:t1"))
        assertTrue(sentIds.indexOf("accounts:a1") < sentIds.indexOf("subscriptions:sub1"))
        assertTrue(sentIds.indexOf("journal_entries:je1") < sentIds.indexOf("postings:post1"))
        assertTrue(sentIds.indexOf("ai_conversations:conv1") < sentIds.indexOf("ai_chat_messages:msg1"))

        // Unowned rows must be attributed to authenticated userId
        assertEquals("user_test_123", dao.getGoalById("g1")?.let { dao.getAllGoalsSync().first { g -> g.id == "g1" }.userId })
        assertEquals("user_test_123", dao.getAllTransactions().first { it.id == "t1" }.userId)
        assertEquals("user_test_123", dao.getAllPostingsSync().first { it.id == "post1" }.userId)
        assertEquals(0, dao.getTotalUnsyncedCount())
    }

    @Test
    fun orphanQuarantine_filtersMissingAndDeletedParentsBeforePush() = runBlocking {
        // Parent loan deleted
        dao.insertLoan(Loan(id = "loan_deleted", userId = "user_test_123", type = LoanType.LENT, amount = 100.0, contactName = "A", note = "", is_deleted = true, isSynced = false))
        dao.insertLoanPayment(LoanPayment(id = "lp_orphan", userId = "user_test_123", loanId = "loan_deleted", amount = 50.0, isSynced = false))
        // Goal completely missing
        dao.insertTransaction(Transaction(id = "tx_orphan", userId = "user_test_123", goalId = "missing_goal", amount = 25.0, note = "n", isSynced = false))
        // Posting whose journal entry is missing
        dao.insertPosting(PostingEntity(id = "post_orphan", userId = "user_test_123", journalEntryId = "missing_je", accountId = "missing_acc", amount = 10.0, isDebit = true, isSynced = false))

        val transport = FakeSyncTransport()
        val manager = createManager(transport)
        val result = manager.syncAllDetailed()

        assertTrue(result.ok)
        assertEquals(3, result.quarantinedOrphans)

        val sent = transport.pushRequests.flatMap { it.second.changes }
        // Only loan_deleted tombstone is pushed; the 3 orphans are quarantined and never retried
        assertEquals(1, sent.size)
        assertEquals("loan_deleted", sent.first().id)
        assertEquals(0, dao.getTotalUnsyncedCount())
    }

    @Test
    fun conflictsAndRejected_convergeAndQuarantineWithoutEndlessRepush_untilEdited() = runBlocking {
        val localGoalConflict = Goal(id = "g_conflict", userId = "user_test_123", name = "Local Title", targetAmount = 500.0, updatedAt = 1000L, isSynced = false)
        val localGoalRejected = Goal(id = "g_rejected", userId = "user_test_123", name = "Invalid", targetAmount = 10.0, updatedAt = 1000L, isSynced = false)
        val serverWinnerGoal = localGoalConflict.copy(name = "Server Wins", targetAmount = 900.0, updatedAt = 2000L, isSynced = true)

        dao.insertGoals(listOf(localGoalConflict, localGoalRejected))

        var acceptRejected = false
        val transport = FakeSyncTransport().apply {
            pushHandler = { _, req ->
                if (!acceptRejected) {
                    ApiSyncResult.Success(
                        PushResponse(
                            ok = true,
                            accepted = emptyList(),
                            conflicts = listOf(
                                SyncChange(
                                    table = "goals",
                                    id = "g_conflict",
                                    op = "upsert",
                                    updatedAt = 2000L,
                                    deleted = false,
                                    data = toJsonObj(serverWinnerGoal)
                                )
                            ),
                            rejected = listOf(
                                RejectedChange(table = "goals", id = "g_rejected", reason = "validation_failed")
                            )
                        )
                    )
                } else {
                    ApiSyncResult.Success(
                        PushResponse(
                            ok = true,
                            accepted = req.changes.map { ChangeId(it.table, it.id) }
                        )
                    )
                }
            }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertTrue(res.ok)
        assertEquals(1, res.conflictsApplied)
        assertEquals(1, res.rejectedCount)
        // Rejected row remains unsynced (so pending count stays truthful) and is quarantined in sync_rejections
        assertEquals(1, dao.getTotalUnsyncedCount())

        val rejections = dao.getAllSyncRejectionsSync()
        assertEquals(1, rejections.size)
        assertEquals("goals", rejections.first().tableName)
        assertEquals("g_rejected", rejections.first().rowId)
        assertEquals(1000L, rejections.first().rejectedUpdatedAt)
        assertEquals("validation_failed", rejections.first().reason)
        assertEquals(1, SyncManager.diagnosticsFlow.value.quarantinedRejectedCount)
        assertEquals(listOf("g_rejected"), SyncManager.diagnosticsFlow.value.syncRejections.map { it.rowId })

        val storedWinner = dao.getAllGoalsSync().first { it.id == "g_conflict" }
        assertEquals("Server Wins", storedWinner.name)
        assertEquals(900.0, storedWinner.targetAmount, 0.001)
        assertTrue(storedWinner.isSynced)

        val storedRejected = dao.getAllGoalsSync().first { it.id == "g_rejected" }
        assertFalse(storedRejected.isSynced)

        // Second sync without editing g_rejected must skip it (no push request sent)
        val pushCountAfterFirstSync = transport.pushRequests.size
        val res2 = manager.syncAllDetailed()
        assertTrue(res2.ok)
        assertEquals(pushCountAfterFirstSync, transport.pushRequests.size)
        assertEquals(1, dao.getTotalUnsyncedCount())

        // Editing g_rejected with a new updatedAt un-quarantines it so the fix syncs and clears sync_rejections
        acceptRejected = true
        dao.insertGoal(storedRejected.copy(name = "Fixed Title", targetAmount = 100.0, updatedAt = 2000L, isSynced = false))
        val res3 = manager.syncAllDetailed()
        assertTrue(res3.ok)
        assertEquals(1, res3.pushedAccepted)
        assertEquals(pushCountAfterFirstSync + 1, transport.pushRequests.size)
        assertEquals(0, dao.getTotalUnsyncedCount())
        assertTrue(dao.getAllSyncRejectionsSync().isEmpty())
    }

    @Test
    fun orphanPostings_allFourCombinations_missingAndDeletedParentWithLiveAndTombstonedPostings() = runBlocking {
        // Case 3 & 4 share a soft-deleted parent journal entry; Case 1 & 2 reference a missing parent.
        val deletedJournal = JournalEntryEntity(
            id = "je_deleted",
            userId = "user_test_123",
            description = "Deleted Journal",
            type = JournalType.EXPENSE,
            is_deleted = true,
            isSynced = false
        )
        val missingLivePosting = PostingEntity(
            id = "post_missing_live",
            userId = "user_test_123",
            journalEntryId = "je_missing",
            accountId = "acc_1",
            amount = 10.0,
            isDebit = true,
            is_deleted = false,
            isSynced = false
        )
        val missingTombstonedPosting = PostingEntity(
            id = "post_missing_tomb",
            userId = "user_test_123",
            journalEntryId = "je_missing",
            accountId = "acc_1",
            amount = 20.0,
            isDebit = true,
            is_deleted = true,
            isSynced = false
        )
        val deletedParentLivePosting = PostingEntity(
            id = "post_del_parent_live",
            userId = "user_test_123",
            journalEntryId = "je_deleted",
            accountId = "acc_1",
            amount = 30.0,
            isDebit = false,
            is_deleted = false,
            isSynced = false
        )
        val deletedParentTombstonedPosting = PostingEntity(
            id = "post_del_parent_tomb",
            userId = "user_test_123",
            journalEntryId = "je_deleted",
            accountId = "acc_1",
            amount = 40.0,
            isDebit = false,
            is_deleted = true,
            isSynced = false
        )

        dao.insertJournalEntry(deletedJournal)
        dao.insertPostings(
            listOf(
                missingLivePosting,
                missingTombstonedPosting,
                deletedParentLivePosting,
                deletedParentTombstonedPosting
            )
        )

        val transport = FakeSyncTransport()
        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertTrue(res.ok)
        assertEquals(3, res.quarantinedOrphans)

        val pushedKeys = transport.pushRequests.flatMap { it.second.changes }.map { "${it.table}:${it.id}" }
        // Only the deleted journal tombstone and its tombstoned child posting should be pushed.
        assertEquals(listOf("journal_entries:je_deleted", "postings:post_del_parent_tomb"), pushedKeys)
        assertEquals(0, dao.getTotalUnsyncedCount())
    }

    @Test
    fun lwwPull_preservesUnsyncedLocalEdit_appliesNewerCleanRow_andAppliesTombstonesAndPrefs() = runBlocking {
        val dirtyGoal = Goal(id = "g_dirty", userId = "user_test_123", name = "Local Unsynced", targetAmount = 100.0, updatedAt = 1000L, isSynced = false)
        val cleanGoal = Goal(id = "g_clean", userId = "user_test_123", name = "Old Cloud Name", targetAmount = 200.0, updatedAt = 1000L, isSynced = true)
        val msgToDelete = AiChatMessage(id = "m_del", userId = "user_test_123", conversationId = "c1", role = "user", content = "hi", updatedAt = 1000L, isSynced = true)
        // Start g_dirty clean during push, then simulate an in-flight local edit right when pull arrives.
        dao.insertGoals(listOf(dirtyGoal.copy(isSynced = true), cleanGoal))
        dao.insertConversation(AiConversation(id = "c1", userId = "user_test_123", title = "C1", updatedAt = 1000L, isSynced = true))
        dao.insertChatMessage(msgToDelete)

        val remoteDirtyOverwriteAttempt = dirtyGoal.copy(name = "Stale Server Overwrite", updatedAt = 5000L)
        val remoteNewerClean = cleanGoal.copy(name = "New Cloud Name", updatedAt = 3000L)
        val remoteTombstoneMsg = msgToDelete.copy(updatedAt = 3500L, is_deleted = true)
        val remotePrefs = UserPreferencesEntity(userId = "user_test_123", appCurrency = "USD", isPremium = true, updatedAt = 4000L)
        val remoteStreak = StreakDateEntity(id = "user_test_123_2026-12-09", userId = "user_test_123", dateStr = "2026-12-09", updatedAt = 4100L)

        val transport = FakeSyncTransport().apply {
            // Pull happens in two pages!
            pullHandler = { _, since, _ ->
                if (since == 0L) {
                    // Simulate local user edit occurring after push completes and before pull applies
                    runBlocking { dao.insertGoal(dirtyGoal) }
                    ApiSyncResult.Success(
                        PullResponse(
                            changes = listOf(
                                SyncChange("goals", "g_dirty", "upsert", 5000L, false, toJsonObj(remoteDirtyOverwriteAttempt)),
                                SyncChange("goals", "g_clean", "upsert", 3000L, false, toJsonObj(remoteNewerClean))
                            ),
                            checkpoint = 10L,
                            hasMore = true
                        )
                    )
                } else {
                    ApiSyncResult.Success(
                        PullResponse(
                            changes = listOf(
                                SyncChange("ai_chat_messages", "m_del", "delete", 3500L, true, toJsonObj(remoteTombstoneMsg)),
                                SyncChange("user_preferences", "user_test_123", "upsert", 4000L, false, toJsonObj(remotePrefs)),
                                SyncChange("streak_dates", remoteStreak.id, "upsert", 4100L, false, toJsonObj(remoteStreak))
                            ),
                            checkpoint = 25L,
                            hasMore = false
                        )
                    )
                }
            }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertTrue(res.ok)
        assertEquals(25L, checkpointStore.get("user_test_123"))

        // Unsynced local edit preserved!
        val gDirtyAfter = dao.getAllGoalsSync().first { it.id == "g_dirty" }
        assertEquals("Local Unsynced", gDirtyAfter.name)
        assertFalse(gDirtyAfter.isSynced)

        // Clean local row updated by newer remote!
        val gCleanAfter = dao.getAllGoalsSync().first { it.id == "g_clean" }
        assertEquals("New Cloud Name", gCleanAfter.name)
        assertTrue(gCleanAfter.isSynced)

        // Tombstone soft-deleted message!
        val msgAfter = dao.getAllAiChatMessagesSync().first { it.id == "m_del" }
        assertTrue(msgAfter.is_deleted)

        // Side-effect callbacks invoked for remote prefs and streak dates!
        assertEquals(1, appliedPrefsEntities.size)
        assertEquals("USD", appliedPrefsEntities.first().appCurrency)
        assertTrue(appliedPrefsEntities.first().isPremium)
        assertTrue(rebuiltStreakSets.any { "2026-12-09" in it })
    }

    @Test
    fun resetRequired_pushesPendingFirst_clearsSyncedOnly_andPullsFromZero() = runBlocking {
        checkpointStore.put("user_test_123", 999L)
        val oldSyncedGoal = Goal(id = "g_stale_synced", userId = "user_test_123", name = "Deleted On Server Long Ago", targetAmount = 50.0, updatedAt = 100L, isSynced = true)
        val pendingGoal = Goal(id = "g_local_pending", userId = "user_test_123", name = "New Local Edit", targetAmount = 300.0, updatedAt = 2000L, isSynced = false)
        dao.insertGoals(listOf(oldSyncedGoal, pendingGoal))

        val freshRemoteGoal = Goal(id = "g_fresh_server", userId = "user_test_123", name = "Fresh From Seq 0", targetAmount = 800.0, updatedAt = 3000L, isSynced = true)

        var pullCount = 0
        val transport = FakeSyncTransport().apply {
            pullHandler = { _, since, _ ->
                pullCount++
                if (pullCount == 1) {
                    assertEquals(999L, since)
                    ApiSyncResult.Success(PullResponse(resetRequired = true, checkpoint = 0L, hasMore = false))
                } else {
                    assertEquals(0L, since)
                    ApiSyncResult.Success(
                        PullResponse(
                            changes = listOf(
                                SyncChange("goals", "g_local_pending", "upsert", 2000L, false, toJsonObj(pendingGoal.copy(isSynced = true))),
                                SyncChange("goals", "g_fresh_server", "upsert", 3000L, false, toJsonObj(freshRemoteGoal))
                            ),
                            checkpoint = 42L,
                            hasMore = false
                        )
                    )
                }
            }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertTrue(res.ok)
        assertEquals(42L, checkpointStore.get("user_test_123"))
        assertTrue(transport.pushRequests.any { (_, req) -> req.changes.any { it.id == "g_local_pending" } })

        val allGoals = dao.getAllGoalsSync().map { it.id }.toSet()
        // Old synced row wiped by full resync, pushed pending row returned from seq 0 snapshot, fresh remote added!
        assertFalse(allGoals.contains("g_stale_synced"))
        assertTrue(allGoals.contains("g_local_pending"))
        assertTrue(allGoals.contains("g_fresh_server"))
    }

    @Test
    fun http413PayloadTooLarge_halvesBatchSizeAndRetriesCleanly() = runBlocking {
        val goals = (1..4).map { i ->
            Goal(id = "g_$i", userId = "user_test_123", name = "Goal $i", targetAmount = 100.0 * i, isSynced = false)
        }
        dao.insertGoals(goals)

        val transport = FakeSyncTransport().apply {
            pushHandler = { _, req ->
                if (req.changes.size > 2) {
                    ApiSyncResult.HttpError(code = 413, message = "Payload Too Large", isTransient = false)
                } else {
                    ApiSyncResult.Success(
                        PushResponse(ok = true, accepted = req.changes.map { ChangeId(it.table, it.id) })
                    )
                }
            }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertTrue(res.ok)
        assertEquals(4, res.pushedAccepted)
        assertEquals(3, transport.pushRequests.size) // 4 -> 413, then 2, then 2
        assertEquals(0, dao.getTotalUnsyncedCount())
    }

    @Test
    fun http401_forcesTokenRefreshOnceAndSucceeds() = runBlocking {
        val goal = Goal(id = "g_auth", userId = "user_test_123", name = "Auth Test", targetAmount = 100.0, isSynced = false)
        dao.insertGoal(goal)

        val auth = FakeSyncAuthProvider(initialToken = "expired", refreshedToken = "fresh_jwt")
        val transport = FakeSyncTransport().apply {
            pushHandler = { header, req ->
                if (header == "Bearer expired") {
                    ApiSyncResult.HttpError(code = 401, message = "Unauthorized", isTransient = true)
                } else {
                    ApiSyncResult.Success(
                        PushResponse(ok = true, accepted = req.changes.map { ChangeId(it.table, it.id) })
                    )
                }
            }
        }

        val manager = createManager(transport, auth)
        val res = manager.syncAllDetailed()

        assertTrue(res.ok)
        assertEquals(1, auth.refreshCalls)
        assertEquals(1, res.pushedAccepted)
        assertEquals("Bearer fresh_jwt", transport.pullCalls.first().first)
    }

    @Test
    fun pullFailure_doesNotAdvanceCheckpoint() = runBlocking {
        checkpointStore.put("user_test_123", 10L)
        val transport = FakeSyncTransport().apply {
            pullHandler = { _, _, _ ->
                ApiSyncResult.HttpError(code = 503, message = "Service Unavailable", isTransient = true)
            }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertFalse(res.ok)
        assertTrue(res.isTransientFailure)
        assertEquals(SyncRunStatus.TRANSIENT_ERROR, res.status)
        assertEquals(10L, checkpointStore.get("user_test_123"))
    }

    @Test
    fun pullParseError_preservesLocalRowsAndCheckpoint_andIsNonTransient() = runBlocking {
        checkpointStore.put("user_test_123", 15L)
        val syncedGoal = Goal(id = "g_synced", userId = "user_test_123", name = "Keep Me", targetAmount = 100.0, updatedAt = 100L, isSynced = true)
        val dirtyGoal = Goal(id = "g_dirty", userId = "user_test_123", name = "Dirty Local", targetAmount = 200.0, updatedAt = 200L, isSynced = false)
        dao.insertGoals(listOf(syncedGoal, dirtyGoal))

        val transport = FakeSyncTransport().apply {
            pullHandler = { _, _, _ ->
                ApiSyncResult.ParseError("Unexpected token in pull JSON")
            }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertFalse(res.ok)
        assertFalse(res.isTransientFailure)
        assertEquals(SyncRunStatus.PARSE_ERROR, res.status)
        assertEquals(15L, checkpointStore.get("user_test_123"))
        assertEquals(2, dao.getAllGoalsSync().size)
    }

    @Test
    fun pullMalformedChangePayload_returnsParseError_andRollsBackCheckpoint() = runBlocking {
        checkpointStore.put("user_test_123", 20L)
        val invalidData = kotlinx.serialization.json.buildJsonObject {
            put("id", kotlinx.serialization.json.JsonPrimitive("g_bad"))
            put("targetAmount", kotlinx.serialization.json.JsonPrimitive("not-a-double"))
        }

        val transport = FakeSyncTransport().apply {
            pullHandler = { _, _, _ ->
                ApiSyncResult.Success(
                    PullResponse(
                        changes = listOf(SyncChange("goals", "g_bad", "upsert", 5000L, false, invalidData)),
                        checkpoint = 99L,
                        hasMore = false
                    )
                )
            }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertFalse(res.ok)
        assertFalse(res.isTransientFailure)
        assertEquals(SyncRunStatus.PARSE_ERROR, res.status)
        assertEquals(20L, checkpointStore.get("user_test_123"))
    }

    @Test
    fun pushParseError_preservesUnsyncedRow_andReturnsParseError() = runBlocking {
        dao.insertGoal(Goal(id = "g_local", userId = "user_test_123", name = "Unsynced", targetAmount = 100.0, isSynced = false))
        val transport = FakeSyncTransport().apply {
            pushHandler = { _, _ -> ApiSyncResult.ParseError("Malformed push response") }
        }

        val manager = createManager(transport)
        val res = manager.syncAllDetailed()

        assertFalse(res.ok)
        assertFalse(res.isTransientFailure)
        assertEquals(SyncRunStatus.PARSE_ERROR, res.status)
        assertEquals(1, dao.getTotalUnsyncedCount())
    }
}
