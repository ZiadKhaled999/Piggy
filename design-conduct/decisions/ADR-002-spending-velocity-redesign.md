# ADR-002: Spending Velocity Redesign & Daily Quote Fallback

- **Status**: Accepted (`OQ-06` & `OQ-13` Locked)
- **Date / Era**: 2026-12-08 Redesign
- **Sources**: `[owner-doc: changelog/2026-12-08_deep_audit_fixes_and_velocity_redesign.md]`, `[code] ui/SpendingVelocityScreen.kt:105-766`, `[code] ui/analytics/SpendingVelocityModels.kt:14-367`, `[code] ui/analytics/SpendingVelocityShareHelper.kt:32-392`, `[git: NOT FOUND]`

## Context
Earlier versions of the velocity burnout visualization drew stacked orange blocks on top of grey columns up to `85%`, applied a fake constant `0.88` diagonal multiplier for benchmark growth, rendered uncolored static bottom captions (`"Tracking your pace"`), and lacked direct bucket inspection or multi-benchmark comparisons (`[owner-doc: changelog/2026-12-08_deep_audit_fixes_and_velocity_redesign.md]`, `[owner]`).

## Decision
1. **Calendar-Accurate Column Mapping**: Use `21` columns (7 days x 8h) for Weekly, exact calendar `daysInMonth` (`28–31`) for Monthly, and `24` columns (12 months x 2 half-months) for Yearly (`[code] ui/analytics/SpendingVelocityModels.kt:93-199`).
2. **True Real-Pace Silhouette**: Drop the fake `0.88` curve and `85%` cap; normalize height against `max(actualTotal, benchTotal)` and render live cumulative spend in glowing 4-stop ember orange (`#6E240B -> #FF6626`) atop charcoal benchmark pixels (`#2A2A2E -> #37373C`) (`[code] ui/SpendingVelocityScreen.kt:590-705`).
3. **Interactive Scrubber + Daily Quote Fallback**: Add tap/drag column scrubbing (`velocity_scrubber_card`) showing bucket dates, cumulative totals, and ahead/behind deltas (`[code] ui/SpendingVelocityScreen.kt:387-474,524-563`), and replace static neutral footer copy with a 3-quote epoch-day rotator (`ai_quote_1..3` shared from the AI Chat quote retirement, `[owner]`, `[code] ui/analytics/SpendingVelocityModels.kt:354-367`).

## Evolution & Evidence
- Pre-`2026-12-08` commits for earlier Analytics charts are absent (`[git: NOT FOUND]`).
- The `2026-12-08` changelog verifies simultaneous fixes to `AnalyticsViewModel` timezone-safe UTC streak logic, atomic SQLite ledger transactions, CSV formula sanitization, and credit-limit math alongside the Spending Velocity overhaul (`[owner-doc: changelog/2026-12-08_deep_audit_fixes_and_velocity_redesign.md]`).

## Consequences & Owner Ruling
- **Positive**: Both the live Compose canvas (`SpendingVelocityScreen`) and `1080x1350` bitmap share card (`SpendingVelocityShareHelper`) stay synchronized in data, privacy masking (`"••••"`), glow shading, and collision-avoidant labels (`[code]`), and dark `#161618` is an approved specialty exception (`OQ-13`).
- **Locked Defaults (`OQ-06`)**: Per owner ruling, `SpendingVelocityScreen` retains its current default benchmark behavior and currency grouping without adding a UI benchmark switcher or `"All Accounts"` FX conversion (`[owner]`).
