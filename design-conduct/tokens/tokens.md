# PiggyUI Design Tokens Guide

This folder defines PiggyUI's platform-neutral token contract (`[code]` anchored in `ui/theme/Color.kt:5-61`, `Theme.kt:7-29`, `Type.kt`, `Responsive.kt`, and XML resources).

---

## Token Files Index

| File | Scope | Source Anchor | Status |
|---|---|---|---|
| `colors.json` | Brand rose, promoted slate/surface neutrals, emerald/red semantics, role tokens | `ui/theme/Color.kt:5-61`, `Theme.kt:7-29`, `res/values/colors.xml` `[code]` | `31` recurring colors promoted to `Color.kt:21-61` (`OQ-08`) `[code]`; older screens still hold inline hexes |
| `typography.json` | Font families, weights, scale (`11sp`–`28sp`), `responsiveTextSize` | `ui/theme/Type.kt`, `ui/Responsive.kt` `[code]` | Only `bodyLarge` overridden in `Type.kt`; screen fonts intentionally split (`OQ-07`) `[owner, code]` |
| `spacing.json` | Adaptive `ResponsiveSpec` gutters (`14/18/24dp`, cards `14/16/20dp`) & step scale | `ui/Responsive.kt:19-61` `[code]` | Half-steps (`4.5dp`, `3.5dp`) appear in legacy sheets `[code]` |
| `radii.json` | Pill (`999dp`/`CircleShape`), `12/14/16/20/24dp` cards, `28dp` sheets, `32dp` dock | No `Shapes` theme object `[code]` | `27+` distinct corner radii inline; `13dp` and `27dp` ad-hoc anomalies `[code]` |
| `elevation.json` | Border widths (`1dp` dominant) & 6 elevation/shadow levels (`0dp`–`16dp`) | `PiggyLedgerApp.kt`, `DashboardScreen.kt` `[code]` | `border(1.dp)` vastly preferred (`297x`) over shadows (`~30x`) `[inferred]` |
| `motion.json` | 10 duration clusters (`100ms`–`9800ms`), cubic bezier `[0.22, 1, 0.36, 1]`, 3 spring presets | Inline specs (`tween`, `spring`) `[code]` | Centralized constants not yet extracted `[code]` |

---

## Naming & Mapping Rules

1. **Theme Tokens First (`Color.kt:5-61`)** `[owner-doc: app/README.md:81, code]`: Use promoted tokens (`PinkPrimary`, `NavyDark`, `SlatePageBg`, `SlateMutedBg`, `SlateBorder`, `SlateOutline`, `SlateSubtle`, `SlateSecondary`, `HiveCreamBg`, `RoseDeep`, `RoseTintSoft`, `RoseDarkText`, `EmeraldSuccess`, `EmeraldStrong`, `EmeraldText`, `EmeraldBgLight`, `RedError`, `RedDanger`, `RedTextDark`, `RedAlertText`, `RedBgLight`, `RedBorderLight`, `AmberWarning`, `GoldPrimary`, `AmberDark`, `AmberDeep`, `AmberBgLight`, `AmberTintSoft`, `BlueStrong`, `BlueBgLight`, `PurpleDeep`, `PurpleBgLight`).
2. **Light-Only Contract + Approved Dark Islands** `[owner]`: `MainActivity.kt:166` locks `MODE_NIGHT_NO` and `Theme.kt:28` binds `LightColorScheme` `[code]`. Approved dark exceptions: `FloatingNavBar` (`#1E1E2E`), Drawer (`#0F172A -> #1E1B4B`), `DeadlineInAppAlert` (`#0F172A`), `HeatmapWidget` (`#000000`), `SpendingVelocityScreen` (`#161618`), and `AuthWelcomeShowcase` upper canvas (`#030205`) `[owner, code]`.
3. **Typography Ownership (`OQ-07`)** `[owner, code]`: System sans for core financial UI, `Plus Jakarta Sans` scoped to `MyGoalsScreen.kt` & `HabitHiveCanvas.kt`, `Serif` strictly scoped to `AiChatScreen.kt`, and `Monospace` for numeric/legal blocks `[owner, code]`.
4. **Surface Depth**: Default card treatment = `Surface(PureWhite)` + `1dp` `SlateBorder` (`#E2E8F0`) + `16dp` or `20dp` radius + `0dp..2dp` elevation `[inferred]`. Reserve `8dp..16dp` shadows for floating dock, FAB, and top alerts `[code]`.

---

## Remaining Drift Watchpoints

- **Inline Hexes in Unedited Legacy Files**: `AiChatScreen.kt`, `AddLoanBottomSheet.kt`, and `OnboardingScreen.kt` retain inline `Color(0x...)` calls outside `Color.kt` (Paywall, Wealth, and Subscriptions were migrated to `Color.kt` tokens `[code]`).
- **Half-Pixel Typography & Off-Scale Radii**: Legacy `11.5sp`/`12.5sp` type literals and `27dp`/`13dp` radii persist in older composables `[code]`.
