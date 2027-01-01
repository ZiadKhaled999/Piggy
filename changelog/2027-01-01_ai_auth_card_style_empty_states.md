# Changelog — 2027-01-01 (AI Auth Fix, Choose Card Style Screen & Minimalist Empty States)

## Summary
Fixed the false "Sign In Required" error on the AI chat screen for already signed-in users, replaced the home card color bottom sheet with a dedicated full-screen **Choose card style** experience matching the portrait mesh-gradient carousel design, and redesigned empty states across the app with a calm, minimalist, psychologically inviting orbital emblem system.

---

## Changes

### 1. Deep Fix for Piggy AI Auth / Token Errors (`ai/AiChatRepository.kt`, `ai/AiChatViewModel.kt`)
- **`ai/AiChatRepository.kt`**:
  - Introduced `ClerkJwtResolution` (`Token`, `SignedOut`, `SessionHydratingTimeout`, `FetchFailed`) so token fetch failures are no longer silently collapsed into `null`.
  - Checked `Clerk.sessionFlow.value ?: Clerk.session`, and when the user appears signed in locally (`UserPreferences.getAuthenticatedSync(context)` or `Clerk.userFlow.value ?: Clerk.user != null`), waited up to `8s` for `Clerk.sessionFlow` hydration after cold start/resume.
  - Extracted real error details from `ClerkResult.Failure` (`ClerkErrorResponse` / throwable) and detected network exceptions (`IOException`, timeout, DNS) cleanly.
  - Added one brief backoff retry (`skipCache = true`) on transient token/hydration hiccups.
  - Added a `User-Agent` header (`PiggyLedger-Android/<version>`) on gateway requests and differentiated gateway `401`/`403` verification messages from true signed-out states.
- **`ai/AiChatViewModel.kt`**:
  - Split error classification into `isNetworkError`, `isSessionSyncError`, `isGenuineSignedOut`, `isQuotaOrBusy`, and `isServiceError`.
  - Prevented signed-in users from seeing false **"Sign In Required"** / **"سجّل دخول الأول"** prompts during cold-start hydration, transient network glitches, or `401`/`403` verification failures — showing honest **"Session Refresh Issue"** / **"تعذّر التحقق من الجلسة"** or **"Connection Issue"** cards instead.

### 2. Dedicated **Choose Card Style** Screen (`ui/ChooseCardStyleScreen.kt`, `ui/Screens.kt`, `ui/DashboardScreen.kt`, `ui/PiggyLedgerApp.kt`)
- Added type-safe route `Screen.ChooseCardStyle(initialAccountId: String? = null)`.
- Created `ChooseCardStyleScreen` featuring:
  - Crisp white minimalist layout with a circular light-gray back button and centered **Choose card style** title.
  - Portrait organic mesh-gradient card carousel (`HorizontalPager`) containing all user wallets with peeking neighboring cards, smooth scale/alpha transitions, vertical branding, overlapping dual-circle emblem, account type tag, and Privacy Mode masking.
  - Minimalist circular color swatch row with outer ring selection indicator plus an expandable custom HSV color picker panel (keeping background texture/contrast options deferred as requested).
  - Per-card staged color edits with a full-width obsidian pill **Save style** CTA that saves all modified cards in one tap.
- Wired the Home Screen card brush button to navigate straight to `ChooseCardStyleScreen` starting on the active card, replacing the Home bottom sheet trigger.

### 3. Minimalist, Engaging Empty States (`ui/components/MinimalEmptyState.kt`, multiple screens, `values/strings.xml`, `values-ar/strings.xml`)
- Created reusable `MinimalEmptyState` and `MinimalEmptyBannerCard` composables with soft breathing concentric rings, a delicate orbiting spark, staggered entrance motion, fresh-start/momentum micro-copy, and optional rounded pill CTAs.
- Applied across: `MyGoalsScreen`, `AccountsScreen` (no wallets & no transactions), `DashboardScreen` (empty goals banner), `LoansComponents`, `WealthCommoditiesScreen`, `SubscriptionsScreen` (Active/Paused/Archived), `AllTransactionsScreen` (with integrated Reset Filters pill), `PendingTransactionsScreen`, `NotificationsScreen`, and `GoalDetailScreen`.
- Added localized English and Arabic strings for **Choose card style** and all new empty states.

---

## Edge cases to test
- **Piggy AI**: Cold-start app straight to AI Chat while signed in — confirm it waits for session hydration instead of immediately flashing "Sign In Required"; test offline/airplane mode to confirm it shows "Connection Issue" instead of asking to sign in.
- **Choose Card Style**: Test with 0 accounts (placeholder Main Wallet), 1 account, and 3+ accounts; swipe between cards, tweak colors on multiple cards, open/close custom HSV picker, and tap Save style to verify all edited cards persist and update on Home.
- **Empty States**: Check English and Arabic (RTL) on narrow phones for Goals, Accounts, Transactions, Loans, Wealth, Subscriptions tabs, Pending, and Notifications.
