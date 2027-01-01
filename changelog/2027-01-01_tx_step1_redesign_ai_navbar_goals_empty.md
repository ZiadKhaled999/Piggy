# 4.4.11.2027.01.01 — Transaction Step 1 Redesign, AI Back in Navbar & Goals Empty State Cleanup

## Summary

Cloned the new light fintech Transaction Entry UI for Step 1 of Add Transaction, removed the pull-down AI reveal in favor of putting the AI icon directly inside the responsive full-width navigation bar, and removed the redundant CTA button from the Goals empty state.

## Changes

### `[Fixed]` Goals Empty State (`MyGoalsScreen.kt`)
- Removed the duplicate dark CTA button inside the empty state because the static pink **Add goal** button is already visible on the screen at all times.

### `[New]` Add Transaction Step 1 Redesign (`AddTransactionScreen.kt`, `values/strings.xml`, `values-ar/strings.xml`)
- Cloned the uploaded `Transaction_Entry_UI_cfe05362.html` layout for **Step 1 only** (amount & type entry), leaving Steps 2–5 unchanged and omitting all HTML demo toast alerts.
- Added the 3-column centered header with a minimalist back arrow and 5 pagination dots (active pink dot).
- Built the sliding semantic **Expense / Income** segmented pill toggle (`#E11D48` / `#059669`).
- Rebuilt the hero amount display with `Plus Jakarta Sans`, dynamic responsive font fitting (`64.sp` down to `24.sp`), per-digit pop entrance animation, blinking caret cursor, muted currency code, and quick-add spring bump.
- Added **Compact / Exact** toggle and **↑ Asc / ↓ Desc** rounding pills (1 decimal place for K/M/B with rollover handling) for amounts `>= 1,000`.
- Added 4-column `+50 / +100 / +200 / +500` quick chips, a borderless 3×4 numpad with long-press backspace to clear, and a high-contrast pill CTA (`Next: Select Category`).

### `[Improved]` AI Back in Bottom Navigation Bar (`PiggyLedgerApp.kt`, `values/strings.xml`, `values-ar/strings.xml`)
- Removed the pull-down AI reveal gesture, background AI layer, and progress ring indicator.
- Added the **AI** icon (`ic_nav_ai`) directly inside the single full-width navigation bar alongside **Home**, **Goals**, **Loans**, **Banks**, and **Insights** (6 items total).
- Made all 6 icons responsive across tiny (`< 350dp`), compact (`< 400dp`), standard, and wide/tablet (`>= 520dp`) screens with `weight(1f)` slot balancing and ellipsis caps so active side-expanding labels never overlap or clip.

## Edge cases to test
- Open **Goals** with zero goals: confirm only the static bottom pink **Add goal** button is shown.
- Open **Add Transaction** from Banks: test Expense/Income toggle, rapid typing, long-press backspace, quick-add chips (`+50`–`+500`), exact/compact toggle, and ascending/descending rounding across tiny and large screens.
- Check the 6-icon bottom navbar in English and Arabic on compact phones and tablets: confirm **AI** opens the AI screen and tab labels never clip or overlap.
