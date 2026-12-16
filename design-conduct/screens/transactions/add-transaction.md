# Screen: Add Transaction Wizard (`AddTransactionScreen`)

- **Route / Host**: Fullscreen modal `Dialog` launched from `MainContainer` FAB / Account detail (`showAddTransactionDialog` in `PiggyLedgerApp`) `[code] ui/PiggyLedgerApp.kt:942-957`, `[code] ui/AddTransactionScreen.kt:161-199`
- **Source File**: `ui/AddTransactionScreen.kt` (L1–1372)
- **Type**: Fullscreen 5-step horizontal `Dialog` wizard + Pro-gated 2-step `CreateCustomCategoryBottomSheet` + `StatefulPiggyPaywallSheet`
- **Owner Tier**: Standard manual transaction logging flow

## 1. Purpose & Mental Model
Guides users sequentially through recording a manual income or expense across five focused horizontal steps—Amount/Type (`0`), Category (`1`), Target Account (`2`), Description/Notes (`3`), and Date/Fee Review (`4`)—keeping entry fast with quick `+50/+100/+200/+500` chips and merchant suggestions `[code] ui/AddTransactionScreen.kt:173-376,541-561,911-966`.

## 2. Layout Hierarchy
1. **Fullscreen `Dialog` (`usePlatformDefaultWidth = false`, `#F8FAFC`)**:
   - **Top Header (`statusBarsPadding`)**: Dual-role left `IconButton` (`Close` on Step 0, `ArrowBack` on Steps 1–4), 5-dot step indicator (`10.dp` `PinkPrimary` active, `7.dp` 40% passed, `#CBD5E1` upcoming), and right dismiss `Close` icon (`#94A3B8`) `[code] ui/AddTransactionScreen.kt:211-260`.
   - **Horizontal Step Stage (`AnimatedContent`, `300ms` directional slide + fade)**:
     - **Step 0 (`Step0AmountScreen`)**: Expense (`PinkPrimary`) vs Income (`#10B981`) pill segmented switch, optional `"Transfer between accounts"` banner shortcut, centered currency + `44.sp` (`minSp = 28f`) readout card (`24.dp` radius), 4 quick-add `SuggestionChip`s (`+50/+100/+200/+500`), flexible-weight white 4x3 POS keypad (`18.dp` radius), and `56.dp` `"Next: Select Category"` button `[code] ui/AddTransactionScreen.kt:408-642`.
     - **Step 1 (`Step1CategoryArcWheelScreen`)**: Category list (`LazyColumn`, `16.dp`-radius white/active cards with `44.dp` icon box) for 22 built-in + custom categories plus a dashed/rose `"+ New Category"` row and `56.dp` Continue CTA `[code] ui/AddTransactionScreen.kt:186,647-784`.
     - **Step 2 (`Step2AccountSelectionScreen`)**: `LazyColumn` of `20.dp`-radius account radio cards (`BrandLogo` `44.dp`, symbol-prefixed balance, `RadioButton`) + `"Add new account"` `OutlinedButton` and `56.dp` Continue CTA `[code] ui/AddTransactionScreen.kt:788-899`.
     - **Step 3 (`Step3DescriptionHintScreen`)**: Merchant `OutlinedTextField`, top 3 emoji quick-suggestion chips (`Coffee ☕`/`Salary 💰`, etc.), optional memo `OutlinedTextField`, and `56.dp` Continue CTA `[code] ui/AddTransactionScreen.kt:903-1001`.
     - **Step 4 (`Step4ConfirmationScreen`)**: Date picker card launching native `android.app.DatePickerDialog`, conditional InstaPay fee checkbox card (visible when `isExpense && activeSourceAccount?.insta_pay_fee == true`, deducting `min(amt * 0.001, 20.0)`), `20.dp`-radius summary card, and `56.dp` Confirm button `[code] ui/AddTransactionScreen.kt:137-157,341-368,1006-1165`.

## 3. Entry & Exit Routes
- **Entry**: `MainContainer` center FAB or account detail `+` button opens overlay (`selectedAccountId` pre-selects Step 2) `[code] ui/AddTransactionScreen.kt:163,180`.
- **Exit**: Header `Close`, Step 0 left `Close`, tapping Step 0 `"Transfer between accounts"` pill (`onDismiss(); onNavigateToTransfer()`), or Confirm (`addAccountTransaction` + `ToastUtil` `"Transaction added"` + `onDismiss()`) `[code] ui/AddTransactionScreen.kt:218-259,288-293,341-369`.

## 4. Interactive Actions & Controls

| Control | Trigger | Effect | Source |
|---|---|---|---|
| Header Left Back / Right `Close` | Tap | Step `> 0` decrements `currentStep`; right `Close` always dismisses dialog. | `[code] ui/AddTransactionScreen.kt:218-259` |
| Step 0 Expense/Income & Transfer card | Tap | Flips `isExpense` (`PinkPrimary` vs `#10B981`) or dismisses wizard straight into `TransferMoneyScreen`. | `[code] ui/AddTransactionScreen.kt:432-490` |
| Step 0 `+50/+100/+200/+500` chips & keypad | Tap | Adds delta to amount or mutates `txAmountStr` (`0.`, single dot guard, `⌫` backspace). | `[code] ui/AddTransactionScreen.kt:541-619` |
| Step 1 Category row / `"+ New Category"` | Tap | Highlights category; `"+ New Category"` checks `viewModel.canUseCustomCategories()` -> opens `CreateCustomCategoryBottomSheet` or `StatefulPiggyPaywallSheet(CUSTOM_CATEGORIES)`. | `[code] ui/AddTransactionScreen.kt:301-307,694-765` |
| Step 2 Account card / `Add new account` | Tap | Sets `sourceAccountId` or invokes `onNavigateToAddAccount`. | `[code] ui/AddTransactionScreen.kt:820-879` |
| Step 3 Quick chips & TextFields | Tap / Input | Populates `txDescription` / `txHint` (both optional). | `[code] ui/AddTransactionScreen.kt:936-985` |
| Step 4 Date row / Fee checkbox / Confirm (`56.dp`) | Tap | Opens native Android `DatePickerDialog`, toggles InstaPay fee, writes `"$categoryKey|$combinedNote"` via `viewModel.addAccountTransaction`, shows toast, dismisses. | `[code] ui/AddTransactionScreen.kt:334-368,1044-1163` |

## 5. Data Binding & Formatting
- Filters out `transfer`/`cat_transfer` from `categoriesList` (transfers live on `TransferMoneyScreen`) `[code] ui/AddTransactionScreen.kt:186`.
- `resolveCategoryDisplayName` normalizes legacy `"cat_*"` and `"custom_*"` prefixes to localized names or Title Case `[code] ui/AddTransactionScreen.kt:92-135`.
- Created custom categories prepend to `allCategories` in local composable state only (`custom_<slug>`) `[code] ui/AddTransactionScreen.kt:382-385,1348-1355`.

## 6. Screen States & Child Modals
- **`CreateCustomCategoryBottomSheet`**: 2-step `AnimatedContent` white sheet (`Step 1: Name` `OutlinedTextField` -> `Step 2: 36-icon LazyVerticalGrid` of `44.dp` tiles in `52.dp` adaptive cells) `[code] ui/AddTransactionScreen.kt:1182-1371`.
- **`StatefulPiggyPaywallSheet`**: Triggered with `PaywallFeatureIds.CUSTOM_CATEGORIES`; on Pro unlock immediately flips `showCreateCategorySheet = true` `[code] ui/AddTransactionScreen.kt:390-403`.

## 7. Tokens & Signature Components
- Shared `BrandLogo`, `StatefulPiggyPaywallSheet` (`screens/paywall/paywall-sheet.md`), `responsiveTextSize`, and POS numeric keypad variant (`components/numeric-keypad.md`) `[code] ui/AddTransactionScreen.kt:529,566-621,837`.

## 8. Conduct Links
- Wizard motion & directional slides -> `conduct/motion.md`
- Pro category gating -> `conduct/confirmation-and-destructive.md`
- Keypad & form validation -> `conduct/inputs-and-forms.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- **String Bug on Step 4 InstaPay Checkbox**: Line `1099` renders `R.string.transfer_between_accounts` instead of an InstaPay fee label, misleading users checking the fee box `[code] ui/AddTransactionScreen.kt:1099`.
- **Hardware Back Skips Step-Back**: `Dialog` passes `onDismissRequest = onDismiss` with no internal `BackHandler(enabled = currentStep > 0)`, so Android Back on Steps 1–4 discards the entire wizard instead of returning one step `[code] ui/AddTransactionScreen.kt:193-199`.
- **Intentional Vertical List/Wheel (`OQ-01`)**: `Step1CategoryArcWheelScreen` (`L647`) deliberately renders a vertical `LazyColumn` for scan clarity on 22+ categories (`[owner]`), while PiggyUI preserves the Radial Category Arc Wheel concept inside framework docs (`OPEN_QUESTIONS.md#OQ-01`). Custom categories created via `CreateCustomCategoryBottomSheet` live in `remember { mutableStateListOf(...) }` (`L186`) `[code] ui/AddTransactionScreen.kt:186,383,647`.
- **Other Watchpoints**: Step 4 InstaPay row (`L1099`) displays `R.string.transfer_between_accounts`; `Dialog` passes `onDismissRequest = onDismiss` without internal step-back `BackHandler`; hardcoded English strings (`L669,920`) await localization pass (`OQ-10`) `[code] ui/AddTransactionScreen.kt:193-199,669,920,1099`.
