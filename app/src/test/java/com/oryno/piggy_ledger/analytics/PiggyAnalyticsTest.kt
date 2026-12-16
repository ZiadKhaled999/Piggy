package com.oryno.piggy_ledger.analytics

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PiggyAnalyticsTest {

    private class RecordingAnalyticsSink : AnalyticsSink {
        data class ScreenCall(val name: String, val properties: Map<String, Any>)
        data class EventCall(val name: String, val properties: Map<String, Any>)
        data class IdentifyCall(
            val distinctId: String,
            val personProperties: Map<String, Any>,
            val personPropertiesSetOnce: Map<String, Any>
        )
        data class ExceptionCall(val throwable: Throwable, val properties: Map<String, Any>)
        data class BreadcrumbCall(val message: String, val properties: Map<String, Any>)

        val screens = mutableListOf<ScreenCall>()
        val events = mutableListOf<EventCall>()
        val identifies = mutableListOf<IdentifyCall>()
        val personUpdates = mutableListOf<Map<String, Any>>()
        val superPropertyUpdates = mutableListOf<Map<String, Any>>()
        val exceptions = mutableListOf<ExceptionCall>()
        val breadcrumbs = mutableListOf<BreadcrumbCall>()
        var resetCount = 0
        var featureFlags = mutableMapOf<String, Boolean>()

        override fun screen(screenName: String, properties: Map<String, Any>) {
            screens.add(ScreenCall(screenName, properties))
        }

        override fun capture(event: String, properties: Map<String, Any>) {
            events.add(EventCall(event, properties))
        }

        override fun identify(
            distinctId: String,
            personProperties: Map<String, Any>,
            personPropertiesSetOnce: Map<String, Any>
        ) {
            identifies.add(IdentifyCall(distinctId, personProperties, personPropertiesSetOnce))
        }

        override fun setPersonProperties(properties: Map<String, Any>) {
            personUpdates.add(properties)
        }

        override fun registerSuperProperties(properties: Map<String, Any>) {
            superPropertyUpdates.add(properties)
        }

        override fun reset() {
            resetCount++
        }

        override fun captureException(throwable: Throwable, properties: Map<String, Any>) {
            exceptions.add(ExceptionCall(throwable, properties))
        }

        override fun addExceptionStep(message: String, properties: Map<String, Any>) {
            breadcrumbs.add(BreadcrumbCall(message, properties))
        }

        override fun isFeatureEnabled(key: String, defaultValue: Boolean): Boolean {
            return featureFlags[key] ?: defaultValue
        }

        var flushCount = 0

        override fun flush() {
            flushCount++
        }
    }

    private lateinit var sink: RecordingAnalyticsSink

    @Before
    fun setUp() {
        sink = RecordingAnalyticsSink()
        PiggyAnalytics.setSinkForTesting(sink)
    }

    @After
    fun tearDown() {
        PiggyAnalytics.resetSinkForTesting()
    }

    @Test
    fun trackScreen_forwardsScreenAndBreadcrumb_andIgnoresBlankNames() {
        PiggyAnalytics.trackScreen("   ")
        assertTrue(sink.screens.isEmpty())
        assertTrue(sink.breadcrumbs.isEmpty())

        PiggyAnalytics.trackScreen(
            screenName = "  dashboard  ",
            properties = mapOf("tab" to "home", "email" to "secret@example.com")
        )

        assertEquals(1, sink.screens.size)
        assertEquals("dashboard", sink.screens.first().name)
        assertEquals("home", sink.screens.first().properties["tab"])
        assertFalse(sink.screens.first().properties.containsKey("email"))

        assertEquals(1, sink.breadcrumbs.size)
        assertEquals("screen:dashboard", sink.breadcrumbs.first().message)
    }

    @Test
    fun sanitizeProperties_stripsAllBlockedPiiKeysCaseInsensitivelyAndNulls() {
        val blockedKeys = listOf(
            "email", "EMAIL", "phone", "Phone_Number", "birth_date", "birthDate",
            "password", "otp", "otp_code", "verification_code", "note",
            "prompt", "raw_prompt", "message_text", "response_text",
            "sms_body", "raw_text", "contact_name", "account_name",
            "added_keywords", "token", "JWT"
        )
        val input = LinkedHashMap<String, Any?>()
        blockedKeys.forEach { key -> input[key] = "sensitive_value" }
        input["nullable_key"] = null
        input["safe_count"] = 3
        input["safe_flag"] = true

        val sanitized = PiggyAnalytics.sanitizeProperties(input)

        assertEquals(2, sanitized.size)
        assertEquals(3, sanitized["safe_count"])
        assertEquals(true, sanitized["safe_flag"])
        blockedKeys.forEach { key ->
            assertFalse("Blocked key '$key' should be stripped", sanitized.containsKey(key))
        }
    }

    @Test
    fun identifyUser_ignoresBlankId_sanitizesProperties_andUpdatesSessionState() {
        assertFalse(PiggyAnalytics.hasActiveIdentifiedSession())

        PiggyAnalytics.identifyUser("   ")
        assertFalse(PiggyAnalytics.hasActiveIdentifiedSession())
        assertTrue(sink.identifies.isEmpty())

        PiggyAnalytics.identifyUser(
            distinctId = "user_123",
            personProperties = mapOf("is_pro" to true, "email" to "user@piggy.app", "currency" to "EGP"),
            personPropertiesSetOnce = mapOf("signup_source" to "clerk", "phone" to "01000000000"),
            superProperties = mapOf("app_language" to "ar-EG", "jwt" to "header.payload.sig")
        )

        assertTrue(PiggyAnalytics.hasActiveIdentifiedSession())
        assertEquals(1, sink.identifies.size)
        val call = sink.identifies.first()
        assertEquals("user_123", call.distinctId)
        assertEquals(true, call.personProperties["is_pro"])
        assertEquals("EGP", call.personProperties["currency"])
        assertFalse(call.personProperties.containsKey("email"))
        assertEquals("clerk", call.personPropertiesSetOnce["signup_source"])
        assertFalse(call.personPropertiesSetOnce.containsKey("phone"))

        assertEquals(1, sink.superPropertyUpdates.size)
        assertEquals("ar-EG", sink.superPropertyUpdates.first()["app_language"])
        assertFalse(sink.superPropertyUpdates.first().containsKey("jwt"))
    }

    @Test
    fun updatePersonProperties_skipsWhenOnlyBlockedOrNullValuesProvided() {
        PiggyAnalytics.updatePersonProperties(mapOf("email" to "x@y.com", "empty" to null))
        assertTrue(sink.personUpdates.isEmpty())

        PiggyAnalytics.updatePersonProperties(mapOf("is_pro" to true, "phone" to "12345"))
        assertEquals(1, sink.personUpdates.size)
        assertEquals(mapOf("is_pro" to true), sink.personUpdates.first())
    }

    @Test
    fun resetSession_clearsIdentifiedFlagAndResetsSink() {
        PiggyAnalytics.identifyUser("user_abc")
        assertTrue(PiggyAnalytics.hasActiveIdentifiedSession())

        PiggyAnalytics.resetSession()

        assertFalse(PiggyAnalytics.hasActiveIdentifiedSession())
        assertEquals(1, sink.resetCount)
    }

    @Test
    fun trackError_capturesExceptionAndAppErrorEvent() {
        val boom = IllegalStateException("gateway timeout")
        PiggyAnalytics.trackError(
            area = "ai_chat",
            throwable = boom,
            errorCategory = "network",
            properties = mapOf("retry" to false, "prompt" to "private question")
        )

        assertEquals(1, sink.exceptions.size)
        assertEquals(boom, sink.exceptions.first().throwable)
        assertEquals("ai_chat", sink.exceptions.first().properties["area"])
        assertEquals("IllegalStateException", sink.exceptions.first().properties["exception_class"])
        assertFalse(sink.exceptions.first().properties.containsKey("prompt"))

        assertEquals(1, sink.events.size)
        assertEquals("app_error", sink.events.first().name)
        assertEquals("network", sink.events.first().properties["error_category"])

        PiggyAnalytics.trackError(area = "sync", throwable = null, errorCategory = "empty_token")
        assertEquals(1, sink.exceptions.size)
        assertEquals(2, sink.events.size)
        assertEquals("None", sink.events.last().properties["exception_class"])
    }

    @Test
    fun onboardingFunnelHelpers_emitExpectedScreensAndEvents() {
        PiggyAnalytics.trackOnboardingStepViewed(stepIndex = 14, totalSteps = 18)
        PiggyAnalytics.trackOnboardingStepCompleted(stepIndex = 14, action = "auto_finish")
        PiggyAnalytics.trackOnboardingStepBack(fromStepIndex = 14, toStepIndex = 13)
        PiggyAnalytics.trackOnboardingPermission(permission = "sms", status = "granted", stepIndex = 3)

        assertEquals("onboarding_social_proof_reviews", sink.screens.first().name)
        assertEquals("social_proof_reviews", sink.screens.first().properties["step_name"])

        val eventNames = sink.events.map { it.name }
        assertEquals(
            listOf(
                "onboarding_step_viewed",
                "onboarding_step_completed",
                "onboarding_step_back",
                "onboarding_permission_result"
            ),
            eventNames
        )
        assertEquals(83, sink.events[0].properties["progress_pct"])
        assertEquals("auto_finish", sink.events[1].properties["action"])
        assertEquals("insight_gallup_stress", sink.events[2].properties["to_step_name"])
        assertEquals("granted", sink.events[3].properties["status"])
    }

    @Test
    fun aiChatAndPaywallAndShellHelpers_emitMetadataEvents() {
        PiggyAnalytics.trackNavTabSelected(tab = "analytics", previousTab = "home")
        PiggyAnalytics.trackAiFabClicked(currentTab = "analytics")
        PiggyAnalytics.trackDrawerStateChanged(isOpen = true, method = "button", currentScreen = "home")
        PiggyAnalytics.trackDrawerItemClicked(item = "backup", currentScreen = "home")

        PiggyAnalytics.trackAiChatMessageSent(
            charCount = 42,
            wordCount = 7,
            language = "en",
            isRetry = false,
            conversationTurn = 2,
            isPro = true
        )
        PiggyAnalytics.trackAiChatToolExecuted(toolName = "get_spending", durationMs = 120L, success = true)
        PiggyAnalytics.trackAiChatResponseCompleted(
            durationMs = 950L,
            toolCount = 2,
            toolsUsed = listOf("get_spending", "get_spending", "get_accounts"),
            hadLiveStream = true,
            success = true,
            responseCharCount = 310
        )
        PiggyAnalytics.trackPaywallEvent("paywall_shown", "full_screen", mapOf("trigger" to "limit"))

        assertEquals("nav_tab_selected", sink.events[0].name)
        assertEquals("nav_ai_fab_clicked", sink.events[1].name)
        assertEquals("drawer_opened", sink.events[2].name)
        assertEquals("drawer_item_clicked", sink.events[3].name)

        val msgSent = sink.events[4]
        assertEquals("ai_chat_message_sent", msgSent.name)
        assertEquals(42, msgSent.properties["char_count"])
        assertFalse(msgSent.properties.containsKey("prompt"))

        val completed = sink.events[6]
        assertEquals("get_spending,get_accounts", completed.properties["tools_used"])
        assertEquals(310, completed.properties["response_char_count"])

        val paywall = sink.events[7]
        assertEquals("paywall_shown", paywall.name)
        assertEquals("full_screen", paywall.properties["source"])
    }

    @Test
    fun featureFlags_delegateToSinkAndGuardBlankKeys() {
        sink.featureFlags["new_paywall_ui"] = true
        assertFalse(PiggyAnalytics.isFeatureEnabled("   ", defaultValue = false))
        assertTrue(PiggyAnalytics.isFeatureEnabled("new_paywall_ui", defaultValue = false))
        assertTrue(PiggyAnalytics.isFeatureEnabled("missing_flag", defaultValue = true))
    }
}
