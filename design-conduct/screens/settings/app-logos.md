# Screen: Custom App Logos (`AppLogosScreen`)

- **Route / Host**: `SettingsMode.APP_LOGOS` inside `SettingsScreen` (`Screen.Settings("APP_LOGOS")`) `[code] ui/SettingsScreen.kt:238`
- **Source File**: `ui/AppLogosScreen.kt` (L1–377)
- **Type**: Full-bleed settings customization screen (`usesShellPadding = false` `[code] ui/SettingsScreen.kt:252-261`)
- **Owner Tier**: Standard Pro personalization feature

## 1. Purpose & Mental Model
Allows Pro users (and previews for Free users) to preview launcher icon variants against a large top showcase card, select an option from a 2-row icon grid, and apply the Android launcher activity alias change `[code] ui/AppLogosScreen.kt:62-104,256-373`.

## 2. Layout Hierarchy
1. **Canvas (`PinkLightStromalBackground`)**: Edge-to-edge soft pink backdrop (`statusBarsPadding`, `navigationBarsPadding`) `[code] ui/AppLogosScreen.kt:118-124`.
2. **Top Bar**: `48.dp` white circular `ArrowBack` button (`app_logos_back_button`, `#FBCFE8` border) `[code] ui/AppLogosScreen.kt:127-151`.
3. **Scrollable Showcase Body (`weight(1f)`, `horizontal = 20/28.dp`)**:
   - **Hero Preview (`app_logos_hero_preview`)**: `88..108.dp` rounded square (`26.dp` radius) displaying the currently highlighted icon with a `2.5.dp` `#F43F5E` stroke and rose shadow `[code] ui/AppLogosScreen.kt:165-188`.
   - **PRO Pill**: `#FFEEF4` capsule badge (`#BE185D` uppercase text, `#F43F5E` 35% border) `[code] ui/AppLogosScreen.kt:193-206`.
   - **Auto-Fitting Single-Line Headline (`app_logos_title`)**: Starts at `24/28/34.sp` `FontWeight.Black` (`maxLines = 1`) and steps down `1.5.sp` per `onTextLayout` overflow down to `16.sp` `[code] ui/AppLogosScreen.kt:211-237`.
   - **Subtitle (`app_logos_subtitle`)**: `14/15.sp` centered body (`widthIn(max = 360.dp)`) `[code] ui/AppLogosScreen.kt:242-252`.
   - **Logo Grid (`app_logos_options_row`)**: `AppIconHelper.AVAILABLE_ICONS.chunked(3)` rendered as `64/74.dp` squircle cards (`20.dp` radius, `3.dp` `#F43F5E` border + `18.dp` top-right Check badge when active) `[code] ui/AppLogosScreen.kt:257-326`.
4. **Sticky Bottom CTA Bar**: Dark `#141219` circular-pill button (`app_logos_save_button`, `54/58.dp` height, `widthIn(max = 500.dp)`, `#272430` border) `[code] ui/AppLogosScreen.kt:332-373`.

## 3. Entry & Exit Routes
- **Entry**: Drawer / Paywall Pro Themes shortcut -> `SettingsScreen(initialMode = "APP_LOGOS")` `[code] ui/SettingsScreen.kt:238`.
- **Exit**: `BackHandler` and `app_logos_back_button` invoke `onBack()` `[code] ui/AppLogosScreen.kt:70,133-140`. Saving with Pro active invokes `AppIconHelper.applyAppIcon(context, iconKey, restart = true)` which recreates the launcher alias `[code] ui/AppLogosScreen.kt:83-90`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `app_logos_back_button` (`48.dp`) | Tap | Pops back to previous Settings or Drawer destination. | `[code] ui/AppLogosScreen.kt:133-150` |
| `app_logo_option_<key>` (`64/74.dp`) | Tap | Updates local `selectedKey` preview without yet mutating launcher alias. | `[code] ui/AppLogosScreen.kt:102,271-322` |
| `app_logos_save_button` (`54/58.dp`) | Tap | If `!isPremium`, calls `viewModel.openPaywall(PRO_THEMES, GATED_TAP)`; otherwise saves key, shows `Toast`, and restarts app icon alias. | `[code] ui/AppLogosScreen.kt:76-91,345-372` |

## 5. Data Binding & Formatting
- Collects `viewModel.isPremium` and `viewModel.selectedAppIcon`; resolves drawables from `AppIconHelper.AVAILABLE_ICONS` `[code] ui/AppLogosScreen.kt:66-68,103-104`.

## 6. Screen States & Child Modals
- **Free vs Pro Gate**: Free users can freely browse and preview any icon inside the screen before tapping Save triggers the shared paywall (`PaywallFeatureIds.PRO_THEMES`) `[code] ui/AppLogosScreen.kt:77-82`.

## 7. Tokens & Signature Components
- Background: `PinkLightStromalBackground` (`components/loading-and-backgrounds.md`) `[code] ui/AppLogosScreen.kt:118`.
- Palette: Uses dark obsidian `#141219` CTA + rose `#F43F5E` / `#FBCFE8` accents matching `SecurityLightPageShell` `[code] ui/AppLogosScreen.kt:176,353`.

## 8. Conduct Links
- Pro feature gating -> `conduct/confirmation-and-destructive.md`
- Dark pill CTA vs rose palette -> `conduct/surface-choice.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- All icon tile `Image`s pass `contentDescription = null` (TalkBack users cannot distinguish logo options by label) `[code] ui/AppLogosScreen.kt:182,295`.
- Confirmation after saving uses raw `Toast.makeText` instead of `ToastUtil` and immediately triggers `restart = true` alias swap `[code] ui/AppLogosScreen.kt:84-89`.
- Notice `PiggyProMembershipScreen` retains a dead `onNavigateToAppLogos` parameter, so Pro members browsing perks there cannot jump straight here `[code] ui/PiggyProMembershipScreen.kt:107,374-385`.
