package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.BasicTextField
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import com.oryno.piggy_ledger.ai.NativeTtsManager
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.ui.text.style.TextDecoration
import com.oryno.piggy_ledger.ui.loans.ProfileAvatarCircle
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.mikepenz.markdown.m3.Markdown
import com.oryno.piggy_ledger.ai.ActiveChatState
import com.mikepenz.markdown.m3.markdownColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ai.AiChatViewModel
import com.oryno.piggy_ledger.ai.AssistantStatus
import com.oryno.piggy_ledger.ai.ChatTimelineItem
import com.oryno.piggy_ledger.ai.ChatUiState
import com.oryno.piggy_ledger.ai.SovereignAiResponse
import com.oryno.piggy_ledger.ai.ToolStepRecord
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.data.AiChatMessage
import com.oryno.piggy_ledger.data.AiConversation
import com.oryno.piggy_ledger.ui.chat.AccountLeaderboardCard
import com.oryno.piggy_ledger.ui.chat.AiCollapsibleComponentCard
import com.oryno.piggy_ledger.ui.chat.CommodityLivePurityChartCard
import com.oryno.piggy_ledger.ui.chat.GoalHivesCard
import com.oryno.piggy_ledger.ui.chat.InsightsChartCard
import com.oryno.piggy_ledger.ui.chat.InvestmentsTableCard
import com.oryno.piggy_ledger.ui.chat.LoanContactsCard
import com.oryno.piggy_ledger.ui.chat.ScenarioForecastCard
import com.oryno.piggy_ledger.ui.chat.StreakCalendarCard
import com.oryno.piggy_ledger.ui.chat.StreakHeroCard
import com.oryno.piggy_ledger.ui.chat.SubscriptionCardsBlockView
import com.oryno.piggy_ledger.ui.chat.UiMarkdownCodeIcon
import com.oryno.piggy_ledger.ui.chat.UiMarkdownNoteIcon
import com.oryno.piggy_ledger.ui.chat.UiMarkdownProgressIcon
import com.oryno.piggy_ledger.ui.chat.UiMarkdownStatIcon
import com.oryno.piggy_ledger.ui.chat.UiMarkdownStepsIcon
import com.oryno.piggy_ledger.ui.chat.UiMarkdownTableIcon
import com.oryno.piggy_ledger.ui.chat.resolveAiBlockHeaderMeta
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

// Dot-inspired Editorial Warm Canvas with Soft Pink Atmospheric Mist & Translucent Frosted Composer
private val AiLightBackground = Color(0xFFFAF8F6)
private val AiLightSurface = Color(0xFFF5F3EF)
private val AiLightPillBackground = Color(0xFFDADADA)
private val AiLightBorder = Color(0xFFE6E2DC)
private val AiUserBubbleColor = Color(0xFFFFFFFF)
private val AiUserBubbleTextColor = Color(0xFF1F1E1C)
private val AiTextPrimary = Color(0xFF1F1E1C)
private val AiTextSecondary = Color(0xFF6B6862)
private val AiTopPinkMist = Color(0xFFFCE7F3)
private val AiTopPinkBorder = Color(0xFFF3D5E5)
private val AiPiggyPink = Color(0xFFF43F5E) // Piggy Ledger primary pink
private val AiPiggyPinkDark = Color(0xFFDB2777)
private val AiGeminiBlue = Color(0xFF1A73E8)
private val AiGeminiPurple = Color(0xFF8E51FF)
private val AiPinkAccent = Color(0xFFEC4899)
private val AiPinkGlowStart = Color(0xFFFDF2F8)
private val AiPinkGlowMid = Color(0xFFFCE7F3)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    viewModel: AiChatViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: () -> Unit = {}
) {
    val chatHistory by viewModel.chatHistory.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeChatState by viewModel.activeChatState.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val liveStreamedMessageIds by viewModel.liveStreamedMessageIds.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()
    val aiMessagesCount by viewModel.aiMessagesCount.collectAsStateWithLifecycle()
    val isLimitReached by viewModel.isLimitReached.collectAsStateWithLifecycle()
    val showPaywallPrompt by viewModel.showPaywallPrompt.collectAsStateWithLifecycle()
    
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    var showHistoryScreen by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var showOverflowMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var speechLang by remember { mutableStateOf(if (java.util.Locale.getDefault().language == "ar") "ar-EG" else "en-US") }

    // Native Android TextToSpeech manager
    val ttsManager = remember { NativeTtsManager(context) }
    val speakingMessageId by ttsManager.speakingMessageId.collectAsStateWithLifecycle()
    val isTtsPaused by ttsManager.isPaused.collectAsStateWithLifecycle()
    val ttsElapsedSeconds by ttsManager.elapsedSeconds.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            ttsManager.shutdown()
        }
    }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val recognizedText = results?.get(0)
            if (!recognizedText.isNullOrBlank()) {
                PiggyAnalytics.trackAiChatAction(
                    "voice_input_recognized",
                    mapOf("char_count" to recognizedText.length, "language" to speechLang)
                )
                inputText = (inputText + " " + recognizedText).trim()
            }
        }
    }

    val initialHistoryIds = remember(activeConversationId, chatHistory.isNotEmpty()) {
        if (chatHistory.isNotEmpty()) chatHistory.map { it.id }.toSet() else null
    }
    
    val animatedMessageIds = remember { mutableStateListOf<String>() }

    LaunchedEffect(showHistoryScreen) {
        if (showHistoryScreen) {
            PiggyAnalytics.trackScreen("ai_chat_history")
        }
    }

    LaunchedEffect(showPaywallPrompt) {
        if (showPaywallPrompt) {
            onNavigateToPaywall()
            viewModel.dismissPaywallPrompt()
        }
    }

    val isActiveLiveTurn = uiState.status != AssistantStatus.Idle &&
        (uiState.activeConversationId.isEmpty() || uiState.activeConversationId == activeConversationId)

    // Position automatically to bottom on opening, timeline segment updates, or live streaming updates
    LaunchedEffect(
        chatHistory.size,
        isActiveLiveTurn,
        uiState.liveTimeline.size,
        uiState.toolSteps.size,
        uiState.toolSteps.count { it.isCompleted },
        uiState.streamingText.length / 80
    ) {
        val totalItems = chatHistory.size + if (isActiveLiveTurn) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val isConversationActive = chatHistory.isNotEmpty() || isLoading || isActiveLiveTurn
    val showBottomPinkGlow = !isConversationActive || isActiveLiveTurn || isLoading
    val showScrollToBottom by remember {
        derivedStateOf { listState.canScrollForward }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AiLightBackground)
    ) {
        // Soft pink top header backdrop blending down seamlessly
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AiTopPinkMist,
                            AiTopPinkMist.copy(alpha = 0.72f),
                            AiLightBackground.copy(alpha = 0f)
                        )
                    )
                )
        )

        // Atmospheric Pink Glow rising from bottom ONLY on empty screen or while model is actively answering
        AnimatedVisibility(
            visible = showBottomPinkGlow,
            enter = fadeIn(tween(420)),
            exit = fadeOut(tween(460)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFDF2F8).copy(alpha = 0.25f),
                                Color(0xFFFCE7F3).copy(alpha = 0.65f),
                                Color(0xFFFBCFE8).copy(alpha = 0.88f),
                                Color(0xFFF9A8D4).copy(alpha = 0.92f)
                            )
                        )
                    )
            )
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        if (isPremium) {
                            Surface(
                                color = Color.White.copy(alpha = 0.76f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, AiTopPinkBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_pro_unlimited),
                                        color = Color(0xFF334155),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        letterSpacing = 0.1.sp
                                    )
                                }
                            }
                        } else {
                            Surface(
                                color = if (aiMessagesCount >= 3) Color(0xFFFEE2E2) else Color.White.copy(alpha = 0.76f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, if (aiMessagesCount >= 3) Color(0xFFFCA5A5) else AiTopPinkBorder),
                                modifier = Modifier.clickable {
                                    PiggyAnalytics.trackAiChatAction(
                                        "upgrade_badge_clicked",
                                        mapOf("messages_count" to aiMessagesCount, "limit_reached" to isLimitReached)
                                    )
                                    onNavigateToPaywall()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (aiMessagesCount >= 3) stringResource(R.string.ai_free_upgrade) else stringResource(R.string.ai_free_messages, aiMessagesCount),
                                        color = if (aiMessagesCount >= 3) Color(0xFFDC2626) else Color(0xFF475569),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        Box(modifier = Modifier.padding(start = 12.dp)) {
                            Surface(
                                onClick = {
                                    PiggyAnalytics.trackAiChatAction("history_menu_opened")
                                    showHistoryScreen = true
                                },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, AiTopPinkBorder),
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(3.dp)
                                    .testTag("ai_history_menu_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(18.dp)
                                                .height(2.5.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(AiTextPrimary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(18.dp)
                                                .height(2.5.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(AiTextPrimary)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        Box(modifier = Modifier.padding(end = 12.dp)) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color.White.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, AiTopPinkBorder),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    IconButton(
                                        onClick = { viewModel.createNewConversation() },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("ai_new_chat_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_chat_new),
                                            contentDescription = stringResource(R.string.ai_new_chat),
                                            tint = AiTextPrimary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            PiggyAnalytics.trackAiChatAction("overflow_menu_opened")
                                            showOverflowMenu = true
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("ai_more_options_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = stringResource(R.string.ai_more_options),
                                            tint = AiTextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = AiTextPrimary,
                        navigationIconContentColor = AiTextPrimary
                    )
                )
            },
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (chatHistory.isEmpty() && !isActiveLiveTurn && !isLoading) {
                        EmptyChatState(
                            userName = userName,
                            isLimitReached = isLimitReached,
                            onSuggestionClick = { query ->
                                if (!isLimitReached) {
                                    viewModel.sendMessage(query)
                                }
                            }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            contentPadding = PaddingValues(top = 16.dp, bottom = 76.dp)
                        ) {
                            itemsIndexed(
                                items = chatHistory,
                                key = { _, msg -> msg.id }
                            ) { _, message ->
                                val isInitial = initialHistoryIds?.contains(message.id) == true
                                val isAnimated = animatedMessageIds.contains(message.id)
                                val wasLiveStreamed = liveStreamedMessageIds.contains(message.id)
                                ChatMessageItem(
                                    message = message,
                                    shouldStream = !isInitial && !isAnimated && !wasLiveStreamed,
                                    isLimitReached = isLimitReached,
                                    onAnimationComplete = {
                                        animatedMessageIds.add(message.id)
                                        coroutineScope.launch {
                                            if (chatHistory.isNotEmpty()) {
                                                listState.animateScrollToItem(chatHistory.size - 1)
                                            }
                                        }
                                    },
                                    onCtaClick = { cta ->
                                        if (!isLimitReached) {
                                            if (cta == "RETRY_LAST") {
                                                viewModel.retryLastMessage()
                                            } else {
                                                viewModel.sendMessage(cta)
                                            }
                                        }
                                    },
                                    onTtsClick = { msgId, speechText ->
                                        PiggyAnalytics.trackAiChatAction(
                                            "tts_toggled",
                                            mapOf("starting" to (speakingMessageId != msgId))
                                        )
                                        ttsManager.speak(msgId, speechText)
                                    },
                                    isSpeaking = speakingMessageId == message.id,
                                    onNavigateToPaywall = onNavigateToPaywall
                                )
                            }
                            if (isActiveLiveTurn) {
                                item(key = "live_assistant_turn") {
                                    LiveAssistantStreamingItem(uiState = uiState)
                                }
                            } else if (isLoading) {
                                item(key = "thinking_indicator") {
                                    ThinkingIndicator()
                                }
                            }
                        }

                        // Subtle pink mist feather at the very top edge without obscuring scrolled messages
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(20.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            AiTopPinkMist.copy(alpha = 0.42f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        // Centered floating Scroll-to-Bottom button positioned cleanly above the bottom composer
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showScrollToBottom && isConversationActive,
                            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
                            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    PiggyAnalytics.trackAiChatAction("scroll_to_bottom_clicked")
                                    coroutineScope.launch {
                                        val total = chatHistory.size + if (isActiveLiveTurn || isLoading) 1 else 0
                                        if (total > 0) {
                                            listState.animateScrollToItem(total - 1)
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = AiPinkGlowStart.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, Color(0xFFF9A8D4).copy(alpha = 0.65f)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("ai_scroll_to_bottom_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = stringResource(R.string.ai_scroll_to_bottom),
                                        tint = AiTextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Translucent Frosted Composer Bar below the chat viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLimitReached) {
                        Surface(
                            onClick = {
                                PiggyAnalytics.trackAiChatAction(
                                    "upgrade_banner_clicked",
                                    mapOf("messages_count" to aiMessagesCount)
                                )
                                onNavigateToPaywall()
                            },
                            shape = RoundedCornerShape(36.dp),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("ai_upgrade_banner_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFFF43F5E),
                                                Color(0xFFE11D48),
                                                Color(0xFFDB2777)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_nav_ai),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.ai_upgrade_to_pro),
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Standalone Left Translucent Circular Mic Button
                            Surface(
                                onClick = {
                                    PiggyAnalytics.trackAiChatAction(
                                        "voice_input_started",
                                        mapOf("language" to speechLang)
                                    )
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLang)
                                            putExtra(RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES, arrayOf("ar-EG", "en-US", "ar-SA"))
                                        }
                                        speechRecognizerLauncher.launch(intent)
                                    } catch (e: Exception) {
                                        PiggyAnalytics.trackError(
                                            area = "ai_chat",
                                            throwable = e,
                                            errorCategory = "voice_input"
                                        )
                                        Toast.makeText(context, context.getString(R.string.speech_not_supported), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = CircleShape,
                                color = AiPinkGlowStart.copy(alpha = 0.30f),
                                border = BorderStroke(1.dp, Color(0xFFF9A8D4).copy(alpha = 0.50f)),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ai_mic_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = stringResource(R.string.ai_voice_input),
                                        tint = Color(0xFF2B2B2B),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            // Translucent Frosted Input Pill (upward arrow send button when active)
                            Surface(
                                color = AiPinkGlowStart.copy(alpha = 0.30f),
                                shape = RoundedCornerShape(28.dp),
                                border = BorderStroke(1.dp, Color(0xFFF9A8D4).copy(alpha = 0.50f)),
                                shadowElevation = 0.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
                                        .defaultMinSize(minHeight = 34.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (inputText.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.ai_ask_piggy),
                                                color = Color(0xFF78716C),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = inputText,
                                            onValueChange = { inputText = it },
                                            textStyle = TextStyle(
                                                color = AiTextPrimary,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Normal,
                                                lineHeight = 22.sp
                                            ),
                                            maxLines = 5,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                            keyboardActions = KeyboardActions(
                                                onSend = {
                                                    if (inputText.isNotBlank() && !isLoading) {
                                                        viewModel.sendMessage(inputText)
                                                        inputText = ""
                                                    }
                                                }
                                            ),
                                            cursorBrush = SolidColor(AiTextPrimary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(focusRequester)
                                                .piggyReplayMask()
                                                .testTag("ai_prompt_input")
                                        )
                                    }

                                    if (isLoading) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF202124))
                                                .clickable { viewModel.stopGeneration() }
                                                .testTag("ai_stop_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Stop,
                                                contentDescription = stringResource(R.string.ai_stop_generation),
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else if (inputText.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFDB2777))
                                                .clickable {
                                                    if (inputText.isNotBlank() && !isLoading) {
                                                        viewModel.sendMessage(inputText)
                                                        inputText = ""
                                                    }
                                                }
                                                .testTag("ai_send_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ArrowUpward,
                                                contentDescription = stringResource(R.string.ai_send),
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet for Top Bar 3-dots Menu (next to New Chat button)
    if (showOverflowMenu) {
        val overflowSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOverflowMenu = false },
            sheetState = overflowSheetState,
            containerColor = AiLightBackground,
            contentColor = AiTextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    color = Color(0xFFD6D2C9),
                    width = 40.dp,
                    height = 4.dp
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_chat_options),
                        color = AiTextPrimary,
                        fontFamily = FontFamily.Default,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFCE7F3),
                        border = BorderStroke(1.dp, Color(0xFFF9A8D4))
                    ) {
                        Text(
                            text = if (speechLang == "ar-EG") "AR" else "EN",
                            color = AiPiggyPinkDark,
                            fontFamily = FontFamily.Default,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFEAE7E1))
                Spacer(modifier = Modifier.height(2.dp))

                HistorySheetActionRow(
                    title = stringResource(R.string.ai_chat_history),
                    icon = {
                        Image(
                            painter = painterResource(id = R.drawable.chat),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        PiggyAnalytics.trackAiChatAction("overflow_open_history")
                        showOverflowMenu = false
                        showHistoryScreen = true
                    },
                    testTag = "ai_overflow_action_history"
                )

                HistorySheetActionRow(
                    title = stringResource(
                        R.string.ai_voice_lang_toggle,
                        if (speechLang == "ar-EG") "AR" else "EN"
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = AiPiggyPinkDark,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        val nextLang = if (speechLang == "ar-EG") "en-US" else "ar-EG"
                        speechLang = nextLang
                        PiggyAnalytics.trackAiChatAction(
                            "overflow_toggle_voice_lang",
                            mapOf("language" to nextLang)
                        )
                        showOverflowMenu = false
                    },
                    testTag = "ai_overflow_action_voice_lang"
                )

                HistorySheetActionRow(
                    title = stringResource(R.string.ai_clear_current_chat),
                    isDestructive = true,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = Color(0xFFE11D48),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        showOverflowMenu = false
                        viewModel.clearChat()
                    },
                    testTag = "ai_overflow_action_clear_chat"
                )
            }
        }
    }

    // Full-Screen Animated Chat History View
    androidx.compose.animation.AnimatedVisibility(
        visible = showHistoryScreen,
        enter = slideInHorizontally(
            animationSpec = tween(320, easing = FastOutSlowInEasing),
            initialOffsetX = { -it }
        ) + fadeIn(animationSpec = tween(240)),
        exit = slideOutHorizontally(
            animationSpec = tween(260, easing = FastOutSlowInEasing),
            targetOffsetX = { -it }
        ) + fadeOut(animationSpec = tween(180))
    ) {
        ChatHistoryFullScreen(
            conversations = conversations,
            activeChatState = activeChatState,
            searchQuery = searchQuery,
            onSearchQueryChange = { viewModel.setSearchQuery(it) },
            onSelectConversation = { id ->
                viewModel.selectConversation(id)
                showHistoryScreen = false
            },
            onNewChatClick = {
                viewModel.createNewConversation()
                showHistoryScreen = false
            },
            onDeleteConversation = { id ->
                viewModel.deleteConversation(id)
            },
            onDeleteAllConversations = {
                viewModel.clearAllConversations()
            },
            onTogglePinConversation = { id, pinned ->
                viewModel.togglePinConversation(id, pinned)
            },
            onRenameConversation = { id, title ->
                viewModel.renameConversation(id, title)
            },
            onClose = { showHistoryScreen = false }
        )
    }
}

/**
 * Custom Gemini 4-Sparkle Cluster Icon matching the uploaded design
 */
@Composable
fun GeminiSparkleIcon(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF1E293B),
    isPulsing: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sparkle_anim")
    val alpha by if (isPulsing) {
        infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val scale by if (isPulsing) {
        infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    Canvas(
        modifier = modifier
            .scale(scale)
            .graphicsLayer { this.alpha = alpha }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.45f
        val cy = h * 0.5f
        val mainRadius = minOf(w, h) * 0.38f

        // Central 4-pointed star
        val path = Path().apply {
            moveTo(cx, cy - mainRadius)
            quadraticTo(cx, cy, cx + mainRadius, cy)
            quadraticTo(cx, cy, cx, cy + mainRadius)
            quadraticTo(cx, cy, cx - mainRadius, cy)
            quadraticTo(cx, cy, cx, cy - mainRadius)
            close()
        }
        drawPath(path, color = color)

        // Upper satellite dot
        drawCircle(
            color = color,
            radius = mainRadius * 0.22f,
            center = Offset(cx + mainRadius * 0.9f, cy - mainRadius * 0.7f)
        )
        // Lower satellite dot
        drawCircle(
            color = color,
            radius = mainRadius * 0.16f,
            center = Offset(cx + mainRadius * 0.8f, cy + mainRadius * 0.8f)
        )
    }
}

data class ConversationGroup(
    val title: String,
    val items: List<AiConversation>
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChatHistoryFullScreen(
    conversations: List<AiConversation>,
    activeChatState: ActiveChatState = ActiveChatState.Draft,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectConversation: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onDeleteConversation: (String) -> Unit,
    onDeleteAllConversations: () -> Unit,
    onTogglePinConversation: (String, Boolean) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(enabled = true) { onClose() }

    val context = LocalContext.current
    val historyListState = rememberLazyListState()
    var conversationToRename by remember { mutableStateOf<AiConversation?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var selectedConvForSheet by remember { mutableStateOf<AiConversation?>(null) }
    var showHistorySettingsSheet by remember { mutableStateOf(false) }
    var showConfirmClearAllDialog by remember { mutableStateOf(false) }

    val conversationGroups = remember(conversations, searchQuery) {
        val filtered = if (searchQuery.isBlank()) conversations
        else conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }

        val pinned = filtered.filter { it.isPinned }
        val unpinned = filtered.filter { !it.isPinned }

        val now = System.currentTimeMillis()
        val oneDayMs = 24 * 60 * 60 * 1000L
        val sevenDaysMs = 7 * oneDayMs
        val thirtyDaysMs = 30 * oneDayMs

        val todayItems = mutableListOf<AiConversation>()
        val sevenDaysItems = mutableListOf<AiConversation>()
        val thirtyDaysItems = mutableListOf<AiConversation>()
        val olderItems = mutableListOf<AiConversation>()

        unpinned.forEach { conv ->
            val diff = now - conv.updatedAt
            when {
                diff < oneDayMs -> todayItems.add(conv)
                diff < sevenDaysMs -> sevenDaysItems.add(conv)
                diff < thirtyDaysMs -> thirtyDaysItems.add(conv)
                else -> olderItems.add(conv)
            }
        }

        val groups = mutableListOf<ConversationGroup>()
        if (pinned.isNotEmpty()) groups.add(ConversationGroup(context.getString(R.string.ai_history_pinned), pinned))
        if (todayItems.isNotEmpty()) groups.add(ConversationGroup(context.getString(R.string.ai_history_today), todayItems))
        if (sevenDaysItems.isNotEmpty()) groups.add(ConversationGroup(context.getString(R.string.ai_history_7_days), sevenDaysItems))
        if (thirtyDaysItems.isNotEmpty()) groups.add(ConversationGroup(context.getString(R.string.ai_history_30_days), thirtyDaysItems))
        if (olderItems.isNotEmpty()) groups.add(ConversationGroup(context.getString(R.string.ai_history_older), olderItems))

        groups
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AiLightBackground)
    ) {
        // Soft pink atmospheric top backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AiTopPinkMist,
                            AiTopPinkMist.copy(alpha = 0.78f),
                            AiLightBackground.copy(alpha = 0f)
                        )
                    )
                )
        )

        // Subtle warm blush pink glow at the bottom matching the AI chat aesthetic
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFDF2F8).copy(alpha = 0.35f),
                            Color(0xFFFCE7F3).copy(alpha = 0.52f)
                        )
                    )
                )
        )

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        val historyTitle = stringResource(R.string.ai_chat_history)
                        Text(
                            text = historyTitle,
                            color = AiTextPrimary,
                            fontFamily = FontFamily.Default,
                            fontSize = responsiveTitleSize(21f, historyTitle),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        Box(modifier = Modifier.padding(start = 12.dp)) {
                            Surface(
                                onClick = onClose,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.80f),
                                border = BorderStroke(1.dp, AiTopPinkBorder),
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(3.dp)
                                    .testTag("ai_history_back_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.close),
                                        tint = AiTextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Box(modifier = Modifier.padding(end = 12.dp)) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color.White.copy(alpha = 0.80f),
                                border = BorderStroke(1.dp, AiTopPinkBorder),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    IconButton(
                                        onClick = onNewChatClick,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("ai_history_new_chat_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_chat_new),
                                            contentDescription = stringResource(R.string.ai_new_chat),
                                            tint = AiTextPrimary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { showHistorySettingsSheet = true },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("ai_history_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = stringResource(R.string.ai_history_settings),
                                            tint = AiTextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = AiTextPrimary
                    )
                )
            },
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            ) {
                if (conversations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 74.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 32.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.chat),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = stringResource(R.string.ai_no_previous_chats),
                                color = AiTextSecondary,
                                fontFamily = FontFamily.Default,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (conversationGroups.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 74.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.ai_no_matching_conversations),
                            color = AiTextSecondary,
                            fontFamily = FontFamily.Default,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    LazyColumn(
                        state = historyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 82.dp, bottom = 36.dp)
                    ) {
                        conversationGroups.forEach { group ->
                            item(key = "header_${group.title}") {
                                Text(
                                    text = group.title,
                                    color = AiTextSecondary,
                                    fontFamily = FontFamily.Default,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp,
                                    modifier = Modifier
                                        .animateItem(
                                            fadeInSpec = tween(220),
                                            fadeOutSpec = tween(180),
                                            placementSpec = spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = Spring.DampingRatioNoBouncy
                                            )
                                        )
                                        .padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                                )
                            }
                            items(group.items, key = { it.id }) { conv ->
                                val isSelected = activeChatState is ActiveChatState.Existing && activeChatState.chatId == conv.id

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = tween(240),
                                            fadeOutSpec = tween(180),
                                            placementSpec = spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = Spring.DampingRatioLowBouncy
                                            )
                                        )
                                        .graphicsLayer {
                                            val info = historyListState.layoutInfo
                                            val itemInfo = info.visibleItemsInfo.firstOrNull { it.key == conv.id }
                                            if (itemInfo != null && info.viewportSize.height > 0) {
                                                val topZone = 96f
                                                val itemTop = itemInfo.offset.toFloat()
                                                val topProgress = if (itemTop < topZone) {
                                                    (1f - ((topZone - itemTop) / 140f)).coerceIn(0.45f, 1f)
                                                } else 1f
                                                val bottomDist = (info.viewportEndOffset - itemInfo.offset).toFloat()
                                                val bottomProgress = if (bottomDist < 120f) {
                                                    (bottomDist / 120f).coerceIn(0.75f, 1f)
                                                } else 1f
                                                val factor = minOf(topProgress, bottomProgress)
                                                val smoothScale = 0.94f + (0.06f * factor)
                                                scaleX = smoothScale
                                                scaleY = smoothScale
                                                alpha = 0.55f + (0.45f * factor)
                                            }
                                        }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (isSelected) Color(0xFFFFF5F9) else Color.White,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isSelected) Color(0xFFF9A8D4) else Color(0xFFEAE7E1)
                                        ),
                                        shadowElevation = if (isSelected) 2.dp else 0.5.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .combinedClickable(
                                                onClick = { onSelectConversation(conv.id) },
                                                onLongClick = { selectedConvForSheet = conv }
                                            )
                                            .testTag("ai_history_item_${conv.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.chat),
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(26.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            if (conv.isPinned) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_chat_pin),
                                                    contentDescription = stringResource(R.string.ai_history_pinned),
                                                    tint = AiPiggyPinkDark,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            Text(
                                                text = conv.title,
                                                color = if (isSelected) Color(0xFF9D174D) else AiTextPrimary,
                                                fontFamily = FontFamily.Default,
                                                fontSize = 15.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { selectedConvForSheet = conv },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(40.dp)
                                                    .testTag("ai_conv_more_button_${conv.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = stringResource(R.string.ai_more_options),
                                                    tint = AiTextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sticky Translucent Pink Blur/Mist Backdrop + 90%-Width Search Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(94.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    AiTopPinkMist.copy(alpha = 0.96f),
                                    AiTopPinkMist.copy(alpha = 0.86f),
                                    AiTopPinkMist.copy(alpha = 0.44f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = AiPinkGlowStart.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, AiTopPinkBorder),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ai_history_search_container")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.ai_search_conversations),
                                tint = AiTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.ai_search_conversations),
                                        color = Color(0xFF78716C),
                                        fontFamily = FontFamily.Default,
                                        fontSize = 15.sp
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = AiTextPrimary,
                                        fontFamily = FontFamily.Default,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Normal
                                    ),
                                    cursorBrush = SolidColor(AiTextPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_history_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { onSearchQueryChange("") }
                                        .testTag("ai_history_search_clear"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.close),
                                        tint = AiTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet for Individual Conversation 3-Dots Menu (Rename, Pin/Unpin, Delete)
    if (selectedConvForSheet != null) {
        val targetConv = selectedConvForSheet!!
        val convSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedConvForSheet = null },
            sheetState = convSheetState,
            containerColor = AiLightBackground,
            contentColor = AiTextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    color = Color(0xFFD6D2C9),
                    width = 40.dp,
                    height = 4.dp
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.chat),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = targetConv.title,
                        color = AiTextPrimary,
                        fontFamily = FontFamily.Default,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = Color(0xFFEAE7E1))
                Spacer(modifier = Modifier.height(2.dp))

                HistorySheetActionRow(
                    title = stringResource(R.string.ai_rename),
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = AiTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    onClick = {
                        selectedConvForSheet = null
                        renameInputText = targetConv.title
                        conversationToRename = targetConv
                    },
                    testTag = "ai_conv_action_rename"
                )

                HistorySheetActionRow(
                    title = if (targetConv.isPinned) stringResource(R.string.ai_unpin) else stringResource(R.string.ai_pin),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chat_pin),
                            contentDescription = null,
                            tint = AiPiggyPinkDark,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        selectedConvForSheet = null
                        onTogglePinConversation(targetConv.id, targetConv.isPinned)
                    },
                    testTag = "ai_conv_action_pin"
                )

                HistorySheetActionRow(
                    title = stringResource(R.string.ai_delete_conversation),
                    isDestructive = true,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = Color(0xFFE11D48),
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    onClick = {
                        selectedConvForSheet = null
                        onDeleteConversation(targetConv.id)
                    },
                    testTag = "ai_conv_action_delete"
                )
            }
        }
    }

    // Bottom Sheet for Chat History 3-Dots Settings Menu
    if (showHistorySettingsSheet) {
        val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySettingsSheet = false },
            sheetState = settingsSheetState,
            containerColor = AiLightBackground,
            contentColor = AiTextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    color = Color(0xFFD6D2C9),
                    width = 40.dp,
                    height = 4.dp
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_history_settings),
                        color = AiTextPrimary,
                        fontFamily = FontFamily.Default,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFCE7F3),
                        border = BorderStroke(1.dp, Color(0xFFF9A8D4))
                    ) {
                        val savedLabel = if (conversations.size == 1) {
                            stringResource(R.string.ai_conversation_saved)
                        } else {
                            stringResource(R.string.ai_conversations_saved)
                        }
                        Text(
                            text = "${conversations.size} $savedLabel",
                            color = AiPiggyPinkDark,
                            fontFamily = FontFamily.Default,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFEAE7E1))
                Spacer(modifier = Modifier.height(2.dp))

                HistorySheetActionRow(
                    title = stringResource(R.string.ai_new_conversation),
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chat_new),
                            contentDescription = null,
                            tint = AiTextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    onClick = {
                        showHistorySettingsSheet = false
                        onNewChatClick()
                    },
                    testTag = "ai_history_action_new"
                )

                HistorySheetActionRow(
                    title = stringResource(R.string.ai_clear_all_history),
                    isDestructive = true,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = Color(0xFFE11D48),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        showHistorySettingsSheet = false
                        showConfirmClearAllDialog = true
                    },
                    testTag = "ai_history_action_clear_all"
                )

                HistorySheetActionRow(
                    title = stringResource(R.string.ai_close_history),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = AiTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    onClick = {
                        showHistorySettingsSheet = false
                        onClose()
                    },
                    testTag = "ai_history_action_close"
                )
            }
        }
    }

    // Clear All History Confirmation Dialog
    if (showConfirmClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmClearAllDialog = false },
            title = {
                Text(
                    stringResource(R.string.ai_clear_all_confirm_title),
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.Bold,
                    color = AiTextPrimary
                )
            },
            text = {
                Text(
                    stringResource(R.string.ai_clear_all_confirm_desc),
                    fontFamily = FontFamily.Default,
                    color = AiTextSecondary,
                    fontSize = 14.5.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmClearAllDialog = false
                        onDeleteAllConversations()
                    }
                ) {
                    Text(
                        stringResource(R.string.ai_delete_all),
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE11D48)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearAllDialog = false }) {
                    Text(
                        stringResource(R.string.cancel_btn),
                        fontFamily = FontFamily.Default,
                        color = AiTextSecondary
                    )
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp)
        )
    }

    if (conversationToRename != null) {
        val renameSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { conversationToRename = null },
            sheetState = renameSheetState,
            containerColor = AiLightBackground,
            contentColor = AiTextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFD6D2C9)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp, top = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_rename_conversation),
                    fontFamily = FontFamily.Default,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = AiTextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = renameInputText,
                    onValueChange = { renameInputText = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 15.5.sp, color = AiTextPrimary),
                    label = { Text(stringResource(R.string.ai_conversation_title), fontFamily = FontFamily.Default) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AiPiggyPinkDark,
                        unfocusedBorderColor = Color(0xFFE6E2DC),
                        focusedLabelColor = AiPiggyPinkDark,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { conversationToRename = null },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFE6E2DC)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            stringResource(R.string.cancel_btn),
                            fontFamily = FontFamily.Default,
                            color = AiTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = {
                            val target = conversationToRename
                            if (target != null && renameInputText.isNotBlank()) {
                                onRenameConversation(target.id, renameInputText.trim())
                            }
                            conversationToRename = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AiPiggyPinkDark),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(
                            stringResource(R.string.save),
                            fontFamily = FontFamily.Default,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySheetActionRow(
    title: String,
    isDestructive: Boolean = false,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isDestructive) Color(0xFFFFF1F2) else Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (isDestructive) Color(0xFFFECDD3) else Color(0xFFEAE7E1)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            icon()
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                color = if (isDestructive) Color(0xFFE11D48) else AiTextPrimary,
                fontFamily = FontFamily.Default,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
        }
    }
}


sealed interface LoadingPattern {
    data class TwoStep(@StringRes val step1: Int, @StringRes val step2: Int) : LoadingPattern
    data class SinglePulse(@StringRes val phrase: Int) : LoadingPattern
}

private val LOADING_PATTERNS = listOf(
    // 2-Step Rapid Cycles (Swap copy at 1.5 seconds)
    LoadingPattern.TwoStep(R.string.ai_thinking_analyzing, R.string.ai_thinking_ready),
    LoadingPattern.TwoStep(R.string.ai_thinking_gathering, R.string.ai_thinking_finishing),
    LoadingPattern.TwoStep(R.string.ai_thinking_on_it, R.string.ai_thinking_coming),
    LoadingPattern.TwoStep(R.string.ai_thinking_connecting, R.string.ai_thinking_polishing),
    LoadingPattern.TwoStep(R.string.ai_thinking_reading, R.string.ai_thinking_second),

    // Single-Pulse Statuses (Static 3-second display)
    // Professional & Crisp
    LoadingPattern.SinglePulse(R.string.ai_thinking_processing),
    LoadingPattern.SinglePulse(R.string.ai_thinking_generating),
    LoadingPattern.SinglePulse(R.string.ai_thinking_synthesizing),
    // Casual & Friendly
    LoadingPattern.SinglePulse(R.string.ai_thinking_cooking),
    LoadingPattern.SinglePulse(R.string.ai_thinking_sorting),
    LoadingPattern.SinglePulse(R.string.ai_thinking_working),
    // Action-Focused
    LoadingPattern.SinglePulse(R.string.ai_thinking_fetching),
    LoadingPattern.SinglePulse(R.string.ai_thinking_building),
    LoadingPattern.SinglePulse(R.string.ai_thinking_together)
)

/**
 * Thinking / Status Indicator with punchy 2-to-4 word loading copy:
 * Supports 2-Step Rapid Cycles (swap at 1.5s) and Single-Pulse Statuses
 */
@Composable
fun ThinkingIndicator() {
    val pattern = remember { LOADING_PATTERNS.random() }
    val step1 = when (pattern) {
        is LoadingPattern.TwoStep -> stringResource(pattern.step1)
        is LoadingPattern.SinglePulse -> stringResource(pattern.phrase)
    }
    val step2 = if (pattern is LoadingPattern.TwoStep) stringResource(pattern.step2) else ""

    var currentText by remember { mutableStateOf(step1) }

    LaunchedEffect(pattern) {
        if (pattern is LoadingPattern.TwoStep) {
            delay(1500L)
            currentText = step2
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
        modifier = Modifier
            .padding(vertical = 6.dp)
            .testTag("ai_thinking_indicator_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 1.6.dp,
                color = Color(0xFF475569)
            )
            Spacer(modifier = Modifier.width(10.dp))
            AnimatedContent(
                targetState = currentText,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(200)) + slideInVertically(animationSpec = tween(200)) { it / 3 })
                        .togetherWith(fadeOut(animationSpec = tween(160)) + slideOutVertically(animationSpec = tween(160)) { -it / 3 })
                },
                label = "ThinkingIndicatorTextAnimation"
            ) { text ->
                Text(
                    text = text,
                    color = Color(0xFF334155),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.1).sp
                )
            }
        }
    }
}

private data class AgentTraceMeta(
    @StringRes val verbRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun resolveAgentTraceMeta(step: ToolStepRecord): AgentTraceMeta {
    val haystack = "${step.toolName} ${step.title}".lowercase()
    return when {
        haystack.contains("grep") || haystack.contains("filter") || haystack.contains("match") || haystack.contains("scan") ->
            AgentTraceMeta(R.string.ai_trace_grep, Icons.Default.Search)
        haystack.contains("search") || haystack.contains("query") || haystack.contains("find") || haystack.contains("lookup") ->
            AgentTraceMeta(R.string.ai_trace_search, Icons.Default.Search)
        haystack.contains("write") || haystack.contains("create") || haystack.contains("add") ||
            haystack.contains("update") || haystack.contains("edit") || haystack.contains("delete") ||
            haystack.contains("save") || haystack.contains("log") ->
            AgentTraceMeta(R.string.ai_trace_write, Icons.Outlined.Edit)
        haystack.contains("read") || haystack.contains("get") || haystack.contains("list") ||
            haystack.contains("fetch") || haystack.contains("load") || haystack.contains("inspect") ||
            haystack.contains("account") || haystack.contains("transaction") || haystack.contains("balance") ||
            haystack.contains("goal") || haystack.contains("loan") || haystack.contains("asset") ||
            haystack.contains("streak") || haystack.contains("sub") ->
            AgentTraceMeta(R.string.ai_trace_read, Icons.Outlined.Description)
        else -> AgentTraceMeta(R.string.ai_trace_run, Icons.Default.SwapHoriz)
    }
}

@Composable
fun ClaudeToolStepCard(
    step: ToolStepRecord,
    defaultExpanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    var expanded by remember(step.id, defaultExpanded) { mutableStateOf(defaultExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "ClaudeToolChevronRotation"
    )
    val isRunning = !step.isCompleted
    val hasDetails = step.argumentsSummary.isNotBlank() || !step.detail.isNullOrBlank()
    val traceMeta = remember(step.toolName, step.title) { resolveAgentTraceMeta(step) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (isRunning) Color(0xFFCBD5E1) else Color(0xFFE5E7EB)
        ),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(200))
            .testTag("ai_claude_tool_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .let {
                        if (hasDetails) it.clickable { expanded = !expanded } else it
                    }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("ai_claude_tool_toggle")
            ) {
                Box(
                    modifier = Modifier.size(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.6.dp,
                            color = Color(0xFF475569)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.ai_tool_completed_icon),
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = traceMeta.icon,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(13.dp)
                )

                Spacer(modifier = Modifier.width(5.dp))

                Text(
                    text = stringResource(traceMeta.verbRes),
                    color = Color(0xFF0F172A),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = step.title,
                    color = if (isRunning) Color(0xFF0F172A) else Color(0xFF475569),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (hasDetails) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = step.title,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(visible = expanded && hasDetails) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = Color(0xFFF1F5F9)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFAFAFB))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        if (step.argumentsSummary.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.ai_tool_query_filter, step.argumentsSummary),
                                color = Color(0xFF64748B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val detailText = if (isRunning) {
                            stringResource(R.string.ai_tool_status_working)
                        } else {
                            step.detail.orEmpty()
                        }
                        if (detailText.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "└",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = detailText,
                                    color = if (isRunning) Color(0xFF64748B) else Color(0xFF334155),
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ToolCallActivityCard(
    steps: List<ToolStepRecord>,
    status: AssistantStatus,
    isFinished: Boolean,
    modifier: Modifier = Modifier
) {
    if (isFinished && steps.isEmpty()) return

    var expanded by remember(isFinished) { mutableStateOf(!isFinished) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "ToolCardChevronRotation"
    )

    val hasRunningStep = !isFinished && steps.any { !it.isCompleted }
    val completedCount = steps.count { it.isCompleted }
    val plannedTotal = (steps.firstOrNull { it.totalSteps > 0 }?.totalSteps ?: steps.size).coerceAtLeast(steps.size)

    val headerLabel = when {
        hasRunningStep -> stringResource(
            R.string.ai_tool_card_running,
            minOf(completedCount + 1, maxOf(1, plannedTotal)),
            maxOf(1, plannedTotal)
        )
        !isFinished && status is AssistantStatus.Streaming -> stringResource(R.string.ai_status_streaming)
        !isFinished && steps.isEmpty() -> stringResource(R.string.ai_status_thinking)
        !isFinished && status is AssistantStatus.Thinking -> stringResource(R.string.ai_status_thinking)
        else -> stringResource(R.string.ai_steps_completed_summary, steps.size)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasRunningStep) Color(0xFFCBD5E1) else Color(0xFFE5E7EB)
        ),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(220))
            .testTag("ai_tool_activity_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .let {
                        if (steps.isNotEmpty()) {
                            it.clickable {
                                val nextExpanded = !expanded
                                expanded = nextExpanded
                                PiggyAnalytics.trackAiChatAction(
                                    "tool_card_toggled",
                                    mapOf("expanded" to nextExpanded, "step_count" to steps.size)
                                )
                            }
                        } else {
                            it
                        }
                    }
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("ai_tool_activity_toggle")
            ) {
                if (hasRunningStep || (!isFinished && status is AssistantStatus.Thinking)) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp,
                        color = Color(0xFF475569)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                AnimatedContent(
                    targetState = headerLabel,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 4 })
                            .togetherWith(fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 4 })
                    },
                    label = "ToolCardHeaderLabel",
                    modifier = Modifier.weight(1f)
                ) { currentTitle ->
                    Text(
                        text = currentTitle,
                        color = if (hasRunningStep) Color(0xFF0F172A) else Color(0xFF475569),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (steps.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = headerLabel,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(visible = expanded && steps.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = Color(0xFFF1F5F9)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFAFAFB))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("ai_steps_taken_list")
                    ) {
                        steps.forEach { step ->
                            ToolStepTimelineRow(step = step)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolStepTimelineRow(step: ToolStepRecord) {
    val traceMeta = remember(step.toolName, step.title) { resolveAgentTraceMeta(step) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier.size(15.dp),
                contentAlignment = Alignment.Center
            ) {
                if (step.isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(13.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.5.dp,
                        color = Color(0xFF475569)
                    )
                }
            }

            Spacer(modifier = Modifier.width(7.dp))

            Icon(
                imageVector = traceMeta.icon,
                contentDescription = null,
                tint = Color(0xFF64748B),
                modifier = Modifier.size(12.dp)
            )

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = stringResource(traceMeta.verbRes),
                color = Color(0xFF0F172A),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = step.title,
                color = Color(0xFF334155),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        val showSubBox = !step.isCompleted || !step.detail.isNullOrBlank()
        AnimatedVisibility(visible = showSubBox) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 7.dp, top = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(Color(0xFFCBD5E1))
                )

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (step.isCompleted) {
                                step.detail.orEmpty()
                            } else {
                                stringResource(R.string.ai_tool_status_working)
                            },
                            color = if (step.isCompleted) Color(0xFF475569) else Color(0xFF64748B),
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveAssistantStreamingItem(
    uiState: ChatUiState,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("ai_live_streaming_item")
    ) {
        if (uiState.liveTimeline.isNotEmpty()) {
            uiState.liveTimeline.forEach { segment ->
                when (segment) {
                    is ChatTimelineItem.Text -> {
                        if (segment.content.isNotBlank()) {
                            SelectionContainer {
                                FormattedMarkdownText(segment.content)
                            }
                        }
                    }
                    is ChatTimelineItem.Tool -> {
                        ClaudeToolStepCard(
                            step = segment.step,
                            defaultExpanded = !segment.step.isCompleted
                        )
                    }
                }
            }
        } else if (uiState.streamingText.isNotBlank()) {
            SelectionContainer {
                FormattedMarkdownText(uiState.streamingText)
            }
        }

        if (uiState.status is AssistantStatus.Thinking) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                modifier = Modifier.testTag("ai_claude_thinking_row")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp,
                        color = Color(0xFF475569)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.toolSteps.isNotEmpty()) {
                            stringResource(R.string.ai_tool_preparing_answer)
                        } else {
                            stringResource(R.string.ai_status_thinking)
                        },
                        color = Color(0xFF475569),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

data class CategoryPillData(
    val icon: String,
    @StringRes val label: Int,
    @StringRes val query: Int
)

data class WhatIfScenarioPreset(
    val icon: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val queryRes: Int
)

@Composable
fun EmptyChatState(
    userName: String = "",
    isLimitReached: Boolean = false,
    onSuggestionClick: (String) -> Unit
) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
    }

    val dayOfYear = remember { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR) }
    val templates = listOf(
        Pair(R.string.ai_phrase_mic_yours, "."),
        Pair(R.string.ai_phrase_up_to_you, "."),
        Pair(R.string.ai_phrase_grow_wealth, "?"),
        Pair(R.string.ai_phrase_master_numbers, "?"),
        Pair(R.string.ai_phrase_financial_mind, "?"),
        Pair(R.string.ai_phrase_optimize_spending, "."),
        Pair(R.string.ai_phrase_money_copilot, ".")
    )
    val selectedTemplate = templates[dayOfYear % templates.size]
    val phrasePrefix = stringResource(selectedTemplate.first)
    val phraseSuffix = selectedTemplate.second
    val displayName = if (userName.isNotBlank()) userName.trim() else stringResource(R.string.ai_default_name)

    val annotatedPhrase = buildAnnotatedString {
        append(phrasePrefix)
        withStyle(
            style = SpanStyle(
                color = Color(0xFFDB2777),
                fontWeight = FontWeight.ExtraBold
            )
        ) {
            append(displayName)
        }
        if (phraseSuffix.isNotEmpty()) {
            append(phraseSuffix)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { it / 4 },
        exit = fadeOut()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Real app logo
            Image(
                painter = painterResource(id = R.drawable.img_app_logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .size(74.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Rotating catchy daily phrase with highlighted pink username and ?/. suffix
            Text(
                text = annotatedPhrase,
                color = AiTextPrimary,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .testTag("ai_welcome_headline")
            )

            if (!isLimitReached) {
                Spacer(modifier = Modifier.height(24.dp))

                // Row 1 Infinite Looping Slider
                val row1Pills = remember {
                    listOf(
                        CategoryPillData("🎯", R.string.ai_sugg_savings, R.string.ai_query_savings),
                        CategoryPillData("💡", R.string.ai_sugg_audit, R.string.ai_query_audit),
                        CategoryPillData("👑", R.string.ai_sugg_runway, R.string.ai_query_runway),
                        CategoryPillData("📈", R.string.ai_sugg_cash_flow, R.string.ai_query_cash_flow)
                    )
                }
                InfinitePillRow(pills = row1Pills, initialOffset = 1000, scrollSpeed = 0.9f, onSuggestionClick = onSuggestionClick)

                Spacer(modifier = Modifier.height(10.dp))

                // Row 2 Infinite Looping Slider
                val row2Pills = remember {
                    listOf(
                        CategoryPillData("⚡", R.string.ai_sugg_optimize, R.string.ai_query_optimize),
                        CategoryPillData("📊", R.string.ai_sugg_forecast, R.string.ai_query_forecast),
                        CategoryPillData("💳", R.string.ai_sugg_loans, R.string.ai_query_loans),
                        CategoryPillData("✨", R.string.ai_sugg_streaks, R.string.ai_query_streaks),
                        CategoryPillData("🏦", R.string.ai_sugg_balances, R.string.ai_query_balances)
                    )
                }
                InfinitePillRow(pills = row2Pills, initialOffset = 3000, scrollSpeed = 0.7f, onSuggestionClick = onSuggestionClick)

                Spacer(modifier = Modifier.height(18.dp))

                // Row 3 (Distinct Editorial Cards): "WHAT WOULD HAPPEN IF…" Stress-Test & Scenario Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_what_if_row_section")
                ) {
                    Text(
                        text = stringResource(R.string.ai_what_if_section_title),
                        color = AiPiggyPinkDark,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val scenarios = remember {
                        listOf(
                            WhatIfScenarioPreset("🛡️", R.string.ai_whatif_layoff_title, R.string.ai_whatif_layoff_sub, R.string.ai_whatif_layoff_query),
                            WhatIfScenarioPreset("⏳", R.string.ai_whatif_loan_title, R.string.ai_whatif_loan_sub, R.string.ai_whatif_loan_query),
                            WhatIfScenarioPreset("✂️", R.string.ai_whatif_cut_title, R.string.ai_whatif_cut_sub, R.string.ai_whatif_cut_query),
                            WhatIfScenarioPreset("🔥", R.string.ai_whatif_streak_title, R.string.ai_whatif_streak_sub, R.string.ai_whatif_streak_query)
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(scenarios) { idx, item ->
                            val titleTxt = stringResource(item.titleRes)
                            val subTxt = stringResource(item.subtitleRes)
                            val queryTxt = stringResource(item.queryRes)
                            Surface(
                                onClick = {
                                    PiggyAnalytics.trackAiChatAction(
                                        "what_if_preset_clicked",
                                        mapOf("preset_index" to idx)
                                    )
                                    onSuggestionClick(queryTxt)
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Transparent,
                                border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
                                modifier = Modifier
                                    .width(166.dp)
                                    .defaultMinSize(minHeight = 78.dp)
                                    .testTag("ai_what_if_card_$idx")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color(0xFFFFF5F7),
                                                    Color(0xFFF8FAFC)
                                                )
                                            )
                                        )
                                        .padding(horizontal = 12.dp, vertical = 11.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(text = item.icon, fontSize = 14.sp)
                                            Text(
                                                text = titleTxt,
                                                color = AiTextPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = subTxt,
                                            color = AiTextSecondary,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfinitePillRow(
    pills: List<CategoryPillData>,
    initialOffset: Int,
    scrollSpeed: Float,
    onSuggestionClick: (String) -> Unit
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialOffset)

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(16)
            listState.scrollBy(scrollSpeed)
        }
    }

    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(
            count = Int.MAX_VALUE,
            itemContent = { index ->
                val pillIndex = index % pills.size
                val pill = pills[pillIndex]
                val labelText = stringResource(pill.label)
                val queryText = stringResource(pill.query)
                CategoryPill(icon = pill.icon, label = labelText) {
                    PiggyAnalytics.trackAiChatAction(
                        "suggestion_pill_clicked",
                        mapOf("pill_index" to pillIndex, "initial_offset" to initialOffset)
                    )
                    onSuggestionClick(queryText)
                }
            }
        )
    }
}

@Composable
fun CategoryPill(
    icon: String,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = icon, fontSize = 13.sp)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = AiTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

sealed class NextStep {
    data class Raw(val text: String) : NextStep()
    data class Resource(@StringRes val resId: Int) : NextStep()
}

data class ProcessedResponse(
    val mainText: String,
    val nextSteps: List<NextStep>
)

fun parseResponseTextAndNextSteps(rawText: String): ProcessedResponse {
    var text = com.oryno.piggy_ledger.ai.AiSanitizer.sanitizeThinking(rawText)
    
    // Service notice cards should not present unrelated finance CTA suggestions
    if (text.startsWith("# ⚠️") || text.startsWith("# ⏳")) {
        return ProcessedResponse(mainText = text, nextSteps = emptyList())
    }

    if (text.contains("Knowledge Hub Analysis", ignoreCase = true)) {
        val lines = text.split("\n").filterNot { line ->
            val trimmed = line.trim()
            trimmed.contains("Knowledge Hub Analysis", ignoreCase = true) ||
                    (trimmed.startsWith(">") && (trimmed.contains("Analysis", ignoreCase = true) || trimmed.contains("Mapped request", ignoreCase = true)))
        }
        text = lines.joinToString("\n").trim()
    }

    val nextStepHeaderRegex = Regex("""(?i)(###?\s*(next[_\s]*steps?|suggested[_\s]*next[_\s]*steps?|actionable[_\s]*next[_\s]*steps?|recommended[_\s]*next[_\s]*steps?|recommendations|follow-up\s*questions|related\s*questions|suggested\s*questions|what\s*to\s*ask\s*next|الخطوات\s*التالية|خطوات\s*مقترحة|أسئلة\s*مقترحة|أسئلة\s*متابعة)|(next[_\s]*steps?|suggested[_\s]*next[_\s]*steps?|actionable[_\s]*next[_\s]*steps?|الخطوات\s*التالية|خطوات\s*مقترحة):)""")
    
    val match = nextStepHeaderRegex.find(text)
    if (match != null) {
        val mainTextPart = text.substring(0, match.range.first).trim()
        val stepsPart = text.substring(match.range.last + 1).trim()
        
        val nextStepsList = mutableListOf<NextStep>()
        val lines = stepsPart.split("\n")
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.startsWith("•") || trimmed.matches(Regex("""^\d+\..*"""))) {
                val cleanStep = trimmed.replaceFirst(Regex("""^([-*•]|\d+\.)\s*"""), "").replace("**", "").trim()
                if (cleanStep.isNotBlank()) {
                    nextStepsList.add(NextStep.Raw(cleanStep))
                }
            } else if (trimmed.isNotBlank() && !trimmed.startsWith("#")) {
                val cleanStep = trimmed.replace("**", "").trim()
                if (cleanStep.isNotBlank() && nextStepsList.size < 2) {
                    nextStepsList.add(NextStep.Raw(cleanStep))
                }
            }
        }
        
        if (nextStepsList.isNotEmpty()) {
            return ProcessedResponse(
                mainText = if (mainTextPart.isNotBlank()) mainTextPart else text,
                nextSteps = nextStepsList.take(2)
            )
        }
    }

    // Do not inject synthetic follow-up CTA pills after responses so replies stay brief & clean
    return ProcessedResponse(mainText = text, nextSteps = emptyList())
}

/**
 * Chat Message Item with Pill-shaped User Bubble and Clean Gemini Layout
 */
@Composable
fun ChatMessageItem(
    message: AiChatMessage,
    shouldStream: Boolean,
    isLimitReached: Boolean = false,
    onAnimationComplete: () -> Unit,
    onCtaClick: (String) -> Unit,
    onTtsClick: (String, String) -> Unit = { _, _ -> },
    isSpeaking: Boolean = false,
    onNavigateToPaywall: () -> Unit = {}
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var isCopied by remember { mutableStateOf(false) }

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(1500)
            isCopied = false
        }
    }

    if (message.role == "user") {
        // Right-aligned crisp white speech bubble matching Dot aesthetic
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    PiggyAnalytics.trackAiChatAction("copy_question")
                    clipboardManager.setText(AnnotatedString(message.content))
                    Toast.makeText(context, context.getString(R.string.question_copied_to_clipboard), Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .testTag("ai_copy_question_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(R.string.ai_copy_question),
                    tint = AiTextSecondary.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            SelectionContainer {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 6.dp
                    ),
                    color = AiUserBubbleColor,
                    border = BorderStroke(1.dp, Color(0xFFEAE7E1)),
                    shadowElevation = 0.5.dp,
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                ) {
                    Text(
                        text = message.content,
                        color = AiUserBubbleTextColor,
                        fontSize = 15.5.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                            .piggyReplayMask()
                    )
                }
            }
        }
    } else {
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true; classDiscriminator = "type" } }
        val decodedResponse: SovereignAiResponse? = remember(message.content) {
            try {
                json.decodeFromString<SovereignAiResponse>(message.content)
            } catch (e: Exception) {
                null
            }
        }

        val isConnectionError = decodedResponse?.currentArchetype == "CONNECTION_ERROR" ||
            decodedResponse?.uiBlocks?.any {
                it is UiBlock.ConnectionErrorBlock ||
                    (it is UiBlock.ActionBannerBlock && (
                        it.title?.contains("Connection", ignoreCase = true) == true ||
                            it.title?.contains("اتصال", ignoreCase = true) == true ||
                            it.message.contains("Connection", ignoreCase = true) ||
                            it.message.contains("اتصال", ignoreCase = true) ||
                            it.message.contains("network", ignoreCase = true) ||
                            it.actionPayload.contains("Retry", ignoreCase = true) ||
                            it.actionPayload.contains("المحاولة", ignoreCase = true)
                        ))
            } == true

        if (isConnectionError) {
            val errorBlock = decodedResponse?.uiBlocks?.firstOrNull {
                it is UiBlock.ConnectionErrorBlock || it is UiBlock.ActionBannerBlock
            }
            val title = when (errorBlock) {
                is UiBlock.ConnectionErrorBlock -> errorBlock.title
                is UiBlock.ActionBannerBlock -> errorBlock.title ?: stringResource(R.string.ai_connection_issue_title)
                else -> stringResource(R.string.ai_connection_issue_title)
            }
            val desc = when (errorBlock) {
                is UiBlock.ConnectionErrorBlock -> errorBlock.message
                is UiBlock.ActionBannerBlock -> errorBlock.message
                else -> stringResource(R.string.ai_connection_issue_desc)
            }
            val action = when (errorBlock) {
                is UiBlock.ConnectionErrorBlock -> errorBlock.actionPayload
                is UiBlock.ActionBannerBlock -> errorBlock.actionPayload.ifBlank { stringResource(R.string.ai_retry) }
                else -> stringResource(R.string.ai_retry)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                ConnectionErrorCard(
                    title = title,
                    message = desc,
                    actionText = action,
                    onRetryClick = { onCtaClick("RETRY_LAST") }
                )
            }
        } else {
            // Unified, Clean Editorial Serif Assistant Response (no tool-calling buttons once completed)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                val rawRationale = com.oryno.piggy_ledger.ai.AiSanitizer.sanitizeThinking(
                    decodedResponse?.archetypeRationale ?: message.content
                )
                val processedResponse = remember(rawRationale) {
                    parseResponseTextAndNextSteps(rawRationale)
                }
                val mainAnswerText = processedResponse.mainText
                val nextStepsList = processedResponse.nextSteps

                var charCount by remember(message.id, mainAnswerText, shouldStream) {
                    mutableStateOf(if (shouldStream) 0 else mainAnswerText.length)
                }

                LaunchedEffect(message.id, shouldStream, mainAnswerText) {
                    if (shouldStream && charCount < mainAnswerText.length) {
                        val totalLength = mainAnswerText.length
                        val chunkStep = maxOf(12, totalLength / 18)
                        while (charCount < totalLength) {
                            delay(16)
                            charCount = minOf(charCount + chunkStep, totalLength)
                        }
                        onAnimationComplete()
                    } else {
                        charCount = mainAnswerText.length
                    }
                }

                val displayedText = remember(mainAnswerText, charCount) {
                    mainAnswerText.take(charCount)
                }

                SelectionContainer(
                    modifier = if (charCount < mainAnswerText.length) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            charCount = mainAnswerText.length
                            onAnimationComplete()
                        }
                    } else {
                        Modifier
                    }
                ) {
                    Column {
                        if (displayedText.isNotBlank()) {
                            FormattedMarkdownText(displayedText)
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        // Render AI UI Blocks — every component is collapsible and expandable
                        val uiBlocks = decodedResponse?.uiBlocks.orEmpty()
                        if (uiBlocks.isNotEmpty()) {
                            val blockExpandedMap = remember(message.id) { mutableStateMapOf<Int, Boolean>() }
                            val collapsibleIndices = remember(uiBlocks) {
                                uiBlocks.mapIndexedNotNull { idx, b ->
                                    if (b is UiBlock.ConnectionErrorBlock) null else idx
                                }
                            }
                            if (collapsibleIndices.size >= 2) {
                                val allCollapsed = collapsibleIndices.all { idx ->
                                    blockExpandedMap[idx] == false
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Surface(
                                        onClick = {
                                            val targetExpanded = allCollapsed
                                            PiggyAnalytics.trackAiChatAction(
                                                "blocks_toggle_all",
                                                mapOf("expanded" to targetExpanded, "block_count" to collapsibleIndices.size)
                                            )
                                            collapsibleIndices.forEach { idx ->
                                                blockExpandedMap[idx] = targetExpanded
                                            }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFFF3F0EA),
                                        border = BorderStroke(1.dp, AiLightBorder),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .testTag("ai_blocks_toggle_all")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (allCollapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                                contentDescription = null,
                                                tint = AiTextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (allCollapsed) {
                                                    stringResource(R.string.ai_expand_all)
                                                } else {
                                                    stringResource(R.string.ai_collapse_all)
                                                },
                                                color = AiTextPrimary,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = FontFamily.Default
                                            )
                                        }
                                    }
                                }
                            }

                            uiBlocks.forEachIndexed { index, block ->
                                if (block is UiBlock.ConnectionErrorBlock) {
                                    ConnectionErrorCard(
                                        title = block.title,
                                        message = block.message,
                                        actionText = block.actionPayload,
                                        onRetryClick = { onCtaClick("RETRY_LAST") }
                                    )
                                } else {
                                    val meta = resolveAiBlockHeaderMeta(block, index)
                                    val isExpanded = blockExpandedMap[index] ?: true
                                    AiCollapsibleComponentCard(
                                        title = meta.title,
                                        summary = meta.summary,
                                        icon = meta.icon,
                                        accentColor = meta.accentColor,
                                        expanded = isExpanded,
                                        onToggle = {
                                            val nextExpanded = !isExpanded
                                            PiggyAnalytics.trackAiChatAction(
                                                "block_card_toggled",
                                                mapOf("block_type" to meta.key, "expanded" to nextExpanded)
                                            )
                                            blockExpandedMap[index] = nextExpanded
                                        },
                                        testTagKey = "${message.id}_block_${meta.key}",
                                        maskSummary = meta.maskSummary
                                    ) {
                                        when (block) {
                                            is UiBlock.KpiCardBlock -> KpiCard(block)
                                            is UiBlock.StreakStatusBlock -> StreakStatus(block)
                                            is UiBlock.MetricGridBlock -> MetricGrid(block)
                                            is UiBlock.InteractiveChartBlock -> InteractiveChart(block)
                                            is UiBlock.ReflectivePollBlock -> ReflectivePoll(block)
                                            is UiBlock.LedgerItemBlock -> LedgerItem(block)
                                            is UiBlock.ConnectionErrorBlock -> Unit
                                            is UiBlock.ActionBannerBlock -> ActionBanner(
                                                block = block,
                                                onUpgradeClick = onNavigateToPaywall,
                                                onRetryClick = { onCtaClick("RETRY_LAST") }
                                            )
                                            is UiBlock.HighlightTextBlock -> HighlightedText(block)
                                            is UiBlock.GroupBlock -> GroupBlockRenderer(block)
                                            is UiBlock.TransactionsTableBlock -> TransactionsTableCard(block)
                                            is UiBlock.LoanContactsBlock -> LoanContactsCard(block)
                                            is UiBlock.GoalHivesBlock -> GoalHivesCard(block)
                                            is UiBlock.InsightsChartBlock -> InsightsChartCard(block)
                                            is UiBlock.AccountLeaderboardBlock -> AccountLeaderboardCard(block)
                                            is UiBlock.ScenarioForecastBlock -> ScenarioForecastCard(block)
                                            is UiBlock.StreakHeroBlock -> StreakHeroCard(block)
                                            is UiBlock.StreakCalendarBlock -> StreakCalendarCard(block)
                                            is UiBlock.InvestmentsTableBlock -> InvestmentsTableCard(block)
                                            is UiBlock.CommodityLiveChartBlock -> CommodityLivePurityChartCard(block)
                                            is UiBlock.SubscriptionCardsBlock -> SubscriptionCardsBlockView(block)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }

                // Bottom Copy action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            PiggyAnalytics.trackAiChatAction("copy_response")
                            val textToCopy = mainAnswerText.ifBlank { message.content }
                            clipboardManager.setText(AnnotatedString(textToCopy))
                            isCopied = true
                            Toast.makeText(context, context.getString(R.string.copied_to_clipboard), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .testTag("ai_copy_response_button")
                    ) {
                        Icon(
                            painter = if (isCopied) painterResource(id = R.drawable.ic_chat_check) else androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Default.ContentCopy),
                            contentDescription = stringResource(R.string.ai_copy_response),
                            tint = if (isCopied) Color(0xFF10B981) else AiTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Render Next Steps only if the AI response explicitly provided next steps
                if (!isLimitReached && nextStepsList.isNotEmpty() && charCount >= mainAnswerText.length) {
                    Spacer(modifier = Modifier.height(8.dp))
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isSmallScreen = maxWidth < 360.dp
                        val suggestionFontSize = if (isSmallScreen) 11.5.sp else 13.sp
                        val suggestionLineHeight = if (isSmallScreen) 16.sp else 18.sp
                        val horizontalPadding = if (isSmallScreen) 10.dp else 14.dp
                        val verticalPadding = if (isSmallScreen) 7.dp else 9.dp
                        val iconSize = if (isSmallScreen) 12.dp else 14.dp

                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            nextStepsList.take(2).forEach { step ->
                                val stepText = when (step) {
                                    is NextStep.Raw -> step.text
                                    is NextStep.Resource -> stringResource(step.resId)
                                }
                                Surface(
                                    onClick = {
                                        PiggyAnalytics.trackAiChatAction("next_step_clicked")
                                        onCtaClick(stepText)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFF3F1EC),
                                    border = BorderStroke(1.dp, Color(0xFFE6E2DC)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stepText,
                                            color = AiTextPrimary,
                                            fontSize = suggestionFontSize,
                                            lineHeight = suggestionLineHeight,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = AiGeminiBlue,
                                            modifier = Modifier.size(iconSize)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FormattedMarkdownText(text: String) {
    val blocks = remember(text) { parseMarkdownBlocks(text) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val baseTypography = MaterialTheme.typography
    val editorialTypography = remember(baseTypography) {
        baseTypography.copy(
            headlineLarge = baseTypography.headlineLarge.copy(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1A1917)
            ),
            headlineMedium = baseTypography.headlineMedium.copy(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                lineHeight = 28.sp,
                color = Color(0xFF1A1917)
            ),
            headlineSmall = baseTypography.headlineSmall.copy(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                lineHeight = 25.sp,
                color = Color(0xFF1A1917)
            ),
            titleLarge = baseTypography.titleLarge.copy(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1A1917)
            ),
            titleMedium = baseTypography.titleMedium.copy(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1A1917)
            ),
            bodyLarge = baseTypography.bodyLarge.copy(
                fontFamily = FontFamily.Default,
                fontSize = 16.5.sp,
                lineHeight = 25.5.sp,
                color = Color(0xFF1F1E1C)
            ),
            bodyMedium = baseTypography.bodyMedium.copy(
                fontFamily = FontFamily.Default,
                fontSize = 16.sp,
                lineHeight = 25.sp,
                color = Color(0xFF1F1E1C)
            )
        )
    }

    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = editorialTypography
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blocks.forEachIndexed { index, block ->
                when (block) {
                    is MarkdownBlock.CodeBlock -> {
                        val langTitle = block.language.uppercase().ifBlank { stringResource(R.string.ai_comp_code_snippet) }
                        AiCollapsibleComponentCard(
                            title = langTitle,
                            summary = null,
                            icon = UiMarkdownCodeIcon,
                            accentColor = Color(0xFF1A73E8),
                            defaultExpanded = true,
                            testTagKey = "md_code_$index"
                        ) {
                            RenderCodeBlock(
                                language = block.language,
                                code = block.code,
                                onCopy = {
                                    clipboardManager.setText(AnnotatedString(block.code))
                                    Toast.makeText(context, context.getString(R.string.code_copied_to_clipboard), Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                    is MarkdownBlock.CustomProgress -> {
                        val pct = if (block.max > 0f) ((block.value / block.max) * 100).toInt().coerceIn(0, 100) else 0
                        AiCollapsibleComponentCard(
                            title = block.title.ifBlank { stringResource(R.string.ai_comp_progress) },
                            summary = "$pct%",
                            icon = UiMarkdownProgressIcon,
                            accentColor = AiGeminiBlue,
                            defaultExpanded = true,
                            testTagKey = "md_progress_$index"
                        ) {
                            RenderProgressCard(block)
                        }
                    }
                    is MarkdownBlock.CustomSteps -> {
                        AiCollapsibleComponentCard(
                            title = block.title.ifBlank { stringResource(R.string.ai_comp_steps) },
                            summary = block.steps.size.takeIf { it > 0 }?.toString(),
                            icon = UiMarkdownStepsIcon,
                            accentColor = Color(0xFF059669),
                            defaultExpanded = true,
                            testTagKey = "md_steps_$index"
                        ) {
                            RenderStepsCard(block)
                        }
                    }
                    is MarkdownBlock.CustomStat -> {
                        AiCollapsibleComponentCard(
                            title = block.title.ifBlank { stringResource(R.string.ai_comp_stat) },
                            summary = block.mainValue.ifBlank { null },
                            icon = UiMarkdownStatIcon,
                            accentColor = Color(0xFF0F172A),
                            defaultExpanded = true,
                            testTagKey = "md_stat_$index",
                            maskSummary = true
                        ) {
                            RenderStatCard(block)
                        }
                    }
                    is MarkdownBlock.Header -> {
                        val isWarning = block.text.contains("No connection", ignoreCase = true) ||
                            block.text.contains("Connection lost", ignoreCase = true) ||
                            block.text.contains("⚠️", ignoreCase = true)
                        if (isWarning) {
                            Surface(
                                color = Color(0xFFFEF2F2),
                                border = BorderStroke(1.5.dp, Color(0xFFFCA5A5)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = block.text,
                                        color = Color(0xFFDC2626),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = (-0.5).sp
                                    )
                                }
                            }
                        } else if (block.level == 1) {
                            // Editorial Hero H1 headline for primary financial totals (e.g., # 7,000 EGP)
                            Text(
                                text = parseAnnotatedString(block.text),
                                color = Color(0xFF1A1917),
                                fontSize = responsiveTextSize(31f, block.text, minSp = 22f),
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Default,
                                letterSpacing = (-0.6).sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(top = 2.dp, bottom = 2.dp)
                                    .piggyReplayMask()
                            )
                        } else {
                            Markdown(
                                content = "#".repeat(block.level) + " " + block.text,
                                modifier = Modifier.fillMaxWidth(),
                                colors = markdownColor(
                                    text = AiTextPrimary,
                                    codeText = Color(0xFF1F1E1C),
                                    inlineCodeText = AiGeminiBlue,
                                    inlineCodeBackground = Color(0xFFF1EFEA),
                                    dividerColor = Color(0xFFE6E2DC)
                                )
                            )
                        }
                    }
                    is MarkdownBlock.Callout -> {
                        AiCollapsibleComponentCard(
                            title = stringResource(R.string.ai_comp_note),
                            summary = null,
                            icon = UiMarkdownNoteIcon,
                            accentColor = Color(0xFF6B6862),
                            defaultExpanded = true,
                            testTagKey = "md_callout_$index"
                        ) {
                            StandardQuoteBlock(block.text)
                        }
                    }
                    is MarkdownBlock.HorizontalRule -> {
                        HorizontalDivider(
                            color = Color(0xFFE6E2DC),
                            thickness = 1.dp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    is MarkdownBlock.Table -> {
                        AiCollapsibleComponentCard(
                            title = stringResource(R.string.ai_comp_markdown_table),
                            summary = stringResource(R.string.ai_table_entries_count, block.rows.size),
                            icon = UiMarkdownTableIcon,
                            accentColor = Color(0xFF1F1E1C),
                            defaultExpanded = true,
                            testTagKey = "md_table_$index"
                        ) {
                            RenderMarkdownTable(block.headers, block.rows)
                        }
                    }
                    is MarkdownBlock.StandardMarkdown -> {
                        Markdown(
                            content = block.rawMarkdown,
                            modifier = Modifier
                                .fillMaxWidth()
                                .piggyReplayMask(),
                            colors = markdownColor(
                                text = AiTextPrimary,
                                codeText = Color(0xFF1F1E1C),
                                inlineCodeText = AiGeminiBlue,
                                inlineCodeBackground = Color(0xFFF1EFEA),
                                dividerColor = Color(0xFFE6E2DC)
                            )
                        )
                    }
                    is MarkdownBlock.Paragraph -> {
                        Markdown(
                            content = block.text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .piggyReplayMask(),
                            colors = markdownColor(
                                text = AiTextPrimary,
                                codeText = Color(0xFF1F1E1C),
                                inlineCodeText = AiGeminiBlue,
                                inlineCodeBackground = Color(0xFFF1EFEA),
                                dividerColor = Color(0xFFE6E2DC)
                            )
                        )
                    }
                    is MarkdownBlock.BulletItem -> {
                        Markdown(
                            content = "- " + block.text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .piggyReplayMask(),
                            colors = markdownColor(
                                text = AiTextPrimary,
                                codeText = Color(0xFF1F1E1C),
                                inlineCodeText = AiGeminiBlue,
                                inlineCodeBackground = Color(0xFFF1EFEA),
                                dividerColor = Color(0xFFE6E2DC)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RenderCodeBlock(
    language: String,
    code: String,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E293B),
        border = BorderStroke(1.dp, Color(0xFF334155)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0xFF1E3A8A),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = language.uppercase(),
                        color = Color(0xFF93C5FD),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    onClick = onCopy,
                    color = Color(0xFF334155),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.ai_copy),
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.ai_copy),
                            color = Color(0xFFF8FAFC),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF334155), thickness = 1.dp)

            // Code Content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Text(
                    text = code,
                    color = Color(0xFFF1F5F9),
                    fontSize = 12.5.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
fun RenderProgressCard(block: MarkdownBlock.CustomProgress) {
    val pct = if (block.max > 0f) ((block.value / block.max) * 100).toInt().coerceIn(0, 100) else 0
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = block.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = AiTextPrimary
                )
                Text(
                    text = "$pct%",
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = AiGeminiBlue
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (block.value / block.max.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = AiGeminiBlue,
                trackColor = Color(0xFFE2E8F0)
            )
        }
    }
}

@Composable
fun RenderStepsCard(block: MarkdownBlock.CustomSteps) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF0FDF4),
        border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (block.title.isNotBlank()) {
                Text(
                    text = block.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF166534),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            block.steps.forEachIndexed { idx, stepText ->
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color(0xFF22C55E), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stepText,
                        color = Color(0xFF14532D),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun RenderStatCard(block: MarkdownBlock.CustomStat) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = block.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF475569)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = block.mainValue,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = Color(0xFF0F172A),
                modifier = Modifier.piggyReplayMask()
            )
            if (!block.subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = block.subtitle,
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    modifier = Modifier.piggyReplayMask()
                )
            }
        }
    }
}

@Composable
fun StandardQuoteBlock(quoteText: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF3F4F6),
        border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .background(Color(0xFF6B7280), RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = parseAnnotatedString(quoteText),
                color = Color(0xFF374151),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.piggyReplayMask()
            )
        }
    }
}

@Composable
fun RenderMarkdownTable(headers: List<String>, rows: List<List<String>>) {
    SwipeableLedgerTable(
        title = null,
        headers = headers,
        rows = rows,
        expenseRows = null
    )
}

@Composable
fun TransactionsTableCard(block: UiBlock.TransactionsTableBlock) {
    val defaultHeaders = listOf(
        stringResource(R.string.ai_table_col_amount),
        stringResource(R.string.ai_table_col_account),
        stringResource(R.string.ai_table_col_category),
        stringResource(R.string.ai_table_col_date)
    )
    val resolvedHeaders = if (block.headers.size >= 4) block.headers else defaultHeaders
    val tableRows = remember(block.rows) {
        block.rows.map { row ->
            listOf(row.amount, row.account, row.category, row.date)
        }
    }
    val expenseFlags = remember(block.rows) {
        block.rows.map { it.isExpense }
    }
    SwipeableLedgerTable(
        title = block.title.ifBlank { stringResource(R.string.ai_table_ledger_title) },
        headers = resolvedHeaders,
        rows = tableRows,
        expenseRows = expenseFlags
    )
}

@Composable
fun SwipeableLedgerTable(
    title: String?,
    headers: List<String>,
    rows: List<List<String>>,
    expenseRows: List<Boolean>? = null
) {
    if (headers.isEmpty()) return

    val hScrollState = rememberScrollState()
    val pageSize = 6
    var currentPage by remember(rows) { mutableIntStateOf(0) }
    var showAllRows by remember(rows) { mutableStateOf(false) }

    val totalPages = ((rows.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = currentPage.coerceIn(0, totalPages - 1)
    val displayedIndices = remember(rows, safePage, showAllRows) {
        if (showAllRows || rows.size <= pageSize) {
            rows.indices.toList()
        } else {
            val from = safePage * pageSize
            val to = minOf(from + pageSize, rows.size)
            (from until to).toList()
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AiLightBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_swipeable_table")
    ) {
        Column {
            // Top bar: Optional title + entries count + horizontal swipe affordance
            val showTopBar = !title.isNullOrBlank() || rows.size > 1 || headers.size >= 3
            if (showTopBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF6F4F0))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                color = AiTextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        if (rows.isNotEmpty()) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, AiLightBorder)
                            ) {
                                Text(
                                    text = stringResource(R.string.ai_table_entries_count, rows.size),
                                    color = AiTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (hScrollState.maxValue > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, AiLightBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = AiGeminiBlue,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.ai_table_swipe_hint),
                                    color = AiGeminiBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = AiLightBorder, thickness = 1.dp)
            }

            // Horizontally swipeable table body
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val containerWidth = maxWidth
                val baseWidths = remember(headers) {
                    headers.mapIndexed { idx, header ->
                        val h = header.lowercase()
                        when {
                            h.contains("amount") || h.contains("مبلغ") || h.contains("قيمة") || idx == 0 -> 118.dp
                            h.contains("date") || h.contains("تاريخ") -> 114.dp
                            h.contains("account") || h.contains("حساب") || h.contains("محفظة") -> 132.dp
                            h.contains("category") || h.contains("فئة") || h.contains("تصنيف") || h.contains("تفاصيل") -> 154.dp
                            else -> 128.dp
                        }
                    }
                }
                val totalDesiredWidth = baseWidths.fold(0.dp) { acc, w -> acc + w }
                val columnWidths = if (totalDesiredWidth < containerWidth && headers.isNotEmpty()) {
                    val extraPerCol = (containerWidth - totalDesiredWidth) / headers.size
                    baseWidths.map { it + extraPerCol }
                } else {
                    baseWidths
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScrollState)
                ) {
                    // Column Headers
                    Row(
                        modifier = Modifier
                            .background(Color(0xFFFAF9F6))
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        headers.forEachIndexed { colIndex, headerText ->
                            Box(
                                modifier = Modifier
                                    .width(columnWidths.getOrElse(colIndex) { 124.dp })
                                    .padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = parseAnnotatedString(headerText),
                                    color = AiTextSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = AiLightBorder, thickness = 1.dp)

                    // Paginated Data Rows
                    displayedIndices.forEachIndexed { visibleIdx, rowIndex ->
                        val rowCells = rows[rowIndex]
                        val bg = if (visibleIdx % 2 == 0) Color.White else Color(0xFFFCFBFA)
                        val isRowExpense = expenseRows?.getOrNull(rowIndex)

                        Row(
                            modifier = Modifier
                                .background(bg)
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            headers.indices.forEach { colIndex ->
                                val cellText = rowCells.getOrNull(colIndex).orEmpty()
                                val trimmedCell = cellText.trim()
                                val looksNegative = isRowExpense == true && colIndex == 0 ||
                                    (trimmedCell.startsWith("-") && trimmedCell.length > 1)
                                val looksPositive = isRowExpense == false && colIndex == 0 ||
                                    (trimmedCell.startsWith("+") && trimmedCell.length > 1)

                                val cellColor = when {
                                    looksNegative -> Color(0xFFE11D48)
                                    looksPositive -> Color(0xFF059E63)
                                    colIndex == 0 -> AiTextPrimary
                                    colIndex == headers.lastIndex -> AiTextSecondary
                                    else -> AiTextPrimary
                                }
                                val cellWeight = when {
                                    looksNegative || looksPositive || colIndex == 0 -> FontWeight.Bold
                                    else -> FontWeight.Medium
                                }

                                Box(
                                    modifier = Modifier
                                        .width(columnWidths.getOrElse(colIndex) { 124.dp })
                                        .padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = parseAnnotatedString(cellText),
                                        color = cellColor,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = cellWeight,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                }
                            }
                        }
                        if (visibleIdx < displayedIndices.lastIndex) {
                            HorizontalDivider(color = Color(0xFFF3F1EC), thickness = 1.dp)
                        }
                    }
                }
            }

            // Pagination footer when table exceeds one page
            if (rows.size > pageSize) {
                HorizontalDivider(color = AiLightBorder, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFAF9F6))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!showAllRows) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (safePage > 0) currentPage = safePage - 1 },
                                enabled = safePage > 0,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.auth_back),
                                    tint = if (safePage > 0) AiTextPrimary else Color(0xFFCBD5E1)
                                )
                            }
                            Text(
                                text = "${safePage + 1} / $totalPages",
                                color = AiTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { if (safePage < totalPages - 1) currentPage = safePage + 1 },
                                enabled = safePage < totalPages - 1,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.auth_btn_next),
                                    tint = if (safePage < totalPages - 1) AiTextPrimary else Color(0xFFCBD5E1)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    TextButton(
                        onClick = { showAllRows = !showAllRows },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = if (showAllRows) {
                                "${safePage + 1} / $totalPages"
                            } else {
                                stringResource(R.string.view_all)
                            },
                            color = AiGeminiBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

sealed class MarkdownBlock {
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
    data class CustomProgress(val title: String, val value: Float, val max: Float) : MarkdownBlock()
    data class CustomSteps(val title: String, val steps: List<String>) : MarkdownBlock()
    data class CustomStat(val title: String, val mainValue: String, val subtitle: String? = null) : MarkdownBlock()
    data class Header(val level: Int, val text: String) : MarkdownBlock()
    data class BulletItem(val text: String) : MarkdownBlock()
    data class Callout(val text: String) : MarkdownBlock()
    data class HorizontalRule(val dummy: Unit = Unit) : MarkdownBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
    data class StandardMarkdown(val rawMarkdown: String) : MarkdownBlock()
}

fun parseMarkdownBlocks(text: String): List<MarkdownBlock> {
    val lines = text.split("\n")
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0
    
    while (i < lines.size) {
        val rawLine = lines[i]
        val line = rawLine.trim()
        
        if (line.isEmpty()) {
            i++
            continue
        }
        
        // Code block check: ```lang ... ```
        if (line.startsWith("```")) {
            val language = line.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size && lines[i].trim().startsWith("```")) {
                i++
            }
            blocks.add(MarkdownBlock.CodeBlock(language.ifBlank { "code" }, codeLines.joinToString("\n")))
            continue
        }

        // :::progress
        if (line.startsWith(":::progress")) {
            i++
            var title = "Progress"
            var value = 0f
            var max = 100f
            while (i < lines.size && !lines[i].trim().startsWith(":::")) {
                val l = lines[i].trim()
                if (l.startsWith("title:")) title = l.removePrefix("title:").trim()
                if (l.startsWith("value:")) value = l.removePrefix("value:").trim().toFloatOrNull() ?: 0f
                if (l.startsWith("max:")) max = l.removePrefix("max:").trim().toFloatOrNull() ?: 100f
                i++
            }
            if (i < lines.size && lines[i].trim().startsWith(":::")) i++
            blocks.add(MarkdownBlock.CustomProgress(title, value, max))
            continue
        }

        // :::steps
        if (line.startsWith(":::steps")) {
            i++
            var title = "Steps"
            val stepItems = mutableListOf<String>()
            while (i < lines.size && !lines[i].trim().startsWith(":::")) {
                val l = lines[i].trim()
                if (l.startsWith("title:")) {
                    title = l.removePrefix("title:").trim()
                } else if (l.isNotBlank()) {
                    val stepText = l.replaceFirst(Regex("""^\d+\.\s*"""), "").removePrefix("-").trim()
                    if (stepText.isNotBlank()) stepItems.add(stepText)
                }
                i++
            }
            if (i < lines.size && lines[i].trim().startsWith(":::")) i++
            blocks.add(MarkdownBlock.CustomSteps(title, stepItems))
            continue
        }
        
        // Table check
        if (line.startsWith("|") && line.endsWith("|") && line.length >= 2) {
            val tableLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith("|") && lines[i].trim().endsWith("|") && lines[i].trim().length >= 2) {
                tableLines.add(lines[i].trim())
                i++
            }
            if (tableLines.isNotEmpty()) {
                val headerRowStr = tableLines[0]
                val headerContent = if (headerRowStr.length >= 2) headerRowStr.substring(1, headerRowStr.length - 1) else ""
                val headers = headerContent
                    .split("|")
                    .map { it.trim() }
                
                val bodyRows = mutableListOf<List<String>>()
                for (rowIndex in 1 until tableLines.size) {
                    val rowStr = tableLines[rowIndex]
                    val contentWithoutPipes = rowStr.replace("|", "").replace("-", "").replace(":", "").trim()
                    if (contentWithoutPipes.isEmpty()) {
                        continue
                    }
                    val rowContent = if (rowStr.length >= 2) rowStr.substring(1, rowStr.length - 1) else ""
                    val cleanCells = rowContent
                        .split("|")
                        .map { it.trim() }
                    bodyRows.add(cleanCells)
                }
                blocks.add(MarkdownBlock.Table(headers, bodyRows))
            }
            continue
        }
        
        // Horizontal Rule check
        if (line.all { it == '-' || it == '*' || it == '_' } && line.length >= 3) {
            blocks.add(MarkdownBlock.HorizontalRule())
            i++
            continue
        }
        
        // Callout / Blockquote
        if (line.startsWith(">")) {
            val calloutLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                calloutLines.add(lines[i].trim().removePrefix(">").trim())
                i++
            }
            blocks.add(MarkdownBlock.Callout(calloutLines.joinToString("\n")))
            continue
        }
        
        // Headers
        if (line.startsWith("#")) {
            val level = line.takeWhile { it == '#' }.length
            val title = line.dropWhile { it == '#' }.trim()
            blocks.add(MarkdownBlock.Header(level, title))
            i++
            continue
        }
        
        // Bullet items
        if (line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ")) {
            val bulletText = line.substring(2).trim()
            blocks.add(MarkdownBlock.BulletItem(bulletText))
            i++
            continue
        }
        
        if (line.matches(Regex("""^\d+\.\s+.*"""))) {
            val text = line.replaceFirst(Regex("""^\d+\.\s+"""), "").trim()
            blocks.add(MarkdownBlock.BulletItem(text))
            i++
            continue
        }
        
        // Regular Paragraph
        blocks.add(MarkdownBlock.StandardMarkdown(line))
        i++
    }
    
    return blocks
}

private fun parseAnnotatedString(text: String): AnnotatedString {
    return buildAnnotatedString {
        val cleanText = text
        if (cleanText.contains("<mark>") && cleanText.contains("</mark>")) {
            val markParts = cleanText.split("<mark>", "</mark>")
            for (i in markParts.indices) {
                if (i % 2 == 1) {
                    withStyle(
                        style = SpanStyle(
                            background = Color(0xFFFEF08A),
                            color = Color(0xFF854D0E),
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append(markParts[i])
                    }
                } else {
                    appendBoldParts(markParts[i])
                }
            }
        } else {
            appendBoldParts(cleanText)
        }
    }
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendBoldParts(text: String) {
    val parts = text.split("**")
    for (i in parts.indices) {
        if (i % 2 == 1) {
            withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                append(parts[i])
            }
        } else {
            append(parts[i])
        }
    }
}

@Composable
fun KpiCard(block: UiBlock.KpiCardBlock) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(block.title, color = AiTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                block.primaryValue,
                color = AiTextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.piggyReplayMask()
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                block.subValue,
                color = AiTextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.piggyReplayMask()
            )
        }
    }
}

@Composable
fun StreakStatus(block: UiBlock.StreakStatusBlock) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(stringResource(R.string.discipline_streak), color = AiTextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${block.currentStreak}", color = AiTextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.days_unit), color = AiTextSecondary, fontSize = 14.sp, modifier = Modifier.padding(bottom = 3.dp, start = 4.dp))
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(block.statusMessage, color = AiTextPrimary, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(block.streakFreezesAvailable) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE2E8F0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(AiGeminiBlue))
                    }
                }
            }
        }
    }
}

@Composable
fun MetricGrid(block: UiBlock.MetricGridBlock) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(block.title, color = AiTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(14.dp))
            val chunked = block.metrics.chunked(2)
            chunked.forEachIndexed { index, rowMetrics ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowMetrics.forEach { metric ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp))
                                .padding(14.dp)
                        ) {
                            Text(metric.label, color = AiTextSecondary, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                metric.value,
                                color = AiTextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                    }
                }
                if (index < chunked.size - 1) Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun InteractiveChart(block: UiBlock.InteractiveChartBlock) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(block.title, color = AiTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                val maxVal = block.dataPoints.maxOfOrNull { it.value } ?: 1.0
                block.dataPoints.forEach { point ->
                    val heightRatio = (point.value / maxVal).toFloat()
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(
                            modifier = Modifier
                                .width(26.dp)
                                .fillMaxHeight(heightRatio.coerceAtLeast(0.05f))
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(AiGeminiBlue)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(point.label.take(3), color = AiTextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ReflectivePoll(block: UiBlock.ReflectivePollBlock) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(block.promptMessage, color = AiTextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
            Spacer(modifier = Modifier.height(16.dp))
            block.options.forEach { option ->
                Button(
                    onClick = { /* Option click */ },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = AiTextPrimary),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                ) {
                    Text(option, fontWeight = FontWeight.Normal, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}

@Composable
fun LedgerItem(block: UiBlock.LedgerItemBlock) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    block.merchant,
                    color = AiTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.piggyReplayMask()
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(block.flagReason, color = AiTextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    block.amount,
                    color = AiTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.piggyReplayMask()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    block.impactOnRunway,
                    color = AiTextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.piggyReplayMask()
                )
            }
        }
    }
}

@Composable
fun ConnectionErrorCard(
    title: String,
    message: String,
    actionText: String,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = NavyDark,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = PinkPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title.ifBlank { stringResource(R.string.ai_connection_issue_title) },
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = message.ifBlank { stringResource(R.string.ai_connection_issue_desc) },
                color = Color(0xFF94A3B8),
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onRetryClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PinkPrimary,
                    contentColor = Color.White
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = actionText.ifBlank { stringResource(R.string.ai_retry) },
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun ActionBanner(
    block: UiBlock.ActionBannerBlock, 
    onUpgradeClick: () -> Unit = {},
    onRetryClick: () -> Unit = {}
) {
    val isConnection = block.title?.contains("Connection", ignoreCase = true) == true ||
            block.title?.contains("اتصال", ignoreCase = true) == true ||
            block.message.contains("Connection", ignoreCase = true) ||
            block.message.contains("اتصال", ignoreCase = true) ||
            block.message.contains("network", ignoreCase = true) ||
            block.actionPayload.contains("Retry", ignoreCase = true) ||
            block.actionPayload.contains("المحاولة", ignoreCase = true)

    if (isConnection) {
        ConnectionErrorCard(
            title = block.title ?: stringResource(R.string.ai_connection_issue_title),
            message = block.message,
            actionText = block.actionPayload.ifBlank { stringResource(R.string.ai_retry) },
            onRetryClick = onRetryClick
        )
    } else {
        val isUpgrade = block.message.contains("upgrade", ignoreCase = true) || 
                block.message.contains("pro", ignoreCase = true) ||
                block.actionPayload.contains("upgrade", ignoreCase = true) ||
                block.actionPayload.contains("ترقية", ignoreCase = true)

        val containerColor = if (isUpgrade) Color(0xFFFDF2F8) else Color(0xFFFEF2F2)
        val borderColor = if (isUpgrade) Color(0xFFFBCFE8) else Color(0xFFFECACA)
        val textColor = if (isUpgrade) Color(0xFF831843) else Color(0xFF991B1B)
        val buttonColor = if (isUpgrade) Color(0xFFDB2777) else Color(0xFFDC2626)

        Surface(
            color = containerColor,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = block.message,
                    color = textColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    lineHeight = 19.sp
                )
                if (block.actionPayload.isNotBlank()) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            if (isUpgrade) onUpgradeClick() else onRetryClick()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = block.actionPayload,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HighlightedText(block: UiBlock.HighlightTextBlock) {
    Surface(
        color = Color(0xFFFCE7F3),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Text(
            text = block.text,
            color = Color(0xFFDB2777),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .piggyReplayMask()
        )
    }
}

@Composable
fun GroupBlockRenderer(block: UiBlock.GroupBlock) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = block.title,
            color = AiTextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        if (block.type == "CIRCLE") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                block.items.forEach { item ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(AiGeminiBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.title.take(2).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(item.value, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.piggyReplayMask())
                    }
                }
            }
        } else { // Default to CARD
            block.items.forEach { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.title, fontWeight = FontWeight.Medium)
                        Text(item.value, fontWeight = FontWeight.Bold, color = AiPiggyPink, modifier = Modifier.piggyReplayMask())
                    }
                }
            }
        }
    }
}
