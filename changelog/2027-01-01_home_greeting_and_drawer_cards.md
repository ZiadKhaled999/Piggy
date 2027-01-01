# 2027-01-01 — Home Time-Adaptive Greeting & Grouped Menu Drawer Cards

## Summary
- **[Improved]** Replaced the static **"Welcome Back!"** header on the Home screen with a warm, local-time-adaptive greeting (**Good morning**, **Good afternoon**, **Good evening**, **Good night**, **Peaceful night**) in both English and Arabic.
- **[Improved]** Organized the side menu drawer items into soft, minimalist frosted-glass cards (**Activity**, **Preferences**, highlighted **Piggy Ledger Pro** card, and **More**) with subtle borders, hairline dividers, proper ripple feedback, and comfortable touch targets.

## Files Changed
- `app/src/main/java/com/oryno/piggy_ledger/ui/DashboardScreen.kt`
  - Added `resolveGreetingResId(hourOfDay: Int)` helper mapping local hours to 5 greeting buckets (`5–11` morning, `12–16` afternoon, `17–20` evening, `21–23` night, `0–4` late night).
  - Updated the Home header to read `Calendar.getInstance().get(Calendar.HOUR_OF_DAY)`, refresh automatically on `Lifecycle.Event.ON_RESUME`, and check once per minute while visible so the greeting stays current across day/night transitions.
  - Added `testTag("dashboard_greeting_text")`.
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerApp.kt`
  - Grouped the 11 active menu drawer items inside `DrawerSettingsContent` into translucent rounded cards (`RoundedCornerShape(16.dp)`, soft white border, internal `0.5.dp` hairline dividers) using a reusable `DrawerMenuGroupCard` composable.
  - Added a subtly accented card for **Piggy Ledger Pro** with a delicate pink dot indicator.
  - Enabled Material ripple feedback and `48.dp` minimum row heights while preserving all existing analytics keys, badge count on Pending Transactions, profile header, sign-out button, and compact-screen spacing.
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-ar/strings.xml`
  - Added `greeting_morning`, `greeting_afternoon`, `greeting_evening`, `greeting_night`, `greeting_late_night`, `drawer_group_activity`, `drawer_group_preferences`, and `drawer_group_more`.

## Manual Test Checklist
- Open the Home screen at different device times (or change the device clock) and resume the app to verify the greeting updates in both English and Arabic.
- Open the side menu drawer on narrow/compact and normal phones, in both English (LTR) and Arabic (RTL), and verify:
  - Soft cards and hairline dividers look balanced and scroll smoothly if needed.
  - Pending Transactions badge count aligns properly on the trailing side.
  - Every drawer item still opens the right screen and triggers its ripple feedback cleanly.
