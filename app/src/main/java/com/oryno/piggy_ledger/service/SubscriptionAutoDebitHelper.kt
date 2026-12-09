package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider
import com.oryno.piggy_ledger.widget.HeatmapWidgetProvider
import com.oryno.piggy_ledger.widget.StreakWidgetProvider
import com.oryno.piggy_ledger.widget.SummaryWidgetProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

object SubscriptionAutoDebitHelper {
    private const val TAG = "SubAutoDebitHelper"
    private val debitMutex = Mutex()
    private const val MAX_CATCHUP_CYCLES = 24

    fun calculateNextCycleTimestamp(baseTime: Long, billingCycle: String): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = baseTime }
        when (billingCycle.uppercase()) {
            "YEARLY" -> cal.add(Calendar.YEAR, 1)
            "WEEKLY" -> cal.add(Calendar.DAY_OF_YEAR, 7)
            else -> cal.add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }

    suspend fun processDueAutoDebits(context: Context, dao: PiggyLedgerDao): Int = debitMutex.withLock {
        var processedCount = 0
        try {
            val now = System.currentTimeMillis()
            val subs = dao.getAllSubscriptionsSync()
            subs.filter {
                !it.is_deleted &&
                    it.autoDebit &&
                    it.isActive &&
                    it.status.equals("ACTIVE", ignoreCase = true) &&
                    it.accountId.isNotBlank() &&
                    it.nextRenewalDate <= now
            }.forEach { sub ->
                val account = dao.getAccountByIdSync(sub.accountId) ?: return@forEach
                val amountInAccountCurr = CurrencyConverter.convert(sub.amount, sub.currency, account.currency)
                var cycleDue = sub.nextRenewalDate
                var cycles = 0
                var subCharged = false

                while (cycleDue <= now && cycles < MAX_CATCHUP_CYCLES) {
                    val nextCycle = calculateNextCycleTimestamp(cycleDue, sub.billingCycle)
                    val charged = dao.executeSubscriptionPayment(
                        subscriptionId = sub.id,
                        targetAccountId = account.id,
                        cycleRenewalTs = cycleDue,
                        amountInAccountCurrency = amountInAccountCurr,
                        amountInSubCurrency = sub.amount,
                        nextRenewalDate = nextCycle,
                        now = System.currentTimeMillis()
                    )
                    if (charged) {
                        processedCount++
                        subCharged = true
                    }
                    cycleDue = nextCycle
                    cycles++
                }

                if (subCharged) {
                    val updated = dao.getSubscriptionByIdSync(sub.id)
                    if (updated != null && updated.reminderEnabled) {
                        SubscriptionNotificationScheduler.schedule(context, updated)
                    }
                }
            }

            if (processedCount > 0) {
                SummaryWidgetProvider.triggerUpdate(context)
                StreakWidgetProvider.triggerUpdate(context)
                HeatmapWidgetProvider.triggerUpdate(context)
                FinancialRingsWidgetProvider.triggerUpdate(context)
                SyncWorker.scheduleOneTime(context)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error running subscription auto-debits", e)
        }
        processedCount
    }
}
