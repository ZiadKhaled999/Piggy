# ADR-003: GPU-Accelerated Drawer Motion & Ultra-Compact Responsive Cards

- **Status**: Accepted
- **Date / Era**: 2026-12-09
- **Sources**: `[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`, `[code] ui/PiggyLedgerApp.kt`, `[code] ui/Responsive.kt`, `[code] ui/SecuritySubScreens.kt`, `[git: NOT FOUND]`

## Context
Two structural polish issues degraded everyday feel:
1. Opening/dragging the `MainContainer` 3D drawer suffered frame drops because scale, rounded corners, and translation recomposed the dashboard subtree on every animation frame, compounded by an eager `12`–`15ms` settle snap and under-damped spring wobble (`[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`).
2. `SecurityClickItem` placed its title, description, AND status badge on one `Row`, squishing descriptions to 1–2 words per line on narrow `320–360dp` phones (`[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`).

## Decision
1. **Zero-Recomposition Drawer Pipeline**:
   - Drive drawer transitions with a single imperative `Animatable` inside `Modifier.graphicsLayer { ... }`, eliminating modifier-chain branching between open and closed states (`[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`).
   - Switch spring physics to `Spring.DampingRatioNoBouncy` at `950f` stiffness and tighten flick velocity detection to `620 px/s` with `rememberUpdatedState` + `derivedStateOf` isolating gesture scope (`[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`).
   - Compute `MainContainer` width/height dimensions once through `BoxWithConstraints` + `rememberResponsiveSpec()` rather than `LocalConfiguration` (`[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`).
2. **Wrapped Security Card Badge Header**:
   - Extract `SecurityTitleBadgeRow` using `FlowRow` inside `SecurityClickItem` so status pills wrap cleanly under the title rather than pinching description text across `320–360dp` phones (`[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`, `[code] ui/SecuritySubScreens.kt`).
   - Harmonize drawer scrim transparency to `0.55f` (up from `0.45f`) to ensure legible contrast over drawer destinations (`[owner-doc: changelog/2026-12-09_drawer_smoothness_and_security_responsive_cards.md]`).

## Evolution & Evidence
- Pre-changelog drawer iterations are unavailable due to missing git logs (`[git: NOT FOUND]`).
- This pattern formalized PiggyUI's container-first responsive rule (`Responsive.kt` `rememberResponsiveSpec()`, later mirrored by `SubscriptionResponsive.kt` `[code]`).

## Consequences & Drift
- **Positive**: Opening the drawer runs GPU-bound without layout thrash, and `SecuritySubScreens` remains readable at `320dp` and up to `200%` font scale.
- **Residual Debt**: Other complex screens (`OnboardingScreen`, `SettingsScreen`) still read `LocalConfiguration.current` directly in places instead of unifying on `Responsive.kt` (`[code]`, see `conduct/responsive.md`).
