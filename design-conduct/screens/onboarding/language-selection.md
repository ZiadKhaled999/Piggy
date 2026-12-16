# Screen: Language Selection (`LanguageSelectionScreen`)

- **Route / Host**: `Screen.LanguageSelection` (pre-onboarding entry route in `PiggyLedgerApp`) `[code] ui/LanguageSelectionScreen.kt:38-42`
- **Source File**: `ui/LanguageSelectionScreen.kt` (L1–405)
- **Type**: Full-screen onboarding gate
- **Owner Tier**: Standard pre-auth onboarding step `[inferred]`

## 1. Purpose & Mental Model
Lets a first-time user select the app's UI language and dialect (`en`, `ar`, or `ar-EG`, defaulting to Egyptian Arabic `"ar-EG"`) on a clean white canvas before entering attribution and onboarding, or jump directly to auth if they already hold an account `[code] ui/LanguageSelectionScreen.kt:43,49,136-174,219-309`.

## 2. Layout Hierarchy
1. **Root Surface (`BoxWithConstraints`, `Color.White`)**: Status and navigation bar inset padding, responsive `widthScale` (`maxWidth / 380.dp`, `0.76..1.12`) and `heightScale` (`maxHeight / 760.dp`, `0.70..1.08`), `widthIn(max = 560.dp)` centered column `[code] ui/LanguageSelectionScreen.kt:46-101`.
2. **Scrollable Body (`Column`, `weight(1f)`, `verticalScroll`)**:
   - **Header**: Top adaptive spacer (`6/14/36.dp`), bold black `NavyDark` title (`20..32.sp`), `TextLight` subtitle (`12..16.sp`) `[code] ui/LanguageSelectionScreen.kt:102-135`.
   - **Three `LanguageOption` Cards (`10/14.dp` gap)**: English (`en`, US flag), Arabic (`ar`, Saudi flag), Egyptian (`ar-EG`, Egypt flag), each with circular flag thumbnail (`30/36/46.dp`), bold title + muted subtitle, and trailing `RadioButton` `[code] ui/LanguageSelectionScreen.kt:136-174,315-404`.
   - **Localized Reassurance Banner (`AnimatedVisibility`)**: `#FFF1F5` pill with `1.dp` `PinkPrimary` border (`0.2f` alpha) reminding users the language can be changed later in Settings `[code] ui/LanguageSelectionScreen.kt:178-205`.
3. **Pinned Bottom CTA Stack**:
   - Primary `NavyDark` button (`language_continue_button`, `48/52/60.dp` height, `16/20.dp` radius) `[code] ui/LanguageSelectionScreen.kt:219-259`.
   - Secondary white `OutlinedButton` (`language_already_account_button`, `1.dp NavyDark` border) `[code] ui/LanguageSelectionScreen.kt:263-308`.

## 3. Entry & Exit Routes
- **Entry**: App startup when `languageSelected == false` `[code] ui/LanguageSelectionScreen.kt:38-42`.
- **Exit**: `Continue` calls `onLanguageSelected()` -> `HearAboutUs`; `Already have an account` marks language, hear-about-us, and onboarding complete synchronously, then calls `onAlreadyHaveAccount()` -> Auth `[code] ui/LanguageSelectionScreen.kt:220-285`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `language_option_en` / `ar` / `ar_eg` (`minHeight = 56..80.dp`) | Tap card or `RadioButton` | Updates `selectedLanguage`, switches border to `2.5.dp PinkPrimary` + `6% PinkPrimary` tint, updates hint banner copy. | `[code] ui/LanguageSelectionScreen.kt:136-174,342-403` |
| `language_continue_button` (`48..60.dp`) | Tap | Persists `languageSelected = true` & `appLanguage`, applies `AppCompatDelegate.setApplicationLocales`, updates default `Locale` & 4 home widgets, invokes `onLanguageSelected()`. | `[code] ui/LanguageSelectionScreen.kt:219-259` |
| `language_already_account_button` (`48..60.dp`) | Tap | Persists `languageSelected`, `heardAboutUs`, and `onboarded` as `true`, applies locale & widget updates if selected, invokes `onAlreadyHaveAccount()`. | `[code] ui/LanguageSelectionScreen.kt:263-308` |

## 5. Data Binding & Formatting
- Writes synchronously to `UserPreferences` (`saveLanguageSelectedSync`, `saveAppLanguageSync`, `saveHeardAboutUsSync`, `saveOnboardedSync`) and refreshes `SummaryWidgetProvider`, `GoalsWidgetProvider`, `HeatmapWidgetProvider`, and `FinancialRingsWidgetProvider` `[code] ui/LanguageSelectionScreen.kt:223-233,267-279`.

## 6. Screen States & Child Modals
- **Pre-selected default**: Initializes with `"ar-EG"` selected so `Continue` is immediately enabled on first render `[code] ui/LanguageSelectionScreen.kt:43,244`.
- **Disabled primary fallback**: `#E2E8F0` fill / `#94A3B8` label if `selectedLanguage == null` `[code] ui/LanguageSelectionScreen.kt:248-249`.
- **Compact / Very Compact adaptation**: Shrinks card heights, flag sizes, paddings, and radii when `maxWidth < 360.dp` or `maxHeight < 680.dp` (`< 330/580.dp` very compact) `[code] ui/LanguageSelectionScreen.kt:58-93,326-341`.

## 7. Tokens & Signature Components
- Colors: `Color.White`, `NavyDark`, `PinkPrimary`, `TextLight`, `#FFF1F5`, `#CBD5E1`, `#E2E8F0` -> `tokens/colors.json` `[code] ui/LanguageSelectionScreen.kt:34-36,187,248,348`.
- Responsive scaling helper formula (`minOf(widthScale, heightScale)`) `[code] ui/LanguageSelectionScreen.kt:54-56`.

## 8. Conduct Links
- Selection card styling & locale persistence -> `conduct/inputs-and-forms.md`
- Pre-auth onboarding routing -> `conduct/navigation.md`
- Compact viewport scaling -> `conduct/responsive.md`

## 9. Known Gaps & Deltas
- Localized hint strings for the `AnimatedVisibility` banner (`L180-182`) are hardcoded directly in Kotlin instead of `res/values/strings.xml` `[code] ui/LanguageSelectionScreen.kt:179-183`.
- Wrapping a clickable `Card` around an independently clickable `RadioButton` exposes two interactive elements per row for accessibility traversal `[code] ui/LanguageSelectionScreen.kt:352,394-396`.
- Flag `Image` calls pass `contentDescription = null` (acceptable as decorative beside explicit language titles) `[code] ui/LanguageSelectionScreen.kt:367`.
