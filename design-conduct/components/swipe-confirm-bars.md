# Swipe Confirmation & Purchase Bars

## 1. Identity & Provenance

| Variant | Classification | Source | Call Sites |
|---|---|---|---|
| `SwipeRightToConfirmBar` (Loans) | Signature | `ui/AddLoanBottomSheet.kt:1389-1491` `[code]` | `AddLoanBottomSheet.kt:1110` (`isEnabled` + `activeColor`) `[code]` |
| `SwipeRightToConfirmBar` (Deposit) | Signature (Clone) | `ui/DepositBottomSheet.kt:405-509` `[code]` | `DepositBottomSheet.kt:349` (emerald `#10B981` fixed) `[code]` |
| `SwipeToUpgradeButton` | Reusable-local (Pro) | `ui/SettingsScreen.kt:1794-1912` `[code]` | `SettingsScreen.kt` Pro subscription flow `[code]` |
| `SlideToPurchase` | Hero / Purchase | `ui/SettingsScreen.kt:2026-2195` `[code]` | `SettingsScreen.kt` Slide-to-unlock Pro `[code]` |

*(Count of `SwipeRightToConfirmBar` definitions: 2 separate `private` copies, 1 call site each — NOT shared.)*

## 2. Purpose & Mental Model

Requires deliberate left-to-right physical drag commitment before triggering irreversible or balance-mutating actions (`[owner]`, `[inferred]` from gesture threshold + spring snap-back). Locked to `LayoutDirection.Ltr` in `SwipeRightToConfirmBar` (`AddLoanBottomSheet.kt:1395`, `DepositBottomSheet.kt:410`) and `SlideToPurchase` (`SettingsScreen.kt:2046`) so RTL mirroring does not invert swipe direction `[code]`.

## 3. Anatomy & Slots (`SwipeRightToConfirmBar`)

```
Box (56.dp tall, radius 28.dp, #F1F5F9 track, 1.dp #E2E8F0 border)
├─ FillTrack Box (dynamic width = offset + 48.dp + 4.dp, radius 28.dp, activeColor alpha 0.15..0.70)
├─ Center Guide Label (string/swipe_right_to_confirm, 14.sp SemiBold, start-padded 24.dp)
└─ Draggable Thumb Circle (48.dp, elevation 3.dp, CircleShape, white -> activeColor at >80%)
   └─ Icon (20.dp): ArrowForward (Loans) OR Check when progress > 0.8f (Deposit)
```
`[code]` (`AddLoanBottomSheet.kt:1408-1490`, `DepositBottomSheet.kt:423-508`)

### Purchase Variants Anatomy
- **`SwipeToUpgradeButton`**: `60.dp` capsule track (`radius 32.dp`, `#E2E8F0` / `1.dp #CBD5E1`), horizontal gradient fill behind thumb (`accentColor 0.4f -> 1.0f`), center text switches at `progress > 0.45f` (`"Swipe to Upgrade ($priceText)"` -> `"Release to Upgrade"`), color flips to white at `>0.5f`; `60.dp` rounded square handle (`radius 14.dp`, `padding 4.dp`, `#0F172A`, `1.dp #334155`) with double `KeyboardArrowRight` chevrons; also supports `.clickable` shortcut (`SettingsScreen.kt:1887`). `[code]`
- **`SlideToPurchase`**: `64.dp` track (`horizontal 24.dp`, `radius 16.dp`, `PinkPrimary 8%`, border `1.5.dp PinkPrimary 25%`), right-aligned target drop zone (`58x52.dp`, `radius 12.dp`), `PinkPrimary` progressive fill, dual clipped text layer (`NavyDark` base + white clipped to fill width), `58x52.dp` `#0F172A` thumb (`shadow 4.dp`) drawing dual `Canvas` chevrons (`>>`); swaps to `PinkPrimary` box with `24.dp` white `CircularProgressIndicator` during `isPurchasing`. `[code]`

## 4. Tokens & Dimensions

| Property | `SwipeRightToConfirmBar` (Loans) | `SwipeRightToConfirmBar` (Deposit) | `SwipeToUpgradeButton` | `SlideToPurchase` |
|---|---|---|---|---|
| Track Height | `56.dp` `[code]` | `56.dp` `[code]` | `60.dp` `[code]` | `64.dp` `[code]` |
| Track Radius | `28.dp` `[code]` | `28.dp` `[code]` | `32.dp` `[code]` | `16.dp` `[code]` |
| Thumb Size | `48.dp` circle `[code]` | `48.dp` circle `[code]` | `60x60.dp` (`radius 14.dp`) `[code]` | `58x52.dp` (`radius 12.dp`) `[code]` |
| Track / Fill Colors | `#F1F5F9` / `activeColor` (`0.18f + 0.52f*p`) | `#F1F5F9` / `#10B981` (`0.15f + 0.45f*p`) | `#E2E8F0` / `accentColor` gradient | `PinkPrimary 8%` / `PinkPrimary 100%` |
| Active Threshold | `0.65f` of `maxDragPx` `[code]` | `0.65f` of `maxDragPx` `[code]` | `0.70f` of `maxOffset` `[code]` | `0.82f` of `maxOffset` `[code]` |

## 5. States
- **Idle / Disabled**: Guide label dims from `#475569` to `#94A3B8` when `!isEnabled` (`AddLoanBottomSheet.kt:1438`), **Wait — BUG**: `pointerInput` in `SwipeRightToConfirmBar` does NOT early-return when `!isEnabled` (`AddLoanBottomSheet.kt:1451`, `DepositBottomSheet.kt:466`).
- **Mid-drag**: Fill expands continuously; at `progress > 0.8f`, thumb background flips `White -> activeColor` and icon tint flips `activeColor -> White`. Deposit clone additionally morphs icon `ArrowForward -> Check` at `progress > 0.8f` (`DepositBottomSheet.kt:501`).
- **Purchasing (`isPurchasing`)**: `SwipeToUpgradeButton` and `SlideToPurchase` replace handle drag with spinner.

## 6. Motion & Physics
- Drag updates `Animatable.snapTo` live; release above threshold (`>= 0.65f`) animates to `maxDragPx` with `spring(stiffness = Spring.StiffnessMediumLow)`, triggers `onConfirmed()`, delays `200ms`, then resets `snapTo(0f)` `[code]` (`AddLoanBottomSheet.kt:1455-1462`).
- Release below threshold springs back to `0f` using `spring(dampingRatio = Spring.DampingRatioMediumBouncy)` `[code]` (`AddLoanBottomSheet.kt:1464-1467`).
- `SwipeToUpgradeButton` uses raw `mutableFloatStateOf` without spring snap-back (`SettingsScreen.kt:1877`) `[code]`.

## 7. Haptics & Feedback
- **Swipe bar self-haptics**: **NONE** inside any swipe component (`[code]`). Calling screens invoke `LocalHapticFeedback`: `DepositBottomSheet.kt:354` triggers `LongPress` inside `onConfirmed` `[code]`; `AddLoanBottomSheet.kt:560` triggers `LongPress` when opening confirmation `[code]`.

## 8. Accessibility & Hit Targets
- Thumb touch height: `48.dp`..`60.dp` (meets `>=48.dp`).
- `contentDescription = "Swipe to confirm"` hardcoded in English (`AddLoanBottomSheet.kt:1484`, `DepositBottomSheet.kt:502`) `[code]`.
- No internal `testTag` on either `SwipeRightToConfirmBar` (`AddLoanBottomSheet.kt:1408`) `[code]`.

## 9. Conduct Cross-References & Drift Notes
- **Signature Scarcity Gap (`conduct/signature-components.md`)**: Owner identifies swipe-to-confirm bar as a signature pattern `[owner]`, yet `AddTransactionScreen` (`Step4ConfirmationScreen.kt`), `TransferMoneyScreen`, `CreateGoalScreen`, and destructive sheets use plain `Button`s `[code]`.
- **Clone Drift**: `AddLoanBottomSheet.kt` and `DepositBottomSheet.kt` duplicate the entire component rather than sharing one module, diverging in alpha ramp (`0.18..0.70` vs `0.15..0.60`), arrow-to-check morph, and fixed emerald vs parameterized `activeColor` `[code]`.
