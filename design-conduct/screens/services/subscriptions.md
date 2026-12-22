# Screen: Subscriptions (`SubscriptionsScreen`)

- **Route / Host**: `Screens.Subscriptions.route` (`"subscriptions"`) `[code] Screens.kt`, `[code] ui/SubscriptionsScreen.kt:100`
- **Source Files**:
  - `ui/SubscriptionsScreen.kt` (L1–5130): `SubscriptionsScreen` (L119–491), `SubscriptionsSearchView` (L495–742), `SubscriptionsUpcomingView` (L746–1173), `SubscriptionsCalendarView` (L1177–1719), `AccountsStyleCapsuleTabBar` (L1767–1850), `SubscriptionCardItem` (L1887–2141), `SubscriptionOptionsBottomSheet` (L2198–2346), `AddSubscriptionSlideScreen` (L2516–4271), `PayNowConfirmationBottomSheet` (L4275–4476), `PhysicsBubbleDashboard` (L4669–5130)
  - `ui/subscription/SubscriptionResponsive.kt` (L1–77): `SubResponsiveSpec`
- **Type**: Pushed screen with bottom floating capsule nav (Upcoming/Calendar/Search/Add), internal 3-step `AnimatedContent` Add/Edit slide screen, 7 `ModalBottomSheet`s, and 2 native Android `DatePickerDialog`s `[code] ui/SubscriptionsScreen.kt:160-490,2516-4476`
- **Owner Tier**: Interactive signature showcase (`PhysicsBubbleDashboard`) `[code] ui/SubscriptionsScreen.kt:4669`

## 1. Purpose & Mental Model
Manages recurring SaaS/utility subscriptions across three switchable lenses — an interactive 2D-physics spherical bubble board ("Bubbles"), sortable status card lists ("Cards"), and a monthly renewal calendar — paired with a 3-step catalog/custom creation flow `[code] ui/SubscriptionsScreen.kt:135-490,746-1719,4669-5130`.

## 2. Layout Hierarchy
All layouts adapt dynamically to `BoxWithConstraints` via `SubResponsiveSpec(maxWidth)` (`widthIn(max = spec.maxContentWidth)` / `maxSheetWidth`) `[code] ui/SubscriptionsScreen.kt:240-260`.
1. **TopAppBar (`Color.White`)**: `BackArrow` (`sub_back_btn`), bold `"Subscriptions"` (`NavyDark`), and Privacy eye toggle (`sub_privacy_toggle_button`, `ic_eye_open`/`ic_eye_closed`) `[code] ui/SubscriptionsScreen.kt:265-305`.
2. **Main Mode Viewport (`SlatePageBg`)**:
   - **Upcoming Mode (`MainSubNavTab.UPCOMING`)**:
     1. **Monthly Recurring Hero Card (`24.dp` radius)**: Total monthly spend (`EGP / mo`, masked `"••••"` when `isPrivacyMode`), overlapping top-4 brand avatars (`OverlappingBrandAvatars`), active count pill (`PinkPrimary` 12%), and conditional due-soon red alert banner (`RedBgLight`/`RedBorderLight`, masked amount in Privacy Mode, clickable -> Detail) `[code] ui/SubscriptionsScreen.kt:800-925`.
     2. **Dark Capsule Tab Bar (`AccountsStyleCapsuleTabBar`)**: `#1E293B` container (`26.dp` radius) switching `Active`, `Paused`, and `Archived` tabs with active white capsule highlight `[code] ui/SubscriptionsScreen.kt:928-940,1767-1850`.
     3. **Upcoming Next 7 Days Section**: Empty white card or sorted `SubscriptionCardItem`s `[code] ui/SubscriptionsScreen.kt:942-985`.
     4. **All Subscriptions Toggle Header**: Segmented pill switching `"🫧 Bubbles"` (`isBubbleViewMode = true`, default) vs `"📋 Cards"` (`NavyDark` active fill) `[code] ui/SubscriptionsScreen.kt:988-1095`.
     5. **`PhysicsBubbleDashboard` (default when Bubbles mode)**: `#F5F5F7` rounded stage (`340..500.dp` height) running a `60fps` elastic 2D collision simulation (`6` solver passes, `BUBBLE_DAMPING = 0.985f`, `BUBBLE_RESTITUTION = 0.9f`, `BUBBLE_MIN_SPEED = 0.65f`, `BUBBLE_MAX_SPEED = 14.0f`). Bubble radii scale via `sqrt((price - min)/(max - min))` (`minR >= 30.dp`, `maxR >= 58.dp`), rendering radial drop shadow, spherical gloss highlight, top specular sheen oval, grey rim stroke, and full-bleed logo (`logoBoxDp = ceil(rDp * 2.04f)`) inside `(rDp - 1) * 2` circle clip or brand-colored monogram (`resolveBubbleFallbackColor`) `[code] ui/SubscriptionsScreen.kt:4478-5130`.
   - **Calendar Mode (`MainSubNavTab.CALENDAR`)**: Month switcher, 7-column calendar grid displaying stacked `MiniBrandAvatar`s on renewal dates, and selected-day subscription list `[code] ui/SubscriptionsScreen.kt:1177-1719`.
   - **Search Mode (`isSearchActive`)**: Big `PinkPrimary` capsule search bar (`sub_full_search_input`, `28.dp` radius), horizontal category filter chips, and filtered cards `[code] ui/SubscriptionsScreen.kt:495-742`.
3. **Bottom Floating Capsule Bar**: Centered white pill (`CircleShape`, `8.dp` shadow) housing four `42–48.dp` circle buttons: Upcoming (`ReceiptLong`), Calendar (`CalendarMonth`), Search (`Search`), Add (`Add`) (`PinkPrimary` when active, `SlateMutedBg` otherwise) `[code] ui/SubscriptionsScreen.kt:310-390,1854-1884`.
4. **In-Screen `AddSubscriptionSlideScreen` (`AnimatedContent`, `300ms` slide + fade)**:
   - **Step 1 (Catalog)**: Search popular catalog services w/ `buildLogoDevUrl` logos or `"Add custom subscription"` `[code] ui/SubscriptionsScreen.kt:2835-3010`.
   - **Step 2 (Custom Provider)**: Live logo preview card (`136–196.dp`), name/domain fields, and `.com/.ai/.eg/.net/.org/.co` quick extension chips `[code] ui/SubscriptionsScreen.kt:3015-3215`.
   - **Step 3 (5-Card Configurator)**: Light cards for Basic Info, Amount & Currency (with `flagcdn.com` flags), Billing Cycle & Dates (`android.app.DatePickerDialog`), Free Trial, and Multi-Lead Reminders + 6 `ModalBottomSheet` pickers (`BottomSheetOptionCard`) `[code] ui/SubscriptionsScreen.kt:3220-4270`.

## 3. Entry & Exit Routes
- **Entry**: Services Hub (`ServicesHubScreen`) or AI chat CTA `[code] ui/ServicesHubScreen.kt`.
- **Exit**: `BackHandler { onBack() }` or TopAppBar back (`sub_back_btn`); inside `AddSubscriptionSlideScreen` steps back 3->2/1->Dashboard; opens `SubscriptionDetailScreen` in-place via `selectedDetailSubId` `[code] ui/SubscriptionsScreen.kt:160-195,260,2685`.

## 4. Interactive Actions & Controls

| Control (`testTag`) | Gesture / Trigger | Response & State Effect | Source |
|---|---|---|---|
| `sub_privacy_toggle_button` | Tap | Toggles global `isPrivacyMode` masking hero monthly spend, due-soon banner amount, card amounts, calendar amounts, and archived lifetime spent to `"••••"` | `[code] ui/SubscriptionsScreen.kt:279-292` |
| `subscriptions_bubble_stage` / `subscription_bubble_<id>` | Drag / Flick / Tap (`<250ms` & `<14.dp`) | Drag repositions & pushes colliding neighbors (`zIndex = 10f`); flick imparts throw velocity; tap opens `SubscriptionDetailScreen` | `[code] ui/SubscriptionsScreen.kt:4875-4995` |
| Floating Bottom Capsule (4 circle btns) | Tap | Switches Upcoming / Calendar / Search or opens `AddSubscriptionSlideScreen` | `[code] ui/SubscriptionsScreen.kt:330-385` |
| `AccountsStyleCapsuleTabBar` | Tap Active/Paused/Archived | Filters list & bubbles by lifecycle status | `[code] ui/SubscriptionsScreen.kt:930-940,1800` |
| Bubbles vs Cards Toggle | Tap `"🫧 Bubbles"` / `"📋 Cards"` | Toggles between `PhysicsBubbleDashboard` and card list | `[code] ui/SubscriptionsScreen.kt:1005-1050` |
| `SubscriptionCardItem` | Tap / *(Options sheet defined)* | Tap opens `SubscriptionDetailScreen`; options sheet pauses, resumes, archives, edits, deletes | `[code] ui/SubscriptionsScreen.kt:1895-2346` |
| `PayNowConfirmationBottomSheet` (`sub_confirm_pay_btn`) | Select wallet + Tap | Shows live post-payment balance preview (red warning if negative); confirms deduction | `[code] ui/SubscriptionsScreen.kt:4285-4475` |

## 5. Data Binding & Formatting
- Formats prices with `Locale.getDefault()` `%,.2f` + currency code (`EGP`/`USD`/etc.) or `"•••• <currency>"` when `isPrivacyMode = true` `[code] ui/SubscriptionsScreen.kt:835,2045`.
- Urgency tags compute `calendarDaysBetween(now, nextRenewalDate)`: `PurpleDeep`/`PurpleBgLight` for free trial, `RedDanger` for overdue/today, `GoldPrimary` for tomorrow, `BlueStrong` for `2–5` days `[code] ui/SubscriptionsScreen.kt:1940-1975`.

## 6. Screen States & Child Modals
- **Bubble Empty State**: `#F5F5F7` stage centers `BubbleChart` icon + `"No subscriptions yet"` `[code] ui/SubscriptionsScreen.kt:4835-4865`.
- **Child Sheets**: `SubscriptionOptionsBottomSheet` (`L2198`), `PayNowConfirmationBottomSheet` (`L4275`), and 6 Step-3 selector `ModalBottomSheet`s (`L4015-4225`) `[code] ui/SubscriptionsScreen.kt`.

## 7. Tokens & Signature Components
- **Responsive Engine**: `SubResponsiveSpec` (`isUltraCompact`, `maxContentWidth`, scaled `dp()`/`sp()`) `[code] ui/subscription/SubscriptionResponsive.kt`.
- **Colors**: `PinkPrimary`, `NavyDark`, `TextLight`, `SlatePageBg`, `SlateMutedBg`, `SlateBorder`, `SlateSubtle`, `RedDanger`, `RedBgLight`, `GoldPrimary`, `BlueStrong`, `PurpleDeep`, `PurpleBgLight`, `#1E293B` dark capsule tabs, `#F5F5F7` physics stage `[code] ui/SubscriptionsScreen.kt:1775,4830`.

## 8. Conduct Links
- Interactive physics & tactile feedback -> `conduct/signature-components.md`, `conduct/motion.md`
- Privacy masking & responsive scaling -> `conduct/money-display.md`, `conduct/responsive.md`

## 9. Resolved Items & Watchpoints
- **Resolved (`OQ-04` & `OQ-08`)**: Wired Privacy Mode toggle + `"••••"` masking across monthly total, due-soon banner, Search/Calendar/Upcoming card prices, and archived totals; migrated edited neutrals/semantics to `Color.kt` tokens `[code] ui/SubscriptionsScreen.kt`.
- **Resolved — Billing Math, Projection & Reminder Hardening**: Added `QUARTERLY` billing cycle support (`+3 months`, `/ 3.0` monthly equivalent), preserved future `startDateMs` as the first renewal anchor, gated `payNow` synchronously with `isSubmitting` before `launch`, projected renewals via `getSubscriptionsForCalendarMonth`, and replaced hash-colliding notification request codes with collision-free IDs `[code] ui/subscription/SubscriptionViewModel.kt`, `[code] service/SubscriptionAutoDebitHelper.kt`, `[code] service/SubscriptionNotificationScheduler.kt`.
- **PostHog Session Replay Masking**: Personal subscription names, amounts, and inputs are masked via `piggyReplayMask`, while public catalog search results stay unmasked via `piggyReplayUnmask` `[code] analytics/PiggyAnalytics.kt`.
- **Intentional Owner Rulings (`OQ-09`, `OQ-11`)**: `SubscriptionDetailScreen` intentionally omits Pay Now CTA (`OQ-09`), and compact floating nav/search capsule pills (`30–46.dp`) remain accepted (`OQ-11`) `[owner, code]`.
- **Localization Watchpoint (`OQ-10`)**: Hardcoded English strings remain in parts of the Add Subscription flow (`L2585-2995`) for the upcoming localization pass `[code]`.
