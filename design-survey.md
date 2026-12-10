# Design Surface Survey — Piggy Ledger (`com.oryno.piggy_ledger`)

## 1. PROJECT STRUCTURE

### Modules & Source Sets
| Module | Source Set | Path | `.kt` Files | Lines |
|---|---|---|---|---|
| `:app` | `main` | `app/src/main/java` | 171 | 98,030 |
| `:app` | `test` | `app/src/test/java` | 31 | 5,459 |
| `:app` | `androidTest` | `app/src/androidTest/java` | 1 | 22 |
| **Total** | **All** | `app/src` | **203** | **103,511** |

### Package Tree (3 levels under `com.oryno.piggy_ledger`)
| Source Set | Package | `.kt` Files | Lines |
|---|---|---|---|
| `main` | `(root)` | 2 | 858 |
| `main` | `ai` | 6 | 5,137 |
| `main` | `data` | 18 | 6,191 |
| `main` | `data.remote` | 2 | 467 |
| `main` | `data.repository` | 1 | 55 |
| `main` | `domain.usecase` | 5 | 532 |
| `main` | `service` | 22 | 5,105 |
| `main` | `ui` | 68 | 59,942 |
| `main` | `ui.analytics` | 5 | 2,132 |
| `main` | `ui.auth` | 6 | 3,760 |
| `main` | `ui.chat` | 5 | 4,447 |
| `main` | `ui.goals` | 2 | 1,172 |
| `main` | `ui.loans` | 3 | 2,111 |
| `main` | `ui.paywall` | 7 | 2,627 |
| `main` | `ui.subscription` | 2 | 669 |
| `main` | `ui.theme` | 3 | 90 |
| `main` | `ui.transfer` | 1 | 203 |
| `main` | `ui.wealth` | 1 | 288 |
| `main` | `widget` | 12 | 2,244 |
| `test` | `(root)` | 3 | 540 |
| `test` | `data` | 2 | 295 |
| `test` | `service` | 4 | 784 |
| `test` | `ui` | 18 | 3,151 |
| `test` | `ui.paywall` | 1 | 203 |
| `test` | `widget` | 3 | 486 |
| `androidTest` | `(root)` | 1 | 22 |

### Compose vs XML Views
- Compose `@Composable` functions (`main`): **350** (`0` Activity/Fragment XML layouts; `MainActivity` uses `setContent` + `enableEdgeToEdge()`)
- XML layouts (`app/src/main/res/layout/`): **8** total (all AppWidget views — 7 active, 1 unreferenced)
  - Active: `item_widget_goal.xml` (2 refs), `widget_goals.xml` (2 refs), `widget_streak.xml` (2 refs), `widget_financial_rings.xml` (1 ref), `widget_heatmap.xml` (1 ref), `widget_streak_compact.xml` (1 ref), `widget_summary.xml` (1 ref)
  - Unused: `widget_summary_compact.xml` (0 Kotlin/XML refs)

### Design-Relevant Libraries (`gradle/libs.versions.toml` & `app/build.gradle.kts`)
| Library | Coordinate | Version | Status |
|---|---|---|---|
| Compose BOM | `androidx.compose:compose-bom` | `2024.09.00` | Active |
| Material 3 | `androidx.compose.material3:material3` | BOM `2024.09.00` | Active |
| Compose UI / Graphics | `androidx.compose.ui:ui`, `ui-graphics` | BOM `2024.09.00` | Active |
| Material Icons Core & Extended | `androidx.compose.material:material-icons-{core,extended}` | BOM `2024.09.00` | Active |
| Navigation Compose | `androidx.navigation:navigation-compose` | `2.8.9` | Active |
| Activity Compose | `androidx.activity:activity-compose` | `1.10.1` | Active |
| Core SplashScreen | `androidx.core:core-splashscreen` | `1.0.1` | Active |
| AppCompat (locale/day-night) | `androidx.appcompat:appcompat` | `1.6.1` | Active |
| Lottie Compose | `com.airbnb.android:lottie-compose` | `6.6.2` | Active |
| Coil Compose | `io.coil-kt:coil-compose` | `2.7.0` | Active |
| Vico Charts (`compose`, `compose-m3`, `core`) | `com.patrykandpatrick.vico:*` | `1.15.0` | Active |
| Markdown Renderer M3 | `com.mikepenz:multiplatform-markdown-renderer-m3` | `0.27.0` | Active |
| Roborazzi + Compose | `io.github.takahirom.roborazzi:*` | `1.59.0` | Test only |
| Accompanist Permissions | `com.google.accompanist:accompanist-permissions` | `0.37.3` | Declared in TOML, commented out in Gradle |
| Clerk Android UI | `com.clerk:clerk-android-ui` | `1.0.10` | Commented out in Gradle (`clerk-android-api` used) |
| RevenueCat Purchases UI | `com.revenuecat.purchases:purchases-ui` | `10.14.1` | Commented out in Gradle |
| Custom Fonts (`plus_jakarta_sans.ttf`) | `res/font/` | Local TTF | Active in 2 UI files only |
| Haptics | `LocalHapticFeedback` (Compose UI) | BOM `2024.09.00` | Active (4 files) |

---

## 2. THEME LAYER

### Theme Files & Behavior
| File Path | Lines | Defines | Pattern vs Material 3 |
|---|---|---|---|
| `ui/theme/Color.kt` | 20 | 14 named `Color` vals | Custom palette vals (`NavyDark`, `PinkPrimary`, etc.) |
| `ui/theme/Theme.kt` | 36 | `LightColorScheme`, `PiggyLedgerTheme` | Overrides `LightColorScheme` subset; light-only enforced (`MainActivity:166` `MODE_NIGHT_NO`); dark & dynamic imports unused |
| `ui/theme/Type.kt` | 37 | `Typography` | Overrides `bodyLarge` only (`FontFamily.Default`); all other M3 slots = M3 defaults |
| `ui/Responsive.kt` | 85 | `ResponsiveSpec`, `rememberResponsiveSpec`, `responsiveTextSize` | Custom breakpoint object (`width < 330/360.dp`, `height < 640/560.dp`), not `CompositionLocal` |
| `res/values/themes.xml` | 15 | `Theme.App.Starting`, `Theme.MyApplication` | `Theme.SplashScreen` + `Theme.AppCompat.DayNight.NoActionBar` transparent bars |
| `res/values/colors.xml` | 41 | 28 XML `<color>` tokens | Widget light/dark-heatmap/splash/scaffold colors |

- Dark color scheme: `NOT FOUND` (imported `darkColorScheme`/`isSystemInDarkTheme` unused in `Theme.kt`)
- Dynamic color: `NOT FOUND` (imported `dynamicDarkColorScheme`/`dynamicLightColorScheme` unused in `Theme.kt`)
- Custom `Shapes` override: `NOT FOUND` (uses M3 default `Shapes`)
- Custom `CompositionLocal` theme/spacing/elevation tokens: `NOT FOUND` (`Elevation` values hardcoded inline)

### Defined Colors (`ui/theme/Color.kt` + `LightColorScheme` + `res/values/colors.xml`)
- **Compose `Color.kt`**: `NavyDark = #0F172A`, `SlateDark = #334155`, `BackgroundWhite = #FFFFFF`, `CardWhite = #FFFFFF`, `TextDark = #0F172A`, `TextLight = #64748B`, `PinkPrimary = #F43F5E`, `PinkPrimaryContainer = #FFD9E2`, `OnPinkPrimaryContainer = #3E001D`, `AccentBlue = #3B82F6`, `PinkAccent = #F43F5E`, `BlackAccent = #18181B`, `PurplePrimary = #818CF8`, `IndigoPrimary = #6366F1`
- **`LightColorScheme` (`Theme.kt`)**: `primary = PinkPrimary`, `onPrimary = White`, `primaryContainer = PinkPrimaryContainer`, `onPrimaryContainer = OnPinkPrimaryContainer`, `secondary = NavyDark`, `onSecondary = White`, `tertiary = SlateDark`, `onTertiary = White`, `background = BackgroundWhite`, `onBackground = TextDark`, `surface = CardWhite`, `onSurface = TextDark` (remaining M3 slots = defaults)
- **XML `colors.xml`**:
  - Template/Core: `purple_200 = #FFBB86FC`, `purple_500 = #FF6200EE`, `purple_700 = #FF3700B3`, `teal_200 = #FF03DAC5`, `teal_700 = #FF018786`, `black = #FF000000`, `white = #FFFFFFFF`
  - Widget/App Palette: `navy_dark = #0F172A`, `navy_card = #1E293B`, `slate_dark = #334155`, `text_light = #64748B`, `text_muted = #94A3B8`, `pink_primary = #F43F5E`, `pink_accent = #FDA4AF`, `splash_pink_bg = #F43F5E`, `accent_blue = #3B82F6`, `green_success = #10B981`, `red_danger = #EF4444`
  - Light Widget: `widget_bg_light = #FFFFFF`, `widget_border_light = #E2E8F0`, `widget_pill_light = #F1F5F9`, `widget_text_dark = #0F172A`, `widget_text_muted = #64748B`, `widget_green = #15803D`, `widget_red = #B91C1C`
  - Heatmap Widget (dark): `widget_heatmap_bg = #000000`, `widget_heatmap_border = #141418`, `widget_heatmap_text = #F4F4F5`, `widget_heatmap_text_muted = #71717A`, `widget_heatmap_empty = #1B1B1F`, `widget_heatmap_accent = #F43F5E`

### Typography, Shapes, Spacing & Elevation
- **`Type.kt`**: `bodyLarge = TextStyle(FontFamily.Default, FontWeight.Normal, 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp)`; all other 14 M3 roles use defaults
- **Custom Fonts Outside Theme**: `plus_jakarta_sans.ttf` loaded via `Font(R.font.plus_jakarta_sans, ...)` only in `ui/MyGoalsScreen.kt:63` & `ui/goals/HabitHiveCanvas.kt:68`; `FontFamily.Serif` used inline in `ui/AiChatScreen.kt`
- **Spacing (`ui/Responsive.kt`)**: `horizontalPadding` = `14.dp` (<330dp) / `18.dp` (<360dp) / `24.dp`; `cardPadding` = `14.dp` / `16.dp` / `20.dp`; `sectionSpacing` = `12.dp` (<640dp H) / `16.dp`
- **Shapes & Elevation**: `NOT FOUND` as theme tokens; all radii & elevations applied inline

### Hardcoded Values Outside `ui/theme/` (Counts per Package)
| Package | `Color(0x...)` | Inline `TextStyle(...)` | `.dp` / `.sp` Literals |
|---|---|---|---|
| `ui` | 1,538 | 25 | 6,307 |
| `ui.chat` | 143 | 0 | 580 |
| `ui.paywall` | 101 | 0 | 205 |
| `ui.auth` | 88 | 2 | 232 |
| `ui.loans` | 59 | 1 | 265 |
| `ui.goals` | 31 | 0 | 4 |
| `ui.analytics` | 30 | 2 | 128 |
| `ui.subscription` | 0 | 0 | 36 |
| `(root)` (`MainActivity`) | 2 | 0 | 13 |
| **Total Outside Theme** | **1,992 (375 distinct hex)** | **30** | **7,770** |

---

## 3. SCREENS

### Totals by Type
- Named `*Screen` / `*Dialog` / `*Sheet` / `*Overlay` / `*Modal` / `View` destinations: **82** named screen/sheet/dialog/overlay composables (`38` top-level/step `Screen`, `34` `Sheet`/`BottomSheet`, `2` `Dialog` [`ImageCropEditorDialog` + `AlertDialog` in `AiChatScreen.kt:1730`], `1` `Overlay` [`SharedAvatarMorphOverlay`], `1` `Modal` [`SpendingVelocityShareModal`], plus `6` `SettingsMode` `*View` sub-views & `1` `MainContainer` shell)
- Inline M3 modal sites (`ModalBottomSheet(` / `AlertDialog(`): **69** (`68` `ModalBottomSheet`, `1` `AlertDialog`)

### Screen & Modal Inventory (`UNSURE`: distinct composables & animation counts use static AST/regex scan; git commits `NOT FOUND`)
| Name | Type | File | File Lines | Route / Entry Point | Distinct Composables | Anim Sites | Git Commits |
|---|---|---|---|---|---|---|---|
| `LanguageSelectionScreen` | Screen | `ui/LanguageSelectionScreen.kt:38` | 405 | `Screen.LanguageSelection` | 9 | 1 | NOT FOUND |
| `HearAboutUsScreen` | Screen | `ui/HearAboutUsScreen.kt:39` | 261 | `Screen.HearAboutUs` | 7 | 0 | NOT FOUND |
| `OnboardingScreen` | Screen | `ui/OnboardingScreen.kt:91` | 2,116 | `Screen.Onboarding` | 23 | 16 | NOT FOUND |
| `OnboardingFlashSaleScreen` | Screen | `ui/OnboardingFlashSaleScreen.kt:27` | 204 | Onboarding end step | 6 | 0 | NOT FOUND |
| `AuthScreen` | Screen | `ui/AuthScreen.kt:89` | 487 | `Screen.Auth` | 17 | 8 | NOT FOUND |
| `MainContainer` | Shell | `ui/PiggyLedgerApp.kt:518` | 1,424 | `Screen.MainContainer` | 14 | 7 | NOT FOUND |
| `DashboardScreen` | Screen | `ui/DashboardScreen.kt:64` | 1,514 | `Screen.Dashboard` (Tab 1) | 22 | 0 | NOT FOUND |
| `MyGoalsScreen` | Screen | `ui/MyGoalsScreen.kt:48` | 274 | `Screen.MyGoals` (Tab 2) | 9 | 0 | NOT FOUND |
| `LoansScreen` | Screen | `ui/LoansScreen.kt:94` | 668 | `Screen.Loans` (Tab 3) | 18 | 3 | NOT FOUND |
| `AccountsScreen` | Screen | `ui/AccountsScreen.kt:68` | 1,857 | `Screen.Accounts` (Tab 4) | 25 | 3 | NOT FOUND |
| `AnalyticsScreen` | Screen | `ui/AnalyticsScreen.kt:100` | 1,709 | `Screen.Analytics` (Tab 5) | 1 | 0 | NOT FOUND |
| `AiChatScreen` | Screen | `ui/AiChatScreen.kt:185` | 4,631 | `Screen.AiChat` (FAB) | 22 | 13 | NOT FOUND |
| `ChatHistoryFullScreen` | Overlay/Screen | `ui/AiChatScreen.kt:1035` | 4,631 | In `AiChatScreen` | 21 | 9 | NOT FOUND |
| `CreateGoalScreen` | Screen | `ui/CreateGoalScreen.kt:34` | 300 | `Screen.CreateGoal` | 11 | 0 | NOT FOUND |
| `GoalDetailScreen` | Screen | `ui/GoalDetailScreen.kt:98` | 1,234 | `Screen.GoalDetail(goalId)` | 15 | 0 | NOT FOUND |
| `DepositBottomSheet` | Sheet | `ui/DepositBottomSheet.kt:70` | 691 | From `GoalDetailScreen` | 11 | 7 | NOT FOUND |
| `AddLoanBottomSheet` | Sheet | `ui/AddLoanBottomSheet.kt:92` | 1,891 | From `LoansScreen` | 14 | 8 | NOT FOUND |
| `LoanDetailBottomSheet` | Sheet | `ui/loans/LoanDetailBottomSheet.kt:64` | 1,139 | From `LoansScreen` | 15 | 1 | NOT FOUND |
| `SharedAvatarMorphOverlay` | Overlay | `ui/loans/LoansOrbitalCarousel.kt:448` | 479 | From `LoansOrbitalCarousel` | 2 | 0 | NOT FOUND |
| `AddAccountScreen` | Screen | `ui/AddAccountScreen.kt:65` | 1,994 | `Screen.AddAccount` | 16 | 1 | NOT FOUND |
| `EditAccountScreen` | Screen | `ui/EditAccountScreen.kt:86` | 1,113 | `Screen.EditAccount(accountId)` | 21 | 0 | NOT FOUND |
| `AllTransactionsScreen` | Screen | `ui/AllTransactionsScreen.kt:60` | 1,031 | `Screen.AllTransactions(accountId)` | 20 | 0 | NOT FOUND |
| `AddTransactionScreen` | Sheet/Screen | `ui/AddTransactionScreen.kt:160` | 1,372 | `MainContainer`/`Dashboard`/`Accounts` | 15 | 5 | NOT FOUND |
| `Step0AmountScreen` | Sub-screen | `ui/AddTransactionScreen.kt:407` | 1,372 | `AddTransactionScreen` step 0 | 9 | 0 | NOT FOUND |
| `Step1CategoryArcWheelScreen` | Sub-screen | `ui/AddTransactionScreen.kt:646` | 1,372 | `AddTransactionScreen` step 1 | 9 | 0 | NOT FOUND |
| `Step2AccountSelectionScreen` | Sub-screen | `ui/AddTransactionScreen.kt:787` | 1,372 | `AddTransactionScreen` step 2 | 11 | 0 | NOT FOUND |
| `Step3DescriptionHintScreen` | Sub-screen | `ui/AddTransactionScreen.kt:902` | 1,372 | `AddTransactionScreen` step 3 | 8 | 0 | NOT FOUND |
| `Step4ConfirmationScreen` | Sub-screen | `ui/AddTransactionScreen.kt:1005` | 1,372 | `AddTransactionScreen` step 4 | 11 | 0 | NOT FOUND |
| `CreateCustomCategoryBottomSheet` | Sheet | `ui/AddTransactionScreen.kt:1181` | 1,372 | From `AddTransactionScreen` | 12 | 1 | NOT FOUND |
| `SpendingVelocityScreen` | Screen | `ui/SpendingVelocityScreen.kt:90` | 969 | `Screen.SpendingVelocityChart` | 2 | 0 | NOT FOUND |
| `SpendingVelocityShareModal` | Dialog/Modal | `ui/SpendingVelocityScreen.kt:770` | 969 | From `SpendingVelocityScreen` | 11 | 0 | NOT FOUND |
| `PendingTransactionsScreen` | Screen | `ui/PendingTransactionsScreen.kt:51` | 611 | `Screen.PendingTransactions` | 16 | 0 | NOT FOUND |
| `StreakAchievementsScreen` | Screen | `ui/StreakAchievementsScreen.kt:60` | 814 | `Screen.StreakAchievements` | 13 | 6 | NOT FOUND |
| `NotificationsScreen` | Screen | `ui/NotificationsScreen.kt:40` | 349 | `Screen.Notifications` | 13 | 0 | NOT FOUND |
| `ServicesHubScreen` | Screen | `ui/ServicesHubScreen.kt:33` | 175 | `Screen.ServicesHub` | 7 | 0 | NOT FOUND |
| `TransferMoneyScreen` | Screen | `ui/TransferMoneyScreen.kt:44` | 619 | `Screen.TransferMoney` | 15 | 2 | NOT FOUND |
| `AccountPickerBottomSheet` | Sheet | `ui/TransferMoneyScreen.kt:503` | 619 | From `TransferMoneyScreen` | 9 | 0 | NOT FOUND |
| `SubscriptionsScreen` | Screen | `ui/SubscriptionsScreen.kt:99` | 5,079 | `Screen.Subscriptions` | 19 | 0 | NOT FOUND |
| `SubscriptionOptionsBottomSheet` | Sheet | `ui/SubscriptionsScreen.kt:2145` | 5,079 | From `SubscriptionsScreen` | 9 | 0 | NOT FOUND |
| `AddSubscriptionSlideScreen` | Overlay/Screen | `ui/SubscriptionsScreen.kt:2463` | 5,079 | From `SubscriptionsScreen` | 22 | 5 | NOT FOUND |
| `PayNowConfirmationBottomSheet` | Sheet | `ui/SubscriptionsScreen.kt:4222` | 5,079 | From `SubscriptionsScreen` | 11 | 0 | NOT FOUND |
| `SubscriptionDetailScreen` | Screen | `ui/SubscriptionDetailScreen.kt:56` | 1,109 | From `SubscriptionsScreen` | 22 | 0 | NOT FOUND |
| `DeleteConfirmationBottomSheet` | Sheet | `ui/SubscriptionDetailScreen.kt:966` | 1,109 | From `SubscriptionDetailScreen` | 11 | 0 | NOT FOUND |
| `WealthCommoditiesScreen` | Screen | `ui/WealthCommoditiesScreen.kt:93` | 2,160 | `Screen.WealthCommodities` | 26 | 1 | NOT FOUND |
| `AssetActionMenuBottomSheet` | Sheet | `ui/WealthCommoditiesScreen.kt:1319` | 2,160 | From `WealthCommoditiesScreen` | 7 | 0 | NOT FOUND |
| `DeleteAssetConfirmationBottomSheet` | Sheet | `ui/WealthCommoditiesScreen.kt:1400` | 2,160 | From `WealthCommoditiesScreen` | 6 | 0 | NOT FOUND |
| `MultiStepAssetWizardBottomSheet` | Sheet | `ui/WealthCommoditiesScreen.kt:1497` | 2,160 | From `WealthCommoditiesScreen` | 15 | 1 | NOT FOUND |
| `SellAssetBottomSheet` | Sheet | `ui/WealthCommoditiesScreen.kt:1913` | 2,160 | From `WealthCommoditiesScreen` | 10 | 0 | NOT FOUND |
| `AssetTypePickerBottomSheet` | Sheet | `ui/WealthCommoditiesScreen.kt:2093` | 2,160 | From `WealthCommoditiesScreen` | 4 | 0 | NOT FOUND |
| `AssetDetailScreen` | Screen | `ui/AssetDetailScreen.kt:55` | 536 | `Screen.AssetDetail(assetId)` | 12 | 0 | NOT FOUND |
| `MarketCommodityDetailScreen` | Screen | `ui/MarketCommodityDetailScreen.kt:45` | 455 | `Screen.MarketCommodityDetail` | 12 | 0 | NOT FOUND |
| `SettingsScreen` | Screen | `ui/SettingsScreen.kt:207` | 3,002 | `Screen.Settings(modeName)` | 5 | 0 | NOT FOUND |
| `DetailSettingsView` | Sub-screen | `ui/SettingsScreen.kt:447` | 3,002 | `SettingsMode` router | 12 | 0 | NOT FOUND |
| `BackupSettingsView` | Sub-screen | `ui/BackupSettingsView.kt:50` | 931 | `SettingsMode.BACKUP` | 10 | 2 | NOT FOUND |
| `FeedbackSettingsView` | Sub-screen | `ui/FeedbackSettingsView.kt:52` | 334 | `SettingsMode.FEEDBACK` | 9 | 0 | NOT FOUND |
| `ProfileSettingsView` | Sub-screen | `ui/ProfileSettingsView.kt:185` | 1,072 | `SettingsMode.PROFILE` | 14 | 5 | NOT FOUND |
| `RateAppView` | Sub-screen | `ui/RateAppView.kt:215` | 996 | `SettingsMode.RATING` | 11 | 15 | NOT FOUND |
| `NotificationParserSettingsView` | Sub-screen | `ui/NotificationParserSettingsView.kt:47` | 476 | `SettingsMode.NOTIFICATION_PARSING` | 10 | 0 | NOT FOUND |
| `AddIdentifierBottomSheet` | Sheet | `ui/SettingsScreen.kt:2585` | 3,002 | From `SettingsScreen` | 11 | 0 | NOT FOUND |
| `ManageCustomKeywordsBottomSheet` | Sheet | `ui/SettingsScreen.kt:2740` | 3,002 | From `SettingsScreen` | 13 | 0 | NOT FOUND |
| `BiometricLockSetupScreen` | Sub-screen | `ui/SecuritySubScreens.kt:94` | 1,182 | `SettingsMode.BIOMETRIC_LOCK` | 1 | 0 | NOT FOUND |
| `ScreenProtectionSetupScreen` | Sub-screen | `ui/SecuritySubScreens.kt:159` | 1,182 | `SettingsMode.SCREEN_PROTECTION` | 1 | 0 | NOT FOUND |
| `LockTimeoutSetupScreen` | Sub-screen | `ui/SecuritySubScreens.kt:249` | 1,182 | `SettingsMode.LOCK_TIMEOUT` | 1 | 0 | NOT FOUND |
| `TimeoutWheelPickerSheet` | Sheet | `ui/SecuritySubScreens.kt:431` | 1,182 | From `LockTimeoutSetupScreen` | 7 | 0 | NOT FOUND |
| `AppLogosScreen` | Screen | `ui/AppLogosScreen.kt:61` | 377 | `Screen.AppLogos` / `SettingsMode.APP_LOGOS` | 1 | 0 | NOT FOUND |
| `AboutScreen` | Screen | `ui/AboutScreen.kt:99` | 849 | `Screen.About` | 17 | 0 | NOT FOUND |
| `DarkPinkWebViewScreen` | Sub-screen | `ui/AboutLicensesAndWebView.kt:263` | 782 | From `AboutScreen` | 9 | 0 | NOT FOUND |
| `OpenSourceLicensesScreen` | Sub-screen | `ui/AboutLicensesAndWebView.kt:497` | 782 | From `AboutScreen` | 10 | 0 | NOT FOUND |
| `PiggyProMembershipScreen` | Screen | `ui/PiggyProMembershipScreen.kt:103` | 886 | `SettingsMode.PRO` (Pro user) | 1 | 0 | NOT FOUND |
| `StatefulPiggyPaywallSheet` | Sheet | `ui/paywall/TelegramPaywallSheet.kt:99` | 736 | `PiggyLedgerApp` paywall trigger | 1 | 0 | NOT FOUND |
| `TelegramPaywallSheet` | Sheet | `ui/paywall/TelegramPaywallSheet.kt:157` | 736 | From `StatefulPiggyPaywallSheet` | 2 | 0 | NOT FOUND |
| `PaywallSingleSlideDemoSheet` | Sheet | `ui/paywall/TelegramPaywallSheet.kt:403` | 736 | Paywall feature preview | 8 | 0 | NOT FOUND |
| `CategoriesBreakdownSheet` | Sheet | `ui/analytics/InsightsSheets.kt:67` | 620 | From `AnalyticsScreen` | 9 | 0 | NOT FOUND |
| `AccountSelectorSheet` | Sheet | `ui/analytics/InsightsSheets.kt:252` | 620 | From `AnalyticsScreen` | 9 | 0 | NOT FOUND |
| `PeriodModeSheet` | Sheet | `ui/analytics/InsightsSheets.kt:387` | 620 | From `AnalyticsScreen` | 7 | 0 | NOT FOUND |
| `EditMonthlyBudgetSheet` | Sheet | `ui/analytics/InsightsSheets.kt:447` | 620 | From `AnalyticsScreen` | 6 | 0 | NOT FOUND |
| `CategoryLimitEditorSheet` | Sheet | `ui/analytics/InsightsSheets.kt:506` | 620 | From `AnalyticsScreen` | 9 | 0 | NOT FOUND |
| `LoanContactDetailSheet` | Sheet | `ui/chat/AiRichVisualBlocks.kt:326` | 1,315 | From AI rich loan card | 11 | 0 | NOT FOUND |
| `GoalHiveDetailSheet` | Sheet | `ui/chat/AiRichVisualBlocks.kt:775` | 1,315 | From AI rich goal card | 11 | 0 | NOT FOUND |
| `AccountRankDetailSheet` | Sheet | `ui/chat/AiRichVisualBlocks.kt:1127` | 1,315 | From AI rich account card | 10 | 0 | NOT FOUND |
| `BirthdayWheelPickerSheet` | Sheet | `ui/BirthdayWheelPickerSheet.kt:67` | 386 | Profile/Onboarding date edit | 12 | 0 | NOT FOUND |
| `CardColorPickerBottomSheet` | Sheet | `ui/CardColorPickerSheet.kt:117` | 630 | `AddAccount`/`EditAccount` | 16 | 4 | NOT FOUND |
| `ImageCropEditorDialog` | Dialog | `ui/ImageCropEditor.kt:121` | 1,235 | Avatar crop trigger | 2 | 0 | NOT FOUND |
| `ImageCropEditorScreen` | Full-screen | `ui/ImageCropEditor.kt:142` | 1,235 | Inside `ImageCropEditorDialog` | 17 | 7 | NOT FOUND |
| `AppPickerBottomSheet` | Sheet | `ui/InstalledAppPicker.kt:320` | 748 | Notification app link | 12 | 0 | NOT FOUND |
| `AccountLinkBottomSheet` | Sheet | `ui/InstalledAppPicker.kt:571` | 748 | Notification account link | 12 | 0 | NOT FOUND |
| `PermissionHealthBottomSheet` | Sheet | `ui/PermissionHealthBottomSheet.kt:173` | 630 | `PiggyLedgerApp` post-auth | 13 | 0 | NOT FOUND |
| `SignOutBottomSheet` | Sheet | `ui/SignOutBottomSheet.kt:55` | 390 | Drawer / `SettingsScreen` | 10 | 0 | NOT FOUND |
| `NotificationAccessPromptBottomSheet` | Sheet | `ui/SlideMessageChannel.kt:393` | 611 | Notification access prompt | 13 | 0 | NOT FOUND |
| `BirthdayPickerModal` / `AiChatScreen` AlertDialog | Sheet / Dialog | `ui/AiChatScreen.kt:1730` + inline modals | — | `AlertDialog` (1x) + 68 `ModalBottomSheet` sites | — | — | NOT FOUND |

### Screen Structure
- Core screens are large monoliths containing screen UI + local components + sheets in one file: `SubscriptionsScreen.kt` (5,079L), `AiChatScreen.kt` (4,631L), `SettingsScreen.kt` (3,002L), `WealthCommoditiesScreen.kt` (2,160L), `OnboardingScreen.kt` (2,116L), `AddAccountScreen.kt` (1,994L), `AddLoanBottomSheet.kt` (1,891L), `AccountsScreen.kt` (1,857L), `AnalyticsScreen.kt` (1,709L), `DashboardScreen.kt` (1,514L).
- Split feature subpackages exist for newer/extracted flows: `ui/auth/` (6 files), `ui/chat/` (5 files), `ui/paywall/` (7 files), `ui/analytics/` (5 files), `ui/loans/` (3 files), `ui/goals/` (2 files).

### Navigation Graph & Transitions
- **Library**: `androidx.navigation:navigation-compose` (`2.8.9`) with `@Serializable` routes (`ui/Screens.kt`, `ui/auth/AuthRoutesAndState.kt`).
- **Root `NavHost` (`ui/PiggyLedgerApp.kt:139`)** — default Navigation Compose transitions:
  - `Screen.LanguageSelection` -> `Screen.HearAboutUs` or `Screen.Auth`
  - `Screen.HearAboutUs` -> `Screen.Onboarding`
  - `Screen.Onboarding` -> `Screen.Auth`
  - `Screen.Auth` -> `Screen.MainContainer`
  - `Screen.MainContainer` -> `Screen.CreateGoal`, `Screen.GoalDetail`, `Screen.AddAccount`, `Screen.EditAccount`, `Screen.PendingTransactions`, `Screen.StreakAchievements`, `Screen.AiChat`, `Screen.Notifications`, `Screen.ServicesHub`, `Screen.TransferMoney`, `Screen.Subscriptions`, `Screen.WealthCommodities`, `Screen.AllTransactions`, `Screen.Settings(modeName)`, `Screen.AppLogos`, `Screen.About`, `Screen.SpendingVelocityChart`, `Screen.Auth` (sign-out)
  - `Screen.ServicesHub` -> `Screen.Subscriptions`, `Screen.WealthCommodities`
  - `Screen.WealthCommodities` -> `Screen.AssetDetail`, `Screen.MarketCommodityDetail`
  - `Screen.AllTransactions` -> `Screen.TransferMoney`
  - `Screen.Settings` -> `Screen.PendingTransactions`
- **Bottom-Tab `NavHost` (`MainContainer`, `ui/PiggyLedgerApp.kt:723`)** — default transitions, custom `FloatingNavBar`:
  - `Screen.Dashboard` <-> `Screen.MyGoals` <-> `Screen.Loans` <-> `Screen.Accounts` <-> `Screen.Analytics`
  - `Dashboard` -> `MyGoals`, `Loans`, `Accounts`, `Analytics` (tab switch); `Accounts` -> `AddAccount`, `EditAccount`, `TransferMoney`, `AllTransactions`; `Analytics` -> `SpendingVelocityChart`, `Settings(PRO)`
- **`AuthScreen` `NavHost` (`ui/AuthScreen.kt:135`)** — explicit slide+fade (`Left`/`Right` `tween(280)` + `fadeIn(tween(220))` / `fadeOut(tween(180))`):
  - `AuthWelcomeRoute` -> `AuthSignInGraph` (`SignInEmailStepRoute` -> `SignInOtpStepRoute`) or `AuthSignUpGraph` (`SignUpNameStepRoute` -> `SignUpEmailStepRoute` -> `SignUpPasswordStepRoute` -> `SignUpOtpStepRoute` -> `SignUpAvatarStepRoute` -> `SignUpPhoneStepRoute` -> `SignUpBirthDateStepRoute`), with cross-switch between `AuthSignInGraph` <-> `AuthSignUpGraph`
- **State-driven Sub-screen Routers (with `BackHandler`)**: `SettingsScreen` (`SettingsMode` enum stack: 15 modes), `OnboardingScreen` (10-page flow), `AddTransactionScreen` (5 steps), `SubscriptionsScreen` (list / calendar / search + slide overlay).

---

## 4. COMPONENT INVENTORY

- **Total Reusable `@Composable` Definitions (called >= 2 times outside own declaration)**: **77** (sorted descending, top 60 listed below; excludes lowercase `@Composable` utility functions? Included below where tagged `@Composable` and flagged `(helper)`).

| # | Name | File:Line | Calls | Params | M3 Wrapper / Replacement | Custom Drawn |
|---|---|---|---|---|---|---|
| 1 | `responsiveTextSize` | `ui/Responsive.kt:67` | 40 | 4 | (helper) | No |
| 2 | `BrandLogo` | `ui/LogoHelper.kt:404` | 22 | 5 | No | No |
| 3 | `SmoothKeypadPillButton` | `ui/AddLoanBottomSheet.kt:1569` | 20 | 4 | Wraps/replaces `Button` | `graphicsLayer` |
| 4 | `MetricTile` | `ui/chat/AiRichVisualBlocks.kt:1272` | 15 | 4 | No | No |
| 5 | `resolveCategoryDisplayName` | `ui/AddTransactionScreen.kt:111` | 13 | 1 | (helper) | No |
| 6 | `rememberResponsiveSpec` | `ui/Responsive.kt:52` | 9 | 0 | (helper) | No |
| 7 | `DetailRow` | `ui/AccountsScreen.kt:1545` | 9 | 3 | No | No |
| 8 | `SettingsItem` | `ui/SettingsScreen.kt:395` | 9 | 4 | Replaces `ListItem` | No |
| 9 | `DateWheelColumn` | `ui/BirthdayWheelPickerSheet.kt:265` | 8 | 3 | Custom picker wheel | No |
| 10 | `AuthMultiStepScaffold` | `ui/auth/AuthMultiStepComponents.kt:228` | 8 | 6 | Wraps `Scaffold` + `TopAppBar` | No |
| 11 | `HistorySheetActionRow` | `ui/AiChatScreen.kt:1864` | 8 | 3 | Replaces `ListItem` | No |
| 12 | `AiCollapsibleComponentCard` | `ui/chat/AiCollapsibleComponent.kt:80` | 7 | 4 | Wraps `Surface` / `Card` | No |
| 13 | `UseAnimationsLottieIcon` | `ui/auth/AuthMultiStepComponents.kt:105` | 6 | 5 | Wraps `Icon` (Lottie) | No |
| 14 | `InsightsCard` | `ui/AnalyticsScreen.kt:1017` | 6 | 3 | Wraps `Card` | No |
| 15 | `ModernRateCard` | `ui/WealthCommoditiesScreen.kt:886` | 6 | 5 | Wraps `Card` | No |
| 16 | `SubDetailRow` | `ui/chat/AiSubscriptionCardsBlock.kt:530` | 6 | 3 | No | No |
| 17 | `mapReminderToDisplay` | `ui/SubscriptionsScreen.kt:2619` | 6 | 1 | (helper) | No |
| 18 | `AuthMinimalTextField` | `ui/auth/AuthMultiStepComponents.kt:483` | 5 | 2 | Replaces `OutlinedTextField` | No |
| 19 | `BottomSheetOptionCard` | `ui/SubscriptionsScreen.kt:2377` | 5 | 5 | Wraps `Card` / `ListItem` | No |
| 20 | `DetailItem` | `ui/AssetDetailScreen.kt:527` | 5 | 3 | No | No |
| 21 | `InvestmentDetailRow` | `ui/chat/AiInvestmentsAndCommodityBlocks.kt:576` | 5 | 3 | No | No |
| 22 | `OptionSheetRow` | `ui/SubscriptionsScreen.kt:2297` | 5 | 7 | Replaces `ListItem` | No |
| 23 | `ProBenefitRow` | `ui/PiggyProMembershipScreen.kt:772` | 5 | 4 | No | No |
| 24 | `AppPackageIcon` | `ui/InstalledAppPicker.kt:162` | 4 | 3 | Wraps `Image` | No |
| 25 | `ProfileAvatarCircle` | `ui/loans/LoansOrbitalCarousel.kt:97` | 4 | 6 | Wraps `Surface` | `Canvas` / `drawBehind` |
| 26 | `AboutMenuRow` | `ui/AboutScreen.kt:639` | 4 | 8 | Replaces `ListItem` | No |
| 27 | `PermissionToggleRow` | `ui/PermissionHealthBottomSheet.kt:518` | 4 | 6 | Replaces `ListItem` + `Switch` | No |
| 28 | `SectionCard` | `ui/EditAccountScreen.kt:60` | 4 | 2 | Wraps `Card` | No |
| 29 | `PinkLightStromalBackground` | `ui/SecuritySubScreens.kt:785` | 3 | 2 | Background decorator | `Canvas` |
| 30 | `CompactCommodityStatTile` | `ui/chat/AiInvestmentsAndCommodityBlocks.kt:894` | 3 | 5 | Wraps `Card` | No |
| 31 | `DemoAccountRow` | `ui/paywall/PaywallPhoneDemos.kt:432` | 3 | 4 | No | No |
| 32 | `DetailInfoRow` | `ui/loans/LoanDetailBottomSheet.kt:675` | 3 | 2 | No | No |
| 33 | `FloatingCapsuleCircleButton` | `ui/SubscriptionsScreen.kt:1806` | 3 | 5 | Replaces `IconButton` / `FAB` | No |
| 34 | `GoalOverviewInfoRow` | `ui/GoalDetailScreen.kt:635` | 3 | 3 | No | No |
| 35 | `HeaderCircleIconButton` | `ui/LoansScreen.kt:645` | 3 | 1 | Replaces `IconButton` | No |
| 36 | `MarketStatCard` | `ui/MarketCommodityDetailScreen.kt:238` | 3 | 5 | Wraps `Card` | No |
| 37 | `MinimalFilterPill` | `ui/AllTransactionsScreen.kt:900` | 3 | 3 | Replaces `FilterChip` | No |
| 38 | `PreviewCategoryItem` | `ui/BackupSettingsView.kt:765` | 3 | 5 | No | No |
| 39 | `ProfileFieldCard` | `ui/ProfileSettingsView.kt:921` | 3 | 3 | Wraps `Card` | No |
| 40 | `TimelineItem` | `ui/SubscriptionDetailScreen.kt:841` | 3 | 8 | No | `Canvas` |
| 41 | `AddTransactionScreen` | `ui/AddTransactionScreen.kt:160` | 2 | 4 | Screen / Sheet | No |
| 42 | `AppLogosScreen` | `ui/AppLogosScreen.kt:61` | 2 | 2 | Screen | No |
| 43 | `AppPickerBottomSheet` | `ui/InstalledAppPicker.kt:320` | 2 | 3 | Wraps `ModalBottomSheet` | No |
| 44 | `CardColorPickerBottomSheet` | `ui/CardColorPickerSheet.kt:117` | 2 | 2 | Wraps `ModalBottomSheet` | No |
| 45 | `ImageCropEditorDialog` | `ui/ImageCropEditor.kt:121` | 2 | 2 | Wraps `Dialog` | No |
| 46 | `IncomeNetDualBarChart` | `ui/analytics/InsightsCharts.kt:153` | 2 | 3 | Chart | `Canvas` |
| 47 | `NotificationAutomationSection` | `ui/InstalledAppPicker.kt:193` | 2 | 3 | Settings block | No |
| 48 | `PiggyLedgerTheme` | `ui/theme/Theme.kt:28` | 2 | 1 | Wraps `MaterialTheme` | No |
| 49 | `SegmentedCategoryBar` | `ui/analytics/InsightsCharts.kt:225` | 2 | 2 | Chart | `Canvas` |
| 50 | `SpentCapsuleBarChart` | `ui/analytics/InsightsCharts.kt:38` | 2 | 6 | Chart | `Canvas` |
| 51 | `StatefulPiggyPaywallSheet` | `ui/paywall/TelegramPaywallSheet.kt:99` | 2 | 3 | Wraps `ModalBottomSheet` | No |
| 52 | `AssetTypeOption` | `ui/WealthCommoditiesScreen.kt:2130` | 2 | 5 | No | No |
| 53 | `AuthOtpVerificationStep` | `ui/auth/AuthSignInSteps.kt:194` | 2 | 5 | Multi-step auth screen | No |
| 54 | `BudgetMetricPill` | `ui/AnalyticsScreen.kt:1227` | 2 | 6 | Replaces `AssistChip` | No |
| 55 | `ConnectionErrorCard` | `ui/AiChatScreen.kt:4406` | 2 | 4 | Wraps `Card` | No |
| 56 | `CurrencyAmountText` | `ui/AnalyticsScreen.kt:1038` | 2 | 6 | Wraps `Text` | No |
| 57 | `EditorNavTabButton` | `ui/ImageCropEditor.kt:983` | 2 | 4 | Replaces `NavigationBarItem` | No |
| 58 | `ExportOptionRow` | `ui/BackupSettingsView.kt:897` | 2 | 3 | Replaces `ListItem` | No |
| 59 | `FormattedMarkdownText` | `ui/AiChatScreen.kt:3199` | 2 | 1 | Wraps Markdown `Text` | No |
| 60 | `LanguageOption` | `ui/LanguageSelectionScreen.kt:314` | 2 | 8 | Replaces `ListItem` | No |

---

## 5. ANIMATION & MOTION INVENTORY

- **Organization**: Motion specs are **scattered inline** across 35+ UI files (`NOT FOUND`: centralized `MotionTokens`/`AnimSpecs` constants object). `MainActivity.kt:85-86` has unused `animateFloatAsState`/`tween` imports.

### All Call Sites (394 total across `app/src/main/java`)
| File:Line | API | What | Spec | Composable |
|---|---|---|---|---|
| `ui/AccountsScreen.kt:740` | `tween` | float/progress | `tween(800, FastOutSlowInEasing)` | `AccountsScreen` |
| `ui/AccountsScreen.kt:771` | `graphicsLayer` | alpha | `-` | `AccountsScreen` |
| `ui/AccountsScreen.kt:1697` | `AnimatedVisibility` | alpha | `-` | `MorphingButton` |
| `ui/AccountsScreen.kt:1755` | `graphicsLayer` | alpha | `-` | `BackgroundSpendingChart` |
| `ui/AddAccountScreen.kt:235` | `AnimatedContent` | visibility/content | `-` | `AddAccountScreen` |
| `ui/AddLoanBottomSheet.kt:254` | `AnimatedContent` | alpha | `tween(300)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:257` | `tween` | alpha | `tween(300)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:257` | `tween` | alpha | `tween(200)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:431` | `AnimatedContent` | visibility/content | `tween(220)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:435` | `tween` | alpha | `tween(220)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:436` | `tween` | alpha | `tween(180)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:438` | `tween` | alpha | `tween(220)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:439` | `tween` | alpha | `tween(180)` | `AddLoanBottomSheet` |
| `ui/AddLoanBottomSheet.kt:1403` | `Animatable` | offset | `-` | `SwipeRightToConfirmBar` |
| `ui/AddLoanBottomSheet.kt:1451` | `pointerInput` | offset | `-` | `SwipeRightToConfirmBar` |
| `ui/AddLoanBottomSheet.kt:1452` | `detectHorizontalDragGestures` | offset | `spring(StiffnessMediumLow)` | `SwipeRightToConfirmBar` |
| `ui/AddLoanBottomSheet.kt:1458` | `spring` | offset | `spring(StiffnessMediumLow)` | `SwipeRightToConfirmBar` |
| `ui/AddLoanBottomSheet.kt:1466` | `spring` | offset | `spring(DampingRatioMediumBouncy)` | `SwipeRightToConfirmBar` |
| `ui/AddLoanBottomSheet.kt:1579` | `animateFloatAsState` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadPillButton` |
| `ui/AddLoanBottomSheet.kt:1581` | `spring` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadPillButton` |
| `ui/AddLoanBottomSheet.kt:1588` | `animateColorAsState` | color | `tween(100)` | `SmoothKeypadPillButton` |
| `ui/AddLoanBottomSheet.kt:1590` | `tween` | color | `tween(100)` | `SmoothKeypadPillButton` |
| `ui/AddLoanBottomSheet.kt:1598` | `graphicsLayer` | scale | `-` | `SmoothKeypadPillButton` |
| `ui/AddLoanBottomSheet.kt:1632` | `animateFloatAsState` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadIconButton` |
| `ui/AddLoanBottomSheet.kt:1634` | `spring` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadIconButton` |
| `ui/AddLoanBottomSheet.kt:1641` | `animateColorAsState` | color | `tween(100)` | `SmoothKeypadIconButton` |
| `ui/AddLoanBottomSheet.kt:1643` | `tween` | color | `tween(100)` | `SmoothKeypadIconButton` |
| `ui/AddLoanBottomSheet.kt:1651` | `graphicsLayer` | scale | `-` | `SmoothKeypadIconButton` |
| `ui/AddTransactionScreen.kt:268` | `AnimatedContent` | visibility/content | `tween(300)` | `AddTransactionScreen` |
| `ui/AddTransactionScreen.kt:272` | `tween` | offset | `tween(300)` | `AddTransactionScreen` |
| `ui/AddTransactionScreen.kt:273` | `tween` | offset | `tween(300)` | `AddTransactionScreen` |
| `ui/AddTransactionScreen.kt:275` | `tween` | offset | `tween(300)` | `AddTransactionScreen` |
| `ui/AddTransactionScreen.kt:276` | `tween` | offset | `tween(300)` | `AddTransactionScreen` |
| `ui/AddTransactionScreen.kt:1240` | `AnimatedContent` | visibility/content | `-` | `CreateCustomCategoryBottomSheet` |
| `ui/AiChatScreen.kt:302` | `AnimatedVisibility` | alpha | `tween(420)` / `tween(460)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:304` | `tween` | alpha | `tween(420)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:305` | `tween` | alpha | `tween(460)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:553` | `AnimatedVisibility` | alpha/offset | `tween(180)` / `tween(220)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:555` | `tween` (x2) | alpha/offset | `tween(180)`, `tween(220)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:556` | `tween` (x2) | alpha/offset | `tween(160)`, `tween(180)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:913` | `AnimatedVisibility` | offset/alpha | `tween(320, FastOutSlowInEasing)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:916` | `tween` | offset | `tween(320, FastOutSlowInEasing)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:918` | `tween` | alpha | `tween(240)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:920` | `tween` | offset | `tween(260, FastOutSlowInEasing)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:922` | `tween` | alpha | `tween(180)` | `AiChatScreen` |
| `ui/AiChatScreen.kt:963` | `rememberInfiniteTransition` | alpha/scale | `infiniteRepeatable(tween(700))` | `GeminiSparkleIcon` |
| `ui/AiChatScreen.kt:968` | `infiniteRepeatable` | alpha | `tween(700, FastOutSlowInEasing)` | `GeminiSparkleIcon` |
| `ui/AiChatScreen.kt:969` | `tween` | alpha | `tween(700, FastOutSlowInEasing)` | `GeminiSparkleIcon` |
| `ui/AiChatScreen.kt:982` | `infiniteRepeatable` | scale | `tween(700, FastOutSlowInEasing)` | `GeminiSparkleIcon` |
| `ui/AiChatScreen.kt:983` | `tween` | scale | `tween(700, FastOutSlowInEasing)` | `GeminiSparkleIcon` |
| `ui/AiChatScreen.kt:995` | `graphicsLayer` | alpha | `-` | `GeminiSparkleIcon` |
| `ui/AiChatScreen.kt:1290` | `animateItem` | alpha/placement | `tween(220)` / `spring(LowBouncy)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1291` | `tween` | alpha | `tween(220)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1292` | `tween` | alpha | `tween(180)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1293` | `spring` | placement | `spring(StiffnessMediumLow, LowBouncy)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1307` | `animateItem` | alpha/placement | `tween(240)` / `spring(NoBouncy)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1308` | `tween` | alpha | `tween(240)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1309` | `tween` | alpha | `tween(180)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1310` | `spring` | placement | `spring(StiffnessMediumLow, NoBouncy)` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1315` | `graphicsLayer` | transform | `-` | `ChatHistoryFullScreen` |
| `ui/AiChatScreen.kt:1971` | `AnimatedContent` | alpha/offset | `tween(220)` / `tween(180)` | `ThinkingIndicator` |
| `ui/AiChatScreen.kt:1974` | `tween` (x2) | alpha/offset | `tween(220)`, `tween(220)` | `ThinkingIndicator` |
| `ui/AiChatScreen.kt:1975` | `tween` (x2) | alpha/offset | `tween(180)`, `tween(180)` | `ThinkingIndicator` |
| `ui/AiChatScreen.kt:1997` | `animateFloatAsState` | rotation | `tween(200)` | `ClaudeToolStepCard` |
| `ui/AiChatScreen.kt:1999` | `tween` | rotation | `tween(200)` | `ClaudeToolStepCard` |
| `ui/AiChatScreen.kt:2021` | `animateContentSize` | size | `tween(220)` | `ClaudeToolStepCard` |
| `ui/AiChatScreen.kt:2021` | `tween` | size | `tween(220)` | `ClaudeToolStepCard` |
| `ui/AiChatScreen.kt:2098` | `AnimatedVisibility` | size/alpha | `-` | `ClaudeToolStepCard` |
| `ui/AiChatScreen.kt:2168` | `animateFloatAsState` | rotation | `tween(220)` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2170` | `tween` | rotation | `tween(220)` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2203` | `animateContentSize` | size | `tween(240)` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2203` | `tween` | size | `tween(240)` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2247` | `AnimatedContent` | alpha/offset | `tween(180)` / `tween(140)` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2250` | `tween` (x2) | alpha/offset | `tween(180)`, `tween(180)` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2251` | `tween` (x2) | alpha/offset | `tween(140)`, `tween(140)` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2279` | `AnimatedVisibility` | size/alpha | `-` | `ToolCallActivityCard` |
| `ui/AiChatScreen.kt:2342` | `AnimatedVisibility` | size/alpha | `-` | `ToolStepTimelineRow` |
| `ui/AiChatScreen.kt:2523` | `AnimatedVisibility` | alpha/offset | `tween(600)` | `EmptyChatState` |
| `ui/AiChatScreen.kt:2525` | `tween` (x2) | alpha/offset | `tween(600)`, `tween(600)` | `EmptyChatState` |
| `ui/AssetDetailScreen.kt:299` | `pointerInput` | gesture | `-` | `AssetTrendChart` |
| `ui/AssetDetailScreen.kt:300` | `detectTapGestures` | tap | `-` | `AssetTrendChart` |
| `ui/AssetDetailScreen.kt:302` | `detectTapGestures` (return) | tap | `-` | `AssetTrendChart` |
| `ui/AuthScreen.kt:141` | `tween` | offset | `tween(280)` | `AuthScreen` |
| `ui/AuthScreen.kt:142` | `tween` | alpha | `tween(220)` | `AuthScreen` |
| `ui/AuthScreen.kt:147` | `tween` | offset | `tween(280)` | `AuthScreen` |
| `ui/AuthScreen.kt:148` | `tween` | alpha | `tween(180)` | `AuthScreen` |
| `ui/AuthScreen.kt:153` | `tween` | offset | `tween(280)` | `AuthScreen` |
| `ui/AuthScreen.kt:154` | `tween` | alpha | `tween(220)` | `AuthScreen` |
| `ui/AuthScreen.kt:159` | `tween` | offset | `tween(280)` | `AuthScreen` |
| `ui/AuthScreen.kt:160` | `tween` | alpha | `tween(180)` | `AuthScreen` |
| `ui/BackupSettingsView.kt:149` | `animateColorAsState` | color | `tween(400)` | `BackupSettingsView` |
| `ui/BackupSettingsView.kt:156` | `tween` | color | `tween(400)` | `BackupSettingsView` |
| `ui/BackupSettingsView.kt:561` | `rememberInfiniteTransition` | rotation | `infiniteRepeatable(tween(1500))` | `ImportScanningView` |
| `ui/BackupSettingsView.kt:565` | `infiniteRepeatable` | rotation | `tween(1500, LinearEasing)` | `ImportScanningView` |
| `ui/BackupSettingsView.kt:566` | `tween` | rotation | `tween(1500, LinearEasing)` | `ImportScanningView` |
| `ui/CardColorPickerSheet.kt:325` | `AnimatedVisibility` | visibility | `-` | `CardColorPickerBottomSheet` |
| `ui/CardColorPickerSheet.kt:420` | `AnimatedVisibility` | visibility | `-` | `CardColorPickerBottomSheet` |
| `ui/CardColorPickerSheet.kt:458` | `pointerInput` | gesture | `-` | `CardColorPickerBottomSheet` |
| `ui/CardColorPickerSheet.kt:459` | `detectTapGestures` | tap | `-` | `CardColorPickerBottomSheet` |
| `ui/DashboardScreen.kt:1088` | `graphicsLayer` | alpha/scale | `-` | `VirtualCardsWidget` |
| `ui/DashboardScreen.kt:1115` | `AnimatedContent` | content | `-` | `VirtualCardsWidget` |
| `ui/DepositBottomSheet.kt:113` | `AnimatedContent` | alpha | `tween(300)` / `tween(200)` | `DepositBottomSheet` |
| `ui/DepositBottomSheet.kt:116` | `tween` (x2) | alpha | `tween(300)`, `tween(200)` | `DepositBottomSheet` |
| `ui/DepositBottomSheet.kt:260` | `animateColorAsState` | color | `tween(200)` | `DepositBottomSheet` |
| `ui/DepositBottomSheet.kt:262` | `tween` | color | `tween(200)` | `DepositBottomSheet` |
| `ui/DepositBottomSheet.kt:265` | `animateColorAsState` | color | `tween(200)` | `DepositBottomSheet` |
| `ui/DepositBottomSheet.kt:267` | `tween` | color | `tween(200)` | `DepositBottomSheet` |
| `ui/DepositBottomSheet.kt:418` | `Animatable` | offset | `-` | `SwipeRightToConfirmBar` |
| `ui/DepositBottomSheet.kt:466` | `pointerInput` | offset | `-` | `SwipeRightToConfirmBar` |
| `ui/DepositBottomSheet.kt:467` | `detectHorizontalDragGestures` | offset | `spring(StiffnessMediumLow)` | `SwipeRightToConfirmBar` |
| `ui/DepositBottomSheet.kt:474` | `spring` | offset | `spring(StiffnessMediumLow)` | `SwipeRightToConfirmBar` |
| `ui/DepositBottomSheet.kt:484` | `spring` | offset | `spring(DampingRatioMediumBouncy)` | `SwipeRightToConfirmBar` |
| `ui/DepositBottomSheet.kt:601` | `animateFloatAsState` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadPillButton` |
| `ui/DepositBottomSheet.kt:603` | `spring` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadPillButton` |
| `ui/DepositBottomSheet.kt:610` | `animateColorAsState` | color | `tween(100)` | `SmoothKeypadPillButton` |
| `ui/DepositBottomSheet.kt:612` | `tween` | color | `tween(100)` | `SmoothKeypadPillButton` |
| `ui/DepositBottomSheet.kt:620` | `graphicsLayer` | scale | `-` | `SmoothKeypadPillButton` |
| `ui/DepositBottomSheet.kt:654` | `animateFloatAsState` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadIconButton` |
| `ui/DepositBottomSheet.kt:656` | `spring` | scale | `spring(StiffnessMediumLow, MediumBouncy)` | `SmoothKeypadIconButton` |
| `ui/DepositBottomSheet.kt:663` | `animateColorAsState` | color | `tween(100)` | `SmoothKeypadIconButton` |
| `ui/DepositBottomSheet.kt:665` | `tween` | color | `tween(100)` | `SmoothKeypadIconButton` |
| `ui/DepositBottomSheet.kt:673` | `graphicsLayer` | scale | `-` | `SmoothKeypadIconButton` |
| `ui/ExpressiveLoadingIndicator.kt:99` | `rememberInfiniteTransition` | progress/rotation | `infiniteRepeatable(tween(3200))` | `ExpressiveLoadingIndicator` |
| `ui/ExpressiveLoadingIndicator.kt:105` | `infiniteRepeatable` | progress | `tween(3200, LinearEasing)` | `ExpressiveLoadingIndicator` |
| `ui/ExpressiveLoadingIndicator.kt:106` | `tween` | progress | `tween(3200, LinearEasing)` | `ExpressiveLoadingIndicator` |
| `ui/ExpressiveLoadingIndicator.kt:116` | `infiniteRepeatable` | rotation | `tween(3200, LinearEasing)` | `ExpressiveLoadingIndicator` |
| `ui/ExpressiveLoadingIndicator.kt:117` | `tween` | rotation | `tween(3200, LinearEasing)` | `ExpressiveLoadingIndicator` |
| `ui/FinancialStressSlide.kt:257` | `Animatable` | progress | `tween(900)` | `TangledScribbleCanvas` |
| `ui/FinancialStressSlide.kt:262` | `tween` | progress | `tween(900)` | `TangledScribbleCanvas` |
| `ui/ImageCropEditor.kt:178` | `animateFloatAsState` | rotation | `tween(250)` | `ImageCropEditorScreen` |
| `ui/ImageCropEditor.kt:180` | `tween` | rotation | `tween(250)` | `ImageCropEditorScreen` |
| `ui/ImageCropEditor.kt:721` | `pointerInput` | scale/pan | `-` | `ImageCropEditorScreen` |
| `ui/ImageCropEditor.kt:734` | `pointerInput` | tap/gesture | `-` | `ImageCropEditorScreen` |
| `ui/ImageCropEditor.kt:751` | `graphicsLayer` | scale/offset | `-` | `ImageCropEditorScreen` |
| `ui/ImageCropEditor.kt:771` | `pointerInput` | offset | `-` | `ImageCropEditorScreen` |
| `ui/ImageCropEditor.kt:772` | `detectDragGestures` | offset | `-` | `ImageCropEditorScreen` |
| `ui/ImageCropEditor.kt:990` | `animateColorAsState` | color | `-` | `EditorNavTabButton` |
| `ui/ImageCropEditor.kt:994` | `animateColorAsState` | color | `-` | `EditorNavTabButton` |
| `ui/LanguageSelectionScreen.kt:178` | `AnimatedVisibility` | visibility | `-` | `LanguageSelectionScreen` |
| `ui/LiveActionTtsPlayerBar.kt:172` | `Animatable` | bar height | `tween(120 + idx%4*40)` | `LiveAudioWaveformVisualizer` |
| `ui/LiveActionTtsPlayerBar.kt:188` | `tween` | bar height | `tween(120 + (index%4)*40, FastOutSlowInEasing)` | `LiveAudioWaveformVisualizer` |
| `ui/LiveActionTtsPlayerBar.kt:200` | `tween` | bar reset | `tween(200, LinearEasing)` | `LiveAudioWaveformVisualizer` |
| `ui/LoansScreen.kt:159` | `Animatable` | offset | `-` | `LoansScreen` |
| `ui/LoansScreen.kt:164` | `Animatable` | morph progress | `tween(480, CubicBezierEasing)` | `LoansScreen` |
| `ui/LoansScreen.kt:180` | `tween` | morph progress | `tween(480, CubicBezier(0.22,1,0.36,1))` | `LoansScreen` |
| `ui/MarketCommodityDetailScreen.kt:308` | `pointerInput` | gesture | `-` | `MarketCommodityChart` |
| `ui/MarketCommodityDetailScreen.kt:309` | `detectTapGestures` | tap | `-` | `MarketCommodityChart` |
| `ui/MarketCommodityDetailScreen.kt:311` | `detectTapGestures` (return) | tap | `-` | `MarketCommodityChart` |
| `ui/NotificationsScreen.kt:280` | `animateColorAsState` | bg color | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:282` | `tween` | bg color | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:285` | `animateColorAsState` | border color | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:287` | `tween` | border color | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:290` | `animateColorAsState` | icon bg | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:292` | `tween` | icon bg | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:295` | `animateColorAsState` | icon tint | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:297` | `tween` | icon tint | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:300` | `animateColorAsState` | text color | `tween(400)` | `NotificationCard` |
| `ui/NotificationsScreen.kt:302` | `tween` | text color | `tween(400)` | `NotificationCard` |
| `ui/OnboardingScreen.kt:373` | `Crossfade` | screen/step | `-` | `OnboardingScreen` |
| `ui/OnboardingScreen.kt:1476` | `Animatable` | progress | `tween(duration)` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1494` | `tween` | progress | `tween(duration)` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1583` | `AnimatedVisibility` | scale/alpha | `spring(DampingRatioMediumBouncy)` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1585` | `spring` | scale | `spring(DampingRatioMediumBouncy)` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1604` | `AnimatedVisibility` | visibility | `-` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1620` | `AnimatedVisibility` | visibility | `-` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1651` | `AnimatedVisibility` | visibility | `-` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1669` | `AnimatedVisibility` | visibility | `-` | `OnboardingBuildingPlanSlide` |
| `ui/OnboardingScreen.kt:1727` | `Animatable` | float/progress | `tween(800)` | `OnboardingPreviewSlide` |
| `ui/OnboardingScreen.kt:1728` | `Animatable` | float/progress | `tween(800)` | `OnboardingPreviewSlide` |
| `ui/OnboardingScreen.kt:1730` | `tween` | float/progress | `tween(800)` | `OnboardingPreviewSlide` |
| `ui/OnboardingScreen.kt:1734` | `tween` | float/progress | `tween(800)` | `OnboardingPreviewSlide` |
| `ui/OnboardingScreen.kt:1786` | `graphicsLayer` | alpha/scale | `-` | `OnboardingPreviewSlide` |
| `ui/OnboardingScreen.kt:1825` | `graphicsLayer` | alpha/scale | `-` | `OnboardingPreviewSlide` |
| `ui/OnboardingScreen.kt:1993` | `animateFloatAsState` | progress | `tween(700)` | `ProgressNextButton` |
| `ui/OnboardingScreen.kt:1995` | `tween` | progress | `tween(700)` | `ProgressNextButton` |
| `ui/PiggyLedgerApp.kt:601` | `Animatable` | drawer progress | `spring(NoBouncy, 950f)` | `MainContainer` |
| `ui/PiggyLedgerApp.kt:604` | `spring` | drawer progress | `spring<Float>(NoBouncy, 950f, 0.002f)` | `MainContainer` |
| `ui/PiggyLedgerApp.kt:655` | `pointerInput` | drawer drag | `-` | `MainContainer` |
| `ui/PiggyLedgerApp.kt:656` | `detectHorizontalDragGestures` | drawer drag | `-` | `MainContainer` |
| `ui/PiggyLedgerApp.kt:709` | `graphicsLayer` | scale/offset/rotY | `-` | `MainContainer` |
| `ui/PiggyLedgerApp.kt:858` | `graphicsLayer` | alpha/offset | `-` | `MainContainer` |
| `ui/PiggyLedgerApp.kt:876` | `AnimatedVisibility` | alert slide/alpha | `-` | `MainContainer` |
| `ui/PiggyProMembershipScreen.kt:649` | `graphicsLayer` | rotationZ (-13f) | `-` | `PiggyProPlusEmblem` |
| `ui/PiggyProMembershipScreen.kt:670` | `graphicsLayer` | rotationZ (-13f) | `-` | `PiggyProPlusEmblem` |
| `ui/ProfileSettingsView.kt:520` | `rememberInfiniteTransition` | ambient motion | `infiniteRepeatable(tween(8000/12000))` | `ProfileSettingsView` |
| `ui/ProfileSettingsView.kt:524` | `infiniteRepeatable` | ambient phase 1 | `tween(8000, FastOutSlowInEasing)` | `ProfileSettingsView` |
| `ui/ProfileSettingsView.kt:525` | `tween` | ambient phase 1 | `tween(8000, FastOutSlowInEasing)` | `ProfileSettingsView` |
| `ui/ProfileSettingsView.kt:533` | `infiniteRepeatable` | ambient phase 2 | `tween(12000, FastOutSlowInEasing)` | `ProfileSettingsView` |
| `ui/ProfileSettingsView.kt:534` | `tween` | ambient phase 2 | `tween(12000, FastOutSlowInEasing)` | `ProfileSettingsView` |
| `ui/ProfileSettingsView.kt:750` | `AnimatedVisibility` | save banner | `-` | `ProfileSettingsView` |
| `ui/RateAppView.kt:231` | `Animatable` | rotation | `-` | `RateAppView` |
| `ui/RateAppView.kt:232` | `Animatable` | scale | `-` | `RateAppView` |
| `ui/RateAppView.kt:249` | `animateFloatAsState` | scale | `spring(MediumBouncy, Low)` | `RateAppView` |
| `ui/RateAppView.kt:255` | `spring` | scale | `spring(MediumBouncy, StiffnessLow)` | `RateAppView` |
| `ui/RateAppView.kt:259` | `animateFloatAsState` | alpha | `tween(300, FastOutSlowInEasing)` | `RateAppView` |
| `ui/RateAppView.kt:261` | `tween` | alpha | `tween(300, FastOutSlowInEasing)` | `RateAppView` |
| `ui/RateAppView.kt:395` | `AnimatedContent` | alpha/offset/scale | `tween(240)` / `tween(120)` | `RateAppView` |
| `ui/RateAppView.kt:398` | `tween` (x3) | alpha/offset/scale | `tween(240)` | `RateAppView` |
| `ui/RateAppView.kt:399` | `tween` | alpha | `tween(120)` | `RateAppView` |
| `ui/RateAppView.kt:486` | `keyframes` | rotation | `keyframes { ... }` | `RateAppView` |
| `ui/RateAppView.kt:497` | `keyframes` | scale | `keyframes { ... }` | `RateAppView` |
| `ui/RateAppView.kt:570` | `tween` | color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:571` | `animateColorAsState` | primary core color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:572` | `animateColorAsState` | primary mid color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:573` | `animateColorAsState` | primary edge color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:574` | `animateColorAsState` | secondary core color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:575` | `animateColorAsState` | secondary mid color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:576` | `animateColorAsState` | secondary edge color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:577` | `animateColorAsState` | shadow color | `tween<Color>(420, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:578` | `animateFloatAsState` | lobe ratio | `tween(360, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:580` | `tween` | lobe ratio | `tween(360, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:584` | `rememberInfiniteTransition` | ambient float/scale | `infiniteRepeatable(...)` | `DuoFluidStar` |
| `ui/RateAppView.kt:588` | `infiniteRepeatable` | float X | `tween(3500, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:589` | `tween` | float X | `tween(3500, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:597` | `infiniteRepeatable` | scale | `tween(3500, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:598` | `tween` | scale | `tween(3500, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:606` | `infiniteRepeatable` | float Y | `tween(4250, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:607` | `tween` | float Y | `tween(4250, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:615` | `infiniteRepeatable` | secondary scale | `tween(4250, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:616` | `tween` | secondary scale | `tween(4250, FastOutSlowInEasing)` | `DuoFluidStar` |
| `ui/RateAppView.kt:626` | `graphicsLayer` | scale/offset | `-` | `DuoFluidStar` |
| `ui/RateAppView.kt:666` | `graphicsLayer` | scale/offset | `-` | `DuoFluidStar` |
| `ui/RateAppView.kt:702` | `graphicsLayer` | scale/offset | `-` | `DuoFluidStar` |
| `ui/RateAppView.kt:771` | `Animatable` | slider progress | `spring(0.62f, StiffnessMediumLow)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:778` | `spring` | slider progress | `spring(0.62f, StiffnessMediumLow)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:787` | `animateColorAsState` | slider start color | `tween(350, FastOutSlowInEasing)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:789` | `tween` | slider start color | `tween(350, FastOutSlowInEasing)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:792` | `animateColorAsState` | slider end color | `tween(350, FastOutSlowInEasing)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:794` | `tween` | slider end color | `tween(350, FastOutSlowInEasing)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:798` | `animateFloatAsState` | thumb scale | `tween(150)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:800` | `tween` | thumb scale | `tween(150)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:832` | `pointerInput` | slider tap | `-` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:833` | `pointerInput` (guard) | slider tap | `-` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:834` | `detectTapGestures` | slider tap | `-` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:842` | `spring` | slider snap | `spring(0.62f, StiffnessMediumLow)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:850` | `pointerInput` | slider drag | `-` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:851` | `pointerInput` (guard) | slider drag | `-` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:852` | `detectDragGestures` | slider drag | `-` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:870` | `spring` | slider release snap | `spring(0.62f, StiffnessMediumLow)` | `TactilePillRatingSlider` |
| `ui/RateAppView.kt:951` | `graphicsLayer` | thumb scale | `-` | `TactilePillRatingSlider` |
| `ui/ScientificInsightSlides.kt:62` | `Animatable` | progress | `tween(800)` | `PwcInsightSlide` |
| `ui/ScientificInsightSlides.kt:64` | `tween` | progress | `tween(800)` | `PwcInsightSlide` |
| `ui/SecuritySubScreens.kt:790` | `rememberInfiniteTransition` | ambient motion | `infiniteRepeatable(...)` | `PinkLightStromalBackground` |
| `ui/SecuritySubScreens.kt:795` | `infiniteRepeatable` | phase 1 | `tween(10400, LinearEasing)` | `PinkLightStromalBackground` |
| `ui/SecuritySubScreens.kt:796` | `tween` | phase 1 | `tween(10400, LinearEasing)` | `PinkLightStromalBackground` |
| `ui/SecuritySubScreens.kt:804` | `infiniteRepeatable` | phase 2 | `tween(14800, LinearEasing)` | `PinkLightStromalBackground` |
| `ui/SecuritySubScreens.kt:805` | `tween` | phase 2 | `tween(14800, LinearEasing)` | `PinkLightStromalBackground` |
| `ui/SecuritySubScreens.kt:813` | `infiniteRepeatable` | pulse | `tween(5400, FastOutSlowInEasing)` | `PinkLightStromalBackground` |
| `ui/SecuritySubScreens.kt:814` | `tween` | pulse | `tween(5400, FastOutSlowInEasing)` | `PinkLightStromalBackground` |
| `ui/ServicesHubSection.kt:94` | `tween` | pager scroll | `tween(700, FastOutSlowInEasing)` | `ServicesHubSection` |
| `ui/ServicesHubSection.kt:170` | `graphicsLayer` | alpha/scale | `-` | `ServicesHubSection` |
| `ui/ServicesHubSection.kt:251` | `animateDpAsState` | dot width | `-` | `ServicesHubSection` |
| `ui/SettingsScreen.kt:1870` | `pointerInput` | drag | `-` | `SwipeToUpgradeButton` |
| `ui/SettingsScreen.kt:1871` | `detectHorizontalDragGestures` | drag | `-` | `SwipeToUpgradeButton` |
| `ui/SettingsScreen.kt:2042` | `Animatable` | offset | `-` | `SlideToPurchase` |
| `ui/SettingsScreen.kt:2126` | `pointerInput` | drag | `-` | `SlideToPurchase` |
| `ui/SettingsScreen.kt:2127` | `pointerInput` (guard) | drag | `-` | `SlideToPurchase` |
| `ui/SettingsScreen.kt:2128` | `detectDragGestures` | drag | `-` | `SlideToPurchase` |
| `ui/SettingsScreen.kt:2132` | `spring` | snap end | `spring(StiffnessMedium)` | `SlideToPurchase` |
| `ui/SettingsScreen.kt:2135` | `spring` | snap back | `spring(MediumBouncy, MediumLow)` | `SlideToPurchase` |
| `ui/SettingsScreen.kt:2141` | `spring` | cancel snap | `spring(MediumBouncy, MediumLow)` | `SlideToPurchase` |
| `ui/SpendingVelocityScreen.kt:525` | `pointerInput` | tap scrub | `-` | `PixelMatrixCumulativeChart` |
| `ui/SpendingVelocityScreen.kt:526` | `detectTapGestures` | tap scrub | `-` | `PixelMatrixCumulativeChart` |
| `ui/SpendingVelocityScreen.kt:539` | `pointerInput` | drag scrub | `-` | `PixelMatrixCumulativeChart` |
| `ui/SpendingVelocityScreen.kt:540` | `detectDragGestures` | drag scrub | `-` | `PixelMatrixCumulativeChart` |
| `ui/StreakAchievementsScreen.kt:78` | `rememberLottieComposition` | `streak.json` | `-` | `StreakAchievementsScreen` |
| `ui/StreakAchievementsScreen.kt:79` | `animateLottieCompositionAsState` | lottie progress | `-` | `StreakAchievementsScreen` |
| `ui/StreakAchievementsScreen.kt:85` | `rememberInfiniteTransition` | flame pulse | `infiniteRepeatable(tween(1400))` | `StreakAchievementsScreen` |
| `ui/StreakAchievementsScreen.kt:89` | `infiniteRepeatable` | flame pulse | `tween(1400, FastOutSlowInEasing)` | `StreakAchievementsScreen` |
| `ui/StreakAchievementsScreen.kt:90` | `tween` | flame pulse | `tween(1400, FastOutSlowInEasing)` | `StreakAchievementsScreen` |
| `ui/StreakAchievementsScreen.kt:191` | `LottieAnimation` | lottie render | `-` | `StreakAchievementsScreen` |
| `ui/SubscriptionsScreen.kt:2768` | `AnimatedContent` | step slide/fade | `tween(300)` | `AddSubscriptionSlideScreen` |
| `ui/SubscriptionsScreen.kt:2772` | `tween` | slideIn left | `tween(300)` | `AddSubscriptionSlideScreen` |
| `ui/SubscriptionsScreen.kt:2773` | `tween` | slideOut left | `tween(300)` | `AddSubscriptionSlideScreen` |
| `ui/SubscriptionsScreen.kt:2775` | `tween` | slideIn right | `tween(300)` | `AddSubscriptionSlideScreen` |
| `ui/SubscriptionsScreen.kt:2776` | `tween` | slideOut right | `tween(300)` | `AddSubscriptionSlideScreen` |
| `ui/SubscriptionsScreen.kt:4825` | `pointerInput` | bubble physics drag/tap | `-` | `PhysicsBubbleDashboard` |
| `ui/TransferMoneyScreen.kt:66` | `animateFloatAsState` | swap rotation | `tween(300)` | `TransferMoneyScreen` |
| `ui/TransferMoneyScreen.kt:66` | `tween` | swap rotation | `tween(300)` | `TransferMoneyScreen` |
| `ui/WealthCommoditiesScreen.kt:408` | `animateDpAsState` | pager dot width | `-` | `WealthCommoditiesScreen` |
| `ui/WealthCommoditiesScreen.kt:724` | `pointerInput` | chart tap | `-` | `RealDynamicPortfolioChart` |
| `ui/WealthCommoditiesScreen.kt:725` | `detectTapGestures` | chart tap | `-` | `RealDynamicPortfolioChart` |
| `ui/WealthCommoditiesScreen.kt:727` | `detectTapGestures` (return) | chart tap | `-` | `RealDynamicPortfolioChart` |
| `ui/WealthCommoditiesScreen.kt:952` | `Animatable` | card dragX | `-` | `AssetCardStack` |
| `ui/WealthCommoditiesScreen.kt:1016` | `graphicsLayer` | rotation/offset | `-` | `AssetCardStack` |
| `ui/WealthCommoditiesScreen.kt:1038` | `pointerInput` | card drag | `-` | `AssetCardStack` |
| `ui/WealthCommoditiesScreen.kt:1039` | `pointerInput` (guard) | card drag | `-` | `AssetCardStack` |
| `ui/WealthCommoditiesScreen.kt:1040` | `detectDragGestures` | card drag | `-` | `AssetCardStack` |
| `ui/WealthCommoditiesScreen.kt:1048` | `spring` | swipe out | `spring(LowBouncy, MediumLow)` | `AssetCardStack` |
| `ui/WealthCommoditiesScreen.kt:1058` | `spring` | snap back | `spring(MediumBouncy, MediumLow)` | `AssetCardStack` |
| `ui/WealthCommoditiesScreen.kt:1546` | `AnimatedContent` | wizard step | `-` | `MultiStepAssetWizardBottomSheet` |
| `ui/analytics/InsightsCharts.kt:61` | `pointerInput` | bar tap | `-` | `SpentCapsuleBarChart` |
| `ui/analytics/InsightsCharts.kt:62` | `detectTapGestures` | bar tap | `-` | `SpentCapsuleBarChart` |
| `ui/auth/AuthMultiStepComponents.kt:113` | `rememberLottieComposition` | useanimations asset | `-` | `UseAnimationsLottieIcon` |
| `ui/auth/AuthMultiStepComponents.kt:138` | `LottieAnimation` | one-shot icon anim | `-` | `UseAnimationsLottieIcon` |
| `ui/auth/AuthMultiStepComponents.kt:203` | `animateDpAsState` | segment width | `tween(240)` | `AuthSegmentedProgressBar` |
| `ui/auth/AuthMultiStepComponents.kt:205` | `tween` | segment width | `tween(240)` | `AuthSegmentedProgressBar` |
| `ui/auth/AuthMultiStepComponents.kt:208` | `animateColorAsState` | segment color | `tween(240)` | `AuthSegmentedProgressBar` |
| `ui/auth/AuthMultiStepComponents.kt:214` | `tween` | segment color | `tween(240)` | `AuthSegmentedProgressBar` |
| `ui/auth/AuthMultiStepComponents.kt:381` | `AnimatedVisibility` | error banner | `-` | `AuthMultiStepScaffold` |
| `ui/auth/AuthMultiStepComponents.kt:518` | `animateColorAsState` | underline color | `tween(180)` | `AuthMinimalTextField` |
| `ui/auth/AuthMultiStepComponents.kt:524` | `tween` | underline color | `tween(180)` | `AuthMinimalTextField` |
| `ui/auth/AuthMultiStepComponents.kt:527` | `animateColorAsState` | label color | `tween(180)` | `AuthMinimalTextField` |
| `ui/auth/AuthMultiStepComponents.kt:533` | `tween` | label color | `tween(180)` | `AuthMinimalTextField` |
| `ui/auth/AuthMultiStepComponents.kt:683` | `pointerInput` | wheel gesture | `-` | `AuthInlineBirthDateWheel` |
| `ui/auth/AuthSignUpSteps.kt:366` | `AnimatedVisibility` | password checklist | `-` | `SignUpPasswordStep` |
| `ui/auth/AuthSignUpSteps.kt:661` | `pointerInput` | pan/zoom gesture | `-` | `SignUpAvatarStep` |
| `ui/auth/AuthSignUpSteps.kt:677` | `graphicsLayer` | scale/offset | `-` | `SignUpAvatarStep` |
| `ui/auth/AuthWelcomeShowcase.kt:227` | `AnimatedVisibility` | showcase enter | `tween(650, entranceEasing)` | `AuthWelcomeShowcase` |
| `ui/auth/AuthWelcomeShowcase.kt:229` | `tween` | fadeIn | `tween(650, entranceEasing)` | `AuthWelcomeShowcase` |
| `ui/auth/AuthWelcomeShowcase.kt:232` | `tween` | slideInVertically | `tween(650, entranceEasing)` | `AuthWelcomeShowcase` |
| `ui/auth/AuthWelcomeShowcase.kt:322` | `rememberInfiniteTransition` | ambient glow blobs | `infiniteRepeatable(...)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:327` | `infiniteRepeatable` | phase A | `tween(9800, LinearEasing)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:328` | `tween` | phase A | `tween(9800, LinearEasing)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:336` | `infiniteRepeatable` | phase B | `tween(14200, LinearEasing)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:337` | `tween` | phase B | `tween(14200, LinearEasing)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:345` | `infiniteRepeatable` | phase C | `tween(17600, LinearEasing)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:346` | `tween` | phase C | `tween(17600, LinearEasing)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:354` | `infiniteRepeatable` | breathe | `tween(5200, FastOutSlowInEasing)` | `PinkStromalBackground` |
| `ui/auth/AuthWelcomeShowcase.kt:355` | `tween` | breathe | `tween(5200, FastOutSlowInEasing)` | `PinkStromalBackground` |
| `ui/auth/CylindricalFeatureWheel.kt:164` | `pointerInput` | vertical drag | `-` | `CylindricalFeatureWheel` |
| `ui/auth/CylindricalFeatureWheel.kt:165` | `detectVerticalDragGestures` | vertical drag | `-` | `CylindricalFeatureWheel` |
| `ui/auth/CylindricalFeatureWheel.kt:188` | `graphicsLayer` | wheel 3D perspective | `-` | `CylindricalFeatureWheel` |
| `ui/auth/CylindricalFeatureWheel.kt:249` | `graphicsLayer` | rotationX/scale/alpha | `-` | `CylindricalFeatureWheel` |
| `ui/auth/CylindricalFeatureWheel.kt:285` | `graphicsLayer` | icon scale | `-` | `CylindricalFeatureWheel` |
| `ui/auth/CylindricalFeatureWheel.kt:316` | `graphicsLayer` | row transform | `-` | `CylindricalFeatureWheel` |
| `ui/chat/AiAnalyticsAndStreakBlocks.kt:540` | `rememberLottieComposition` | `streak.json` | `-` | `StreakHeroCard` |
| `ui/chat/AiAnalyticsAndStreakBlocks.kt:541` | `animateLottieCompositionAsState` | lottie progress | `-` | `StreakHeroCard` |
| `ui/chat/AiAnalyticsAndStreakBlocks.kt:546` | `rememberInfiniteTransition` | flame pulse | `infiniteRepeatable(tween(1400))` | `StreakHeroCard` |
| `ui/chat/AiAnalyticsAndStreakBlocks.kt:550` | `infiniteRepeatable` | flame pulse | `tween(1400, FastOutSlowInEasing)` | `StreakHeroCard` |
| `ui/chat/AiAnalyticsAndStreakBlocks.kt:551` | `tween` | flame pulse | `tween(1400, FastOutSlowInEasing)` | `StreakHeroCard` |
| `ui/chat/AiAnalyticsAndStreakBlocks.kt:594` | `LottieAnimation` | lottie render | `-` | `StreakHeroCard` |
| `ui/chat/AiCollapsibleComponent.kt:92` | `animateFloatAsState` | chevron rotation | `tween(200)` | `AiCollapsibleComponentCard` |
| `ui/chat/AiCollapsibleComponent.kt:94` | `tween` | chevron rotation | `tween(200)` | `AiCollapsibleComponentCard` |
| `ui/chat/AiCollapsibleComponent.kt:190` | `AnimatedVisibility` | expand/fade | `tween(220)` / `tween(180)` | `AiCollapsibleComponentCard` |
| `ui/chat/AiCollapsibleComponent.kt:192` | `tween` (expandVertically) | height | `tween(220)` | `AiCollapsibleComponentCard` |
| `ui/chat/AiCollapsibleComponent.kt:192` | `tween` (fadeIn) | alpha | `tween(180)` | `AiCollapsibleComponentCard` |
| `ui/chat/AiCollapsibleComponent.kt:193` | `tween` (shrinkVertically) | height | `tween(200)` | `AiCollapsibleComponentCard` |
| `ui/chat/AiCollapsibleComponent.kt:193` | `tween` (fadeOut) | alpha | `tween(140)` | `AiCollapsibleComponentCard` |
| `ui/chat/AiInvestmentsAndCommodityBlocks.kt:963` | `pointerInput` | chart tap | `-` | `Commodity24hCanvas` |
| `ui/chat/AiInvestmentsAndCommodityBlocks.kt:964` | `detectTapGestures` | chart tap | `-` | `Commodity24hCanvas` |
| `ui/chat/AiInvestmentsAndCommodityBlocks.kt:966` | `detectTapGestures` (return) | chart tap | `-` | `Commodity24hCanvas` |
| `ui/goals/HabitHiveCanvas.kt:260` | `pointerInput` | hex tap/drag | `-` | `HabitHiveCanvas` |
| `ui/loans/LoanDetailBottomSheet.kt:525` | `AnimatedVisibility` | mark paid panel | `-` | `LoanDetailBottomSheet` |
| `ui/loans/LoansComponents.kt:336` | `AnimatedVisibility` | drill-down card | `tween(320, CubicBezier(0.22,1,0.36,1))` | `LoanDrillDownCard` |
| `ui/loans/LoansComponents.kt:339` | `tween` | expand | `tween(320, CubicBezier(0.22,1,0.36,1))` | `LoanDrillDownCard` |
| `ui/loans/LoansComponents.kt:342` | `tween` | shrink | `tween(320, CubicBezier(0.22,1,0.36,1))` | `LoanDrillDownCard` |
| `ui/loans/LoansOrbitalCarousel.kt:154` | `Animatable` | orbital scroll | `-` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:201` | `pointerInput` | horizontal drag | `-` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:202` | `pointerInput` (guard) | horizontal drag | `-` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:208` | `detectHorizontalDragGestures` | orbital drag | `-` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:247` | `spring` | fling snap | `spring(0.82f, StiffnessMediumLow)` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:263` | `spring` | cancel snap | `spring(0.82f, StiffnessMediumLow)` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:305` | `graphicsLayer` | orbital scale/offset | `-` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:324` | `spring` | item select snap | `spring(0.82f, StiffnessMediumLow)` | `OrbitalPersonCarousel` |
| `ui/loans/LoansOrbitalCarousel.kt:412` | `spring` | external sync snap | `spring(0.82f, StiffnessMediumLow)` | `OrbitalPersonCarousel` |
| `ui/paywall/PaywallFloatingDemos.kt:118` | `rememberInfiniteTransition` | floating bob | `infiniteRepeatable(tween(3600))` | `PaywallFloatingDemo` |
| `ui/paywall/PaywallFloatingDemos.kt:122` | `infiniteRepeatable` | floating bob | `tween(3600, LinearEasing)` | `PaywallFloatingDemo` |
| `ui/paywall/PaywallFloatingDemos.kt:123` | `tween` | floating bob | `tween(3600, LinearEasing)` | `PaywallFloatingDemo` |
| `ui/paywall/PaywallFloatingDemos.kt:146` | `animateFloatAsState` | item scale | `spring(dampingRatio = 0.6f)` | `PaywallFloatingDemo` |
| `ui/paywall/PaywallFloatingDemos.kt:148` | `spring` | item scale | `spring(dampingRatio = 0.6f)` | `PaywallFloatingDemo` |
| `ui/paywall/PaywallFloatingDemos.kt:159` | `graphicsLayer` | scale/offset | `-` | `PaywallFloatingDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:97` | `Animatable` | tapScale | `tween(120)` / `spring(0.55f)` | `PaywallPhoneFrame` |
| `ui/paywall/PaywallPhoneDemos.kt:98` | `Animatable` | tapGlow | `tween(550)` | `PaywallPhoneFrame` |
| `ui/paywall/PaywallPhoneDemos.kt:106` | `tween` | tapScale in | `tween(120)` | `PaywallPhoneFrame` |
| `ui/paywall/PaywallPhoneDemos.kt:107` | `spring` | tapScale settle | `spring(dampingRatio = 0.55f)` | `PaywallPhoneFrame` |
| `ui/paywall/PaywallPhoneDemos.kt:111` | `tween` | tapGlow out | `tween(550)` | `PaywallPhoneFrame` |
| `ui/paywall/PaywallPhoneDemos.kt:120` | `graphicsLayer` | scale | `-` | `PaywallPhoneFrame` |
| `ui/paywall/PaywallPhoneDemos.kt:416` | `AnimatedVisibility` | row 1 reveal | `tween(350)` | `UnlimitedAccountsPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:418` | `tween` | fadeIn/scaleIn | `tween(350)` | `UnlimitedAccountsPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:423` | `AnimatedVisibility` | row 2 reveal | `tween(350)` | `UnlimitedAccountsPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:425` | `tween` | fadeIn/scaleIn | `tween(350)` | `UnlimitedAccountsPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:471` | `Animatable` | progress | `tween(1400, FastOutSlowInEasing)` | `UnlimitedGoalsPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:483` | `tween` | progress | `tween(1400, FastOutSlowInEasing)` | `UnlimitedGoalsPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:574` | `animateFloatAsState` | knobAlign | `tween(320)` | `UnlimitedLoansPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:576` | `tween` | knobAlign | `tween(320)` | `UnlimitedLoansPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:579` | `animateFloatAsState` | barFill | `tween(650)` | `UnlimitedLoansPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:581` | `tween` | barFill | `tween(650)` | `UnlimitedLoansPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:617` | `graphicsLayer` | knob translationX | `-` | `UnlimitedLoansPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:642` | `AnimatedVisibility` | visibility | `-` | `UnlimitedLoansPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:673` | `Animatable` | export progress | `tween(1300, LinearEasing)` | `DataExportPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:685` | `tween` | export progress | `tween(1300, LinearEasing)` | `DataExportPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:817` | `animateFloatAsState` | staggered bar ratio | `tween(650 + idx * 70, FastOutSlowInEasing)` | `AdvancedAnalyticsPhoneDemo` |
| `ui/paywall/PaywallPhoneDemos.kt:819` | `tween` | staggered bar ratio | `tween(650 + idx * 70, FastOutSlowInEasing)` | `AdvancedAnalyticsPhoneDemo` |

*(Summary note: 0 `MotionLayout`, 0 `AnimatedVectorDrawable`; total raw AST/regex tokens across all call sites above = 394, with 2 APIs on single compound lines noted inline at `360..361, 383..384, 395..396, 400`)*

### Unique Animation Specs Summary (Ad Hoc — 89 total unique specs; Top 25)
| Spec | Count | Spec | Count |
|---|---|---|---|
| `tween(180)` | 14 | `spring(dampingRatio = 0.62f, StiffnessMediumLow)` | 3 |
| `tween(300)` | 11 | `tween(1400, FastOutSlowInEasing)` | 3 |
| `tween(220)` | 11 | `spring(StiffnessMediumLow)` | 2 |
| `tween(200)` | 6 | `tween(700, FastOutSlowInEasing)` | 2 |
| `tween(240)` | 6 | `tween(600)` | 2 |
| `tween(durationMillis = 400)` | 5 | `infiniteRepeatable(tween(700, FastOutSlowInEasing))` | 2 |
| `tween(100)` | 4 | `tween(durationMillis = 3200, LinearEasing)` | 2 |
| `spring(StiffnessMediumLow, MediumBouncy)` | 4 | `infiniteRepeatable(tween(3200, LinearEasing))` | 2 |
| `tween(280)` | 4 | `tween(120)` | 2 |
| `spring(dampingRatio = 0.82f, StiffnessMediumLow)` | 4 | `tween(durationMillis = 3500, FastOutSlowInEasing)` | 2 |
| `spring(DampingRatioMediumBouncy)` | 3 | `tween(durationMillis = 4250, FastOutSlowInEasing)` | 2 |
| `tween(140)` | 3 | `tween(350, FastOutSlowInEasing)` | 2 |
| `tween(durationMillis = 800)` | 3 | *(remaining 64 specs = 1–2x each)* | 1–2 |

---

## 6. HAPTICS, SOUND, FEEDBACK

- **`Vibrator` / `VibrationEffect` / `SoundPool` / `MediaPlayer` (UI feedback)**: `NOT FOUND`
- **`RingtoneManager` (system notifications only)**: `data/NotificationRemoteManager.kt:591` (`showNotification`), `ui/NotificationHelper.kt:266` (`showTransactionProcessedNotification`)

| Mechanism | File:Line | Type / Detail | Trigger Screen / Component |
|---|---|---|---|
| `LocalHapticFeedback` | `ui/AddLoanBottomSheet.kt:383,452,467,473,480,508,524,541` | `TextHandleMove` (8x) | `AddLoanBottomSheet` |
| `LocalHapticFeedback` | `ui/AddLoanBottomSheet.kt:560` | `LongPress` (1x) | `AddLoanBottomSheet` |
| `LocalHapticFeedback` | `ui/DepositBottomSheet.kt:354` | `LongPress` (1x) | `DepositBottomSheet` |
| `LocalHapticFeedback` | `ui/DepositBottomSheet.kt:368,383,389` | `TextHandleMove` (3x) | `DepositBottomSheet` |
| `LocalHapticFeedback` | `ui/RateAppView.kt:426,480` | `TextHandleMove` + `LongPress` | `RateAppView` |
| `LocalHapticFeedback` | `ui/goals/HabitHiveCanvas.kt:179,286` | `LongPress` + `TextHandleMove` | `HabitHiveCanvas` |
| `Snackbar` | `MainActivity.kt:346` | In-app update ready bar | `MainActivity` |
| `SnackbarHost` | `ui/TransferMoneyScreen.kt:98` | Validation/result snackbar | `TransferMoneyScreen` |
| `SnackbarHost` | `ui/WealthCommoditiesScreen.kt:132` | Asset action snackbar | `WealthCommoditiesScreen` |
| `Toast.makeText` | `ui/ToastUtil.kt:11` | Single-instance Toast helper | Shared helper |
| `Toast.makeText` | `ui/AiChatScreen.kt:667,2846,3126,3274` | Voice / clipboard feedback | `AiChatScreen`, `ChatMessageItem`, `FormattedMarkdownText` |
| `Toast.makeText` | `ui/AppLogosScreen.kt:84` | Logo selection feedback | `AppLogosScreen` |
| `Toast.makeText` | `ui/PiggyLedgerViewModel.kt:1636` | Privacy mode toggle | `PiggyLedgerViewModel` |
| `Toast.makeText` | `ui/SpendingVelocityScreen.kt:172` | Share export feedback | `SpendingVelocityScreen` |
| `Toast.makeText` | `ui/StreakAchievementsScreen.kt:757,759` | Image save success/fail | `StreakAchievementsScreen` |
| `Toast.makeText` | `ui/SubscriptionDetailScreen.kt:93,461,503,556,689` | Reminder / clipboard / notif | `SubscriptionDetailScreen` |
| `Toast.makeText` | `ui/SubscriptionsScreen.kt:129,135,2713,2749` | Pay result / input validation | `SubscriptionsScreen` |
| `Toast.makeText` | `ui/auth/AuthRoutesAndState.kt:353` | Missing email client warning | Auth flow |
| Custom Alert | `ui/PiggyLedgerApp.kt:886,921` | `DeadlineInAppAlert` top card | `MainContainer` |
| Custom Loader | `ui/ExpressiveLoadingIndicator.kt:89` | M3 Expressive morphing spinner | Loading states |

---

## 7. ASSETS

### Resource & Asset Directory Counts
| Path | Count | Contents / Breakdown |
|---|---|---|
| `res/drawable` | 261 | 169 `.webp`, 60 `.xml`, 27 `.png`, 5 `.jpg` (`logo_*`: 149, `ic_*`: 55, `img_*`: 19, `bg_*`: 11, other: 27) |
| `res/font` | 1 | `plus_jakarta_sans.ttf` |
| `res/layout` | 8 | `item_widget_goal.xml`, `widget_{financial_rings,goals,heatmap,streak,streak_compact,summary,summary_compact}.xml` |
| `res/mipmap-anydpi-v26` | 2 | `ic_launcher.xml`, `ic_launcher_round.xml` |
| `res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}` | 10 (2 each) | `ic_launcher.png`, `ic_launcher_round.png` |
| `res/values` | 4 | `colors.xml`, `strings.xml`, `strings_notifications.xml`, `themes.xml` |
| `res/values-ar` | 2 | `strings.xml`, `strings_notifications.xml` |
| `res/values-ar-rEG` | 2 | `strings.xml`, `strings_notifications.xml` |
| `res/xml` | 10 | `backup_rules.xml`, `data_extraction_rules.xml`, `file_paths.xml`, `locales_config.xml`, `shortcuts.xml`, 5 `widget_info_*.xml` |
| `res/raw`, `res/anim`, `res/animator` | **NOT FOUND** | Absent in `app/src/main/res` |
| `app/src/main/assets` | 83 | `streak.json`, 3 `piggy_streak_messages*.json`, 7 `useanimations/*.json`, 72 `knowledge_hub/**/*.md` |
| `app/src/main/assets/useanimations` | 7 | `calendar.json`, `camera.json`, `checkCircle.json`, `lock.json`, `mail.json`, `phone.json`, `userPlus.json` |

### Duplicates & Unreferenced Assets
- **Exact MD5 Duplicate Pairs (`res/drawable`)**: `classic.png` == `img_app_logo.png`; `lchr_logo_fit.png` == `wow.png`
- **Unused Drawables (0 Kotlin/XML refs in `app/src/main`, 20 total)**: `auth_illustration_1783784211319.webp`, `bg_financial_rings_widget.xml`, `bg_speech_bubble.xml`, `bg_streak_day_active.xml`, `bg_streak_day_future.xml`, `bg_streak_day_inactive.xml`, `bg_streak_day_missed.xml`, `demo_bios.png`, `ic_cnbc_peacock.xml`, `ic_google_logo.xml`, `ic_piggy_sad.jpg`, `ic_streak_freeze.xml`, `img_settings_restore.webp`, `img_streak_mascot_new.jpg`, `logo_citibank_vector.xml`, `logo_ebank_vector.xml`, `logo_mashreq_vector.xml`, `logo_suez_canal_vector.xml`, `logo_united_bank_vector.xml`, `splash_branding.xml`
- **Unused Layout (1)**: `res/layout/widget_summary_compact.xml`

### Icon Approach
- **Mix**: Material Icons (`568` `Icons.*` calls across `197` unique icons) + Custom Drawables (`71` `painterResource(R.drawable.*)` calls across `29` unique drawables + `149` brand/bank `logo_*` assets) + Animated Lottie Icons (`7` files in `assets/useanimations/`).

### Screenshots & Design Reference Folders
- `beta images/` (`5` files: `image.png`, `image copy.png`, `image copy 2.png`, `unnamed.png`, `unnamed-1.png`)
- Project root: `Swim.png` (209,824B), `search.png` (822,784B)
- `public/assets/aistudio/` (`62` files: `57` `.png`/`.jpg`/`.jpeg`/`.webp` user-uploaded design mockups/screenshots & brand images, plus spec `.txt` files)

---

## 8. EXISTING DESIGN DOCUMENTATION

### Markdown & Spec Files (`17` root/feature docs + `72` `knowledge_hub` help guides)
| Path | Size | 1-Line Description |
|---|---|---|
| `AGENTS.md` | 2,354B | Build/test commands, architecture rules (Room v26, DataStore, sync), conventions |
| `README.md` | 1,925B | Top-level project overview and feature summary |
| `README_SUPABASE.md` | 613B | Legacy Supabase SQL Editor setup instructions |
| `app/README.md` | 4,920B | Feature walkthrough, Personal Finance & AI Co-Pilot module overview |
| `app/SUPABASE_TO_NEON_MIGRATION.md` | 8,316B | Backend migration notes from Supabase to NeonDB |
| `changelog/2026-12-08_deep_audit_fixes_and_velocity_redesign.md` | 9,367B | Algorithm audit fixes and Spending Velocity chart redesign log |
| `changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md` | 3,514B | Drawer GPU transform refactor & responsive Security card sizing notes |
| `changelog/2026-12-09_piggysync_upgrade_and_schema_parity.md` | 7,234B | PiggySync SRS v1.0 upgrade & 16-table schema parity notes |
| `first_install_crash_fixes/00_overview.md` | 1,940B | Play Store first-install crash loop root causes & fix index |
| `first_install_crash_fixes/01_datastore_corruption_handler.md` | 1,596B | DataStore `ReplaceFileCorruptionHandler` fix |
| `first_install_crash_fixes/02_backup_rules.md` | 1,594B | Auto Backup exclusion rules for WorkManager/WAL sidecars |
| `first_install_crash_fixes/03_room_v21_and_corrupt_db.md` | 1,626B | Room migration & corrupt SQLite recovery details |
| `first_install_crash_fixes/04_startup_guards_and_sdk_keys.md` | 2,502B | `MainActivity` startup guards for scheduler, widgets, Play updates, SDK keys |
| `first_install_crash_fixes/05_onboarding_shown_again.md` | 2,880B | Onboarding completion persistence fix across launches |
| `fixes/00_diagnosis.md` | 3,810B | Client sync flow diagnosis |
| `fixes/01_issues.md` | 2,615B | Ranked sync defects & file:line audit |
| `fixes/02_fix_log.md` | 2,847B | Running client-side tombstone sync fix log |
| `app/src/main/assets/knowledge_hub/**/*.md` | 72 files | In-app help articles (English + Arabic `ar_egy`) |

### Design / UX / Rule Comments in `app/src/main/java` (`18` total hits)
| File:Line | Comment Excerpt |
|---|---|
| `ui/AiChatScreen.kt:955` | `Custom Gemini 4-Sparkle Cluster Icon matching the uploaded design` |
| `ui/AiChatScreen.kt:4133` | `// Horizontal Rule check` |
| `ui/ExpressiveLoadingIndicator.kt:35,75,208` | `Material Design 3 Expressive ... Loading Indicator / canonical M3 Expressive shapes` |
| `ui/ImageCropEditor.kt:886` | `// 3x3 Rule-of-Thirds Grid Lines` |
| `ui/LiveActionTtsPlayerBar.kt:52` | `Modern light-theme Live Action TTS Audio Player Bar matching the screenshot design.` |
| `ui/SecuritySubScreens.kt:540` | `// 2-Column Wheel Area (Value | Unit) matching uploaded design` |
| `ui/StreakAchievementsScreen.kt:241` | `// Top Details & Legend Bar (Border removed for seamless design, fully responsive)` |
| `ui/loans/LoanDetailBottomSheet.kt:240,405` | `// Card 1 & Card 2: Redesigned ... matching uploaded design` |
| `ui/chat/AiInvestmentsAndCommodityBlocks.kt:604` | `Mirrors MarketCommodityDetailScreen design with selectable purity chips...` |
| `ui/chat/AiRichVisualBlocks.kt:627` | `Goals Hives Card: renders every goal hive using the exact MyGoals hexagon design` |
| `service/BankProviderRegistry.kt:906,921,927,941,986` | `// RULE 0..4: Notification Package -> Account Mapping / Disambiguation` |

---

## 9. HISTORY SIGNALS (git, read-only)

- `.git` repository: **NOT FOUND** in workspace
- Total commit count, first & last commit dates: **NOT FOUND** (no `.git`)
- Top 30 most-changed UI files by commit count: **NOT FOUND** (no `.git`)
- Commit messages mentioning design/UI/animation/redesign/theme/color/layout: **NOT FOUND** (no `.git`)
- Version tracking observed without git: `app/build.gradle.kts:23-24` (`versionCode = 832`, `versionName = "4.4.5.20261210"`) + 3 dated logs in `changelog/` (`2026-12-08`, `2026-12-09`)

---

## 10. DESIGN SMELL REPORT

### Distinct `.padding(...)` dp Values (**36** distinct; Top 15)
| Value | Count | Value | Count | Value | Count |
|---|---|---|---|---|---|
| `8.dp` | 172 | `14.dp` | 97 | `18.dp` | 33 |
| `16.dp` | 145 | `10.dp` | 88 | `3.dp` | 31 |
| `4.dp` | 143 | `20.dp` | 77 | `32.dp` | 25 |
| `24.dp` | 129 | `6.dp` | 70 | `28.dp` | 15 |
| `12.dp` | 129 | `2.dp` | 47 | `9.dp` | 12 |

### Distinct Corner Radii (**27** distinct; Top 10)
| Shape / Radius | Count | Shape / Radius | Count |
|---|---|---|---|
| `CircleShape` | 369 | `28.dp` | 63 |
| `16.dp` | 155 | `24.dp` | 52 |
| `12.dp` | 123 | `8.dp` | 44 |
| `14.dp` | 107 | `10.dp` | 43 |
| `20.dp` | 72 | `32.dp` | 42 |

### Distinct Font Sizes `fontSize = *.sp` (**30** distinct, **53** distinct `.sp` overall; Top 10)
| `fontSize` | Count | `fontSize` | Count |
|---|---|---|---|
| `12.sp` | 149 | `16.sp` | 87 |
| `14.sp` | 126 | `11.5.sp` | 43 |
| `13.sp` | 116 | `18.sp` | 42 |
| `15.sp` | 106 | `12.5.sp` | 38 |
| `11.sp` | 104 | `20.sp` | 34 |

### Hardcoded Colors Outside Theme (**1,992** uses / **375** distinct hex literals; Top 15)
| Hex | Count | Semantic Guess | Hex | Count |
|---|---|---|---|---|
| `0xFFE2E8F0` | 265 | Light border (Slate-200) | `0xFFF43F5E` | 38 (duplicates `PinkPrimary`) |
| `0xFFF1F5F9` | 138 | Pill/surface tint (Slate-100) | `0xFFDC2626` | 35 (Red-600) |
| `0xFFF8FAFC` | 106 | Off-white bg (Slate-50) | `0xFF475569` | 33 (Slate-600) |
| `0xFF94A3B8` | 82 | Muted text (Slate-400) | `0xFF334155` | 27 (duplicates `SlateDark`) |
| `0xFF0F172A` | 78 | Dark ink (duplicates `NavyDark`/`TextDark`) | `0xFFEF4444` | 25 (Red-500) |
| `0xFF10B981` | 64 | Emerald-500 success | `0xFFE11D48` | 22 (Rose-600) |
| `0xFFCBD5E1` | 58 | Divider/outline (Slate-300) | `0xFF059669` | 19 (Emerald-600) |
| `0xFF64748B` | 55 | Muted text (duplicates `TextLight`) | — | — |

### Near-Duplicate Components (2+ Versions)
- **Exact Name/Code Clones (copied between sheets)**:
  - `CustomNumericKeypad`: `ui/AddLoanBottomSheet.kt:1497` vs `ui/DepositBottomSheet.kt:515`
  - `SmoothKeypadPillButton`: `ui/AddLoanBottomSheet.kt:1570` vs `ui/DepositBottomSheet.kt:592`
  - `SmoothKeypadIconButton`: `ui/AddLoanBottomSheet.kt:1624` vs `ui/DepositBottomSheet.kt:646`
  - `SwipeRightToConfirmBar`: `ui/AddLoanBottomSheet.kt:1389` vs `ui/DepositBottomSheet.kt:405`
- **Overloaded Same-Name**: `AiCollapsibleComponentCard` (`ui/chat/AiCollapsibleComponent.kt:80,210`)
- **Parallel Detail-Row Family (7+ variants)**: `DetailRow` (`AccountsScreen`), `DetailItem` (`AssetDetailScreen`), `DetailInfoRow` (`LoanDetailBottomSheet`), `GoalOverviewInfoRow` (`GoalDetailScreen`), `InvestmentDetailRow` (`AiInvestmentsAndCommodityBlocks`), `SubDetailRow` (`AiSubscriptionCardsBlock`), `ProfileFieldCard` (`ProfileSettingsView`)
- **Parallel Sheet/Option Row Family**: `OptionSheetRow` vs `BottomSheetOptionCard` (`SubscriptionsScreen`)
- **Parallel Chart Families (7 custom Canvas charts)**: `AssetTrendChart`, `MarketCommodityChart`, `RealDynamicPortfolioChart`, `Commodity24hCanvas`, `PixelMatrixCumulativeChart`, `SpentCapsuleBarChart`, `IncomeNetDualBarChart`
- **Parallel Loading/Empty & Tool-Step Cards**: `ClaudeToolStepCard` vs `ToolCallActivityCard` (`AiChatScreen`), `PaywallPhoneDemos` vs real screen previews, `TelegramPaywallSheet` vs `PiggyProMembershipScreen`

NOT FOUND: dark color scheme, dynamic color, custom Shapes, custom CompositionLocal/elevation tokens, centralized animation/motion constants, Vibrator/VibrationEffect/SoundPool/MediaPlayer UI sounds, AnimatedVectorDrawable, MotionLayout, res/raw, res/anim, res/animator, .git history (total commits, dates, per-screen commit counts, top 30 changed UI files, design/redesign commit messages); UNSURE: Section 3 Distinct Composables & Anim Sites counts (derived via static AST/regex brace matching over monolithic composables rather than compiler IR), Section 4 call counts & M3 wrapper classifications (derived via identifier/file static matching without full Kotlin overload resolution).
