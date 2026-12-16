# Screen: About Piggy Ledger (`AboutScreen`, `DarkPinkWebViewScreen`, `OpenSourceLicensesScreen`)

- **Route / Host**: `Screen.About` in `PiggyLedgerApp` navigation graph `[code] ui/Screens.kt:32`, `[code] ui/PiggyLedgerApp.kt:857-861`
- **Source Files**: `ui/AboutScreen.kt` (L1–849), `ui/AboutLicensesAndWebView.kt` (L1–782)
- **Type**: Pushed full-screen drawer destination (`statusBarsPadding` + `navigationBarsPadding`) with in-app WebView, license inspector, and update-status `ModalBottomSheet`
- **Owner Tier**: Standard branded app metadata, legal, attribution, and update checker

## 1. Purpose & Mental Model
Presents Piggy Ledger's brand identity, active app icon preview, semantic version check against Google Play, official website/legal links inside a custom deep-plum WebView, and full open-source library attributions on the pink stromal surface `[code] ui/AboutScreen.kt:150-497`.

## 2. Layout Hierarchy
1. **Background (`PinkLightStromalBackground`)**: Edge-to-edge soft pink canvas `[code] ui/AboutScreen.kt:166`.
2. **Top Bar (`48.dp` `about_back_button`)**: Start-aligned circular white pill (`0.85f`, `#FBCFE8` border) with `Icons.AutoMirrored.Filled.ArrowBack` `[code] ui/AboutScreen.kt:175-202`.
3. **Scrollable Body (`horizontal = responsive.horizontalPadding`, `verticalScroll`)**:
   - **Active App Icon Hero (`about_app_logo`)**: `64..94.dp` rounded square (`20..24.dp` radius) displaying the user's selected `selectedAppIcon` drawable (`AppIconHelper.AVAILABLE_ICONS`) with rose shadow & `#FBCFE8` border `[code] ui/AboutScreen.kt:106-110,223-248`.
   - **Title, Version & Update Flag**: `27.sp` (`minSp = 20f`) `FontWeight.Black` app name, `BuildConfig.VERSION_NAME`, optional `"Update available"` text (`#BE185D`), and `PinkPrimary` `"Check Updates"` pill button (`about_check_updates_button`, `minHeight = 48.dp`, switches to inline white `CircularProgressIndicator`) `[code] ui/AboutScreen.kt:253-352`.
   - **Card 1 — Attribution & Site (`widthIn(max = 560.dp)`)**: White `0.94f` card (`18..22.dp` radius) with `#FBCFE8` border containing `Icons8` (`https://icons8.com`) and `Website` (`https://piggyapp.top`) `AboutMenuRow` items `[code] ui/AboutScreen.kt:368-413,640-730`.
   - **Card 2 — Legal & Licenses**: Privacy Policy (`https://piggyapp.top/privacy`), Terms of Service (`https://piggyapp.top/terms`), and `Open Source Licenses` (`showOpenSourceLicenses = true`) `[code] ui/AboutScreen.kt:418-477`.
   - **Footer Attribution**: Centered `#94A3B8` copyright + Icons8 credit line `[code] ui/AboutScreen.kt:482-494`.

## 3. Entry & Exit Routes
- **Entry**: Drawer menu -> About row (`Screen.About`).
- **Exit**: `BackHandler` cascades inner overlays first (`webTarget != null` -> clears WebView; `showOpenSourceLicenses` -> returns to About; else `onBack()`) `[code] ui/AboutScreen.kt:123-129`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `about_back_button` (`48.dp`) | Tap | Navigates back to previous destination. | `[code] ui/AboutScreen.kt:184-201` |
| `about_check_updates_button` (`48.dp+`) | Tap | Queries `AppUpdateManagerFactory`; falls back on sideloaded/debug failure to HTTPS Play Store HTML scrape comparing semantic versions (`OkHttpClient`), then either opens Play Store or shows `about_up_to_date_bottom_sheet`. | `[code] ui/AboutScreen.kt:293-325,733-848` |
| `about_{icons8,website,privacy_policy,terms}_row` (`minimumInteractiveComponentSize`) | Tap | Sets `webTarget` to open `DarkPinkWebViewScreen`. | `[code] ui/AboutScreen.kt:378-461,650-654` |
| `about_open_source_licenses_row` | Tap | Opens `OpenSourceLicensesScreen`. | `[code] ui/AboutScreen.kt:466-475` |
| `license_item_<name>` | Tap | Opens license detail `ModalBottomSheet` with scrollable monospace text & external URL pill CTA (`onOpenUrl` -> `DarkPinkWebViewScreen`). | `[code] ui/AboutLicensesAndWebView.kt:577-780` |
| `webview_back_button` / Reload / Open Externally (`48.dp` each) | Tap | `wv.goBack()` or exits WebView; reloads page; launches system browser `ACTION_VIEW`. | `[code] ui/AboutLicensesAndWebView.kt:322-399` |

## 5. Data Binding & Formatting
- `selectedAppIcon` collected via `collectAsStateWithLifecycle()` dynamically syncs the hero badge with custom launcher icons `[code] ui/AboutScreen.kt:106-110`.
- `APP_OPEN_SOURCE_LIBRARIES` enumerates 16 hardcoded library entries (Compose, Kotlin, Room/DataStore/Work, Credentials, Ktor, OkHttp, Coil, Vico, Lottie, Markdown Renderer, PostHog, RevenueCat, Clerk, Firebase, Robolectric/Roborazzi/JUnit, Icons8) `[code] ui/AboutLicensesAndWebView.kt:131-260`.

## 6. Screen States & Child Modals
- **Up-to-Date Sheet (`about_up_to_date_bottom_sheet`)**: White `28.dp`-top `ModalBottomSheet` (`0.56f` scrim), `img_update_checkmark` (`92..124.dp`, `1.1f` scale), `#FFF1F2` verified pill, bold headline, and `BuildConfig.VERSION_NAME` summary `[code] ui/AboutScreen.kt:500-636`.
- **`DarkPinkWebViewScreen` (`dark_pink_webview_screen`)**: Deep plum `#4A0724` -> `#6B0B35` gradient header, HTTPS lock host label, determinate/indeterminate `#EC4899` progress bar, and `#1F0612` `24.dp` top-rounded WebView card with JavaScript/DOM storage/zoom enabled `[code] ui/AboutLicensesAndWebView.kt:264-493`.
- **`OpenSourceLicensesScreen` (`open_source_licenses_screen`)**: `PinkLightStromalBackground` + `LazyColumn` of library cards (`#E2E8F0` border, `#FFEEF4` license type pill) opening a bottom sheet (`140..320.dp` monospace scroll box + `#BE185D` external URL CTA) `[code] ui/AboutLicensesAndWebView.kt:498-780`.

## 7. Tokens & Signature Components
- Background: `PinkLightStromalBackground` (`components/loading-and-backgrounds.md`) in About & Licenses; bespoke dark-plum `#4A0724`/`#1F0612` palette in WebView `[code] ui/AboutScreen.kt:166`; `[code] ui/AboutLicensesAndWebView.kt:293-296,435`.
- Responsive scaling: Uses `ResponsiveSpec` and `responsiveTextSize` on About and Licenses `[code] ui/AboutScreen.kt:158-164,257`; `[code] ui/AboutLicensesAndWebView.kt:506`.

## 8. Conduct Links
- Interactive sheet & in-app web surfaces -> `conduct/surface-choice.md`
- Hardware back cascading -> `conduct/navigation.md`
- Async Play check feedback -> `conduct/feedback.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- Play Store update fallback scrapes `https://play.google.com/store/apps/details` with a brittle `[[["X.Y.Z"]]]` regex (`checkPlayStoreWebVersionIsNewer`), which can silently misreport if Google alters Play Store HTML markup `[code] ui/AboutScreen.kt:788-800`.
- `about_up_to_date_close_button` and the license sheet close button set `size(36.dp)` AFTER `.minimumInteractiveComponentSize()` (Compose modifier order may clamp visual/layout bounds to `36.dp`) `[code] ui/AboutScreen.kt:549-552`; `[code] ui/AboutLicensesAndWebView.kt:693-695`.
- `DarkPinkWebViewScreen` uses a dark `#1F0612` background behind external web pages, breaking the app's strict light-theme-only identity `[owner]`, `[code] ui/AboutLicensesAndWebView.kt:435,444`.
- Hardcoded hex colors appear throughout (`#FBCFE8`, `#4A0724`, `#BE185D`, `#0F172A`) outside `Theme.kt` tokens `[code] ui/AboutScreen.kt:188,283`; `[code] ui/AboutLicensesAndWebView.kt:293-296`.
