# Screen: Notification Parser Settings (`NotificationParserSettingsView`, `InstalledAppPicker` Sheets)

- **Route / Host**: `SettingsMode.NOTIFICATION_PARSER` inside `SettingsScreen` (`Screen.Settings("NOTIFICATION_PARSER")`) `[code] ui/SettingsScreen.kt:239,690-693`
- **Source Files**: `ui/NotificationParserSettingsView.kt` (L1–476), `ui/InstalledAppPicker.kt` (L1–748)
- **Type**: Settings subview (`usesShellPadding = true` `[code] ui/SettingsScreen.kt:252-261`) + `AccountLinkBottomSheet` (plus shared `AppPickerBottomSheet` & `NotificationAutomationSection` exported for `AddEditAccountScreen`)
- **Owner Tier**: Standard Android NotificationListener auto-capture configuration

## 1. Purpose & Mental Model
Manages Android's `NotificationListenerService` opt-in, lets users toggle the master auto-capture switch, filter installed apps (`Financial`, `Watched`, `All`) via live package scanning, and map each watched app either to auto-match or to explicit local accounts `[code] ui/NotificationParserSettingsView.kt:48-102,215-474`.

## 2. Layout Hierarchy
1. **Top Header (`#F8FAFC` background)**: `48.dp` `notification_parser_back_button` + single-line `20.sp` (`minSp = 15f`) title `[code] ui/NotificationParserSettingsView.kt:103-137`.
2. **Permission Banner Card (`RoundedCornerShape(16.dp)`)**: Shifts dynamically between granted (`#F0FDF4` bg, `#BBF7D0` border, green `VerifiedUser` shield) and required (`#FFF7ED` bg, `#FED7AA` border, orange `NotificationsActive` icon + `PinkPrimary` `"Grant Access"` `48.dp`-min button) `[code] ui/NotificationParserSettingsView.kt:146-212`.
3. **Master Switch Card**: White `16.dp`-radius row (`#E2E8F0` border) hosting `notification_parser_master_switch`, automatically disabled and shown `false` whenever `!hasAccess` `[code] ui/NotificationParserSettingsView.kt:215-257`.
4. **Search & Tab Strip**: `OutlinedTextField` (`notification_parser_search`) + horizontal `LazyRow` of 3 `FilterChip`s (`Financial`, `Watched (N)`, `All`) `[code] ui/NotificationParserSettingsView.kt:260-310`.
5. **Installed Apps `LazyColumn` (`weight(1f)`)**:
   - Each card displays `40.dp` `AppPackageIcon`, app name + optional blue `"Finance"` badge (`#EFF6FF` / `#1D4ED8`), package ID, and `Checkbox` (`PinkPrimary`) `[code] ui/NotificationParserSettingsView.kt:313-397`.
   - When `checked && userAccounts.isNotEmpty()`, expands a `40.dp`-min footer chip (`link_app_accounts_<pkg>`) displaying either `"Auto-match account"` or comma-joined linked account names + Edit icon `[code] ui/NotificationParserSettingsView.kt:399-454`.

## 3. Entry & Exit Routes
- **Entry**: `Settings` main menu (`Notification Parser` card) `[code] ui/SettingsScreen.kt:398-404` or `NotificationAccessPromptBottomSheet` deep action.
- **Exit**: `BackHandler(onBack)` and `notification_parser_back_button` pop `modeStack` `[code] ui/NotificationParserSettingsView.kt:70,115-120`.
- **Lifecycle Return**: `LifecycleEventObserver` re-checks `isListenerAccessGranted` and reloads `loadInstalledApps` on `ON_RESUME` after returning from Android OS settings `[code] ui/NotificationParserSettingsView.kt:72-84`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `notification_parser_back_button` (`48.dp`) | Tap | Pops subview. | `[code] ui/NotificationParserSettingsView.kt:115-126` |
| `grant_notification_access_button` (`heightIn >= 48.dp`) | Tap | Opens `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` (fallback `ACTION_SETTINGS`). | `[code] ui/NotificationParserSettingsView.kt:195-209`, `[code] ui/InstalledAppPicker.kt:65-79` |
| `notification_parser_master_switch` | Toggle (`enabled = hasAccess`) | Persists `NotificationParserPrefs.setEnabled(value)`. | `[code] ui/NotificationParserSettingsView.kt:244-255` |
| `notif_filter_{financial,watched,all}` | Tap | Switches `activeFilter` tab (`FINANCIAL`, `WATCHED`, `ALL`). | `[code] ui/NotificationParserSettingsView.kt:285-310` |
| `watch_app_<packageName>` | Tap (`enabled = hasAccess`) | Adds/removes package in DataStore `watchedPackages`. | `[code] ui/NotificationParserSettingsView.kt:323-333` |
| `link_app_accounts_<packageName>` | Tap | Sets `editingAppForLink` -> opens `AccountLinkBottomSheet`. | `[code] ui/NotificationParserSettingsView.kt:401-407,462-474` |
| `account_link_auto_match` / `account_link_item_<id>` / `save_account_links_button` (`52.dp`) | Tap | Selects auto-match (empty set) vs multi-account ID set and saves `prefs.setAccountsForPackage`. | `[code] ui/InstalledAppPicker.kt:621-744` |

## 5. Data Binding & Formatting
- Collects `NotificationParserPrefs` DataStore (`enabled`, `watchedPackages`, `packageAccountMap`) and `viewModel?.allAccounts` filtered to active non-system non-cash accounts (`userAccounts`) `[code] ui/NotificationParserSettingsView.kt:53-61`.
- `loadInstalledApps` excludes core Android system prefixes, scores financial matches via `BankProviderRegistry`, and sorts descending by `matchScore` -> `isFinancial` -> label `[code] ui/InstalledAppPicker.kt:81-134`.

## 6. Screen States & Child Modals
- **`AccountLinkBottomSheet`**: White `ModalBottomSheet` showing `40.dp` `AppPackageIcon`, `"Auto-match"` radio card, `LazyColumn` (`max = 280.dp`) of checkbox account cards (`BrandLogo` `34.dp`), and `52.dp` `PinkPrimary` `"Save"` CTA `[code] ui/InstalledAppPicker.kt:572-747`.
- **Sibling Shared Exports (`InstalledAppPicker.kt`)**:
  - `AppPickerBottomSheet`: Single-select `0.82f`-height sheet with `"Suggested"`/`"All"` chips, optional `"None (SMS only)"` clear row, green `"Best Match"` pill (`score >= 75`), and empty search view `[code] ui/InstalledAppPicker.kt:321-568`.
  - `NotificationAutomationSection`: Embedded compact access banner + `custom_keywords_input` field used by Account creation/edit `[code] ui/InstalledAppPicker.kt:194-315`.

## 7. Tokens & Signature Components
- Uses `AppPackageIcon`, `BrandLogo` (`components/scaffolds-inputs-and-rows.md`), `NavyDark`, `PinkPrimary`, `TextLight` (`tokens/colors.json`), and semantic banner greens/ambers/blues (`#F0FDF4`, `#FFF7ED`, `#EFF6FF`) `[code] ui/NotificationParserSettingsView.kt:36-38,149,371`.

## 8. Conduct Links
- Permission request & settings resume -> `conduct/navigation.md`
- Search & filter lists -> `conduct/empty-loading-error.md`, `conduct/inputs-and-forms.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- Inside `SettingsScreen`, `NOTIFICATION_PARSER` (`usesShellPadding = true`) receives extra outer `statusBarsPadding` + `padding(horizontal = 24.dp)` on top of `NotificationParserSettingsView`'s own `padding(horizontal = 16.dp)`, stacking `40.dp` total horizontal gutter `[code] ui/SettingsScreen.kt:252-265`; `[code] ui/NotificationParserSettingsView.kt:142`.
- `LazyColumn` of filtered apps lacks an explicit empty-state UI when search or `"Watched"` has zero matches (`displayedApps.isEmpty()`), unlike sibling `AppPickerBottomSheet` which renders `SearchOff` `[code] ui/NotificationParserSettingsView.kt:313-458`; `[code] ui/InstalledAppPicker.kt:465-486`.
- `link_app_accounts_<pkg>` chip sets `heightIn(min = 40.dp)` (`<48.dp`) `[code] ui/NotificationParserSettingsView.kt:404`.
- `NotificationAutomationSection` (`InstalledAppPicker.kt`) uses a smaller `36.dp` `"Grant Access"` button (`<48.dp`) vs the `48.dp` button inside `NotificationParserSettingsView` `[code] ui/InstalledAppPicker.kt:261`; `[code] ui/NotificationParserSettingsView.kt:200`.
