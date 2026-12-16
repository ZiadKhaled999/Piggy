# Wheel & Orbital Pickers

## 1. Identity & Provenance

| Component | Classification | Source | Call Sites |
|---|---|---|---|
| `CylindricalFeatureWheel` | Hero / Signature Motion | `ui/auth/CylindricalFeatureWheel.kt:98-570` `[code]` | `AuthWelcomeShowcase.kt:238` (Welcome hero) `[code]` |
| `OrbitalPersonCarousel` + `SharedAvatarMorphOverlay` | Signature | `ui/loans/LoansOrbitalCarousel.kt:151-478` `[code]` | `LoansScreen.kt` (People loan carousel) `[code]` |
| `ProfileAvatarCircle` | Reusable (`4` calls) | `ui/loans/LoansOrbitalCarousel.kt:98-131` `[code]` | `OrbitalPersonCarousel`, `SharedAvatarMorphOverlay`, `LoanDetailBottomSheet` `[code]` |
| `DateWheelColumn` | Reusable (`8` calls) | `ui/BirthdayWheelPickerSheet.kt:266-362` `[code]` | `BirthdayWheelPickerSheet` (3 cols), `AuthInlineBirthDateWheel` (3 cols), `TimeoutWheelPickerSheet` (2 cols) `[code]` |
| `AuthInlineBirthDateWheel` | Auth Signature Wheel | `ui/auth/AuthMultiStepComponents.kt:632-766` `[code]` | `AuthSignUpSteps.kt` (Birth date step) `[code]` |
| `TimeoutWheelPickerSheet` | Settings Picker Sheet | `ui/SecuritySubScreens.kt` `431-590` `[code]` | `SecuritySubScreens.kt` (`LockTimeoutSetupScreen`) `[code]` |

## 2. Purpose & Mental Model

Tactile cylindrical and orbital selectors replace flat dropdowns wherever selection should feel playful, spatial, and physical (`[owner]`, `[inferred]` from 3D `rotationX`, C-arc reveals, and shared avatar morphing). Note: `Step1CategoryArcWheelScreen` (`AddTransactionScreen.kt:647`) uses a vertical `LazyColumn` deliberately per `OQ-01`, while PiggyUI retains the Radial Arc Wheel concept in design documentation `[owner, code]` (`AddTransactionScreen.kt:645,675`).

## 3. Anatomy & Slots

### `CylindricalFeatureWheel` (Auth Showcase)
```
Box (full width, stageHeight 256/324.dp, vertical DstIn gradient mask, edgePadding 16/22.dp)
└─ 6x WheelFeatureItem [Spend, Save, Budget, Track, Invest, Plan]
   ├─ Leading 3D Gradient Vector Canvas Icon (52/64.dp, revealed via C-arc focusCurve)
   └─ Label Text (40/50.sp SemiBold, #DAC6D2 -> #FFFFFF, letterSpacing -0.85.sp LTR / 0 RTL)
```
`[code]` (`CylindricalFeatureWheel.kt:83-324`)

### `OrbitalPersonCarousel` + `SharedAvatarMorphOverlay`
- **Stage**: `BoxWithConstraints` `330.dp` tall (`radius 32.dp`, subtle vertical gradient `White -> #F9FAFB@65% -> White`). `[code]`
- **Orbital Node**: `ProfileAvatarCircle` (`144.dp`, `104.dp` `ClassicProfileSilhouette`, `#E5E7EB` 1dp border; diagonal `#64748B` slash + `0.8f` alpha if `allPaid`), Person name (`20.sp ExtraBold`), log count (`12.5.sp Medium`). `[code]`
- **Footer**: Animated pagination dots (`6.dp` vs `24.dp` active `#111827` pill) + hint caption (`11.5.sp #9CA3AF`). `[code]`
- **Morph Overlay**: Tracks `boundsInRoot()` of center `ProfileAvatarCircle`, interpolates (`fromRect` -> `toRect`, `0..1`) at `zIndex(100f)` when opening `LoanDetailBottomSheet`. `[code]`

### `DateWheelColumn` Pickers (3 Contexts)
- Unified `220.dp` height, `44.dp` item height, `contentPadding vertical 88.dp`, `rememberSnapFlingBehavior`. `[code]`
- **Highlight pill (`44.dp`, radius `14.dp`)**:
  - `BirthdayWheelPickerSheet`: `PinkPrimary@8%`, border `1.dp PinkPrimary@28%` + modal sheet (`Cancel`/`Save`). `[code]`
  - `AuthInlineBirthDateWheel`: `PinkPrimary@8%`, border `1.dp PinkPrimary@18%`, plus `52.dp` top & bottom background gradient fade masks (`AuthMultiStepComponents.kt:693-764`). `[code]`
  - `TimeoutWheelPickerSheet`: Cool slate `#F3F4F6` borderless pill + `Cancel` / `#E11D48 Done` text header (`SecuritySubScreens.kt:513-552`). `[code]`

## 4. Tokens & Dimensions

| Wheel | Item / Row Height | Scale / Opacity Curve | Perspective / Radius |
|---|---|---|---|
| `CylindricalFeatureWheel` | `84/98.dp` row, visible `\|d\| <= 1.75` `[code]` | `rowScale (0.93..1.0) * pScale`; alpha `0.24..1.0` `[code]` | `radius 134/170.dp`, `perspective 1140.dp`, `angleStep 0.48 rad`, `cameraDistance 24f` `[code]` |
| `OrbitalPersonCarousel` | `144.dp` circle, visible `\|rel\| <= 1.6` `[code]` | `scale = max(0.62f, 1 - 0.24*\|rel\|)`; alpha `0.18..1.0` `[code]` | Elliptical arc `radiusX = min(165.dp, 0.42w)`, `radiusY = 26.dp`, `angle = rel * 0.72` `[code]` |
| `DateWheelColumn` | `44.dp` row in `220.dp` viewport `[code]` | Distance 0: `18.sp Bold` (`#0F172A`); 1: `15.sp 48%`; >=2: `13.sp #94A3B8@55%` `[code]` | Flat snap list (`LazyColumn`) `[code]` |

## 5. States & RTL Behavior
- `CylindricalFeatureWheel`: Supports tap-to-focus (only if settled `|target - current| < 0.08`), vertical drag (`70/80.dp` divisor), auto-advance every `2200ms` when idle, and **explicit RTL mirror** (`dirSign = -1f`, `TransformOrigin(1f, 0.5f)`, `letterSpacing = 0.sp` to avoid Arabic glyph clipping) `[code]` (`CylindricalFeatureWheel.kt:105-305`).
- `AuthInlineBirthDateWheel` & `BirthdayWheelPickerSheet`: Auto-clamps `selectedDay` when month/year changes (`daysInMonth`) `[code]`.

## 6. Motion & Physics
- `CylindricalFeatureWheel`: Frame-rate normalized lerp `alpha = 1 - (1 - k)^(dt/16.67ms)` with `k = 0.35` (dragging) / `0.11` (settling); `BlendMode.DstIn` vertical edge dissolve `[code]` (`CylindricalFeatureWheel.kt:150-206`).
- `OrbitalPersonCarousel`: Snaps via `spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)` (`LoansOrbitalCarousel.kt:247-250`); swipe threshold `42.dp` or `|vx| > 450f`; `SharedAvatarMorphOverlay` controlled by `tween(480, CubicBezier(0.22, 1f, 0.36f, 1f))` (`LoansScreen.kt:180`) `[code]`.

## 7. Haptics & Feedback
- **NONE** (intentional by owner ruling `OQ-05`) in `CylindricalFeatureWheel`, `OrbitalPersonCarousel`, `DateWheelColumn`, `BirthdayWheelPickerSheet`, and `TimeoutWheelPickerSheet` `[owner, code]`.

## 8. Accessibility & Hit Targets
- `CylindricalFeatureWheel`: Stage sets `semantics { contentDescription = auth_wheel_a11y }` + `testTag("auth_feature_wheel")`, items tagged `auth_wheel_item_<id>` `[code]`.
- `DateWheelColumn`: Each row `44.dp` (`OQ-11` accepted compact wheel sizing); tap triggers `animateScrollToItem(index)` `[owner, code]`.
- `OrbitalPersonCarousel`: Tagged `orbital_person_<key>` and `orbital_dot_<i>` (`6.dp` dot visual height accepted per `OQ-11` `[owner, code]`).

## 9. Conduct Cross-References & Notes
- **Intentional Vertical List (`OQ-01`)**: `Step1CategoryArcWheelScreen` (`AddTransactionScreen.kt:645`) deliberately stays vertical for multi-category clarity, while Radial Arc Wheel remains a PiggyUI framework concept `[owner, code]`.
- **Wheel Highlight Style**: Birthday pickers use pink-tinted border highlight; Timeout picker uses gray borderless pill + rose `Done` action `[code]`.
