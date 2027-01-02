# 4.4.18.2027.01.01 — Streak Today Dashed Ring, Upcoming Legend Border & Hive Completed Grouping

## Summary
- **[Improved]** Updated **Today** cells in the Streak calendar grid to use the same dashed orange ring as the uploaded legend icon (`#FF5518`, rounded dashes).
- **[Improved]** Switched the **Upcoming** indicator in the Streak calendar footer legend to a solid gray border only (transparent center) and made the entire footer row compact/responsive for narrow devices using weighted columns, smaller dots/gaps, and ellipsis protection.
- **[Improved]** Updated `distributeGoalsIntoHoneycomb()` so uncompleted goals (including Open Savings) always fill the primary visible columns first (`col 0`, `col 1`, ...) and all completed target goals gather contiguously next to each other on the right instead of splitting to negative columns.

## Files Touched
- `app/src/main/java/com/oryno/piggy_ledger/ui/StreakAchievementsScreen.kt`
- `app/src/main/java/com/oryno/piggy_ledger/ui/goals/HiveModelsAndMath.kt`
- `app/src/test/java/com/oryno/piggy_ledger/ui/HiveDistributionAndMathTest.kt`

## Edge Cases to Test
- Open **Achievements / Streak** before logging today: confirm **Today** shows a dashed orange circle matching the footer legend.
- Check the footer legend on narrow screens (~320dp) in English and Arabic: **Completed**, **Today**, and **Upcoming** stay cleanly aligned with **Upcoming** showing a solid gray border only.
- Open **Goals** with a mix of 4+ active goals (including Open Savings) and 3+ completed goals: active goals appear first on screen and all completed goals sit contiguously side-by-side in one emerald cluster on the right.
