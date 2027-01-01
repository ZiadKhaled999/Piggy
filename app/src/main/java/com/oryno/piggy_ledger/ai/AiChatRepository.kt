package com.oryno.piggy_ledger.ai

import com.clerk.api.Clerk
import com.clerk.api.network.model.error.ClerkErrorResponse
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.session.GetTokenOptions
import com.clerk.api.session.fetchToken
import com.oryno.piggy_ledger.BuildConfig
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.AiChatMessage
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.wealth.MarketCountries
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.coroutineContext

import com.oryno.piggy_ledger.data.AiConversation

sealed class ClerkJwtResolution {
    data class Token(val jwt: String) : ClerkJwtResolution()
    data object SignedOut : ClerkJwtResolution()
    data object SessionHydratingTimeout : ClerkJwtResolution()
    data class FetchFailed(val message: String, val isNetworkError: Boolean) : ClerkJwtResolution()
}

class AiChatRepository(
    private val dao: PiggyLedgerDao,
    private val context: android.content.Context? = null,
    private val gatewayUrl: String = DEFAULT_GATEWAY_URL,
    private val client: OkHttpClient = defaultHttpClient(),
    private val clerkTokenFetcher: (suspend (forceRefresh: Boolean) -> String?)? = null
) {

    companion object {
        const val DEFAULT_GATEWAY_URL = "https://piggy-ai-gateway.albhyrytwamrwhy.workers.dev/"
        const val DEEPSEEK_CHAT_MODEL = "deepseek-chat"
        private const val SESSION_HYDRATION_TIMEOUT_MS = 8_000L
        private val CLIENT_USER_AGENT = "PiggyLedger-Android/${BuildConfig.VERSION_NAME}"

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        private fun isNetworkThrowable(t: Throwable?): Boolean {
            if (t == null) return false
            return t is IOException ||
                t.cause is IOException ||
                t.message?.contains("Unable to resolve host", ignoreCase = true) == true ||
                t.message?.contains("timeout", ignoreCase = true) == true ||
                t.message?.contains("network", ignoreCase = true) == true ||
                t.message?.contains("connect", ignoreCase = true) == true
        }

        private fun extractClerkFailureDetail(res: ClerkResult.Failure<*>): Pair<String, Boolean> {
            val errResp = res.error as? ClerkErrorResponse
            val firstErr = errResp?.errors?.firstOrNull()
            val message = firstErr?.longMessage
                ?.takeIf { it.isNotBlank() }
                ?: firstErr?.message?.takeIf { it.isNotBlank() }
                ?: res.throwable?.message?.takeIf { it.isNotBlank() }
                ?: "Unable to retrieve session token"
            return message to isNetworkThrowable(res.throwable)
        }

        private fun currentClerkSession() = try {
            Clerk.sessionFlow.value ?: Clerk.session
        } catch (_: Throwable) {
            null
        }

        private fun hasAnySignedInSignal(context: android.content.Context?): Boolean {
            val hasClerkUser = try {
                (Clerk.userFlow.value ?: Clerk.user) != null
            } catch (_: Throwable) {
                false
            }
            if (hasClerkUser) return true
            return context != null && try {
                UserPreferences.getAuthenticatedSync(context)
            } catch (_: Throwable) {
                false
            }
        }

        suspend fun fetchActiveClerkJwtDetailed(
            context: android.content.Context?,
            forceRefresh: Boolean
        ): ClerkJwtResolution {
            var session = currentClerkSession()
            if (session == null) {
                if (!hasAnySignedInSignal(context)) {
                    return ClerkJwtResolution.SignedOut
                }
                // Wait briefly for Clerk SDK to finish hydrating persisted session after cold start/resume
                android.util.Log.i("AiChat", "Clerk session null while user appears signed in; waiting up to ${SESSION_HYDRATION_TIMEOUT_MS}ms for hydration")
                session = withTimeoutOrNull(SESSION_HYDRATION_TIMEOUT_MS) {
                    try {
                        Clerk.sessionFlow.filterNotNull().firstOrNull()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    }
                } ?: currentClerkSession()
            }

            if (session == null) {
                return if (hasAnySignedInSignal(context)) {
                    android.util.Log.w("AiChat", "Clerk session still null after hydration wait despite signed-in state")
                    ClerkJwtResolution.SessionHydratingTimeout
                } else {
                    ClerkJwtResolution.SignedOut
                }
            }

            return try {
                val res = session.fetchToken(GetTokenOptions(skipCache = forceRefresh))
                when (res) {
                    is ClerkResult.Success -> {
                        val jwt = res.value.jwt.takeIf { it.isNotBlank() }
                        if (jwt != null) {
                            ClerkJwtResolution.Token(jwt)
                        } else {
                            android.util.Log.w("AiChat", "Clerk fetchToken(forceRefresh=$forceRefresh) returned blank JWT")
                            ClerkJwtResolution.FetchFailed("Received an empty session token.", isNetworkError = false)
                        }
                    }
                    is ClerkResult.Failure -> {
                        val (detail, isNet) = extractClerkFailureDetail(res)
                        android.util.Log.w("AiChat", "Clerk fetchToken(forceRefresh=$forceRefresh) failed (network=$isNet): $detail")
                        ClerkJwtResolution.FetchFailed(detail, isNetworkError = isNet)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val isNet = isNetworkThrowable(t)
                android.util.Log.w("AiChat", "Clerk fetchToken(forceRefresh=$forceRefresh) threw (network=$isNet): ${t.message}")
                ClerkJwtResolution.FetchFailed(
                    message = t.message?.takeIf { it.isNotBlank() } ?: "Token refresh failed",
                    isNetworkError = isNet
                )
            }
        }

        suspend fun fetchActiveClerkJwt(forceRefresh: Boolean): String? =
            (fetchActiveClerkJwtDetailed(context = null, forceRefresh = forceRefresh) as? ClerkJwtResolution.Token)?.jwt
    }

    private suspend fun resolveClerkJwtDetailed(forceRefresh: Boolean = false): ClerkJwtResolution {
        val injectedFetcher = clerkTokenFetcher
        if (injectedFetcher != null) {
            val initial = try {
                injectedFetcher(forceRefresh)?.takeIf { it.isNotBlank() }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                return ClerkJwtResolution.FetchFailed(
                    message = t.message ?: "Token refresh failed",
                    isNetworkError = isNetworkThrowable(t)
                )
            }
            if (initial != null) return ClerkJwtResolution.Token(initial)
            if (forceRefresh) return ClerkJwtResolution.SignedOut
            val retried = try {
                injectedFetcher(true)?.takeIf { it.isNotBlank() }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                return ClerkJwtResolution.FetchFailed(
                    message = t.message ?: "Token refresh failed",
                    isNetworkError = isNetworkThrowable(t)
                )
            }
            return if (retried != null) ClerkJwtResolution.Token(retried) else ClerkJwtResolution.SignedOut
        }

        val initial = fetchActiveClerkJwtDetailed(context = context, forceRefresh = forceRefresh)
        if (initial is ClerkJwtResolution.Token || forceRefresh) return initial
        if (initial is ClerkJwtResolution.SignedOut) return initial

        // Give one brief backoff retry with skipCache=true for transient token/hydration hiccups
        delay(350L)
        return fetchActiveClerkJwtDetailed(context = context, forceRefresh = true)
    }

    private fun toAuthFailureException(resolution: ClerkJwtResolution): Exception = when (resolution) {
        is ClerkJwtResolution.SignedOut -> Exception("Please sign in to your account to use Piggy AI.")
        is ClerkJwtResolution.SessionHydratingTimeout -> Exception("Session is still syncing with our servers. Please wait a moment and tap Retry.")
        is ClerkJwtResolution.FetchFailed -> if (resolution.isNetworkError) {
            Exception("Internet connection appears to be offline while refreshing your session.")
        } else {
            Exception("Couldn't verify your session right now (${resolution.message}). Please tap Retry.")
        }
        is ClerkJwtResolution.Token -> Exception("Couldn't verify your session right now. Please tap Retry.")
    }

    private fun resolveActiveUserId(): String = try {
        (Clerk.userFlow.value ?: Clerk.user)?.id
    } catch (_: Throwable) {
        null
    } ?: "local_user"

    private fun triggerSync(ctx: android.content.Context? = context) {
        ctx?.let { com.oryno.piggy_ledger.service.SyncWorker.scheduleOneTime(it) }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        classDiscriminator = "type"
        encodeDefaults = true
        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        explicitNulls = false
    }

    fun getAllConversations(): Flow<List<AiConversation>> {
        return dao.getAllConversationsFlow()
    }

    suspend fun saveConversation(conversation: AiConversation) {
        val userId = resolveActiveUserId()
        val updatedConversation = if (conversation.userId.isBlank()) conversation.copy(userId = userId) else conversation
        dao.insertConversation(updatedConversation)
        triggerSync()
    }

    suspend fun updateConversationTitle(id: String, title: String) {
        dao.updateConversationTitle(id, title)
        triggerSync()
    }

    suspend fun updateConversationPinned(id: String, isPinned: Boolean) {
        dao.updateConversationPinned(id, isPinned)
        triggerSync()
    }

    suspend fun deleteConversation(context: android.content.Context, id: String) {
        val now = System.currentTimeMillis()
        dao.deleteConversationWithMessages(id, now)
        triggerSync(context)
    }

    fun getChatMessagesForConversation(conversationId: String): Flow<List<AiChatMessage>> {
        return dao.getChatMessagesForConversationFlow(conversationId)
    }

    fun getChatHistory(): Flow<List<AiChatMessage>> {
        return dao.getAllChatMessagesFlow()
    }

    fun getUserAiMessagesCountFlow(): Flow<Int> {
        return dao.getUserAiMessagesCountFlow()
    }

    suspend fun getUserAiMessagesCount(): Int {
        return dao.getUserAiMessagesCount()
    }

    suspend fun saveMessage(
        role: String,
        content: String,
        conversationId: String = "default",
        messageId: String = UUID.randomUUID().toString()
    ): String {
        val userId = resolveActiveUserId()
        dao.insertChatMessage(
            AiChatMessage(
                id = messageId,
                conversationId = conversationId,
                role = role,
                content = content,
                userId = userId
            )
        )
        triggerSync()
        return messageId
    }

    suspend fun clearHistoryForConversation(conversationId: String) {
        dao.deleteChatMessagesForConversation(conversationId)
        triggerSync()
    }

    suspend fun clearHistory() {
        dao.clearChatMessages()
        triggerSync()
    }

    suspend fun deleteMessage(id: String) {
        dao.deleteChatMessageById(id)
        triggerSync()
    }

    private fun formatString(
        context: android.content.Context?,
        resId: Int,
        fallback: String,
        vararg args: Any
    ): String {
        return try {
            if (context != null) {
                if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
            } else {
                fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun formatCompactAmount(amount: Double, currency: String): String {
        val absVal = kotlin.math.abs(amount)
        val formatted = if (absVal >= 1000.0) {
            java.text.NumberFormat.getNumberInstance(java.util.Locale.US).apply {
                maximumFractionDigits = 0
            }.format(absVal)
        } else if (absVal % 1.0 == 0.0) {
            absVal.toInt().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", absVal)
        }
        return "$formatted $currency"
    }

    private fun toPrimaryAmount(amount: Double, fromCurrency: String?, primaryCurrency: String): Double {
        return CurrencyConverter.convert(amount, fromCurrency ?: primaryCurrency, primaryCurrency) ?: amount
    }

    private fun monthlyEquivalent(amount: Double, billingCycle: String): Double {
        return when (billingCycle.uppercase(java.util.Locale.US)) {
            "WEEKLY" -> amount * 4.33
            "QUARTERLY" -> amount / 3.0
            "YEARLY", "ANNUAL" -> amount / 12.0
            else -> amount
        }
    }

    private fun redactPromptPii(text: String): String {
        return text
            .replace(Regex("""\b(?:\d[ -]?){12,19}\b"""), "[REDACTED_CARD]")
            .replace(Regex("""(?:\+?20|0)?1[0125]\d{8}\b"""), "[REDACTED_PHONE]")
    }

    private enum class PlannedStepType {
        TRANSACTIONS,
        KEYWORD_OR_CATEGORY,
        ACCOUNTS,
        GOALS,
        LOANS,
        STREAK,
        PENDING_SMS,
        PACE_CALC,
        INVESTMENTS,
        SUBSCRIPTIONS
    }

    private data class QueryTimeframe(
        val days: Int,
        val label: String,
        val cutoffMillis: Long
    )

    private fun extractTimeframe(context: android.content.Context?, userText: String): QueryTimeframe? {
        val lower = userText.lowercase()
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        Regex("""(\d+)\s*(?:weeks?|wks?|أسبوع|أسابيع|اسبوع|اسابيع)""").find(lower)?.let { m ->
            val n = (m.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 52)
            return QueryTimeframe(
                days = n * 7,
                label = formatString(context, R.string.ai_timeframe_n_weeks, "last $n weeks", n),
                cutoffMillis = now - n * 7L * dayMs
            )
        }
        if (lower.contains("أسبوعين") || lower.contains("اسبوعين") || lower.contains("two weeks") || lower.contains("2 weeks") || lower.contains("fortnight")) {
            return QueryTimeframe(
                days = 14,
                label = formatString(context, R.string.ai_timeframe_n_weeks, "last 2 weeks", 2),
                cutoffMillis = now - 14L * dayMs
            )
        }
        Regex("""(\d+)\s*(?:months?|mos?|شهر|شهور|أشهر)""").find(lower)?.let { m ->
            val n = (m.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 24)
            return QueryTimeframe(
                days = n * 30,
                label = formatString(context, R.string.ai_timeframe_n_months, "last $n months", n),
                cutoffMillis = now - n * 30L * dayMs
            )
        }
        Regex("""(\d+)\s*(?:days?|يوم|أيام|ايام)""").find(lower)?.let { m ->
            val n = (m.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 365)
            return QueryTimeframe(
                days = n,
                label = formatString(context, R.string.ai_timeframe_n_days, "last $n days", n),
                cutoffMillis = now - n * dayMs
            )
        }
        if (lower.contains("today") || lower.contains("النهاردة") || lower.contains("النهارده") || lower.contains("اليوم")) {
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return QueryTimeframe(1, formatString(context, R.string.ai_timeframe_today, "today"), cal.timeInMillis)
        }
        if (lower.contains("yesterday") || lower.contains("امبارح") || lower.contains("أمس")) {
            val cal = java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_YEAR, -1)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return QueryTimeframe(2, formatString(context, R.string.ai_timeframe_yesterday, "yesterday"), cal.timeInMillis)
        }
        if (lower.contains("this week") || lower.contains("الأسبوع") || lower.contains("الاسبوع")) {
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.DAY_OF_WEEK, firstDayOfWeek)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return QueryTimeframe(7, formatString(context, R.string.ai_timeframe_this_week, "this week"), cal.timeInMillis)
        }
        if (lower.contains("this month") || lower.contains("الشهر الحالي") || (lower.contains("الشهر") && !lower.contains("اللي فات") && !lower.contains("الماضي") && !lower.contains("last month"))) {
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.DAY_OF_MONTH, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return QueryTimeframe(30, formatString(context, R.string.ai_timeframe_this_month, "this month"), cal.timeInMillis)
        }
        if (lower.contains("this year") || lower.contains("السنة الحالية") || (lower.contains("السنة") && !lower.contains("اللي فاتت") && !lower.contains("الماضية") && !lower.contains("last year"))) {
            val cal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.DAY_OF_YEAR, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return QueryTimeframe(365, formatString(context, R.string.ai_timeframe_this_year, "this year"), cal.timeInMillis)
        }
        return null
    }

    private fun extractFocusKeyword(
        userText: String,
        allTransactions: List<com.oryno.piggy_ledger.data.AccountTransaction>
    ): String? {
        val lower = userText.lowercase()
        // 1. Check direct match against real merchants in the user's ledger
        val distinctMerchants = allTransactions
            .map { it.merchant.trim() }
            .filter { it.length >= 3 }
            .distinct()
        distinctMerchants.firstOrNull { merchant ->
            lower.contains(merchant.lowercase())
        }?.let { return it }

        // 2. Check common spending topics/categories (EN + AR/EG)
        val topicKeywords = listOf(
            "coffee", "cafe", "dining", "restaurant", "food", "groceries", "supermarket",
            "uber", "careem", "transport", "fuel", "gas", "rent", "bills", "electricity",
            "internet", "vodafone", "orange", "etisalat", "we", "instapay", "fawry",
            "amazon", "noon", "talabat", "shopping", "clothes", "pharmacy", "medical",
            "subscription", "netflix", "spotify", "gym", "salary", "freelance",
            "قهوة", "كافيه", "مطاعم", "أكل", "اكل", "طلبات", "سوبرماركت", "بقالة",
            "مواصلات", "أوبر", "اوبر", "بنزين", "إيجار", "ايجار", "فواتير", "كهرباء",
            "نت", "فودافون", "انستاباي", "شوبينج", "لبس", "صيدلية", "اشتراكات", "مرتب"
        )
        return topicKeywords.firstOrNull { kw -> lower.contains(kw) }
    }

    private fun planStepsForQuery(
        userText: String,
        timeframe: QueryTimeframe?,
        focusKeyword: String?,
        hasLoans: Boolean
    ): List<PlannedStepType> {
        val lower = userText.lowercase()
        val mentionsStreak = lower.contains("streak") || lower.contains("habit") || lower.contains("logged today") ||
            lower.contains("ستريك") || lower.contains("انتظام") || lower.contains("سلسلة")
        val mentionsLoans = lower.contains("loan") || lower.contains("debt") || lower.contains("owe") ||
            lower.contains("borrow") || lower.contains("lent") || lower.contains("repay") ||
            lower.contains("قرض") || lower.contains("قروض") || lower.contains("ديون") || lower.contains("سلف") || lower.contains("مديون")
        val mentionsGoals = lower.contains("goal") || lower.contains("sav") || lower.contains("target") ||
            lower.contains("هدف") || lower.contains("أهداف") || lower.contains("تحويش") || lower.contains("ادخار") || lower.contains("احوش")
        val mentionsPending = lower.contains("pending") || lower.contains("sms") || lower.contains("alert") ||
            lower.contains("رسالة") || lower.contains("رسايل") || lower.contains("معلق")
        val mentionsAccounts = lower.contains("account") || lower.contains("balance") || lower.contains("bank") ||
            lower.contains("wallet") || lower.contains("liquidity") || lower.contains("net worth") ||
            lower.contains("حساب") || lower.contains("رصيد") || lower.contains("أرصدة") || lower.contains("محفظة") || lower.contains("بنك") || lower.contains("فلوسي")
        val mentionsInvestments = AiVisualBlockBuilder.isInvestmentsQuery(userText) ||
            AiVisualBlockBuilder.isCommodityChartQuery(userText)
        val mentionsSubscriptions = AiVisualBlockBuilder.isSubscriptionsQuery(userText)
        val mentionsSpendingOrAudit = focusKeyword != null || timeframe != null ||
            lower.contains("spend") || lower.contains("expense") || lower.contains("budget") ||
            lower.contains("audit") || lower.contains("cash flow") || lower.contains("trend") ||
            lower.contains("forecast") || lower.contains("optimize") || lower.contains("income") ||
            lower.contains("compare") || lower.contains("pace") || lower.contains("runway") ||
            lower.contains("صرف") || lower.contains("مصاريف") || lower.contains("دخل") ||
            lower.contains("ميزانية") || lower.contains("معدل") || lower.contains("تحليل") || lower.contains("توفير")

        val planned = linkedSetOf<PlannedStepType>()

        when {
            mentionsInvestments -> {
                planned.add(PlannedStepType.INVESTMENTS)
                planned.add(PlannedStepType.ACCOUNTS)
                planned.add(PlannedStepType.TRANSACTIONS)
            }
            mentionsSubscriptions -> {
                planned.add(PlannedStepType.SUBSCRIPTIONS)
                planned.add(PlannedStepType.ACCOUNTS)
                planned.add(PlannedStepType.TRANSACTIONS)
            }
            mentionsStreak && !mentionsLoans && !mentionsGoals -> {
                planned.add(PlannedStepType.STREAK)
                planned.add(PlannedStepType.TRANSACTIONS)
                planned.add(PlannedStepType.ACCOUNTS)
                if (mentionsPending) planned.add(PlannedStepType.PENDING_SMS)
            }
            mentionsLoans -> {
                planned.add(PlannedStepType.LOANS)
                planned.add(PlannedStepType.ACCOUNTS)
                planned.add(PlannedStepType.TRANSACTIONS)
                if (mentionsGoals || mentionsSpendingOrAudit) planned.add(PlannedStepType.PACE_CALC)
            }
            mentionsGoals -> {
                planned.add(PlannedStepType.GOALS)
                planned.add(PlannedStepType.ACCOUNTS)
                planned.add(PlannedStepType.TRANSACTIONS)
                planned.add(PlannedStepType.PACE_CALC)
            }
            mentionsPending -> {
                planned.add(PlannedStepType.PENDING_SMS)
                planned.add(PlannedStepType.TRANSACTIONS)
                planned.add(PlannedStepType.ACCOUNTS)
            }
            mentionsAccounts && !mentionsSpendingOrAudit -> {
                planned.add(PlannedStepType.ACCOUNTS)
                planned.add(PlannedStepType.TRANSACTIONS)
                planned.add(PlannedStepType.GOALS)
                if (hasLoans || lower.contains("net")) planned.add(PlannedStepType.LOANS)
            }
            mentionsSpendingOrAudit -> {
                planned.add(PlannedStepType.TRANSACTIONS)
                planned.add(PlannedStepType.KEYWORD_OR_CATEGORY)
                planned.add(PlannedStepType.ACCOUNTS)
                planned.add(PlannedStepType.PACE_CALC)
                if (lower.contains("optimize") || lower.contains("budget") || lower.contains("save") || lower.contains("توفير")) {
                    planned.add(PlannedStepType.GOALS)
                }
            }
            else -> {
                // Broad/open question -> balanced 4-step financial snapshot
                planned.add(PlannedStepType.ACCOUNTS)
                planned.add(PlannedStepType.TRANSACTIONS)
                planned.add(PlannedStepType.KEYWORD_OR_CATEGORY)
                planned.add(PlannedStepType.GOALS)
                if (hasLoans) planned.add(PlannedStepType.LOANS)
            }
        }

        // Guarantee between 3 and 5 steps
        val fallbackOrder = listOf(
            PlannedStepType.ACCOUNTS,
            PlannedStepType.TRANSACTIONS,
            PlannedStepType.KEYWORD_OR_CATEGORY,
            PlannedStepType.PACE_CALC,
            PlannedStepType.GOALS
        )
        for (candidate in fallbackOrder) {
            if (planned.size >= 3) break
            planned.add(candidate)
        }

        return planned.take(5)
    }

    suspend fun fetchContextData(context: android.content.Context? = null): String {
        return fetchContextDataWithSteps(
            context = context,
            userText = "",
            isArabic = false,
            onToolStepUpdated = {}
        )
    }

    suspend fun fetchContextDataWithSteps(
        context: android.content.Context? = null,
        userText: String = "",
        isArabic: Boolean = false,
        onToolStepUpdated: suspend (ToolStepRecord) -> Unit
    ): String = withContext(Dispatchers.IO) {
        return@withContext try {
            // Load ALL real ledger tables without artificial exclusion or caps
            val allAccountsList = dao.getAllAccountsSync().filter { !it.is_deleted && !it.isSystemAccount }
            val accountsMap = allAccountsList.associateBy { it.id }
            val accounts = allAccountsList.filter { !it.exclude_from_all }
            val excludedAccountIds = allAccountsList.filter { it.exclude_from_all }.map { it.id }.toSet()
            val primaryCurrency = accounts.firstOrNull()?.currency ?: allAccountsList.firstOrNull()?.currency ?: "EGP"

            val allAccountTxs = dao.getAllAccountTransactionsSync()
                .filter { !it.is_deleted }
                .sortedByDescending { it.timestamp }
            val goals = dao.getActiveGoalsSync()
            val goalTransactions = dao.getActiveTransactionsSync()
            val loans = dao.getAllLoansSync().filter { !it.is_deleted }
            val loanPayments = dao.getAllLoanPaymentsSync().filter { !it.is_deleted }
            val pending = dao.getAllPendingTransactionsSync().filter { !it.is_deleted }
            val subscriptions = dao.getAllSubscriptionsSync().filter { !it.is_deleted }
            val assets = dao.getAllAssetsSync().filter { !it.is_deleted }
            val countryCode = if (context != null) {
                UserPreferences(context).marketCountryCode.firstOrNull()?.takeIf { it.isNotBlank() } ?: "EG"
            } else {
                "EG"
            }
            val liveRates = kotlinx.coroutines.withTimeoutOrNull(3000L) {
                com.oryno.piggy_ledger.data.repository.MarketRatesRepository(dao)
                    .getOrFetchMarketRates(countryCode = countryCode, forceRefresh = false)
            } ?: dao.getLiveMarketRatesSync() ?: com.oryno.piggy_ledger.data.LiveMarketRatesEntity()
            val ratesCurrency = liveRates.currency.takeIf { it.isNotBlank() && it != "???" }
                ?: MarketCountries.findByCode(countryCode).currency
            val portfolioValuation = com.oryno.piggy_ledger.domain.usecase.CalculatePortfolioValueUseCase()(assets, liveRates)
            val journalTransfers = dao.getAllJournalEntriesSync()
                .filter { !it.is_deleted && it.type == com.oryno.piggy_ledger.data.JournalType.TRANSFER }
                .sortedByDescending { it.date }

            val timeframe = extractTimeframe(context, userText)
            val timeframeLabel = timeframe?.label
                ?: formatString(context, R.string.ai_timeframe_all_recent, "recent history")
            val scopedTxs = if (timeframe != null) {
                allAccountTxs.filter { it.timestamp >= timeframe.cutoffMillis }
            } else {
                allAccountTxs
            }
            val focusKeyword = extractFocusKeyword(userText, scopedTxs.ifEmpty { allAccountTxs })
            val plan = planStepsForQuery(
                userText = userText,
                timeframe = timeframe,
                focusKeyword = focusKeyword,
                hasLoans = loans.isNotEmpty()
            )

            // Execute each planned step deliberately one-by-one (Labor Perception Bias pacing)
            val lowerQuery = userText.lowercase()
            val isIncomeFocused = lowerQuery.contains("income") || lowerQuery.contains("salary") ||
                lowerQuery.contains("earn") || lowerQuery.contains("دخل") || lowerQuery.contains("مرتب")
            val isAuditFocused = lowerQuery.contains("audit") || lowerQuery.contains("cash flow") ||
                lowerQuery.contains("تدفق") || lowerQuery.contains("مراجعة")
            val isLiquidityFocused = lowerQuery.contains("liquidity") || lowerQuery.contains("cash") ||
                lowerQuery.contains("runway") || lowerQuery.contains("سيولة") || lowerQuery.contains("كاش")

            for ((idx, stepType) in plan.withIndex()) {
                coroutineContext.ensureActive()
                val stepId = "step_${idx}_${stepType.name}"
                val title = when (stepType) {
                    PlannedStepType.TRANSACTIONS -> when {
                        timeframe != null -> formatString(
                            context, R.string.ai_step_tx_timeframe,
                            "Scanning transactions (${timeframe.label})", timeframe.label
                        )
                        isIncomeFocused -> formatString(
                            context, R.string.ai_step_tx_income,
                            "Reviewing income & inflow records"
                        )
                        isAuditFocused -> formatString(
                            context, R.string.ai_step_tx_audit,
                            "Auditing cash flow ledger"
                        )
                        else -> formatString(
                            context, R.string.ai_step_tx_general,
                            "Scanning recent account activity"
                        )
                    }
                    PlannedStepType.KEYWORD_OR_CATEGORY -> if (focusKeyword != null) {
                        formatString(
                            context, R.string.ai_step_keyword_search,
                            "Searching ledger for \"$focusKeyword\"", focusKeyword
                        )
                    } else {
                        formatString(
                            context, R.string.ai_step_category_group,
                            "Grouping spending categories ($timeframeLabel)", timeframeLabel
                        )
                    }
                    PlannedStepType.ACCOUNTS -> if (isLiquidityFocused) {
                        formatString(context, R.string.ai_step_acc_liquidity, "Checking liquidity across accounts")
                    } else {
                        formatString(context, R.string.ai_step_acc_balances, "Inspecting active account balances")
                    }
                    PlannedStepType.GOALS -> formatString(
                        context, R.string.ai_step_goals_pacing, "Evaluating savings goal pacing"
                    )
                    PlannedStepType.LOANS -> formatString(
                        context, R.string.ai_step_loans_check, "Checking loan & repayment balances"
                    )
                    PlannedStepType.STREAK -> formatString(
                        context, R.string.ai_step_streak_search, "Searching logging streak activity"
                    )
                    PlannedStepType.PENDING_SMS -> formatString(
                        context, R.string.ai_step_sms_scan, "Scanning pending SMS alerts"
                    )
                    PlannedStepType.PACE_CALC -> formatString(
                        context, R.string.ai_step_pace_calc,
                        "Calculating daily spending pace ($timeframeLabel)", timeframeLabel
                    )
                    PlannedStepType.INVESTMENTS -> formatString(
                        context, R.string.ai_step_invest_check,
                        "Checking investments & live market rates"
                    )
                    PlannedStepType.SUBSCRIPTIONS -> formatString(
                        context, R.string.ai_step_subs_check,
                        "Reviewing recurring subscriptions"
                    )
                }

                // 1. Open active step card with spinner
                onToolStepUpdated(
                    ToolStepRecord(
                        id = stepId,
                        title = title,
                        detail = null,
                        isCompleted = false,
                        totalSteps = plan.size
                    )
                )

                // Deliberate stepped work pacing (680-900ms per step so progress feels thorough & trustworthy)
                delay(680L + ((idx % 3) * 110L))
                coroutineContext.ensureActive()

                // 2. Compute exact real accomplishment summary from the Room records
                val detail: String = when (stepType) {
                    PlannedStepType.TRANSACTIONS -> {
                        if (scopedTxs.isEmpty()) {
                            formatString(context, R.string.ai_step_tx_empty, "No transactions recorded in this window")
                        } else {
                            val outTotal = scopedTxs.filter { it.amount < 0 }.sumOf { tx ->
                                toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                            }
                            val inTotal = scopedTxs.filter { it.amount > 0 }.sumOf { tx ->
                                toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                            }
                            formatString(
                                context,
                                R.string.ai_step_tx_result,
                                "Found ${scopedTxs.size} entries • Out: ${formatCompactAmount(outTotal, primaryCurrency)} • In: ${formatCompactAmount(inTotal, primaryCurrency)}",
                                scopedTxs.size,
                                formatCompactAmount(outTotal, primaryCurrency),
                                formatCompactAmount(inTotal, primaryCurrency)
                            )
                        }
                    }
                    PlannedStepType.KEYWORD_OR_CATEGORY -> {
                        if (focusKeyword != null) {
                            val matches = scopedTxs.filter {
                                it.merchant.contains(focusKeyword, ignoreCase = true) ||
                                    it.source.contains(focusKeyword, ignoreCase = true)
                            }
                            if (matches.isNotEmpty()) {
                                val matchedTotal = matches.sumOf { tx ->
                                    toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                                }
                                formatString(
                                    context,
                                    R.string.ai_step_keyword_result,
                                    "Matched ${matches.size} entries totaling ${formatCompactAmount(matchedTotal, primaryCurrency)}",
                                    matches.size,
                                    formatCompactAmount(matchedTotal, primaryCurrency)
                                )
                            } else {
                                formatString(
                                    context,
                                    R.string.ai_step_keyword_none,
                                    "0 direct matches for \"$focusKeyword\"; scanned top merchants",
                                    focusKeyword
                                )
                            }
                        } else {
                            val grouped = scopedTxs.filter { it.amount < 0 }
                                .groupBy { it.merchant.ifBlank { "Other" } }
                                .mapValues { e ->
                                    e.value.sumOf { tx ->
                                        toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                                    }
                                }
                            val top = grouped.maxByOrNull { it.value }
                            if (top != null) {
                                formatString(
                                    context,
                                    R.string.ai_step_category_result,
                                    "Top: ${top.key} (${formatCompactAmount(top.value, primaryCurrency)} across ${grouped.size} groups)",
                                    top.key,
                                    formatCompactAmount(top.value, primaryCurrency),
                                    grouped.size
                                )
                            } else {
                                formatString(context, R.string.ai_step_tx_empty, "No transactions recorded in this window")
                            }
                        }
                    }
                    PlannedStepType.ACCOUNTS -> {
                        if (accounts.isEmpty()) {
                            formatString(context, R.string.ai_step_acc_empty, "No active accounts added yet")
                        } else {
                            val net = accounts.sumOf { toPrimaryAmount(it.current_balance, it.currency, primaryCurrency) }
                            formatString(
                                context,
                                R.string.ai_step_acc_result,
                                "Verified ${accounts.size} accounts • Net ${formatCompactAmount(net, primaryCurrency)}",
                                accounts.size,
                                formatCompactAmount(net, primaryCurrency)
                            )
                        }
                    }
                    PlannedStepType.GOALS -> {
                        if (goals.isEmpty()) {
                            formatString(context, R.string.ai_step_goals_empty, "No active savings goals set")
                        } else {
                            val goalIds = goals.map { it.id }.toSet()
                            val savedTotal = goalTransactions.filter { goalIds.contains(it.goalId) }.sumOf { it.amount }
                            formatString(
                                context,
                                R.string.ai_step_goals_result,
                                "Tracked ${goals.size} goals • ${formatCompactAmount(savedTotal, primaryCurrency)} saved overall",
                                goals.size,
                                formatCompactAmount(savedTotal, primaryCurrency)
                            )
                        }
                    }
                    PlannedStepType.LOANS -> {
                        if (loans.isEmpty()) {
                            formatString(context, R.string.ai_step_loans_empty, "No active loans or debts on record")
                        } else {
                            val remainingTotal = loans.sumOf { loan ->
                                val paid = loanPayments.filter { it.loanId == loan.id }.sumOf { it.amount }
                                maxOf(0.0, loan.amount - paid)
                            }
                            formatString(
                                context,
                                R.string.ai_step_loans_result,
                                "Reviewed ${loans.size} loans • ${formatCompactAmount(remainingTotal, primaryCurrency)} remaining",
                                loans.size,
                                formatCompactAmount(remainingTotal, primaryCurrency)
                            )
                        }
                    }
                    PlannedStepType.STREAK -> {
                        val currentStreak = if (context != null) com.oryno.piggy_ledger.data.StreakManager.getStreak(context) else 0
                        val bestStreak = if (context != null) com.oryno.piggy_ledger.data.StreakManager.getLongestStreak(context) else 0
                        formatString(
                            context,
                            R.string.ai_step_streak_result,
                            "Current streak: $currentStreak days (Best: $bestStreak days)",
                            currentStreak,
                            bestStreak
                        )
                    }
                    PlannedStepType.PENDING_SMS -> {
                        if (pending.isEmpty()) {
                            formatString(context, R.string.ai_step_sms_clear, "Inbox clear • 0 pending items")
                        } else {
                            formatString(
                                context,
                                R.string.ai_step_sms_result,
                                "Found ${pending.size} pending SMS items",
                                pending.size
                            )
                        }
                    }
                    PlannedStepType.PACE_CALC -> {
                        val windowDays = (timeframe?.days ?: 30).coerceAtLeast(1)
                        val outSum = scopedTxs.filter { it.amount < 0 }.sumOf { tx ->
                            toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                        }
                        val inSum = scopedTxs.filter { it.amount > 0 }.sumOf { tx ->
                            toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                        }
                        val avgDaily = outSum / windowDays.toDouble()
                        val netFlow = inSum - outSum
                        val sign = if (netFlow >= 0) "+" else "-"
                        formatString(
                            context,
                            R.string.ai_step_pace_result,
                            "Avg spend: ${formatCompactAmount(avgDaily, primaryCurrency)}/day • Net flow $sign${formatCompactAmount(netFlow, primaryCurrency)}",
                            formatCompactAmount(avgDaily, primaryCurrency),
                            "$sign${formatCompactAmount(netFlow, primaryCurrency)}"
                        )
                    }
                    PlannedStepType.INVESTMENTS -> {
                        if (assets.isEmpty()) {
                            formatString(
                                context,
                                R.string.ai_step_invest_rates_only,
                                "Live Gold 21K: ${formatCompactAmount(liveRates.gold21k, ratesCurrency)}/g",
                                formatCompactAmount(liveRates.gold21k, ratesCurrency)
                            )
                        } else {
                            formatString(
                                context,
                                R.string.ai_step_invest_result,
                                "${assets.size} holdings • Live Value ${formatCompactAmount(portfolioValuation.totalValue, primaryCurrency)}",
                                assets.size,
                                formatCompactAmount(portfolioValuation.totalValue, primaryCurrency)
                            )
                        }
                    }
                    PlannedStepType.SUBSCRIPTIONS -> {
                        if (subscriptions.isEmpty()) {
                            formatString(context, R.string.ai_step_subs_empty, "0 subscriptions tracked")
                        } else {
                            val activeMonthly = subscriptions
                                .filter { it.isActive && it.status.equals("ACTIVE", ignoreCase = true) }
                                .sumOf { sub ->
                                    toPrimaryAmount(monthlyEquivalent(sub.amount, sub.billingCycle), sub.currency, primaryCurrency)
                                }
                            formatString(
                                context,
                                R.string.ai_step_subs_result,
                                "Found ${subscriptions.size} subscriptions • ${formatCompactAmount(activeMonthly, primaryCurrency)}/mo",
                                subscriptions.size,
                                formatCompactAmount(activeMonthly, primaryCurrency)
                            )
                        }
                    }
                }

                // 3. Mark step completed with its nested accomplishment line
                onToolStepUpdated(
                    ToolStepRecord(
                        id = stepId,
                        title = title,
                        detail = detail,
                        isCompleted = true,
                        totalSteps = plan.size
                    )
                )
                delay(160L)
            }

            // Construct normalized financial snapshot for LLM reasoning
            val includedTxs = allAccountTxs.filter { !excludedAccountIds.contains(it.account_id) }
            val totalIncome = includedTxs.filter { it.amount > 0 }.sumOf { tx ->
                toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
            }
            val totalExpenses = includedTxs.filter { it.amount < 0 }.sumOf { tx ->
                toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
            }
            val totalNetBalance = accounts.sumOf { toPrimaryAmount(it.current_balance, it.currency, primaryCurrency) }
            val overallBalanceAllAccounts = allAccountsList.sumOf { toPrimaryAmount(it.current_balance, it.currency, primaryCurrency) }
            val accountSummary = if (allAccountsList.isEmpty()) "No accounts logged yet."
            else allAccountsList.joinToString("\n") { acc ->
                val excludedTag = if (acc.exclude_from_all) " [EXCLUDED_FROM_NET_TOTAL]" else ""
                "- ${acc.name} (${acc.type}): ${acc.current_balance} ${acc.currency} (Provider: ${acc.provider ?: "N/A"})$excludedTag"
            }

            val topExpenseMerchants = scopedTxs.filter { it.amount < 0 }
                .groupBy { redactPromptPii(it.merchant.ifBlank { "Uncategorized/Other" }) }
                .mapValues { entry ->
                    entry.value.sumOf { tx ->
                        toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                }
                .entries.sortedByDescending { it.value }
                .take(40)
                .joinToString("\n") { "- ${it.key}: ${it.value} $primaryCurrency" }

            val topIncomeSources = scopedTxs.filter { it.amount > 0 }
                .groupBy { redactPromptPii(it.merchant.ifBlank { "General Income" }) }
                .mapValues { entry ->
                    entry.value.sumOf { tx ->
                        toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                }
                .entries.sortedByDescending { it.value }
                .take(25)
                .joinToString("\n") { "- ${it.key}: ${it.value} $primaryCurrency" }

            val dateFmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
            val maxSnapshotTxs = 150
            val shownSnapshotTxs = scopedTxs.take(maxSnapshotTxs)
            val txHeader = if (scopedTxs.size > maxSnapshotTxs) {
                "Showing newest $maxSnapshotTxs of ${scopedTxs.size} transactions ($timeframeLabel)"
            } else {
                "All ${scopedTxs.size} transactions ($timeframeLabel, newest first):"
            }
            val txSummary = if (shownSnapshotTxs.isEmpty()) "No transactions logged in this window."
            else shownSnapshotTxs.joinToString("\n") { tx ->
                val dateStr = dateFmt.format(java.util.Date(tx.timestamp))
                val acc = accountsMap[tx.account_id]
                val accountName = acc?.name ?: "Account"
                val cur = acc?.currency ?: primaryCurrency
                val typeLabel = if (tx.amount >= 0) "INCOME" else "EXPENSE"
                val exclTag = if (excludedAccountIds.contains(tx.account_id)) " [ExcludedAccount]" else ""
                "- $dateStr | $accountName$exclTag | $typeLabel | ${redactPromptPii(tx.merchant.ifBlank { "General Transaction" })}: ${tx.amount} $cur (${tx.source})"
            }

            val goalSummary = if (goals.isEmpty()) "No active goals set."
            else goals.joinToString("\n") { g ->
                val gTxs = goalTransactions.filter { it.goalId == g.id }
                val saved = gTxs.sumOf { it.amount }
                "- ${g.name}: Current $saved / Target ${g.targetAmount} $primaryCurrency (${gTxs.size} deposits)"
            }

            val loanSummary = if (loans.isEmpty()) "No active loans."
            else loans.joinToString("\n") { loan ->
                val pmts = loanPayments.filter { it.loanId == loan.id }
                val totalPaid = pmts.sumOf { it.amount }
                val remaining = maxOf(0.0, loan.amount - totalPaid)
                "- ${loan.type.name} with ${loan.contactName}: Principal ${loan.amount} $primaryCurrency | Paid: $totalPaid | Remaining: $remaining | Paid Off: ${loan.isPaidOff}" +
                    if (loan.note.isNotBlank()) " | Note: ${redactPromptPii(loan.note)}" else ""
            }

            val subscriptionSummary = if (subscriptions.isEmpty()) "None."
            else subscriptions.joinToString("\n") { sub ->
                "- ${sub.name}: ${sub.amount} ${sub.currency} (${sub.billingCycle}, Status: ${sub.status}, Total Paid: ${sub.totalSpent} ${sub.currency})"
            }

            val totalAssetCost = assets.sumOf {
                if (it.type == com.oryno.piggy_ledger.data.AssetType.CERTIFICATE) it.principalAmount else it.purchasePrice
            }
            val liveRatesLine = "Gold 24K: ${liveRates.gold24k} $ratesCurrency/g | Gold 21K: ${liveRates.gold21k} $ratesCurrency/g | Gold 18K: ${liveRates.gold18k} $ratesCurrency/g | Gold Overall Avg: ${(liveRates.gold24k + liveRates.gold21k + liveRates.gold18k) / 3.0} $ratesCurrency/g | Silver 999: ${liveRates.silver999} $ratesCurrency/g | Silver 925: ${liveRates.silver925} $ratesCurrency/g | Silver 900: ${liveRates.silver900} $ratesCurrency/g"
            val assetSummary = if (assets.isEmpty()) "None. ($liveRatesLine)"
            else assets.joinToString("\n") { asset ->
                val liveVal = portfolioValuation.assetValuations[asset.id] ?: 0.0
                val costVal = if (asset.type == com.oryno.piggy_ledger.data.AssetType.CERTIFICATE) asset.principalAmount else asset.purchasePrice
                val gain = liveVal - costVal
                val spec = if (asset.type == com.oryno.piggy_ledger.data.AssetType.CERTIFICATE) {
                    "Principal ${asset.principalAmount} $primaryCurrency @ ${asset.annualRate}% APY"
                } else {
                    "Weight ${asset.weightGrams}g (${asset.purity})"
                }
                "- ${asset.name} (${asset.type}): $spec | Cost: $costVal | Live Value: $liveVal $primaryCurrency | Return: ${if (gain >= 0) "+" else ""}$gain"
            } + "\nPortfolio Total Value: ${portfolioValuation.totalValue} $primaryCurrency | Total Cost: $totalAssetCost $primaryCurrency | Live Rates -> $liveRatesLine"

            val transferSummary = if (journalTransfers.isEmpty()) "None."
            else journalTransfers.take(30).joinToString("\n") { tr ->
                "- ${dateFmt.format(java.util.Date(tr.date))} | ${redactPromptPii(tr.description)}"
            }

            val streakInfo = if (context != null) {
                val current = com.oryno.piggy_ledger.data.StreakManager.getStreak(context)
                val longest = com.oryno.piggy_ledger.data.StreakManager.getLongestStreak(context)
                val hasActionToday = com.oryno.piggy_ledger.data.StreakManager.hasActionToday(context)
                "Active Streak: $current days (Longest: $longest days, Logged Today: $hasActionToday)"
            } else {
                "Streak status unavailable."
            }

            val pendingSummary = if (pending.isEmpty()) "None."
            else pending.take(30).joinToString("\n") { "- ${redactPromptPii(it.merchant)}: ${it.amount} (${it.sender})" }

            val scopedSliceSection = if (timeframe != null || focusKeyword != null) {
                val scopedOut = scopedTxs.filter { it.amount < 0 }.sumOf { tx ->
                    toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                }
                val scopedIn = scopedTxs.filter { it.amount > 0 }.sumOf { tx ->
                    toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                }
                val keywordPart = if (focusKeyword != null) {
                    val kwMatches = scopedTxs.filter {
                        it.merchant.contains(focusKeyword, ignoreCase = true) ||
                            it.source.contains(focusKeyword, ignoreCase = true)
                    }
                    val kwTotal = kwMatches.sumOf { tx ->
                        toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                    "\nKeyword Filter \"$focusKeyword\": ${kwMatches.size} matches, total $kwTotal $primaryCurrency"
                } else ""
                "\n\nQUERY-SCOPED WINDOW (${timeframeLabel}):\nMatching Transactions: ${scopedTxs.size} | Expenses: $scopedOut $primaryCurrency | Income: $scopedIn $primaryCurrency$keywordPart"
            } else ""

            val fullSnapshot = """
            |USER FINANCIAL CONTEXT & COMPLETE LEDGER SNAPSHOT
            |
            |Primary Currency: $primaryCurrency
            |Total Historical Income (Included Accounts): $totalIncome $primaryCurrency
            |Total Historical Expenses (Included Accounts): $totalExpenses $primaryCurrency
            |Total Net Balance Across Included Accounts: $totalNetBalance $primaryCurrency
            |Overall Net Balance Across ALL Accounts: $overallBalanceAllAccounts $primaryCurrency
            |Total Transactions Recorded: ${allAccountTxs.size}$scopedSliceSection
            |
            |ACCOUNTS SUMMARY (${allAccountsList.size} accounts):
            |$accountSummary
            |
            |SAVINGS GOALS (${goals.size}):
            |$goalSummary
            |
            |LOANS & DEBTS (${loans.size}):
            |$loanSummary
            |
            |SUBSCRIPTIONS (${subscriptions.size}):
            |$subscriptionSummary
            |
            |WEALTH ASSETS (${assets.size}):
            |$assetSummary
            |
            |ACCOUNT TRANSFERS (${journalTransfers.size}):
            |$transferSummary
            |
            |ALL EXPENSE MERCHANTS / CATEGORIES:
            |${topExpenseMerchants.ifBlank { "None." }}
            |
            |ALL INCOME SOURCES:
            |${topIncomeSources.ifBlank { "None." }}
            |
            |TRANSACTIONS ($txHeader):
            |$txSummary
            |
            |PENDING SMS TRANSACTIONS (${pending.size}):
            |$pendingSummary
            |
            |USER STREAK STATUS:
            |$streakInfo
            """.trimMargin()

            fullSnapshot
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Knowledge Hub unavailable."
        }
    }

    suspend fun getAiResponse(messages: List<ChatMessageRequest>): Result<SovereignAiResponse> {
        return streamAiResponse(
            messages = messages,
            onThinkingStarted = {},
            onStreamTextUpdated = {}
        )
    }

    suspend fun streamAiResponse(
        messages: List<ChatMessageRequest>,
        onThinkingStarted: suspend () -> Unit,
        onStreamTextUpdated: suspend (String) -> Unit
    ): Result<SovereignAiResponse> = withContext(Dispatchers.IO) {
        val sanitizedMessages = messages.filter { it.content.isNotBlank() }
        if (sanitizedMessages.isEmpty()) {
            return@withContext Result.failure(Exception("Please enter a question."))
        }

        val initialAuth = resolveClerkJwtDetailed(forceRefresh = false)
        var bearerJwt = when (initialAuth) {
            is ClerkJwtResolution.Token -> initialAuth.jwt
            else -> return@withContext Result.failure(toAuthFailureException(initialAuth))
        }

        var attemptedTokenRefresh = false
        var lastAuthError: String? = null
        var lastException: Exception? = null

        // Try streaming first, then gracefully fall back to non-streamed if gateway/stream fails cleanly
        for (useStreaming in listOf(true, false)) {
            while (true) {
                try {
                    onThinkingStarted()

                    val requestBody = GroqRequest(
                        model = DEEPSEEK_CHAT_MODEL,
                        messages = sanitizedMessages,
                        temperature = 0.6,
                        maxTokens = 4096,
                        topP = 0.95,
                        stream = useStreaming
                    )
                    val requestStr = json.encodeToString(requestBody)

                    val request = Request.Builder()
                        .url(gatewayUrl)
                        .addHeader("Authorization", "Bearer $bearerJwt")
                        .addHeader("Content-Type", "application/json")
                        .addHeader("User-Agent", CLIENT_USER_AGENT)
                        .apply {
                            if (useStreaming) {
                                addHeader("Accept", "text/event-stream")
                            }
                        }
                        .post(requestStr.toRequestBody("application/json".toMediaType()))
                        .build()

                    var shouldRetryWithRefreshedToken = false
                    val outcome: Pair<Result<SovereignAiResponse>?, Exception?> = client.newCall(request).execute().use { response ->
                        val code = response.code
                        val isSuccessful = response.isSuccessful
                        val contentType = response.header("Content-Type").orEmpty()
                        val body = response.body

                        if (code == 401) {
                            val errBody = body?.string().orEmpty()
                            val (_, embeddedError) = extractAssistantContent(errBody)
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w("AiChat", "DeepSeek stream=$useStreaming HTTP 401 (refreshed=$attemptedTokenRefresh): $errBody")
                            } else {
                                android.util.Log.w("AiChat", "DeepSeek stream=$useStreaming HTTP 401 (refreshed=$attemptedTokenRefresh)")
                            }
                            lastAuthError = embeddedError
                            if (!attemptedTokenRefresh) {
                                shouldRetryWithRefreshedToken = true
                                return@use null to null
                            }
                            val detail = embeddedError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            return@use Result.failure<SovereignAiResponse>(
                                Exception("Couldn't verify your session with Piggy AI$detail. Please tap Retry, or sign out and back in if it continues.")
                            ) to null
                        }

                        if (code == 403) {
                            val errBody = body?.string().orEmpty()
                            val (_, embeddedError) = extractAssistantContent(errBody)
                            val detail = embeddedError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            return@use Result.failure<SovereignAiResponse>(
                                Exception("Piggy AI couldn't authorize this request$detail. Please tap Retry in a moment.")
                            ) to null
                        }

                        if (!isSuccessful || body == null) {
                            val errBody = body?.string().orEmpty()
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w("AiChat", "DeepSeek stream=$useStreaming HTTP $code: $errBody")
                            } else {
                                android.util.Log.w("AiChat", "DeepSeek stream=$useStreaming HTTP $code")
                            }
                            val (_, embeddedError) = extractAssistantContent(errBody)
                            val message = when (code) {
                                429 -> "Piggy is receiving high demand right now. Please try again shortly."
                                in 500..599 -> "Server error (HTTP $code). The AI service is temporarily unavailable."
                                else -> embeddedError ?: "Service is temporarily unavailable. Please try again."
                            }
                            return@use null to Exception(message)
                        }

                        val source = body.source()
                        val looksLikeSseHeader = contentType.contains("text/event-stream", ignoreCase = true)

                        if (useStreaming) {
                            // Peek first non-blank line to handle gateways returning JSON despite stream=true
                            val rawStreamed = StringBuilder()
                            var isSseDetected = looksLikeSseHeader
                            val nonSseAccumulated = StringBuilder()
                            var firstLineChecked = false
                            var lastEmittedClean = ""

                            while (!source.exhausted()) {
                                coroutineContext.ensureActive()
                                val line = source.readUtf8Line() ?: break
                                val trimmed = line.trim()
                                if (trimmed.isEmpty()) continue

                                if (!firstLineChecked) {
                                    firstLineChecked = true
                                    if (trimmed.startsWith("data:") || trimmed.startsWith("event:") || trimmed.startsWith(":")) {
                                        isSseDetected = true
                                    }
                                }

                                if (isSseDetected) {
                                    if (trimmed.startsWith(":")) continue
                                    if (!trimmed.startsWith("data:")) continue
                                    val dataPayload = trimmed.removePrefix("data:").trim()
                                    if (dataPayload == "[DONE]") break

                                    val delta = extractSseDelta(dataPayload)
                                    if (!delta.isNullOrEmpty()) {
                                        rawStreamed.append(delta)
                                        val cleanSoFar = AiSanitizer.sanitizeThinking(rawStreamed.toString())
                                        // Only emit progressive text when not looking like raw SovereignAiResponse JSON envelope
                                        if (cleanSoFar.isNotBlank() &&
                                            cleanSoFar != lastEmittedClean &&
                                            !cleanSoFar.trimStart().startsWith("{")
                                        ) {
                                            lastEmittedClean = cleanSoFar
                                            onStreamTextUpdated(cleanSoFar)
                                        }
                                    }
                                } else {
                                    nonSseAccumulated.append(line).append('\n')
                                }
                            }

                            val finalRaw = if (isSseDetected) {
                                rawStreamed.toString()
                            } else {
                                val bodyText = nonSseAccumulated.toString().trim()
                                val (rawContent, embeddedError) = extractAssistantContent(bodyText)
                                if (rawContent == null) {
                                    return@use null to Exception(embeddedError ?: "AI did not produce text content. Please try again.")
                                }
                                rawContent
                            }

                            if (finalRaw.isBlank()) {
                                return@use null to Exception("AI did not produce text content. Please try again.")
                            }

                            val parsed = parseFinalAiResponse(finalRaw)
                            if (parsed.archetypeRationale.isNotBlank() && parsed.archetypeRationale != lastEmittedClean) {
                                onStreamTextUpdated(parsed.archetypeRationale)
                            }
                            return@use Result.success(parsed) to null
                        } else {
                            val responseBody = body.string()
                            if (responseBody.isBlank()) {
                                return@use null to Exception("AI did not produce text content. Please try again.")
                            }
                            val (rawContent, embeddedError) = extractAssistantContent(responseBody)
                            if (rawContent != null) {
                                val parsed = parseFinalAiResponse(rawContent)
                                if (parsed.archetypeRationale.isNotBlank()) {
                                    onStreamTextUpdated(parsed.archetypeRationale)
                                }
                                return@use Result.success(parsed) to null
                            } else {
                                if (BuildConfig.DEBUG) {
                                    android.util.Log.w("AiChat", "DeepSeek non-stream returned empty/error body: $responseBody")
                                }
                                return@use null to Exception(embeddedError ?: "AI did not produce text content. Please try again.")
                            }
                        }
                    }

                    if (shouldRetryWithRefreshedToken) {
                        attemptedTokenRefresh = true
                        val refreshed = resolveClerkJwtDetailed(forceRefresh = true)
                        if (refreshed is ClerkJwtResolution.Token) {
                            bearerJwt = refreshed.jwt
                            continue
                        }
                        val refreshMessage = when (refreshed) {
                            is ClerkJwtResolution.FetchFailed -> if (refreshed.isNetworkError) {
                                "Internet connection appears to be offline while refreshing your session."
                            } else {
                                "Couldn't refresh your session (${refreshed.message}). Please tap Retry."
                            }
                            is ClerkJwtResolution.SessionHydratingTimeout ->
                                "Session is still syncing with our servers. Please wait a moment and tap Retry."
                            else -> {
                                val detail = lastAuthError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                                "Couldn't verify your session with Piggy AI$detail. Please tap Retry, or sign out and back in if it continues."
                            }
                        }
                        return@withContext Result.failure(Exception(refreshMessage))
                    }

                    val result = outcome.first
                    if (result != null) {
                        return@withContext result
                    }
                    lastException = outcome.second
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: java.net.UnknownHostException) {
                    android.util.Log.e("AiChat", "DNS/Network issue: ${e.message}")
                    lastException = Exception("Internet connection appears to be offline.")
                    return@withContext Result.failure(lastException)
                } catch (e: java.net.SocketTimeoutException) {
                    android.util.Log.w("AiChat", "Timeout on DeepSeek gateway: ${e.message}")
                    lastException = Exception("Connection timed out. Please check your network and retry.")
                    break
                } catch (e: Exception) {
                    android.util.Log.e("AiChat", "Exception stream=$useStreaming: ${e.message}", e)
                    lastException = Exception("Service encountered a brief hiccup. Please try again.")
                    break
                }
            }
        }

        Result.failure(lastException ?: Exception("Service is temporarily busy. Please try again."))
    }

    private fun parseFinalAiResponse(rawContent: String): SovereignAiResponse {
        val cleanedContent = AiSanitizer.sanitizeThinking(rawContent).ifBlank {
            "I've analyzed your financial ledger. How can I assist you with your finances today?"
        }

        val jsonStr = extractJson(cleanedContent)
        return if (jsonStr.isNotBlank() && jsonStr.contains("archetype_rationale")) {
            try {
                val decoded = json.decodeFromString<SovereignAiResponse>(jsonStr)
                val cleanRationale = AiSanitizer.sanitizeThinking(decoded.archetypeRationale).ifBlank {
                    "I've analyzed your financial ledger. How can I assist you with your finances today?"
                }
                decoded.copy(
                    archetypeRationale = cleanRationale,
                    thinkingProcess = null
                )
            } catch (e: Exception) {
                SovereignAiResponse(
                    archetypeRationale = cleanedContent,
                    currentArchetype = "",
                    uiBlocks = emptyList(),
                    thinkingProcess = null
                )
            }
        } else {
            SovereignAiResponse(
                archetypeRationale = cleanedContent,
                currentArchetype = "",
                uiBlocks = emptyList(),
                thinkingProcess = null
            )
        }
    }

    private fun extractSseDelta(payload: String): String? {
        return try {
            val obj = json.parseToJsonElement(payload) as? kotlinx.serialization.json.JsonObject ?: return null
            val choices = obj["choices"] as? kotlinx.serialization.json.JsonArray
            val firstChoice = choices?.firstOrNull() as? kotlinx.serialization.json.JsonObject
            val deltaObj = firstChoice?.get("delta") as? kotlinx.serialization.json.JsonObject
            val deltaContent = (deltaObj?.get("content") as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (deltaContent != null) return deltaContent

            val choiceText = (firstChoice?.get("text") as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (choiceText != null) return choiceText

            (obj["response"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                ?: (obj["delta"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                ?: (obj["text"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        } catch (_: Exception) {
            null
        }
    }

    private fun extractAssistantContent(responseBody: String): Pair<String?, String?> {
        if (responseBody.isBlank()) return null to null
        return try {
            val element = json.parseToJsonElement(responseBody)
            val obj = element as? kotlinx.serialization.json.JsonObject
                ?: return null to null

            // Check explicit error fields first
            val errorObj = obj["error"] as? kotlinx.serialization.json.JsonObject
            val errorMsg = (errorObj?.get("message") as? kotlinx.serialization.json.JsonPrimitive)?.content
                ?: (obj["error"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (!errorMsg.isNullOrBlank()) {
                return null to errorMsg
            }

            val errorsArr = obj["errors"] as? kotlinx.serialization.json.JsonArray
            val cfErrorMsg = (errorsArr?.firstOrNull() as? kotlinx.serialization.json.JsonObject)
                ?.let { (it["message"] as? kotlinx.serialization.json.JsonPrimitive)?.content }
            if (!cfErrorMsg.isNullOrBlank()) {
                return null to cfErrorMsg
            }

            // 1. Standard OpenAI / Groq format: choices[0].message.content or choices[0].text
            val choices = obj["choices"] as? kotlinx.serialization.json.JsonArray
            val firstChoice = choices?.firstOrNull() as? kotlinx.serialization.json.JsonObject
            if (firstChoice != null) {
                val messageObj = firstChoice["message"] as? kotlinx.serialization.json.JsonObject
                val messageContent = (messageObj?.get("content") as? kotlinx.serialization.json.JsonPrimitive)?.content
                    ?: (firstChoice["text"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                if (!messageContent.isNullOrBlank()) {
                    return messageContent to null
                }
            }

            // 2. Cloudflare Workers AI envelope: { "result": { "response": "..." } }
            val resultObj = obj["result"] as? kotlinx.serialization.json.JsonObject
            val resultResponse = (resultObj?.get("response") as? kotlinx.serialization.json.JsonPrimitive)?.content
                ?: (resultObj?.get("text") as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (!resultResponse.isNullOrBlank()) {
                return resultResponse to null
            }

            // 3. Direct flat worker response: { "response": "..." } or { "content": "..." }
            val directContent = (obj["response"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                ?: (obj["content"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                ?: (obj["text"] as? kotlinx.serialization.json.JsonPrimitive)?.content
            if (!directContent.isNullOrBlank()) {
                return directContent to null
            }

            null to null
        } catch (_: Exception) {
            // If worker returned plain text instead of JSON envelope
            val trimmed = responseBody.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("<")) {
                trimmed to null
            } else {
                null to null
            }
        }
    }

    fun getAllAccounts(): kotlinx.coroutines.flow.Flow<List<com.oryno.piggy_ledger.data.Account>> {
        return dao.getAllAccounts()
    }

    suspend fun processSmsTransaction(accountId: String, amount: Double, merchant: String, applyFee: Boolean, isIncome: Boolean) {
        dao.processSmsTransaction(
            accountId = accountId,
            amount = amount,
            merchant = merchant,
            applyInstaPayFee = applyFee,
            isIncome = isIncome,
            userId = resolveActiveUserId()
        )
        triggerSync()
    }

    private fun extractJson(content: String): String {
        val startIndex = content.indexOf("{")
        val endIndex = content.lastIndexOf("}")
        if (startIndex != -1 && endIndex != -1 && endIndex >= startIndex) {
            return content.substring(startIndex, endIndex + 1)
        }
        return content
    }

    private fun normalizeToolName(rawName: String): String {
        return when (rawName.trim().lowercase()) {
            "get_accounts_summary", "get_accounts", "accounts", "accounts_summary", "check_accounts" -> "get_accounts_summary"
            "search_transactions", "get_transactions", "transactions", "search_ledger", "list_transactions", "check_expenses" -> "search_transactions"
            "get_spending_by_category", "get_categories", "spending_breakdown", "top_categories", "category_spending" -> "get_spending_by_category"
            "get_goals_status", "get_goals", "savings_goals", "goals" -> "get_goals_status"
            "get_loans_status", "get_loans", "loans", "debts" -> "get_loans_status"
            "get_streak_status", "get_streak", "streak" -> "get_streak_status"
            "get_pending_sms", "pending_sms", "sms_alerts" -> "get_pending_sms"
            "calculate_spending_pace", "spending_pace", "daily_pace" -> "calculate_spending_pace"
            "get_subscriptions_status", "get_subscriptions", "subscriptions", "recurring" -> "get_subscriptions_status"
            "get_investments_and_rates", "get_investments", "investments", "get_assets", "assets", "get_market_rates", "gold_price", "silver_price" -> "get_investments_and_rates"
            "get_full_ledger", "full_ledger", "get_all_data", "get_everything", "full_snapshot" -> "get_full_ledger"
            else -> rawName.trim().lowercase()
        }
    }

    private fun resolveTimeframeLabel(context: android.content.Context?, days: Int?): String {
        if (days == null || days <= 0) {
            return formatString(context, R.string.ai_timeframe_all_recent, "recent history")
        }
        return when (days) {
            1 -> formatString(context, R.string.ai_timeframe_today, "today")
            2 -> formatString(context, R.string.ai_timeframe_yesterday, "last 2 days")
            7 -> formatString(context, R.string.ai_timeframe_this_week, "this week")
            30 -> formatString(context, R.string.ai_timeframe_this_month, "this month")
            365 -> formatString(context, R.string.ai_timeframe_this_year, "this year")
            else -> if (days % 7 == 0 && days <= 56) {
                val w = days / 7
                formatString(context, R.string.ai_timeframe_n_weeks, "last $w weeks", w)
            } else {
                formatString(context, R.string.ai_timeframe_n_days, "last $days days", days)
            }
        }
    }

    fun getToolDisplayMeta(
        context: android.content.Context?,
        call: ParsedToolCall
    ): Pair<String, String> {
        val norm = normalizeToolName(call.name)
        val query = call.arguments["query"]?.trim().orEmpty().takeIf { it.isNotBlank() }
        val days = call.arguments["days"]?.toIntOrNull()?.takeIf { it > 0 }
        val txType = call.arguments["tx_type"]?.trim()?.lowercase().orEmpty()
        val tfLabel = resolveTimeframeLabel(context, days)

        val title = when (norm) {
            "search_transactions" -> when {
                query != null -> formatString(
                    context, R.string.ai_step_keyword_search,
                    "Searching ledger for \"$query\"", query
                )
                days != null -> formatString(
                    context, R.string.ai_step_tx_timeframe,
                    "Scanning transactions ($tfLabel)", tfLabel
                )
                txType == "income" -> formatString(
                    context, R.string.ai_step_tx_income,
                    "Reviewing income & inflow records"
                )
                else -> formatString(
                    context, R.string.ai_step_tx_audit,
                    "Auditing cash flow ledger"
                )
            }
            "get_accounts_summary" -> formatString(
                context, R.string.ai_step_acc_balances,
                "Inspecting active account balances"
            )
            "get_spending_by_category" -> formatString(
                context, R.string.ai_step_category_group,
                "Grouping spending categories ($tfLabel)", tfLabel
            )
            "get_goals_status" -> formatString(
                context, R.string.ai_step_goals_pacing,
                "Evaluating savings goal pacing"
            )
            "get_loans_status" -> formatString(
                context, R.string.ai_step_loans_check,
                "Checking loan & repayment balances"
            )
            "get_streak_status" -> formatString(
                context, R.string.ai_step_streak_search,
                "Searching logging streak activity"
            )
            "get_pending_sms" -> formatString(
                context, R.string.ai_step_sms_scan,
                "Scanning pending SMS alerts"
            )
            "calculate_spending_pace" -> formatString(
                context, R.string.ai_step_pace_calc,
                "Calculating daily spending pace ($tfLabel)", tfLabel
            )
            "get_subscriptions_status" -> formatString(
                context, R.string.ai_step_subs_check,
                "Reviewing recurring subscriptions"
            )
            "get_investments_and_rates" -> formatString(
                context, R.string.ai_step_invest_check,
                "Checking investments & live market rates"
            )
            "get_full_ledger" -> formatString(
                context, R.string.ai_step_tx_audit,
                "Auditing complete financial ledger"
            )
            else -> formatString(
                context, R.string.ai_step_tx_general,
                "Scanning recent account activity"
            )
        }

        val argParts = buildList {
            if (query != null) add("\"$query\"")
            if (days != null) add(tfLabel)
            if (txType.isNotBlank() && txType != "all") add(txType)
        }
        return title to argParts.joinToString(" • ")
    }

    suspend fun executeOnDemandTool(
        context: android.content.Context?,
        call: ParsedToolCall
    ): ToolExecutionResult = withContext(Dispatchers.IO) {
        val (title, argsSummary) = getToolDisplayMeta(context, call)
        val norm = normalizeToolName(call.name)

        return@withContext try {
            val allAccountsList = dao.getAllAccountsSync().filter { !it.is_deleted && !it.isSystemAccount }
            val accountsMap = allAccountsList.associateBy { it.id }
            val activeAccounts = allAccountsList.filter { !it.exclude_from_all }
            val excludedIds = allAccountsList.filter { it.exclude_from_all }.map { it.id }.toSet()
            val primaryCurrency = activeAccounts.firstOrNull()?.currency ?: allAccountsList.firstOrNull()?.currency ?: "EGP"

            when (norm) {
                "get_full_ledger" -> {
                    val fullData = fetchContextDataWithSteps(
                        context = context,
                        userText = call.arguments["query"].orEmpty(),
                        onToolStepUpdated = {}
                    )
                    val totalTxCount = dao.getAllAccountTransactionsSync().count { !it.is_deleted }
                    val netIncluded = activeAccounts.sumOf { toPrimaryAmount(it.current_balance, it.currency, primaryCurrency) }
                    ToolExecutionResult(
                        title = title,
                        detailSummary = formatString(
                            context, R.string.ai_step_acc_result,
                            "Loaded ${allAccountsList.size} accounts & $totalTxCount transactions",
                            allAccountsList.size,
                            formatCompactAmount(netIncluded, primaryCurrency)
                        ),
                        argumentsSummary = argsSummary,
                        llmPayload = fullData
                    )
                }

                "get_accounts_summary" -> {
                    // Always expose ALL user accounts so AI never misses excluded wallets/accounts; clearly distinguish included vs excluded totals
                    val targetAccounts = allAccountsList
                    if (targetAccounts.isEmpty()) {
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(context, R.string.ai_step_acc_empty, "No active accounts added yet"),
                            argumentsSummary = argsSummary,
                            llmPayload = "ACCOUNTS: 0 active accounts found."
                        )
                    } else {
                        val netIncluded = activeAccounts.sumOf { toPrimaryAmount(it.current_balance, it.currency, primaryCurrency) }
                        val overallAll = targetAccounts.sumOf { toPrimaryAmount(it.current_balance, it.currency, primaryCurrency) }
                        val lines = targetAccounts.joinToString("\n") { acc ->
                            val excl = if (acc.exclude_from_all) " [EXCLUDED_FROM_NET_TOTAL]" else ""
                            "- ${acc.name} (${acc.type}): ${acc.current_balance} ${acc.currency} (Provider: ${acc.provider ?: "N/A"})$excl"
                        }
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(
                                context, R.string.ai_step_acc_result,
                                "Verified ${targetAccounts.size} accounts • Net ${formatCompactAmount(netIncluded, primaryCurrency)}",
                                targetAccounts.size,
                                formatCompactAmount(netIncluded, primaryCurrency)
                            ),
                            argumentsSummary = argsSummary,
                            llmPayload = "ACCOUNTS & CURRENT BUDGET SUMMARY (${targetAccounts.size} total accounts, Net Included Balance: $netIncluded $primaryCurrency, Overall Balance Including Excluded Accounts: $overallAll $primaryCurrency):\n$lines"
                        )
                    }
                }

                "get_spending_by_category" -> {
                    val days = call.arguments["days"]?.toIntOrNull()?.takeIf { it > 0 }
                    val cutoff = if (days != null) System.currentTimeMillis() - days * 86_400_000L else 0L
                    val txs = dao.getAllAccountTransactionsSync()
                        .filter { !it.is_deleted && it.amount < 0 && it.timestamp >= cutoff }
                    val includedTxs = txs.filter { !excludedIds.contains(it.account_id) }
                    val groupedByCategory = txs.groupBy { tx ->
                        if (tx.merchant.contains("|")) tx.merchant.split("|", limit = 2)[0].ifBlank { "Other" } else "General"
                    }.mapValues { e ->
                        e.value.sumOf { tx ->
                            toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                        }
                    }.entries.sortedByDescending { it.value }
                    val groupedByMerchant = txs.groupBy { redactPromptPii(it.merchant.ifBlank { "Other" }) }
                        .mapValues { e ->
                            e.value.sumOf { tx ->
                                toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                            }
                        }
                        .entries.sortedByDescending { it.value }
                    if (groupedByMerchant.isEmpty()) {
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(context, R.string.ai_step_tx_empty, "No expenses found in this period"),
                            argumentsSummary = argsSummary,
                            llmPayload = "CATEGORIES: No expense transactions found in requested timeframe."
                        )
                    } else {
                        val top = groupedByMerchant.first()
                        val includedSpend = includedTxs.sumOf { tx ->
                            toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                        }
                        val totalAllSpend = groupedByMerchant.sumOf { it.value }
                        val catLines = groupedByCategory.joinToString("\n") { "- Category ${it.key}: ${it.value} $primaryCurrency" }
                        val merchantLines = groupedByMerchant.take(50).joinToString("\n") { "- ${it.key}: ${it.value} $primaryCurrency" }
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(
                                context, R.string.ai_step_category_result,
                                "Top: ${top.key} (${formatCompactAmount(top.value, primaryCurrency)} across ${groupedByMerchant.size} groups)",
                                top.key,
                                formatCompactAmount(top.value, primaryCurrency),
                                groupedByMerchant.size
                            ),
                            argumentsSummary = argsSummary,
                            llmPayload = "SPENDING BY CATEGORY & MERCHANT (Included Accounts Total: $includedSpend $primaryCurrency, All Accounts Total: $totalAllSpend $primaryCurrency, ${groupedByMerchant.size} groups):\nBY CATEGORY:\n$catLines\n\nBY MERCHANT/ITEM:\n$merchantLines"
                        )
                    }
                }

                "get_goals_status" -> {
                    val goals = dao.getActiveGoalsSync()
                    val goalTxs = dao.getActiveTransactionsSync()
                    if (goals.isEmpty()) {
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(context, R.string.ai_step_goals_empty, "No active savings goals set"),
                            argumentsSummary = argsSummary,
                            llmPayload = "SAVINGS GOALS: No active goals configured."
                        )
                    } else {
                        val totalSaved = goals.sumOf { g -> goalTxs.filter { it.goalId == g.id }.sumOf { it.amount } }
                        val lines = goals.joinToString("\n") { g ->
                            val txsForGoal = goalTxs.filter { it.goalId == g.id }
                            val saved = txsForGoal.sumOf { it.amount }
                            if (g.targetAmount > 0.0) {
                                val rem = maxOf(0.0, g.targetAmount - saved)
                                val pct = ((saved / g.targetAmount) * 100).toInt()
                                "- ${g.name}: Saved $saved / Target ${g.targetAmount} $primaryCurrency ($pct%, Remaining: $rem, ${txsForGoal.size} deposits)"
                            } else {
                                "- ${g.name}: Saved $saved $primaryCurrency (Open Savings / No Target Cap, ${txsForGoal.size} deposits)"
                            }
                        }
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(
                                context, R.string.ai_step_goals_result,
                                "Tracked ${goals.size} goals • ${formatCompactAmount(totalSaved, primaryCurrency)} saved overall",
                                goals.size,
                                formatCompactAmount(totalSaved, primaryCurrency)
                            ),
                            argumentsSummary = argsSummary,
                            llmPayload = "SAVINGS GOALS (${goals.size}, Total Saved: $totalSaved $primaryCurrency):\n$lines"
                        )
                    }
                }

                "get_loans_status" -> {
                    val loans = dao.getAllLoansSync().filter { !it.is_deleted }
                    val payments = dao.getAllLoanPaymentsSync().filter { !it.is_deleted }
                    if (loans.isEmpty()) {
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(context, R.string.ai_step_loans_empty, "No active loans or debts on record"),
                            argumentsSummary = argsSummary,
                            llmPayload = "LOANS & DEBTS: No active loans recorded."
                        )
                    } else {
                        val remTotal = loans.filter { !it.isPaidOff }.sumOf { loan ->
                            val paid = payments.filter { it.loanId == loan.id }.sumOf { it.amount }
                            maxOf(0.0, loan.amount - paid)
                        }
                        val lines = loans.joinToString("\n") { loan ->
                            val paid = payments.filter { it.loanId == loan.id }.sumOf { it.amount }
                            val rem = maxOf(0.0, loan.amount - paid)
                            val dueStr = loan.deadline?.let { " | Due: ${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(it))}" } ?: ""
                            "- ${loan.type.name} with ${loan.contactName}: Principal ${loan.amount} $primaryCurrency | Paid: $paid | Remaining: $rem | Paid Off: ${loan.isPaidOff}$dueStr" +
                                if (loan.note.isNotBlank()) " | Note: ${redactPromptPii(loan.note)}" else ""
                        }
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(
                                context, R.string.ai_step_loans_result,
                                "Reviewed ${loans.size} loans • ${formatCompactAmount(remTotal, primaryCurrency)} remaining",
                                loans.size,
                                formatCompactAmount(remTotal, primaryCurrency)
                            ),
                            argumentsSummary = argsSummary,
                            llmPayload = "LOANS & DEBTS (${loans.size}, Active Remaining Total: $remTotal $primaryCurrency):\n$lines"
                        )
                    }
                }

                "get_subscriptions_status" -> {
                    val subs = dao.getAllSubscriptionsSync().filter { !it.is_deleted }
                    if (subs.isEmpty()) {
                        ToolExecutionResult(
                            title = title,
                            detailSummary = "0 subscriptions tracked",
                            argumentsSummary = argsSummary,
                            llmPayload = "SUBSCRIPTIONS: 0 recurring subscriptions recorded."
                        )
                    } else {
                        val activeMonthlyTotal = subs.filter { it.isActive && it.status.equals("ACTIVE", ignoreCase = true) }.sumOf { s ->
                            toPrimaryAmount(monthlyEquivalent(s.amount, s.billingCycle), s.currency, primaryCurrency)
                        }
                        val lines = subs.joinToString("\n") { s ->
                            val nextDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(s.nextRenewalDate))
                            val accName = accountsMap[s.accountId]?.name ?: "Unlinked"
                            "- ${s.name}: ${s.amount} ${s.currency} / ${s.billingCycle} | Status: ${s.status} | Next Renewal: $nextDate | Account: $accName | Total Paid: ${s.totalSpent} ${s.currency} (${s.totalPaidCount}x)"
                        }
                        ToolExecutionResult(
                            title = title,
                            detailSummary = "Found ${subs.size} subscriptions",
                            argumentsSummary = argsSummary,
                            llmPayload = "SUBSCRIPTIONS (${subs.size}, Active Monthly Equiv Total: $activeMonthlyTotal $primaryCurrency):\n$lines"
                        )
                    }
                }

                "get_investments_and_rates" -> {
                    val assets = dao.getAllAssetsSync().filter { !it.is_deleted }
                    val countryCode = if (context != null) {
                        UserPreferences(context).marketCountryCode.firstOrNull()?.takeIf { it.isNotBlank() } ?: "EG"
                    } else {
                        "EG"
                    }
                    val rates = kotlinx.coroutines.withTimeoutOrNull(3000L) {
                        com.oryno.piggy_ledger.data.repository.MarketRatesRepository(dao)
                            .getOrFetchMarketRates(countryCode = countryCode, forceRefresh = false)
                    } ?: dao.getLiveMarketRatesSync() ?: com.oryno.piggy_ledger.data.LiveMarketRatesEntity()
                    val ratesCurrency = rates.currency.takeIf { it.isNotBlank() && it != "???" }
                        ?: MarketCountries.findByCode(countryCode).currency
                    val valuation = com.oryno.piggy_ledger.domain.usecase.CalculatePortfolioValueUseCase()(assets, rates)
                    val totalCost = assets.sumOf {
                        if (it.type == com.oryno.piggy_ledger.data.AssetType.CERTIFICATE) it.principalAmount else it.purchasePrice
                    }
                    val assetLines = if (assets.isEmpty()) "None." else assets.joinToString("\n") { asset ->
                        val liveVal = valuation.assetValuations[asset.id] ?: 0.0
                        val costVal = if (asset.type == com.oryno.piggy_ledger.data.AssetType.CERTIFICATE) asset.principalAmount else asset.purchasePrice
                        val gain = liveVal - costVal
                        "- ${asset.name} (${asset.type}): Weight ${asset.weightGrams}g (${asset.purity}) | Principal/Cost: $costVal | Live Value: $liveVal $primaryCurrency | Net Return: ${if (gain >= 0) "+" else ""}$gain"
                    }
                    ToolExecutionResult(
                        title = title,
                        detailSummary = "Live Gold 21K ${formatCompactAmount(rates.gold21k, ratesCurrency)}/g • ${assets.size} assets",
                        argumentsSummary = argsSummary,
                        llmPayload = "LIVE MARKET RATES (${countryCode.uppercase()}): Gold 24K=${rates.gold24k}, Gold 21K=${rates.gold21k}, Gold 18K=${rates.gold18k}, Silver 999=${rates.silver999}, Silver 925=${rates.silver925}, Silver 900=${rates.silver900} $ratesCurrency/g.\nPORTFOLIO SUMMARY: Total Live Value=${valuation.totalValue} $primaryCurrency | Cost Basis=$totalCost $primaryCurrency | Gold=${valuation.goldValue} | Silver=${valuation.silverValue} | Certificates=${valuation.certificateValue}\nHOLDINGS:\n$assetLines"
                    )
                }

                "get_streak_status" -> {
                    val current = if (context != null) com.oryno.piggy_ledger.data.StreakManager.getStreak(context) else 0
                    val best = if (context != null) com.oryno.piggy_ledger.data.StreakManager.getLongestStreak(context) else 0
                    val today = if (context != null) com.oryno.piggy_ledger.data.StreakManager.hasActionToday(context) else false
                    ToolExecutionResult(
                        title = title,
                        detailSummary = formatString(
                            context, R.string.ai_step_streak_result,
                            "Current streak: $current days (Best: $best days)",
                            current,
                            best
                        ),
                        argumentsSummary = argsSummary,
                        llmPayload = "STREAK STATUS: Current $current days | Longest $best days | Logged Today: $today"
                    )
                }

                "get_pending_sms" -> {
                    val pending = dao.getAllPendingTransactionsSync().filter { !it.is_deleted }
                    if (pending.isEmpty()) {
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(context, R.string.ai_step_sms_clear, "Inbox clear • 0 pending items"),
                            argumentsSummary = argsSummary,
                            llmPayload = "PENDING SMS ALERTS: 0 unreviewed items."
                        )
                    } else {
                        val dateFmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                        val lines = pending.joinToString("\n") {
                            "- ${dateFmt.format(java.util.Date(it.timestamp))} | ${it.merchant}: ${it.amount} $primaryCurrency (${it.sender})"
                        }
                        ToolExecutionResult(
                            title = title,
                            detailSummary = formatString(
                                context, R.string.ai_step_sms_result,
                                "Found ${pending.size} pending SMS items",
                                pending.size
                            ),
                            argumentsSummary = argsSummary,
                            llmPayload = "PENDING SMS ALERTS (${pending.size} items):\n$lines"
                        )
                    }
                }

                "calculate_spending_pace" -> {
                    val requestedDays = call.arguments["days"]?.toIntOrNull()?.takeIf { it > 0 }
                    val allTxs = dao.getAllAccountTransactionsSync().filter { !it.is_deleted }
                    val txs = if (requestedDays != null) {
                        val cutoff = System.currentTimeMillis() - requestedDays * 86_400_000L
                        allTxs.filter { it.timestamp >= cutoff }
                    } else {
                        allTxs
                    }
                    val actualDays = requestedDays ?: run {
                        val minTs = txs.minOfOrNull { it.timestamp } ?: System.currentTimeMillis()
                        (((System.currentTimeMillis() - minTs) / 86_400_000L).toInt() + 1).coerceAtLeast(1)
                    }
                    val includedTxs = txs.filter { !excludedIds.contains(it.account_id) }
                    val outSum = includedTxs.filter { it.amount < 0 }.sumOf { tx ->
                        toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                    val inSum = includedTxs.filter { it.amount > 0 }.sumOf { tx ->
                        toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                    val avgDaily = outSum / actualDays.toDouble()
                    val netFlow = inSum - outSum
                    val sign = if (netFlow >= 0) "+" else "-"
                    val spanLabel = if (requestedDays != null) "Last $requestedDays days" else "All-time ($actualDays days)"
                    ToolExecutionResult(
                        title = title,
                        detailSummary = formatString(
                            context, R.string.ai_step_pace_result,
                            "Avg spend: ${formatCompactAmount(avgDaily, primaryCurrency)}/day • Net flow $sign${formatCompactAmount(netFlow, primaryCurrency)}",
                            formatCompactAmount(avgDaily, primaryCurrency),
                            "$sign${formatCompactAmount(netFlow, primaryCurrency)}"
                        ),
                        argumentsSummary = argsSummary,
                        llmPayload = "SPENDING PACE ($spanLabel): Matching Tx: ${includedTxs.size} (All accounts: ${txs.size}) | Total Out: $outSum $primaryCurrency | Total In: $inSum $primaryCurrency | Avg Daily Spend: $avgDaily $primaryCurrency/day | Net Flow: $netFlow $primaryCurrency"
                    )
                }

                else -> {
                    // search_transactions (with bounded prompt output and exact rollups)
                    val query = call.arguments["query"]?.trim().orEmpty().takeIf { it.isNotBlank() }
                    val days = call.arguments["days"]?.toIntOrNull()?.takeIf { it > 0 }
                    val txType = call.arguments["tx_type"]?.trim()?.lowercase().orEmpty()
                    val explicitLimit = call.arguments["limit"]?.toIntOrNull()?.takeIf { it > 0 }
                    val cutoff = if (days != null) System.currentTimeMillis() - days * 86_400_000L else 0L

                    val matched = dao.getAllAccountTransactionsSync()
                        .asSequence()
                        .filter { !it.is_deleted && it.timestamp >= cutoff }
                        .filter { tx ->
                            when (txType) {
                                "expense", "out", "spending" -> tx.amount < 0
                                "income", "in", "salary" -> tx.amount > 0
                                else -> true
                            }
                        }
                        .filter { tx ->
                            query == null ||
                                tx.merchant.contains(query, ignoreCase = true) ||
                                tx.source.contains(query, ignoreCase = true) ||
                                (accountsMap[tx.account_id]?.name?.contains(query, ignoreCase = true) == true) ||
                                (accountsMap[tx.account_id]?.provider?.contains(query, ignoreCase = true) == true)
                        }
                        .sortedByDescending { it.timestamp }
                        .toList()

                    val includedMatched = matched.filter { !excludedIds.contains(it.account_id) }
                    val outTotal = includedMatched.filter { it.amount < 0 }.sumOf { tx ->
                        toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                    val inTotal = includedMatched.filter { it.amount > 0 }.sumOf { tx ->
                        toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                    val allAccountsOut = matched.filter { it.amount < 0 }.sumOf { tx ->
                        toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                    val allAccountsIn = matched.filter { it.amount > 0 }.sumOf { tx ->
                        toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                    }
                    val detail = when {
                        query != null && matched.isNotEmpty() -> formatString(
                            context, R.string.ai_step_keyword_result,
                            "Matched ${matched.size} entries totaling ${formatCompactAmount(allAccountsOut + allAccountsIn, primaryCurrency)}",
                            matched.size,
                            formatCompactAmount(allAccountsOut + allAccountsIn, primaryCurrency)
                        )
                        query != null && matched.isEmpty() -> formatString(
                            context, R.string.ai_step_keyword_none,
                            "0 direct matches for \"$query\"; scanned full ledger",
                            query
                        )
                        matched.isEmpty() -> formatString(
                            context, R.string.ai_step_tx_empty,
                            "No transactions recorded in this window"
                        )
                        else -> formatString(
                            context, R.string.ai_step_tx_result,
                            "Found ${matched.size} entries • Out: ${formatCompactAmount(outTotal, primaryCurrency)} • In: ${formatCompactAmount(inTotal, primaryCurrency)}",
                            matched.size,
                            formatCompactAmount(outTotal, primaryCurrency),
                            formatCompactAmount(inTotal, primaryCurrency)
                        )
                    }

                    val shown = matched.take(explicitLimit ?: 150)
                    val dateFmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                    val monthFmt = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
                    val monthlyRollup = matched.groupBy { monthFmt.format(java.util.Date(it.timestamp)) }
                        .entries.sortedByDescending { it.key }
                        .joinToString("\n") { (ym, list) ->
                            val mOut = list.filter { it.amount < 0 }.sumOf { tx ->
                                toPrimaryAmount(kotlin.math.abs(tx.amount), accountsMap[tx.account_id]?.currency, primaryCurrency)
                            }
                            val mIn = list.filter { it.amount > 0 }.sumOf { tx ->
                                toPrimaryAmount(tx.amount, accountsMap[tx.account_id]?.currency, primaryCurrency)
                            }
                            "- $ym (${list.size} tx): Out $mOut $primaryCurrency | In $mIn $primaryCurrency"
                        }
                    val txLines = if (shown.isEmpty()) "None." else shown.joinToString("\n") { tx ->
                        val dateStr = dateFmt.format(java.util.Date(tx.timestamp))
                        val acc = accountsMap[tx.account_id]
                        val accName = acc?.name ?: "Account"
                        val cur = acc?.currency ?: primaryCurrency
                        val exclTag = if (excludedIds.contains(tx.account_id)) " [ExcludedAccount]" else ""
                        val kind = if (tx.amount >= 0) "INCOME" else "EXPENSE"
                        "- $dateStr | $accName$exclTag | $kind | ${redactPromptPii(tx.merchant.ifBlank { "General Transaction" })}: ${tx.amount} $cur (${tx.source})"
                    }

                    ToolExecutionResult(
                        title = title,
                        detailSummary = detail,
                        argumentsSummary = argsSummary,
                        llmPayload = "TRANSACTIONS RESULT (Matched: ${matched.size}, Included Accounts Out: $outTotal $primaryCurrency, Included Accounts In: $inTotal $primaryCurrency, All Accounts Out: $allAccountsOut $primaryCurrency, All Accounts In: $allAccountsIn $primaryCurrency, Showing ${shown.size}):\nMONTHLY TOTALS:\n${monthlyRollup.ifBlank { "None." }}\n\nTRANSACTIONS:\n$txLines"
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ToolExecutionResult(
                title = title,
                detailSummary = "Unable to inspect records right now",
                argumentsSummary = argsSummary,
                llmPayload = "TOOL ERROR: Failed to read local database."
            )
        }
    }

    private fun maskLiveToolTags(rawText: String): String {
        val withoutThink = AiSanitizer.sanitizeThinking(rawText)
        val openIdx = withoutThink.indexOf("<tool_call", ignoreCase = true)
        var visible = if (openIdx >= 0) {
            withoutThink.substring(0, openIdx)
        } else {
            withoutThink
        }
        // Prevent partial tag prefix flicker such as "<", "<t", "<to", "<too", "<tool_call"
        val lastLt = visible.lastIndexOf('<')
        if (lastLt >= 0 && lastLt >= visible.length - 12) {
            val tail = visible.substring(lastLt).lowercase()
            if ("<tool_call>".startsWith(tail) || "<think>".startsWith(tail)) {
                visible = visible.substring(0, lastLt)
            }
        }
        return visible.trimEnd()
    }

    private fun parseToolCallsFromContent(rawContent: String): Pair<String, List<ParsedToolCall>> {
        val cleaned = AiSanitizer.sanitizeThinking(rawContent)
        val regex = Regex("""(?is)<tool_call>\s*([\s\S]*?)\s*(?:</tool_call>|$)""")
        val matches = regex.findAll(cleaned).toList()
        if (matches.isEmpty()) {
            return cleaned.trim() to emptyList()
        }

        val spokenBefore = cleaned.substring(0, matches.first().range.first).trim()
        val parsedCalls = mutableListOf<ParsedToolCall>()

        matches.forEachIndexed { idx, match ->
            var inner = match.groupValues[1].trim()
            if (inner.startsWith("```")) {
                inner = inner.removePrefix("```json").removePrefix("```JSON").removePrefix("```")
                    .removeSuffix("```").trim()
            }
            val startBrace = inner.indexOf('{')
            val endBrace = inner.lastIndexOf('}')
            if (startBrace >= 0 && endBrace >= startBrace) {
                inner = inner.substring(startBrace, endBrace + 1)
            }
            try {
                val obj = json.parseToJsonElement(inner) as? kotlinx.serialization.json.JsonObject
                if (obj != null) {
                    val toolName = (obj["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        ?: (obj["tool"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                        ?: (obj["function"] as? kotlinx.serialization.json.JsonPrimitive)?.content
                    val argsEl = obj["arguments"] ?: obj["args"] ?: obj["parameters"] ?: obj["params"]
                    val argsObj = argsEl as? kotlinx.serialization.json.JsonObject
                    val argsMap = mutableMapOf<String, String>()
                    argsObj?.entries?.forEach { (k, v) ->
                        val prim = v as? kotlinx.serialization.json.JsonPrimitive
                        if (prim != null) {
                            argsMap[k] = prim.content
                        }
                    }
                    if (!toolName.isNullOrBlank()) {
                        parsedCalls.add(
                            ParsedToolCall(
                                id = "tc_${System.currentTimeMillis()}_$idx",
                                name = toolName,
                                arguments = argsMap
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Ignore unparseable partial block
            }
        }

        return spokenBefore to parsedCalls
    }

    private fun extractNativeToolCalls(responseBody: String): List<ParsedToolCall> {
        return try {
            val obj = json.parseToJsonElement(responseBody) as? kotlinx.serialization.json.JsonObject ?: return emptyList()
            val choices = obj["choices"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
            val firstChoice = choices.firstOrNull() as? kotlinx.serialization.json.JsonObject ?: return emptyList()
            val messageObj = firstChoice["message"] as? kotlinx.serialization.json.JsonObject ?: return emptyList()
            val toolCallsArr = messageObj["tool_calls"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
            parseToolCallJsonArray(toolCallsArr)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseToolCallJsonArray(arr: kotlinx.serialization.json.JsonArray): List<ParsedToolCall> {
        val result = mutableListOf<ParsedToolCall>()
        arr.forEachIndexed { idx, el ->
            val tcObj = el as? kotlinx.serialization.json.JsonObject ?: return@forEachIndexed
            val id = (tcObj["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "native_tc_$idx"
            val fnObj = tcObj["function"] as? kotlinx.serialization.json.JsonObject ?: tcObj
            val name = (fnObj["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@forEachIndexed
            val argsRaw = fnObj["arguments"]
            val argsMap = mutableMapOf<String, String>()
            val argsObj = when (argsRaw) {
                is kotlinx.serialization.json.JsonObject -> argsRaw
                is kotlinx.serialization.json.JsonPrimitive -> try {
                    json.parseToJsonElement(argsRaw.content) as? kotlinx.serialization.json.JsonObject
                } catch (_: Exception) { null }
                else -> null
            }
            argsObj?.entries?.forEach { (k, v) ->
                (v as? kotlinx.serialization.json.JsonPrimitive)?.content?.let { argsMap[k] = it }
            }
            result.add(ParsedToolCall(id = id, name = name, arguments = argsMap))
        }
        return result
    }

    suspend fun streamAgentRound(
        messages: List<ChatMessageRequest>,
        onThinkingStarted: suspend () -> Unit,
        onSpokenTextUpdated: suspend (String) -> Unit
    ): Result<AgentRoundResult> = withContext(Dispatchers.IO) {
        val sanitizedMessages = messages.filter { it.content.isNotBlank() }
        if (sanitizedMessages.isEmpty()) {
            return@withContext Result.failure(Exception("Please enter a question."))
        }

        val initialAuth = resolveClerkJwtDetailed(forceRefresh = false)
        var bearerJwt = when (initialAuth) {
            is ClerkJwtResolution.Token -> initialAuth.jwt
            else -> return@withContext Result.failure(toAuthFailureException(initialAuth))
        }

        var attemptedTokenRefresh = false
        var lastAuthError: String? = null
        var lastException: Exception? = null

        for (useStreaming in listOf(true, false)) {
            while (true) {
                try {
                    onThinkingStarted()

                    val requestBody = GroqRequest(
                        model = DEEPSEEK_CHAT_MODEL,
                        messages = sanitizedMessages,
                        temperature = 0.55,
                        maxTokens = 4096,
                        topP = 0.95,
                        stream = useStreaming
                    )
                    val requestStr = json.encodeToString(requestBody)

                    val request = Request.Builder()
                        .url(gatewayUrl)
                        .addHeader("Authorization", "Bearer $bearerJwt")
                        .addHeader("Content-Type", "application/json")
                        .addHeader("User-Agent", CLIENT_USER_AGENT)
                        .apply {
                            if (useStreaming) addHeader("Accept", "text/event-stream")
                        }
                        .post(requestStr.toRequestBody("application/json".toMediaType()))
                        .build()

                    var shouldRetryWithRefreshedToken = false
                    val outcome: Pair<Result<AgentRoundResult>?, Exception?> = client.newCall(request).execute().use { response ->
                        val code = response.code
                        val isSuccessful = response.isSuccessful
                        val contentType = response.header("Content-Type").orEmpty()
                        val body = response.body

                        if (code == 401) {
                            val errBody = body?.string().orEmpty()
                            val (_, embeddedError) = extractAssistantContent(errBody)
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w("AiChat", "DeepSeek agent stream=$useStreaming HTTP 401 (refreshed=$attemptedTokenRefresh): $errBody")
                            } else {
                                android.util.Log.w("AiChat", "DeepSeek agent stream=$useStreaming HTTP 401 (refreshed=$attemptedTokenRefresh)")
                            }
                            lastAuthError = embeddedError
                            if (!attemptedTokenRefresh) {
                                shouldRetryWithRefreshedToken = true
                                return@use null to null
                            }
                            val detail = embeddedError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            return@use Result.failure<AgentRoundResult>(
                                Exception("Couldn't verify your session with Piggy AI$detail. Please tap Retry, or sign out and back in if it continues.")
                            ) to null
                        }

                        if (code == 403) {
                            val errBody = body?.string().orEmpty()
                            val (_, embeddedError) = extractAssistantContent(errBody)
                            val detail = embeddedError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            return@use Result.failure<AgentRoundResult>(
                                Exception("Piggy AI couldn't authorize this request$detail. Please tap Retry in a moment.")
                            ) to null
                        }

                        if (!isSuccessful || body == null) {
                            val errBody = body?.string().orEmpty()
                            if (BuildConfig.DEBUG) {
                                android.util.Log.w("AiChat", "DeepSeek agent stream=$useStreaming HTTP $code: $errBody")
                            } else {
                                android.util.Log.w("AiChat", "DeepSeek agent stream=$useStreaming HTTP $code")
                            }
                            val (_, embeddedError) = extractAssistantContent(errBody)
                            val message = when (code) {
                                429 -> "Piggy is receiving high demand right now. Please try again shortly."
                                in 500..599 -> "Server error (HTTP $code). The AI service is temporarily unavailable."
                                else -> embeddedError ?: "Service is temporarily unavailable. Please try again."
                            }
                            return@use null to Exception(message)
                        }

                        val source = body.source()
                        val looksLikeSseHeader = contentType.contains("text/event-stream", ignoreCase = true)

                        if (useStreaming) {
                            val rawStreamed = StringBuilder()
                            var isSseDetected = looksLikeSseHeader
                            val nonSseAccumulated = StringBuilder()
                            var firstLineChecked = false
                            var lastEmittedVisible = ""
                            var sawToolTag = false
                            val nativeDeltaIds = mutableMapOf<Int, String>()
                            val nativeDeltaNames = mutableMapOf<Int, StringBuilder>()
                            val nativeDeltaArgs = mutableMapOf<Int, StringBuilder>()

                            while (!source.exhausted()) {
                                coroutineContext.ensureActive()
                                val line = source.readUtf8Line() ?: break
                                val trimmed = line.trim()
                                if (trimmed.isEmpty()) continue

                                if (!firstLineChecked) {
                                    firstLineChecked = true
                                    if (trimmed.startsWith("data:") || trimmed.startsWith("event:") || trimmed.startsWith(":")) {
                                        isSseDetected = true
                                    }
                                }

                                if (isSseDetected) {
                                    if (trimmed.startsWith(":")) continue
                                    if (!trimmed.startsWith("data:")) continue
                                    val dataPayload = trimmed.removePrefix("data:").trim()
                                    if (dataPayload == "[DONE]") break

                                    // Inspect SSE JSON for both content delta and optional native OpenAI tool_calls deltas
                                    try {
                                        val obj = json.parseToJsonElement(dataPayload) as? kotlinx.serialization.json.JsonObject
                                        val choices = obj?.get("choices") as? kotlinx.serialization.json.JsonArray
                                        val firstChoice = choices?.firstOrNull() as? kotlinx.serialization.json.JsonObject
                                        val deltaObj = firstChoice?.get("delta") as? kotlinx.serialization.json.JsonObject
                                        val tcArray = deltaObj?.get("tool_calls") as? kotlinx.serialization.json.JsonArray
                                        tcArray?.forEach { tcEl ->
                                            val tc = tcEl as? kotlinx.serialization.json.JsonObject ?: return@forEach
                                            val tcIdx = (tc["index"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0
                                            (tc["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.let {
                                                nativeDeltaIds[tcIdx] = it
                                            }
                                            val fn = tc["function"] as? kotlinx.serialization.json.JsonObject
                                            (fn?.get("name") as? kotlinx.serialization.json.JsonPrimitive)?.content?.let {
                                                nativeDeltaNames.getOrPut(tcIdx) { StringBuilder() }.append(it)
                                            }
                                            (fn?.get("arguments") as? kotlinx.serialization.json.JsonPrimitive)?.content?.let {
                                                nativeDeltaArgs.getOrPut(tcIdx) { StringBuilder() }.append(it)
                                            }
                                        }
                                    } catch (_: Exception) {}

                                    val delta = extractSseDelta(dataPayload)
                                    if (!delta.isNullOrEmpty()) {
                                        rawStreamed.append(delta)
                                        val fullRawStr = rawStreamed.toString()
                                        if (fullRawStr.contains("<tool_call", ignoreCase = true)) {
                                            sawToolTag = true
                                        }
                                        if (!sawToolTag) {
                                            val visible = maskLiveToolTags(fullRawStr)
                                            if (visible.isNotBlank() &&
                                                visible != lastEmittedVisible &&
                                                !visible.trimStart().startsWith("{")
                                            ) {
                                                lastEmittedVisible = visible
                                                onSpokenTextUpdated(visible)
                                            }
                                        } else {
                                            // Ensure pre-tag portion is flushed cleanly once
                                            val visible = maskLiveToolTags(fullRawStr)
                                            if (visible.isNotBlank() && visible != lastEmittedVisible) {
                                                lastEmittedVisible = visible
                                                onSpokenTextUpdated(visible)
                                            }
                                        }
                                        if (fullRawStr.contains("</tool_call>", ignoreCase = true)) {
                                            // Stop reading stream early once a tool call closes cleanly so model doesn't ramble before receiving tool output
                                            break
                                        }
                                    }
                                } else {
                                    nonSseAccumulated.append(line).append('\n')
                                }
                            }

                            val nativeCalls = if (nativeDeltaNames.isNotEmpty()) {
                                nativeDeltaNames.keys.sorted().mapNotNull { tcIdx ->
                                    val name = nativeDeltaNames[tcIdx]?.toString()?.trim().orEmpty()
                                    if (name.isBlank()) null else {
                                        val argsMap = mutableMapOf<String, String>()
                                        val argsStr = nativeDeltaArgs[tcIdx]?.toString().orEmpty()
                                        try {
                                            val argsObj = json.parseToJsonElement(argsStr) as? kotlinx.serialization.json.JsonObject
                                            argsObj?.entries?.forEach { (k, v) ->
                                                (v as? kotlinx.serialization.json.JsonPrimitive)?.content?.let { argsMap[k] = it }
                                            }
                                        } catch (_: Exception) {}
                                        ParsedToolCall(
                                            id = nativeDeltaIds[tcIdx] ?: "native_tc_$tcIdx",
                                            name = name,
                                            arguments = argsMap
                                        )
                                    }
                                }
                            } else emptyList()

                            val finalRaw = if (isSseDetected) {
                                rawStreamed.toString()
                            } else {
                                val bodyText = nonSseAccumulated.toString().trim()
                                val bodyNativeCalls = extractNativeToolCalls(bodyText)
                                val (rawContent, embeddedError) = extractAssistantContent(bodyText)
                                if (rawContent == null && bodyNativeCalls.isEmpty()) {
                                    return@use null to Exception(embeddedError ?: "AI did not produce text content. Please try again.")
                                }
                                if (bodyNativeCalls.isNotEmpty()) {
                                    val spoken = rawContent.orEmpty().let { AiSanitizer.sanitizeThinking(it).trim() }
                                    if (spoken.isNotBlank()) onSpokenTextUpdated(spoken)
                                    return@use Result.success(
                                        AgentRoundResult(spokenText = spoken, toolCalls = bodyNativeCalls, rawAssistantMessage = rawContent.orEmpty())
                                    ) to null
                                }
                                rawContent.orEmpty()
                            }

                            if (finalRaw.isBlank() && nativeCalls.isEmpty()) {
                                return@use null to Exception("AI did not produce text content. Please try again.")
                            }

                            val (parsedSpoken, tagCalls) = parseToolCallsFromContent(finalRaw)
                            val allCalls = if (nativeCalls.isNotEmpty()) nativeCalls else tagCalls
                            val resolvedSpoken = if (parsedSpoken.trimStart().startsWith("{")) {
                                // Unwrap legacy SovereignAiResponse JSON if model happened to output it
                                val parsedLegacy = parseFinalAiResponse(parsedSpoken)
                                parsedLegacy.archetypeRationale
                            } else {
                                parsedSpoken
                            }
                            if (resolvedSpoken.isNotBlank() && resolvedSpoken != lastEmittedVisible) {
                                onSpokenTextUpdated(resolvedSpoken)
                            }
                            return@use Result.success(
                                AgentRoundResult(
                                    spokenText = resolvedSpoken,
                                    toolCalls = allCalls,
                                    rawAssistantMessage = finalRaw
                                )
                            ) to null
                        } else {
                            val responseBody = body.string()
                            if (responseBody.isBlank()) {
                                return@use null to Exception("AI did not produce text content. Please try again.")
                            }
                            val bodyNativeCalls = extractNativeToolCalls(responseBody)
                            val (rawContent, embeddedError) = extractAssistantContent(responseBody)
                            if (rawContent == null && bodyNativeCalls.isEmpty()) {
                                return@use null to Exception(embeddedError ?: "AI did not produce text content. Please try again.")
                            }
                            val (parsedSpoken, tagCalls) = parseToolCallsFromContent(rawContent.orEmpty())
                            val allCalls = if (bodyNativeCalls.isNotEmpty()) bodyNativeCalls else tagCalls
                            val resolvedSpoken = if (parsedSpoken.trimStart().startsWith("{")) {
                                parseFinalAiResponse(parsedSpoken).archetypeRationale
                            } else {
                                parsedSpoken
                            }
                            if (resolvedSpoken.isNotBlank()) {
                                onSpokenTextUpdated(resolvedSpoken)
                            }
                            return@use Result.success(
                                AgentRoundResult(
                                    spokenText = resolvedSpoken,
                                    toolCalls = allCalls,
                                    rawAssistantMessage = rawContent.orEmpty()
                                )
                            ) to null
                        }
                    }

                    if (shouldRetryWithRefreshedToken) {
                        attemptedTokenRefresh = true
                        val refreshed = resolveClerkJwtDetailed(forceRefresh = true)
                        if (refreshed is ClerkJwtResolution.Token) {
                            bearerJwt = refreshed.jwt
                            continue
                        }
                        val refreshMessage = when (refreshed) {
                            is ClerkJwtResolution.FetchFailed -> if (refreshed.isNetworkError) {
                                "Internet connection appears to be offline while refreshing your session."
                            } else {
                                "Couldn't refresh your session (${refreshed.message}). Please tap Retry."
                            }
                            is ClerkJwtResolution.SessionHydratingTimeout ->
                                "Session is still syncing with our servers. Please wait a moment and tap Retry."
                            else -> {
                                val detail = lastAuthError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                                "Couldn't verify your session with Piggy AI$detail. Please tap Retry, or sign out and back in if it continues."
                            }
                        }
                        return@withContext Result.failure(Exception(refreshMessage))
                    }

                    val result = outcome.first
                    if (result != null) return@withContext result
                    lastException = outcome.second
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: java.net.UnknownHostException) {
                    lastException = Exception("Internet connection appears to be offline.")
                    return@withContext Result.failure(lastException)
                } catch (e: java.net.SocketTimeoutException) {
                    lastException = Exception("Connection timed out. Please check your network and retry.")
                    break
                } catch (e: Exception) {
                    lastException = Exception("Service encountered a brief hiccup. Please try again.")
                    break
                }
            }
        }

        Result.failure(lastException ?: Exception("Service is temporarily busy. Please try again."))
    }

    internal fun markdownContainsPipeTable(markdown: String): Boolean {
        val lines = markdown.split("\n").map { it.trim() }
        var consecutivePipeLines = 0
        for (line in lines) {
            if (line.startsWith("|") && line.endsWith("|") && line.length >= 3) {
                consecutivePipeLines++
                if (consecutivePipeLines >= 2) return true
            } else {
                consecutivePipeLines = 0
            }
        }
        return false
    }

    internal fun isLoanBalanceQuery(userText: String): Boolean {
        val lower = userText.lowercase()
        val keywords = listOf(
            "owe", "owes", "owed", "loan", "loans", "debt", "debts",
            "borrow", "borrowed", "lent", "payoff", "payoffs", "repay",
            "مديون", "عليا", "عليّ", "ليا", "ليّ", "عنده", "عندهم",
            "سلف", "قرض", "قروض", "ديون", "مين له", "مين عليه", "لمين", "لمن", "أدين"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun detectInitialLoanFilter(userText: String): String {
        val lower = userText.lowercase()
        val asksIOwe = lower.contains("i owe") || lower.contains("do i owe") ||
            lower.contains("borrowed") || lower.contains("owe for") ||
            lower.contains("owe money") || lower.contains("مديون لمين") ||
            lower.contains("عليا") || lower.contains("عليّ") ||
            lower.contains("لمين") || lower.contains("لمن")
        val asksOwesMe = lower.contains("owes me") || lower.contains("owed to me") ||
            lower.contains("owed me") || lower.contains("lent") ||
            lower.contains("مديونلي") || lower.contains("ليا") || lower.contains("ليّ") ||
            lower.contains("مين عليه")
        return when {
            asksIOwe && asksOwesMe -> "ALL"
            asksIOwe -> "I_OWE"
            asksOwesMe -> "OWED_TO_ME"
            else -> "ALL"
        }
    }

    internal fun isSpendingForecastOrBreakdownQuery(userText: String): Boolean {
        val lower = userText.lowercase()
        val keywords = listOf(
            "forecast", "where did i spend", "where i spent", "how did i spend",
            "what did i spend", "spending breakdown", "expense breakdown",
            "all that i have done", "all i have done", "all i've done",
            "spending history", "transaction history", "all transactions",
            "where my money", "spent on", "expenses table", "spending table",
            "توقع", "توقعات", "صرفت", "دفعت", "المصاريف", "المعاملات",
            "راح فين", "تفاصيل المصروفات", "فين صرفت", "ازاي صرفت", "إزاي صرفت"
        )
        return keywords.any { lower.contains(it) }
    }

    private fun formatCleanCategoryLabel(rawMerchant: String, isIncome: Boolean, isArabic: Boolean): String {
        if (rawMerchant.isBlank()) {
            return if (isIncome) {
                if (isArabic) "دخل عام" else "Income"
            } else {
                if (isArabic) "مصروف عام" else "General"
            }
        }
        if (rawMerchant.contains("|")) {
            val parts = rawMerchant.split("|", limit = 2)
            val rawCat = com.oryno.piggy_ledger.ui.cleanCategoryKey(parts[0])
            val catTitle = rawCat.replace("_", " ")
                .split(" ")
                .filter { it.isNotBlank() }
                .joinToString(" ") { w ->
                    w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.US) else it.toString() }
                }
            val desc = parts.getOrNull(1)?.trim().orEmpty()
            return when {
                desc.isNotBlank() && catTitle.isNotBlank() && !desc.equals(catTitle, ignoreCase = true) -> "$catTitle · $desc"
                desc.isNotBlank() -> desc
                catTitle.isNotBlank() -> catTitle
                else -> rawMerchant
            }
        }
        return rawMerchant.trim()
    }

    suspend fun buildVisualUiBlocksForQuery(
        context: android.content.Context?,
        userText: String,
        isArabic: Boolean,
        generatedMarkdownText: String
    ): List<UiBlock> = withContext(Dispatchers.IO) {
        val blocks = mutableListOf<UiBlock>()
        try {
            val allAccountsList = dao.getAllAccountsSync().filter { !it.is_deleted && !it.isSystemAccount }
            val accountsMap = allAccountsList.associateBy { it.id }
            val primaryCurrency = allAccountsList.firstOrNull { !it.exclude_from_all }?.currency
                ?: allAccountsList.firstOrNull()?.currency ?: "EGP"

            // 1. Loan Contacts Card (with Silhouette SVG + person name heading)
            if (isLoanBalanceQuery(userText)) {
                val loans = dao.getAllLoansSync().filter { !it.is_deleted }
                val payments = dao.getAllLoanPaymentsSync().filter { !it.is_deleted }
                if (loans.isNotEmpty()) {
                    val paymentsByLoan = payments.groupBy { it.loanId }
                    val dateFmt = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
                    val grouped = linkedMapOf<String, MutableList<com.oryno.piggy_ledger.data.Loan>>()
                    loans.forEach { loan ->
                        val normKey = loan.contactName.trim().lowercase(java.util.Locale.getDefault())
                            .ifEmpty { "_blank_${loan.id}" }
                        grouped.getOrPut(normKey) { mutableListOf() }.add(loan)
                    }

                    val contactItems = grouped.entries.map { (_, contactLoans) ->
                        val displayName = contactLoans.firstOrNull { it.contactName.isNotBlank() }
                            ?.contactName?.trim()
                            ?: formatString(context, R.string.detail_label_person, "Person")

                        val activeLoans = contactLoans.filter { !it.isPaidOff }
                        val netBalance = if (activeLoans.isNotEmpty()) {
                            activeLoans.sumOf { loan ->
                                val paid = paymentsByLoan[loan.id]?.sumOf { it.amount } ?: 0.0
                                val rem = maxOf(0.0, loan.amount - paid)
                                if (loan.type == com.oryno.piggy_ledger.data.LoanType.LENT) rem else -rem
                            }
                        } else {
                            contactLoans.sumOf { loan ->
                                if (loan.type == com.oryno.piggy_ledger.data.LoanType.LENT) loan.amount else -loan.amount
                            }
                        }

                        val allPaid = contactLoans.all { loan ->
                            val paid = paymentsByLoan[loan.id]?.sumOf { it.amount } ?: 0.0
                            loan.isPaidOff || (loan.amount - paid) <= 0.001
                        }
                        val isOwedToMe = netBalance >= 0.0
                        val totalPrincipal = contactLoans.sumOf { it.amount }

                        val entries = contactLoans
                            .sortedByDescending { it.deadline ?: it.timestamp }
                            .map { loan ->
                                val paid = paymentsByLoan[loan.id]?.sumOf { it.amount } ?: 0.0
                                val rem = maxOf(0.0, loan.amount - paid)
                                val entryDate = loan.deadline ?: loan.timestamp
                                UiBlock.LoanContactsBlock.LoanEntryDetail(
                                    principal = formatCompactAmount(loan.amount, primaryCurrency),
                                    paid = formatCompactAmount(paid, primaryCurrency),
                                    remaining = formatCompactAmount(rem, primaryCurrency),
                                    dateLabel = dateFmt.format(java.util.Date(entryDate)),
                                    note = loan.note.trim(),
                                    isOwedToMe = loan.type == com.oryno.piggy_ledger.data.LoanType.LENT,
                                    isPaidOff = loan.isPaidOff || rem <= 0.001
                                )
                            }

                        UiBlock.LoanContactsBlock.LoanContactItem(
                            name = displayName,
                            direction = if (isOwedToMe) "OWED_TO_ME" else "I_OWE",
                            remainingAmount = formatCompactAmount(kotlin.math.abs(netBalance), primaryCurrency),
                            principalAmount = formatCompactAmount(totalPrincipal, primaryCurrency),
                            currency = primaryCurrency,
                            logsCount = contactLoans.size,
                            allPaid = allPaid,
                            entries = entries
                        )
                    }.sortedWith(
                        compareBy<UiBlock.LoanContactsBlock.LoanContactItem> { it.allPaid }
                            .thenByDescending { it.logsCount }
                            .thenBy { it.name.lowercase() }
                    )

                    val requestedFilter = detectInitialLoanFilter(userText)
                    val resolvedFilter = when (requestedFilter) {
                        "I_OWE" -> if (contactItems.any { it.direction == "I_OWE" }) "I_OWE" else "ALL"
                        "OWED_TO_ME" -> if (contactItems.any { it.direction == "OWED_TO_ME" }) "OWED_TO_ME" else "ALL"
                        else -> "ALL"
                    }

                    blocks.add(
                        UiBlock.LoanContactsBlock(
                            title = formatString(context, R.string.ai_loans_people_title, "Loans & Balances"),
                            initialFilter = resolvedFilter,
                            contacts = contactItems
                        )
                    )
                }
            }

            // 2. Swipeable Transactions Table fallback when user asks for forecast / spending breakdown and model omitted a Markdown table
            val isPureStreakPrompt = AiVisualBlockBuilder.isStreakQuery(userText) &&
                !userText.lowercase().contains("spend") &&
                !userText.lowercase().contains("transaction") &&
                !userText.lowercase().contains("مصاريف") &&
                !userText.lowercase().contains("معاملات")
            val isCommodityPrompt = AiVisualBlockBuilder.isMarketCommodityOnlyQuery(userText)
            if (!isPureStreakPrompt && !isCommodityPrompt && isSpendingForecastOrBreakdownQuery(userText) && !markdownContainsPipeTable(generatedMarkdownText)) {
                val allTxs = dao.getAllAccountTransactionsSync()
                    .filter { !it.is_deleted }
                    .sortedByDescending { it.timestamp }
                val timeframe = extractTimeframe(context, userText)
                val scoped = if (timeframe != null) {
                    allTxs.filter { it.timestamp >= timeframe.cutoffMillis }
                } else {
                    allTxs
                }
                val dateFmt = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
                val rows = scoped.map { tx ->
                    val acc = accountsMap[tx.account_id]
                    val accName = acc?.name ?: formatString(context, R.string.general_ledger, "Account")
                    val cur = acc?.currency ?: primaryCurrency
                    val isExp = tx.amount < 0
                    val sign = if (isExp) "-" else "+"
                    UiBlock.TransactionsTableBlock.TransactionRowItem(
                        amount = "$sign${formatCompactAmount(kotlin.math.abs(tx.amount), cur)}",
                        account = accName,
                        category = formatCleanCategoryLabel(tx.merchant, !isExp, isArabic),
                        date = dateFmt.format(java.util.Date(tx.timestamp)),
                        isExpense = isExp
                    )
                }
                if (rows.isNotEmpty()) {
                    blocks.add(
                        UiBlock.TransactionsTableBlock(
                            title = formatString(context, R.string.ai_table_ledger_title, "Transaction Breakdown"),
                            headers = listOf(
                                formatString(context, R.string.ai_table_col_amount, "Amount"),
                                formatString(context, R.string.ai_table_col_account, "Account"),
                                formatString(context, R.string.ai_table_col_category, "Category"),
                                formatString(context, R.string.ai_table_col_date, "Date")
                            ),
                            rows = rows
                        )
                    )
                }
            }

            // 3. Extended Visual Blocks (Goals Hives, Scenario Stress-Test, Insights Charts, Accounts Leaderboard, Streak Hero & Calendar)
            blocks.addAll(
                AiVisualBlockBuilder.buildExtendedVisualBlocks(
                    dao = dao,
                    context = context,
                    userText = userText,
                    isArabic = isArabic,
                    primaryCurrency = primaryCurrency,
                    formatCompact = ::formatCompactAmount
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keep message clean if block enrichment fails
        }
        blocks
    }
}
