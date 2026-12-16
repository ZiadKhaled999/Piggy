# Screen: Transfer Money (`TransferMoneyScreen`)

- **Route / Host**: `Screen.TransferMoney` (`PiggyLedgerApp` graph) `[code] ui/Screens.kt:38`, `[code] ui/PiggyLedgerApp.kt:895-899`
- **Source Files**: `ui/TransferMoneyScreen.kt` (L1–619), `ui/transfer/TransferViewModel.kt`
- **Type**: Pushed dedicated transfer screen (`Scaffold` + bottom `AccountPickerBottomSheet`s)
- **Owner Tier**: Standard dual-account move flow with custom keypad

## 1. Purpose & Mental Model
Lets users move funds between two distinct local accounts on one thumb-centric viewport: Source ("FROM", rose accent) sits above a rotatable 180° Swap icon and Destination ("TO", teal accent), paired with live overdraft checking and an embedded compact white keypad `[code] ui/TransferMoneyScreen.kt:68-76,125-353`.

## 2. Layout Hierarchy
1. **`Scaffold` (`#F8FAFC` container, white `TopAppBar`)**: `transfer_back_button` + bold `"Transfer"` title (`18.sp`) `[code] ui/TransferMoneyScreen.kt:96-123`.
2. **Upper Flexible Area (`weight(1f)`, `Arrangement.SpaceEvenly`)**:
   - **Source Slot (`transfer_source_card`)**: White `16.dp`-radius card (`#E2E8F0` border), `"FROM"` pill (`PinkPrimary` 10%), `BrandLogo` (`34.dp`), account name & balance `[code] ui/TransferMoneyScreen.kt:146-153,395-499`.
   - **Floating Swap Disc (`transfer_swap_button`)**: Centered `32.dp` circle (`#EEF2FF` / `#4F46E5`) between slots that animates `+180°` over `300ms` on tap `[code] ui/TransferMoneyScreen.kt:65-66,156-187`.
   - **Destination Slot (`transfer_destination_card`)**: Mirror `TransferAccountSlotCard` with `"TO"` badge (`#0F766E`) `[code] ui/TransferMoneyScreen.kt:190-201`.
   - **Amount Readout Card (`RoundedCornerShape(18.dp)`)**: Border flips from `#E2E8F0` to `#EF4444` when overdraft is detected; displays `"0.00"` fallback or entered digits at `28.sp` (`minSp = 20f`) plus inline overdraft or `<2 accounts` warning `[code] ui/TransferMoneyScreen.kt:205-249`.
3. **Bottom White Keypad & Confirm Sheet (`RoundedCornerShape(20.dp)`, `shadowElevation = 4.dp`)**:
   - 4x3 grid (`1..9`, `.`, `0`, `DEL` backspace icon) of `42.dp`-tall `#F1F5F9` rounded buttons (`10.dp` radius) `[code] ui/TransferMoneyScreen.kt:253-320`.
   - Full-width `48.dp` `PinkPrimary` `"Confirm"` button (`transfer_confirm_button`, `14.dp` radius) `[code] ui/TransferMoneyScreen.kt:324-350`.

## 3. Entry & Exit Routes
- **Entry**: `DashboardScreen` quick action or `AccountsScreen` action button -> `Screen.TransferMoney`.
- **Exit**: `BackHandler` and `transfer_back_button` call `onBack()`, or successful `viewModel.executeTransfer` updates home widgets (`HeatmapWidgetProvider`, `FinancialRingsWidgetProvider`) and auto-invokes `onBack()` `[code] ui/TransferMoneyScreen.kt:48,87-94,324-329`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `transfer_back_button` | Tap | Exits back to previous route. | `[code] ui/TransferMoneyScreen.kt:110-118` |
| `transfer_source_card` / `transfer_destination_card` | Tap | Opens `AccountPickerBottomSheet` for respective slot. | `[code] ui/TransferMoneyScreen.kt:151-152,199-200` |
| `transfer_swap_button` (`32.dp`) | Tap (when `accounts.size >= 2`) | Adds `+180°` to `rotatedAngle` and calls `viewModel.swapAccounts()`. | `[code] ui/TransferMoneyScreen.kt:162-186` |
| Keypad digits / `.` / `DEL` (`42.dp` height) | Tap | Mutates `uiState.amountText` directly without system IME. | `[code] ui/TransferMoneyScreen.kt:278-316` |
| `transfer_confirm_button` (`48.dp`) | Tap (enabled when valid & `!isOverdraft`) | Executes transfer, shows inline spinner, triggers widget refresh, and exits. | `[code] ui/TransferMoneyScreen.kt:324-350` |

## 5. Data Binding & Formatting
- Reads `TransferViewModel.uiState` (`accounts`, `fromAccountId`, `toAccountId`, `amountText`, `isSubmitting`, `errorMessage`, `successMessage`) `[code] ui/TransferMoneyScreen.kt:61-69,80-94`.
- Overdraft check exempts `AccountType.CARD` and `AccountType.LIABILITY` from balance ceiling `[code] ui/TransferMoneyScreen.kt:72-75`.

## 6. Screen States & Child Modals
- **Error / Overdraft / <2 Accounts**: Inline red/amber caption below amount readout; errors & confirmations surface via `SnackbarHost` `[code] ui/TransferMoneyScreen.kt:78-94,233-247`.
- **`AccountPickerBottomSheet`**: White `ModalBottomSheet` (`heightIn(max = 380.dp)`) listing accounts with `BrandLogo` (`36.dp`), active pink border + `CheckCircle`, and a gray pill tag (`otherSlotTag`, e.g., current source/dest) identifying the counterpart slot `[code] ui/TransferMoneyScreen.kt:504-618`.

## 7. Tokens & Signature Components
- Uses custom compact light numeric keypad rather than shared dark numeric keypad (`components/numeric-keypad.md`), plus `BrandLogo` (`components/scaffolds-inputs-and-rows.md`) and `responsiveTextSize` `[code] ui/TransferMoneyScreen.kt:227,253-319,452`.

## 8. Conduct Links
- Custom keypad conventions -> `conduct/signature-components.md`, `conduct/inputs-and-forms.md`
- Balance validation & snackbars -> `conduct/feedback.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- Touch targets below `48.dp`: `transfer_swap_button` is `32.dp` (`L171`), and all keypad buttons are `42.dp` tall (`L303`) `[code] ui/TransferMoneyScreen.kt:171,303`.
- Privacy mode (`isPrivacyMode`) is NOT honored on source/destination card balances or inside `AccountPickerBottomSheet` (`L487, L584`) `[code] ui/TransferMoneyScreen.kt:487,584`.
- `AccountPickerBottomSheet` still allows tapping the `otherSlotAccountId` row (relying on ViewModel logic rather than disabling or warning inline), and its `Empty` box omits `RoundedCornerShape` border styling when used in `isSubmitting` edge states `[code] ui/TransferMoneyScreen.kt:551-561`.
