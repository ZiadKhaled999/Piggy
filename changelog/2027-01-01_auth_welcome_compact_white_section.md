# 4.4.20.2027.01.01 — Compact Auth Welcome Lower White Section

## Summary
- **[Improved]** Removed the hero subtitle (`auth_hero_subtitle`) on `AuthWelcomeShowcase`.
- **[Improved]** Reduced the lower white section height by tightening vertical spacing around the title and button, compressing the white gradient fade band (`46.dp`), raising the white start threshold (`0.62..0.90`, default `0.78`), and keeping the smoky pink floor wisps inside the smaller white area.

## Files Touched
- `app/src/main/java/com/oryno/piggy_ledger/ui/auth/AuthWelcomeShowcase.kt`
- `app/src/test/java/com/oryno/piggy_ledger/ui/AuthWelcomeShowcaseTest.kt`

## Edge Cases to Test
- Open the Auth welcome screen on both standard (`360–412dp`) and compact (`320dp × 580dp`) phones in EN/AR: confirm no subtitle renders, the pink aurora occupies more of the upper viewport, and the white section hugs the title and **Get Started** button cleanly.
