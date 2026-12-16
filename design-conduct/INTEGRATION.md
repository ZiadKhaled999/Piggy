# PiggyUI Cross-Platform Integration Playbook

Use this playbook when adopting PiggyUI in a new app (Web/React, iOS/SwiftUI, Flutter, or a fresh Android module) so another team gets the same **look, feel, and behavior** without porting legacy drift (`[owner, inferred]`).

---

## Step 1 — Load Tokens & Enforce Light-Only Polarity
1. Import W3C Design Tokens from [`tokens/colors.json`](tokens/colors.json), [`tokens/typography.json`](tokens/typography.json), [`tokens/spacing.json`](tokens/spacing.json), [`tokens/radii.json`](tokens/radii.json), [`tokens/elevation.json`](tokens/elevation.json), and [`tokens/motion.json`](tokens/motion.json) (human map: [`tokens/tokens.md`](tokens/tokens.md)).
2. Lock **Light Theme Only** at app boot (`[owner]`): primary surfaces `#FFFFFF` / `#F8FAFC` (`SlatePageBg`), hairlines `1px` `#E2E8F0` (`SlateBorder`), ink hierarchy `#0F172A` -> `#334155` -> `#64748B`, brand rose `#F43F5E`.
3. Confine dark contrast strictly to persistent chrome (`FloatingNavBar` `#1E1E2E`, drawer backdrop `#0F172A -> #1E1B4B`, top alerts `#0F172A`, `HeatmapWidget` `#000000`) and approved specialty showcases (`AuthWelcomeShowcase` `#030205`, `SpendingVelocityScreen` `#161618`) (`conduct/surface-choice.md`). Ensure paywalls stay strictly light-only (`TelegramPaywallSheet.kt`).

## Step 2 — Establish Layout Containers & Typography
1. Clamp primary columns at `600dp`/`600px` (`520dp` for single-question auth/wizard forms) and scale padding smoothly at compact widths (`<=340dp`: `14dp`, `<380dp`: `18dp`, standard: `24dp`) (`conduct/responsive.md`).
2. Wrap headers with badges using flow wrapping (`SecurityTitleBadgeRow` pattern) so status pills wrap beneath titles on `320dp` screens (`decisions/ADR-003-gpu-drawer-and-security-responsive-cards.md`).
3. Keep typography scoped deliberately `[owner]`: system sans (Roboto / platform sans) for core ledger UI, `Plus Jakarta Sans` for honeycomb/goals, and editorial `Serif` strictly for AI chat prose.
4. Default touch targets to `>= 48dp` on new primary actions; compact capsules/chips (`30–46dp`) are accepted only where density requires (`conduct/responsive.md`).

## Step 3 — Implement the 7 Signature Mechanisms Deliberately
Adopt PiggyUI's joyful delight patterns using [`conduct/signature-components.md`](conduct/signature-components.md) according to screen density `[owner]`:
1. **Swipe-to-Confirm Track** (`components/swipe-confirm-bars.md`): Use for high-stakes financial commitments (create loan, goal deposit, Pro upgrade). Keep dense multi-field wizards (`AddTransaction`, `TransferMoney`) on standard buttons `[owner]`.
2. **Custom 4x3 Numeric Keypad** (`components/numeric-keypad.md`): Use on minimal 2-component money-entry sheets (`AddLoan`, `GoalDeposit`) to suppress soft keyboards; keep native soft IME on dense CRUD forms `[owner]`.
3. **Floating Obsidian Nav + Rose AI FAB + 3D Drawer** (`components/navigation-chrome.md`): Keep GPU transform-only drawer motion (`no-bounce` `950` spring stiffness) (`ADR-003`).
4. **Orbital Contact Carousel + Morph Transition** (`components/wheel-and-orbital-pickers.md`) for relational ledgers (`Loans`).
5. **Zoomable Honeycomb Hive Canvas** (`components/canvases-and-charts.md`) for savings goals (`MyGoals`).
6. **3D Cylindrical & Snap Wheels** (`components/wheel-and-orbital-pickers.md`): Pair single-question multi-step flows with **one-shot `UseAnimations` icons** triggered on focus/tap (`ADR-004`).
7. **Radial Category Arc Wheel (Framework Option)** (`OPEN_QUESTIONS.md#OQ-01`): Keep the Radial Arc Wheel available in the component library for radial category pickers; use a vertical wheel/list where multi-category scan clarity demands it (`AddTransactionScreen.kt:645`) `[owner]`.

## Step 4 — Wire Behavioral Conduct Contracts
Follow the `conduct/*.md` rulebooks verbatim:
- **Haptics (`conduct/haptics.md`)**: Keep tactile haptics strictly on `HabitHiveCanvas`, `AddLoanBottomSheet`, `DepositBottomSheet`, and `RateAppView` — keep wheels, orbital carousels, deletes, and drawer drags silent `[owner]`.
- **Feedback (`conduct/feedback.md`)**: Short `Toast` (cancel-previous) for routine actions and `SnackbarHost` for retryable network/transfer failures. Externalize all UI strings into `strings.xml` / localization bundles (`OQ-10`).
- **Money & Privacy (`conduct/money-display.md`)**: Scale hero totals smoothly (`responsiveTextSize`) and mask monetary balances (`"••••"`) across Ledger, Analytics, Velocity, Wealth, and Subscriptions when Privacy Mode is enabled.
- **Destructive Safety (`conduct/confirmation-and-destructive.md`)**: Gate irreversible deletes via typed-name match + reliable tombstone sync.
