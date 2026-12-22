package com.oryno.piggy_ledger.analytics

import androidx.annotation.VisibleForTesting
import androidx.compose.ui.Modifier
import com.posthog.PostHog
import com.posthog.android.postHogAutocaptureNoCapture
import com.posthog.android.replay.PostHogMaskModifier
import java.util.concurrent.atomic.AtomicBoolean

internal interface AnalyticsSink {
    fun screen(screenName: String, properties: Map<String, Any>)
    fun capture(event: String, properties: Map<String, Any>)
    fun identify(
        distinctId: String,
        personProperties: Map<String, Any>,
        personPropertiesSetOnce: Map<String, Any>
    )
    fun setPersonProperties(properties: Map<String, Any>)
    fun registerSuperProperties(properties: Map<String, Any>)
    fun reset()
    fun captureException(throwable: Throwable, properties: Map<String, Any>)
    fun addExceptionStep(message: String, properties: Map<String, Any>)
    fun isFeatureEnabled(key: String, defaultValue: Boolean): Boolean
    fun flush()
}

private object PostHogAnalyticsSink : AnalyticsSink {
    override fun screen(screenName: String, properties: Map<String, Any>) {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.screen(screenName, properties)
        } catch (_: Throwable) {}
    }

    override fun capture(event: String, properties: Map<String, Any>) {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.capture(event, null, properties)
        } catch (_: Throwable) {}
    }

    override fun identify(
        distinctId: String,
        personProperties: Map<String, Any>,
        personPropertiesSetOnce: Map<String, Any>
    ) {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.identify(distinctId, personProperties, personPropertiesSetOnce)
        } catch (_: Throwable) {}
    }

    override fun setPersonProperties(properties: Map<String, Any>) {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.setPersonProperties(properties, null)
        } catch (_: Throwable) {}
    }

    override fun registerSuperProperties(properties: Map<String, Any>) {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            properties.forEach { (key, value) ->
                PostHog.register(key, value)
            }
        } catch (_: Throwable) {}
    }

    override fun reset() {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.reset()
        } catch (_: Throwable) {}
    }

    override fun captureException(throwable: Throwable, properties: Map<String, Any>) {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.captureException(throwable, properties)
        } catch (_: Throwable) {}
    }

    override fun addExceptionStep(message: String, properties: Map<String, Any>) {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.addExceptionStep(message, properties)
        } catch (_: Throwable) {}
    }

    override fun isFeatureEnabled(key: String, defaultValue: Boolean): Boolean {
        if (!PiggyAnalytics.isSdkConfigured()) return defaultValue
        return try {
            PostHog.isFeatureEnabled(key, defaultValue, null)
        } catch (_: Throwable) {
            defaultValue
        }
    }

    override fun flush() {
        if (!PiggyAnalytics.isSdkConfigured()) return
        try {
            PostHog.flush()
        } catch (_: Throwable) {}
    }
}

object PiggyAnalytics {
    private val sdkConfigured = AtomicBoolean(false)

    @Volatile
    private var sink: AnalyticsSink = PostHogAnalyticsSink

    @Volatile
    private var lastIdentifiedId: String? = null

    private val blockedPropertyKeys = setOf(
        "email",
        "phone",
        "phone_number",
        "birth_date",
        "birthdate",
        "password",
        "otp",
        "otp_code",
        "verification_code",
        "note",
        "prompt",
        "raw_prompt",
        "message_text",
        "response_text",
        "sms_body",
        "raw_text",
        "contact_name",
        "account_name",
        "added_keywords",
        "token",
        "jwt"
    )

    internal fun markSdkConfigured(configured: Boolean) {
        sdkConfigured.set(configured)
    }

    internal fun isSdkConfigured(): Boolean = sdkConfigured.get()

    @VisibleForTesting
    internal fun setSinkForTesting(testSink: AnalyticsSink) {
        sink = testSink
    }

    @VisibleForTesting
    internal fun resetSinkForTesting() {
        sink = PostHogAnalyticsSink
        lastIdentifiedId = null
    }

    internal fun sanitizeProperties(raw: Map<String, Any?>): Map<String, Any> {
        if (raw.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, Any>(raw.size)
        raw.forEach { (key, value) ->
            if (value == null) return@forEach
            if (key.lowercase() in blockedPropertyKeys) return@forEach
            result[key] = value
        }
        return result
    }

    fun trackScreen(screenName: String, properties: Map<String, Any?> = emptyMap()) {
        val cleanName = screenName.trim()
        if (cleanName.isBlank()) return
        val safeProps = sanitizeProperties(properties)
        sink.screen(cleanName, safeProps)
        sink.addExceptionStep("screen:$cleanName", safeProps)
    }

    fun trackEvent(event: String, properties: Map<String, Any?> = emptyMap()) {
        val cleanEvent = event.trim()
        if (cleanEvent.isBlank()) return
        val safeProps = sanitizeProperties(properties)
        sink.capture(cleanEvent, safeProps)
    }

    fun identifyUser(
        distinctId: String,
        personProperties: Map<String, Any?> = emptyMap(),
        personPropertiesSetOnce: Map<String, Any?> = emptyMap(),
        superProperties: Map<String, Any?> = emptyMap()
    ) {
        val cleanId = distinctId.trim()
        if (cleanId.isBlank()) return
        val safePersonProps = sanitizeProperties(personProperties)
        val safeSetOnceProps = sanitizeProperties(personPropertiesSetOnce)
        sink.identify(cleanId, safePersonProps, safeSetOnceProps)
        lastIdentifiedId = cleanId
        if (superProperties.isNotEmpty()) {
            registerSuperProperties(superProperties)
        }
    }

    fun updatePersonProperties(properties: Map<String, Any?>) {
        val safeProps = sanitizeProperties(properties)
        if (safeProps.isEmpty()) return
        sink.setPersonProperties(safeProps)
    }

    fun registerSuperProperties(properties: Map<String, Any?>) {
        val safeProps = sanitizeProperties(properties)
        if (safeProps.isEmpty()) return
        sink.registerSuperProperties(safeProps)
    }

    fun resetSession() {
        lastIdentifiedId = null
        sink.reset()
    }

    fun flush() {
        sink.flush()
    }

    fun hasActiveIdentifiedSession(): Boolean = !lastIdentifiedId.isNullOrBlank()

    fun addBreadcrumb(step: String, properties: Map<String, Any?> = emptyMap()) {
        val cleanStep = step.trim()
        if (cleanStep.isBlank()) return
        sink.addExceptionStep(cleanStep, sanitizeProperties(properties))
    }

    fun trackError(
        area: String,
        throwable: Throwable? = null,
        errorCategory: String = "unexpected_error",
        properties: Map<String, Any?> = emptyMap()
    ) {
        val safeProps = sanitizeProperties(
            properties + mapOf(
                "area" to area,
                "error_category" to errorCategory,
                "exception_class" to (throwable?.javaClass?.simpleName ?: "None")
            )
        )
        if (throwable != null) {
            sink.captureException(throwable, safeProps)
        }
        sink.capture("app_error", safeProps)
    }

    fun isFeatureEnabled(key: String, defaultValue: Boolean = false): Boolean {
        if (key.isBlank()) return defaultValue
        return sink.isFeatureEnabled(key, defaultValue)
    }

    // -------------------------------------------------------------------------
    // Onboarding Funnel (18 Pages: 0..17 + pre-onboarding Language & HearAboutUs)
    // -------------------------------------------------------------------------

    fun onboardingStepName(index: Int): String = when (index) {
        0 -> "welcome_hello"
        1 -> "pool_savings"
        2 -> "track_progress"
        3 -> "permission_sms"
        4 -> "permission_notifications"
        5 -> "personalize_intent"
        6 -> "personalize_intensity"
        7 -> "insight_cnbc_stress"
        8 -> "relatable_loans"
        9 -> "relatable_accounts"
        10 -> "relatable_emergency"
        11 -> "insight_pwc_workforce"
        12 -> "habit_streak"
        13 -> "insight_gallup_stress"
        14 -> "social_proof_reviews"
        15 -> "tailoring_roadmap"
        16 -> "supercharge_comparison"
        17 -> "ready_to_start"
        else -> "step_$index"
    }

    fun trackOnboardingStepViewed(stepIndex: Int, totalSteps: Int = 18) {
        val stepName = onboardingStepName(stepIndex)
        val progressPct = ((stepIndex + 1).toFloat() / totalSteps.coerceAtLeast(1) * 100f).toInt()
        val props = mapOf(
            "step_index" to stepIndex,
            "step_number" to (stepIndex + 1),
            "step_name" to stepName,
            "total_steps" to totalSteps,
            "progress_pct" to progressPct
        )
        trackScreen("onboarding_$stepName", props)
        trackEvent("onboarding_step_viewed", props)
    }

    fun trackOnboardingStepCompleted(
        stepIndex: Int,
        action: String = "next",
        extra: Map<String, Any?> = emptyMap()
    ) {
        val stepName = onboardingStepName(stepIndex)
        trackEvent(
            "onboarding_step_completed",
            extra + mapOf(
                "step_index" to stepIndex,
                "step_number" to (stepIndex + 1),
                "step_name" to stepName,
                "action" to action
            )
        )
    }

    fun trackOnboardingStepBack(fromStepIndex: Int, toStepIndex: Int) {
        trackEvent(
            "onboarding_step_back",
            mapOf(
                "from_step_index" to fromStepIndex,
                "from_step_name" to onboardingStepName(fromStepIndex),
                "to_step_index" to toStepIndex,
                "to_step_name" to onboardingStepName(toStepIndex)
            )
        )
    }

    fun trackOnboardingPermission(permission: String, status: String, stepIndex: Int) {
        trackEvent(
            "onboarding_permission_result",
            mapOf(
                "permission" to permission,
                "status" to status,
                "step_index" to stepIndex,
                "step_name" to onboardingStepName(stepIndex)
            )
        )
    }

    // -------------------------------------------------------------------------
    // Authentication Funnel (Welcome, Sign-In, Sign-Up)
    // -------------------------------------------------------------------------

    fun trackAuthStepViewed(flow: String, stepIndex: Int, stepName: String) {
        val props = mapOf(
            "auth_flow" to flow,
            "step_index" to stepIndex,
            "step_name" to stepName
        )
        trackScreen("auth_${flow}_$stepName", props)
        trackEvent("auth_step_viewed", props)
    }

    fun trackAuthAction(
        flow: String,
        stepName: String,
        action: String,
        extra: Map<String, Any?> = emptyMap()
    ) {
        trackEvent(
            "auth_action",
            extra + mapOf(
                "auth_flow" to flow,
                "step_name" to stepName,
                "action" to action
            )
        )
    }

    fun trackAuthError(
        flow: String,
        stepName: String,
        errorCategory: String,
        extra: Map<String, Any?> = emptyMap()
    ) {
        trackEvent(
            "auth_error",
            extra + mapOf(
                "auth_flow" to flow,
                "step_name" to stepName,
                "error_category" to errorCategory
            )
        )
    }

    // -------------------------------------------------------------------------
    // Home Shell, Bottom Nav, Drawer, Dashboard
    // -------------------------------------------------------------------------

    fun trackNavTabSelected(tab: String, previousTab: String, source: String = "bottom_bar") {
        trackEvent(
            "nav_tab_selected",
            mapOf(
                "tab" to tab,
                "previous_tab" to previousTab,
                "source" to source
            )
        )
    }

    fun trackAiFabClicked(currentTab: String) {
        trackEvent("nav_ai_fab_clicked", mapOf("from_tab" to currentTab))
    }

    fun trackDrawerStateChanged(isOpen: Boolean, method: String, currentScreen: String) {
        trackEvent(
            if (isOpen) "drawer_opened" else "drawer_closed",
            mapOf(
                "method" to method,
                "current_screen" to currentScreen
            )
        )
    }

    fun trackDrawerItemClicked(item: String, currentScreen: String) {
        trackEvent(
            "drawer_item_clicked",
            mapOf(
                "item" to item,
                "current_screen" to currentScreen
            )
        )
    }

    fun trackDashboardAction(action: String, extra: Map<String, Any?> = emptyMap()) {
        trackEvent("dashboard_action", extra + mapOf("action" to action))
    }

    // -------------------------------------------------------------------------
    // AI Chat Telemetry (Strictly Metadata — No Raw Prompt/Response Content)
    // -------------------------------------------------------------------------

    fun trackAiChatAction(action: String, extra: Map<String, Any?> = emptyMap()) {
        trackEvent("ai_chat_action", extra + mapOf("action" to action))
    }

    fun trackAiChatMessageSent(
        charCount: Int,
        wordCount: Int,
        language: String,
        isRetry: Boolean,
        conversationTurn: Int,
        isPro: Boolean
    ) {
        trackEvent(
            "ai_chat_message_sent",
            mapOf(
                "char_count" to charCount,
                "word_count" to wordCount,
                "language" to language,
                "is_retry" to isRetry,
                "conversation_turn" to conversationTurn,
                "is_pro" to isPro
            )
        )
    }

    fun trackAiChatToolExecuted(toolName: String, durationMs: Long?, success: Boolean) {
        trackEvent(
            "ai_chat_tool_executed",
            mapOf(
                "tool_name" to toolName,
                "duration_ms" to (durationMs ?: -1L),
                "success" to success
            )
        )
    }

    fun trackAiChatResponseCompleted(
        durationMs: Long,
        toolCount: Int,
        toolsUsed: List<String>,
        hadLiveStream: Boolean,
        success: Boolean,
        errorType: String? = null,
        responseCharCount: Int = 0
    ) {
        trackEvent(
            "ai_chat_response_completed",
            mapOf(
                "duration_ms" to durationMs,
                "tool_count" to toolCount,
                "tools_used" to toolsUsed.distinct().joinToString(","),
                "had_live_stream" to hadLiveStream,
                "success" to success,
                "error_type" to (errorType ?: "none"),
                "response_char_count" to responseCharCount
            )
        )
    }

    // -------------------------------------------------------------------------
    // Paywalls, Purchases, Security & Biometric
    // -------------------------------------------------------------------------

    fun trackPaywallEvent(
        event: String,
        source: String,
        extra: Map<String, Any?> = emptyMap()
    ) {
        trackEvent(event, extra + mapOf("source" to source))
    }

    fun trackSecurityEvent(action: String, extra: Map<String, Any?> = emptyMap()) {
        trackEvent("security_setting_action", extra + mapOf("action" to action))
    }

    fun trackBiometricEvent(action: String, extra: Map<String, Any?> = emptyMap()) {
        trackEvent("biometric_lock_event", extra + mapOf("action" to action))
    }
}

/**
 * Masks sensitive financial numbers, balances, passwords, OTPs, and phone fields
 * in PostHog Session Replay screenshots when [masked] is true.
 */
fun Modifier.piggyReplayMask(masked: Boolean = true): Modifier =
    if (masked) {
        with(PostHogMaskModifier) { postHogMask(true) }
    } else {
        this
    }

/**
 * Explicitly unmasks non-sensitive structural Compose UI labels or containers
 * inside PostHog Session Replay screenshots when [unmasked] is true.
 */
fun Modifier.piggyReplayUnmask(unmasked: Boolean = true): Modifier =
    if (unmasked) {
        with(PostHogMaskModifier) { postHogUnmask(true) }
    } else {
        this
    }

/**
 * Excludes sensitive or noisy Compose nodes (such as PIN/password/OTP inputs)
 * from PostHog element autocapture.
 */
fun Modifier.piggyAutocaptureIgnore(ignore: Boolean = true): Modifier =
    if (ignore) {
        postHogAutocaptureNoCapture(true)
    } else {
        this
    }
