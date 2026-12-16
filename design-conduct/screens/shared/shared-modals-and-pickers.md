# Screen: Shared Modals & Pickers

- **Route / Host**: Root overlay hosts (`PiggyLedgerApp.kt`), Settings/Profile, Auth, Accounts, and Dashboard `[code] ui/PiggyLedgerApp.kt:89,128`, `[code] ui/ProfileSettingsView.kt:448,509`, `[code] ui/auth/AuthSignUpSteps.kt:611`, `[code] ui/DashboardScreen.kt:1285`, `[code] ui/AddAccountScreen.kt:322,502,1283`
- **Source Files**:
  - `ui/PermissionHealthBottomSheet.kt` (L1–630)
  - `ui/SignOutBottomSheet.kt` (L1–390)
  - `ui/SlideMessageChannel.kt` (L1–611)
  - `ui/BirthdayWheelPickerSheet.kt` (L1–386)
  - `ui/CardColorPickerSheet.kt` (L1–630)
  - `ui/ImageCropEditor.kt` (L1–1235)
- **Type**: Shared modal bottom sheets, inline channel selector, and full-screen crop dialog `[code] ui/PermissionHealthBottomSheet.kt:221`, `[code] ui/ImageCropEditor.kt:122-143`
- **Owner Tier**: Standard shared utilities `[owner]`, `[inferred]`

## 1. Purpose & Mental Model
Six reusable modal/dialog surfaces shared across flows: permission recovery (`PermissionHealthBottomSheet`), sync-safe sign-out confirmation (`SignOutBottomSheet`), bank SMS vs push listener onboarding (`NotificationAccessPromptBottomSheet` + `SlideMessageChannel`), wheel date selection (`BirthdayWheelPickerSheet`), account card gradient/HSV customization (`CardColorPickerBottomSheet`), and pinch-pan-rotate avatar cropping (`ImageCropEditorDialog`) `[code] ui/PermissionHealthBottomSheet.kt:111-115`, `[code] ui/SignOutBottomSheet.kt:56`, `[code] ui/SlideMessageChannel.kt:49,394`, `[code] ui/BirthdayWheelPickerSheet.kt:68`, `[code] ui/CardColorPickerSheet.kt:118`, `[code] ui/ImageCropEditor.kt:122`.

## 2. Structural Inventory

| Surface | Shell & Size | Visual Anatomy | Source |
|---|---|---|---|
| `PermissionHealthBottomSheet` | `ModalBottomSheet`, `#FFFFFF`, `28.dp` top radius, `#E2E8F0` drag handle | `img_piggy_hello` mascot + compact-adaptive `32–36.dp` Close circle -> Title -> `5` `PermissionToggleRow` switches (SMS*, Notifs*, Listener, Contacts, Mic) + `PinkPrimary` grant/continue button + skip `TextButton` | `[code] ui/PermissionHealthBottomSheet.kt:221-516` |
| `SignOutBottomSheet` | `ModalBottomSheet`, `#FFFFFF`, `28.dp` drag handle hidden when `Syncing` | `4`-state FSM (`Idle`, `Syncing`, `OfflineError`, `Error`): `56.dp` tinted icon badge (red `#FEE2E2` or amber `#FEF3C7`), annotated subtitle highlighting data loss in `#DC2626`, `#DC2626` primary pill + `Stay` outline | `[code] ui/SignOutBottomSheet.kt:73-388` |
| `NotificationAccessPromptBottomSheet` | `ModalBottomSheet`, `#FFFFFF`, `28.dp` top radius | `img_piggy_hello` mascot (`56–72.dp`) + `36.dp` Close circle -> `2`-step numbered `#F8FAFC` card -> `PinkPrimary` `"Open Settings"` button -> `"Already done"` `TextButton` | `[code] ui/SlideMessageChannel.kt:417-610` |
| `BirthdayWheelPickerSheet` | `ModalBottomSheet`, `#FFFFFF`, `28.dp` top radius | Header w/ `PinkPrimary` `YYYY-MM-DD` badge + `48.dp` Close -> `220.dp` 3-column `DateWheelColumn` (`Year | Month | Day`) w/ `44.dp` rose center pill -> Cancel / Save (`50.dp`) | `[code] ui/BirthdayWheelPickerSheet.kt:110-262` |
| `CardColorPickerBottomSheet` | `ModalBottomSheet`, `#FFFFFF`, `#CBD5E1` drag handle | Live `115.dp` `getAccountGradient()` mini card preview -> `13` circular presets (`46.dp`) + rainbow `+ More` wheel button -> expandable `140.dp` 2D SV canvas + rainbow `Hue` slider + `40`-swatch row -> `50.dp` `PinkPrimary` Apply | `[code] ui/CardColorPickerSheet.kt:146-619` |
| `ImageCropEditorDialog` | Full-screen `Dialog` (`decorFitsSystemWindows=false`), `#F1F5F9` studio bg | Top bar (`40.dp` Close, Undo/Redo `36.dp` w/ `25`-step stack, `40.dp` `PinkPrimary` Check) -> gesture image canvas (`0.8x..5x` pinch/pan, `0.55f` black scrim, rule-of-thirds / circle guide, `L`-brackets) -> Bottom `CROP` / `ROTATE` (`±90°`) / `ZOOM` panel | `[code] ui/ImageCropEditor.kt:127-955` |

*(Plus `SlideMessageChannel`, an inline step in `AddAccountScreen` choosing SMS `AccountTrackingChannel.SMS` vs App Push `NOTIFICATION` + linked package card `[code] ui/SlideMessageChannel.kt:49-390`.)*

## 3. Entry & Exit Routes
- **Lifecycle Auto-Triggers**: `PermissionHealthChecker` hosts at `PiggyLedgerApp:128` (`ON_RESUME` re-checks critical SMS & Notification permissions); `NotificationAccessPromptBottomSheet` auto-completes on `ON_RESUME` when `isListenerAccessGranted(context)` becomes true `[code] ui/PermissionHealthBottomSheet.kt:117-170`, `[code] ui/SlideMessageChannel.kt:403-415`.
- **SignOut Sync Guard**: `SignOutBottomSheet` blocks `onDismissRequest` and hides its drag handle while `logoutState is LogoutState.Syncing` `[code] ui/SignOutBottomSheet.kt:75,83`.
- **Crop Back**: `ImageCropEditorScreen` binds `BackHandler { onDismiss() }` `[code] ui/ImageCropEditor.kt:273-275`.

## 4. Interactive Actions & Controls

| Surface & Control | `testTag` | Response & State Effect | Source |
|---|---|---|---|
| Permission Sheet toggles & buttons | `permission_health_bottom_sheet`, `permission_sheet_close_button`, `permission_continue_button`, `permission_grant_missing_button`, `permission_sheet_maybe_later_button` | Launches Android permission contracts or opens Settings; `Continue`/`Maybe later` sets `isManuallyClosed` | `[code] ui/PermissionHealthBottomSheet.kt:234,287,436,476,503` |
| SignOut `"Yes, Sign Out"` / `"Delete Anyway"` / `"Retry"` | *None* | `Syncing` spinner -> `Success` callback or `OfflineError` (`unsyncedCount` warning) / `Error` retry | `[code] ui/SignOutBottomSheet.kt:149,255,328,348` |
| Birthday Wheel Columns & Buttons | `birthday_wheel_sheet`, `birthday_wheel_year`, `birthday_wheel_month`, `birthday_wheel_day`, `birthday_wheel_cancel_button`, `birthday_wheel_save_button` | `rememberSnapFlingBehavior` snaps row & clamps day to month max; Save returns `%04d-%02d-%02d` | `[code] ui/BirthdayWheelPickerSheet.kt:116,194,204,214,232,252,281` |
| Color Presets, 2D SV Canvas & Hue Slider | *None* | Live updates `getAccountGradient(selectedHex)` mini card + emits `ToastUtil` `"Card color updated"` on Apply | `[code] ui/CardColorPickerSheet.kt:222,342,459,522,589` |
| Crop Canvas, Brackets & Bottom Tabs | *None* | `detectTransformGestures` pans/zooms photo (`pushUndo`); corner `36.dp`-radius handles resize crop box; Check saves JPEG (`94%`, `1200px` max, circle `SRC_IN` mask) to `cacheDir` | `[code] ui/ImageCropEditor.kt:722,766,772,1167-1233` |

## 5. Data Binding & Formatting
- **Compact Viewport Scaling**: `PermissionHealthBottomSheet` (`L239-253`) and `NotificationAccessPromptBottomSheet` (`L430-436`) scale mascot size (`56..76.dp`), fonts, and button height (`44..50.dp`) using `BoxWithConstraints` (`<345.dp`, `<360.dp`, `<640.dp`).
- **Date Validation**: `parseBirthDate` defaults invalid input to `currentYear - 25`, `Jan 01`, within `1920..currentYear` `[code] ui/BirthdayWheelPickerSheet.kt:364-376`.
- **Color Gradient Math**: `getAccountGradient` derives `0.70x` darker and `1.30x` brighter HSV stops from any `#RGB` / `#RRGGBB` / `#AARRGGBB` hex `[code] ui/CardColorPickerSheet.kt:43-89`.

## 6. Screen States
- `SignOutBottomSheet` explicitly renders `Idle`, `Syncing`, `OfflineError`, and `Error` states `[code] ui/SignOutBottomSheet.kt:96-386`.
- `ImageCropEditorScreen` renders centered `PinkPrimary` loader while decoding EXIF-oriented bitmap on `Dispatchers.IO`, error fallback `"Failed to load image"`, and Check spinner during `cropAndSavePrecise` `[code] ui/ImageCropEditor.kt:260-271,392-397,697-700,947`.

## 7. Tokens & Signature Components
- `DateWheelColumn` (`BirthdayWheelPickerSheet:266`) is the reusable base shared with `AuthSignUpSteps` `[code] ui/BirthdayWheelPickerSheet.kt:266`, -> `components/wheel-and-orbital-pickers.md`.
- Danger `#DC2626`/`#FEE2E2` & warning `#D97706`/`#FEF3C7` roles in `SignOutBottomSheet` -> `tokens/colors.json`.

## 8. Conduct Links
- Non-destructive vs destructive sheet hierarchy -> `conduct/confirmation-and-destructive.md`, `conduct/surface-choice.md`
- Responsive compact-height modal adaptation -> `conduct/responsive.md`

## 9. Known Gaps & Deltas
- **Touch Targets < 48dp**: Close circles in `PermissionHealthBottomSheet` (`32–36.dp`, `L283`), `NotificationAccessPromptBottomSheet` (`36.dp`, `L461`), `CardColorPickerBottomSheet` (`32.dp`, `L195`), and `ImageCropEditorScreen` (`40.dp`/`36.dp`, `L296,314,344,389,574,611`) plus `BirthdayWheelPickerSheet` `44.dp` column rows (`L276`) sit below `48.dp`.
- **Hardcoded Hexes & Copy**: `#DC2626`, `#FEE2E2`, `#16A34A`, `#2563EB` and literal English strings in `CardColorPickerSheet` (`"Hue Spectrum"`, `"Presets"`, `L316,503`) and `ImageCropEditor` (`"Drag box to move..."`, `"Edited (N)"`, `L333,938`) bypass theme/string resources.
- **Orphaned Unused Code in `CardColorPickerSheet`**: `hexInputText` (`L129`) is updated without an input field, and `selectorX` (`L484`) is computed unused `[code] ui/CardColorPickerSheet.kt:129,484`.
