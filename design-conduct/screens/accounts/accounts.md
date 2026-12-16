# Screen: Accounts (`AccountsScreen`)

- **Route / Host**: `Screen.Accounts` inside `MainContainer` `bottomNavController` `[code] ui/PiggyLedgerApp.kt:781-805`
- **Source Files**: `ui/AccountsScreen.kt` (L67–1857)
- **Type**: Top-level tab screen
- **Owner Tier**: Best-in-class reference screen `[owner]`

## 1. Purpose & Mental Model
Provides the primary wallet & spending ledger view `[owner]`: a rose-tinted hero card graphs cumulative monthly spend behind the active period total and month-over-month delta, followed by an auto-morphing action bar, swipeable category budget cards, and the chronological transaction feed `[code] ui/AccountsScreen.kt:294-1081`.

## 2. Layout Hierarchy
`Scaffold(containerColor = #F8FAFC)` branching on `accounts.isEmpty()` `[code] ui/AccountsScreen.kt:246-292`:
- **Empty State**: Centered `Column` with `R.drawable.img_no_goals` (`280.dp`), ExtraBold title (`24.sp` `NavyDark`), description (`16.sp` `TextLight`), and `56.dp` `PinkPrimary` `"Add Account"` CTA `[code] ui/AccountsScreen.kt:250-292`.
- **Populated State (`verticalScroll`, `bottom = 70.dp` clearance)** `[code] ui/AccountsScreen.kt:294-1081`:
  1. **Rose-on-Slate Hero (`RoundedCornerShape(bottomStart/End = 32.dp)`)**: Vertical gradient (`PinkPrimary @ 25% -> White`), `statusBarsPadding`, anchored `130.dp` `BackgroundSpendingChart` at bottom (`0.24f` alpha cubic spline) `[code] ui/AccountsScreen.kt:302-330,1718-1813`.
     - Top bar: Left `40.dp` circle account switcher (`BrandLogo` or `ic_nav_accounts`), center Pink pill month selector (`"Month YYYY"`), right `40.dp` symmetry spacer `[code] ui/AccountsScreen.kt:339-393`.
     - Hero metrics: `"Total spent in {Month}"` (`PinkPrimary` accent month), `responsiveTextSize` `38->26.sp` Black total, directional trend arrow + previous-month delta `[code] ui/AccountsScreen.kt:398-441`.
     - Conditional **Budget Warning Card**: Dark `NavyDark` card (`24.dp` radius) shown when `monthlyBudget > 0` and `(progress >= 0.8f || (isCurrentMonth && progress >= 0.5f && daysPassed <= 10))`, with `50.dp` `CircularProgressIndicator` and pacing message `[code] ui/AccountsScreen.kt:244,446-499`.
  2. **`MorphingActionButtonsBar` (`#1E293B` full-width pill)**: 3 buttons auto-cycling expanded state every `3500ms` (Add Transaction / Transfer / All-Time vs This-Month toggle) `[code] ui/AccountsScreen.kt:504-516,1600-1715`.
  3. **Linked Subscriptions Card (Conditional)**: Shown when a specific account is selected and has active linked subscriptions (`testTag = "linked_subscriptions_card"`); `BoxWithConstraints` adapts typography across normal, compact (`<305.dp`), and very compact (`<250.dp`) widths `[code] ui/AccountsScreen.kt:519-683`.
  4. **Spending by Category Carousel**: `HorizontalPager` (`30000` virtual infinite pages, auto-advances every `3500ms` when idle) displaying `100.dp`-tall category cards with depth scale (`0.96..1.0`) and alpha (`0.85..1.0`) `[code] ui/AccountsScreen.kt:686-832`.
  5. **Recent Transactions Feed**: Header (`"Recent Transactions"` + `"See all ->"`), empty track illustration (`img_piggy_track`, `180.dp`), or stacked `14.dp`-radius white cards per transaction `[code] ui/AccountsScreen.kt:891-1079`.

## 3. Entry & Exit Routes
- **Entry**: `FloatingNavBar` Accounts tab or tapping Dashboard `VirtualCardsWidget` `[code] ui/PiggyLedgerApp.kt:738,1006`.
- **Outgoing**: Switcher -> `AddAccount` or `EditAccount(accountId)`; Morphing Bar -> `AddTransactionScreen` sheet or `Screen.TransferMoney`; `"See all"` -> `Screen.AllTransactions(selectedAccountId)` `[code] ui/AccountsScreen.kt:513-514,908,1203,1227`.

## 4. Interactive Actions & Controls

| Control / `testTag` | Gesture | Response & Effect | Hit Target & Notes |
|---|---|---|---|
| Empty `"Add Account"` CTA | Tap | Navigates to `Screen.AddAccount`. | `56.dp` height `[code] ui/AccountsScreen.kt:280-291` |
| Left Account Switcher circle | Tap | Opens Account Switcher `ModalBottomSheet`. | `40.dp` circle (`<48.dp`) `[code] ui/AccountsScreen.kt:345-370` |
| Center Month Selector pill | Tap | Opens `LazyVerticalGrid` 12-month picker sheet. | Padded pill `[code] ui/AccountsScreen.kt:373-389` |
| `MorphingButton` (Add / Transfer / Filter) | Tap | Expands tapped pill (`1.6f` vs `1.0f` weight) and opens `AddTransactionScreen`, navigates to `TransferMoney`, or flips `filterAllTime`. | `44.dp` height (`<48.dp`) `[code] ui/AccountsScreen.kt:1630-1684` |
| Category `HorizontalPager` card | Tap | Opens Spend Limit `ModalBottomSheet` for that category. | `100.dp` height card `[code] ui/AccountsScreen.kt:763-885` |
| `"See all"` row | Tap | Navigates to `Screen.AllTransactions(selectedAccountId)`. | Small padded row `[code] ui/AccountsScreen.kt:904-926` |
| Transaction Card | Tap | Opens Transaction Details `ModalBottomSheet`. | Full-width card `[code] ui/AccountsScreen.kt:1010-1075,1394-1541` |

## 5. Data Binding & Formatting
- **Multi-Currency Normalization**: `totalSpent`, `totalIncome`, and `lastMonthSpent` convert each transaction from its account currency into `displayCurrency` (`selectedAccount.currency ?: appCurrency`), excluding `LOAN_SYNC` and `transfer` keys `[code] ui/AccountsScreen.kt:173-213,1831-1854`.
- **Category Carousel Glitch/Nuance**: `categorySpentMap` sums `-tx.amount` directly without calling `CurrencyConverter.convert` `[code] ui/AccountsScreen.kt:708-720` (unlike `totalSpent` at L182).
- **Transaction Card Formatting**: Shows amount with sign (`-` / `+`) and NO currency symbol, masked to `"••••••"` when `isPrivacyMode` is true `[code] ui/AccountsScreen.kt:1060-1073`; detail sheet includes full timestamp, `"Logged Via"` source string, account logo badge, and sign+currency `[code] ui/AccountsScreen.kt:1428-1538`.

## 6. Screen States
- **Empty Accounts**: Full-screen onboarding-style prompt `[code] ui/AccountsScreen.kt:249-292`.
- **Selected Account + Linked Subs**: Displays `linked_subscriptions_card` `[code] ui/AccountsScreen.kt:519-683`.
- **Empty Transactions (All-Time vs Selected Month)**: Swaps copy (`no_transactions_yet` vs `no_transactions_this_month`) under `img_piggy_track` `[code] ui/AccountsScreen.kt:957-970`.
- **Child Modals (5 Sheets/Dialogs)**:
  1. Account Switcher `ModalBottomSheet` (All Accounts, per-account w/ settings gear -> `EditAccount`, `"Add New Account"`) `[code] ui/AccountsScreen.kt:1084-1257`.
  2. Month Selector `ModalBottomSheet` (grid of `3`-char month abbreviations; no year picker UI inside sheet) `[code] ui/AccountsScreen.kt:1260-1316`.
  3. Edit Budget `ModalBottomSheet` (`showEditBudgetDialog`) `[code] ui/AccountsScreen.kt:1319-1375`.
  4. Category Spend Limit `ModalBottomSheet` (`categoryForLimitDialog`) `[code] ui/AccountsScreen.kt:835-885`.
  5. `AddTransactionScreen` multi-step modal & Transaction Details `ModalBottomSheet` `[code] ui/AccountsScreen.kt:1378-1541`.

## 7. Tokens & Signature Components Used
- **Tokens**: `colors.json` (`PinkPrimary`, `NavyDark`, `TextLight`, `#F8FAFC`, `#1E293B`, `#10B981`, `#EF4444`); `radii.json` (`32.dp` hero bottom, `26.dp` morphing bar, `24.dp` warning card, `14.dp` tx card).
- **Components**: [`canvases-and-charts.md`](../../components/canvases-and-charts.md) (`BackgroundSpendingChart`), [`scaffolds-inputs-and-rows.md`](../../components/scaffolds-inputs-and-rows.md) (`BrandLogo`, `DetailRow`), `MorphingActionButtonsBar`.

## 8. Conduct Links
- Hero rose-on-slate posture & contrast -> `conduct/surface-choice.md`
- Multi-currency normalization & privacy -> `conduct/money-display.md`
- Auto-cycling motion (`3500ms`) -> `conduct/motion.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- **Dead / Orphaned Sheet**: `showEditBudgetDialog` (L86, L1319–1375) has no UI element in `AccountsScreen.kt` setting it `true` — budget editing here is unreachable unless refactored; budget editing is active in `AnalyticsScreen` `[code] ui/AccountsScreen.kt:86,1319`.
- **Currency Mismatch in Category Carousel**: `categorySpentMap` sums raw `tx.amount` without currency conversion when `"All Accounts"` mixes currencies `[code] ui/AccountsScreen.kt:717`.
- **Touch targets `<48.dp`**: Top switcher button (`40.dp`), `MorphingButton` (`44.dp`), and tx/category `contentDescription = null` icons fall below `48.dp` / semantics rules `[code] ui/AccountsScreen.kt:347,1683,1034`.
- **Year cannot be changed in Month Sheet**: Month picker displays `${monthNames[selectedMonth]} $selectedYear`, yet the bottom sheet only renders 12 months with no year stepper `[code] ui/AccountsScreen.kt:382,1279-1313`.
