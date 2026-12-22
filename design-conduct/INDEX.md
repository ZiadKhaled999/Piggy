# PiggyUI Design System Index

**PiggyUI** (`Piggy Ledger`, `com.oryno.piggy_ledger`, `v4.4.6.20261210`) — platform-neutral design system covering tokens, components, `37` screens, behavioral conduct, decisions, and assets. *Read `<150` lines here first, then jump to exact leaf files.*

## Foundation & Strategy
- [00 Philosophy & Pillars](00-philosophy.md) — Light-only rose-on-slate posture, delight budget, structural restraint
- [Cross-Platform Integration Playbook](INTEGRATION.md) — Step-by-step adoption sequence & anti-drift guardrails
- [Open Questions & Known Deltas](OPEN_QUESTIONS.md) — `14` prioritized owner-vs-code conflicts & missing `.git` audit (`OQ-01..14`)

## Layer 1A: Design Tokens (`tokens/`)
- [Tokens Guide](tokens/tokens.md) — Semantic naming & inline hex remediation map
- W3C JSON Packs: [colors](tokens/colors.json) | [typography](tokens/typography.json) | [spacing](tokens/spacing.json) | [radii](tokens/radii.json) | [elevation](tokens/elevation.json) | [motion](tokens/motion.json)

## Layer 1B: Components (`components/`)
- [Template](components/_template.md) | [Swipe & Confirm Bars](components/swipe-confirm-bars.md) | [Numeric Keypad](components/numeric-keypad.md) | [Navigation Chrome](components/navigation-chrome.md)
- [Wheels & Orbital Pickers](components/wheel-and-orbital-pickers.md) | [Canvases & Charts](components/canvases-and-charts.md) | [Loading & Backgrounds](components/loading-and-backgrounds.md) | [Scaffolds, Inputs & Rows](components/scaffolds-inputs-and-rows.md)

## Layer 1C: Screens (`screens/` — `37/37` Covered)
- [Screen Doc Template](screens/_template.md)
- **Home & Core (`5`)**: [Dashboard](screens/home/dashboard.md) | [My Goals](screens/goals/my-goals.md) | [Goal Detail](screens/goals/goal-detail.md) | [Create Goal](screens/goals/create-goal.md) | [Loans Hub](screens/loans/loans.md)
- **Accounts & Insights (`5`)**: [Accounts](screens/accounts/accounts.md) | [Add/Edit Account](screens/accounts/add-edit-account.md) | [All Transactions](screens/accounts/all-transactions.md) | [Analytics Insights](screens/analytics/analytics.md) | [Spending Velocity](screens/analytics/spending-velocity.md)
- **Transactions, AI & Streaks (`5`)**: [Add Transaction](screens/transactions/add-transaction.md) | [Transfer Money](screens/transactions/transfer-money.md) | [Pending SMS](screens/transactions/pending-transactions.md) | [AI Chat](screens/ai/ai-chat.md) | [Streak & Achievements](screens/achievements/streak-achievements.md)
- **Services & Wealth (`6`)**: [Services Hub](screens/services/services-hub.md) | [Subscriptions](screens/services/subscriptions.md) | [Subscription Detail](screens/services/subscription-detail.md) | [Wealth Commodities](screens/wealth/wealth-commodities.md) | [Asset Detail](screens/wealth/asset-detail.md) | [Market Commodity](screens/wealth/market-commodity-detail.md)
- **Onboarding, Auth & Paywall (`5`)**: [Language Selection](screens/onboarding/language-selection.md) | [Hear About Us](screens/onboarding/hear-about-us.md) | [Onboarding Slides](screens/onboarding/onboarding.md) | [Auth Multi-Step](screens/auth/auth-flow.md) | [Piggy Pro Paywall](screens/paywall/paywall-sheet.md)
- **Drawer Settings, Notifications & Shared (`11`)**: [Settings Hub](screens/settings/settings-hub.md) | [Profile](screens/settings/profile.md) | [Backup & Sync](screens/settings/backup-and-sync.md) | [Security & Biometrics](screens/settings/security.md) | [SMS & App Parsing](screens/settings/notifications-parsing.md) | [Feedback & Rating](screens/settings/feedback-and-rating.md) | [App Logos](screens/settings/app-logos.md) | [About & Licenses](screens/settings/about.md) | [Piggy Pro Membership](screens/settings/piggy-pro.md) | [Notifications](screens/notifications/notifications.md) | [Shared Modals & Pickers](screens/shared/shared-modals-and-pickers.md)

## Layer 2: Behavioral Conduct Rules (`conduct/`)
- [Template](conduct/_template.md) | [Signature Components & Scarcity](conduct/signature-components.md) | [Surface Choice](conduct/surface-choice.md) | [Feedback & Toasts](conduct/feedback.md)
- [Haptics](conduct/haptics.md) | [Confirmation & Destructive](conduct/confirmation-and-destructive.md) | [Motion & Springs](conduct/motion.md) | [Money Display & Privacy](conduct/money-display.md)
- [Responsive & Touch Targets](conduct/responsive.md) | [Navigation & Back](conduct/navigation.md) | [Empty, Loading & Error](conduct/empty-loading-error.md) | [Inputs & Forms](conduct/inputs-and-forms.md)

## Layer 3: Architecture & Design Decisions (`decisions/`)
- [ADR Template](decisions/_template.md) (`[git: NOT FOUND]` logged; reconstructed from `changelog/`, `changelog/fixes/`, `changelog/first_install_crash_fixes/`)
- [ADR-001: Light-Only Rose on Slate](decisions/ADR-001-light-only-rose-on-slate.md) | [ADR-002: Spending Velocity Redesign](decisions/ADR-002-spending-velocity-redesign.md) | [ADR-003: GPU Drawer & Security Cards](decisions/ADR-003-gpu-drawer-and-security-responsive-cards.md)
- [ADR-004: Auth 3D Wheel & UseAnimations](decisions/ADR-004-auth-3d-wheel-and-multistep-useanimations.md) | [ADR-005: Delight vs Scarcity & Bubbles](decisions/ADR-005-signature-delight-vs-scarcity-and-bubbles.md) | [ADR-006: Resilient Storage & PiggySync](decisions/ADR-006-resilient-storage-sync-and-diagnostics.md)

## Assets & Provenance Meta
- [Icons, Banks & App Logos](assets/icons-and-logos.md) | [Fonts, Lottie & Bundles](assets/fonts-and-lottie.md)
- Meta: [Sources Inventory](_meta/sources.md) | [Progress Tracker](_meta/progress.md) | [Token Stats](_meta/tokens_raw_summary.json) | [Token Extractor](_meta/scripts/extract_tokens.py)
