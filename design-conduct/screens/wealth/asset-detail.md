# Screen: Asset Detail (`AssetDetailScreen`)

- **Route / Host**: `Screens.AssetDetail.route` (`"asset_detail/{assetId}"`) `[code] Screens.kt`, `[code] ui/AssetDetailScreen.kt:56`
- **Source Files**: `ui/AssetDetailScreen.kt` (L1–585), `ui/wealth/WealthViewModel.kt` (L1–289)
- **Type**: Pushed detail view (read-only holding telemetry) `[code] ui/AssetDetailScreen.kt:67-160`
- **Owner Tier**: Standard wealth detail (`gains/losses` emerald/red accent exception) `[owner]`, `[code] ui/AssetDetailScreen.kt:166,289`

## 1. Purpose & Mental Model
Presents valuation, P&L performance, historical trend curve, live purity spot price, and acquisition metadata for a single precious-metal (Gold/Silver) or Bank Certificate holding `[code] ui/AssetDetailScreen.kt:120-162`.

## 2. Layout Hierarchy (`LazyColumn`, `SlatePageBg`)
1. **TopAppBar (`Color.White`)**: `ArrowBack` (`NavyDark`), `"Asset Details"` (`18.sp` Bold), and Privacy eye toggle (`asset_detail_privacy_toggle_button`, `ic_eye_open`/`ic_eye_closed`) `[code] ui/AssetDetailScreen.kt:95-128`.
2. **Asset Hero Card (`24.dp` radius, `SlateBorder`)** `[code] ui/AssetDetailScreen.kt:166-255`:
   - `96.dp` `SlateMutedBg` circle (`2.dp` semantic metal/emerald ring: `GoldPrimary` `#D97706`, `SlateSecondary` `#475569`, `EmeraldStrong` `#059669`) housing `64.dp` `ic_asset_gold` / `ic_asset_silver` / `ic_asset_certificate` drawable.
   - Asset name (`20.sp`), current valuation (`responsiveTextSize(32f, minSp = 22f)` Black, masked `"••••"` when `isPrivacyMode`), and P&L trend line (`TrendingUp`/`TrendingDown`, `% | EGP` or `"••••"`, `EmeraldText` profit / `RedTextDark` loss).
3. **Asset Performance Section (full-bleed white band, `0.dp` shadow)** `[code] ui/AssetDetailScreen.kt:257-287`:
   - Title `"Historical Value Change"` + `160.dp` `AssetTrendChart` (`L302-472`, 15-point interpolated cubic Bezier curve wrapped in `LayoutDirection.Ltr`, `EmeraldSuccess` profit / `RedError` loss, 4 dashed grid lines `SlateBorder`, tap-to-inspect crosshair & tooltip pill masked `"••••"` under Privacy Mode).
4. **Live Market Rate Card (`GOLD` / `SILVER` only)** `[code] ui/AssetDetailScreen.kt:474-532`:
   - `PinkPrimary` update icon, current purity rate (`EGP/g`), and `"Updated 50s"` pill badge.
5. **Asset Metadata Card** `[code] ui/AssetDetailScreen.kt:534-575`:
   - Acquisition date row, plus Principal & Annual Rate (Certificate, principal masked `"••••"`) or Weight (`g`), Purity, and Cost Basis (Gold/Silver, cost masked `"••••"`).

## 3. Entry & Exit Routes
- **Entry**: Tapping a holding card or Sell/Inspect flow from `WealthCommoditiesScreen` `[code] ui/WealthCommoditiesScreen.kt`.
- **Exit**: `BackHandler { onBack() }` or TopAppBar `ArrowBack` -> returns to `WealthCommoditiesScreen` `[code] ui/AssetDetailScreen.kt:71,105`.

## 4. Interactive Actions & Controls

| Control | Gesture / Trigger | Response & State Effect | Source |
|---|---|---|---|
| System Back / TopBar Back | Tap / Back | Pops detail route back to Wealth | `[code] ui/AssetDetailScreen.kt:71,105` |
| `asset_detail_privacy_toggle_button` | Tap | Toggles global `isPrivacyMode` masking hero valuation, P&L, trend tooltip, and principal/cost basis to `"••••"` | `[code] ui/AssetDetailScreen.kt:113-125` |
| `AssetTrendChart` (`160.dp`) | Tap | Snaps to nearest of `15` points, draws dashed crosshair + white/colored dot + floating tooltip pill | `[code] ui/AssetDetailScreen.kt:330-465` |

## 5. Data Binding & Formatting
- Observes `WealthViewModel.uiState` (`assetValuations[asset.id]`, `liveRates` polled every `50s`) `[code] ui/wealth/WealthViewModel.kt:98-110`, `[code] ui/AssetDetailScreen.kt:75-92`.
- Formats valuation (`%,.2f`) and cost basis (`%,.0f`) or masks to `"••••"` when `isPrivacyMode = true` `[code] ui/AssetDetailScreen.kt:190-245,540-570`.

## 6. Screen States
- **Loading / Missing Asset**: Full-screen centered `CircularProgressIndicator(color = PinkPrimary)` while `asset == null` `[code] ui/AssetDetailScreen.kt:85-90`.
- **Certificate Variant**: Hides `LiveMarketRateCard` (`if (asset.type == AssetType.CERTIFICATE) return`) and swaps metadata rows `[code] ui/AssetDetailScreen.kt:475,550-568`.

## 7. Tokens & Signature Components
- Promoted `Color.kt` tokens: `SlatePageBg`, `SlateMutedBg`, `SlateBorder`, `SlateSubtle`, `SlateSecondary`, `GoldPrimary`, `EmeraldStrong`, `EmeraldSuccess`, `EmeraldText`, `RedError`, `RedTextDark` `[code] ui/AssetDetailScreen.kt:166-255`.

## 8. Conduct Links
- P&L color exception & Privacy Mode -> `conduct/surface-choice.md`, `conduct/money-display.md`
- Tap-to-inspect LTR chart pattern -> `conduct/responsive.md`, `components/canvases-and-charts.md`

## 9. Notes & Remaining Watchpoints
- **Resolved (`OQ-04` & `OQ-08`)**: Added Privacy Mode eye toggle + `"••••"` masking across valuation, P&L, trend tooltip, principal, and cost basis; adopted promoted `Color.kt` tokens `[code] ui/AssetDetailScreen.kt:113-125,190-245`.
- **Other Watchpoints**: `AssetTrendChart` generates intermediate curve points via `sin(i * 2.0) * 0.05` `[code] ui/AssetDetailScreen.kt:308-322`; `"50s"` pill literal (`L520`) and unused `PerformanceMetric` helper (`L289`) remain `[code] ui/AssetDetailScreen.kt:289,520`.
