# Screen: Pending Transactions Review (`PendingTransactionsScreen`)

- **Route / Host**: `Screen.PendingTransactions` (`PiggyLedgerApp` graph) `[code] ui/Screens.kt:28`, `[code] ui/PiggyLedgerApp.kt:800-805`
- **Source File**: `ui/PendingTransactionsScreen.kt` (L1–611)
- **Type**: Pushed inbox screen (`Scaffold` + `TopAppBar`) + `ModalBottomSheet` resolution sheet
- **Owner Tier**: Standard auto-capture triage queue (SMS & notification parser intake)

## 1. Purpose & Mental Model
Queues automatically captured bank SMS and push-notification transactions that could not be matched cleanly to a single account (or look like cross-source duplicates), allowing the user to assign an account, resolve SMS-vs-notification collisions, or discard false positives `[code] ui/PendingTransactionsScreen.kt:52-64,154-287`.

## 2. Layout Hierarchy
1. **Top Bar (`TopAppBar`, `#F8FAFC`)**: Back `IconButton`, `"Pending Transactions"` title, and pink count capsule (`PinkPrimary.copy(alpha = 0.12f)`) hidden when zero `[code] ui/PendingTransactionsScreen.kt:70-111`.
2. **Main Content (`LazyColumn`, `16.dp` horizontal padding, `10.dp` item spacing)**:
   - **Singleton Items (`PendingTransactionItem`)**: White `16.dp`-radius card (`#E2E8F0` border), `42.dp` `PinkPrimary` 10%-tinted circular source badge (`NotificationsActive` vs `ReceiptLong`), sender/merchant, source pill (`Notification` vs `SMS`), formatted timestamp, and signed inferred-currency amount (`#10B981` income vs `PinkPrimary` expense) `[code] ui/PendingTransactionsScreen.kt:161-171,290-390`.
   - **Duplicate Collision Cards (`DuplicateGroupCard`)**: Groups rows sharing a `duplicateGroupId` (`needsReview == true`), listing all grouped entries and inline action buttons (`Keep SMS`, `Keep Notification`, `Keep Both`, `Discard Both`) `[code] ui/PendingTransactionsScreen.kt:59,172-181,242-287`.
3. **Empty State**: Centered `200.dp` `R.drawable.img_pending_empty` illustration (`24.dp` radius), bold headline, and muted explanation `[code] ui/PendingTransactionsScreen.kt:119-152`.

## 3. Entry & Exit Routes
- **Entry**: `DashboardScreen` pending-badge shortcut or `Settings` main menu (`Pending Transactions` row).
- **Exit**: Top-left `ArrowBack` invokes `onBack()` (`popBackStack()`) `[code] ui/PendingTransactionsScreen.kt:98-106`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| Top Bar Back `IconButton` | Tap | Invokes `onBack()`. | `[code] ui/PendingTransactionsScreen.kt:99-105` |
| `pending_item_<id>` | Tap | Sets `selectedTransaction` and opens resolution `ModalBottomSheet`. | `[code] ui/PendingTransactionsScreen.kt:162-169,307` |
| Duplicate `Keep SMS` / `Keep Notification` / `Keep Both` / `Discard Both` | Tap | Commits winning capture (`viewModel.keepSms`/`keepNotification`/`keepBoth`/`discardBoth`) and deletes rejected counterpart. | `[code] ui/PendingTransactionsScreen.kt:271-284` |
| Account row inside resolution sheet | Tap | Calls `viewModel.resolvePendingTransaction(tx.id, account.id)` and closes sheet. | `[code] ui/PendingTransactionsScreen.kt:200-204,528-575` |
| `Discard Transaction` (`OutlinedButton`) | Tap | Calls `viewModel.deletePendingTransaction(tx.id)` and closes sheet. | `[code] ui/PendingTransactionsScreen.kt:205-209,580-605` |
| Resolution sheet Close `IconButton` (`36.dp`) | Tap | Closes resolution sheet without modifying queue. | `[code] ui/PendingTransactionsScreen.kt:210-213,429-439` |

## 5. Data Binding & Formatting
- Observes `viewModel.allPendingTransactions`, `viewModel.allAccounts`, and `viewModel.appCurrency` `[code] ui/PendingTransactionsScreen.kt:56-58`.
- Infers currency code per item directly from `raw_sms_body` regex (`EGP`/`USD`/`EUR`/`GBP`/`SAR`/`AED`/`KWD`/`QAR`/`NGN`/`INR`/`TRY`/`CAD`/`AUD`) before falling back to `appCurrency` (`"EGP"`) via `inferCurrencyFromPendingBody` `[code] ui/PendingTransactionsScreen.kt:221-239`.
- Dates formatted with `"dd MMM yyyy, hh:mm a"` (`Locale.getDefault()`) `[code] ui/PendingTransactionsScreen.kt:65`.

## 6. Screen States & Child Modals
- **Resolve Transaction `ModalBottomSheet` (`ResolveTransactionBottomSheetContent`)**:
  - Soft drag handle + `16.dp`-radius rose summary box (`#FFF1F2`, quoted raw SMS body inside `85%` white inset) `[code] ui/PendingTransactionsScreen.kt:186-215,444-496`.
  - Vertically scrollable account list (`BrandLogo` `36.dp`, type + balance subtitle) or empty-account fallback box (`"No accounts available..."`) `[code] ui/PendingTransactionsScreen.kt:511-577`.
  - Red `#EF4444` outlined discard button at sheet footer `[code] ui/PendingTransactionsScreen.kt:580-605`.

## 7. Tokens & Signature Components
- Shared `BrandLogo` (`components/scaffolds-inputs-and-rows.md`), `responsiveTextSize`, and `NavyDark` / `PinkPrimary` / `TextLight` (`tokens/colors.json`) `[code] ui/PendingTransactionsScreen.kt:42-44,422,542`.

## 8. Conduct Links
- Intake confirmation vs discard actions -> `conduct/confirmation-and-destructive.md`
- Auto-detected empty state -> `conduct/empty-loading-error.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- Unused `dao` and `scope` (`remember { PiggyLedgerDatabase... }` / `rememberCoroutineScope()`) are instantiated at L67–68 `[code] ui/PendingTransactionsScreen.kt:67-68`.
- Sheet close button (`L431`) is `36.dp` (`<48.dp` minimum target), and empty-accounts message at `L519` is a hardcoded English string (`"No accounts available. Please create an account first."`) bypassing `strings.xml` `[code] ui/PendingTransactionsScreen.kt:431,519`.
- Privacy masking (`isPrivacyMode`) is NOT applied to account balances in `ResolveTransactionBottomSheetContent` (`L559`) or pending amounts (`L374, L464`) `[code] ui/PendingTransactionsScreen.kt:374,464,559`.
- Duplicate group action row uses `Row` of `TextButton`s without wrapping/horizontal scroll, risking clipping on compact screens or long Arabic labels (`L271-284`) `[code] ui/PendingTransactionsScreen.kt:271-284`.
