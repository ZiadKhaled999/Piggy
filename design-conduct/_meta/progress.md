# PiggyUI Documentation Progress

- **Status**: Phase 6 Complete — Validated 0 Errors (`83` files under `design-conduct/`, `37/37` screens)
- **Doc Files Under `design-conduct/`**: Tracking per phase (`<400` lines/file; `INDEX.md <150` lines)

## Phase Checklist

- [x] **Phase 0 — Recon**: Checked `.git` (`NOT FOUND`), scanned for contract/skill docs (`NOT FOUND`), read `AGENTS.md`, `changelog/*.md`, `app/README.md`, `changelog/fixes/00_diagnosis.md`, `changelog/first_install_crash_fixes/{00,05}`, `app/build.gradle.kts`, `Screens.kt`, `PiggyLedgerApp.kt`, `MainActivity.kt`, theme files; initialized `_meta/sources.md` & `_meta/progress.md`.
- [x] **Phase 1 — Tokens**: `extract_tokens.py`, `tokens/{colors,typography,spacing,radii,elevation,motion}.json`, `tokens/tokens.md`, `00-philosophy.md`.
- [x] **Phase 2 — Components**: `components/_template.md` + 7 docs covering all 7 signature components, hero/motion/chart families, and `>=3` call-site reusable components.
- [x] **Phase 3 — Screens**: Document all 37 screens, sub-screens, bottom sheets, dialogs, and overlays (Batches 1–4 complete).
- [x] **Phase 4 — Conduct**: `conduct/_template.md`, 11 conduct docs (`signature-components` w/ scarcity matrix, `surface-choice`, `feedback`, `haptics`, `confirmation-and-destructive`, `motion`, `money-display`, `responsive`, `navigation`, `empty-loading-error`, `inputs-and-forms`).
- [x] **Phase 5 — Decisions**: `decisions/_template.md` + `ADR-001`..`ADR-006` reconstructed from `changelog/`, `changelog/fixes/`, `changelog/first_install_crash_fixes/`, `[owner]`, `[code]` (`[git: NOT FOUND]` explicitly logged).
- [x] **Phase 6 — Assets, Index, Integration & Validation**: `assets/{icons-and-logos,fonts-and-lottie}.md`, `INDEX.md`, `INTEGRATION.md`, `OPEN_QUESTIONS.md`, `validate_design_conduct.py`.

---

## Screen Coverage Tracker (Seeded from `Screens.kt`, `PiggyLedgerApp.kt`, `design-survey.md`)

### Batch 1 — Owner Best-in-Class Core Tabs & Detail Flows
- [x] `screens/goals/my-goals.md` (`MyGoalsScreen`)
- [x] `screens/goals/goal-detail.md` (`GoalDetailScreen` + `DepositBottomSheet`)
- [x] `screens/goals/create-goal.md` (`CreateGoalScreen`)
- [x] `screens/loans/loans.md` (`LoansScreen`, `AddLoanBottomSheet`, `LoanDetailBottomSheet`, `SharedAvatarMorphOverlay`)
- [x] `screens/home/dashboard.md` (`DashboardScreen`, `MainContainer` shell, `FloatingNavBar`, `DeadlineInAppAlert`, Drawer)
- [x] `screens/accounts/accounts.md` (`AccountsScreen`)
- [x] `screens/accounts/add-edit-account.md` (`AddAccountScreen`, `EditAccountScreen`)
- [x] `screens/accounts/all-transactions.md` (`AllTransactionsScreen`)
- [x] `screens/analytics/analytics.md` (`AnalyticsScreen` + 5 Insights sheets)
- [x] `screens/analytics/spending-velocity.md` (`SpendingVelocityScreen` + `SpendingVelocityShareModal`)

### Batch 2 — Drawer Destinations, Settings, Transactions, Streak, Notifications
- [x] `screens/settings/settings-hub.md` (`SettingsScreen`, `DetailSettingsView`, `AddIdentifierBottomSheet`, `ManageCustomKeywordsBottomSheet`, `AccountIdentifiers` / `Currency` / `Language` views)
- [x] `screens/settings/profile.md` (`ProfileSettingsView`)
- [x] `screens/settings/backup-and-sync.md` (`BackupSettingsView`)
- [x] `screens/settings/security.md` (`Security` mode, `BiometricLockSetupScreen`, `ScreenProtectionSetupScreen`, `LockTimeoutSetupScreen`, `TimeoutWheelPickerSheet`, `MainActivity` lock screen)
- [x] `screens/settings/notifications-parsing.md` (`NotificationParserSettingsView`, `InstalledAppPicker` sheets)
- [x] `screens/settings/feedback-and-rating.md` (`FeedbackSettingsView`, `RateAppView`)
- [x] `screens/settings/app-logos.md` (`AppLogosScreen`)
- [x] `screens/settings/about.md` (`AboutScreen`, `DarkPinkWebViewScreen`, `OpenSourceLicensesScreen`)
- [x] `screens/settings/piggy-pro.md` (`PiggyProMembershipScreen`)
- [x] `screens/transactions/pending-transactions.md` (`PendingTransactionsScreen`)
- [x] `screens/transactions/add-transaction.md` (`AddTransactionScreen`, `Step0..Step4`, `CreateCustomCategoryBottomSheet`)
- [x] `screens/transactions/transfer-money.md` (`TransferMoneyScreen`, `AccountPickerBottomSheet`)
- [x] `screens/achievements/streak-achievements.md` (`StreakAchievementsScreen`)
- [x] `screens/notifications/notifications.md` (`NotificationsScreen`)

### Batch 3 — Pre-Auth Onboarding & Auth Multi-Step Flows
- [x] `screens/onboarding/language-selection.md` (`LanguageSelectionScreen`)
- [x] `screens/onboarding/hear-about-us.md` (`HearAboutUsScreen`)
- [x] `screens/onboarding/onboarding.md` (`OnboardingScreen`, `OnboardingFlashSaleScreen`)
- [x] `screens/auth/auth-flow.md` (`AuthScreen`, `AuthWelcomeShowcase`, Sign-In steps, Sign-Up steps, inline/picker birthday & avatar)

### Batch 4 — AI, Services, Subscriptions, Wealth, Paywall & Shared Modals
- [x] `screens/ai/ai-chat.md` (`AiChatScreen`, `ChatHistoryFullScreen`, `LoanContactDetailSheet`, `GoalHiveDetailSheet`, `AccountRankDetailSheet`, `AlertDialog`s)
- [x] `screens/services/services-hub.md` (`ServicesHubScreen`, `ServicesHubSection`)
- [x] `screens/services/subscriptions.md` (`SubscriptionsScreen`, `SubscriptionOptionsBottomSheet`, `AddSubscriptionSlideScreen`, `PayNowConfirmationBottomSheet`)
- [x] `screens/services/subscription-detail.md` (`SubscriptionDetailScreen`, `DeleteConfirmationBottomSheet`)
- [x] `screens/wealth/wealth-commodities.md` (`WealthCommoditiesScreen` + 5 asset sheets)
- [x] `screens/wealth/asset-detail.md` (`AssetDetailScreen`)
- [x] `screens/wealth/market-commodity-detail.md` (`MarketCommodityDetailScreen`)
- [x] `screens/paywall/paywall-sheet.md` (`StatefulPiggyPaywallSheet`, `TelegramPaywallSheet`, `PaywallSingleSlideDemoSheet`)
- [x] `screens/shared/shared-modals-and-pickers.md` (`PermissionHealthBottomSheet`, `SignOutBottomSheet`, `NotificationAccessPromptBottomSheet`, `BirthdayWheelPickerSheet`, `CardColorPickerBottomSheet`, `ImageCropEditorDialog`/`Screen`)
