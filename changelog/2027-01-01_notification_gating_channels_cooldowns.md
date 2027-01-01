# Notification Gating, Channel Split, Cooldowns & Conversion Tracking

**Version:** `4.4.16.2027.01.01`  
**Date:** 2027-01-01

## Summary
Upgraded Piggy Ledger's non-transaction notification system to eliminate multi-push evening collisions, protect financial deadline alerts from daily-nudge muting, warn users *before* their streak breaks, prevent repetitive motivation quotes, and measure 2-hour notification conversions.

## Changes
- **[Improved]** Consolidated the separate `18:00`, `19:00`, and `20:00` engagement schedules into a single `20:00` **Evening Check-In** slot (`EveningCheckInDispatcher`), sending **at most one** notification per day in priority order:
  1. `deadline_reminder` (overdue loans / due or trial-ending subscriptions)
  2. `streak_warning` (active streak at risk *before* it breaks, or a one-time gentle "Start fresh" after 2–6 missed days)
  3. `goal_reminder` (closest incomplete goal)
  4. `motivation` (only if nothing above matched **and** the user has not opened or logged today)
- **[Improved]** Added a **7-day inactivity cutoff** (`daysSinceLastOpenOrLog >= 7`) that pauses daily engagement nudges (`1001`/`1002`/`1003`) and sends a single calm pause notice (`1006`) without pausing real financial alerts (loans, subscriptions, or ending free trials).
- **[Improved]** Triggered `streak_warning` (`1001`) **before** a streak breaks (`currentStreak >= 2`, not logged today, `consecutiveMissedDays == 1`), reserving the softer "Start fresh" copy for a single nudge between missed days 2–6.
- **[Improved]** Split notification channels so muting daily nudges never silences real money deadlines:
  - `subscription_reminders` (`IMPORTANCE_HIGH`, LED + vibration) for subscription renewals and ending free trials.
  - `deadline_reminders` (`IMPORTANCE_HIGH`, red LED + vibration) for overdue loans.
  - `daily_reminders` (`IMPORTANCE_DEFAULT`) for streaks, goals, and pause notice.
  - `daily_motivation` (`IMPORTANCE_DEFAULT`, no LED/vibration) for optional daily quotes.
  - `account_status` (`IMPORTANCE_LOW`, silent) for sign-in / sign-out confirmations.
- **[New]** Added a **14-day recency cooldown** on `motivation` phrases (`motivation_phrase_history_json` in `piggy_notification_engagement_prefs`) with a least-recently-used fallback.
- **[New]** Added **2-hour conversion window tracking** by attaching `notif_type` and `phrase_index` extras to notification `PendingIntent`s, recording send/open/conversion events locally and in analytics (`notification_sent`, `notification_opened`, `notification_converted`), and exposing `recordNoSpendConversion` for future no-spend actions.
- **[Improved]** Retired legacy `18:00`/`19:00`/`20:00` alarms (`2002`, `2003`) and WorkManager unique works automatically on upgrade.
- **[New]** Added localized English, Modern Standard Arabic, and Egyptian Arabic copy for all new channels and notifications.

## Files Touched
- `app/src/main/java/com/oryno/piggy_ledger/service/NotificationEngagementPolicy.kt` (new)
- `app/src/main/java/com/oryno/piggy_ledger/ui/NotificationHelper.kt`
- `app/src/main/java/com/oryno/piggy_ledger/service/NotificationScheduler.kt`
- `app/src/main/java/com/oryno/piggy_ledger/service/NotificationWorker.kt`
- `app/src/main/java/com/oryno/piggy_ledger/service/NotificationAlarmReceiver.kt`
- `app/src/main/java/com/oryno/piggy_ledger/data/StreakManager.kt`
- `app/src/main/java/com/oryno/piggy_ledger/MainActivity.kt`
- `app/src/main/res/values/strings_notifications.xml`
- `app/src/main/res/values-ar/strings_notifications.xml`
- `app/src/main/res/values-ar-rEG/strings_notifications.xml`
- `app/src/test/java/com/oryno/piggy_ledger/service/NotificationEngagementPolicyTest.kt` (new)

## Edge Cases to Test
- User with an active streak >= 2 who hasn't logged today receives a single **"Keep your X-day streak alive!"** notification at 20:00 (no goal or motivation collision).
- User with an overdue loan or due/trial-ending subscription skips evening `1001`/`1002`/`1003` alerts.
- User inactive for 7+ days receives one quiet **"We'll give you some quiet"** notice; overdue loans and renewing subscriptions still alert normally.
- Opening the app or logging a transaction resets the pause cycle; logging within 2 hours of a notification records a single conversion.
- Android notification settings show separate **Subscriptions & Trials**, **Daily Reminders**, **Daily Motivation**, and **Account Status** channels.
