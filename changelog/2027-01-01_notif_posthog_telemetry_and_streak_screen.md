# 4.4.17.2027.01.01 — Notification PostHog Telemetry & Streak Calendar Refresh

## Summary
- **[New]** Added `NotificationAnalytics.kt` (`piggy_notif_analytics_prefs`) and `NotificationDismissReceiver` to emit privacy-safe PostHog telemetry for both local and FCM notifications (`notification_sent`, `notification_tapped`, `notification_dismissed`, `notification_converted`, `notification_permission_changed`) with zero changes to scheduling, channels, eligibility, cooldowns, or copy.
- **[New]** Added in-app notification inbox open tracking (`open_surface = "inbox"`) in `NotificationsScreen` alongside push launch tracking (`open_surface = "push"`) in `MainActivity`.
- **[New]** Added 2-hour conversion attribution hooks (`tap` vs `2h_window`) after account transactions, goal transactions, loan payments, loan payoff, and subscription payments.
- **[Improved]** Refreshed `StreakAchievementsScreen` so it fits cleanly on a single viewport without scrolling, removed the outdated `"A week of wins!"` subtitle and extra fire emoji, and split the legend card into two full-width rows (**Missed / Frozen / Active** above, **Longest** full-width below).
- **[New]** Added the bottom calendar card dot legend (**Completed**, dashed-ring **Today**, **Upcoming**) beneath a hairline divider inside `StreakAchievementsScreen`, localized in English and Arabic.
- **[Improved]** Recorded the Clerk user's server-side `createdAt` timestamp on sign-up and session restore so days before sign-up render as normal calendar days instead of missed days.

## Files Touched
- `app/src/main/java/com/oryno/piggy_ledger/analytics/NotificationAnalytics.kt` (new)
- `app/src/main/java/com/oryno/piggy_ledger/service/NotificationDismissReceiver.kt` (new)
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/oryno/piggy_ledger/ui/NotificationHelper.kt`
- `app/src/main/java/com/oryno/piggy_ledger/data/NotificationRemoteManager.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/NotificationsScreen.kt`
- `app/src/main/java/com/oryno/piggy_ledger/MainActivity.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerViewModel.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/subscription/SubscriptionViewModel.kt`
- `app/src/main/java/com/oryno/piggy_ledger/data/StreakManager.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/ProfileSettingsView.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/auth/AuthRoutesAndState.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/AuthScreen.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/StreakAchievementsScreen.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-ar/strings.xml`
- `app/src/test/java/com/oryno/piggy_ledger/analytics/NotificationAnalyticsTest.kt` (new)
- `app/src/test/java/com/oryno/piggy_ledger/data/StreakBaselineTest.kt` (new)

## Edge Cases to Test
- Dismissing a local or FCM notification emits `notification_dismissed` with `source = "local"` or `"fcm"`.
- Opening a push notification emits `notification_tapped` (`open_surface = "push"`) once (rotating the device does not double-emit).
- Opening an announcement in **Notifications** inbox emits `notification_tapped` (`open_surface = "inbox"`).
- Logging a transaction, loan payment, or subscription payment within 2 hours emits `notification_converted` once (`trigger = "tap"` or `"2h_window"`).
- Toggling global or channel notification permissions emits `notification_permission_changed` on next resume.
- Opening **Achievements / Streak** fits on one screen without scrolling, shows **Missed / Frozen / Active** above full-width **Longest**, and treats pre-signup dates as normal days.
