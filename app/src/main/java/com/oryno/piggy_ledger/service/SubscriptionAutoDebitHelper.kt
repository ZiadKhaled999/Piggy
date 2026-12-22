package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider
import com.oryno.piggy_ledger.widget.HeatmapWidgetProvider
import com.oryno.piggy_ledger.widget.SummaryWidgetProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

object SubscriptionAutoDebitHelper {
    private const val TAG = "SubAutoDebitHelper"
    private val debitMutex = Mutex()
    private const val MAX_CATCHUP_CYCLES = 24

    fun calculateNextCycleTimestamp(
        baseTime: Long,
        billingCycle: String,
        steps: Int = 1,
        anchorDayOfMonth: Int? = null
    ): Long {
        if (steps <= 0) return baseTime
        val baseCal = Calendar.getInstance().apply { timeInMillis = baseTime }
        val anchorDay = (anchorDayOfMonth ?: baseCal.get(Calendar.DAY_OF_MONTH)).coerceIn(1, 31)
        val cal = Calendar.getInstance().apply { timeInMillis = baseTime }
        when (billingCycle.uppercase()) {
            "YEARLY" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.YEAR, steps)
                cal.set(Calendar.DAY_OF_MONTH, anchorDay.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            "QUARTERLY" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, 3 * steps)
                cal.set(Calendar.DAY_OF_MONTH, anchorDay.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            "WEEKLY" -> cal.add(Calendar.DAY_OF_YEAR, 7 * steps)
            else -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, steps)
                cal.set(Calendar.DAY_OF_MONTH, anchorDay.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }
        return cal.timeInMillis
    }

    /**
     * Maps each active subscription to the day(s) of [year]/[month] on which it occurs,
     * respecting year, month, and billingCycle rather than only matching DAY_OF_MONTH.
     */
    fun getSubscriptionsForCalendarMonth(
        subscriptions: List<com.oryno.piggy_ledger.data.SubscriptionEntity>,
        year: Int,
        month: Int
    ): Map<Int, List<com.oryno.piggy_ledger.data.SubscriptionEntity>> {
        val monthStart = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val monthEnd = Calendar.getInstance().apply {
            timeInMillis = monthStart
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val result = mutableMapOf<Int, MutableList<com.oryno.piggy_ledger.data.SubscriptionEntity>>()
        val maxProjectionSteps = 520

        subscriptions.forEach { sub ->
            if (sub.is_deleted || !sub.isActive) return@forEach
            val anchor = sub.nextRenewalDate
            if (anchor > monthEnd) return@forEach

            val anchorDay = Calendar.getInstance().apply {
                timeInMillis = sub.createdAt.takeIf { it > 0L } ?: anchor
            }.get(Calendar.DAY_OF_MONTH)
            var step = 0
            while (step <= maxProjectionSteps) {
                val occMs = calculateNextCycleTimestamp(anchor, sub.billingCycle, steps = step, anchorDayOfMonth = anchorDay)
                if (occMs > monthEnd) break
                if (occMs >= monthStart) {
                    val occCal = Calendar.getInstance().apply { timeInMillis = occMs }
                    if (occCal.get(Calendar.YEAR) == year && occCal.get(Calendar.MONTH) == month) {
                        val day = occCal.get(Calendar.DAY_OF_MONTH)
                        val list = result.getOrPut(day) { mutableListOf() }
                        if (list.none { it.id == sub.id }) {
                            list.add(sub)
                        }
                    }
                }
                step++
            }
        }
        return result
    }

    suspend fun processDueAutoDebits(context: Context, dao: PiggyLedgerDao): Int =
        SyncManager.withSyncLock {
            debitMutex.withLock {
                if (com.oryno.piggy_ledger.data.UserPreferences.isLogoutInProgress()) return@withLock 0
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
                        if (com.oryno.piggy_ledger.data.UserPreferences.isLogoutInProgress()) return@withLock processedCount
                        val account = dao.getAccountByIdSync(sub.accountId) ?: return@forEach
                        val amountInAccountCurr = CurrencyConverter.convert(sub.amount, sub.currency, account.currency)
                            ?: return@forEach
                        var cycleDue = sub.nextRenewalDate
                        var cycles = 0
                        var subCharged = false

                val anchorDay = Calendar.getInstance().apply {
                    timeInMillis = sub.createdAt.takeIf { it > 0L } ?: sub.nextRenewalDate
                }.get(Calendar.DAY_OF_MONTH)
                while (cycleDue <= now && cycles < MAX_CATCHUP_CYCLES) {
                    val nextCycle = calculateNextCycleTimestamp(cycleDue, sub.billingCycle, anchorDayOfMonth = anchorDay)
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
                    HeatmapWidgetProvider.triggerUpdate(context)
                    FinancialRingsWidgetProvider.triggerUpdate(context)
                    SyncWorker.scheduleOneTime(context)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error running subscription auto-debits", e)
            }
            processedCount
        }
    }
}
