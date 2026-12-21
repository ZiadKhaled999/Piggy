package com.oryno.piggy_ledger.service

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SyncWorkerTest {

    private lateinit var context: Context
    private lateinit var db: PiggyLedgerDatabase
    private lateinit var dao: PiggyLedgerDao

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.piggyLedgerDao()
        
        // Clear any existing sync state
        val prefs = context.getSharedPreferences("sync_state", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun needsFullResyncFlagWorksCorrectly() = runBlocking {
        // Initially false
        assertFalse(SyncWorker.needsFullResync(context))

        // Flag via companion method
        SyncWorker.flagFullResync(context)
        assertTrue(SyncWorker.needsFullResync(context))

        // Clear flag via static method
        SyncWorker.clearFullResyncFlag(context)
        assertFalse(SyncWorker.needsFullResync(context))
    }

    @Test
    fun scheduleOneTimeUsesUniqueNameConstant() {
        assertEquals("piggy-sync", SyncWorker.UNIQUE_ONE_TIME)
    }

    @Test
    fun schedulePeriodicUsesUniqueNameConstant() {
        assertEquals("SyncPeriodic", SyncWorker.UNIQUE_PERIODIC)
    }

    @Test
    fun parseErrorOutcome_failsWithoutRetryOrFullResync_evenAtMaxAttempts() {
        val prefs = context.getSharedPreferences("sync_state", Context.MODE_PRIVATE)
        val outcome = SyncExecutionResult(
            ok = false,
            status = com.oryno.piggy_ledger.data.SyncRunStatus.PARSE_ERROR,
            isTransientFailure = false,
            errorMessage = "Malformed JSON"
        )

        val resultFirst = SyncWorker.resolveOutcomeFailure(prefs, outcome, attemptCount = 0)
        assertEquals(androidx.work.ListenableWorker.Result.failure(), resultFirst)
        assertFalse(SyncWorker.needsFullResync(context))

        val resultAtCap = SyncWorker.resolveOutcomeFailure(prefs, outcome, attemptCount = 10)
        assertEquals(androidx.work.ListenableWorker.Result.failure(), resultAtCap)
        assertFalse(SyncWorker.needsFullResync(context))
    }

    @Test
    fun parseException_failsWithoutRetryOrFullResync() {
        val prefs = context.getSharedPreferences("sync_state", Context.MODE_PRIVATE)
        val wrapped = IllegalStateException(kotlinx.serialization.SerializationException("bad json"))

        val result = SyncWorker.resolveExceptionFailure(prefs, wrapped, attemptCount = 10)
        assertEquals(androidx.work.ListenableWorker.Result.failure(), result)
        assertFalse(SyncWorker.needsFullResync(context))
    }
}