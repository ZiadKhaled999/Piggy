# Screen: Wealth & Commodities (`WealthCommoditiesScreen`)

- **Route / Host**: `Screens.WealthCommodities.route` (`"wealth_commodities"`) `[code] Screens.kt`, `[code] ui/WealthCommoditiesScreen.kt:94`
- **Source Files**: `ui/WealthCommoditiesScreen.kt` (L1–2160), `ui/wealth/WealthViewModel.kt` (L1–289)
- **Type**: Pushed screen (Wealth portfolio & live commodities tracker) `[code] ui/WealthCommoditiesScreen.kt:94-185`
- **Owner Tier**: Standard (`gains/losses` emerald/red accent exception + 5-color `AssetCardStack` exception) `[owner]`, `[code] ui/WealthCommoditiesScreen.kt:225,1007`

## 1. Purpose & Mental Model
Tracks precious metals (Gold 24k/21k/18k, Silver 999/925/900) and Fixed Deposit Certificates with live EGP valuations, return badges, an interactive timeframe chart, live purity cards, a diversity carousel, and a swipeable stacked card deck `[code] ui/WealthCommoditiesScreen.kt:191-480`.

## 2. Layout Hierarchy (`Scaffold`, `#F8FAFC` + `LazyColumn`)
1. **TopAppBar (`Color.White`)**: `ArrowBack` (`NavyDark`), `"Wealth Portfolio"` (`18.sp` Bold), Privacy eye toggle (`wealth_privacy_toggle_button`, `ic_eye_open`/`ic_eye_closed`), and `Refresh` action (swaps to `20.dp` `PinkPrimary` `CircularProgressIndicator` while `uiState.isLoadingPrices`) `[code] ui/WealthCommoditiesScreen.kt:162-215`.
2. **FAB (`ExtendedFloatingActionButton`)**: `PinkPrimary`, `16.dp` radius, `Add` icon + `"Add Asset"` -> opens `AssetTypePickerBottomSheet` `[code] ui/WealthCommoditiesScreen.kt:152-160`.
3. **Item 1 — Top Portfolio Performance Card (`20.dp` radius, `0.5.dp` shadow, `18.dp` side margin)** `[code] ui/WealthCommoditiesScreen.kt:220-340`:
   - Overline `"TOTAL PORTFOLIO VALUE"` (`11.sp` Bold), large valuation (`28.sp` ExtraBold, masked `"••••"` in privacy mode), P&L pill (`SlatePageBg` + `SlateBorder`, `EmeraldText` `#15803D` profit / `RedTextDark` `#B91C1C` loss), `"Total Return"` caption.
   - Full-bleed `130.dp` `RealDynamicPortfolioChart` + 7-button equal-weight timeframe row (`Now`, `1D`, `3D`, `1W`, `1M`, `6M`, `1Y`, `34.dp` height, `PinkPrimary` active / `SlateMutedBg` inactive).
4. **Item 2 — Live Commodity Market Rates** `[code] ui/WealthCommoditiesScreen.kt:342-395`:
   - Header + `32.dp` `Refresh` `IconButton` + `LazyRow` of 7 `142.dp` `ModernRateCard` tiles (Overall Gold, 24k, 21k, 18k, 999, 925, 900).
5. **Item 3 — Asset Diversity Carousel (`HorizontalPager`)** `[code] ui/WealthCommoditiesScreen.kt:397-455`:
   - 3 `DiversityIndicator` cards (`88.dp` height, `20.dp` radius, `SlateBorder` border, `2070-2135`) auto-advancing every `4000ms` (monetary sum masked `"•••• EGP"` under Privacy Mode).
6. **Item 4 — Holdings Deck (`AssetCardStack`) or Empty Card** `[code] ui/WealthCommoditiesScreen.kt:457-510`:
   - Empty state: `160.dp` `img_no_goals` + helper copy inside `#FFFFFF` bordered card.
   - Populated state: `320.dp` `AssetCardStack` (`L976-1120`) displaying up to `5` cards cycling `PinkPrimary`, `AccentBlue`, `PurplePrimary`, `IndigoPrimary`, `NavyDark`.

## 3. Entry & Exit Routes
- **Entry**: `ServicesHubScreen` / Navigation route `wealth_commodities` `[code] ui/ServicesHubScreen.kt`.
- **Exit**: `BackHandler { onBack() }` or TopAppBar `ArrowBack`; taps on `ModernRateCard` -> `MarketCommodityDetailScreen(type, purity)`; taps on `SwipeableAssetCard` / `"Swipe to navigate"` pill -> `AssetDetailScreen(asset.id)` `[code] ui/WealthCommoditiesScreen.kt:116,172,380,1115`.

## 4. Interactive Actions & Controls

| Control | Gesture / Trigger | Response & State Effect | Source |
|---|---|---|---|
| `wealth_privacy_toggle_button` | Tap | Calls `viewModel.togglePrivacyMode`; masks hero total, P&L, chart tooltips, diversity card sums, and holding deck figures to `"••••"` | `[code] ui/WealthCommoditiesScreen.kt:181-193` |
| TopBar / Section `Refresh` | Tap | Calls `viewModel.fetchLivePrices(forceRefresh = true)` | `[code] ui/WealthCommoditiesScreen.kt:194,358` |
| `RealDynamicPortfolioChart` | Tap | Snaps to nearest point index, renders dashed `SlateSubtle` guide + `EmeraldStrong` EGP tooltip pill (`LayoutDirection.Ltr`) | `[code] ui/WealthCommoditiesScreen.kt:631-915` |
| Timeframe Chips (`Now..1Y`) | Tap | Switches point count (`6..24`) and X-axis captions | `[code] ui/WealthCommoditiesScreen.kt:308,635` |
| `ModernRateCard` (`7` purities) | Tap | Navigates to `MarketCommodityDetailScreen` | `[code] ui/WealthCommoditiesScreen.kt:380` |
| `AssetCardStack` top card | Horizontal drag / fling (`> 28%` width) | Tilts `±12°`, interpolates underlying cards (`scale 0.76..1.0`, `blur 15..0.dp`, `y -36..0.dp`, `alpha 0..1`), flicks off with `DampingRatioLowBouncy` and cycles `currentIndex` | `[code] ui/WealthCommoditiesScreen.kt:976-1115` |
| `SwipeableAssetCard` / `"Swipe to navigate"` | Tap | Navigates to `AssetDetailScreen(asset.id)` | `[code] ui/WealthCommoditiesScreen.kt:1122-1340` |
| Card `3-dots` circle (`46.dp`) | Tap | Opens `AssetActionMenuBottomSheet` | `[code] ui/WealthCommoditiesScreen.kt:1310-1335` |
| `Add Asset` FAB | Tap | Opens `AssetTypePickerBottomSheet` -> 4-step `MultiStepAssetWizardBottomSheet` | `[code] ui/WealthCommoditiesScreen.kt:152,615` |

## 5. Data Binding & Formatting
- Observes `WealthViewModel.uiState` (5-flow `combine` of local UI state + Room flows + 50s polling ticker) `[code] ui/wealth/WealthViewModel.kt:59-110`.
- Asset card number uses `responsiveTextSize(baseSp = 42f, minSp = 28f)` + `"EG"` suffix (masked to `"••••"` with `"EG"` omitted when `isPrivacyMode = true`) `[code] ui/WealthCommoditiesScreen.kt:1122-1275`.

## 6. Screen States & Child Sheets
- **Child Sheets (5 internal `ModalBottomSheet`s)**:
  1. `AssetTypePickerBottomSheet` (`GOLD` `GoldPrimary`, `SILVER` `SlateSecondary`, `CERTIFICATE` `EmeraldStrong`) `[code] ui/WealthCommoditiesScreen.kt:2137-2172`.
  2. `MultiStepAssetWizardBottomSheet` (4-bar progress header + `AnimatedContent` crossfade) `[code] ui/WealthCommoditiesScreen.kt:1540-1950`.
  3. `AssetActionMenuBottomSheet` (Sell `EmeraldSuccess`, Edit Purchase Date `PinkPrimary`, Delete `RedError`) `[code] ui/WealthCommoditiesScreen.kt:1362-1440`.
  4. `SellAssetBottomSheet` (partial/full grams, proceeds input, account radio picker, `EmeraldSuccess` `"Liquidate Now"` CTA) `[code] ui/WealthCommoditiesScreen.kt:1956-2068`.
  5. `DeleteAssetConfirmationBottomSheet` (requires typing exact `asset.name` to enable `RedError` Delete button) `[code] ui/WealthCommoditiesScreen.kt:1443-1502`.
- **Error State**: `LaunchedEffect(uiState.errorMessage)` triggers Material `Snackbar` `[code] ui/WealthCommoditiesScreen.kt:142-146`.

## 7. Tokens & Signature Components
- Multi-step bottom sheet wizard (`4`-segment progress + `AnimatedContent`), `AssetCardStack` (`5`-card blur/scale spring deck), promoted tokens (`SlatePageBg`, `SlateMutedBg`, `SlateBorder`, `SlateSubtle`, `SlateSecondary`, `EmeraldSuccess`, `EmeraldStrong`, `EmeraldText`, `RedError`, `RedTextDark`, `GoldPrimary`) -> `components/canvases-and-charts.md`.

## 8. Conduct Links
- Privacy masking & P&L polarity -> `conduct/money-display.md`, `conduct/surface-choice.md`, `conduct/motion.md`
- Typed-name delete confirmation -> `conduct/confirmation-and-destructive.md`

## 9. Notes & Resolved Gaps
- **Resolved (`OQ-04` & `OQ-08`)**: Wired full Privacy Mode toggle + `"••••"` masking across portfolio total, P&L badge, chart tooltip, diversity cards, and holding cards; migrated screen neutrals/semantics to `Color.kt` tokens `[code] ui/WealthCommoditiesScreen.kt:181-2180`.
- **Resolved — Market Rate Currency Persistence (Room v30)**: `LiveMarketRatesEntity` now persists `currency` and `countryCode` (`MIGRATION_29_30`); when live market rates are unavailable, the UI displays `R.string.not_available` rather than falling back to hardcoded EGP rates `[code] data/Entities.kt`, `[code] data/PiggyLedgerDatabase.kt`, `[code] ui/WealthCommoditiesScreen.kt:1174`.
- **PostHog Session Replay Masking**: Holdings, valuations, and personal asset details are masked via `piggyReplayMask`, while public `ModernRateCard` market rates remain unmasked via `piggyReplayUnmask` `[code] analytics/PiggyAnalytics.kt`.
- **Owner-Brief Card Palette Exception**: `AssetCardStack` rotates `AccentBlue`, `PurplePrimary`, `IndigoPrimary`, and `NavyDark` alongside `PinkPrimary` `[code] ui/WealthCommoditiesScreen.kt:1040`.
- **Other Watchpoints**: `RealDynamicPortfolioChart` builds smooth curve points when `portfolioHistory` has fewer than `5..24` rows `[code] ui/WealthCommoditiesScreen.kt:640-715`; `MiniHoldingSparkline` (`L1504`) and `AssetHoldingCard` (`L1345`) are legacy helpers; compact controls (`32–46.dp`) match `OQ-11` `[owner, code]`.
