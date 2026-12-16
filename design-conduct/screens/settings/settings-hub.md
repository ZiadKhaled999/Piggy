# Screen: Settings Hub & Embedded Subviews (`SettingsScreen`, `DetailSettingsView`, `AccountIdentifiers`, `Language`, `Currency`, Legacy Paywall)

- **Route / Host**: `Screen.Settings(mode)` in `PiggyLedgerApp` graph `[code] ui/Screens.kt:30`, `[code] ui/PiggyLedgerApp.kt:850-855`
- **Source Files**: `ui/SettingsScreen.kt` (L1–3002), `ui/CurrencySettingsView.kt` (L1–133)
- **Type**: Stateful multi-mode Settings hub (`modeStack`) + embedded subviews (`LANGUAGE`, `CURRENCY`, `ACCOUNT_IDENTIFIERS`, legacy `PRO` paywall) + dedicated delegated subviews (`PROFILE`, `BACKUP`, `FEEDBACK`, `RATING`, `SECURITY`, `NOTIFICATION_PARSING`, `APP_LOGOS`)
- **Owner Tier**: Owner-highlighted drawer destination hub (`most screens reached from the drawer menu` `[owner]`)

## 1. Purpose & Mental Model
Acts as the central router and visual container for all app configuration modes via an internal `modeStack`, rendering a rose-tinted card list on `MAIN` and switching dynamically between padded shell views (Currency, Language, Security menu, Account Identifiers) and full-bleed specialty sub-flows (`usesShellPadding = false`) `[code] ui/SettingsScreen.kt:208-314,448-707`.

## 2. Layout Hierarchy
1. **Host Column (`SettingsScreen`)**: Applies `statusBarsPadding` + `16.dp`/responsive horizontal gutter only when `usesShellPadding` is `true` (active for `MAIN`, `CURRENCY`, `LANGUAGE`, `SECURITY`, `ACCOUNT_IDENTIFIERS`, `NOTIFICATION_PARSING`) `[code] ui/SettingsScreen.kt:252-275`.
2. **`SettingsMode.MAIN`**: `32.sp` (`minSp = 24f`) bold `Settings` header above a 10-card `SettingsMainContent` list (`12.dp` spacing): `Pending Transactions`, `Account Identifiers`, `Notification Parser`, `Language`, `Feedback`, `Rate App`, `Backup Data`, `Security`, `Piggy Ledger Pro`, and optional `Sign Out` `[code] ui/SettingsScreen.kt:281-300,317-393`. Each `SettingsItem` card uses `PinkPrimary.copy(alpha = 0.03f)` fill, `1.5.dp` `PinkPrimary.copy(alpha = 0.2f)` border, `16.dp` radius, and `48.dp` artwork thumbnail `[code] ui/SettingsScreen.kt:396-445`.
3. **Padded `DetailSettingsView` Shell (`L568-706`)**: Back `IconButton` + `20.sp` title + optional gear `IconButton` on `ACCOUNT_IDENTIFIERS` `[code] ui/SettingsScreen.kt:568-610`.
   - **`LANGUAGE`**: `110.dp` `img_settings_language` hero + 3 country-flag cards (`English US`, `Arabic SA`, `Egyptian ar-EG`) syncing `AppCompatDelegate.getApplicationLocales()` `[code] ui/SettingsScreen.kt:619-680,982-1039`.
   - **`CURRENCY` (`CurrencySettingsView`)**: Search bar (`RoundedCornerShape(14.dp)`) + `LazyColumn` of currency rows (`28.sp` emoji flag, name, `code • symbol`, `PinkPrimary` `Check` on selected row with 8% rose highlight) `[code] ui/CurrencySettingsView.kt:45-131`.
   - **`ACCOUNT_IDENTIFIERS`**: Search field + 4 filter chips (`All`, `E-Wallets`, `Banks`, `Switch & Apps`) + 45 Egyptian providers (`4` E-Wallets, `1` Switch, `40` Banks) displaying `BrandLogo` (`36.dp`), horizontal default keyword tags (`#F1F5F9`), and removable pink custom keyword tags `[code] ui/SettingsScreen.kt:2199-2518`.
   - **`PRO` (when free)**: `PiggyLedgerProView` resolves RevenueCat `CustomerInfo` (`ExpressiveLoadingIndicator` pill while fetching) and renders `PiggyLedgerPaywall` (Monthly/Yearly/Lifetime segmented tabs, `#2563EB`/`#7C3AED`/`PinkPrimary` accents, 9-row Free vs Pro table, offline/error retry banner, Restore link, `54.dp` Upgrade CTA, pricing policy link) `[code] ui/SettingsScreen.kt:1042-1107,1191-1791`.

## 3. Entry & Exit Routes
- **Entry**: Drawer menu items / deep links (`Screen.Settings("PRO" | "BACKUP" | "APP_LOGOS" | ...)`). Note `NotificationParserSettingsView` enters via `SettingsMode.NOTIFICATION_PARSING` `[code] ui/SettingsScreen.kt:210,342,521-524`.
- **Exit**: Single unified `BackHandler` pops `modeStack` or delegates to `onBackClick` `[code] ui/SettingsScreen.kt:219-233`.

## 4. Interactive Actions & Controls

| Control | Trigger | Effect | Source |
|---|---|---|---|
| `SettingsItem` cards (`MAIN`) | Tap | Pushes target `SettingsMode` or invokes `onNavigateToPendingTransactions` / `onSignOutClick`. | `[code] ui/SettingsScreen.kt:324-390` |
| Account Identifiers gear `IconButton` / Provider card / `+` (`36.dp`) | Tap | Opens `ManageCustomKeywordsBottomSheet` or `AddIdentifierBottomSheet` (`SimpleFlowRow` tag wrap, CSV/Arabic-comma split `split(",", "،", ...)`). | `[code] ui/SettingsScreen.kt:601-609,2362-2414,2586-2989` |
| Keyword chip `×` (`14–16.dp`) & `"Clear all"` | Tap | Deletes single keyword or all custom keywords for a provider + `ToastUtil` confirmation. | `[code] ui/SettingsScreen.kt:2456-2471,2669-2676,2892-2965` |
| `CurrencySettingsView` row | Tap | Persists `viewModel.setAppCurrency(code)`. | `[code] ui/CurrencySettingsView.kt:78-84` |
| Paywall plan tabs / Restore / Upgrade CTA (`54.dp`) | Tap | Switches billing metadata, invokes RevenueCat `restorePurchases()` or `purchase()`, refreshes retry trigger on error. | `[code] ui/SettingsScreen.kt:1393-1750` |

## 5. Data Binding & Formatting
- `customIdentifiers` map, `appLanguage`, `appCurrency`, and `isPremium` collected via ViewModel StateFlows `[code] ui/SettingsScreen.kt:457,642,2205`; `[code] ui/CurrencySettingsView.kt:29`.
- `SettingsScreen` owns the `ActivityResultContracts.CreateDocument("application/json")` export launcher passed down into `BackupSettingsView` `[code] ui/SettingsScreen.kt:235-250,497-511`.

## 6. Screen States & Child Modals
- **`AddIdentifierBottomSheet`**: `24.dp`-top sheet showing `44.dp` `BrandLogo`, removable custom tag `SimpleFlowRow`, keyword input, Cancel & Save buttons `[code] ui/SettingsScreen.kt:2586-2737`.
- **`ManageCustomKeywordsBottomSheet`**: Empty mailbox state vs provider cards grouped with custom tag chips & red `"Clear all"` action `[code] ui/SettingsScreen.kt:2741-2989`.
- **Delegated Full Subviews**: Documented separately in [`profile.md`](profile.md), [`backup-and-sync.md`](backup-and-sync.md), [`feedback-and-rating.md`](feedback-and-rating.md), [`security.md`](security.md), [`notifications-parsing.md`](notifications-parsing.md), [`app-logos.md`](app-logos.md), and [`piggy-pro.md`](piggy-pro.md).

## 7. Tokens & Signature Components
- `BrandLogo`, `ExpressiveLoadingIndicator`, `SimpleFlowRow` flow layout (`components/scaffolds-inputs-and-rows.md`, `components/loading-and-backgrounds.md`), `PinkPrimary`, `NavyDark`, `TextLight` (`tokens/colors.json`) `[code] ui/SettingsScreen.kt:2379,2527`.

## 8. Conduct Links
- Stack navigation & hardware back -> `conduct/navigation.md`
- Billing error & toast messaging -> `conduct/feedback.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- **Unused / Dead Legacy Paywall Code**: `SettingsScreen.kt` still compiles 4 unused composables (`PremiumFeatureRow` L1109–1161, `SwipeToUpgradeButton` L1794–1912, `ReshapedPlanCard` L1914–2023, `SlideToPurchase` L2026–2195), and `DetailSettingsView` has unreachable `when(mode)` title/content branches (`PRO` L589/L687, `FEEDBACK`/`RATING`/`BACKUP`/`PROFILE` L585–591) because early `if (mode == ...)` returns intercept them above `L565` `[code] ui/SettingsScreen.kt:459-592,687-689,1109-1161,1794-2195`.
- **Small Icon Hit Targets**: Add-keyword button (`36.dp`, L2411) and inline tag delete `×` icons (`14.dp`, L2461; `16.dp`, L2674; `14.dp`, L2950) fall well below `48.dp` `[code] ui/SettingsScreen.kt:2411,2461,2674,2950`.
- **Hardcoded Fallback / Unlocalized Paywall Copy**: Paywall error `"In-App Billing is not configured."` (L1226) and footer `"This plan includes all features. Learn more."` (L1770, L1775) are hardcoded English strings; `"Clear"` / `"Selected"` in `CurrencySettingsView` also bypass `strings.xml` `[code] ui/SettingsScreen.kt:1226,1770-1775`; `[code] ui/CurrencySettingsView.kt:55,118`.
- **Scrolling Main Hub**: `SettingsMainContent` uses a plain `Column` without `.verticalScroll(rememberScrollState())`, risking vertical clipping on short/compact screens when `Sign Out` is shown (`10` cards) `[code] ui/SettingsScreen.kt:323-392`.
