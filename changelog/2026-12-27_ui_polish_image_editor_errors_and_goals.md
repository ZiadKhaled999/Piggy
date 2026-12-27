# 2026-12-27 — UI Polish, Image Editor Fixes, Friendly Errors & Home Goals

## Summary
Addressed 8 user-reported UX, responsiveness, and error-handling improvements across Subscriptions, Spending Velocity, Image Editor, Loans, Accounts, Add Transaction, Dashboard, and global error messaging.

## Changes
1. **Subscription Search (`ui/SubscriptionsScreen.kt`, strings EN/AR/AR-EG)**
   - Removed the static exit `X` inside the pink search bar; kept only the active clear `X` shown while typing and wired `BackHandler` to exit search.
   - Added an intelligent empty-state CTA card showing the searched platform's logo via `buildLogoDevUrl(...)` (matching catalog services first, with clean monogram fallback), a minimalist `+` button, and **Add it Now** heading that launches `AddSubscriptionSlideScreen` prefilled.
2. **Spending Velocity / Orange Chart (`ui/SpendingVelocityScreen.kt`)**
   - Switched `widthScale` to a smooth continuous scale based on `maxWidth.value`.
   - Wrapped daily burn & projection pills in `FlowRow` with scaled text and ellipsis protection.
   - Scaled scrubber tooltip typography, enforced `48.dp` close touch target, added width-aware weights/ellipsis, clamped floating chart labels strictly inside grid bounds, and scaled share modal icon circles/labels responsively.
3. **Image Editor (`ui/ImageCropEditor.kt`, `ui/photoeditor/PhotoEditorControls.kt`, `ui/photoeditor/PhotoEditorOverlays.kt`, `PhotoEditorTest.kt`)**
   - Collapsed `PhotoEditorTopUtilityBar` into one single seamless transparent row matching the body background with only Close `X`, Aspect Ratio, Undo, and Redo (removed duplicated Straighten, Mirror, Rotate, and Perspective icons).
   - Replaced milky `0xFFFFF5F8` scrims in `CropOverlayCanvas` and `PerspectiveOverlayCanvas` with crisp subtle `0xFF0F172A` dimming outside the active frame only, and upgraded image preview `FilterQuality` from `Medium` to `High`.
   - Defaulted `showCircleGuide` and `isCropOverlayActive` to `false` so images render completely clear and unobstructed until the user explicitly taps **Crop** (or opens Aspect Ratio).
4. **Loans / Payoff Delete Bottom Sheet (`ui/loans/LoanDetailBottomSheet.kt`, strings EN/AR/AR-EG)**
   - Replaced the inline red confirmation row with a minimalist `ModalBottomSheet` matching `GoalDetailScreen`, with copyable `loan.contactName`, warning copy, `OutlinedTextField` confirmation input, and Delete button disabled until matched.
5. **Switch Account Bottom Sheet (`ui/AccountsScreen.kt`)**
   - Truncated account titles exceeding 20 characters with `...`; tapping the already-selected truncated account expands/collapses its full title inline without dismissing the sheet.
6. **Add Transaction — Select Category & Target Account (`ui/AddTransactionScreen.kt`)**
   - Tightened the shared top progress header and compacted the 2-line stacked heading block into a single compact uppercase label on both Slide 1 (Select Category) and Slide 2 (Target Account).
7. **User-Friendly Error Mapper (`ui/UserFriendlyErrorMapper.kt`, `UserFriendlyErrorMapperTest.kt`, strings EN/AR/AR-EG)**
   - Added centralized error classification (DNS/no internet, timeout, connection reset, SSL/TLS, server busy, unauthorized, rate limit, storage access, corrupt file, generic fallback) that never exposes hostnames like `clerk.piggyapp.top`, stack traces, or exception class names.
   - Wired through `AuthRoutesAndState`, `AuthSignInSteps`, `AuthSignUpSteps`, `BillingErrorHandler`, `BackupSettingsView`, `SettingsScreen`, `ProfileSettingsView`, `PiggyLedgerViewModel` (logout), `WealthViewModel`, `TransferViewModel`, `SubscriptionViewModel`, and `SyncManager`.
   - Avoided prefixing network errors with `"Sign In Failed:"`, `"Failed to send OTP:"`, or `"Invalid OTP:"`.
8. **Home Screen Saving Goals (`ui/DashboardScreen.kt`)**
   - Filtered `GoalsHorizontalList` to uncompleted goals (`targetAmount <= 0.0 || saved < targetAmount`).

## Verification
- `compile_applet`: Succeeded (`Build succeeded`).
- `./gradlew :app:testDebugUnitTest --tests "com.oryno.piggy_ledger.ui.PhotoEditorTest" --tests "com.oryno.piggy_ledger.ui.SpendingVelocityTest" --tests "com.oryno.piggy_ledger.ui.UserFriendlyErrorMapperTest"`: All tests passed (`BUILD SUCCESSFUL`).
