# Screen: Piggy Pro Paywall (`StatefulPiggyPaywallSheet`, `TelegramPaywallSheet`, `PaywallSingleSlideDemoSheet`)

- **Route / Host**: Modal overlays triggered from gated actions or `PiggyProMembershipScreen` (`"piggy_pro_membership"`) `[code] ui/paywall/TelegramPaywallSheet.kt:78,136,380`, `[code] ui/PiggyProMembershipScreen.kt`
- **Source Files**: `ui/paywall/TelegramPaywallSheet.kt` (L1–579), `ui/paywall/PaywallCatalog.kt` (L1–185), `ui/paywall/PaywallModels.kt` (L1–80), `ui/paywall/PaywallBillingController.kt` (L1–293)
- **Type**: `ModalBottomSheet` (`skipPartiallyExpanded = true`, `32.dp` top-corner rounded light container) `[code] ui/paywall/TelegramPaywallSheet.kt:151-255`
- **Owner Tier**: Standard monetization modal (strictly Light-Only per `OQ-03`) `[owner, code] ui/paywall/TelegramPaywallSheet.kt:233,387`

## 1. Purpose & Mental Model
Presents an 8-slide swipeable feature showcase modal with a dark luxury pill CTA locked to RevenueCat Monthly billing, plus a single-perk preview sheet (`PaywallSingleSlideDemoSheet`) showing an `"Active"` badge for existing Pro members `[code] ui/paywall/TelegramPaywallSheet.kt:191-547`.

## 2. Layout Hierarchy
1. **Modal Shell**: Transparent outer `ModalBottomSheet` (`scrimColor = Color.Black.copy(0.56f)`, `dragHandle = null`, `WindowInsets(0)`) wrapping a pure `BackgroundWhite` `Box` clipped to `topStart/topEnd = 32.dp`, `navigationBarsPadding()`, and `padding(horizontal = 28.dp, vertical = 26.dp)` `[code] ui/paywall/TelegramPaywallSheet.kt:154-262`.
2. **Header Row**: Right-aligned circular `Close` button (`40.dp`) over `SlateMutedBg` (`#F1F5F9`) `[code] ui/paywall/TelegramPaywallSheet.kt:264-284`.
3. **Slide Pager (`260.dp` height, 8 slides)**: `HorizontalPager` displaying `PaywallSlideBody`: `130.dp` `Box` with `Image(iconRes).scale(1.35f)`, optional Pro `"Unlocked"` pill (`RoseTintSoft` `#FFF1F2` fill, `RoseDarkText` `#BE185D` text), `24.sp` Black huge title, `14.sp` Bold subtitle `[code] ui/paywall/TelegramPaywallSheet.kt:289-302,464-547`.
4. **Morphing Dots (`PaywallDotsIndicator`)**: 8 capsules morphing width smoothly from `6.dp` to `18.dp` by pager offset proximity (`PinkPrimary` `#F43F5E` active vs `SlateSubtle` @ `0.4f`) `[code] ui/paywall/TelegramPaywallSheet.kt:307-312,550-577`.
5. **Primary Subscribe CTA (`58.dp` height `CircleShape`)**: Obsidian pill `#141219` with `1.dp` `#272430` border and `4.dp` elevation (`Get Started` button style), showing `Subscribe • <price>` or white `24.dp` `CircularProgressIndicator`, plus optional `#F43F5E` `12.sp` error status text `[code] ui/paywall/TelegramPaywallSheet.kt:317-373`.

## 3. Entry & Exit Routes
- **Entry**: `StatefulPiggyPaywallSheet(trigger, viewModel)` resolves `trigger.startFeatureId` via direct ID or keyword alias to set `initialPage` `[code] ui/paywall/PaywallCatalog.kt:132-157`; `PaywallSingleSlideDemoSheet` opens from `PiggyProMembershipScreen` perk cards `[code] ui/paywall/TelegramPaywallSheet.kt:380`.
- **Exit**: `Close` button (`sheetState.hide()` then `onDismiss()`), scrim tap, system Back (`shouldDismissOnBackPress = true`), or successful RevenueCat purchase/restore (`onProUnlocked()`) `[code] ui/paywall/TelegramPaywallSheet.kt:162,177-185`, `[code] ui/paywall/PaywallBillingController.kt:146-153`.

## 4. Interactive Actions & Controls

| Control | `testTag` | Trigger | Response & State Effect | Source |
|---|---|---|---|---|
| Container / Single Demo | `paywall_sheet_container`, `paywall_single_demo_sheet_container` | Open | Fires PostHog `paywall_shown` and forces `monthlyPlan` selection | `[code] ui/paywall/TelegramPaywallSheet.kt:111,242,254,417` |
| Close Button (`40.dp`) | `paywall_close_button`, `paywall_single_demo_close_button` | Tap | Launches coroutine `sheetState.hide()` -> `onDismiss()` | `[code] ui/paywall/TelegramPaywallSheet.kt:269-276,431-438` |
| Feature `HorizontalPager` | `paywall_pager` | Swipe | Updates morphing `paywall_dots`; logs `paywall_slide_viewed` on `settledPage` | `[code] ui/paywall/TelegramPaywallSheet.kt:225-231,289-312` |
| Subscribe Pill (`58.dp`) | `paywall_cta_button` | Tap | Locks selection to Monthly plan -> `billingController.purchaseSelectedPlan` -> RevenueCat sheet / offline toast | `[code] ui/paywall/TelegramPaywallSheet.kt:324-332`, `[code] ui/paywall/PaywallBillingController.kt:117-191` |

## 5. Data Binding & Formatting
- `PaywallBillingController` loads RevenueCat `Offerings` on composition, falling back to `$4.99 / mo` and `$49.99 / yr` when SDK is unconfigured `[code] ui/paywall/PaywallBillingController.kt:53-107,269-289`.
- `TelegramPaywallSheetContent` defaults to `monthlyPlan` (`L238-244`).

## 6. Screen States
- **Purchasing**: Disables CTA button and swaps text for white `24.dp` spinner `[code] ui/paywall/TelegramPaywallSheet.kt:328,343-348`.
- **Error / Offline**: Displays `statusMessage` in `#F43F5E` below CTA (`L364-373`) and `ToastUtil` (`PaywallBillingController:124`).
- **Single-Slide Active Perk Variant**: Removes pager, dots, and CTA; appends `RoseTintSoft` `"Unlocked"` badge (`L380-461,494-519`).

## 7. Tokens & Signature Components
- Tokens: `BackgroundWhite`, `NavyDark`, `TextLight`, `PinkPrimary`, `SlateMutedBg`, `SlateSubtle`, `RoseTintSoft`, `RoseDarkText` (`Color.kt:5-33`), plus dark CTA pill `#141219` / border `#272430` `[code] ui/paywall/TelegramPaywallSheet.kt:233-246,334-336`.

## 8. Conduct Links
- Light-only enforcement -> `conduct/surface-choice.md`
- Purchase status/toast feedback -> `conduct/feedback.md`

## 9. Resolved Changes & Remaining Notes
- **Resolved (`OQ-03` & `OQ-08`)**: Removed `isSystemInDarkTheme()` + dark branches, deleted ~`1,340` lines of orphaned demo files + dead composable helpers, and switched sheet chrome to promoted `Color.kt` tokens `[code] ui/paywall/TelegramPaywallSheet.kt:233-312`.
- **Remaining Notes**: `onRestoreClick` (`L146`) stays wired through controller/membership flows without an extra paywall button, and Close `IconButton`s sit at `40.dp` (`OQ-11` accepted compact pill size) `[code] ui/paywall/TelegramPaywallSheet.kt:146,272,434`.
