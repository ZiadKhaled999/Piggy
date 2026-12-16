# Screen: Services Hub (`ServicesHubScreen` & `ServicesHubSection`)

- **Route / Host**: `Screen.ServicesHub` (`"services_hub"`) `[code] ui/Screens.kt:33`; embedded pager via `ServicesHubSection` on Dashboard `[code] ui/ServicesHubSection.kt:53`
- **Source Files**: `ui/ServicesHubScreen.kt` (L1–174), `ui/ServicesHubSection.kt` (L1–264)
- **Type**: Pushed tile directory (`ServicesHubScreen`) + embedded auto-advancing Dashboard carousel (`ServicesHubSection`) `[code] ui/ServicesHubScreen.kt:34`, `ui/ServicesHubSection.kt:53`
- **Owner Tier**: Standard navigation directory ("most screens reached from the drawer menu" / hub) `[owner]`

## 1. Purpose & Mental Model
Acts as the launcher for auxiliary lifestyle/wealth trackers outside core ledger cashflow: **Subscriptions** and **Wealth & Assets** `[code] ui/ServicesHubScreen.kt:95-113`. Exists in two synchronized forms: a looping teaser pager embedded on Home (`ServicesHubSection`) and a 2-column visual tile grid (`ServicesHubScreen`) `[code] ui/ServicesHubSection.kt:129-185`, `ui/ServicesHubScreen.kt:90-171`.

## 2. Layout Hierarchy
### A. `ServicesHubScreen` (`ui/ServicesHubScreen.kt:34-174`)
1. **Top App Bar (`TopAppBar`)**: `BgWhite`, back arrow (`Icons.AutoMirrored.Filled.ArrowBack`, `NavyDark`), `20.sp` Bold title `"Services"` `[code] ui/ServicesHubScreen.kt:46-66`.
2. **Grid Body (`LazyVerticalGrid`, `GridCells.Fixed(2)`, `BgLight`, `16.dp` padding & `14.dp` gaps, centered max `600.dp`)**: Two equal square (`aspectRatio(1f)`) `ServiceTileCard` tiles (`22.dp` radius, white fill, subtle `1.dp` `#E2E8F0` border, `2.dp` elevation) with `48.dp` pastel icon well, bold title (`15.sp`), and 2-line subtitle (`11.5.sp`, `TextLight`) `[code] ui/ServicesHubScreen.kt:71-173`.

### B. `ServicesHubSection` Dashboard Teaser (`ui/ServicesHubSection.kt:53-264`)
1. **Section Header (`Row`)**: Bold `"Services"` (`19.sp`, `NavyDark`) on start; clickable `"See All"` (`13.sp`, `PinkPrimary`) + `16.dp` chevron on end `[code] ui/ServicesHubSection.kt:97-137`.
2. **Infinite Carousel (`HorizontalPager`, `Int.MAX_VALUE` or `30000` virtual pages, height `124.dp`)**: Auto-advances every `3000ms` via `animateScrollToPage` with `700ms` tween when the pager is not being dragged `[code] ui/ServicesHubSection.kt:61-86,141-185`.
   - Page card applies `lerp` scale (`0.95f..1f`) and alpha (`0.75f..1f`) on `pageOffset` `[code] ui/ServicesHubSection.kt:151-164`.
   - Each card lays out a `52.dp` pastel icon tile (`16.dp` radius), title (`16.sp`), 2-line description (`12.5.sp`), and trailing `14.dp` `ChevronRight` inside a white `44.dp`/`22.dp` rounded surface `[code] ui/ServicesHubSection.kt:190-245`.
3. **Pill Indicator Row**: Centered dots morphing between `14.dp x 5.dp` (`PinkPrimary`) active pill and `5.dp` (`NavyDark` 18% alpha) inactive dots `[code] ui/ServicesHubSection.kt:248-262`.

## 3. Entry & Exit Routes
- **Entry (`ServicesHubScreen`)**: Dashboard `ServicesHubSection` `"See All"` tap (`services_hub` route) `[code] ui/ServicesHubSection.kt:120-124`.
- **Outgoing**:
  - `Subscriptions` tile / carousel card -> `Screen.Subscriptions` (`onNavigateToSubscriptions`) `[code] ui/ServicesHubScreen.kt:101`, `ui/ServicesHubSection.kt:175`.
  - `Wealth & Assets` tile / carousel card -> `Screen.WealthCommodities` (`onNavigateToWealth`) `[code] ui/ServicesHubScreen.kt:111`, `ui/ServicesHubSection.kt:176`.
- **Exit**: `BackHandler` (`ui/ServicesHubScreen.kt:38`) and TopAppBar back `IconButton` call `onNavigateBack()` `[code] ui/ServicesHubScreen.kt:38,59`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `Subscriptions` card (grid or pager) | Tap | Opens `SubscriptionsScreen`. | `[code] ui/ServicesHubScreen.kt:101,134`, `ui/ServicesHubSection.kt:175` |
| `Wealth & Assets` card (grid or pager) | Tap | Opens `WealthCommoditiesScreen`. | `[code] ui/ServicesHubScreen.kt:111,134`, `ui/ServicesHubSection.kt:176` |
| Dashboard `"See All"` row | Tap | Navigates to `ServicesHubScreen`. | `[code] ui/ServicesHubSection.kt:120-124` |
| Carousel `HorizontalPager` | Drag | Pauses `3000ms` auto-scroll (`isDragged`) while held, snaps with `700ms` easing. | `[code] ui/ServicesHubSection.kt:64-85` |

## 5. Data Binding & Formatting
Static 2-item catalog derived from localized string resources (`services_sub_title/desc`, `services_wealth_title/desc`); zero financial totals or privacy masking `[code] ui/ServicesHubScreen.kt:95-113`, `ui/ServicesHubSection.kt:33-50`.

## 6. Screen States
Always populated with the 2 core service entries (Subscriptions `#EC4899` on `#FDF2F8`, Wealth `#D97706` on `#FEF3C7`); no empty, loading, error, or child modal states `[code] ui/ServicesHubScreen.kt:95-113`.

## 7. Tokens & Signature Components
- **Palette**: `BgLight`, `BgWhite`, `NavyDark`, `TextLight`, `PinkPrimary`, plus pastel icon wells `#FDF2F8` (rose tint) and `#FEF3C7` (amber tint) `[code] ui/ServicesHubScreen.kt:42,64,98-108`.
- **Geometry**: `22.dp` card corner radius (`1.dp` `#E2E8F0` border), `widthIn(max = 600.dp)` tablet constraint `[code] ui/ServicesHubScreen.kt:78,131,136`.

## 8. Conduct Links
- Navigation hierarchy & back behavior -> `conduct/navigation.md`
- Surface choices (grid directory vs Dashboard carousel) -> `conduct/surface-choice.md`
- Carousel timing & page lerp motion -> `conduct/motion.md`

## 9. Known Gaps & Deltas
- **Small Touch Target**: `"See All"` text row in `ServicesHubSection` uses bare `.clickable {}` with `4.dp` padding (`~24.dp` height, below `48.dp` M3 minimum) and no `testTag` `[code] ui/ServicesHubSection.kt:120-124`.
- **Missing Test Tags**: Neither `ServiceTileCard` nor `ServicesHubSection` cards define `Modifier.testTag(...)` `[code] ui/ServicesHubScreen.kt:129-174`, `ui/ServicesHubSection.kt:190-245`.
- **Color Outlier**: Uses warm amber pastel `#FEF3C7` / `#D97706` for Wealth (matching Wealth theme rather than strict rose-on-slate) `[code] ui/ServicesHubScreen.kt:108-109`, `[owner]`.
