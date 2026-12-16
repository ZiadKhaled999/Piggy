# Navigation Chrome & Action Capsules

## 1. Identity & Provenance

| Component | Classification | Source | Call Sites |
|---|---|---|---|
| `FloatingNavBar` & `NavBarItem` | Signature | `ui/PiggyLedgerApp.kt:996-1134` `[code]` | `PiggyLedgerApp.kt:857` (Main 5-tab shell) `[code]` |
| `DrawerSettingsContent` | Signature Shell | `ui/PiggyLedgerApp.kt:1137-1423` `[code]` | `PiggyLedgerApp.kt:866` (Behind scaled 3D canvas) `[code]` |
| `DeadlineInAppAlert` | Feedback Overlay | `ui/PiggyLedgerApp.kt:921-993` `[code]` | `PiggyLedgerApp.kt:886` (`MainContainer` top overlay) `[code]` |
| `HeaderCircleIconButton` | Reusable (`>=3`) | `ui/LoansScreen.kt:646-667` `[code]` | `LoansScreen.kt` header (3+ actions) `[code]` |
| `FloatingCapsuleCircleButton` | Reusable (`>=3`) | `ui/SubscriptionsScreen.kt:1807-1836` `[code]` | `SubscriptionsScreen.kt` floating filter bar (3 modes) `[code]` |

## 2. Purpose & Mental Model

Keeps core navigation dark-obsidian (`#1E1E2E`) floating above clean light content so the eye stays anchored without boxing tabs to the screen floor (`[inferred]` from floating pill + detached AI FAB in `PiggyLedgerApp.kt:1035-1096`). The drawer lives *underneath* the foreground dashboard, revealed by scaling and 3D-tilting the app canvas right (`[code]` `PiggyLedgerApp.kt:709`).

## 3. Anatomy & Slots

### `FloatingNavBar` + Detached AI FAB
```
Box (full width, bottom-aligned in MainContainer)
├─ Blurred Backdrop Box (matchParentSize, blur 20.dp, vertical alpha gradient 0 -> #1E1E2E@28%)
└─ Row (navigationBarsPadding, pad bottom 16 / top 8 / start-end 16, gap 16.dp)
   ├─ Dark Pill Capsule (weight 1f, shadow 16.dp, radius 32.dp, #1E1E2E@85%, 1.dp White@15%, pad 6.dp)
   │  └─ 5x NavBarItem (46.dp Circle, active = PinkPrimary fill + White 24.dp icon; idle = White@50%)
   │     [Dashboard, MyGoals, Loans, Accounts, Analytics]
   └─ FloatingActionButton (CircleShape, PinkPrimary, shadow 8.dp, 28.dp ic_nav_ai)
```
`[code]` (`PiggyLedgerApp.kt:1001-1134`)

### `HeaderCircleIconButton` vs `FloatingCapsuleCircleButton`
- `HeaderCircleIconButton`: `48.dp` Circle, `3.dp` shadow (`Black 6%`), white bg, `1.dp #F3F4F6` border `[code]` (`LoansScreen.kt:646-667`).
- `FloatingCapsuleCircleButton`: `46.dp` default (`buttonSize`), unselected `#F1F5F9@95%` + `#334155` icon; selected `PinkPrimary` + `White` icon + `4.dp` shadow; icon = `buttonSize * 0.48f` `[code]` (`SubscriptionsScreen.kt:1807-1836`).

## 4. Tokens & Dimensions

| Element | Size / Radius | Surface / Border | Ink / Tint |
|---|---|---|---|
| `FloatingNavBar` Pill | Radius `32.dp`, pad `6.dp` `[code]` | `#1E1E2E` (`85%`), `1.dp White@15%` | `shadow 16.dp Black@35%` |
| `NavBarItem` | `46.dp` `CircleShape`, icon `24.dp` `[code]` | Active: `PinkPrimary` (`#F43F5E`); Idle: none | `#FFFFFF` / `White@50%` |
| AI `FloatingActionButton` | Default M3 FAB (`56.dp`), icon `28.dp` | `MaterialTheme.colorScheme.primary` (`PinkPrimary`) | `#FFFFFF`, `elev 8.dp` |
| `DeadlineInAppAlert` | Radius `20.dp`, pad `16.dp` `[code]` | `NavyDark` (`#0F172A`), `1.dp PinkPrimary@50%` | `PinkPrimary` title, `#FFFFFF` body |
| `DrawerSettingsContent` | Width `72%` (`200..265.dp`) `[code]` | Translucent white (`10%`) Sign-Out card, `radius 14.dp` | `White@90%` items, `PinkPrimary` badge/CTA |

## 5. States & Navigation Behavior
- **`Dashboard` tab**: Pops backstack to start destination (`inclusive = true`, `launchSingleTop = true`) `[code]` (`PiggyLedgerApp.kt:1065-1071`).
- **Tabs 2–5**: Navigate with `saveState = true`, `launchSingleTop = true`, `restoreState = true` `[code]` (`PiggyLedgerApp.kt:1073-1079`).
- **Sub-screens & AI**: Navigated on outer `appNavController` outside the tab host `[code]`.

## 6. Motion & Physics
- **Drawer 3D Transform (`MainContainer`)**: Horizontal drag (>15% opens, <85% closes) drives `Animatable` with `spring(DampingRatioNoBouncy, stiffness = 950f, visibilityThreshold = 0.002f)`; canvas interpolates scale `1f -> 0.80f`, X-shift `(width * 0.72f)`, and Y-tilt (`graphicsLayer`) `[code]` (`PiggyLedgerApp.kt:601-715`).
- **`NavBarItem` Tap**: Explicit `indication = null` (no Material ripple!) `[code]` (`PiggyLedgerApp.kt:1122`).
- **`DeadlineInAppAlert`**: Enters/exits via `slideInVertically { -it } + fadeIn` / `slideOutVertically { -it } + fadeOut` `[code]` (`PiggyLedgerApp.kt:876-880`).

## 7. Haptics & Feedback
- **NONE** in `FloatingNavBar`, `DrawerSettingsContent`, `HeaderCircleIconButton`, or `FloatingCapsuleCircleButton` `[code]`.
- `DrawerSettingsContent` shows circular `PinkPrimary` badge on Pending Transactions when `size > 0` `[code]` (`PiggyLedgerApp.kt:1367-1383`).

## 8. Accessibility & Hit Targets
- **Gap**: `NavBarItem` is `46.dp` (just under `48.dp`) and sets `contentDescription = null` on all 5 tab icons (`PiggyLedgerApp.kt:1111,1129`) `[code]`.
- **Gap**: `FloatingCapsuleCircleButton` defaults to `46.dp` (`<48.dp`) `[code]`.
- `HeaderCircleIconButton` enforces `48.dp` and attaches parameterized `testTag` (`LoansScreen.kt:654-655`) `[code]`.

## 9. Conduct Cross-References & Drift Notes
- **Scroll Clearance Contract (`conduct/responsive.md`)**: Bottom bar height + padding requires screens inside `MainContainer` (e.g. `HabitHiveCanvas`, `Dashboard`, `Loans`, `Accounts`) to reserve ~`100–120.dp` bottom clearance `[code]`.
- **RTL Note**: `DrawerSettingsContent` width & 3D canvas offset direction should verify RTL flipping (`conduct/navigation.md`).
