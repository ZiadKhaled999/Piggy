# Screen: Create Goal (`CreateGoalScreen`)

- **Route / Host**: `Screen.CreateGoal` in root `NavHost` `[code] ui/PiggyLedgerApp.kt:226-251`
- **Source Files**: `ui/CreateGoalScreen.kt` (L1–300)
- **Type**: Full-screen modal-style creation form (scroll + IME safe)
- **Owner Tier**: Standard creation screen inside Goals best-in-class flow `[owner]`

## 1. Purpose & Mental Model
Single-page form letting the user name a savings goal and choose between a fixed **Target Goal** (`targetAmount > 0`) or an **Open Savings** piggy bank (`targetAmount == 0.0`) before saving `[code] ui/CreateGoalScreen.kt:45,94-262,276-288`.

## 2. Layout Hierarchy
Scrollable `Column` (`statusBarsPadding`, `navigationBarsPadding`, `imePadding`, `horizontal = responsive.horizontalPadding`, `vertical = 16.dp`, `testTag("create_goal_screen")`) `[code] ui/CreateGoalScreen.kt:47-56`:
1. Back `IconButton` offset `-12.dp` horizontally to optically align arrow with margin `[code] ui/CreateGoalScreen.kt:57-62`.
2. Editorial header: `"New Goal"` (`responsive.sp(28f, min = 22f)` ExtraBold `NavyDark`) + subtitle (`responsive.sp(16f, min = 13f)` `TextLight`) `[code] ui/CreateGoalScreen.kt:66-67`.
3. Name `OutlinedTextField` (`16.dp` radius, white container, `PinkPrimary` border 50% unfocused / 100% focused, `testTag("create_goal_name_field")`) `[code] ui/CreateGoalScreen.kt:71-90`.
4. **Goal Type Selector**: Vertical stack (`12.dp` spacing) of two selectable `Surface` cards (`16.dp` radius): selected uses `PinkPrimary @ 8%` fill + `2.5.dp` `PinkPrimary` border + filled `CheckCircle`; unselected uses `#F8FAFC` fill + `1.2.dp` `#E2E8F0` border + `22.dp` hollow circle `[code] ui/CreateGoalScreen.kt:94-205`.
5. **Conditional Target Area**:
   - *Target Goal (`!isOpenedBalance`)*: Numeric `OutlinedTextField` with currency symbol `leadingIcon` (`16.dp` start padding, `testTag("create_goal_amount_field")`, digits + `.` filter) `[code] ui/CreateGoalScreen.kt:209-242`.
   - *Open Savings (`isOpenedBalance`)*: Slate informational `Card` (`#F8FAFC`, `1.dp` `#F1F5F9` border) explaining open-ended saving `[code] ui/CreateGoalScreen.kt:243-262`.
6. Bottom CTA `Button` (`60.dp` height, `RoundedCornerShape(20.dp)`, `PinkPrimary`, `18.sp` Bold white, `testTag("create_goal_submit")`) `[code] ui/CreateGoalScreen.kt:266-297`.

## 3. Entry & Exit Routes
- **Entry**: Tapping `"Add goal"` (`add_goal_button`) on `MyGoalsScreen`.
- **Exit**: `onBack()` -> `popBackStack()`; on submit, `PiggyLedgerApp` checks `viewModel.canAddGoal(goals.size)` — either adds goal & pops back, or keeps screen open and raises `StatefulPiggyPaywallSheet` (`PaywallFeatureIds.UNLIMITED_GOALS`) `[code] ui/PiggyLedgerApp.kt:237-250`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| Back `IconButton` | Tap | Navigates back immediately (unsaved fields discarded). | `[code] ui/CreateGoalScreen.kt:57-62` |
| `create_goal_name_field` | Text input | Updates `goalName`. | `[code] ui/CreateGoalScreen.kt:71-90` |
| Target Goal / Open Savings `Surface` | Tap | Toggles `isOpenedBalance` (`false` / `true`) and swaps amount field vs hint card. | `[code] ui/CreateGoalScreen.kt:104-204` |
| `create_goal_amount_field` | Keyboard input | Filters characters to digits and `.`. | `[code] ui/CreateGoalScreen.kt:210-242` |
| `create_goal_submit` (`60.dp`) | Tap | Tracks PostHog `button_clicked`, validates non-blank name & positive target (if Target mode), shows Toast on error/success, invokes `onGoalCreated`. | `[code] ui/CreateGoalScreen.kt:266-297` |

## 5. Data Binding & Formatting
- Inputs are screen-local `remember` state; only `appCurrency` (`getCurrencySymbol`) enters props `[code] ui/CreateGoalScreen.kt:36-45`.
- Strips currency symbol, `$`, and `,` before `.toDoubleOrNull()` parsing on submit `[code] ui/CreateGoalScreen.kt:280`.

## 6. Screen States
- **Target Goal Mode** (`isOpenedBalance = false`, default): Shows currency amount input `[code] ui/CreateGoalScreen.kt:209-242`.
- **Open Savings Mode** (`isOpenedBalance = true`): Replaces amount input with slate helper card `[code] ui/CreateGoalScreen.kt:243-262`.
- **Validation Error**: Leaves submit CTA always visually active (`PinkPrimary`), validating on tap via short Toasts (`error_enter_goal_name`, `error_enter_valid_target_amount`) `[code] ui/CreateGoalScreen.kt:272-286`.
- **Paywall Gate**: Handled in host route (`PiggyLedgerApp`) on free-tier limit `[code] ui/PiggyLedgerApp.kt:238-247`.

## 7. Tokens & Signature Components
- **Tokens**: `PinkPrimary`, `NavyDark`, `TextLight`, `SlateDark`, `ResponsiveSpec` (`horizontalPadding`, `isCompactHeight`, `sp()`).
- **Components**: [`ResponsiveSpec`](../../components/scaffolds-inputs-and-rows.md), standard radio-card selection surface `[code] ui/CreateGoalScreen.kt:104-204`.

## 8. Conduct Links
- Form validation (enabled CTA + Toast on tap vs disabled CTA elsewhere) -> `conduct/inputs-and-forms.md`
- Adaptive compact-height spacing (`20.dp`/`24.dp` vs `32.dp`/`40.dp`) -> `conduct/responsive.md`

## 9. Known Gaps & Deltas
- Submit button remains enabled even when fields are blank or invalid (validates via Toast on click), unlike multi-step sheets (`AddLoanBottomSheet`) which disable `Next` until valid `[code] ui/CreateGoalScreen.kt:266-288`.
- Free-tier goal cap triggers only **after** user fills out the form and taps `"Let's get saving"` `[code] ui/PiggyLedgerApp.kt:238-247`.
- Uses raw Compose text-input keyboard instead of `CustomNumericKeypad` (`AddTransactionScreen`, `DepositBottomSheet`, `AddLoanBottomSheet`).
- Hardcoded slate/border hexes `#F8FAFC`, `#E2E8F0`, `#CBD5E1`, `#F1F5F9` outside `Color.kt`.
