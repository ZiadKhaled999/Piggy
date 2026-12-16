# Canvases, Charts & Gamified Sliders

## 1. Identity & Provenance

| Component | Classification | Source | Call Sites |
|---|---|---|---|
| `HabitHiveCanvas` | Hero Signature Canvas | `ui/goals/HabitHiveCanvas.kt:53-749` `[code]` | `MyGoalsScreen.kt` (Tab 2 full canvas) `[code]` |
| `PhysicsBubbleDashboard` | Hero Physics Canvas | `ui/SubscriptionsScreen.kt:4617-5078` `[code]` | `SubscriptionsScreen.kt` (Dashboard card) `[code]` |
| `SpentCapsuleBarChart` | Chart (`2` calls) | `ui/analytics/InsightsCharts.kt:39-151` `[code]` | `AnalyticsScreen`, `AiRichVisualBlocks` `[code]` |
| `IncomeNetDualBarChart` | Chart (`2` calls) | `ui/analytics/InsightsCharts.kt:154-223` `[code]` | `AnalyticsScreen`, `AiRichVisualBlocks` `[code]` |
| `SegmentedCategoryBar` | Chart (`2` calls) | `ui/analytics/InsightsCharts.kt:226-263` `[code]` | `AnalyticsScreen`, `InsightsSheets` `[code]` |
| `CategoriesHalfCircleArc` | Chart (Insights) | `ui/analytics/InsightsCharts.kt:266-351` `[code]` | `CategoriesBreakdownSheet` `[code]` |
| `PixelMatrixCumulativeChart` | Hero Chart | `ui/SpendingVelocityScreen.kt:513-769` `[code]` | `SpendingVelocityScreen`, `SpendingVelocityShareModal` `[code]` |
| `DuoFluidStar` + `TactilePillRatingSlider` | Hero Gamified Input | `ui/RateAppView.kt:562-968` `[code]` | `RateAppView.kt:381,431` `[code]` |

*(Note: PiggyUI retains the Radial Category Arc Wheel as a framework concept (`OPEN_QUESTIONS.md#OQ-01`); `Step1CategoryArcWheelScreen` at `AddTransactionScreen.kt:647` intentionally renders a vertical `LazyColumn` for scan speed `[owner, code]`.)*

## 2. Purpose & Mental Model

Turns dry ledgers into spatial, playful objects (`[owner]`): goals become a pan-able liquid honeycomb, recurring subscriptions bounce like tactile glass orbs, velocity burns like an LED matrix, and app rating rewards interaction with a morphing 2-layer star.

## 3. Anatomy & Mechanics

### `HabitHiveCanvas` (Hexagonal Goals Honeycomb)
- **Surface**: `#F6F5F1` warm alabaster full-bleed `Canvas`; clears `topClearancePx` & `bottomClearancePx` (`NavBar`) `[code]` (`HabitHiveCanvas.kt:46,200`).
- **Hex Geometry**: `baseRadius = min(effectiveW * 0.255, availableH / 4.85, 118.dp)`, `colSpacing = 1.84r`, `rowSpacing = 1.98r`; progress ring (`#F13B5D` / emerald `#05A66B`), `plus_jakarta_sans.ttf` typography, internal `650ms` hold-to-open ring + dark ink (`#161B26`) coaching toast `[code]` (`HabitHiveCanvas.kt:45-78,201-308`).

### `PhysicsBubbleDashboard` (Subscription Orbs)
- **Stage**: `Surface` (`(availableWidth * 1.12f).coerceIn(340.dp, 500.dp)` tall, `radius 24.dp`, `#F5F5F7` bg, `1.dp #E2E8F0` border, `2.dp` shadow) `[code]` (`SubscriptionsScreen.kt:4630-4787`).
- **Exact Bubble Radius & Logo Formula** (`[code]` `SubscriptionsScreen.kt:4484-4495,4930-4995`):
  - `t = ((price - minPrice) / denom).coerceIn(0.0, 1.0)`
  - `minR = max(30f, minDimDp * 0.055f)`, `maxR = max(58f, minDimDp * 0.105f)`
  - `rDp = (minR + sqrt(t) * (maxR - minR)).roundToInt()`, `mass = rPx^2`
  - **Logo Box Formula**: `clipDiameterDp = ((rDp - 1f).coerceAtLeast(1f) * 2f).dp`; inner square **`logoBoxDp = ceil(rDp * 2.04f).dp`** (`requiredSize`) fills edge-to-edge on white backdrop, overlaid with top oval specular sheen (`White 55% -> 0%`) and `1.25.dp` `Black@14%` rim (`SubscriptionsScreen.kt:4932-5071`).

### Analytics & Velocity Charts
- **`SpentCapsuleBarChart`**: `148/176.dp` tall; tap toggles bar (`onSelectIndex`); dense (`>14` pts) capsule `3..7.dp` pill (`radius w/2`), standard `10..38.dp` (`radius 9.dp`), dashed `1.2.dp` average line `[code]` (`InsightsCharts.kt:60-148`).
- **`IncomeNetDualBarChart`**: `82/92.dp` tall; paired `8..13.dp` mint (`Income`) + charcoal/dark (`Spent`) pills (`3.dp` gap) `[code]` (`InsightsCharts.kt:168-207`).
- **`SegmentedCategoryBar`**: `10.dp` full-width pill bar, `3.dp` segment gaps, min `4.dp` width `[code]` (`InsightsCharts.kt:234-260`).
- **`CategoriesHalfCircleArc`**: `210.dp` box, `260deg` sweep from `140deg`, `18.dp` round stroke, `6deg` gaps, center KPI amount `[code]` (`InsightsCharts.kt:285-350`).
- **`PixelMatrixCumulativeChart`**: Dark `#161618` matrix; ember-orange cumulative gradient (`#6E240B -> #A63A11 -> #D94F15 -> #FF6626 -> #FF451C`) vs `#2A2A2E/#37373C` pace silhouette; tap or horizontal drag scrubs buckets (`#2BFF9800` guide) `[code]` (`SpendingVelocityScreen.kt:525-625`).

### `DuoFluidStar` & `TactilePillRatingSlider`
- **`DuoFluidStar`**: Polar wave `r = innerR + (outerR - innerR) * (0.5 + 0.5*cos(5*theta))`; dual radial-gradient 5-point blobs (`lobeRatio` morphing via `tween(360)` + `420ms` color morph + ambient counter-rotation `3500ms`/`4250ms` reversed) `[code]` (`RateAppView.kt:570-757`).
- **`TactilePillRatingSlider`**: `48.dp` touch wrapper over `34.dp` pill track, glossy horizontal-gradient fill, 6 track dots, `28.dp` white thumb scaling to `1.08f` on drag; supports tap & drag with `spring(0.62f, StiffnessMediumLow)` snap `[code]` (`RateAppView.kt:771-967`).

## 4. Motion & Physics Consts

| Canvas | Parameters | Source |
|---|---|---|
| `HabitHiveCanvas` | Hold `650ms`, spring `stiffness=135f`, `damping=19f` (exp decay) `[code]` | `HabitHiveCanvas.kt:45,150-154` |
| `PhysicsBubbleDashboard` | `MIN_SPEED=0.65f`, `MAX_SPEED=14f`, `DAMPING=0.985f`, `RESTITUTION=0.9f`, `6` passes; tap `<250ms & <14.dp`, throw velocity * `0.75f` `[code]` | `SubscriptionsScreen.kt:4426-4430,4873-4920` |
| `RateAppView` Mega Finale | Star keyframes `1250ms`: rot `0->190->540deg`, scale `1->1.22->7.5`, emerald `#10B981` curtain `[code]` | `RateAppView.kt:484-556` |

## 5. Haptics, Accessibility & Drift
- **Haptics**: Only `HabitHiveCanvas` (`TextHandleMove` on hex press down, `LongPress` at `650ms` unlock `[code]`) and `RateAppView` (`TextHandleMove` on step change + `LongPress` on mega submit `[code]`). `PhysicsBubbleDashboard`, `SpentCapsuleBarChart`, and `PixelMatrixCumulativeChart` emit **no haptics** (`[code]`).
- **Accessibility**: Bubble nodes carry `testTag("subscription_bubble_<id>")` and `SubcomposeAsyncImage` uses subscription name; `TactilePillRatingSlider` wraps `34.dp` visual track inside `48.dp` touch box (`RateAppView.kt:804-810`) `[code]`.
