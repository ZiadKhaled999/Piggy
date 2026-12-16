# Screen: Spending Velocity Chart & Share Modal (`SpendingVelocityScreen`)

- **Route / Host**: `Screen.SpendingVelocityChart(periodModeName, periodOffset, accountId)` on `appNavController` `[code] ui/PiggyLedgerApp.kt:365-380`
- **Source Files**: `ui/SpendingVelocityScreen.kt` (L90–969), `ui/analytics/SpendingVelocityModels.kt` (L14–368), `ui/analytics/SpendingVelocityShareHelper.kt` (L30–394)
- **Type**: Pushed full-screen dark analytical canvas + share preview `Dialog`
- **Owner Tier**: Best-in-class specialty view within Insights `[owner]`

## 1. Purpose & Mental Model
Delivers a high-drama dark-matte (`#161618`) cumulative pixel-matrix burnout/velocity chart comparing live period spend (glowing ember-to-bright-orange LED grid) against a charcoal benchmark silhouette, plus a full-screen share composer exporting a crisp `1080x1350` card bitmap `[code] ui/SpendingVelocityScreen.kt:227-508`, `ui/analytics/SpendingVelocityShareHelper.kt:32-314`.

## 2. Layout Hierarchy
### A. Main Canvas (`BoxWithConstraints` `#161618`, `statusBarsPadding`, `navigationBarsPadding`, `spending_velocity_screen`)
1. **Top Action Row (`padding top 8.dp, horizontal 8.dp`)**: Left `42.dp`/`38.dp` charcoal circle (`#232326`) Back (`velocity_back_button`) and Right Share (`velocity_share_button`, both w/ `minimumInteractiveComponentSize()`) `[code] ui/SpendingVelocityScreen.kt:257-301`.
2. **Hero Total & Period Subtitle**: Muted symbol (`36.sp * metricScale`) + Bold figure (`58.sp * metricScale`, `#FAFAFA`, `-1.5.sp` tracking, `velocity_headline_amount`) above `"Spent this week/month/year"` or historical range (`20.sp * widthScale` `#9CA3AF`) `[code] ui/SpendingVelocityScreen.kt:306-348`.
3. **Daily Burn & Projection Pills (Current ongoing period & `dailyBurnRate > 0`)**: Side-by-side `#222226` `10.dp`-radius pills showing `Daily burn: X/d` and orange `Projected: X` (`#FFA26B`) `[code] ui/SpendingVelocityScreen.kt:351-384`.
4. **Interactive Scrubber Tooltip Card (`selectedBucket != null`, `velocity_scrubber_card`)**: Compact `#202024` card (`1.dp` `#3B3B42` border) displaying bucket label/date range, bucket spend, cumulative total, benchmark value, and Ahead (`#34D399`) / Behind (`#FF6626`) delta `[code] ui/SpendingVelocityScreen.kt:387-474`.
5. **`PixelMatrixCumulativeChart` (`weight(1f)`, `velocity_pixel_matrix_canvas`)**:
   - Column resolution: Weekly = `21` (7d x 8h), Monthly = calendar `daysInMonth` (`28..31`), Yearly = `24` (12m x 2 half-months); Rows = `16..28` fitted to viewport `[code] ui/analytics/SpendingVelocityModels.kt:93-199`, `ui/SpendingVelocityScreen.kt:570-585`.
   - Layer 1 (Benchmark): Charcoal-gray rounded cells (`#2A2A2E -> #37373C`) w/ bottom-2-row vignette (`0.38f`, `0.72f`).
   - Layer 2 (Active Spend): 4-stop ember gradient (`#6E240B -> #A63A11 -> #D94F15 -> #FF6626`), bright peak (`#FF451C`) + `cellSize * 2.4f` radial orange glow around active cutoff cell `[code] ui/SpendingVelocityScreen.kt:590-705`.
   - Layer 3: Collision-guarded floating text labels (`"Apr: $9,567"` gray benchmark, `"May: $9,256"` light active shifted left if overlapping) `[code] ui/SpendingVelocityScreen.kt:707-766`.
6. **Footer Insight / Rotating Daily Quote (`velocity_footer_caption`)**: Shows `"spending less"` / `"spending more"` against benchmark, or falls back to a rotating 3-quote daily cycle (`ai_quote_1..3` indexed by local epoch day `dailyVelocityQuoteResId()`) when neutral (`NONE` or `benchmarkFullTotal <= 0`) `[code] ui/SpendingVelocityScreen.kt:219-225,495-507`, `ui/analytics/SpendingVelocityModels.kt:354-367`.

### B. `SpendingVelocityShareModal` (Full-Screen `Dialog`)
Dimmed (`0.65f` black) backdrop; top centered `1080:1350` bitmap preview card (`RoundedCornerShape(24.dp)`, `16.dp` shadow) + bottom white rounded sheet (`topStart/End = 32.dp`) with `"Share"` title, close button, and 3 `64.dp` circular action targets: **Messages** (`#22C55E`), **Save Image** (`#F1F5F9`), **More** (`#F1F5F9`) `[code] ui/SpendingVelocityScreen.kt:771-968`.

## 3. Entry & Exit Routes
- **Entry**: `AnalyticsScreen` floating `BarChart` button (Pro-gated) `[code] ui/AnalyticsScreen.kt:882-888`.
- **Outgoing / Back**: Header Back button & `BackHandler { onBack() }`; Share button renders offscreen `Bitmap` and opens `SpendingVelocityShareModal` `[code] ui/SpendingVelocityScreen.kt:141,152-184`.

## 4. Interactive Actions & Controls

| Control / `testTag` | Gesture | Response & Effect | Source |
|---|---|---|---|
| `velocity_back_button` | Tap | Pops back to `AnalyticsScreen`. | `[code] ui/SpendingVelocityScreen.kt:264-281` |
| `velocity_share_button` | Tap | Synchronously renders `1080x1350` PNG bitmap via `SpendingVelocityShareHelper` and shows `SpendingVelocityShareModal`. | `[code] ui/SpendingVelocityScreen.kt:152-160,283-300` |
| `velocity_pixel_matrix_canvas` | Tap or horizontal drag | Computes hovered bucket column; taps toggle selection, dragging scrubs buckets continuously while rendering `#2BFF9800` highlight band & scrubber card. | `[code] ui/SpendingVelocityScreen.kt:524-563,617-625` |
| `velocity_scrubber_card` close `X` | Tap | Clears `selectedBucket = null`. (`24.dp` target). | `[code] ui/SpendingVelocityScreen.kt:418-433` |
| `velocity_share_messages_btn` / `save_btn` / `more_btn` | Tap | Launches chooser/SMS w/ FileProvider URI or saves to `Pictures/PiggyLedger` via `MediaStore` + Toast. | `[code] ui/SpendingVelocityScreen.kt:883-962`, `SpendingVelocityShareHelper.kt:316-392` |

## 5. Data Binding & Formatting
- **Benchmark Math**: Supports `PRIOR_PERIOD`, `THREE_PERIOD_AVG`, `BUDGET_PACE`, `NONE` + `excludeTransfers` in model `[code] ui/analytics/SpendingVelocityModels.kt:14-68`.
- **Daily Quote Rotation**: `dailyVelocityQuoteResId()` computes `localEpochDays % 3` across `R.string.ai_quote_1..3` `[code] ui/analytics/SpendingVelocityModels.kt:354-367`.
- **Bitmap Share Parity**: `SpendingVelocityShareHelper.createVelocityCardBitmap` duplicates dark matte background, `"Piggy Ledger"` watermark, glow shader, collision-guarded labels, and daily quote/pace footer on an Android `Canvas` `[code] ui/analytics/SpendingVelocityShareHelper.kt:32-314`.

## 6. Screen States
- **Ongoing vs Historical Period**: Ongoing shows current-day cutoff, live burn/projection pills, and time-interpolated `benchAtCutoff`; historical shows full period columns & range label `[code] ui/SpendingVelocityScreen.kt:209-217,351`, `SpendingVelocityModels.kt:298-310`.
- **Privacy Mode**: Masks headline amount, benchmark/active canvas labels, and exported share bitmap to `"••••"` `[code] ui/SpendingVelocityScreen.kt:201-202,710,736`, `SpendingVelocityShareHelper.kt:61-62`.

## 7. Tokens & Signature Components Used
- **Tokens**: Screen-private dark ember palette (`#161618`, `#232326`, `#6E240B`, `#A63A11`, `#D94F15`, `#FF6626`, `#FF451C`, `#2A2A2E`, `#37373C`) — deliberate high-drama exception to light-only app posture `[owner]`.
- **Components**: [`canvases-and-charts.md`](../../components/canvases-and-charts.md) (`PixelMatrixCumulativeChart`), `SpendingVelocityShareModal`.

## 8. Conduct Links
- Dark-canvas surface exception & Light-Theme contrast rule -> `conduct/surface-choice.md`
- Daily quote fallback rule -> `conduct/empty-loading-error.md`
- Scrubber touch gesture -> `conduct/inputs-and-forms.md`

## 9. Locked Owner Decisions (`OQ-06, OQ-11, OQ-13`)
- **Locked Benchmark & Currency Behavior (`OQ-06`)**: `SpendingVelocityScreen` keeps its current benchmark defaults and per-account currency filtering without exposing a UI benchmark switcher or `"All Accounts"` FX conversion (`[owner]`, `[code] ui/SpendingVelocityScreen.kt:105-123`).
- **Approved Dark Specialty Island (`OQ-13`)**: `#161618` dark canvas and dark `1080x1350` share export are approved specialty exceptions alongside dark streak share cards (`[owner]`, `conduct/surface-choice.md`).
- **Compact Scrubber Close Target (`OQ-11`)**: `24.dp` close pill inside `velocity_scrubber_card` remains accepted as-is (`[owner]`, `[code] ui/SpendingVelocityScreen.kt:422`).
