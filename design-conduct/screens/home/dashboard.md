# Screen: Dashboard & Main Shell (`DashboardScreen`, `MainContainer`, `FloatingNavBar`)

- **Route / Host**: `Screen.Dashboard` inside `MainContainer` nested `bottomNavController` `[code] ui/PiggyLedgerApp.kt:519-829`
- **Source Files**: `ui/DashboardScreen.kt` (L63–1514), `ui/PiggyLedgerApp.kt` (L518–1424)
- **Type**: Top-level home tab + persistent shell (3D GPU drawer, floating nav capsule, AI FAB, deadline alert overlay, pending SMS auto-sheet)
- **Owner Tier**: Best-in-class reference screen `[owner]`

## 1. Purpose & Mental Model
Serves as Piggy Ledger's calm daily financial command center `[owner]`: users glance at their virtual account cards, jump into Subscriptions/Wealth via the Services Hub, compare high-level Spent vs. Payoffs, peek at top 2 Savings Goals, and resolve incoming SMS/notification alerts without leaving home `[code] ui/DashboardScreen.kt:193-472`.

## 2. Layout Hierarchy
1. **`MainContainer` Backdrop & 3D Shell (`ui/PiggyLedgerApp.kt:639-897`)**:
   - Backdrop gradient: vertical `NavyDark` (`#0F172A`) -> `#1E1B4B` (`DrawerSettingsContent` renders left-aligned) `[code] ui/PiggyLedgerApp.kt:642-649,852-873`.
   - Active viewport: `graphicsLayer` GPU 3D drawer transform (`scale = 1f - 0.16p`, `translationX = ±p*drawerWidthPx`, `rotationY = ∓8p`, `cameraDistance = 16f*density`, `RoundedCornerShape(24.dp)` clip when `p > 0.002f`), click-to-dismiss overlay when open `[code] ui/PiggyLedgerApp.kt:709-719,837-847`.
   - Top-center overlay: `AnimatedVisibility` `DeadlineInAppAlert` banner (`statusBarsPadding`, `16.dp` margin) `[code] ui/PiggyLedgerApp.kt:875-897,920-993`.
2. **`DashboardScreen` Vertical `LazyColumn` (`#F4F6F9` Soft Grey bg, `bottom = 100.dp` nav clearance) `[code] ui/DashboardScreen.kt:193-200`**:
   - **Header Row**: Custom staggered 3-line menu circle button (`44.dp`), right cluster with `StreakBadgePill` (`40.dp`), unread-badged notifications bell (`44.dp`), and `PremiumAvatar` (`44.dp` + `14.dp` crown margin) `[code] ui/DashboardScreen.kt:203-291`.
   - **Welcome Row**: `"Welcome back"` (`13.sp` Medium `TextLight`) + `userFullName` (`responsiveTextSize` `26->18.sp` ExtraBold `NavyDark`) `[code] ui/DashboardScreen.kt:294-319`.
   - **`VirtualCardsWidget` (`height = 240.dp`)**: Up to 4 blurred illusion background cards + `190.dp` gradient front card (`RoundedCornerShape(28.dp)`) with privacy, brush, swap, and masked card ID controls `[code] ui/DashboardScreen.kt:324-348,1015-1294`.
   - **`ServicesHubSection`**: Horizontal swipable feature cards (Subscriptions, Wealth, See all) `[code] ui/DashboardScreen.kt:352-358`.
   - **2-Column Metrics Row**: Equal-width `OutlinedCard`s (`140.dp` height, `24.dp` radius): *Spent* (`ic_nav_analytics`, `#EF4444`) and *Payoffs* (`ic_nav_loans`, `PinkPrimary`) `[code] ui/DashboardScreen.kt:362-436`.
   - **`GoalsHorizontalList`**: Header (`"Savings Goals"` + `"See all"`) + empty card or up to `goals.take(2)` progress cards (`120.dp` height) `[code] ui/DashboardScreen.kt:441-452,1297-1368`.
   - **`PendingTransactionDashboardCard` (Conditional)**: Shown at bottom when `pendingTransactions.isNotEmpty()`; auto-opens `ModalBottomSheet` for `pendingTransactions.first()` on first entry `[code] ui/DashboardScreen.kt:94-101,454-471,778-1012`.
3. **Floating Bottom Chrome**: Frosted `FloatingNavBar` (`20.dp` blur backdrop + `#1E1E2E` @ 85% capsule w/ 5 tabs) + circular `PinkPrimary` AI `FloatingActionButton` `[code] ui/PiggyLedgerApp.kt:996-1097`.

## 3. Entry & Exit Routes
- **Entry**: Post-auth `Screen.MainContainer` start destination, `FloatingNavBar` Home tab, or `"add_transaction"` launcher shortcut (pops to Home + opens `AddTransactionScreen` sheet) `[code] ui/PiggyLedgerApp.kt:547-557,725,1065-1071`.
- **Outgoing**:
  - Top bar: Menu -> 3D Drawer (11 settings/tools destinations + Share + Sign Out); Streak pill -> `Screen.StreakAchievements`; Bell -> `Screen.Notifications`; Avatar -> Membership `ModalBottomSheet` -> `PRO` / `openPaywall` `[code] ui/PiggyLedgerApp.kt:734-755,1244-1415`, `ui/DashboardScreen.kt:236-289,688-739`.
  - Cards & lists: Virtual Card -> `Screen.Accounts`; Services Hub -> `ServicesHub`/`Subscriptions`/`WealthCommodities`; Metrics -> `Screen.Analytics` / `Screen.Loans`; Goals -> `Screen.MyGoals`; AI FAB -> `Screen.AiChat` `[code] ui/PiggyLedgerApp.kt:735-755,832`.
- **System Back**: `BackHandler(enabled = isDrawerOpen)` closes drawer `[code] ui/PiggyLedgerApp.kt:611-613`; otherwise system exits or pops.

## 4. Interactive Actions & Controls

| Control / `testTag` | Gesture | Response & Effect | Hit Target & Notes |
|---|---|---|---|
| Staggered Menu Button | Tap | Opens 3D drawer (`isDrawerOpen = true`). | `44.dp` circle (`<48.dp`) `[code] ui/DashboardScreen.kt:211-230` |
| `MainContainer` background | Horizontal drag | Scrubs 3D drawer animatable live; snaps open if `>72px` or `>0.45f`. | `pointerInput` RTL-aware `[code] ui/PiggyLedgerApp.kt:655-708` |
| `StreakBadgePill` | Tap | Navigates to `Screen.StreakAchievements`. | `40.dp` height pill `[code] ui/DashboardScreen.kt:1467-1512` |
| `dashboard_notifications_button` | Tap | Navigates to `Screen.Notifications`. Badge shows `1..9+`. | `44.dp` circle (`<48.dp`) `[code] ui/DashboardScreen.kt:241-282` |
| `PremiumAvatar` | Tap | Opens `ModalBottomSheet` (Pro billing status or Free plan card). | `58.dp` outer box (`44+14.dp`) `[code] ui/DashboardScreen.kt:284-289,474-742` |
| Front Virtual Card | Tap | Navigates to `Screen.Accounts`. | Full `190.dp` card `[code] ui/DashboardScreen.kt:1102-1106` |
| Virtual Card Eye / Brush / Swap | Tap | Toggles `isPrivacyMode`, opens `CardColorPickerBottomSheet`, or cycles `currentIndex` with vertical `AnimatedContent`. | `32.dp` icon buttons (`<48.dp`) `[code] ui/DashboardScreen.kt:1158-1207` |
| Card ID eye toggle | Tap | Masks/reveals `card_numbers` or `bank_account_no` (`•••• last4`). | `24.dp` button (`<48.dp`) `[code] ui/DashboardScreen.kt:1255-1265` |
| `dashboard_pending_tx_card` / `pending_quick_assign_*` | Tap | Opens `ResolveTransactionBottomSheetContent` or one-tap assigns to suggested account. | Quick-assign chips `minHeight = 42.dp` `[code] ui/DashboardScreen.kt:812-1009` |
| `deadline_in_app_alert` / `dismiss_deadline_alert_button` | Tap | Card navigates to `Screen.Loans`; `X` dismisses alert. | `NavyDark` + `PinkPrimary` border `[code] ui/PiggyLedgerApp.kt:928-991` |

## 5. Data Binding & Formatting
- **Account Totals**: Converts each `!exclude_from_all` account balance via `CurrencyConverter.convert` into `appCurrency` `[code] ui/DashboardScreen.kt:179-183`; front card shows `activeAccount.current_balance` in `activeAccount.currency` (or aggregate `totalBalance` if `accounts.isEmpty()`) `[code] ui/DashboardScreen.kt:1125-1126`.
- **Spent & Payoffs**: `Spent` excludes `LOAN_SYNC` and `transfer` category keys; `Payoffs` sums `DeadlineAndReminderUtils.computeRemainingLoanAmount` across `!is_deleted && !isPaidOff` loans `[code] ui/DashboardScreen.kt:184-191,381-393`.
- **Notification Badge**: `produceState` on `Dispatchers.IO` resolves unread count per `isProUser` and region `[code] ui/DashboardScreen.kt:142-160`.
- **Privacy Masking**: Replaces balance, metric totals, and goal strings with `••••••` while keeping currency symbol prefix `[code] ui/DashboardScreen.kt:395,422,1217,1339`.

## 6. Screen States
- **Default / Empty Accounts**: Shows single gradient front card (`"PIGGY WALLET"` / `totalBalance`), `"No goals set"` empty card, and omits pending card `[code] ui/DashboardScreen.kt:454,1124-1277,1304-1314`.
- **Single vs Multi-Account**: Multi-account adds `Infinity Illusion` stacked blurred cards (`maxBackgroundCards <= 4`) + `SwapHoriz` button `[code] ui/DashboardScreen.kt:1053-1098,1188-1207`.
- **Pro vs Free**: Pro adds `2.5.dp` `#FBBF24` avatar ring + rotated Canvas crown (`±22°`) and coral-pink (`#FFF5F6`) subscription card in membership sheet `[code] ui/DashboardScreen.kt:530-612,1393-1462`.
- **Child Modals**: Membership `ModalBottomSheet` (L474–742), Pending Transaction resolve `ModalBottomSheet` (L744–773), `CardColorPickerBottomSheet` (L1284–1293), and Shortcut `AddTransactionScreen` (L899–916).

## 7. Tokens & Signature Components Used
- **Tokens**: `colors.json` (`NavyDark`, `PinkPrimary`, `TextLight`, `#F4F6F9`, `#FBBF24`, `#FFF7ED`, `#FF7A00`); `motion.json` (`spring(DampingRatioNoBouncy, stiffness = 950f)` drawer, vertical card `AnimatedContent`); `radii.json` (`28.dp` card, `24.dp` metric cards/drawer shape).
- **Components**: [`navigation-chrome.md`](../../components/navigation-chrome.md) (`FloatingNavBar`, `MainContainer` 3D drawer, `DrawerSettingsContent`, `PremiumAvatar`, `StreakBadgePill`), [`scaffolds-inputs-and-rows.md`](../../components/scaffolds-inputs-and-rows.md) (`VirtualCardsWidget`).

## 8. Conduct Links
- Drawer physics & 5-tab bar clearance -> `conduct/navigation.md`, `conduct/motion.md`
- Currency display & privacy masking -> `conduct/money-display.md`
- Notification & modal triggers -> `conduct/feedback.md`, `conduct/surface-choice.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- **Touch targets `<48.dp`**: Menu/bell buttons (`44.dp`), virtual card top icon buttons (`32.dp`), card ID eye button (`24.dp`), drawer menu rows, and `NavBarItem` (`46.dp`) lack `minimumInteractiveComponentSize()` or `48.dp` bounds `[code] ui/DashboardScreen.kt:214,246,1162,1257`, `ui/PiggyLedgerApp.kt:1111`.
- **Missing accessibility descriptions**: `NavBarItem` icons set `contentDescription = null` (TalkBack cannot distinguish the 5 nav tabs) `[code] ui/PiggyLedgerApp.kt:1129`; metric card icons also use `null`.
- **Color & Drawer omissions**: Commented-out `Currency` drawer item remains dead code in `menuItems` `[code] ui/PiggyLedgerApp.kt:1267-1273`; multiple screen-local hex literals (`#1E1B4B`, `#F4F6F9`, `#FBBF24`, `#FFF5F6`) sit outside `Color.kt`.
- **Virtual card mutation side-effect**: Changing card color when zero accounts exist creates a hardcoded `"Main Wallet"` `CASH`/`"EGP"` account directly `[code] ui/DashboardScreen.kt:337-346`.
