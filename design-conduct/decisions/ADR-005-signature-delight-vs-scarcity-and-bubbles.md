# ADR-005: Signature Tactile Delight, Bubble Physics Fidelity & Scarcity Gaps

- **Status**: Accepted (`OQ-01`, `OQ-02`, `OQ-03`, `OQ-05` Resolved)
- **Date / Era**: Snapshot 2026-12-11
- **Sources**: `[owner]`, `[code] ui/SubscriptionsScreen.kt:4617-5078`, `[code] ui/AddLoanBottomSheet.kt:1389-1620`, `[code] ui/DepositBottomSheet.kt:405-610`, `[code] ui/loans/LoansOrbitalCarousel.kt:151`, `[code] ui/goals/HabitHiveCanvas.kt:53-308`, `[code] ui/AddTransactionScreen.kt:645-675`, `[code] ui/LiveActionTtsPlayerBar.kt`, `[git: NOT FOUND]`

## Context
Owner guidelines identify **Goals, Loans, Dashboard, Accounts, Insights, and Drawer views** as reference-quality benchmarks powered by dopamine-seeking tactile mechanisms—including `SwipeRightToConfirmBar`, `CustomNumericKeypad`, Radial Category Arc Wheel (concept), `FloatingNavBar`, `OrbitalPersonCarousel`, `HabitHiveCanvas`, and Physics Subscription Bubbles (`[owner]`).

## Decision & Observed Architecture
1. **Subscription Bubble Physics Cloning (`PhysicsBubbleDashboard`)**: Render active subscriptions as interactive 60fps elastic discs using exact container geometry (`6` solver passes, `damping = 0.985f`, `restitution = 0.9f`, radius via square-root price interpolation), gloss highlights, and **`logoBoxDp = ceil(rDp * 2.04f)`** inside `(rDp - 1) * 2` circular clips so merchant logos flush-fill spheres without corner gaps (`[code] ui/SubscriptionsScreen.kt:4426-5078`).
2. **Spatial & Kinetic Financial Primitives**:
   - **Goals**: Zoom/pan `HabitHiveCanvas` honeycomb (`HiveCreamBg`, `plus_jakarta_sans.ttf`, `650ms` hold ring + `LongPress` haptic) (`[code] ui/goals/HabitHiveCanvas.kt:53-308`).
   - **Loans**: `330.dp` 3D elliptical `OrbitalPersonCarousel` + `SharedAvatarMorphOverlay` (`480ms` hero expand) + custom keypad + swipe-to-confirm (`[code] ui/loans/LoansOrbitalCarousel.kt:151`, `[code] ui/AddLoanBottomSheet.kt:1389-1620`).
   - **Chrome**: Persistent frosted obsidian `FloatingNavBar` (`#1E1E2E@85%`) paired with `56.dp` Rose AI FAB (`[code] ui/PiggyLedgerApp.kt:996-1134`).
3. **Intentional Delight Scoping (`OQ-01, OQ-02, OQ-05`)**:
   - **AddTransaction Category Picker (`OQ-01`)**: `Step1CategoryArcWheelScreen` (`ui/AddTransactionScreen.kt:645-675`) deliberately uses a vertical list/wheel for scan clarity while retaining the Radial Category Arc Wheel concept inside PiggyUI docs (`[owner]`).
   - **Keypad vs OS IME (`OQ-02`)**: `CustomNumericKeypad` + `SwipeRightToConfirmBar` remain intentionally exclusive to uncluttered 2-component modal sheets (`AddLoanBottomSheet`, `DepositBottomSheet`); dense multi-field wizards retain standard soft keyboards/buttons (`[owner]`).

## Evolution & Evidence
- Git commit history detailing pre-`2026-12-08` transitions is missing (`[git: NOT FOUND]`).
- Orphaned Paywall demo files (~`1,340` lines) were deleted (`OQ-03`), while `LiveActionTtsPlayerBar` (`235` lines) stays archived/unwired (`OQ-09`) and haptic feedback stays scoped to the 4 tactile files (`HabitHiveCanvas`, `AddLoanBottomSheet`, `DepositBottomSheet`, `RateAppView`; `OQ-05`) (`[owner, code]`).
