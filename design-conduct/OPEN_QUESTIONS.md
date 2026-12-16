# Open Questions & Resolution Log (`OQ-01`..`OQ-14`)

Audit of PiggyUI design-vs-code conflicts, resolved owner rulings (`[owner]`), code fixes landed on `2026-12-11` (`[code]`), and remaining follow-up tracks (`[inferred]`).

---

## Summary Status

- **Implemented in Code (`4`)**: `OQ-03`, `OQ-04`, `OQ-08`, `OQ-12`
- **Owner Decision — Intentionally Kept Untouched (`8`)**: `OQ-01`, `OQ-02`, `OQ-05`, `OQ-06`, `OQ-07`, `OQ-09`, `OQ-11`, `OQ-13`
- **Pending Future Work (`2`)**: `OQ-10` (Dedicated full-app localization pass), `OQ-14` (Git history archaeology in local git repo)

---

## Resolution Register (`OQ-01`..`OQ-14`)

- **`OQ-01` — Radial Category Arc Wheel (`AddTransactionScreen.kt:645`) `[INTENTIONAL OWNER DECISION — LOCKED]`**: Vertical list/wheel scrolling (`LazyColumn` in `Step1CategoryArcWheelScreen`) stays as-is because vertical selection is clearer on this screen `[owner]`. Retain the Radial Category Arc Wheel strictly as a PiggyUI framework concept (`00-philosophy.md`, `signature-components.md`).
- **`OQ-02` — Private Keypads vs OS IME (`AddLoan` vs `Deposit` vs `AddTransaction`/`TransferMoney`) `[INTENTIONAL OWNER DECISION — LOCKED]`**: Custom `CustomNumericKeypad` (`54–58.dp`) + `SwipeRightToConfirmBar` stays scoped to uncluttered 2-component bottom sheets (`AddLoanBottomSheet`, `DepositBottomSheet`); dense multi-step/form screens intentionally use the standard Android soft keyboard and buttons `[owner]`.
- **`OQ-03` — Paywall Light-Only Alignment & Orphan Pruning `[IMPLEMENTED IN CODE]`**: Removed `isSystemInDarkTheme()` + dark theme branches in `TelegramPaywallSheetContent` and `PaywallSingleSlideDemoSheet`, removed dead helpers (`PlanRadioCard`, `MinimalistFeatureVisual`), cleaned unused dark/dynamic imports in `Theme.kt` (`L7-29`), and deleted ~`1,340` lines of orphaned paywall demo files `[code]`.
- **`OQ-04` — Privacy Mode Coverage Across Wealth & Subscriptions `[IMPLEMENTED IN CODE]`**: Wired `isPrivacyModeEnabled` + `togglePrivacyMode(context)` + `"••••"` masking + TopAppBar eye toggles (`ic_eye_open`/`ic_eye_closed`) to `WealthCommoditiesScreen`, `AssetDetailScreen`, `MarketCommodityDetailScreen`, `SubscriptionsScreen`, and `SubscriptionDetailScreen` (`PiggyLedgerApp.kt`) `[code]`.
- **`OQ-05` — Haptic Feedback Scope (`4` Files) `[INTENTIONAL OWNER DECISION — LOCKED]`**: Keep haptics strictly scoped to `HabitHiveCanvas`, `AddLoanBottomSheet`, `DepositBottomSheet`, and `RateAppView`. Do not add haptic ticks to scroll wheels (`DateWheelColumn`, `CylindricalFeatureWheel`, `TimeoutWheelPickerSheet`), `OrbitalPersonCarousel`, deletes, or drawer snaps `[owner]`.
- **`OQ-06` — Velocity Benchmarks & Mixed-Currency Totals `[INTENTIONAL OWNER DECISION — LOCKED]`**: Keep `SpendingVelocityScreen` benchmark defaults and raw `"All Accounts"` aggregation unchanged (`[owner]`).
- **`OQ-07` — Screen-Specific Typography `[INTENTIONAL OWNER DECISION — LOCKED]`**: Keep fonts intentionally scoped per surface: `FontFamily.Serif` in `AiChatScreen`, `plus_jakarta_sans.ttf` in `MyGoalsScreen` and `HabitHiveCanvas`, and Roboto/system sans (`FontFamily.Default`) elsewhere `[owner]`.
- **`OQ-08` — Theme Token Promotion `[IMPLEMENTED IN CODE]`**: Promoted `31` high-frequency neutral, surface, rose, emerald, red, amber/gold, blue, and purple tokens into `ui/theme/Color.kt:21-61` and adopted them across Paywall, Wealth, Asset/Commodity Detail, and Subscriptions screens `[code]`. *(Older screens outside this pass still contain inline hexes for incremental cleanup.)*
- **`OQ-09` — Hidden Pay Now & Unused Chrome (`Subscriptions` & `LiveActionTtsPlayerBar`) `[INTENTIONAL OWNER DECISION — LOCKED]`**: Keep `"Pay Now"` removed on `SubscriptionDetailScreen` (`[owner]`) and leave unused helper blocks untouched (`SubscriptionsScreen`, `LiveActionTtsPlayerBar`).
- **`OQ-10` — Feedback Channels & String Localization `[PENDING FULL LOCALIZATION PASS]`**: Keep existing `ToastUtil` vs `SnackbarHost` usage `[owner]`; schedule a full localization pass to move all remaining hardcoded English UI strings into `strings.xml` (`values/` + `values-ar/`).
- **`OQ-11` — Compact `<48.dp` Visual Controls `[INTENTIONAL OWNER DECISION — LOCKED]`**: Keep current sizing across `NavBarItem` (`46.dp`), `velocity_scrubber_card` close (`24.dp`), `Subscriptions` capsules (`30–42.dp`), `orbital_dot`, and `DateWheelColumn` (`44.dp`) as accepted compact styling `[owner]`.
- **`OQ-12` — Auth Avatar Pan/Zoom Crop Persistence `[IMPLEMENTED IN CODE]`**: Captured `suAvatarViewportPx` on `auth_avatar_picker_circle` (`AuthSignUpSteps.kt`) and added EXIF-aware `renderTransformedAvatarJpeg()` (`AuthRoutesAndState.kt`) so Clerk uploads a crisp `600x600` JPEG matching interactive zoom/pan crop `[code]`. Post-OTP `popUpTo` remains irreversible `[owner, code]`.
- **`OQ-13` — Approved Dark Showcase & Chrome Islands `[INTENTIONAL OWNER DECISION — LOCKED]`**: Formally ratified dark exceptions (`AuthWelcomeShowcase` `#030205`, `SpendingVelocityScreen` `#161618`, `FloatingNavBar` `#1E1E2E`, Drawer `#0F172A -> #1E1B4B`, `DeadlineInAppAlert` `#0F172A`, `HeatmapWidget` `#000000`) within the Light-Only system `[owner]`.
- **`OQ-14` — Pre-`2026-12-08` Redesign Lineage `[PENDING GIT ARCHAEOLOGY IN LOCAL WORKSPACE]`**: `.git` history is unavailable in this container (`[git: NOT FOUND]`). Run a local git-history archaeology pass on **Home, Goals, Loans, Accounts, Insights (`AnalyticsScreen`), and Onboarding** inside a git-enabled workspace to backfill commit-level ADRs.
