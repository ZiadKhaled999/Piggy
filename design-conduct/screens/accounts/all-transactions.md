# Screen: All Transactions (`AllTransactionsScreen`)

- **Route / Host**: `Screen.AllTransactions(accountId: String? = null)` on `appNavController` `[code] ui/PiggyLedgerApp.kt:357-363`
- **Source Files**: `ui/AllTransactionsScreen.kt` (L51–1031)
- **Type**: Pushed searchable ledger screen (warm alabaster editorial palette)
- **Owner Tier**: Standard drill-down screen `[inferred]`

## 1. Purpose & Mental Model
Provides a fast, editorial-minimal search & multi-filter ledger across all recorded transactions (or scoped to a selected account) without leaving the calm warm-canvas posture used on search/history surfaces `[code] ui/AllTransactionsScreen.kt:54-57,290-368`.

## 2. Layout Hierarchy
Single-column `Column` on warm canvas `#FAF8F6` (`MinimalCanvasBg`) with `statusBarsPadding()` `[code] ui/AllTransactionsScreen.kt:199-564`:
1. **Minimalist Header (`padding horizontal 16.dp, vertical 10.dp`)** `[code] ui/AllTransactionsScreen.kt:206-288`:
   - Left: `44.dp` circle back button (`all_tx_back_button`, white 88%, `1.dp` `#EAE6DF` hairline).
   - Center: `"All Transactions"` (`18.sp` Bold `NavyDark`) + optional selected account subtitle (`11.5.sp` `#78716C`).
   - Right: `44.dp` circle filter button (`all_tx_filter_button`) shifting to `PinkPrimary @ 10%` tint + `9.dp` top-right `PinkPrimary` indicator dot when `hasActiveFilters`.
2. **Pill Search Bar (`RoundedCornerShape(26.dp)`, `minHeight = 46.dp`, `2.dp` elevation)** `[code] ui/AllTransactionsScreen.kt:290-368`:
   - Uses `BasicTextField` (commented as `"matching AI Chat History style"`) with leading search icon and inline `26.dp` clear `X` icon.
3. **Inline Horizontal Pill Filter Strip** `[code] ui/AllTransactionsScreen.kt:371-442`:
   - Type pills (`All`, `Expense`, `Income`, `32.dp` height, `#0F172A` active vs `#F1EFEA` muted) + active time badge pill + `"Reset filters"` Pink pill when `hasActiveFilters`.
4. **Quiet Editorial Summary Line** `[code] ui/AllTransactionsScreen.kt:445-480`:
   - Left count badge (`transaction_count_badge`); right `-Spent` (`NavyDark`) and `+Income` (`#10B981`).
5. **Transaction List / Filtered Empty State** `[code] ui/AllTransactionsScreen.kt:485-563`:
   - Empty: `144.dp` `img_piggy_track`, title, hint, optional `"Reset filters"` `OutlinedButton`.
   - Populated: `LazyColumn` (`spacedBy(8.dp)`, navigation bar bottom padding) of `MinimalTransactionRow` cards (`16.dp` radius, `#EAE6DF` `1.dp` border, `0.dp` shadow).

## 3. Entry & Exit Routes
- **Entry**: `AccountsScreen` `"See all"` link (`initialAccountId = selectedAccountId`) `[code] ui/AccountsScreen.kt:907-909`.
- **Outgoing / Back**: Header back button & `BackHandler { onBack() }` `[code] ui/AllTransactionsScreen.kt:67,213`. *Note*: Parameter `onNavigateToTransfer: () -> Unit = {}` is declared at L65 but unused inside `AllTransactionsScreen` `[code] ui/AllTransactionsScreen.kt:65`.

## 4. Interactive Actions & Controls

| Control / `testTag` | Gesture | Response & Effect | Hit Target & Notes |
|---|---|---|---|
| `all_tx_back_button` | Tap | Calls `onBack()`. | `44.dp` circle (`<48.dp`) `[code] ui/AllTransactionsScreen.kt:212-229` |
| `all_tx_filter_button` | Tap | Opens Filter `ModalBottomSheet`. | `44.dp` circle (`<48.dp`) `[code] ui/AllTransactionsScreen.kt:260-286` |
| `all_tx_search_input` / `all_tx_search_clear` | Type / Tap `X` | Live filters `merchant`, `account.name`, and `account.provider`. | Clear circle `26.dp` (`<48.dp`) `[code] ui/AllTransactionsScreen.kt:333-365` |
| `MinimalFilterPill` | Tap | Switches `selectedTypeFilter` or opens filter sheet on time pill. | `32.dp` height pill (`<48.dp`) `[code] ui/AllTransactionsScreen.kt:379-407,901-925` |
| `MinimalTransactionRow` | Tap | Sets `selectedTxForDetails = tx` -> opens Transaction Details `ModalBottomSheet`. | Full-width card `[code] ui/AllTransactionsScreen.kt:554-560,968-1029` |

## 5. Data Binding & Formatting
- **Account Exclusion**: When `selectedAccountId == null`, excludes transactions belonging to `exclude_from_all` accounts `[code] ui/AllTransactionsScreen.kt:122-141`.
- **Category Parsing**: Splits `"category|description"` merchants via `cleanCategoryKey` and `resolveCategoryDisplayName`, with fallback to `getCategoryAndIconForMerchant` for legacy rows; overrides `loans` icon to `Icons.Default.Payments` `[code] ui/AllTransactionsScreen.kt:939-959`.
- **Summary vs Row Currency**:
  - Top summary strip normalizes `totalSpent` and `totalIncome` to `appCurrency` (`displayCurrency` when filtered by account, though note L465/L473 format with `appCurrency` symbol even when `selectedAccountId != null`!) `[code] ui/AllTransactionsScreen.kt:182-192,465,473`.
  - Individual rows & detail sheet format with the transaction's own `txAccount.currency` `[code] ui/AllTransactionsScreen.kt:792,962,1022`.

## 6. Screen States
- **Populated / Privacy-Masked**: Replaces top totals and row amounts with `"••••"` / `"••••••"` `[code] ui/AllTransactionsScreen.kt:465,473,1022`.
- **Search / Filter Zero**: Displays `img_piggy_track` empty illustration + conditional `"Reset filters"` button `[code] ui/AllTransactionsScreen.kt:485-541`.
- **Child Modals (2 Sheets)**:
  1. **Filter `ModalBottomSheet`**: 4 horizontally scrollable `FilterChip` sections (Account, Type, Date preset, Category) + header `"Reset"` `TextButton` + `52.dp` `"Apply Filters"` `PinkPrimary` button `[code] ui/AllTransactionsScreen.kt:567-754`.
  2. **Transaction Details `ModalBottomSheet`**: `64.dp` pink-tinted icon badge, `responsiveTextSize` `28->20.sp` amount, `"Expense"`/`"Income"` tag, `DetailRow` items (`Title`, optional `Category`, optional `Account` w/ `BrandLogo`, full `Date & Time`, localized `"Logged Via"` source), `NavyDark` `"Close"` button `[code] ui/AllTransactionsScreen.kt:757-897`.

## 7. Tokens & Signature Components Used
- **Tokens**: Screen-private warm minimal tokens (`#FAF8F6`, `#EAE6DF`, `#F1EFEA`, `#78716C`) + `NavyDark`, `PinkPrimary`, `#10B981`, `#EF4444`.
- **Components**: `MinimalFilterPill`, `MinimalTransactionRow`, [`BrandLogo` & `DetailRow`](../../components/scaffolds-inputs-and-rows.md).

## 8. Conduct Links
- Search & filter reset affordances -> `conduct/empty-loading-error.md`
- Currency display & privacy masking -> `conduct/money-display.md`
- Touch targets -> `conduct/responsive.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- **Display-Currency Bug in Summary Strip**: `totalSpent` / `totalIncome` convert transactions into `displayCurrency` (the selected account's currency), yet L465 and L473 label the total with `getCurrencySymbol(appCurrency)` instead of `displayCurrency` `[code] ui/AllTransactionsScreen.kt:182-192,465,473`.
- **Unused Route Prop**: `onNavigateToTransfer` parameter at L65 has no UI trigger `[code] ui/AllTransactionsScreen.kt:65`.
- **Touch targets & semantics**: Header icon buttons (`44.dp`), clear search icon (`26.dp`), and filter pills (`32.dp`) are under `48.dp`; row icons set `contentDescription = null` `[code] ui/AllTransactionsScreen.kt:218,266,352,910,991`.
- **Duplicate Palette Declaration**: Warm editorial hexes (`#FAF8F6`, `#EAE6DF`) are hardcoded as file-private constants matching AI Chat History rather than centralized in `Color.kt` `[code] ui/AllTransactionsScreen.kt:54-57,290`.
