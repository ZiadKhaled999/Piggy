# PiggyUI Design Philosophy

**Product Name**: PiggyUI (`Piggy Ledger`, `com.oryno.piggy_ledger`) `[owner, code]`  
**Core Emotional Mandate**: Intuitive, enjoyable, funny, and dopamine-seeking — never boring, never overwhelming `[owner]`.

---

## 1. Visual Polarity & Chromatic Restraint

- **Light-Only Architecture** `[owner, code]`: Light surfaces are deliberate (`MainActivity.kt:166` locks `MODE_NIGHT_NO`; `Theme.kt:7-29` binds strictly `LightColorScheme` with `TelegramPaywallSheet.kt` dark leak removed `[code]`).
- **Approved Dark Islands** `[owner, code]`: Dark contrast is explicitly permitted ONLY on persistent chrome and specialty showcases: `FloatingNavBar` (`#1E1E2E`), Drawer (`#0F172A -> #1E1B4B`), `DeadlineInAppAlert` (`#0F172A`), `HeatmapWidget` (`#000000`), `SpendingVelocityScreen` (`#161618`), and `AuthWelcomeShowcase` upper canvas (`#030205`) `[owner, code]`.
- **Rose on Slate** `[owner, code]`: Warm rose (`#F43F5E`) paired with crisp slate inks (`#0F172A`, `#334155`, `#64748B`) and airy borders (`#E2E8F0`) is chosen deliberately to feel calming yet eye-catching (`ui/theme/Color.kt:5-61`) `[owner, code]`.
- **Scoped Semantic Color** `[owner, code]`: Emerald (`#10B981`/`#059669`) and red (`#EF4444`/`#DC2626`) are reserved strictly for confirmations, deletions, and gains/losses `[owner, code]`.

---

## 2. Tactile Delight Budget (Scarcity Rule)

PiggyUI earns its playful, dopamine-seeking personality through **high-craft signature mechanisms** rather than uniform noise `[owner, inferred]`:

- **Deliberate Delight** (`7` signature mechanisms, intentionally scoped by screen density `[owner]`):
  1. `SwipeRightToConfirmBar` (physical slide commitment on uncluttered modal/upgrade flows) `[owner, code]`
  2. `CustomNumericKeypad` (spring-bounced pill digit keys with haptic ticks on 2-component quick sheets `AddLoan`/`Deposit`; dense forms intentionally retain soft IME `[owner, code]`)
  3. Radial Category Arc Wheel *(PiggyUI framework concept kept in docs `[owner]`; `AddTransactionScreen` intentionally keeps vertical wheel/list scrolling for speed `[owner, code]`)*
  4. `FloatingNavBar` (frosted dark floating dock + floating Rose AI FAB) `[owner, code]`
  5. `OrbitalPersonCarousel` + `SharedAvatarMorphOverlay` (3D arc contact selector on Loans) `[owner, code]`
  6. `HabitHiveCanvas` (honeycomb goal hives on `MyGoalsScreen` & AI cards) `[owner, code]`
  7. 3D/Cylindrical & Snap Wheel Pickers (`CylindricalFeatureWheel`, `DateWheelColumn`, `AuthInlineBirthDateWheel`, `TimeoutWheelPickerSheet`) + `PhysicsBubbleDashboard` (`Subscriptions`) `[owner, code]`

---

## 3. Structural Clutter Prevention & Typography

- **Hairline Hierarchy over Heavy Shadows** `[inferred from 297x 1dp border vs 30x shadows]`: Cards stay clean on `#FFFFFF` / `SlatePageBg` (`#F8FAFC`) with `1dp` `SlateBorder` (`#E2E8F0`), leaving shadows for floating controls `[code]`.
- **Responsive Without Reflow Thrash** `[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md, code]`: `rememberResponsiveSpec()` and `responsiveTextSize()` scale padding (`14/18/24dp`) and hero numbers down smoothly to `320dp` phones and cap content at `600dp` on tablets (`ui/Responsive.kt`) `[code]`.
- **Intentional Screen-Specific Typography** `[owner, code]`: System sans (`FontFamily.Default`) powers core ledgers, `plus_jakarta_sans.ttf` stays scoped to `MyGoalsScreen` and `HabitHiveCanvas`, and `FontFamily.Serif` stays scoped to `AiChatScreen`.
- **Haptic & Privacy Discipline** `[owner, code]`: Tactile haptics remain scoped to the `4` interactive delight files (`HabitHiveCanvas`, `AddLoanBottomSheet`, `DepositBottomSheet`, `RateAppView`); `isPrivacyModeEnabled` hides monetary totals across Home, Accounts, Goals, Loans, Insights, Velocity, Streaks, Wealth, and Subscriptions `[code]`.
- **Reference Quality Benchmark** `[owner]`: Decisions prioritize matching the clarity and polish of **Goals, Loans, Dashboard, Accounts, Insights, and Drawer destinations**.

---

## 4. Remaining Architectural Watchpoints

1. **String Localization Pass (`OQ-10`)**: Several UI screens still retain hardcoded English literals that should be extracted to `strings.xml` (`values/` + `values-ar/`) in a dedicated localization pass `[owner, code]`.
2. **Legacy Inline Hex Cleanup (`OQ-08`)**: `31` shared palette tokens now live in `ui/theme/Color.kt:21-61` and are adopted across Paywall, Wealth, and Subscriptions; remaining older files retain inline `Color(0x...)` literals `[code]`.
3. **Pre-`2026-12-08` Git History (`OQ-14`)**: Commit-level history for early **Home, Goals, Loans, Accounts, Insights, and Onboarding** iterations awaits inspection in a git-enabled repo `[git: NOT FOUND]`.
