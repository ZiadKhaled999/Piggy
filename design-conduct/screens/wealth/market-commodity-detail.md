# Screen: Market Commodity Detail (`MarketCommodityDetailScreen`)

- **Route / Host**: `Screens.MarketCommodityDetail.route` (`"market_commodity_detail/{type}/{variant}"`) `[code] Screens.kt`, `[code] ui/MarketCommodityDetailScreen.kt:51`
- **Source Files**: `ui/MarketCommodityDetailScreen.kt` (L1–485), `ui/wealth/WealthViewModel.kt` (L1–289)
- **Type**: Pushed detail view `[code] ui/MarketCommodityDetailScreen.kt:51-262`
- **Owner Tier**: Standard wealth commodity detail `[code] ui/MarketCommodityDetailScreen.kt:51`

## 1. Purpose & Mental Model
Displays live Egyptian market spot price per gram for a selected Gold/Silver purity (`24k`, `21k`, `18k`, `999`, `925`, `900`, or `overall`), an interactive 24-hour price curve, and 4 derived market statistics (`24h High`, `24h Low`, `Spread`, `Volatility Index`) `[code] ui/MarketCommodityDetailScreen.kt:68-262`.

## 2. Layout Hierarchy (`LazyColumn`, `SlatePageBg`)
1. **TopAppBar (`Color.White`)**: `ArrowBack`, formatted commodity title (`"GOLD 24k"` etc.), Privacy eye toggle (`market_detail_privacy_toggle_button`, `ic_eye_open`/`ic_eye_closed`), and `Refresh` `IconButton` triggering `fetchLivePrices(forceRefresh = true)` `[code] ui/MarketCommodityDetailScreen.kt:95-145`.
2. **Current Price Card (`24.dp` radius, `SlateBorder`)** `[code] ui/MarketCommodityDetailScreen.kt:150-190`: Overline `"LIVE MARKET INFO"`, large spot price (`responsiveTextSize(32f, minSp = 22f)` Black, masked `"••••"` when `isPrivacyMode`), and `"Updated Xs ago"` counter.
3. **24h Interactive Chart Section (`220.dp` `MarketCommodityChart`)** `[code] ui/MarketCommodityDetailScreen.kt:192-226,314-480`:
   - Wrapped in `LayoutDirection.Ltr`; `PinkPrimary` `3.5.dp` cubic curve + `25%` vertical pink fade + `4` dashed grid lines + bottom timeline axis (`"24h ago"`, `"12h ago"`, `"Now"`).
   - Tap snaps to `25` points showing vertical dashed guide, white/pink dot, and clamped `PinkPrimary` tooltip pill (masked `"••••"` under Privacy Mode).
4. **2x2 Market Stats Grid (`MarketStatCard`)** `[code] ui/MarketCommodityDetailScreen.kt:228-305`: `Highest 24h`, `Lowest 24h`, `Market Spread`, and `Volatility Index` (`%`), each with a `36.dp` `SlateMutedBg` icon badge and `22.sp` Black figure (monetary stats masked `"••••"` in privacy mode).
5. **Market Info Disclaimer Banner**: `PinkPrimary` 5% tinted `18.dp` card with `10%` border & source note `[code] ui/MarketCommodityDetailScreen.kt:240-260`.

## 3. Entry & Exit Routes
- **Entry**: Tapping a metal/purity rate card on `WealthCommoditiesScreen` `[code] ui/WealthCommoditiesScreen.kt`.
- **Exit**: `BackHandler { onBack() }` or TopAppBar back `[code] ui/MarketCommodityDetailScreen.kt:56,108`.

## 4. Interactive Actions & Controls

| Control | Gesture / Trigger | Response & State Effect | Source |
|---|---|---|---|
| TopBar Back / System Back | Tap / Back | Pops back to `WealthCommoditiesScreen` | `[code] ui/MarketCommodityDetailScreen.kt:56,108` |
| `market_detail_privacy_toggle_button` | Tap | Toggles `isPrivacyMode`; masks hero price, stat cards, and chart tooltip to `"••••"` | `[code] ui/MarketCommodityDetailScreen.kt:118-130` |
| TopBar `Refresh` `IconButton` | Tap | Calls `viewModel.fetchLivePrices(forceRefresh = true)` | `[code] ui/MarketCommodityDetailScreen.kt:132` |
| `MarketCommodityChart` (`220.dp`) | Tap | Highlights nearest point among `25` bins and positions `PinkPrimary` tooltip pill | `[code] ui/MarketCommodityDetailScreen.kt:330-478` |

## 5. Data Binding & Formatting
- Resolves spot price per gram from `uiState.liveRates` (supports `"overall"`/`"all"` average fallback); formats currency `%,.2f` + `EGP/g` and volatility `%.1f%` (masked `"••••"` in Privacy Mode) `[code] ui/MarketCommodityDetailScreen.kt:68-86,165,295`.

## 6. Screen States
- Populated single-view state; relies on cached `LiveMarketRatesEntity` defaults (`0.0` or last cached rates) while refreshing `[code] ui/wealth/WealthViewModel.kt:23,112-131`.

## 7. Tokens & Signature Components
- **Tokens**: `PinkPrimary`, `NavyDark`, `TextLight`, `SlatePageBg`, `SlateMutedBg`, `SlateBorder`, `SlateSubtle` (`Color.kt:5-26`) `[code] ui/MarketCommodityDetailScreen.kt:95-260`.

## 8. Conduct Links
- Privacy masking & LTR chart inspection -> `conduct/money-display.md`, `conduct/responsive.md`, `components/canvases-and-charts.md`

## 9. Notes & Resolved Gaps
- **Resolved (`OQ-04` & `OQ-08`)**: Wired Privacy Mode toggle + `"••••"` masking to spot price, stat cards, and chart tooltip; adopted `Color.kt` tokens `[code] ui/MarketCommodityDetailScreen.kt:118-130`.
- **Other Watchpoints**: `high24h`, `low24h`, `spread` (`1.5%`), `volatility`, and the `25`-point chart (`MarketCommodityChart`) use seeded pseudorandom curves (`Random(currentRate.toLong())`) `[code] ui/MarketCommodityDetailScreen.kt:85-92,316-324`; `lastUpdatedSecs` evaluates per recomposition.
