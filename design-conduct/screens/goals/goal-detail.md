# Screen: Goal Detail & Deposit (`GoalDetailScreen` + `DepositBottomSheet`)

- **Route / Host**: `Screen.GoalDetail(goalId: String)` `[code] ui/PiggyLedgerApp.kt:253-263`
- **Source Files**: `ui/GoalDetailScreen.kt` (L1–1234), `ui/DepositBottomSheet.kt` (L1–691)
- **Type**: Pushed detail screen + transactional bottom sheet + typed-name delete sheet
- **Owner Tier**: Best-in-class reference flow (`[owner]`; signature `SwipeRightToConfirmBar` + `CustomNumericKeypad` host)

## 1. Purpose & Mental Model
Displays savings progress via a chunky 270° horseshoe arc (`CircularGoalProgress`) and two sticky-header tabs (`Overview` / `History`). Deposits happen inside a high-dopamine `ModalBottomSheet` (`DepositBottomSheet`) pairing `CustomNumericKeypad`, a `SwipeRightToConfirmBar`, and a vivid green full-sheet confirmation state `[code] ui/GoalDetailScreen.kt:420-431`; `[code] ui/DepositBottomSheet.kt:120-207`.

## 2. Layout Hierarchy
1. **Top App Bar (`Surface`)**: Sticky top bar gaining `3.dp` elevation once `firstVisibleItemIndex > 0`, morphing title from muted uppercase `"BUDGETING"` (`13.sp`) to `goal.name` (`16.sp` Bold) + `saved / target` Pink subtitle `[code] ui/GoalDetailScreen.kt:169-245`. Actions: Back (`IconButton`), Privacy eye (`48.dp`), Red trash (`48.dp`).
2. **Hero Section**: `"TOTAL BALANCE"` + optional Pink `"extra"` surplus label above `CircularGoalProgress` (`260.dp` box, `36.dp` stroke horseshoe arc from `135°` sweeping `270°`, 5-stop rose-crimson sweep gradient, floating white shadow knob, 9 remaining dots, center `36.sp->14.sp` tabular amount + `"Available now"`, start/end date terminals) `[code] ui/GoalDetailScreen.kt:252-295,1054-1232`.
3. **Top-Rounded Sheet Body (`RoundedCornerShape(topStart=32.dp, topEnd=32.dp)`)**: `"Your Budget"` title + status pill (`#DCFCE7`/`#15803D` completed vs `#E0E7FF`/`#4338CA` in-progress), bordered card holding full-width `PinkPrimary` `"Add deposit"` CTA (`48.dp`, `12.dp` radius) or completion banner (`PinkAccent` 20% tint) `[code] ui/GoalDetailScreen.kt:298-375`.
4. **Sticky Segmented Tabs (`stickyHeader`)**: `48.dp` pill switcher (`Overview` / `History`) `[code] ui/GoalDetailScreen.kt:377-397,1025-1051`.
   - *Overview tab*: `RoundedCornerShape(20.dp)` `#F7F9FC` info card with 4 divided rows (Established date, Days running, Avg daily saving, Est. completion date) `[code] ui/GoalDetailScreen.kt:564-669`.
   - *History tab*: `LazyColumn` items (`12.dp` radius cards, `40.dp` pink-tinted `CallMade` square, note title, `MMM dd, HH:mm | +amount`) or `EmptyState` card `[code] ui/GoalDetailScreen.kt:926-1023`. *(Note: `ProgressContent` Vico column + `PolarAreaChart` exist at L672–924 but are currently not wired into tabs `[code] ui/GoalDetailScreen.kt:399-412`.)*

## 3. Entry & Exit Routes
- **Entry**: Long-press completion on a hex cell in `MyGoalsScreen` -> `navController.navigate(Screen.GoalDetail(goalId))`.
- **Exit**: Top-left Back `IconButton`, system back, or automatic `onBack()` after confirmed goal deletion `[code] ui/GoalDetailScreen.kt:181,539`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| Back `IconButton` | Tap | `onBack()` pops back stack. | `[code] ui/GoalDetailScreen.kt:181-187` |
| `goal_detail_privacy_toggle` (`48.dp`) | Tap | Toggles global `isPrivacyMode` masking hero & history amounts. | `[code] ui/GoalDetailScreen.kt:214-226` |
| `delete_goal_button` (`48.dp`) | Tap | Clears input & opens typed-name delete `ModalBottomSheet`. | `[code] ui/GoalDetailScreen.kt:228-243` |
| `"Add deposit"` `Button` (`48.dp`) | Tap | Opens `DepositBottomSheet`. Hidden when `savedAmount >= targetAmount` (`target > 0`). | `[code] ui/GoalDetailScreen.kt:339-352` |
| `TabButton` (`Overview` / `History`) | Tap | Switches `selectedTab` (`0` / `1`) in place. | `[code] ui/GoalDetailScreen.kt:393-395` |
| Copy goal name `IconButton` (`36.dp`) | Tap | Copies `goal.name` inside delete sheet + Toast `"Copied"`. | `[code] ui/GoalDetailScreen.kt:477-490` |
| `confirm_delete_goal_button` (`54.dp`) | Tap (when input == `goal.name.trim()`) | Calls `viewModel.deleteGoal(goal.id)`, Toast, closes sheet, calls `onBack()`. | `[code] ui/GoalDetailScreen.kt:531-558` |

## 5. Child Modals & Flow Details

### A. `DepositBottomSheet` (`ui/DepositBottomSheet.kt`)
- **Shape & Chrome**: `ModalBottomSheet` (`topStart/topEnd = 32.dp`, custom `36x4.dp` `#CBD5E1` drag pill, `imePadding` + `verticalScroll`) `[code] ui/DepositBottomSheet.kt:101-112,210-228`.
- **Structure (Entry Mode)**:
  1. Subheader: `"${goal.name} • $symbol{currentSaved}"` (`14.sp` `#64748B`).
  2. Hero amount display (`44f->28f` responsive sp; turns `#15803D` green when `> 0`, else `NavyDark`).
  3. Compact note pill (`min 210.dp, max 310.dp`, `22.dp` radius, `#F1F3F6` -> `#F9FBFC` + `1.5.dp` `#10B981` border on focus, 36-char max, inline clear icon).
  4. `SwipeRightToConfirmBar` (`56.dp` track, `48.dp` white->`#10B981` thumb, commits at `>= 65%` drag, morphs icon to `Check` at `> 80%`). Triggers `LongPress` haptic on commit or Toast `"Enter an amount first"` if dragged with `0`.
  5. `CustomNumericKeypad` (`58.dp` squircle-pill keys `1–9, ., 0, ⌫`, spring press scale `0.93f`, `TextHandleMove` haptic per key, 9-char cap, 2-decimal cap) `[code] ui/DepositBottomSheet.kt:231-395,404-690`.
- **Success Mode**: `AnimatedContent` (`300ms fadeIn / 200ms fadeOut`) flips container to `#10B981`, shows `88.dp` 20%-white circle + `54.dp` check, stamped formatted amount, `goal.name`, quoted note, `"Tap anywhere to close"`, and auto-commits + dismisses after `1700ms` (or sooner on tap/dismiss) `[code] ui/DepositBottomSheet.kt:93-107,113-207`.

### B. Delete Goal Confirmation Sheet (`ui/GoalDetailScreen.kt:433-561`)
- Requires exact trimmed string match (`confirmDeleteNameInput.trim() == goal.name.trim()`) to enable `#FF4D4D` `"Delete"` button (30% alpha when disabled); includes clipboard copy helper on `goal.name`.

## 6. Tokens & Signature Components
- **Signature Components**: [`CircularGoalProgress`](../../components/canvases-and-charts.md), [`SwipeRightToConfirmBar`](../../components/swipe-confirm-bars.md), [`CustomNumericKeypad`](../../components/numeric-keypad.md).
- **Colors**: `PinkPrimary`, `PinkAccent`, `NavyDark`, `TextLight`, emerald `#10B981`/`#15803D`, destructive `#FF4D4D`/`#EF4444`, surface `#F7F9FC`.

## 7. Conduct Links
- Confirmation swipe & green celebratory commit -> `conduct/confirmation-and-destructive.md`, `conduct/feedback.md`
- Typed-name destructive safeguard vs Loans inline confirmation -> `conduct/confirmation-and-destructive.md`
- Responsive amount scaling (`responsiveTextSize`) -> `conduct/money-display.md`, `conduct/responsive.md`

## 8. Known Gaps & Deltas
- `SwipeRightToConfirmBar` still permits full horizontal drag when `isEnabled == false` (`pointerInput` ignores `isEnabled` until `onConfirmed` shows a Toast) `[code] ui/DepositBottomSheet.kt:466-496`.
- Copy `goal.name` `IconButton` in delete sheet is `36.dp` (`< 48.dp` min touch target) `[code] ui/GoalDetailScreen.kt:482`.
- Delete Goal uses typed-name text confirmation (`#FF4D4D` button) whereas sibling screens use swipe or inline Yes/No panels `[code] ui/GoalDetailScreen.kt:531-557`.
- `ProgressContent` (`Vico` bar chart + `PolarAreaChart`) in the same file is currently unreferenced by the UI tabs `[code] ui/GoalDetailScreen.kt:399-412,672-924`.
- Early return if `goal == null` renders blank screen instead of an explicit fallback/back pop `[code] ui/GoalDetailScreen.kt:123`.
