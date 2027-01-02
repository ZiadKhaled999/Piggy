package com.oryno.piggy_ledger.ui.subscription

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.service.DeadlineAndReminderUtils
import com.oryno.piggy_ledger.service.SubscriptionAutoDebitHelper
import com.oryno.piggy_ledger.service.SubscriptionNotificationScheduler
import com.oryno.piggy_ledger.service.SyncWorker
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.buildLogoDevUrl
import com.oryno.piggy_ledger.ui.isValidAmount
import com.oryno.piggy_ledger.widget.HeatmapWidgetProvider
import com.oryno.piggy_ledger.widget.SummaryWidgetProvider
import com.posthog.PostHog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

enum class SubscriptionTab {
    ACTIVE,
    PAUSED,
    ARCHIVED
}

data class CatalogItem(
    val name: String,
    val domain: String,
    val defaultAmountEgp: Double,
    val defaultAmountUsd: Double,
    val defaultCategory: String = "subscriptions"
)

private data class LocalUiFlags(
    val selectedTab: SubscriptionTab = SubscriptionTab.ACTIVE,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val paymentSuccessMessage: String? = null
)

data class SubscriptionUiState(
    val allSubscriptions: List<SubscriptionEntity> = emptyList(),
    val activeSubscriptions: List<SubscriptionEntity> = emptyList(),
    val pausedSubscriptions: List<SubscriptionEntity> = emptyList(),
    val archivedSubscriptions: List<SubscriptionEntity> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val selectedTab: SubscriptionTab = SubscriptionTab.ACTIVE,
    val totalMonthlyCost: Double = 0.0,
    val totalYearlyCost: Double = 0.0,
    val dueSoonSubscription: SubscriptionEntity? = null,
    val dueSoonDays: Int = -1,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val paymentSuccessMessage: String? = null
)

class SubscriptionViewModel(
    private val repository: PiggyLedgerRepository,
    private val dao: PiggyLedgerDao,
    private val appContext: Context? = null
) : ViewModel() {

    private val appCurrencyFlow = appContext?.let { UserPreferences(it).appCurrency } ?: flowOf("EGP")

    init {
        viewModelScope.launch {
            if (appContext != null) {
                SubscriptionAutoDebitHelper.processDueAutoDebits(appContext, dao)
            }
        }
    }

    val catalogServices = listOf(
        CatalogItem("Netflix", "netflix.com", 250.0, 15.49, "entertainment"),
        CatalogItem("YouTube Premium", "youtube.com", 65.0, 13.99, "entertainment"),
        CatalogItem("YouTube Music", "music.youtube.com", 50.0, 10.99, "entertainment"),
        CatalogItem("Spotify", "spotify.com", 75.0, 10.99, "entertainment"),
        CatalogItem("Disney+", "disneyplus.com", 120.0, 9.99, "entertainment"),
        CatalogItem("Hulu", "hulu.com", 90.0, 7.99, "entertainment"),
        CatalogItem("Max", "max.com", 200.0, 15.99, "entertainment"),
        CatalogItem("Amazon Prime", "amazon.com", 30.0, 14.99, "shopping"),
        CatalogItem("Apple TV+", "tv.apple.com", 100.0, 9.99, "entertainment"),
        CatalogItem("Paramount+", "paramountplus.com", 80.0, 5.99, "entertainment"),
        CatalogItem("Peacock", "peacocktv.com", 70.0, 5.99, "entertainment"),
        CatalogItem("Apple Music", "apple.com", 90.0, 10.99, "entertainment"),
        CatalogItem("ChatGPT Plus", "openai.com", 1000.0, 20.00, "work"),
        CatalogItem("Claude", "anthropic.com", 1000.0, 20.00, "work"),
        CatalogItem("Figma", "figma.com", 600.0, 12.00, "work"),
        CatalogItem("Duolingo", "duolingo.com", 150.0, 6.99, "education"),
        CatalogItem("Canva", "canva.com", 300.0, 12.99, "work"),
        CatalogItem("HBO Max", "hbomax.com", 200.0, 14.99, "entertainment"),
        CatalogItem("Dropbox", "dropbox.com", 250.0, 9.99, "work"),
        CatalogItem("Google One", "google.com", 50.0, 1.99, "utilities"),
        CatalogItem("iCloud+", "apple.com", 45.0, 2.99, "utilities"),
        CatalogItem("Microsoft 365", "microsoft.com", 200.0, 6.99, "work"),
        CatalogItem("PlayStation Plus", "playstation.com", 200.0, 9.99, "entertainment"),
        CatalogItem("Xbox Game Pass", "xbox.com", 250.0, 10.99, "entertainment"),
        CatalogItem("Notion", "notion.so", 200.0, 8.00, "work"),
        CatalogItem("Slack", "slack.com", 250.0, 8.75, "work"),
        CatalogItem("GitHub", "github.com", 150.0, 4.00, "work"),
        CatalogItem("Midjourney", "midjourney.com", 300.0, 10.00, "work"),
        CatalogItem("Adobe Creative Cloud", "adobe.com", 1200.0, 54.99, "work"),
        CatalogItem("Zoom", "zoom.us", 450.0, 14.99, "work"),
        CatalogItem("Peloton", "onepeloton.com", 600.0, 24.00, "health"),
        CatalogItem("ExpressVPN", "expressvpn.com", 300.0, 12.95, "utilities"),
        CatalogItem("Shahid VIP", "shahid.mbc.net", 90.0, 8.99, "entertainment")
    )

    private val _flags = MutableStateFlow(LocalUiFlags())

    val uiState: StateFlow<SubscriptionUiState> = combine(
        repository.allSubscriptions,
        repository.allAccounts,
        _flags,
        appCurrencyFlow
    ) { subs, accounts, flags, appCurrency ->
        val validSubs = subs.filter { !it.is_deleted }
        val active = validSubs.filter { it.status.equals("ACTIVE", ignoreCase = true) && it.isActive }
        val paused = validSubs.filter { it.status.equals("PAUSED", ignoreCase = true) || (!it.isActive && !it.status.equals("ARCHIVED", ignoreCase = true)) }
        val archived = validSubs.filter { it.status.equals("ARCHIVED", ignoreCase = true) }

        val monthlyTotal = active.sumOf { sub ->
            val converted = CurrencyConverter.convert(sub.amount, sub.currency, appCurrency) ?: 0.0
            when (sub.billingCycle.uppercase()) {
                "YEARLY" -> converted / 12.0
                "QUARTERLY" -> converted / 3.0
                "WEEKLY" -> converted * 4.33
                else -> converted
            }
        }
        val yearlyTotal = monthlyTotal * 12.0

        // Find nearest due or overdue active subscription (overdue or within next 3 days)
        val now = System.currentTimeMillis()
        val dueSoonPair = active
            .map { sub ->
                val diffDays = DeadlineAndReminderUtils.calendarDaysBetween(now, sub.nextRenewalDate)
                Pair(sub, diffDays)
            }
            .filter { it.second <= 3 }
            .minByOrNull { it.second }

        SubscriptionUiState(
            allSubscriptions = validSubs,
            activeSubscriptions = active,
            pausedSubscriptions = paused,
            archivedSubscriptions = archived,
            accounts = accounts.filter { !it.isSystemAccount && !it.is_deleted },
            selectedTab = flags.selectedTab,
            totalMonthlyCost = monthlyTotal,
            totalYearlyCost = yearlyTotal,
            dueSoonSubscription = dueSoonPair?.first,
            dueSoonDays = dueSoonPair?.second ?: -1,
            isSubmitting = flags.isSubmitting,
            errorMessage = flags.errorMessage,
            paymentSuccessMessage = flags.paymentSuccessMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SubscriptionUiState()
    )

    fun selectTab(tab: SubscriptionTab) {
        _flags.update { it.copy(selectedTab = tab) }
    }

    fun clearMessages() {
        _flags.update { it.copy(errorMessage = null, paymentSuccessMessage = null) }
    }

    fun addSubscription(
        name: String,
        domain: String,
        amount: Double,
        currency: String = "EGP",
        billingCycle: String = "MONTHLY",
        accountId: String = "",
        category: String = "subscriptions",
        hasFreeTrial: Boolean = false,
        trialDays: Int = 0,
        reminderEnabled: Boolean = true,
        reminderLeadDays: Int = 1,
        reminderLeadDaysList: List<Int>? = null,
        trialReminderEnabled: Boolean = true,
        trialLeadDaysList: List<Int> = listOf(1, 3, 7),
        startDateMs: Long? = null,
        endDateMs: Long? = null,
        context: Context? = null
    ) {
        if (name.isBlank() || !amount.isValidAmount()) return
        if (_flags.value.isSubmitting) return

        val clampedTrialDays = if (hasFreeTrial) trialDays.coerceIn(0, 365) else 0
        _flags.update { it.copy(isSubmitting = true, errorMessage = null, paymentSuccessMessage = null) }

        viewModelScope.launch {
            try {
                val logoUrl = if (domain.isNotBlank()) buildLogoDevUrl(domain) else null

                val now = System.currentTimeMillis()
                val baseTime = startDateMs ?: now
                val isFutureStart = startDateMs != null && DeadlineAndReminderUtils.calendarDaysBetween(now, baseTime) > 0
                val trialEnd = if (hasFreeTrial && clampedTrialDays > 0) {
                    baseTime + (clampedTrialDays.toLong() * 24L * 60L * 60L * 1000L)
                } else {
                    0L
                }
                val anchorDay = Calendar.getInstance().apply { timeInMillis = baseTime }.get(Calendar.DAY_OF_MONTH)
                val nextRenewal = when {
                    hasFreeTrial && clampedTrialDays > 0 -> trialEnd
                    endDateMs != null -> endDateMs
                    isFutureStart -> baseTime
                    else -> calculateNextCycleTimestamp(baseTime, billingCycle, anchorDayOfMonth = anchorDay)
                }

                val cleanLeads = (reminderLeadDaysList ?: listOf(reminderLeadDays)).distinct().sorted()
                val effectiveReminderEnabled = reminderEnabled && cleanLeads.isNotEmpty()
                val primaryLead = cleanLeads.firstOrNull() ?: reminderLeadDays

                val sub = SubscriptionEntity(
                    name = name.trim(),
                    logoUrl = logoUrl,
                    amount = amount,
                    currency = currency.uppercase(),
                    billingCycle = billingCycle.uppercase(),
                    nextRenewalDate = nextRenewal,
                    accountId = accountId,
                    autoDebit = false,
                    isActive = true,
                    category = category,
                    status = "ACTIVE",
                    hasFreeTrial = hasFreeTrial,
                    trialDays = clampedTrialDays,
                    trialEndsAt = trialEnd,
                    totalPaidCount = 0,
                    totalSpent = 0.0,
                    reminderEnabled = effectiveReminderEnabled,
                    reminderLeadDays = primaryLead,
                    createdAt = baseTime,
                    updatedAt = System.currentTimeMillis()
                )

                repository.insertSubscription(sub)
                context?.let { ctx ->
                    DeadlineAndReminderUtils.saveSubscriptionReminderConfig(
                        context = ctx,
                        subscriptionId = sub.id,
                        renewalLeadDays = if (cleanLeads.isNotEmpty()) cleanLeads else listOf(primaryLead),
                        trialReminderEnabled = trialReminderEnabled,
                        trialLeadDays = trialLeadDaysList
                    )
                    SubscriptionNotificationScheduler.schedule(ctx, sub)
                    SubscriptionNotificationScheduler.checkAndNotifyIfDueNow(ctx, sub)
                }
                PostHog.capture(
                    event = "subscription_added",
                    properties = mapOf("name" to name, "amount" to amount, "currency" to currency)
                )
            } finally {
                _flags.update { it.copy(isSubmitting = false) }
            }
        }
    }

    fun updateSubscription(
        id: String,
        name: String,
        domain: String?,
        amount: Double,
        currency: String,
        billingCycle: String,
        accountId: String,
        category: String,
        hasFreeTrial: Boolean? = null,
        trialDays: Int? = null,
        reminderEnabled: Boolean? = null,
        reminderLeadDaysList: List<Int>? = null,
        trialReminderEnabled: Boolean? = null,
        trialLeadDaysList: List<Int>? = null,
        startDateMs: Long? = null,
        endDateMs: Long? = null,
        context: Context? = null
    ) {
        if (name.isBlank() || !amount.isValidAmount()) return
        viewModelScope.launch {
            val existing = uiState.value.allSubscriptions.find { it.id == id } ?: return@launch
            val logoUrl = if (!domain.isNullOrBlank()) buildLogoDevUrl(domain) else existing.logoUrl

            val effectiveHasTrial = hasFreeTrial ?: existing.hasFreeTrial
            val effectiveTrialDays = if (effectiveHasTrial) (trialDays ?: existing.trialDays).coerceIn(0, 365) else 0
            val baseTime = startDateMs ?: existing.createdAt
            val effectiveTrialEndsAt = if (effectiveHasTrial && effectiveTrialDays > 0) {
                baseTime + (effectiveTrialDays.toLong() * 24L * 60L * 60L * 1000L)
            } else {
                0L
            }

            val now = System.currentTimeMillis()
            val isFutureStart = startDateMs != null && DeadlineAndReminderUtils.calendarDaysBetween(now, baseTime) > 0
            val shouldApplyTrialRenewal = effectiveHasTrial &&
                effectiveTrialDays > 0 &&
                (!existing.hasFreeTrial || startDateMs != null || (trialDays != null && trialDays != existing.trialDays))
            val anchorDay = Calendar.getInstance().apply { timeInMillis = baseTime }.get(Calendar.DAY_OF_MONTH)
            val nextRenewal = when {
                endDateMs != null -> endDateMs
                shouldApplyTrialRenewal -> effectiveTrialEndsAt
                startDateMs != null && isFutureStart -> baseTime
                startDateMs != null -> calculateNextCycleTimestamp(baseTime, billingCycle, anchorDayOfMonth = anchorDay)
                else -> existing.nextRenewalDate
            }

            val cleanLeads = reminderLeadDaysList?.distinct()?.sorted()
            val effectiveReminderEnabled = when {
                reminderEnabled != null && cleanLeads != null -> reminderEnabled && cleanLeads.isNotEmpty()
                reminderEnabled != null -> reminderEnabled
                else -> existing.reminderEnabled
            }
            val primaryLead = cleanLeads?.firstOrNull() ?: existing.reminderLeadDays

            val updated = existing.copy(
                name = name.trim(),
                logoUrl = logoUrl,
                amount = amount,
                currency = currency.uppercase(),
                billingCycle = billingCycle.uppercase(),
                nextRenewalDate = nextRenewal,
                accountId = accountId,
                category = category,
                hasFreeTrial = effectiveHasTrial,
                trialDays = effectiveTrialDays,
                trialEndsAt = effectiveTrialEndsAt,
                reminderEnabled = effectiveReminderEnabled,
                reminderLeadDays = primaryLead,
                createdAt = baseTime,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateSubscription(updated)

            context?.let { ctx ->
                if (cleanLeads != null || trialLeadDaysList != null || trialReminderEnabled != null) {
                    DeadlineAndReminderUtils.saveSubscriptionReminderConfig(
                        context = ctx,
                        subscriptionId = updated.id,
                        renewalLeadDays = cleanLeads?.takeIf { it.isNotEmpty() }
                            ?: DeadlineAndReminderUtils.getSubscriptionRenewalLeadDays(ctx, updated),
                        trialReminderEnabled = trialReminderEnabled
                            ?: DeadlineAndReminderUtils.isSubscriptionTrialReminderEnabled(ctx, updated.id),
                        trialLeadDays = trialLeadDaysList
                            ?: DeadlineAndReminderUtils.getSubscriptionTrialLeadDays(ctx, updated.id)
                    )
                }
                if (updated.reminderEnabled && updated.isActive && updated.status.equals("ACTIVE", ignoreCase = true)) {
                    SubscriptionNotificationScheduler.schedule(ctx, updated)
                    SubscriptionNotificationScheduler.checkAndNotifyIfDueNow(ctx, updated)
                } else {
                    SubscriptionNotificationScheduler.cancel(ctx, updated.id)
                }
            }
        }
    }

    fun toggleAutoRenew(subscription: SubscriptionEntity) {
        viewModelScope.launch {
            val updated = subscription.copy(
                autoDebit = !subscription.autoDebit,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateSubscription(updated)
        }
    }

    fun updateLinkedAccount(subscription: SubscriptionEntity, newAccountId: String) {
        viewModelScope.launch {
            val updated = subscription.copy(
                accountId = newAccountId,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateSubscription(updated)
        }
    }

    /**
     * Executes real payment:
     * 1. Creates AccountTransaction (deducting real balance from account)
     * 2. Deducts account.current_balance
     * 3. Advances subscription's nextRenewalDate by 1 cycle
     * 4. Increments totalPaidCount and totalSpent
     * 5. Reschedules reminders and triggers widgets and sync
     */
    fun payNow(
        subscription: SubscriptionEntity,
        overrideAccountId: String? = null,
        context: Context? = null
    ) {
        if (_flags.value.isSubmitting) return

        val targetAccountId = if (!overrideAccountId.isNullOrBlank()) overrideAccountId else subscription.accountId
        if (targetAccountId.isBlank()) {
            _flags.update { it.copy(errorMessage = "Please link a wallet to pay this subscription") }
            return
        }

        _flags.update { it.copy(isSubmitting = true, errorMessage = null, paymentSuccessMessage = null) }

        viewModelScope.launch {
            try {
                val account = dao.getAccountByIdSync(targetAccountId)
                if (account == null) {
                    _flags.update { it.copy(errorMessage = "Selected wallet not found", isSubmitting = false) }
                    return@launch
                }

                val now = System.currentTimeMillis()
                val expenseInSubCurrency = subscription.amount
                if (!expenseInSubCurrency.isValidAmount()) {
                    _flags.update { it.copy(errorMessage = "Invalid subscription amount", isSubmitting = false) }
                    return@launch
                }
                val expenseInAccountCurrency = CurrencyConverter.convert(
                    amount = expenseInSubCurrency,
                    fromCurrency = subscription.currency,
                    toCurrency = account.currency
                )
                if (expenseInAccountCurrency == null) {
                    _flags.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "FX rate unavailable for ${subscription.currency} -> ${account.currency}"
                        )
                    }
                    return@launch
                }

                // 1. Advance subscription renewal date and execute atomic debit + transaction
                val cycleBase = if (subscription.nextRenewalDate > now) subscription.nextRenewalDate else now
                val anchorDay = Calendar.getInstance().apply {
                    timeInMillis = subscription.createdAt.takeIf { it > 0L } ?: subscription.nextRenewalDate
                }.get(Calendar.DAY_OF_MONTH)
                val nextRenewal = calculateNextCycleTimestamp(cycleBase, subscription.billingCycle, anchorDayOfMonth = anchorDay)
                val paid = dao.executeSubscriptionPayment(
                    subscriptionId = subscription.id,
                    targetAccountId = targetAccountId,
                    cycleRenewalTs = subscription.nextRenewalDate,
                    amountInAccountCurrency = expenseInAccountCurrency,
                    amountInSubCurrency = expenseInSubCurrency,
                    nextRenewalDate = nextRenewal,
                    now = now
                )

                if (!paid) {
                    _flags.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = "Payment could not be recorded for this cycle"
                        )
                    }
                    return@launch
                }

                val updatedSub = dao.getSubscriptionByIdSync(subscription.id) ?: subscription.copy(
                    accountId = targetAccountId,
                    nextRenewalDate = nextRenewal,
                    hasFreeTrial = false,
                    updatedAt = now
                )

                // 2. Reschedule notification for next renewal cycle and update widgets + sync
                val ctx = context ?: appContext
                ctx?.let { activeCtx ->
                    SubscriptionNotificationScheduler.cancel(activeCtx, updatedSub.id)
                    if (updatedSub.reminderEnabled && updatedSub.isActive && updatedSub.status.equals("ACTIVE", ignoreCase = true)) {
                        SubscriptionNotificationScheduler.schedule(activeCtx, updatedSub)
                    }
                    SummaryWidgetProvider.triggerUpdate(activeCtx)
                    HeatmapWidgetProvider.triggerUpdate(activeCtx)
                    com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(activeCtx)
                    SyncWorker.scheduleOneTime(activeCtx)
                    try {
                        com.oryno.piggy_ledger.analytics.NotificationAnalytics.checkAndEmitConversion(
                            activeCtx,
                            "subscription_paid"
                        )
                    } catch (_: Exception) { }
                }
                PostHog.capture(
                    event = "subscription_paid",
                    properties = mapOf(
                        "subscription_name" to subscription.name,
                        "amount" to expenseInSubCurrency,
                        "currency" to subscription.currency,
                        "account_name" to account.name
                    )
                )

                _flags.update {
                    it.copy(
                        isSubmitting = false,
                        paymentSuccessMessage = "${subscription.name}: ${com.oryno.piggy_ledger.ui.formatSubAmount(expenseInSubCurrency)} ${subscription.currency}"
                    )
                }
            } catch (e: Exception) {
                val activeCtx = context ?: appContext
                val friendlyMsg = if (activeCtx != null) {
                    com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.sanitizeOrFallback(
                        context = activeCtx,
                        throwable = e,
                        rawMessage = e.message,
                        fallbackRes = com.oryno.piggy_ledger.R.string.error_payment_failed
                    )
                } else {
                    com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.sanitizeMessageOrDefault(
                        throwable = e,
                        rawMessage = e.message,
                        defaultMessage = "Payment couldn't be completed. Please check the account balance and try again."
                    )
                }
                _flags.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = friendlyMsg
                    )
                }
            }
        }
    }

    fun updateReminderSettings(
        subscription: SubscriptionEntity,
        enabled: Boolean,
        leadDays: Int,
        dailyRepeat: Boolean,
        context: Context
    ) {
        viewModelScope.launch {
            val updated = subscription.copy(
                reminderEnabled = enabled,
                reminderLeadDays = leadDays,
                reminderDailyRepeat = dailyRepeat,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateSubscription(updated)
            DeadlineAndReminderUtils.saveSubscriptionReminderConfig(
                context = context,
                subscriptionId = updated.id,
                renewalLeadDays = listOf(leadDays),
                trialReminderEnabled = DeadlineAndReminderUtils.isSubscriptionTrialReminderEnabled(context, updated.id),
                trialLeadDays = DeadlineAndReminderUtils.getSubscriptionTrialLeadDays(context, updated.id)
            )
            if (enabled && updated.status.equals("ACTIVE", ignoreCase = true) && updated.isActive) {
                SubscriptionNotificationScheduler.schedule(context, updated)
                SubscriptionNotificationScheduler.checkAndNotifyIfDueNow(context, updated)
            } else {
                SubscriptionNotificationScheduler.cancel(context, updated.id)
            }
        }
    }

    fun pauseSubscription(subscription: SubscriptionEntity, context: Context? = null) {
        viewModelScope.launch {
            val updated = subscription.copy(
                status = "PAUSED",
                isActive = false,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateSubscription(updated)
            context?.let { SubscriptionNotificationScheduler.cancel(it, subscription.id) }
            PostHog.capture(
                event = "subscription_paused",
                properties = mapOf("name" to subscription.name)
            )
        }
    }

    fun resumeSubscription(subscription: SubscriptionEntity, context: Context? = null) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nextRenewal = if (subscription.nextRenewalDate <= now) {
                calculateNextCycleTimestamp(now, subscription.billingCycle)
            } else {
                subscription.nextRenewalDate
            }
            val updated = subscription.copy(
                status = "ACTIVE",
                isActive = true,
                nextRenewalDate = nextRenewal,
                updatedAt = now
            )
            repository.updateSubscription(updated)
            context?.let { SubscriptionNotificationScheduler.schedule(it, updated) }
            PostHog.capture(
                event = "subscription_resumed",
                properties = mapOf("name" to subscription.name)
            )
        }
    }

    fun archiveSubscription(subscription: SubscriptionEntity, context: Context? = null) {
        viewModelScope.launch {
            val updated = subscription.copy(
                status = "ARCHIVED",
                isActive = false,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateSubscription(updated)
            context?.let { SubscriptionNotificationScheduler.cancel(it, subscription.id) }
            PostHog.capture(
                event = "subscription_archived",
                properties = mapOf("name" to subscription.name)
            )
        }
    }

    fun reactivateSubscription(subscription: SubscriptionEntity, context: Context? = null) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nextRenewal = calculateNextCycleTimestamp(now, subscription.billingCycle)
            val updated = subscription.copy(
                status = "ACTIVE",
                isActive = true,
                nextRenewalDate = nextRenewal,
                updatedAt = now
            )
            repository.updateSubscription(updated)
            context?.let { SubscriptionNotificationScheduler.schedule(it, updated) }
            PostHog.capture(
                event = "subscription_reactivated",
                properties = mapOf("name" to subscription.name)
            )
        }
    }

    fun deleteSubscription(id: String, context: Context? = null) {
        viewModelScope.launch {
            context?.let {
                SubscriptionNotificationScheduler.cancel(it, id)
                DeadlineAndReminderUtils.clearSubscriptionPrefs(it, id)
            }
            repository.deleteSubscription(id)
        }
    }

    private fun calculateNextCycleTimestamp(
        baseTime: Long,
        billingCycle: String,
        anchorDayOfMonth: Int? = null
    ): Long {
        return SubscriptionAutoDebitHelper.calculateNextCycleTimestamp(
            baseTime = baseTime,
            billingCycle = billingCycle,
            anchorDayOfMonth = anchorDayOfMonth
        )
    }
}
