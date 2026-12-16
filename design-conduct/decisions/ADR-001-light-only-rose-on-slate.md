# ADR-001: Light-Only Polarity, Rose-on-Slate Hierarchy & Dark Chrome Contrast

- **Status**: Accepted (`OQ-03`, `OQ-08`, `OQ-13` Resolved)
- **Date / Era**: Snapshot 2026-12-11 (`versionName 4.4.6.20261210`)
- **Sources**: `[owner]`, `[code] MainActivity.kt:166`, `[code] ui/theme/Color.kt:5-61`, `[code] ui/theme/Theme.kt:7-29`, `[code] ui/PiggyLedgerApp.kt:876-1134`, `[code] ui/paywall/TelegramPaywallSheet.kt:233,387`, `[git: NOT FOUND]`

## Context
Financial ledgers often default to drab spreadsheet grays or muddy dark themes that feel sterile and heavy (`[owner]`, `[inferred]`). PiggyUI aims to feel intuitive, playful, and calming rather than clinical or gloomy (`[owner]`).

## Decision
1. **Strict Light Polarity**: Lock `AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)` (`[code] MainActivity.kt:166`) and define a single `LightColorScheme` with `darkTheme` and `dynamicColor` removed (`[code] ui/theme/Theme.kt:7-29`). Removed dark-mode branches from `TelegramPaywallSheetContent` and `PaywallSingleSlideDemoSheet` (`[code] ui/paywall/TelegramPaywallSheet.kt:233,387`).
2. **Rose-on-Slate Core & Promoted Palette**: Anchor brand energy on `PinkPrimary` (`#F43F5E`) paired with deep slate ink (`#0F172A`, `#334155`), muted slate (`#64748B`), `#FFFFFF` / `SlatePageBg` (`#F8FAFC`) surfaces, `SlateBorder` (`#E2E8F0`) hairlines, and `31` promoted neutral/semantic tokens (`[owner, code] ui/theme/Color.kt:5-61`).
3. **Scoped Semantic Colors**: Restrict emerald greens (`#10B981`/`#059669`) and alert reds (`#EF4444`/`#DC2626`) to confirmations, destructive actions, and gain/loss deltas (`[owner]`).
4. **Approved Dark Contrast Islands (`OQ-13`)**: Reserve dark `#0F172A` / `#1E1E2E` / `#161618` / `#030205` / `#000000` surfaces strictly for floating navigation chrome (`FloatingNavBar`), Drawer backdrop, `DeadlineInAppAlert`, `HeatmapWidget`, `SpendingVelocityScreen`, and `AuthWelcomeShowcase` (`[owner, code] ui/PiggyLedgerApp.kt:876-1134`, `ui/auth/AuthWelcomeShowcase.kt:90-105`, `ui/SpendingVelocityScreen.kt:227`).

## Evolution & Evidence
- Early git history reconstructing pre-`2026-12-08` theme palettes is unavailable (`[git: NOT FOUND]`).
- Current `Color.kt` (`63` lines) and `Theme.kt` (`30` lines) formalize shared rose-on-slate and semantic tokens without any dark or dynamic Material color scheme (`[code]`).

## Consequences & Remaining Debt
- **Positive**: Paywall sheets now strictly follow the Light-Only system rule, orphaned paywall demo files (~1,340 lines) are removed, and Wealth/Subscriptions/Paywall reuse promoted `Color.kt` tokens (`[code]`).
- **Residual Debt**: Older screens outside this pass (e.g., `AiChatScreen`, `AddLoanBottomSheet`) still contain inline `Color(0x...)` literals (`../OPEN_QUESTIONS.md#OQ-08`).
