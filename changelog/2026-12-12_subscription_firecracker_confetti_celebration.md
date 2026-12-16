# Changelog — 2026-12-12 (Subscription Firecracker & Confetti Celebration)

## Summary
Added a single-shot firecracker launch and confetti celebration overlay cloned from the supplied HTML Canvas animation specification. When a user completes a new subscription, the celebration plays once on the subscribed-user Pro membership screen (`PiggyProMembershipScreen`) and on modal paywall purchase unlocks without blocking touches or replaying on future visits.

---

## Changes

### 1. Cloned Firecracker & Confetti Animation (`ui/paywall/SubscriptionCelebrationOverlay.kt`)
- **Firecracker Launch (`0.30s -> 1.25s`)**: Launches a red-and-gold striped rocket with nose cone, blue side fins, flickering fuse spark star, exhaust sparks, and a tapered pink-gold comet wake from below the viewport to the top center.
- **Top Detonation & Confetti (`1.25s -> 4.20s`)**: Renders the expanding radial flash, shockwave ring, 26 triangular detonation shards, 65 tumbling/swaying confetti rectangles, and 7 curly ribbons/streamers (loops, arcs, and waves) across the exact physics and fade-out timeline of the specification.
- **Single-Shot & Touch-Through**: Executes once per new subscription without looping (`onFinished` cleans up after `4.2s`) and does not intercept pointer events underneath.

### 2. Post-Subscription Wiring (`ui/PiggyProMembershipScreen.kt`, `ui/SettingsScreen.kt`, `ui/paywall/TelegramPaywallSheet.kt`, `ui/PiggyLedgerApp.kt`)
- Distinguished new purchases (`onPurchaseSuccess` / `onNewSubscriptionUnlocked`) from restore flows (`onRestoreSuccess` / `onProUnlocked`) and already-active Pro visits so the celebration triggers strictly once on a new subscription.
- Wired `SubscriptionCelebrationOverlay` into `PiggyProMembershipContent` and `PiggyLedgerApp`.

### 3. Tests (`PiggyProMembershipScreenTest.kt`)
- Verified `subscription_celebration_overlay` is absent during normal visits, renders on new subscriptions without blocking UI interactions, stays active throughout the confetti burst, and completes/unmounts after the single `4.2s` cycle.
