# Changelog — 2026-12-16 (Deep PostHog Analytics, Session Replay, Drop-off Funnels & Error Tracking)

## Summary
Architected and deployed a production-grade, privacy-first PostHog analytics and session replay telemetry layer across Piggy Ledger (`com.oryno.piggy_ledger`). The integration captures granular user drop-offs across onboarding, authentication, navigation tabs, drawer items, dashboard actions, AI chat workflows, account creation wizards, and paywall conversions while strictly enforcing zero PII leakage and masking all sensitive financial inputs and messages in Session Replay.

---

## Changes

### 1. Central Facade & Zero-PII Sanitization
- **`analytics/PiggyAnalytics.kt`**:
  - Built an `AnalyticsSink` decoupled facade with mockable sinks for JVM Robolectric unit testing.
  - Implemented `sanitizeProperties` to filter out 20 sensitive PII and credential keys case-insensitively (`email`, `phone`, `password`, `otp`, `prompt`, `raw_prompt`, `message_text`, `response_text`, `sms_body`, `raw_text`, `contact_name`, `account_name`, `added_keywords`, `token`, `jwt`, etc.) and strip null values.
  - Created `trackScreen()`, `trackEvent()`, `identifyUser()`, `updatePersonProperties()`, `registerSuperProperties()`, `resetSession()`, `trackError()`, `addBreadcrumb()`, and `isFeatureEnabled()`.
  - Added Compose modifiers `Modifier.piggyReplayMask()` and `Modifier.piggyAutocaptureIgnore()` backed by `PostHogMaskModifier` and `postHogAutocaptureNoCapture`.
  - Added structured metadata helpers for Onboarding (`trackOnboardingStepViewed`, `trackOnboardingStepCompleted`, `trackOnboardingStepBack`, `trackOnboardingPermission`), Auth (`trackAuthStepViewed`, `trackAuthAction`, `trackAuthError`), Shell/Navigation (`trackNavTabSelected`, `trackAiFabClicked`, `trackDrawerStateChanged`, `trackDrawerItemClicked`), AI Chat (`trackAiChatMessageSent`, `trackAiChatToolExecuted`, `trackAiChatResponseCompleted`, `trackAiChatAction`), Dashboard, Paywalls, Security, and Biometrics.

### 2. Application & SDK Lifecycle Configuration
- **`PiggyLedgerApplication.kt`**:
  - Configured `PostHogAndroidConfig` with `captureApplicationLifecycleEvents`, `captureDeepLinks`, `captureScreenViews`, `captureElementInteractions`, `captureRageClicks`, `captureDeadClicks`, `capturePushNotificationSubscriptions`, `capturePushNotificationOpened`, and `personProfiles = ALWAYS`.
  - Configured Session Replay (`screenshot = true`, `maskAllTextInputs = true`, `captureTouches = true`, `screenshotScale = 0.75f`).
  - Configured error tracking with native crash capture and in-app stack traces (`com.oryno.piggy_ledger`).
  - Registered persistent super properties: `app_version`, `version_code`, `build_type`, `app_language`, and `locale`.
  - Preserved placeholder check (`!posthogKey.contains("placeholder")`) so builds gracefully disable the SDK when no live key is configured.
- **`MainActivity.kt`**:
  - Registered `onNewIntent` deep-link tracking and foreground/background transition tracking.
- **`ui/PiggyLedgerViewModel.kt`**:
  - Added `trackScreen` on top-level screen transitions.
  - Synced Clerk authentication state with PostHog identity: calls `PiggyAnalytics.identifyUser()` on user sign-in/profile load with sanitized properties (`is_pro`, `currency`, `accounts_count`, `streak_days`) and super-properties (`is_pro`, `currency`), and calls `PiggyAnalytics.resetSession()` on sign-out or session expiration.

### 3. Onboarding & Pre-Auth Funnel Tracking
- **`ui/LanguageSelectionScreen.kt`**: Tracked initial language selection (`source = "onboarding_start"`).
- **`ui/HearAboutUsScreen.kt`**: Tracked channel attribution (`channel_id`) and screen views.
- **`ui/OnboardingScreen.kt`**:
  - Tracked screen views, progress percentage, step numbers, and step names across all 18 onboarding pages (`welcome_hello`, `pool_savings`, `track_progress`, `permission_sms`, `permission_notifications`, `personalize_intent`, `personalize_intensity`, `insight_cnbc_stress`, `relatable_loans`, `relatable_accounts`, `relatable_emergency`, `insight_pwc_workforce`, `habit_streak`, `insight_gallup_stress`, `social_proof_reviews`, `tailoring_roadmap`, `supercharge_comparison`, `ready_to_start`).
  - Tracked back button step regressions (`onboarding_step_back`), permission prompt responses (`onboarding_permission_result`), and finish action.
- **`ui/SolutionsReviewSlide.kt`**: Tracked auto-advance after the 3 review social proof animation cards finish.
- **`ui/OnboardingFlashSaleScreen.kt`**: Tracked flash sale views, discount tier selection, purchase initiation, dismissals, and countdown expirations.

### 4. Authentication Flow Telemetry
- **`ui/AuthScreen.kt`**: Tracked authentication flow mode changes (`welcome`, `sign_in`, `sign_up`).
- **`ui/auth/AuthRoutesAndState.kt`**: Tracked avatar selection, avatar cropping, Clerk avatar upload, profile metadata submission, and registration completion.
- **`ui/auth/AuthSignInSteps.kt`**: Tracked sign-in step views (`email`, `password`, `forgot_password`, `oauth`), submission attempts, Google OAuth result, and authentication errors.
- **`ui/auth/AuthSignUpSteps.kt`**: Tracked sign-up step views (`email`, `verification`, `password`, `name`, `birthdate`, `phone`, `avatar`), OTP attempts/resends, and validation errors.
- **`ui/SignOutBottomSheet.kt`**: Tracked sign-out dialog views, confirmations, cancellations, and sync flush errors.

### 5. App Shell, Navigation & Drawer Telemetry
- **`ui/PiggyLedgerApp.kt`**:
  - Replaced legacy direct PostHog calls with `PiggyAnalytics.trackScreen`.
  - Added `nav_tab_selected` tracking with source (`bottom_bar`) and previous tab name.
  - Added `nav_ai_fab_clicked` tracking from the floating bottom navigation bar.
  - Added `drawer_opened` and `drawer_closed` with invocation method (`button`, `swipe`, `back`, `overlay`, `item_navigation`).
  - Added `drawer_item_clicked` across all 11 drawer menu items, profile header, and sign-out.
  - Added app shortcut usage and deadline alert click/dismiss events.

### 6. Dashboard & Financial Privacy Protection
- **`ui/DashboardScreen.kt`**:
  - Tracked dashboard actions: top bar menu, streak pill, notifications, profile icon, virtual card taps, card palette picker open/select/dismiss, card switch, card ID reveal, analytics card, loans card, goals card, and pending transaction quick actions.
  - Tracked modal sheets: `profile_summary_sheet` and `pending_tx_sheet`.
  - Applied `Modifier.piggyReplayMask()` on sensitive financial figures: total spent balance, total loan balance, virtual card balance, masked card number, pending transaction amounts, raw SMS preview text, and goal target amounts.

### 7. AI Chat Telemetry & Privacy Masking
- **`ai/AiChatViewModel.kt`**:
  - Tracked metadata-only metrics: `ai_chat_message_sent` (character count, word count, conversation turn, Pro status), `ai_chat_tool_executed` (tool name, duration, success), and `ai_chat_response_completed` (duration, tool count, tools used list, live streaming flag, character count, success/error).
  - Tracked conversation management actions: new chat, select conversation, rename, pin, delete, clear chat, retry, and stop generation.
  - Tracked free message limits and paywall prompts.
- **`ui/AiChatScreen.kt`**:
  - Tracked voice input activation and speech recognition length/language.
  - Tracked TTS audio read-aloud toggle, overflow menu actions, history drawer open/close, What-If stress-test presets, and suggestion pill clicks.
  - Tracked UI tool block expansions/collapses (`blocks_toggle_all`, `block_card_toggled`, `tool_card_toggled`), copy question, copy answer, and next-step CTA clicks.
  - Applied `Modifier.piggyReplayMask()` to the prompt text field, user chat bubble text, and assistant response views to ensure zero chat content is captured in Session Replay screenshots.

### 8. Settings, Accounts & Paywall Instrumentation
- **`ui/SettingsScreen.kt`**:
  - Tracked all settings sub-modes (`settings_mode_viewed`), category items, language switches, custom SMS identifier keywords management, and security sub-screen clicks.
  - Instrumented `PiggyLedgerPaywall`: offerings load/error, plan selection (`monthly`, `yearly`, `lifetime`), purchase initiate/succeed/cancel/fail, restore initiate/succeed/fail, and learn more link tap.
- **`ui/AddAccountScreen.kt`**:
  - Tracked wizard step views (`add_account_step_0`..`step_5`), account type selection, provider/bank selection, alert tracking channel (`sms` vs `notification`), and submission outcomes.
  - Applied `Modifier.piggyReplayMask()` to starting balance, credit limit, available credit, card numbers, bank account numbers, and custom keyword inputs.
- **`ui/paywall/TelegramPaywallSheet.kt` & `PaywallBillingController.kt`**:
  - Tracked paywall sheet views, carousel slide impressions, plan purchases, purchase restorations, and user Pro entitlement updates.
- **`ui/PiggyProMembershipScreen.kt`**: Tracked perk preview cards and Google Play subscription management links.
- **`ui/BiometricLockScreen.kt` & `SecuritySubScreens.kt`**: Tracked biometric prompt triggers, successes, cancellations, PIN fallback entries, and lock timeout changes.

### 9. Automated Unit Tests
- **`app/src/test/java/com/oryno/piggy_ledger/analytics/PiggyAnalyticsTest.kt`**:
  - Verified `trackScreen` forwards screen events, registers breadcrumbs, and discards blank screen names.
  - Verified `sanitizeProperties` scrubs all 20 PII keys case-insensitively and filters null values.
  - Verified `identifyUser` sets person and super properties with PII stripped and manages session state.
  - Verified `resetSession` clears identified state and delegates to sink.
  - Verified `trackError` records both native exceptions and `app_error` analytics events.
  - Verified Onboarding, Navigation, AI Chat, Paywall, and feature flag helper methods.
  - Executed `./gradlew :app:testDebugUnitTest --tests "com.oryno.piggy_ledger.analytics.*"`: **BUILD SUCCESSFUL**.
