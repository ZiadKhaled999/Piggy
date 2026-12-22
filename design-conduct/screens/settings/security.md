# Screen: Security & Lock Sub-Flows (`SECURITY`, `BIOMETRIC_LOCK`, `SCREEN_PROTECTION`, `LOCK_TIMEOUT`, Lock Overlay)

- **Route / Host**: `SettingsMode.SECURITY` / `BIOMETRIC_LOCK` / `SCREEN_PROTECTION` / `LOCK_TIMEOUT` inside `SettingsScreen` (`Screen.Settings("SECURITY")`) + root overlay in `MainActivity` `[code] ui/SettingsScreen.kt:234-237,710-958`, `[code] MainActivity.kt:280-341,420-430`
- **Source Files**: `ui/SettingsScreen.kt` (L710–958), `ui/SecuritySubScreens.kt` (L1–1182), `MainActivity.kt` (L280–341, L420–430, L575–595)
- **Type**: Settings hub sub-menu -> full-bleed sub-pages (`usesShellPadding = false` for the 3 setup modes `[code] ui/SettingsScreen.kt:252-261`) + `TimeoutWheelPickerSheet` + root Biometric Lock Screen
- **Owner Tier**: Standard privacy/security suite styled with the pink stromal visual language

## 1. Purpose & Mental Model
Configures app lock protection across three dedicated setup screens—Biometric Lock, Lock Timeout (with 3D two-column custom duration wheel), and Screenshot/Recent-Apps Protection (`FLAG_SECURE`)—plus enforces the full-screen unlock gate in `MainActivity` whenever elapsed background time exceeds `lockTimeoutSeconds` `[code] ui/SettingsScreen.kt:710-958`, `[code] MainActivity.kt:280-341,580-594`.

## 2. Layout Hierarchy
1. **Security Hub (`SecuritySettingsView`)**:
   - Centered `110.dp` `R.drawable.img_settings_security` illustration + white `16.dp`-radius list card (`#F1F5F9` border) housing 3 `SecurityClickItem` rows (`Lock Timeout`, `Biometric Lock`, `Screen Protection`) showing live status/value pills (`#EEF2FF`/`#4F46E5`, `#ECFDF5`/`#10B981`, `#FEF2F2`/`#EF4444`) `[code] ui/SettingsScreen.kt:710-958`.
2. **Full-Bleed Setup Pages (`SecurityLightPageShell`)**:
   - `PinkLightStromalBackground` (`Color.White` base + double-phase pink radial auroras + 520 deterministic film-grain specks + bottom thermal wisp) & forced light status/navigation bars (`DisposableEffect`) `[code] ui/SecuritySubScreens.kt:608-635,786-939`.
   - `48.dp` `security_subpage_back_button` (white `0.78f` circle, `#FBCFE8` border) `[code] ui/SecuritySubScreens.kt:643-667`.
   - Custom geometric Canvas emblem (`68..86.dp`): `BiometricBracketGlyph` (4 corner brackets + glance face + pink nose), `ScreenProtectionGlyph` (shield + eye + pink iris/slash), `TimerBracketGlyph` (clock face + tick marks + pink minute hand) `[code] ui/SecuritySubScreens.kt:680-685,942-1175`.
   - `26/31/36.sp` `FontWeight.Black` headline + `#475569` subtitle + `middleContent` slot `[code] ui/SecuritySubScreens.kt:689-729`.
   - **Timeout Selection Card (`timeout_options_card`)**: White `#FAFBFC` `22.dp`-radius card (`#EAEFF5` border) with 5 preset radio rows (`0s` Instant, `60s`, `300s`, `900s`, `3600s` — `LockTimeoutRadioIndicator` `#E11D48`) + bottom `timeout_card_custom` row (`showWheelSheet = true`) `[code] ui/SecuritySubScreens.kt:235-241,295-427`.
   - **Single Primary Pill CTA**: `#141219` `54/58.dp` pill (`widthIn(max = 500.dp)`), explicitly omitting any `"Not now"` / `"Later"` secondary CTA per inline comment (`L733`) `[code] ui/SecuritySubScreens.kt:733-776`.
3. **Root App Lock Screen (`MainActivity`)**: `#F8FAFC` column with `96.dp` `R.drawable.img_piggy_hello`, bold lock headline/subtitle, and `52.dp` `PinkPrimary` `"Unlock with Biometrics"` button (`16.dp` radius) `[code] MainActivity.kt:280-341`.

## 3. Entry & Exit Routes
- **Entry**: `Settings` main menu -> Security (`SettingsMode.SECURITY`) -> item tap pushes `LOCK_TIMEOUT` / `BIOMETRIC_LOCK` / `SCREEN_PROTECTION` onto `SettingsScreen`'s `modeStack` `[code] ui/SettingsScreen.kt:211-237,378-386`.
- **Exit**: `security_subpage_back_button` or primary CTA in Biometric / Screen Protection / Lock Timeout calls `onBack()` (`viewModel.set*(...); onBack()`) `[code] ui/SecuritySubScreens.kt:103-106,168-171,258-261`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `SecurityClickItem` rows (`Lock Timeout`, `Biometric Lock`, `Screen Protection`) | Tap | Pushes respective `SettingsMode` on `SettingsScreen`. | `[code] ui/SettingsScreen.kt:736-788` |
| `security_subpage_back_button` (`48.dp`) | Tap | Pops sub-screen without applying unsaved Lock Timeout draft. | `[code] ui/SecuritySubScreens.kt:649-666` |
| `security_biometric_primary_button` / `security_screen_protection_primary_button` (`54/58.dp`) | Tap | Flips persisted DataStore boolean (`setBiometricLockEnabled` / `setScreenshotProtectionEnabled`) and exits immediately. | `[code] ui/SecuritySubScreens.kt:101-108,166-173` |
| `timeout_card_instant` / `timeout_option_{1m,5m,15m,1h}` | Tap | Updates draft `selectedSeconds`. | `[code] ui/SecuritySubScreens.kt:235-241,305-336` |
| `timeout_card_custom` | Tap | Opens `TimeoutWheelPickerSheet`. | `[code] ui/SecuritySubScreens.kt:347-386` |
| `wheel_picker_{cancel,save}_button` (`56x40.dp`) | Tap | Dismisses sheet or converts `(pickerValue, pickerUnit)` (`SECONDS`/`MINUTES`/`HOURS`) -> `selectedSeconds`. | `[code] ui/SecuritySubScreens.kt:490-536` |
| `security_timeout_save_button` (`54/58.dp`) | Tap | Persists `selectedSeconds` via `viewModel.setLockTimeout(...)` and pops back. | `[code] ui/SecuritySubScreens.kt:258-261,390-393` |
| `MainActivity` `"Unlock with Biometrics"` (`52.dp`) | Tap | Re-invokes system `BiometricPrompt` check. | `[code] MainActivity.kt:321-334` |

## 5. Data Binding & Formatting
- Observes `isBiometricLockEnabled`, `isScreenshotProtectionEnabled`, and `lockTimeoutSeconds` (`collectAsStateWithLifecycle`) `[code] ui/SecuritySubScreens.kt:99,164,254`; `[code] MainActivity.kt:420-430`.
- `FLAG_SECURE` window flag dynamically toggled whenever `isScreenshotProtectionEnabled` changes `[code] MainActivity.kt:421-429`. Note that `FLAG_SECURE` blocks OS screenshots/recents previews, whereas PostHog Session Replay masking is governed separately by `piggyReplayMask` / `piggyReplayUnmask` in `analytics/PiggyAnalytics.kt`.
- `onStop()` persists the exit timestamp only when `isAuthenticatedByBiometric && isBiometricCheckComplete`. `checkLockStatus()` delegates to `shouldLockApp(lastExit, currentTime, timeoutSeconds)` so missing exit timestamps (`0L`), clock rollback (`currentTime < lastExit`), and elapsed timeout all fail closed into the lock screen (`isAuthenticatedByBiometric = false`) `[code] MainActivity.kt`.
- `BiometricHelper.authenticateToUnhide` fails closed (`onError(...)` instead of `onSuccess()`). `shouldOfferDisableLockRecovery(statusCode)` restricts the **Disable App Lock** recovery button strictly to `BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED`, never transient/generic errors `[code] MainActivity.kt`, `[code] ui/BiometricHelper.kt`.

## 6. Screen States & Child Modals
- **`TimeoutWheelPickerSheet` (`timeout_wheel_bottom_sheet`)**: White `28.dp`-top `ModalBottomSheet`, `#DDE2E8` drag handle, Cancel / Title / Pink Done (`#E11D48`) header row, `#F3F4F6` center selection highlight band (`44.dp`), and dual `DateWheelColumn` wheels (numeric `1..59` or `1..24`, unit `Seconds`/`Minutes`/`Hours`) `[code] ui/SecuritySubScreens.kt:432-590`.
- **Biometric & Screen Protection Status Badges**: Circle pill badge (`#FFE4EE` + `#BE185D` when enabled, `#F8FAFC` + `#475569` when disabled) `[code] ui/SecuritySubScreens.kt:131-149,196-214`.

## 7. Tokens & Signature Components
- `PinkLightStromalBackground` (`components/loading-and-backgrounds.md`), `DateWheelColumn` (`components/wheel-and-orbital-pickers.md`) `[code] ui/SecuritySubScreens.kt:561-585,634,786`.
- Uses `#141219` dark pill button & `#F43F5E` / `#E11D48` / `#FBCFE8` accents matching `AppLogosScreen` `[code] ui/SecuritySubScreens.kt:323,755,1018`.

## 8. Conduct Links
- 3D wheel pickers & single-CTA posture -> `conduct/signature-components.md`, `conduct/surface-choice.md`
- System window flag & light bars override -> `conduct/navigation.md`
- Replay masking vs `FLAG_SECURE` -> `conduct/money-display.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- Inside `TimeoutWheelPickerSheet`, `wheel_picker_cancel_button` and `wheel_picker_save_button` have `minHeight = 40.dp` (`<48.dp`), and `LockTimeoutPresets` rows rely on vertical `10.dp` padding (visual height can dip below `48.dp` on single-line presets) `[code] ui/SecuritySubScreens.kt:308-311,492,515`.
- Custom geometric Canvas icons (`BiometricBracketGlyph`, `ScreenProtectionGlyph`, `TimerBracketGlyph`) and `PinkLightStromalBackground` are declared inside `SecuritySubScreens.kt` using hardcoded hexes (`#141219`, `#F43F5E`, `#FF5C97`) outside `Theme.kt` `[code] ui/SecuritySubScreens.kt:852,947,1018`.
- `MainActivity` lock screen lacks a PIN/passcode fallback UI outside the OS `BiometricPrompt` device-credential flow; recovery is intentionally restricted to `BIOMETRIC_ERROR_NONE_ENROLLED` `[code] MainActivity.kt`.
