# Screen: Piggy Ledger Pro Membership (`PiggyProMembershipScreen`)

- **Route / Host**: `SettingsMode.PRO` inside `SettingsScreen` (`Screen.Settings("PRO")`) when RevenueCat reports active entitlement `[code] ui/SettingsScreen.kt:232,1073-1107`
- **Source Files**: `ui/PiggyProMembershipScreen.kt` (L1–886), `ui/SettingsScreen.kt` (L1042–1107)
- **Type**: Full-bleed membership benefits showcase (`usesShellPadding = false` `[code] ui/SettingsScreen.kt:252-261`) + preview `ModalBottomSheet`
- **Owner Tier**: Standard Pro subscriber status & perk directory

## 1. Purpose & Mental Model
Replaces the acquisition paywall with a celebratory membership hub once the user holds an active `Piggy Ledger Pro` entitlement, surfacing renewal status, categorized perk previews, and Google Play subscription management `[code] ui/PiggyProMembershipScreen.kt:114-133,255-425`.

## 2. Layout Hierarchy
1. **Canvas (`Box`, `#F3F3F8`)**: Draws a top-corner ambient radial bloom (`#F43F5E` 28%, `#FB923C` 18%, `#C084FC` 10%) anchored right in LTR (`0.86f`) and mirrored left in RTL (`0.14f`) `[code] ui/PiggyProMembershipScreen.kt:178-205`.
2. **Scrollable Column (`statusBarsPadding`, `navigationBarsPadding`, `bottom = 28.dp`)**:
   - **Floating Close Button (`pro_membership_close_button`)**: Start-aligned `42.dp` white circle (`shadowElevation = 4.dp`) wrapping `minimumInteractiveComponentSize()` `[code] ui/PiggyProMembershipScreen.kt:217-246`.
   - **Hero Emblem (`PiggyProPlusEmblem`, `pro_membership_emblem`)**: `104.dp` stack with two `-13°` tilted `86.dp` squircles (`24.dp` radius) — an extruded rose/orange shadow card behind a magenta-rose-orange-yellow gradient card bearing a white geometric `+` Canvas mark `[code] ui/PiggyProMembershipScreen.kt:251,638-707`.
   - **Headline & Status**: Auto-scaled `27.sp` (`minSp = 20f`) `FontWeight.Black` headline highlighting the brand phrase in `#BE185D`, above a green check (`#10B981`) + formatted renewal/expiration date `[code] ui/PiggyProMembershipScreen.kt:114-127,160-176,256-296`.
   - **Three Grouped `ProMembershipSectionCard`s (`25.dp` radius, `#EBEBF2` border, `16.dp` outer margin)**:
     1. *Unlimited Power* (`#F97316 -> #EC4899 -> #6366F1` accent): Accounts & Goals (`demo_accounts` + `demo_goals` dual preview), AI Assistant (`"x2"` badge row -> `demo_ai`), Unlimited Budgets (`demo_categories`) `[code] ui/PiggyProMembershipScreen.kt:301-349`.
     2. *Smarter Insights & Personalization* (`#8B5CF6 -> #4F46E5` accent): Advanced Analytics (`demo_analytics`), Custom App Logos (`demo_themes`), Cloud & Export (`demo_export`) `[code] ui/PiggyProMembershipScreen.kt:354-400`.
     3. *Manage Plan* (`#10B981 -> #0D9488` accent): Google Play subscriptions deep link (`openPlayStoreSubscriptions`) `[code] ui/PiggyProMembershipScreen.kt:405-425,608-635`.

## 3. Entry & Exit Routes
- **Entry**: `Settings` main list ("Piggy Ledger Pro" row) -> `PiggyLedgerProView` resolves RevenueCat `CustomerInfo` -> active entitlement routes to `PiggyProMembershipScreen` (inactive routes to `PiggyLedgerPaywall`) `[code] ui/SettingsScreen.kt:1042-1107`.
- **Exit**: `pro_membership_close_button` or `SettingsScreen` system `BackHandler` popping `modeStack`; `pro_perk_restore_row` launches Play Store app or web fallback `[code] ui/PiggyProMembershipScreen.kt:226-244,412-424,608-635`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `pro_membership_close_button` | Tap | Invokes `onClose` -> pops `SettingsMode.PRO`. | `[code] ui/PiggyProMembershipScreen.kt:225-245` |
| `pro_perk_{accounts,ai,budgets,analytics,logos,backup}_row` | Tap | Sets `activePerkPreview` to open single/dual-image perk preview `ModalBottomSheet`. | `[code] ui/PiggyProMembershipScreen.kt:308-399,429-606` |
| `pro_perk_restore_row` | Tap | Opens Play Store subscriptions URI (`com.android.vending` first, then browser, toast on error). | `[code] ui/PiggyProMembershipScreen.kt:412-424,608-635` |
| `paywall_single_demo_close_button` (`36.dp` visual, `minimumInteractiveComponentSize`) | Tap | Hides sheet smoothly on coroutine before clearing `activePerkPreview`. | `[code] ui/PiggyProMembershipScreen.kt:432-486` |

## 5. Data Binding & Formatting
- Checks `customerInfo?.entitlements?.all?.values?.firstOrNull { it.isActive }` for `expirationDate` and `willRenew`, formatting dates via `SimpleDateFormat("d MMMM yyyy", Locale.getDefault())` with fallback to active lifetime/generic status string `[code] ui/PiggyProMembershipScreen.kt:114-127`.

## 6. Screen States & Child Modals
- **Host Loading State**: Handled by `PiggyLedgerProView` (white surface + `ExpressiveLoadingIndicator` pill until RevenueCat `getCustomerInfo` completes; failure sets `customerInfo = null` and falls through to paywall) `[code] ui/SettingsScreen.kt:1049-1097`.
- **Perk Preview `ModalBottomSheet` (`paywall_single_demo_sheet_container`)**: White `28.dp`-top sheet with `0.56f` black scrim, close circle, `130.dp` hero illustration (dual side-by-side `"/"`-separated preview for Accounts & Goals, scaled `1.25f–1.35f`), `"ACTIVE"` verified pill (`#FFF1F2`), `22.sp` title, and description `[code] ui/PiggyProMembershipScreen.kt:429-605`.

## 7. Tokens & Signature Components
- Reuses layout DNA from [`PaywallSingleSlideDemoSheet`](../paywall/paywall-sheet.md) inside the inline perk preview modal (visual parity noted in `AboutScreen` comment `[code] ui/AboutScreen.kt:499`).
- Colors are custom hardcoded palette tokens (`#F3F3F8`, `#0F1115`, `#BE185D`, `#10B981`, gradient accents) rather than `Theme.kt` tokens `[code] ui/PiggyProMembershipScreen.kt:181,258,282,304`.

## 8. Conduct Links
- Interactive modal sheets -> `conduct/surface-choice.md`
- Pro gating & entitlement restoration -> `conduct/confirmation-and-destructive.md`
- RTL mirror rules -> `conduct/responsive.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- `onNavigateToAppLogos`, `onNavigateToBackup`, and `onCustomerInfoUpdated` are declared on `PiggyProMembershipScreen` with `@Suppress("UNUSED_PARAMETER")` and never invoked — tapping the Logos or Backup rows opens static `demo_themes`/`demo_export` preview sheets instead of navigating to `AppLogosScreen` or `BackupSettingsView`, and `SettingsScreen` passes `{}` lambdas (`L1077-1080`) `[code] ui/PiggyProMembershipScreen.kt:102-110,374-399`; `[code] ui/SettingsScreen.kt:1077-1080`.
- `ResponsiveSpec` is not applied across the main `PiggyProMembershipContent` layout (`pro_membership_headline` uses `responsiveTextSize` only), and no `widthIn(max = 600.dp)` tablet cap exists `[code] ui/PiggyProMembershipScreen.kt:207-268`.
- Bottom sheet dismiss uses coroutine `sheetState.hide()` rather than declarative state-only dismissal; `paywall_single_demo_close_button` visual disk is `36.dp` with `minimumInteractiveComponentSize()` padding `[code] ui/PiggyProMembershipScreen.kt:432-476`.
