# Custom Numeric Keypad (`CustomNumericKeypad`)

## 1. Identity & Provenance

| Clone | Classification | Source | Call Sites |
|---|---|---|---|
| `CustomNumericKeypad` + `SmoothKeypadPillButton` + `SmoothKeypadIconButton` | Signature | `ui/AddLoanBottomSheet.kt:1497-1668` `[code]` | `AddLoanBottomSheet.kt:515` (Step 1 Amount) `[code]` |
| `CustomNumericKeypad` + `SmoothKeypadPillButton` + `SmoothKeypadIconButton` | Signature (Clone) | `ui/DepositBottomSheet.kt:515-690` `[code]` | `DepositBottomSheet.kt:329` (Goal deposit amount) `[code]` |

*(20 `SmoothKeypadPillButton` calls counted in `design-survey.md` represent 10 calls inside each of the 2 `private` keypad implementations `[code]`.)*

## 2. Purpose & Mental Model

Replaces the unpredictable OS numeric IME with an inline, zero-latency fintech keypad tailored for rapid cash entry inside modal amount sheets (`[owner]`, `[inferred]` from docstrings `"Ultra-smooth, rounded capsule numeric keypad"` at `AddLoanBottomSheet.kt:1494`).

## 3. Anatomy & Slots

```
Column (full width, top padding 4.dp, clip 24.dp, vertical gradient #00F8FAFC -> #F8FAFC@50%, spacedBy 10.dp)
├─ Row [1] [2] [3]   (horizontalArrangement spacedBy 12.dp, equal weight(1f))
├─ Row [4] [5] [6]
├─ Row [7] [8] [9]
└─ Row [.] [0] [Backspace Icon]
```
`[code]` (`AddLoanBottomSheet.kt:1502-1567`, `DepositBottomSheet.kt:520-589`)

Each digit/dot key uses `SmoothKeypadPillButton`; backspace uses `SmoothKeypadIconButton` with `Icons.AutoMirrored.Filled.Backspace` (`23.dp`, `#334155`). `[code]`

## 4. Tokens & Dimensions

| Property | Loans Clone (`AddLoanBottomSheet.kt`) | Deposit Clone (`DepositBottomSheet.kt`) | Token Ref |
|---|---|---|---|
| Key Height | `54.dp` (`1597,1650`) `[code]` | `58.dp` (`619,672`) `[code]` | — (minor drift) |
| Key Shape | `RoundedCornerShape(27.dp)` `[code]` | `RoundedCornerShape(29.dp)` `[code]` | Pill half-height `[inferred]` |
| Idle Surface | `#EFF2F6` `[code]` | `#EFF2F6` `[code]` | Neutral pill surface `[inferred]` |
| Pressed Surface | `#DFE4EA` `[code]` | `#DFE4EA` `[code]` | Slate darken `[inferred]` |
| Ink Color | `#0F172A` (`NavyDark`) `[code]` | `#0F172A` (`NavyDark`) `[code]` | `color.brand.navy-dark` |
| Backspace Tint | `#334155` (`SlateDark`) `[code]` | `#334155` (`SlateDark`) `[code]` | `color.brand.slate-dark` |
| Digit Font | `24.sp`, `SemiBold` `[code]` | `25.sp`, `SemiBold` `[code]` | — |
| Dot Font | `28.sp`, `Bold` `[code]` | `28.sp`, `Bold` `[code]` | — |
| Row / Col Gap | `10.dp` / `12.dp` `[code]` | `10.dp` / `12.dp` `[code]` | `spacing.sm`/`md` |

## 5. States
- **Rest**: `scale = 1f`, background `#EFF2F6`, `shadowElevation = 0.dp`. `[code]`
- **Pressed (`collectIsPressedAsState`)**: Scales to `0.93f` and shifts surface to `#DFE4EA`. `[code]`
- **Disabled / Decimal lock**: Not enforced inside keypad; callers decide whether `"."` or excess decimals are ignored in `onDecimalClick` / `onDigitClick` `[code]`.

## 6. Motion & Physics
- **Press scale**: `animateFloatAsState`, `spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy)` applied via `graphicsLayer` (`scaleX`, `scaleY`) `[code]` (`AddLoanBottomSheet.kt:1579-1601`, `DepositBottomSheet.kt:601-623`).
- **Press color**: `animateColorAsState`, `tween(100)` `[code]` (`AddLoanBottomSheet.kt:1588-1591`).

## 7. Haptics & Feedback
- Callers pass `haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)` inside `onDigitClick`, `onDecimalClick`, and `onBackspaceClick` (`AddLoanBottomSheet.kt:452-541`, `DepositBottomSheet.kt:368-390`) `[code]`.
- Key composable itself emits no sound or haptic `[code]`.

## 8. Accessibility & Hit Targets
- Keys span 1/3 width x `54.dp` or `58.dp` tall — exceeds `48.dp` target minimum (`[code]`).
- Backspace icon has hardcoded English `contentDescription = "Backspace"` (`AddLoanBottomSheet.kt:1560`, `DepositBottomSheet.kt:582`) `[code]`.
- No internal `testTag` on digit keys `[code]`.

## 9. Conduct Cross-References & Drift Notes
- **Signature Scarcity (`conduct/signature-components.md`)**: Owner treats custom numeric keypad as signature (`[owner]`), yet `AddTransactionScreen` (`Step0AmountScreen`), `TransferMoneyScreen`, `CreateGoalScreen`, `AddAccountScreen`, and `AddSubscriptionSlideScreen` fall back to system keyboard (`OutlinedTextField` / `BasicTextField`) `[code]`.
- **Clone Drift**: Duplicated `54.dp / 24.sp` vs `58.dp / 25.sp` between Loans and Deposit bottom sheets `[code]`.
