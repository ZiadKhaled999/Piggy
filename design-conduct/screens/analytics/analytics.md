# Screen: Insights / Analytics (`AnalyticsScreen` + Insights Sheets)

- **Route / Host**: `Screen.Analytics` inside `MainContainer` `bottomNavController` `[code] ui/PiggyLedgerApp.kt:807-827`
- **Source Files**: `ui/AnalyticsScreen.kt` (L100–1709), `ui/analytics/InsightsModels.kt` (L19–403), `ui/analytics/InsightsCharts.kt` (L39–352), `ui/analytics/InsightsSheets.kt` (L68–620)
- **Type**: Top-level analytics tab screen
- **Owner Tier**: Best-in-class reference screen `[owner]`

## 1. Purpose & Mental Model
Delivers a high-clarity editorial analytics feed (`#F3F3F7` cool stone canvas, crisp `#FFFFFF` `24.dp`-radius bordered cards, high-contrast `#0B0C10` bar ink, `#6AE3AE` income mint, and `#F43F5E` bar selection) pairing interactive period charts with Pro budgeting metrics and a jump-off to the dark `SpendingVelocityChart` `[code] ui/analytics/InsightsModels.kt:25-43`, `ui/AnalyticsScreen.kt:371-900`.

## 2. Layout Hierarchy
`BoxWithConstraints` (`#F3F3F7`, `analytics_screen`) computing `isCompactWidth = maxWidth < 360.dp` and continuous `fontScale` (`0.80..1.0`) `[code] ui/AnalyticsScreen.kt:371-386`:
1. **Main Scrollable `LazyColumn` (`bottom = 188.dp` clearance for floating bar + nav bar)** `[code] ui/AnalyticsScreen.kt:387-774`:
   - **Header**: Left `38.dp`/`34.dp` (`minimumInteractiveComponentSize()`) back circle (`insights_back_button`), `"Insights"` (`28.sp * fontScale` ExtraBold), right `"All Accounts"` / selected account pill (`insights_account_filter`) `[code] ui/AnalyticsScreen.kt:396-471`.
   - **Card 1 — Spent Capsule Bar Chart (`insights_spent_card`)**: Active bar date/Spent header, currency+amount headline, `"Avg"` badge (`insights_spent_avg_badge`), period-over-period `%` trend (`↑` red / `↓` green when no bar selected), and `SpentCapsuleBarChart` (`176.dp`/`148.dp`) `[code] ui/AnalyticsScreen.kt:474-566`.
   - **Card 2 — Income & Net Card (`insights_income_net_card`)**: Split columns (`Income` vs `Net`, emerald `#10B981` when positive) + `IncomeNetDualBarChart` (`6`-period paired capsules, `92.dp`/`82.dp`) `[code] ui/AnalyticsScreen.kt:569-632`.
   - *(Pro Only)* **Card 3 — Top Categories (`insights_top_categories_card`)**: Header + `"Breakdown"` pill -> `SegmentedCategoryBar` (`10.dp`) + top 4 `CategoryBreakdownRow`s `[code] ui/AnalyticsScreen.kt:634-695`.
   - *(Pro Only)* **Card 4 — Monthly Budget Analytics (`insights_monthly_budget_card`)**: Edit `%` pill (`insights_edit_budget_btn`), left/over headline, `10.dp` `LinearProgressIndicator` (rose/amber/red), and 3 `BudgetMetricPill`s (`Daily safe pace`, `Avg daily spend`, `Projected spend`) `[code] ui/AnalyticsScreen.kt:698-710,1086-1272`.
   - *(Pro Only)* **Card 5 — Category Budgets (`insights_category_budgets_card`)**: Empty quick-suggest top-3 category pills OR active limit rows w/ `7.dp` status progress bar `[code] ui/AnalyticsScreen.kt:713-731,1275-1443`.
   - *(Pro Only, if `accountSpendingItems.isNotEmpty()`)* **Card 6 — Spending by Account (`insights_spending_by_account_card`)**: Tappable account rows w/ `BrandLogo`, tx count, color-matched `5.dp` bar, and local account currency label `[code] ui/AnalyticsScreen.kt:734-745,1446-1527`.
   - **Commitments & Goals Snapshot (`insights_commitments_card`, All users)**: Monthly Subscriptions total (`#7C3AED`), Savings Goals progress (`#059669`), and Payoffs Lent/Borrowed net (`#EA580C`) `[code] ui/AnalyticsScreen.kt:749-763,1530-1708`.
   - *(Free Only)* **Upgrade Banner (`insights_upgrade_banner_card`)**: `#FFF1F5` rose banner routing to Pro paywall `[code] ui/AnalyticsScreen.kt:765-773,964-1015`.
2. **Floating Bottom Controls (`Alignment.BottomCenter`, `bottom = 96.dp`)**: Shadowed white pill period switcher (`DateRange` mode button, `<`, range label, `>`) alongside `48.dp`/`42.dp` circular `BarChart` velocity button (`insights_share_velocity_button`) `[code] ui/AnalyticsScreen.kt:777-900`.

## 3. Entry & Exit Routes
- **Entry**: `FloatingNavBar` Analytics tab, Dashboard `"Spent"` metric card, or `"analytics"` shortcut `[code] ui/PiggyLedgerApp.kt:568-576,739,1007`.
- **Outgoing**: Back button -> `bottomNavController.popBackStack()`; Velocity button -> `Screen.SpendingVelocityChart` (if Pro) or `PaywallFeatureIds.ADVANCED_ANALYTICS` (`GATED_TAP`); Upgrade banner -> `Screen.Settings(PRO)` `[code] ui/AnalyticsScreen.kt:135-141,882-888`, `ui/PiggyLedgerApp.kt:811-826`.

## 4. Interactive Actions & Controls

| Control / `testTag` | Gesture | Response & Effect | Source |
|---|---|---|---|
| `insights_account_filter` | Tap | Opens `AccountSelectorSheet` (`All Accounts` or individual account); clears `selectedBarIndex`. | `[code] ui/AnalyticsScreen.kt:437-469,903-913` |
| `insights_spent_chart` | Tap bar | Toggles `selectedBarIndex` (turns tapped bar `#F43F5E` rose, updates header to bar date & value); second tap deselects. | `[code] ui/analytics/InsightsCharts.kt:61-67,108-113` |
| `insights_top_categories_card` | Tap | Opens `CategoriesBreakdownSheet` with `CategoriesHalfCircleArc`. | `[code] ui/AnalyticsScreen.kt:637-694,927-941` |
| `insights_edit_budget_btn` / `insights_set_category_limit_btn` | Tap | Opens `EditMonthlyBudgetSheet` or `CategoryLimitEditorSheet`. | `[code] ui/AnalyticsScreen.kt:708-729,943-960` |
| `insights_period_mode_button` / range text | Tap | Opens `PeriodModeSheet` (`Weekly`, `Monthly`, `Yearly`). | `[code] ui/AnalyticsScreen.kt:805-849,915-925` |
| `insights_prev_period_button` / `next` | Tap | Steps `periodOffset` backward (`-1`) or forward (`+1`, disabled at `0`). | `[code] ui/AnalyticsScreen.kt:821-869` |
| `insights_share_velocity_button` | Tap | Pro -> `Screen.SpendingVelocityChart(periodMode, periodOffset, selectedAccountId)`; Free -> Paywall. | `[code] ui/AnalyticsScreen.kt:873-898` |

## 5. Data Binding & Formatting
- **Multi-Currency Normalization**: `scopedTransactions` converts every transaction into `displayCurrency` (`selectedAccount.currency ?: appCurrency`) upfront `[code] ui/AnalyticsScreen.kt:189-203`, excluding `LOAN_SYNC` and `transfer` `[code] ui/AnalyticsScreen.kt:213-236`.
- **Series Computation**:
  - `WEEKLY`: 7 day capsules + 6 prior weekly `IncomeNetPoint` pairs.
  - `MONTHLY`: Exact calendar days (`28..31`) in thin `3..7.dp` capsules (labels on days `1, 8, 15, 22, 29`) + 6 prior months.
  - `YEARLY`: 12 month capsules + 6 prior years `[code] ui/analytics/InsightsModels.kt:206-356`.
- **Privacy Mode**: Masks currency values to `"••••••"` / `"••••"` / `"•••"` across cards, avg badge, and breakdown arc `[code] ui/AnalyticsScreen.kt:513,1047,1158`, `ui/analytics/InsightsCharts.kt:273`.

## 6. Screen States
- **Pro vs Free**: Pro unlocks Top Categories, Monthly Budget pace, Category Budgets, Spending by Account, and Velocity chart; Free sees Spent + Income/Net + Commitments snapshot + Upgrade banner (`InsightsUpgradeBannerCard`) `[code] ui/AnalyticsScreen.kt:634-773`.
- **Child Bottom Sheets (5 in `ui/analytics/InsightsSheets.kt`)**:
  1. `CategoriesBreakdownSheet`: `210.dp` `CategoriesHalfCircleArc` (`260°` sweep from `140°` w/ `6°` gaps) + clickable `CategoryBreakdownRow` list `[code] ui/analytics/InsightsSheets.kt:68-159`.
  2. `AccountSelectorSheet`: Checkable `All Accounts` + `BrandLogo` account rows `[code] ui/analytics/InsightsSheets.kt:253-384`.
  3. `PeriodModeSheet`: `Weekly` / `Monthly` / `Yearly` check list `[code] ui/analytics/InsightsSheets.kt:388-444`.
  4. `EditMonthlyBudgetSheet`: Numeric `OutlinedTextField` + pill Save `[code] ui/analytics/InsightsSheets.kt:448-503`.
  5. `CategoryLimitEditorSheet`: 3-column category chip grid + limit field `[code] ui/analytics/InsightsSheets.kt:507-619`.

## 7. Tokens & Signature Components Used
- **Tokens**: Dedicated `InsightsPalette` (`#F3F3F7` bg, `#0B0C10` bar fill, `#F43F5E` selected rose, `#6AE3AE` income mint, `#ECECF0` track, 9 category colors) `[code] ui/analytics/InsightsModels.kt:25-55`.
- **Components**: [`canvases-and-charts.md`](../../components/canvases-and-charts.md) (`SpentCapsuleBarChart`, `IncomeNetDualBarChart`, `SegmentedCategoryBar`, `CategoriesHalfCircleArc`).

## 8. Conduct Links
- Chart & breakdown surface rules -> `conduct/surface-choice.md`, `conduct/feedback.md`
- Responsive `fontScale` scaling -> `conduct/responsive.md`
- Currency normalization & privacy -> `conduct/money-display.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- **Paywall Funnel Inconsistency**: `onGateVelocityChart` opens the inline feature-specific `PaywallFeatureIds.ADVANCED_ANALYTICS` paywall `[code] ui/AnalyticsScreen.kt:135-140`, whereas `InsightsUpgradeBannerCard`'s `onOpenMainPaywall` navigates out to `Screen.Settings(PRO)` `[code] ui/PiggyLedgerApp.kt:823-825`.
- **Small Icon Buttons in Floating Pill**: Period mode / prev / next `IconButton`s (`32..38.dp`) lack `minimumInteractiveComponentSize()` (`<48.dp`) `[code] ui/AnalyticsScreen.kt:804-861`.
- **Back Navigation via Tab Stack**: `Screen.Analytics` is a tab screen in `bottomNavController`, yet includes a top-left Back button alongside tab navigation `[code] ui/AnalyticsScreen.kt:408-423`.
- **Account Row Currency Label**: `SpendingByAccountCard` displays `item.account.currency` symbol next to `item.spent`, even though `item.spent` was already converted into `displayCurrency` when `All Accounts` is active `[code] ui/AnalyticsScreen.kt:195-202,287-289,1515-1517`.
