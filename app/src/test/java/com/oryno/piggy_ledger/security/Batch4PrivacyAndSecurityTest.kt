package com.oryno.piggy_ledger.security

import android.app.Notification
import android.content.Context
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.service.SmsNotificationListenerService
import com.oryno.piggy_ledger.service.TransactionIngestor
import com.oryno.piggy_ledger.ui.BiometricHelper
import com.oryno.piggy_ledger.widget.GoalsRemoteViewsFactory
import com.oryno.piggy_ledger.widget.SummaryWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch4PrivacyAndSecurityTest {

    @Test
    fun biometricHelper_nonActivityContext_failsClosed() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        var succeeded = false
        var errored = false

        BiometricHelper.authenticateToUnhide(
            context = appContext,
            onSuccess = { succeeded = true },
            onError = { errored = true }
        )

        assertFalse("BiometricHelper must fail closed on non-Activity context", succeeded)
        assertTrue("BiometricHelper must invoke onError when authentication cannot run", errored)
    }

    @Test
    fun smsNotificationListener_filtersSummaryOngoingAndShortTokens() {
        assertTrue(SmsNotificationListenerService.shouldProcessNotificationFlags(0))
        assertFalse(SmsNotificationListenerService.shouldProcessNotificationFlags(Notification.FLAG_GROUP_SUMMARY))
        assertFalse(SmsNotificationListenerService.shouldProcessNotificationFlags(Notification.FLAG_ONGOING_EVENT))
        assertFalse(SmsNotificationListenerService.shouldProcessNotificationFlags(Notification.FLAG_FOREGROUND_SERVICE))

        assertTrue(SmsNotificationListenerService.normalizeToken("A").isEmpty())
        assertTrue(SmsNotificationListenerService.normalizeToken(" ").isEmpty())
        assertTrue(SmsNotificationListenerService.normalizeToken("CIB").contains("CIB"))

        assertFalse(SmsNotificationListenerService.isTrustedSender("Mom", listOf("", "M", "o")))
        assertTrue(SmsNotificationListenerService.isTrustedSender("CIB-Egypt", listOf("CIB")))
    }

    @Test
    fun transactionIngestor_hasTransactionIntent_rejectsOtpAndPlainWords() {
        assertFalse(TransactionIngestor.hasTransactionIntent("Your OTP code is 482910 to verify your payment"))
        assertFalse(TransactionIngestor.hasTransactionIntent("رمز التحقق الخاص بك هو 123456 لإتمام عملية الشراء"))
        assertFalse(TransactionIngestor.hasTransactionIntent("Apple pie please let me know later"))
        assertTrue(TransactionIngestor.hasTransactionIntent("Your card was debited 250.00 EGP at Carrefour"))
        assertTrue(TransactionIngestor.hasTransactionIntent("تم خصم 150 جنيه من حسابك"))
    }

    @Test
    fun summaryWidget_formatSummaryDisplay_masksInPrivacyMode() {
        val masked = SummaryWidgetProvider.formatSummaryDisplay(
            owedToMe = 5000.0,
            iOwe = 1200.0,
            netLedger = 3800.0,
            isPrivacyMode = true
        )
        assertEquals(
            Triple(SummaryWidgetProvider.PRIVACY_MASK, SummaryWidgetProvider.PRIVACY_MASK, SummaryWidgetProvider.PRIVACY_MASK),
            masked
        )

        val visible = SummaryWidgetProvider.formatSummaryDisplay(
            owedToMe = 5000.0,
            iOwe = 1200.0,
            netLedger = 3800.0,
            isPrivacyMode = false
        )
        assertEquals("5,000", visible.first)
        assertEquals("1,200", visible.second)
        assertEquals("3,800", visible.third)
    }

    @Test
    fun goalsWidget_privacyModeMasksAmountsAndProgress() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = PiggyLedgerDatabase.getInstance(context)
        val dao = db.piggyLedgerDao()
        val prefs = UserPreferences(context)

        val goal = Goal(id = "goal-b4", name = "Emergency Fund", targetAmount = 10000.0)
        dao.insertGoal(goal)
        dao.insertTransaction(Transaction(id = "tx-b4", goalId = goal.id, amount = 2500.0, note = "Seed"))

        prefs.savePrivacyModeEnabled(true)
        val factory = GoalsRemoteViewsFactory(context)
        factory.onCreate()
        factory.onDataSetChanged()
        assertEquals(1, factory.count)

        val maskedRoot = factory.getViewAt(0).apply(context, FrameLayout(context))
        val maskedSaved = maskedRoot.findViewById<TextView>(R.id.tv_goal_saved).text.toString()
        val maskedTarget = maskedRoot.findViewById<TextView>(R.id.tv_goal_target).text.toString()
        val maskedPct = maskedRoot.findViewById<TextView>(R.id.tv_goal_percentage).text.toString()
        assertTrue(maskedSaved.contains(SummaryWidgetProvider.PRIVACY_MASK))
        assertTrue(maskedTarget.contains(SummaryWidgetProvider.PRIVACY_MASK))
        assertEquals("••%", maskedPct)
        assertFalse(maskedSaved.contains("2,500"))
        assertFalse(maskedTarget.contains("10,000"))

        prefs.savePrivacyModeEnabled(false)
        factory.onDataSetChanged()
        val visibleRoot = factory.getViewAt(0).apply(context, FrameLayout(context))
        val visibleSaved = visibleRoot.findViewById<TextView>(R.id.tv_goal_saved).text.toString()
        val visibleTarget = visibleRoot.findViewById<TextView>(R.id.tv_goal_target).text.toString()
        val visiblePct = visibleRoot.findViewById<TextView>(R.id.tv_goal_percentage).text.toString()
        assertTrue(visibleSaved.contains("2,500"))
        assertTrue(visibleTarget.contains("10,000"))
        assertEquals("25%", visiblePct)
    }
}
