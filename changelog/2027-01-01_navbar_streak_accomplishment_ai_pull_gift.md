# 2027-01-01 — Full-Width Expanding Navbar, No-Zero Streak, Accomplishment Sheet, Pull-Down AI Reveal & Gift Piggy Card

## Summary
- **[Improved]** Expanded the bottom navigation bar to full screen width and added a smooth horizontal label expansion animation on the active tab (`Home` / `رئيسي`, `Goals` / `الأهداف`, `Loans` / `الديون`, `Banks` / `البنوك`, `Insights` / `تحليلات`).
- **[New]** Adopted the **no-zero streak** rule (streaks always start at `1`, never `0`) and added a minimalist first-sign-up streak welcome bottom sheet featuring the `streak.json` Lottie animation next to a matching `#FF3C00` bold 3D numeral `1`.
- **[New]** Added a minimalist **"Nice accomplishment"** bottom sheet that triggers whenever a user completes a savings goal or finishes paying off a loan, routing straight to the **Rate App** screen on **Next**.
- **[New]** Implemented the **Pull-Down AI Reveal** gesture on the Home screen: pulling down from the top scales, shifts down, and rounds the Home screen while the AI screen glides in vertically. Releasing at **two-thirds (`2/3`)** of the top section completes the reveal automatically; releasing earlier springs back and dismisses.
- **[New]** Cloned the interactive **Gift Piggy** card (with exact pink wireframe double-stroke ribbon & bow, gravity-dropping lid physics, and revealed minimalist ticket-style `"Gift"` share button) directly onto the **About** screen right before the **Icons by Icons8** card.
- **[Improved]** Removed the subtitle inside the **Icons by Icons8** row and removed the **Icons by Icons8** credit from the bottom copyright line on the About screen.

## Files Changed
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerApp.kt`
  - Full-width `FloatingNavBar` with animated horizontal expanding active labels (`NavBarItem`).
  - Integrated Pull-Down AI Reveal (`NestedScrollConnection`, `2/3` top-section threshold measured dynamically via `onSizeChanged`, haptic feedback on threshold cross, GPU `graphicsLayer` transforms, drawer/AI arbitration, keyboard dismissal, and `BackHandler`).
  - Rendered global `AccomplishmentBottomSheet` (redirecting to `SettingsMode.RATING`) and `StreakWelcomeBottomSheet`.
- `app/src/main/java/com/oryno/piggy_ledger/ui/DashboardScreen.kt`
  - Wired external `LazyListState`, `pullNestedScrollConnection`, top-section height measurement (`header + greeting + virtual card`), and a subtle pull-down hint pill.
- `app/src/main/java/com/oryno/piggy_ledger/data/StreakManager.kt` & `app/src/main/java/com/oryno/piggy_ledger/ui/auth/AuthRoutesAndState.kt`
  - Enforced minimum streak of `1` in `getStreakAndFrozenDates` and `getLongestStreak`.
  - Recorded Day 1 and flagged `pending_streak_welcome_sheet` on sign-up completion.
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerViewModel.kt`
  - Defaulted `_streakCount` to `1` and emitted `AccomplishmentEvent.GoalCompleted` / `LoanPaidOff` on completion/payoff transitions.
- `app/src/main/java/com/oryno/piggy_ledger/ui/components/StreakWelcomeBottomSheet.kt` *(new)*
- `app/src/main/java/com/oryno/piggy_ledger/ui/components/AccomplishmentBottomSheet.kt` *(new)*
- `app/src/main/java/com/oryno/piggy_ledger/ui/components/GiftPiggyCard.kt` *(new)*
- `app/src/main/java/com/oryno/piggy_ledger/ui/AboutScreen.kt`
  - Placed `GiftPiggyCard` right before the Icons8 card, cleared the Icons8 row subtitle, and removed the Icons8 suffix from the footer.
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-ar/strings.xml`
  - Added localized EN/AR strings for navbar labels, streak welcome sheet, accomplishment sheet, and pull-down AI hint.

## Manual Test Checklist
- Tap each bottom nav tab in English and Arabic on both compact and standard phones; verify the full-width bar smoothly extends the active label without crowding.
- Complete a brand-new sign-up flow and confirm the streak starts at `1` and the minimalist Lottie streak welcome sheet appears once with the matching `#FF3C00` bold `1`.
- Complete a goal (push saved total across target) and pay off a loan (partial final payment and direct "mark paid") to confirm the **"Nice accomplishment"** sheet appears and **Next** opens the Rate App screen.
- On the Home screen (scrolled to top), pull down slightly (< 2/3 of top section) and release — confirm it snaps back cleanly. Pull down past 2/3 — confirm the haptic tick, pink release pill, and automatic reveal of the AI screen with Home scaling/rounding downward.
- On **About**, confirm **Gift Piggy** sits right before **Icons by Icons8**, the Icons8 subtitle and bottom Icons8 footer text are gone, and tapping **Gift Piggy** drops the lid straight down under gravity to reveal the ticket-style **Gift** share button.
