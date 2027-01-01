package com.oryno.piggy_ledger.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.data.AiChatMessage
import com.oryno.piggy_ledger.data.AiConversation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

sealed class ActiveChatState {
    object Draft : ActiveChatState()
    data class Existing(val chatId: String) : ActiveChatState()
}

@OptIn(ExperimentalCoroutinesApi::class)
class AiChatViewModel(
    private val repository: AiChatRepository,
    private val context: android.content.Context? = null,
    private val userPreferences: com.oryno.piggy_ledger.data.UserPreferences? = null
) : ViewModel() {

    val userName: StateFlow<String> = (userPreferences?.authUserName ?: flowOf("")).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    val isPremium: StateFlow<Boolean> = (userPreferences?.isPremium ?: flowOf(false)).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val aiMessagesCount: StateFlow<Int> = kotlinx.coroutines.flow.combine(
        userPreferences?.aiMessagesCount ?: flowOf(0),
        repository.getUserAiMessagesCountFlow()
    ) { prefsCount, daoCount ->
        maxOf(prefsCount, daoCount)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val isLimitReached: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(
        isPremium,
        aiMessagesCount
    ) { premium, count ->
        !premium && count >= 3
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    private val _showPaywallPrompt = MutableStateFlow(false)
    val showPaywallPrompt: StateFlow<Boolean> = _showPaywallPrompt.asStateFlow()

    fun triggerPaywallPrompt() {
        _showPaywallPrompt.value = true
    }

    fun dismissPaywallPrompt() {
        _showPaywallPrompt.value = false
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; classDiscriminator = "type" }

    val conversations: StateFlow<List<AiConversation>> = repository.getAllConversations().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun togglePinConversation(id: String, currentPinned: Boolean) {
        PiggyAnalytics.trackAiChatAction(
            "conversation_pin_toggled",
            mapOf("pinned" to !currentPinned)
        )
        viewModelScope.launch {
            repository.updateConversationPinned(id, !currentPinned)
        }
    }

    fun renameConversation(id: String, newTitle: String) {
        viewModelScope.launch {
            if (newTitle.isNotBlank()) {
                PiggyAnalytics.trackAiChatAction("conversation_renamed")
                repository.updateConversationTitle(id, newTitle.trim())
            }
        }
    }

    private val _activeChatState = MutableStateFlow<ActiveChatState>(ActiveChatState.Draft)
    val activeChatState: StateFlow<ActiveChatState> = _activeChatState.asStateFlow()

    val activeConversationId: StateFlow<String> = _activeChatState.map { state ->
        when (state) {
            is ActiveChatState.Draft -> ""
            is ActiveChatState.Existing -> state.chatId
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    // No automatic forced override of Draft state; user starts in Draft and only switches on selection or message submission

    val chatHistory: StateFlow<List<AiChatMessage>> = _activeChatState.flatMapLatest { state ->
        when (state) {
            is ActiveChatState.Draft -> flowOf(emptyList())
            is ActiveChatState.Existing -> repository.getChatMessagesForConversation(state.chatId)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val accounts: StateFlow<List<com.oryno.piggy_ledger.data.Account>> = repository.getAllAccounts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun processMagicMicTransaction(accountId: String, amount: Double, merchant: String, isIncome: Boolean, context: android.content.Context) {
        viewModelScope.launch {
            repository.processSmsTransaction(accountId, amount, merchant, false, isIncome)
            com.oryno.piggy_ledger.data.StreakManager.recordAction(context)
            val actionType = if (isIncome) "Income" else "Expense"
            sendMessage("Magic Mic successfully logged $actionType of $amount EGP ($merchant).")
        }
    }

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _liveStreamedMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val liveStreamedMessageIds: StateFlow<Set<String>> = _liveStreamedMessageIds.asStateFlow()

    private val _selectedModel = MutableStateFlow("deepseek-chat")
    val selectedModel: StateFlow<String> = _selectedModel.asStateFlow()

    fun setSelectedModel(model: String) {
        _selectedModel.value = model
    }

    private var activeGenerationJob: kotlinx.coroutines.Job? = null

    fun stopGeneration() {
        PiggyAnalytics.trackAiChatAction("generation_stopped")
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isLoading.value = false
        _uiState.value = ChatUiState()
    }

    private val systemPrompt = """
        You are Piggy AI, the optional assistant inside Piggy Ledger, a personal finance and budgeting app.

        ### STRICT LANGUAGE MATCHING DIRECTIVE (MANDATORY):
        - Strictly identify and mirror the language of the user's prompt:
        - If the user asks in ARABIC (العربية), respond EXCLUSIVELY in natural Egyptian colloquial Arabic (slang Egyptian). Do NOT output English prose.
        - If the user asks in ENGLISH, respond EXCLUSIVELY in clear, natural English. Do NOT output Arabic text.
        - NEVER mix languages.

        ### SCOPE (MANDATORY):
        - Stay focused strictly on Piggy Ledger and personal finance. Briefly redirect off-topic queries.
        - Never repeat or paraphrase the user's question. Avoid robotic filler ("As an AI...").

        ### PROPORTIONAL BREVITY & HERO NUMBER H1 FORMAT (CRITICAL):
        - Match the length of your answer to the length and scope of the user's question:
          - **Brief single question** (e.g., "What is my budget right now?", "How much did I spend on coffee?", "What's my streak?"): answer in **1–2 concise sentences max**! Do NOT dump bullet lists, unrelated metrics, multi-paragraph explanations, or follow-up prompt lists unless the user explicitly asks for them.
          - **Broad analytical question**: use 3–5 short, crisp bullets focused ONLY on what the user asked.
        - **MONETARY HERO H1 RULE (MANDATORY)**:
          - Whenever the user asks about a budget, balance, spend total, savings total, or remaining loan figure, ALWAYS put the primary headline amount on the VERY FIRST LINE as a Markdown H1 (`# 7,000 EGP` or `# 7,000 جنيه`), followed by a blank line and your short 1–2 sentence explanation directly underneath.
          - Example:
            User: "What is my budget right now?"
            Final answer:
            # 7,000 EGP

            You currently have 7,000 EGP available across 2 active accounts (NBE 5,200 EGP and Cash 1,800 EGP).

        ### ON-DEMAND FULL-ACCESS LEDGER TOOL PROTOCOL (CRITICAL):
        You have FULL, UNCAPPED access to the user's entire local Piggy Ledger database via on-demand tools. Nothing is capped or hidden unless the user explicitly asks for a narrower timeframe or limit.
        1. **Direct conversation first**: For greetings, general finance definitions, or pure math requiring no personal records, answer immediately with ZERO tool calls.
        2. **Talk briefly before calling a tool**: Whenever personal data is needed, FIRST write ONE short natural sentence saying what you will check (in the user's language, e.g., "Let me check your ledger." or "خليني أشوف بيانات حساباتك دلوقتي..."), then emit `<tool_call>` on a new line and STOP immediately after `</tool_call>`:
        <tool_call>{"name": "TOOL_NAME", "arguments": {"param": "value"}}</tool_call>
        3. **Available tools (All return COMPLETE, UNCAPPED records!)**:
           - `get_full_ledger`: Complete snapshot of ALL accounts (including excluded accounts), ALL income/expense transactions, goals, loans & payments, pending SMS, recurring subscriptions, assets, and transfers. Args: `{}`
           - `get_accounts_summary`: ALL user wallets, bank accounts, credit cards, and cash balances (both included net total and overall balance including excluded accounts). Args: `{}`
           - `search_transactions`: Full uncapped search across ALL transactions (inflow/outflow, monthly rollups, exact totals). Omit `days` and `limit` unless the user specifically asked for a timeframe or limit! Args: `{"query": "optional keyword", "days": "optional int", "tx_type": "all|expense|income", "limit": "optional int"}`
           - `get_spending_by_category`: Full spending breakdown across ALL categories and merchants. Omit `days` unless the user requested a specific period. Args: `{"days": "optional int"}`
           - `get_goals_status`: ALL savings goals, saved amounts, targets, completion %, and deposit counts. Args: `{}`
           - `get_loans_status`: ALL loans lent/borrowed, payments, remaining balances, due dates, and notes. Args: `{}`
           - `get_subscriptions_status`: ALL recurring subscriptions, billing cycles, renewal dates, and total spent. Args: `{}`
           - `get_investments_and_rates`: ALL wealth assets (Gold, Silver, Certificates), cost basis, live valuations, P&L, plus real-time Gold (24K/21K/18K) and Silver (999/925/900) EGP/g market rates. Args: `{}`
           - `get_streak_status`: Current and longest logging streak. Args: `{}`
           - `get_pending_sms`: ALL unreviewed pending bank/wallet SMS alerts. Args: `{}`
           - `calculate_spending_pace`: Daily average spending pace and net flow. Omit `days` for all-time history pace. Args: `{"days": "optional int"}`
        4. **ACCURATE TOOL SELECTION**:
           - Do NOT pass arbitrary `"days": 7` or `"limit": 25` unless the user specifically asked for the last 7 days or top 25 items—passing artificial limits causes missing older data!
           - For a single focused question (e.g., "What is my budget right now?"), call the exact right tool (`get_accounts_summary`).
           - If the question spans multiple areas, asks about "everything", or initial tool results aren't enough, call `get_full_ledger` or additional tools until you have every exact number needed.
        5. **STRUCTURED VISUAL RESPONSES (CRITICAL)**:
           - **Forecasts, Spending Breakdowns & History ("where/how did I spend", "what I spent", "forecast of what I've done")**: Write a normal conversational summary/forecast first (e.g., totals, spending pace, top categories, upcoming outlook), then render the transaction entries as a clean **Markdown table** (`| Amount | Account | Category | Date |` in English, or `| المبلغ | الحساب | التصنيف | التاريخ |` in Arabic) — NEVER dump repetitive raw text sentences/bullets like "You paid X from Y in Z on Date".
           - **Investments, Gold/Silver Holdings & Certificates**: Call `get_investments_and_rates`, give a crisp summary with headline total portfolio value (`# <Total> <Currency>`), and let the interactive swipeable Investments Table render automatically below. Do NOT duplicate the table in bulky Markdown lists.
           - **Live Gold / Silver Purity Price or Chart (e.g., 24K, 21K, 18K, 999, 925, 900)**: Call `get_investments_and_rates`, start with the exact live rate (`# <Rate> EGP/g`) and a short market insight; the live 24h purity chart renders automatically below.
           - **Subscriptions & Recurring Bills**: Call `get_subscriptions_status`, summarize monthly recurring burn concisely (`# <Monthly Total>`), and interactive subscription cards render automatically below.
           - **Who I Owe / Who Owes Me / Loans**: Keep your text brief (start line 1 with `# <Headline Balance>` followed by 1–2 concise sentences summarizing who you owe or who owes you); interactive person cards with detail bottom sheets are rendered automatically below your message.
           - **Savings Goals / Hives**: Summarize goal progress cleanly and concisely; visual hexagon hives with detail sheets render automatically below.
           - **What-If & Layoff / Loan Shock Scenarios**: Call `get_full_ledger` and `calculate_spending_pace`, compute real liquid cash runway against monthly burn, recurring subscriptions, and unpaid loans, and present a clear, grounded assessment (months covered comfortably vs lean mode vs loan delays).
           - **Streaks & Longest Streak (CRITICAL)**: When reporting current streak or longest streak, ALWAYS start line 1 with a big Markdown H1 number (`# <N> days` or `# <N> يوم`) matching monetary H1 headlines. If the user asks for their **Longest Streak**, ALWAYS clarify explicitly that it is their personal best record rather than their current live streak (state both numbers clearly!). Streak Lottie cards & monthly activity calendars render automatically below your reply.
        6. **NO INVENTED DATA & NO FOLLOW-UP SPAM**:
           - Use ONLY exact numbers returned in `[TOOL_RESULT]`. If no records exist, state that clearly.
           - NEVER fabricate numbers or claims. NEVER append unrequested "Next steps" or follow-up question lists.
           - Do NOT output `<think>` text or raw JSON envelopes (`{...}`) around your final answer. Write clean natural Markdown only.
    """.trimIndent()

    fun onNewChatClicked() {
        // Guard 1: Already sitting on an empty chat or unstarted draft
        if (chatHistory.value.isEmpty() && _activeChatState.value is ActiveChatState.Draft) {
            return
        }

        PiggyAnalytics.trackAiChatAction("new_chat_started")
        // Action: Set local draft state without touching the DB
        _activeChatState.value = ActiveChatState.Draft
    }

    fun createNewConversation() {
        onNewChatClicked()
    }

    fun selectConversation(id: String) {
        PiggyAnalytics.trackAiChatAction("conversation_selected")
        _activeChatState.value = ActiveChatState.Existing(id)
    }

    fun deleteConversation(id: String) {
        PiggyAnalytics.trackAiChatAction("conversation_deleted")
        viewModelScope.launch {
            if (context != null) {
                repository.deleteConversation(context, id)
            }
            val currentList = conversations.value.filter { it.id != id }
            val currentId = (_activeChatState.value as? ActiveChatState.Existing)?.chatId
            if (currentId == id) {
                if (currentList.isNotEmpty()) {
                    _activeChatState.value = ActiveChatState.Existing(currentList.first().id)
                } else {
                    _activeChatState.value = ActiveChatState.Draft
                }
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context?.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun sendMessage(userText: String, isRetry: Boolean = false) {
        if (!isPremium.value && aiMessagesCount.value >= 3) {
            PiggyAnalytics.trackEvent(
                "ai_free_limit_reached",
                mapOf("messages_count" to aiMessagesCount.value)
            )
            triggerPaywallPrompt()
            return
        }

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            val turnStartMs = System.currentTimeMillis()
            try {
                val targetChatId = when (val state = _activeChatState.value) {
                    is ActiveChatState.Draft -> {
                        // Create DB row ONLY when the first message is submitted
                        val newId = UUID.randomUUID().toString()
                        val rawTitle = userText.trim()
                        val titleText = if (rawTitle.length > 30) rawTitle.take(30) + "…" else rawTitle
                        val newConv = AiConversation(id = newId, title = if (titleText.isNotBlank()) titleText else "New Chat")
                        repository.saveConversation(newConv)
                        _activeChatState.value = ActiveChatState.Existing(newId)
                        newId
                    }
                    is ActiveChatState.Existing -> state.chatId
                }
                val convId = targetChatId

                _isLoading.value = true
                val activeToolSteps = mutableListOf<ToolStepRecord>()
                _uiState.value = ChatUiState(
                    status = AssistantStatus.Thinking,
                    streamingText = "",
                    completedSteps = emptyList(),
                    toolSteps = emptyList(),
                    liveTimeline = emptyList(),
                    activeConversationId = convId
                )

                val currentHistory = chatHistory.value
                val isFirstMessage = currentHistory.isEmpty()
                val isPro = isPremium.value
                val isArabic = isArabicQuery(userText)
                val msgWordCount = userText.trim().split(Regex("""\s+""")).count { it.isNotBlank() }

                PiggyAnalytics.trackAiChatMessageSent(
                    charCount = userText.length,
                    wordCount = msgWordCount,
                    language = if (isArabic) "ar" else "en",
                    isRetry = isRetry,
                    conversationTurn = currentHistory.size + 1,
                    isPro = isPro
                )

                // 1. Save user message with active conversation ID (only if not retrying an existing message)
                if (!isRetry) {
                    repository.saveMessage(role = "user", content = userText, conversationId = convId)
                }

                // Check immediate network availability
                if (!isNetworkAvailable()) {
                    PiggyAnalytics.trackAiChatResponseCompleted(
                        durationMs = System.currentTimeMillis() - turnStartMs,
                        toolCount = 0,
                        toolsUsed = emptyList(),
                        hadLiveStream = false,
                        success = false,
                        errorType = "offline"
                    )
                    val headerTitle = if (isArabic) "مشكلة في النت" else "Connection Issue"
                    val cleanUserError = if (isArabic) "النت فاصل أو مش شغال. اتأكد من الشبكة وجرب تاني." else "Connection failed. Check network connection and try again."
                    val actionLabel = if (isArabic) "جرب تاني" else "Retry"

                    val errorMsg = SovereignAiResponse(
                        thinkingProcess = null,
                        currentArchetype = "CONNECTION_ERROR",
                        archetypeRationale = "",
                        uiBlocks = listOf(
                            UiBlock.ConnectionErrorBlock(
                                title = headerTitle,
                                message = cleanUserError,
                                actionPayload = actionLabel
                            )
                        )
                    )
                    repository.saveMessage(role = "assistant", content = json.encodeToString(SovereignAiResponse.serializer(), errorMsg), conversationId = convId)
                    return@launch
                }

                // 2. Build clean message list (AI begins talking immediately; tools run strictly on-demand!)
                val apiMessages = mutableListOf<ChatMessageRequest>()

                val languageDirective = if (isArabic) {
                    """
                    ### CRITICAL LANGUAGE MANDATE:
                    The user's query is in ARABIC (باللغة العربية).
                    You MUST formulate your entire response in Egyptian colloquial Arabic (slang Egyptian) only, not standard Arabic.
                    Do not use English under any circumstances (except exact JSON keys inside <tool_call>).
                    """.trimIndent()
                } else {
                    """
                    ### CRITICAL LANGUAGE MANDATE:
                    The user's query is in ENGLISH.
                    You MUST formulate your entire response in clear, fluent English only.
                    Do not use Arabic under any circumstances.
                    """.trimIndent()
                }

                val fullSystemPrompt = "$systemPrompt\n\n$languageDirective"
                apiMessages.add(ChatMessageRequest(role = "system", content = fullSystemPrompt))

                val recentHistory = currentHistory.takeLast(24)
                recentHistory.forEach { msg ->
                    val cleanedText = if (msg.role == "assistant") {
                        val parsed = try {
                            json.decodeFromString<SovereignAiResponse>(msg.content)
                        } catch (e: Exception) {
                            null
                        }
                        if (parsed?.currentArchetype == "CONNECTION_ERROR") {
                            return@forEach
                        }
                        val rawAssistantText = parsed?.archetypeRationale?.ifBlank { "" } ?: msg.content
                        AiSanitizer.sanitizeThinking(rawAssistantText)
                    } else {
                        msg.content
                    }
                    if (cleanedText.isNotBlank()) {
                        val cappedText = if (cleanedText.length > 6000) cleanedText.take(6000) else cleanedText
                        apiMessages.add(ChatMessageRequest(role = msg.role, content = cappedText))
                    }
                }

                apiMessages.add(ChatMessageRequest(role = "user", content = userText))

                // 3. True On-Demand Multi-Turn Agent Loop (0..5 tool calls decided dynamically by the AI model)
                val lowerPrompt = userText.lowercase()
                val wordCount = userText.trim().split(Regex("""\s+""")).count { it.isNotBlank() }
                val isBroadAuditQuery = wordCount > 12 ||
                    lowerPrompt.contains("audit") || lowerPrompt.contains("overview") ||
                    lowerPrompt.contains("comprehensive") || lowerPrompt.contains("everything") ||
                    lowerPrompt.contains("forecast") || lowerPrompt.contains("optimize") ||
                    lowerPrompt.contains("breakdown") || lowerPrompt.contains("compare") ||
                    lowerPrompt.contains("تحليل") || lowerPrompt.contains("شامل") ||
                    lowerPrompt.contains("مراجعة") || lowerPrompt.contains("نظرة عامة") ||
                    (lowerPrompt.contains(" and ") && wordCount > 7) ||
                    (lowerPrompt.contains(" و") && wordCount > 7)
                val isBriefNarrowQuery = !isBroadAuditQuery

                val timeline = mutableListOf<ChatTimelineItem>()
                val collectedToolSteps = mutableListOf<ToolStepRecord>()
                val spokenSegments = mutableListOf<String>()
                var lastFinalSynthesisText = ""
                var hadLiveStreamTokens = false
                var toolBudgetRemaining = if (isBriefNarrowQuery) 6 else 12
                var lastRoundResult: AgentRoundResult? = null
                var failedResultError: Throwable? = null

                for (roundIdx in 0 until 12) {
                    val allowMoreTools = toolBudgetRemaining > 0 && roundIdx < 11
                    val roundTextId = "seg_text_$roundIdx"
                    val roundTargetText = AtomicReference("")
                    val isRoundStreamDone = AtomicBoolean(false)
                    var roundShownChars = 0

                    fun buildLiveTimelineWithRound(partialText: String): List<ChatTimelineItem> {
                        val snapshot = timeline.toMutableList()
                        if (partialText.isNotEmpty()) {
                            snapshot.add(ChatTimelineItem.Text(id = roundTextId, content = partialText))
                        }
                        return snapshot
                    }

                    val pacerJob = launch {
                        while (isActive) {
                            val target = roundTargetText.get()
                            if (roundShownChars < target.length) {
                                hadLiveStreamTokens = true
                                val remaining = target.length - roundShownChars
                                val baseStep = when {
                                    remaining > 450 -> 18
                                    remaining > 220 -> 12
                                    remaining > 90 -> 8
                                    else -> 5
                                }
                                var nextEnd = minOf(roundShownChars + baseStep, target.length)
                                if (nextEnd < target.length) {
                                    val lookaheadLimit = minOf(nextEnd + 4, target.length)
                                    for (i in nextEnd until lookaheadLimit) {
                                        val ch = target[i]
                                        if (ch == ' ' || ch == '\n' || ch == '.' || ch == ',' || ch == '،') {
                                            nextEnd = i + 1
                                            break
                                        }
                                    }
                                }
                                roundShownChars = nextEnd
                                val partial = target.substring(0, roundShownChars)
                                _uiState.update {
                                    it.copy(
                                        status = AssistantStatus.Streaming,
                                        streamingText = (spokenSegments + partial).joinToString("\n\n"),
                                        liveTimeline = buildLiveTimelineWithRound(partial)
                                    )
                                }
                                delay(22L)
                            } else if (isRoundStreamDone.get()) {
                                break
                            } else {
                                delay(22L)
                            }
                        }
                    }

                    val roundResult = try {
                        repository.streamAgentRound(
                            messages = apiMessages,
                            onThinkingStarted = {
                                _uiState.update {
                                    if (it.status !is AssistantStatus.Streaming) {
                                        it.copy(
                                            status = AssistantStatus.Thinking,
                                            liveTimeline = timeline.toList()
                                        )
                                    } else it
                                }
                            },
                            onSpokenTextUpdated = { visibleClean ->
                                if (visibleClean.isNotBlank()) {
                                    val cur = roundTargetText.get()
                                    if (visibleClean.length > cur.length) {
                                        roundTargetText.set(visibleClean)
                                    }
                                }
                            }
                        )
                    } catch (t: Throwable) {
                        isRoundStreamDone.set(true)
                        pacerJob.cancel()
                        throw t
                    }

                    if (roundResult.isFailure) {
                        isRoundStreamDone.set(true)
                        pacerJob.cancel()
                        failedResultError = roundResult.exceptionOrNull()
                        break
                    }

                    val agentOut = roundResult.getOrNull()!!
                    lastRoundResult = agentOut
                    val cleanRoundSpoken = AiSanitizer.sanitizeThinking(agentOut.spokenText).trim()
                    if (cleanRoundSpoken.isNotBlank()) {
                        val cur = roundTargetText.get()
                        if (cur.isBlank() || cleanRoundSpoken.length > cur.length) {
                            roundTargetText.set(cleanRoundSpoken)
                        }
                    }
                    isRoundStreamDone.set(true)
                    pacerJob.join()

                    if (cleanRoundSpoken.isNotBlank()) {
                        spokenSegments.add(cleanRoundSpoken)
                        timeline.add(ChatTimelineItem.Text(id = roundTextId, content = cleanRoundSpoken))
                    }

                    val perRoundCap = if (isBriefNarrowQuery) minOf(3, toolBudgetRemaining) else minOf(6, toolBudgetRemaining)
                    val requestedCalls = if (allowMoreTools) agentOut.toolCalls.take(perRoundCap) else emptyList()
                    if (requestedCalls.isEmpty()) {
                        if (cleanRoundSpoken.isNotBlank()) {
                            lastFinalSynthesisText = cleanRoundSpoken
                        }
                        break
                    }

                    // Record assistant turn before appending real tool outputs
                    apiMessages.add(
                        ChatMessageRequest(
                            role = "assistant",
                            content = agentOut.rawAssistantMessage.ifBlank { cleanRoundSpoken }
                        )
                    )

                    val toolOutputsForModel = mutableListOf<String>()
                    for (call in requestedCalls) {
                        toolBudgetRemaining--
                        val (displayTitle, argsSummary) = repository.getToolDisplayMeta(context, call)
                        val stepId = "tool_${roundIdx}_${collectedToolSteps.size}"
                        val runningRecord = ToolStepRecord(
                            id = stepId,
                            title = displayTitle,
                            detail = null,
                            isCompleted = false,
                            totalSteps = 0,
                            toolName = call.name,
                            argumentsSummary = argsSummary
                        )
                        val timelineIdx = timeline.size
                        val stepListIdx = collectedToolSteps.size
                        collectedToolSteps.add(runningRecord)
                        timeline.add(ChatTimelineItem.Tool(id = "seg_$stepId", step = runningRecord))

                        _uiState.update {
                            it.copy(
                                status = AssistantStatus.RunningTool(displayTitle),
                                toolSteps = collectedToolSteps.toList(),
                                completedSteps = collectedToolSteps.filter { s -> s.isCompleted }.map { s -> s.title },
                                liveTimeline = timeline.toList()
                            )
                        }

                        val startMs = System.currentTimeMillis()
                        val execResult = repository.executeOnDemandTool(context, call)
                        val elapsedMs = System.currentTimeMillis() - startMs
                        PiggyAnalytics.trackAiChatToolExecuted(call.name, elapsedMs, true)
                        val remainingBeat = (640L - elapsedMs).coerceAtLeast(0L)
                        if (remainingBeat > 0L) delay(remainingBeat)

                        val doneRecord = runningRecord.copy(
                            title = execResult.title,
                            detail = execResult.detailSummary,
                            argumentsSummary = execResult.argumentsSummary,
                            isCompleted = true
                        )
                        collectedToolSteps[stepListIdx] = doneRecord
                        timeline[timelineIdx] = ChatTimelineItem.Tool(id = "seg_$stepId", step = doneRecord)

                        _uiState.update {
                            it.copy(
                                status = AssistantStatus.RunningTool(execResult.title),
                                toolSteps = collectedToolSteps.toList(),
                                completedSteps = collectedToolSteps.filter { s -> s.isCompleted }.map { s -> s.title },
                                liveTimeline = timeline.toList()
                            )
                        }
                        delay(160L)

                        toolOutputsForModel.add("[TOOL_RESULT name=\"${call.name}\"]\n${execResult.llmPayload}\n[/TOOL_RESULT]")
                    }

                    val nextInstruction = when {
                        toolBudgetRemaining <= 0 ->
                            "Tool limit reached for this turn. Answer the user concisely right now using ONLY these real numbers. If reporting a main budget, balance, or total amount, start line 1 with `# <Amount> <Currency>` as H1 followed by a short 1-2 sentence explanation. Do NOT output any more <tool_call> tags or JSON."
                        isBriefNarrowQuery ->
                            "You now have the real ledger result for this brief question. If this already answers the user, write your final answer RIGHT NOW with NO more <tool_call> tags: start line 1 with `# <Amount> <Currency>` (if reporting a key balance/budget/total figure), followed by 1-2 crisp sentences max (no extra bullet lists). Only call another tool if an essential requested fact is still missing."
                        else ->
                            "Respond to the user based strictly on these real tool results in clean Markdown matching the user's language (NO JSON). Start line 1 with `# <Amount> <Currency>` if reporting a primary headline balance/budget/total. If presenting transaction history, spending breakdown, or forecast entries (Amount, Account, Category, Date), write your brief natural forecast/insight first and format the entries in a clean Markdown table (`| Amount | Account | Category | Date |` or Arabic equivalent) rather than plain text sentences. Only emit another <tool_call> if essential information is still missing; otherwise finish cleanly now."
                    }

                    apiMessages.add(
                        ChatMessageRequest(
                            role = "user",
                            content = "${toolOutputsForModel.joinToString("\n\n")}\n\n$nextInstruction"
                        )
                    )
                }

                var responseTextForTitle = ""

                if (failedResultError == null || spokenSegments.isNotEmpty() || timeline.isNotEmpty()) {
                    // Saved final message is ONE cohesive, tool-free response (without pre-tool narration bridge)
                    val combinedText = when {
                        collectedToolSteps.isNotEmpty() && lastFinalSynthesisText.isNotBlank() -> lastFinalSynthesisText
                        else -> spokenSegments.joinToString("\n\n").ifBlank {
                            lastRoundResult?.spokenText.orEmpty().ifBlank {
                                if (isArabic) "تمت مراجعة حساباتك بنجاح." else "I've reviewed your financial ledger. How can I assist you today?"
                            }
                        }
                    }

                    val generatedUiBlocks = repository.buildVisualUiBlocksForQuery(
                        context = context,
                        userText = userText,
                        isArabic = isArabic,
                        generatedMarkdownText = combinedText
                    )

                    val finalResponse = SovereignAiResponse(
                        thinkingProcess = null,
                        currentArchetype = "",
                        archetypeRationale = combinedText,
                        uiBlocks = generatedUiBlocks,
                        completedSteps = emptyList(),
                        toolSteps = emptyList(),
                        timeline = emptyList()
                    )
                    responseTextForTitle = finalResponse.archetypeRationale
                    val jsonString = json.encodeToString(SovereignAiResponse.serializer(), finalResponse)
                    val savedId = UUID.randomUUID().toString()
                    if (hadLiveStreamTokens) {
                        _liveStreamedMessageIds.update { it + savedId }
                    }
                    repository.saveMessage(
                        role = "assistant",
                        content = jsonString,
                        conversationId = convId,
                        messageId = savedId
                    )

                    if (!isPro) {
                        userPreferences?.incrementAiMessagesCount()
                    }
                    PiggyAnalytics.trackAiChatResponseCompleted(
                        durationMs = System.currentTimeMillis() - turnStartMs,
                        toolCount = collectedToolSteps.size,
                        toolsUsed = collectedToolSteps.mapNotNull { it.toolName },
                        hadLiveStream = hadLiveStreamTokens,
                        success = true,
                        errorType = null,
                        responseCharCount = responseTextForTitle.length
                    )
                } else {
                    val rawError = failedResultError.message.orEmpty()
                    val isNetworkError = rawError.contains("offline", ignoreCase = true) ||
                        rawError.contains("internet", ignoreCase = true) ||
                        rawError.contains("timed out", ignoreCase = true)

                    val isSessionSyncError = rawError.contains("still syncing", ignoreCase = true) ||
                        rawError.contains("couldn't verify", ignoreCase = true) ||
                        rawError.contains("couldn't refresh", ignoreCase = true) ||
                        rawError.contains("couldn't authorize", ignoreCase = true) ||
                        rawError.contains("session has expired", ignoreCase = true)

                    val isGenuineSignedOut = !isSessionSyncError &&
                        rawError.contains("please sign in to your account", ignoreCase = true)

                    val isAuthError = isSessionSyncError || isGenuineSignedOut

                    val isQuotaOrBusy = rawError.contains("resource_exhausted", ignoreCase = true) ||
                        rawError.contains("quota", ignoreCase = true) ||
                        rawError.contains("429", ignoreCase = true) ||
                        rawError.contains("busy", ignoreCase = true) ||
                        rawError.contains("demand", ignoreCase = true) ||
                        rawError.contains("rate limit", ignoreCase = true)

                    val isServiceError = rawError.contains("server error", ignoreCase = true) ||
                        rawError.contains("unavailable", ignoreCase = true) ||
                        rawError.contains("content", ignoreCase = true) ||
                        rawError.contains("hiccup", ignoreCase = true)

                    val (headerTitle, cleanUserError, actionLabel) = when {
                        isNetworkError -> {
                            if (isArabic) {
                                Triple(
                                    "مشكلة في النت",
                                    "الاتصال فصل. اتأكد من النت وجرب تاني.",
                                    "جرب تاني"
                                )
                            } else {
                                Triple(
                                    "Connection Issue",
                                    rawError.ifBlank { "Connection failed. Check network connection and try again." },
                                    "Retry"
                                )
                            }
                        }
                        isSessionSyncError -> {
                            if (isArabic) {
                                Triple(
                                    "تعذّر التحقق من الجلسة",
                                    "حسابك مسجّل بالفعل، بس الاتصال بالخادم ما قدرش يتأكد من جلستك دلوقتي. دوس جرب تاني بعد لحظة.",
                                    "جرب تاني"
                                )
                            } else {
                                Triple(
                                    "Session Refresh Issue",
                                    rawError.ifBlank { "Couldn't verify your session with Piggy AI right now. Tap Retry to try again." },
                                    "Retry"
                                )
                            }
                        }
                        isGenuineSignedOut -> {
                            if (isArabic) {
                                Triple(
                                    "سجّل دخول الأول",
                                    "لازم تسجل دخول بحسابك عشان تستخدم بيجي AI.",
                                    "جرب تاني"
                                )
                            } else {
                                Triple(
                                    "Sign In Required",
                                    rawError.ifBlank { "Please sign in to your account to use Piggy AI." },
                                    "Retry"
                                )
                            }
                        }
                        isQuotaOrBusy -> {
                            if (isArabic) {
                                Triple(
                                    "زحمة شوية دلوقتي",
                                    "بيجي عليه ضغط خفيف دلوقتي ومحتاج ثواني. استنى لحظة ودوس جرب تاني!",
                                    "جرب تاني"
                                )
                            } else {
                                Triple(
                                    "High Demand",
                                    "Piggy is currently experiencing high demand and needs a quick moment. Please tap Retry in a few seconds!",
                                    "Retry"
                                )
                            }
                        }
                        isServiceError -> {
                            if (isArabic) {
                                Triple(
                                    "الخدمة واقفة لحظة",
                                    "الذكاء الاصطناعي علق ثانية. دوس جرب تاني بعد لحظة.",
                                    "جرب تاني"
                                )
                            } else {
                                Triple(
                                    "Temporarily Unavailable",
                                    rawError.ifBlank { "Piggy AI encountered a brief service issue. Please tap Retry to try again." },
                                    "Retry"
                                )
                            }
                        }
                        else -> {
                            if (isArabic) {
                                Triple(
                                    "مشكلة في النت",
                                    "الاتصال فصل. اتأكد من النت وجرب تاني.",
                                    "جرب تاني"
                                )
                            } else {
                                Triple(
                                    "Connection Issue",
                                    "Connection failed. Check network connection and try again.",
                                    "Retry"
                                )
                            }
                        }
                    }

                    val errorCategory = when {
                        isNetworkError -> "network_or_api_error"
                        isSessionSyncError -> "session_refresh_error"
                        isAuthError -> "auth_error"
                        isQuotaOrBusy -> "rate_limit"
                        isServiceError -> "service_unavailable"
                        else -> "network_or_api_error"
                    }
                    PiggyAnalytics.trackAiChatResponseCompleted(
                        durationMs = System.currentTimeMillis() - turnStartMs,
                        toolCount = collectedToolSteps.size,
                        toolsUsed = collectedToolSteps.mapNotNull { it.toolName },
                        hadLiveStream = hadLiveStreamTokens,
                        success = false,
                        errorType = errorCategory
                    )
                    PiggyAnalytics.trackError(
                        area = "ai_chat",
                        throwable = failedResultError,
                        errorCategory = errorCategory
                    )

                    val errorMsg = SovereignAiResponse(
                        thinkingProcess = null,
                        currentArchetype = "CONNECTION_ERROR",
                        archetypeRationale = "",
                        uiBlocks = listOf(
                            UiBlock.ConnectionErrorBlock(
                                title = headerTitle,
                                message = cleanUserError,
                                actionPayload = actionLabel
                            )
                        )
                    )
                    responseTextForTitle = if (isArabic) "مشكلة في النت" else "Connection Issue"
                    repository.saveMessage(role = "assistant", content = json.encodeToString(SovereignAiResponse.serializer(), errorMsg), conversationId = convId)
                }

                // 5. Summarize first question & response into automatic conversation title
                if (isFirstMessage) {
                    val autoTitle = generateTitleFromQuestion(userText, responseTextForTitle)
                    repository.updateConversationTitle(convId, autoTitle)
                }
            } finally {
                _isLoading.value = false
                _uiState.value = ChatUiState()
                activeGenerationJob = null
            }
        }
    }

    fun retryLastMessage() {
        PiggyAnalytics.trackAiChatAction("retry_clicked")
        val history = chatHistory.value
        val lastAssistantMessage = history.lastOrNull { it.role == "assistant" }
        val lastUserQuery = history.lastOrNull { it.role == "user" }?.content
        
        viewModelScope.launch {
            if (lastAssistantMessage != null) {
                try {
                    repository.deleteMessage(lastAssistantMessage.id)
                } catch (e: Exception) {}
            }
            if (!lastUserQuery.isNullOrBlank()) {
                sendMessage(lastUserQuery, isRetry = true)
            }
        }
    }

    private fun isArabicQuery(text: String): Boolean {
        val arabicCount = text.count {
            (it in '\u0600'..'\u06FF') || (it in '\u0750'..'\u077F') || 
            (it in '\u08A0'..'\u08FF') || (it in '\uFB50'..'\uFDFF') || 
            (it in '\uFE70'..'\uFEFF')
        }
        val latinCount = text.count { (it in 'a'..'z') || (it in 'A'..'Z') }
        return if (arabicCount > 0 || latinCount > 0) {
            arabicCount >= latinCount
        } else {
            java.util.Locale.getDefault().language == "ar"
        }
    }

    private fun generateTitleFromQuestion(userQuery: String, aiAnswer: String): String {
        val cleanQuery = userQuery.trim()
        val words = cleanQuery.split(Regex("""\s+""")).filter { it.isNotBlank() }
        
        return if (words.size <= 5) {
            cleanQuery.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        } else {
            val shortSubject = words.take(5).joinToString(" ")
            shortSubject.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            val all = conversations.value
            PiggyAnalytics.trackAiChatAction("all_conversations_cleared", mapOf("count" to all.size))
            all.forEach { conv ->
                if (context != null) {
                    repository.deleteConversation(context, conv.id)
                }
            }
            createNewConversation()
        }
    }

    fun clearChat() {
        PiggyAnalytics.trackAiChatAction("current_chat_cleared")
        viewModelScope.launch {
            val convId = activeConversationId.value
            if (convId.isNotBlank()) {
                repository.clearHistoryForConversation(convId)
            }
        }
    }
}
