# Screens: Add & Edit Account (`AddAccountScreen`, `EditAccountScreen`)

- **Route / Host**: `Screen.AddAccount` and `Screen.EditAccount(accountId)` on `appNavController` `[code] ui/PiggyLedgerApp.kt:335-343`
- **Source Files**: `ui/AddAccountScreen.kt` (L56–1994), `ui/EditAccountScreen.kt` (L50–1113)
- **Type**: Pushed full-screen setup wizard (`AddAccountScreen`) & structured form (`EditAccountScreen`)
- **Owner Tier**: Standard secondary creation/maintenance flows `[inferred]`

## 1. Purpose & Mental Model
- **`AddAccountScreen`**: Guides users through a progressive 6-step (or 4-step for Physical Cash) wizard that auto-matches banking providers, online/local brand logos, default card colors, alert channels (SMS vs Push Notification apps), and starting balances/credit limits `[code] ui/AddAccountScreen.kt:71-525`.
- **`EditAccountScreen`**: Consolidates all account fields into stacked `SectionCard` white blocks with a sticky top Save action and a typed-name confirmation bottom sheet for deletion `[code] ui/EditAccountScreen.kt:294-936`.

## 2. Layout Hierarchy
### A. `AddAccountScreen` (`Scaffold` `#F8FAFC`, TopAppBar + `4.dp` LinearProgressIndicator)
1. **Top Bar & Progress**: Back icon, `"New Account"`, `PinkPrimary` step subtitle (`"Step X of 6"` or cash step label), `4.dp` progress bar (`(step+1)/6f` or `0.25/0.50/0.75/1.0` for Cash) `[code] ui/AddAccountScreen.kt:160-232`.
2. **Directional `AnimatedContent` Slides**:
   - **Step 0 (`Slide0AccountType`)**: 4 selectable bordered cards (`BANK`, `CARD`, `WALLET`, `CASH`) w/ radio button + `56.dp` Next CTA `[code] ui/AddAccountScreen.kt:531-652`.
   - **Step 1 (`Slide1ProviderSelection`)**: Top search field (`provider_search_input`), single-row region & category `FilterChip` strip, `LazyColumn` of regional/global banks & wallets with `BrandLogo`, custom-provider inline card, and `"Skip & enter custom details"` `OutlinedButton` `[code] ui/AddAccountScreen.kt:658-956`.
   - **Step 2 (`SlideMessageChannel`)**: Chooses SMS vs Push Notification listener (`AccountTrackingChannel`) for alerts (triggers runtime SMS permission or `NotificationAccessPromptBottomSheet` + `AppPickerBottomSheet`) `[code] ui/AddAccountScreen.kt:322-360` *(defined in sibling helper/bottom range — verified by L322–360 callsite)*.
   - **Step 3 (`Slide2NameAndCustomization`)**: Interactive live gradient card preview (tap to open `CardColorPickerBottomSheet`), Account Name & Label fields, quick 7-swatch row + rainbow `"Custom"` chip, Next button (`details_next_button`) `[code] ui/AddAccountScreen.kt:962-1293`.
   - **Step 4 (`Slide3CurrencyAndBalance`)**: Searchable Currency row -> `ModalBottomSheet`, followed by either `startingBalance` (non-card) or `creditLimit` / `availableCredit` / `paymentDueDay` (card), Next button `[code] ui/AddAccountScreen.kt:1300-1625`.
   - **Step 5 (`Slide4AutomationAndReview`)**: Full credit-card preview (solid parsed color, badge, formatted balance, masked `•••• last4`), Automation card (Card Digits / Bank Account No + SMS keywords or linked app row + InstaPay Fee switch + Exclude from Total switch), and `"Create Account"` CTA (`create_account_button`) `[code] ui/AddAccountScreen.kt:1631-1993`.

### B. `EditAccountScreen` (`Scaffold` `#F8FAFC`, `CenterAlignedTopAppBar` w/ `"Save"` pill CTA)
Vertically scrolling `Column` (`16.dp` padding, `24.dp` spacing) of `SectionCard` containers (`16.dp` radius, `1.dp` `#E2E8F0` border) `[code] ui/EditAccountScreen.kt:61-83,294-807`:
1. **General Info**: Name, Label, 4-chip horizontal `AccountType` row (`BANK`/`CARD`/`CASH`/`WALLET`), conditional Bank or Wallet selector row -> `ModalBottomSheet`, Current Balance (non-Card), Currency selector row -> `ModalBottomSheet` `[code] ui/EditAccountScreen.kt:383-614`.
2. **Card / Bank Details (Conditional)**: Card limit, available credit, due day, card digits; OR Bank account number `[code] ui/EditAccountScreen.kt:617-703`.
3. **Transaction Alerts (`type != CASH`)**: `NotificationAutomationSection` (keywords) + InstaPay fee switch `[code] ui/EditAccountScreen.kt:706-744`.
4. **Visual Style**: Adaptive `LazyVerticalGrid(48.dp)` (`height = 110.dp`) of 12 `44.dp` preset color circles `[code] ui/EditAccountScreen.kt:747-783`.
5. **Danger Zone Card**: Soft-red (`#FEF2F2` / `#FEE2E2` border) full-width `"Delete Account"` card (`#EF4444`) `[code] ui/EditAccountScreen.kt:786-803`.

## 3. Entry & Exit Routes
- **Entry**: `AccountsScreen` empty CTA / Switcher `"Add New Account"` / Switcher gear icon, `AddTransactionScreen` empty state, `MainContainer` shortcut flow `[code] ui/PiggyLedgerApp.kt:335-343,787-788`.
- **Outgoing / Back**: `BackHandler` in `AddAccountScreen` steps backward (skipping steps `1..2` back to `0` if `CASH`) before `onBack()` `[code] ui/AddAccountScreen.kt:146-157`. Paywall triggers `PaywallFeatureIds.UNLIMITED_ACCOUNTS` (`LIMIT_REACHED`) on final Create tap if `!viewModel.canAddAccount(accounts.size)` `[code] ui/AddAccountScreen.kt:487-493`.

## 4. Interactive Actions & Controls

| Control / `testTag` | Screen | Gesture | Response & Effect |
|---|---|---|---|
| `provider_search_input`, `provider_item_*` | Add | Type / Tap | Filters catalog by region, category & query; auto-sets color, logo & name, advances to Step 2 `[code] ui/AddAccountScreen.kt:301-310,746-885`. |
| `details_live_preview_card` / `custom_color_picker_chip` | Add | Tap | Opens shared `CardColorPickerBottomSheet` `[code] ui/AddAccountScreen.kt:1020,1222,1283`. |
| `create_account_button` (`56.dp`) | Add | Tap | Checks `canAddAccount` -> creates `Account` + linked package/keywords + Toast + `onBack()`, or opens Paywall `[code] ui/AddAccountScreen.kt:438-493,1978`. |
| `save_account_button` | Edit | Tap | Saves updated `Account`, notification package, keywords, shows Toast, pops `[code] ui/EditAccountScreen.kt:304-365`. |
| Delete Account Card + typed-name sheet | Edit | Tap -> Copy/Type name -> Tap Delete | Requires exact `confirmNameInput.trim() == account.name.trim()` before enabling `#FF4D4D` Delete button `[code] ui/EditAccountScreen.kt:810-936`. |

## 5. Data Binding & Formatting
- **Installed App Matching**: Runs `loadInstalledApps(context, provider)` on `Dispatchers.IO`; auto-suggests `matchScore >= 75` unless user manually picked/cleared `[code] ui/AddAccountScreen.kt:122-142`.
- **Card Balance Derivation**: For `AccountType.CARD`, saved starting/current balance computes `available - limit` (negative balance represents amount owed) `[code] ui/AddAccountScreen.kt:439-443,1727-1731`, `ui/EditAccountScreen.kt:314-316`.
- **Analytics**: Captures PostHog `"button_clicked"` (`"Create Account Slide"`) on creation `[code] ui/AddAccountScreen.kt:428-436`.

## 6. Screen States
- **Cash Fast-Path (`AccountType.CASH`)**: Skips provider & tracking channel slides (`0 -> 3 -> 4 -> 5`) and hides alert/InstaPay inputs `[code] ui/AddAccountScreen.kt:213-220,290-294,1830`.
- **Child Modals**: `NotificationAccessPromptBottomSheet`, `AppPickerBottomSheet`, `CardColorPickerBottomSheet`, Currency Picker sheet, Bank/Wallet Provider sheets (`EditAccountScreen`), Delete Confirmation typed-name `ModalBottomSheet` `[code] ui/AddAccountScreen.kt:501-524,1282,1518`, `ui/EditAccountScreen.kt:810-1111`.

## 7. Tokens & Signature Components Used
- **Tokens**: `colors.json` (`PinkPrimary`, `NavyDark`, `TextLight`, `#F8FAFC`, `#E2E8F0`, `#FEF2F2`, `#FF4D4D`, `#EF4444`); `radii.json` (`20.dp`/`24.dp` preview cards, `14.dp`/`16.dp` inputs, `12.dp` edit fields).
- **Components**: [`scaffolds-inputs-and-rows.md`](../../components/scaffolds-inputs-and-rows.md) (`BrandLogo`, `SectionCard`), [`motion.json`](../../tokens/motion.json) (`AnimatedContent` horizontal slide).

## 8. Conduct Links
- Multi-step flow pacing & validation -> `conduct/inputs-and-forms.md`, `conduct/navigation.md`
- Destructive typed-name guard -> `conduct/confirmation-and-destructive.md`
- Hardware/listener permissions -> `conduct/feedback.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- **Paywall Timing**: `canAddAccount` check runs only on Step 5 final `"Create Account"` click rather than before entering the 6-step wizard — free users can complete all steps before hitting the limit `[code] ui/AddAccountScreen.kt:438,487-493`.
- **Edit Screen Missing Custom Color Sheet**: `AddAccountScreen` opens `CardColorPickerBottomSheet` with full custom spectrum, whereas `EditAccountScreen` only exposes 12 static circles (`BottomSheetType.COLOR_SELECT -> {}` is an empty no-op branch!) `[code] ui/EditAccountScreen.kt:212-225,758-780,1095`.
- **Edit vs Add Card Styling Mismatch**: `AddAccountScreen` uses `getAccountGradient` on Slide 3 but solid `parseColor` on Slide 5 preview `[code] ui/AddAccountScreen.kt:1028,1689`; `EditAccountScreen` copy icon in delete sheet is `32.dp` (`<48.dp`) `[code] ui/EditAccountScreen.kt:861`.
