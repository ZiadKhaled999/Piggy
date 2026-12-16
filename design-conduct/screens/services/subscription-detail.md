# Screen: Subscription Detail (`SubscriptionDetailScreen`)

- **Route / Host**: In-screen child state (`selectedSubscriptionForDetail`) inside `SubscriptionsScreen` `[code] ui/SubscriptionsScreen.kt:160-195`; implemented in `SubscriptionDetailScreen` `[code] ui/SubscriptionDetailScreen.kt:62-1131`
- **Source File**: `ui/SubscriptionDetailScreen.kt` (L1–1131) + `ui/subscription/SubscriptionResponsive.kt` (L1–77)
- **Type**: Pushed detail view (inside `SubscriptionsScreen` host) + child sheets (`ModalBottomSheet` account picker & `DeleteConfirmationBottomSheet`) `[code] ui/SubscriptionDetailScreen.kt:695-795`
- **Owner Tier**: Standard service tracker detail

## 1. Purpose & Mental Model
Shows a single subscription's lifecycle telemetry (countdown ring, lifetime total spent, billing price, status, trial-to-renewal milestone timeline, and per-subscription reminder rules) alongside Pause/Resume and Archive/Reactivate lifecycle controls `[code] ui/SubscriptionDetailScreen.kt:175-690`.

## 2. Layout Hierarchy (`SubscriptionDetailScreen`)
Scaled dynamically across viewports via `SubResponsiveSpec(maxWidth)` (`widthIn(max = spec.maxContentWidth)` centered) `[code] ui/SubscriptionDetailScreen.kt:128-175`.
1. **Top App Bar (`TopAppBar`)**: `Color.White`, `Icons.AutoMirrored.Filled.ArrowBack` (`NavyDark`), bold `"Manage Subscription"` title (`18.sp`, min `14.5.sp`), and Privacy eye toggle (`sub_detail_privacy_toggle_button`, `ic_eye_open`/`ic_eye_closed`) `[code] ui/SubscriptionDetailScreen.kt:134-170`.
2. **Main Feed (`LazyColumn`, `SlatePageBg`, `20.dp` card gaps)**:
   - **Summary Hero Card (`Surface`, `24.dp` radius, `SlateBorder` border, `2.dp` elevation)** `[code] ui/SubscriptionDetailScreen.kt:185-330`:
     - Brand icon container (`56.dp`, `16.dp` radius, `SlateMutedBg` fill) with `AsyncImage` logo or uppercase monogram (`PinkPrimary`), name (`2` maxLines), `$category • $linkedAccountName` subtitle, and a **`50.dp` circular countdown ring** (`CircularProgressIndicator`, turns `Color.Red` when `diffDays <= 3`, else `PinkPrimary`) showing remaining days.
     - **3-Column `SummaryMetric` Row (`L806-862`)**: `Total Spent` (+ payment count), `Cycle` amount (both masked `"••••"` when `isPrivacyMode`), and `Status` (`Active`/`Paused`/`Archived`).
   - **Timeline Section (`TimelineItem` vertical stepper, `24.dp` rounded white card, `L335-438,865-985`)**: Displays Trial Started -> Trial Ended -> Sub Started -> One Future Renewal (amounts masked `"••••"` in privacy mode), with `PinkPrimary` filled nodes/dividers for completed stages and a dashed `"Today"` indicator line when inside an active phase.
   - **Reminders Card**: `Renewal Reminder` `Switch`, horizontally scrollable lead-day pills (`LazyRow`: `Today`, `1d`, `2d`, `3d`, `1w`), and `Daily Alerts` repeat `Switch` `[code] ui/SubscriptionDetailScreen.kt:440-590`.
   - **Action Button Row**: Equal-weight `48–56.dp` `PinkPrimary` `Button`s (`16.dp` radius): `Pause`/`Resume` alongside `Archive` (or full-width `Reactivate` if already archived); `"Pay Now button removed as per request"` (`OQ-09`) `[code] ui/SubscriptionDetailScreen.kt:592-692`.

## 3. Entry & Exit Routes
- **Entry**: Tapping a card on `SubscriptionsScreen` (Upcoming/Search/Calendar) or tapping a bubble on `PhysicsBubbleDashboard` sets `selectedSubscriptionForDetail` `[code] ui/SubscriptionsScreen.kt:160,550,820`.
- **Exit**: `BackHandler` (`ui/SubscriptionDetailScreen.kt:77`) or TopAppBar back button (`onBack`) clears `selectedSubscriptionForDetail` `[code] ui/SubscriptionDetailScreen.kt:77,146`.

## 4. Interactive Actions & Controls

| Control / Trigger | Effect | Source |
|---|---|---|
| TopBar Back / System Back | Returns to `SubscriptionsScreen`. | `[code] ui/SubscriptionDetailScreen.kt:77,146` |
| `sub_detail_privacy_toggle_button` | Toggles `isPrivacyMode`, masking Total Spent, Cycle, timeline event costs, and account balances to `"••••"`. | `[code] ui/SubscriptionDetailScreen.kt:155-167` |
| `Renewal Reminder` `Switch` | On API 33+, checks & requests `POST_NOTIFICATIONS` permission if missing, saves state, shows `"Reminder settings saved"` `Toast`. | `[code] ui/SubscriptionDetailScreen.kt:470-488` |
| Lead-time chip (`LazyRow`) | Updates `selectedLeadDays` (`0/1/2/3/7`), calls `onUpdateReminder`, shows `Toast`. | `[code] ui/SubscriptionDetailScreen.kt:515-540` |
| `Daily Alerts` `Switch` | Toggles `isDailyRepeat`, calls `onUpdateReminder`, shows `Toast`. | `[code] ui/SubscriptionDetailScreen.kt:570-585` |
| `Pause` / `Resume` / `Archive` / `Reactivate` `Button`s | Invokes ViewModel status transitions (`PAUSED`/`ACTIVE`/`ARCHIVED`). | `[code] ui/SubscriptionDetailScreen.kt:610-690` |

## 5. Data Binding & Formatting
- Formats money via `String.format(Locale.getDefault(), "%,.2f", amount) + " ${subscription.currency}"` or `"•••• ${subscription.currency}"` when `isPrivacyMode = true` `[code] ui/SubscriptionDetailScreen.kt:305-320`.
- Computes calendar-day difference with `DeadlineAndReminderUtils.calendarDaysBetween` `[code] ui/SubscriptionDetailScreen.kt:105`.

## 6. Screen States & Child Modals
- **Wallet Picker Sheet (`showAccountPickerSheet`)**: `ModalBottomSheet` listing `Account` cards (`PinkPrimary` 8% highlight + `CheckCircle`, balances masked `"••••"` in privacy mode) `[code] ui/SubscriptionDetailScreen.kt:715-802`.
- **`DeleteConfirmationBottomSheet`**: High-friction typed-name confirmation sheet requiring exact case-insensitive match of `subscription.name` before enabling red Delete button `[code] ui/SubscriptionDetailScreen.kt:700-712,990-1131`.

## 7. Tokens & Signature Components
- **Colors**: `PinkPrimary`, `NavyDark`, `TextLight`, `SlatePageBg`, `SlateMutedBg`, `SlateBorder`, `SlateSubtle`, `RedDanger` (`Color.kt:5-43`) `[code] ui/SubscriptionDetailScreen.kt:132,185,1095`.
- **Adaptive Helper**: `SubResponsiveSpec` (`widthIn(max = 640.dp)`, `dp`/`sp` scaling) `[code] ui/SubscriptionDetailScreen.kt:129,176`.

## 8. Conduct Links
- Typed-name confirmation -> `conduct/confirmation-and-destructive.md`
- Privacy masking, notification permission & reminder toasts -> `conduct/money-display.md`, `conduct/feedback.md`, `conduct/navigation.md`

## 9. Resolved Items & Watchpoints
- **Resolved (`OQ-04` & `OQ-08`)**: Wired Privacy Mode eye toggle + `"••••"` masking across summary metrics, timeline items, and account picker balances; adopted `Color.kt` tokens `[code] ui/SubscriptionDetailScreen.kt:155-167,305-320`.
- **Locked Pay-Now Removal (`OQ-09`)**: `"Pay Now"` stays intentionally removed per owner ruling `[owner, code] ui/SubscriptionDetailScreen.kt:592`.
- **Watchpoints (`OQ-10`, `OQ-11`)**: Literal `"days"`/`"Today"` strings remain for the localization pass; lead-time chips stay compact per `OQ-11` `[code]`.
