# Changelog — 2026-12-09 (Menu Drawer Smoothness & Security Screen Responsiveness)

## Summary
Eliminated frame-by-frame recomposition and GPU outline thrashing in the navigation drawer, added interactive swipe tracking and back-button handling, and redesigned the Security settings cards and container so titles, status pills, and descriptions adapt cleanly across narrow and compact viewports without mid-word line breaks or inflated card heights.

---

## Changes

### 1. Menu Drawer Smoothness & Open/Close Speed (`ui/PiggyLedgerApp.kt`)
- **Zero Per-Frame Recomposition**: Replaced composition-bound `animateFloatAsState` (`drawerProgress`) in `MainContainer` with a GPU-driven `Animatable(0f)` read exclusively inside `.graphicsLayer { ... }` blocks and a `derivedStateOf` visibility threshold (`isDrawerVisible`). Opening/closing the drawer no longer recomposes `NavHost`, `DashboardScreen`, `FloatingNavBar`, or `DrawerSettingsContent` on every frame.
- **Snappier Motion Spec**: Replaced `tween(220)` with a critically damped high-stiffness spring (`Spring.DampingRatioNoBouncy`, `stiffness = 950f`) for crisp, lag-free transitions.
- **Eliminated Subcomposition & RenderThread Churn**:
  - Replaced `BoxWithConstraints` in both `MainContainer` and `DrawerSettingsContent` with `rememberResponsiveSpec()` to avoid frame-1 subcomposition cost.
  - Replaced the `Card` wrapper and per-frame `RoundedCornerShape((drawerProgress * 28f).dp)` + `shadowElevation` mutations with a lightweight `Box` + cached `RoundedCornerShape(24.dp)` outline.
- **Interactive Gestures & Back Navigation**: Updated `detectHorizontalDragGestures` for 1:1 live finger tracking (`snapTo` + velocity/threshold release snap) in both LTR and RTL layouts, and added `BackHandler(enabled = isDrawerOpen)` to dismiss the drawer with system back navigation.

### 2. Security Screen Text & Card Responsiveness (`ui/SettingsScreen.kt`, `ui/SecuritySubScreens.kt`)
- **Responsive Shell Padding & Scrollability**:
  - Updated `SettingsScreen` shell padding to use `statusBarsPadding()` and responsive horizontal insets (`16.dp` on widths `<= 360.dp`, scaling via `rememberResponsiveSpec()`).
  - Extracted stateless `SecuritySettingsContent` with `verticalScroll`, `navigationBarsPadding()`, `widthIn(max = 600.dp)` centering for wide screens, and a responsive hero banner height (`116.dp..180.dp`).
- **Redesigned `SecurityClickItem` Layout**:
  - Moved the status value (`"Immediately"`, `"Enabled"`, `"Disabled"`, etc.) out of the trailing chevron column into a pill badge aligned via a custom RTL-aware `Layout` (`SecurityTitleBadgeRow`) beside the card title, leaving only the compact `18.dp` chevron at the end of the outer `Row`.
  - Freed the full card text column for both `title` and `description` (~190–215dp on 320–360dp phones instead of ~97dp) and scaled font sizes, padding, and icon sizes via `rememberResponsiveSpec()`, preventing mid-word wrapping and 3x card height inflation.
  - Added single-line `softWrap = false` and `TextOverflow.Ellipsis` guards on status badges and top bar titles, plus slightly tighter horizontal CTA padding on narrow viewports in `SecurityLightPageShell`.

### 3. Tests (`test/.../ui/SecuritySubScreensTest.kt`)
- Added Robolectric Compose UI tests (`securitySettings_cardsStayCompactAndTriggerNavigation_360dp` and `securitySettings_cardsStayCompactOnNarrow320dpScreen`) asserting card display, click navigation, and bounded card heights across `360dp` and `320dp` screen configurations.
