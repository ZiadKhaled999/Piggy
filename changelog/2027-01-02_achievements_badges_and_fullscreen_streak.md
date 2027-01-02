# 4.4.23.2027.01.02 — Achievements & Badges Tab, Instant Unlock Sheet & Full-Screen Streak Celebration

## Summary
- **[New]** Added a **zero-Neon-schema** derived Achievements & Badges engine (`AchievementsManager`) computing badge unlock states and progress purely from existing synced counts (5/10/15/30/50-day streaks, goals completed, 2 goals in 5 days sprint, loan payoffs, connected banks/accounts, transaction activity, and a finance-tailored monthly spending target based on the user's budget or 85% of monthly income).
- **[Improved]** Renamed the Streak screen header title from **Achievements** to **Streaks** and added a minimalist pill tab switcher (**Streaks | Achievements**) to browse badges, filter by category, and tap any badge to inspect progress or earned status.
- **[New]** Added `AchievementUnlockedBottomSheet` triggered automatically from anywhere in the app the moment a badge is unlocked (after gracefully seeding existing history on first launch).
- **[New]** Added `StreakCelebrationFullScreen` — replacing the silent daily streak increment and the old Day-1 bottom sheet with an adorable full-screen flame celebration featuring the `streak.json` Lottie flame, 3D orange numeral count-up, 7-day momentum strip, rising embers, and a full-width black **Next** button that returns the user right back where they were.

## Files Touched
- `app/src/main/java/com/oryno/piggy_ledger/data/AchievementsManager.kt` (new)
- `app/src/main/java/com/oryno/piggy_ledger/data/StreakManager.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/components/AchievementBadgeMedallion.kt` (new)
- `app/src/main/java/com/oryno/piggy_ledger/ui/components/AchievementUnlockedBottomSheet.kt` (new)
- `app/src/main/java/com/oryno/piggy_ledger/ui/components/StreakCelebrationFullScreen.kt` (new)
- `app/src/main/java/com/oryno/piggy_ledger/ui/AchievementsTabContent.kt` (new)
- `app/src/main/java/com/oryno/piggy_ledger/ui/StreakAchievementsScreen.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerViewModel.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerApp.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-ar/strings.xml`
- `app/src/test/java/com/oryno/piggy_ledger/data/AchievementsManagerTest.kt` (new)
- `app/src/test/java/com/oryno/piggy_ledger/ui/StreakAndAchievementsUiTest.kt` (new)

## Edge Cases to Test
- Log a new day's first transaction from Dashboard, Goals, Loans, or AI Magic Mic: confirm the full-screen streak celebration appears once, shows the 3D numeral and 7-day strip, and tapping the full-width black **Next** button returns to the exact prior screen.
- Open **Streaks**, verify the top bar reads **Streaks**, switch to the **Achievements** tab, filter across categories, and tap both locked and unlocked badges on `320dp` and `360dp` screens in EN and AR.
- Complete 2 goals within 5 days, pay off 2 loans, or add a 2nd account: confirm the matching badge unlocks instantly and triggers the celebration bottom sheet without overlapping the streak celebration.
