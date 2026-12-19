# RevenueCat Dashboard Paywalls & A/B Testing Setup (2026-12-18)

## Summary
Enabled RevenueCat's hosted Paywalls UI SDK (`purchases-ui`) and wired it into the normal free-user full-screen paywall so paywall designs and A/B Experiments can be managed remotely from the RevenueCat dashboard. The Pro user membership screen remains completely untouched, and the custom Compose paywall acts as an automatic offline/fallback screen.

## Changes
- **Gradle dependencies (`app/build.gradle.kts`)**:
  - Uncommented `implementation(libs.revenuecat.purchases.ui)` (version `10.14.1`, matching `libs.revenuecat.purchases`).
- **Remote paywall wrapper (`ui/paywall/RevenueCatRemotePaywall.kt`)**:
  - Fetches `offerings.current` from RevenueCat (using RevenueCat's on-device cache when offline after a prior online load).
  - Renders RevenueCat's hosted `Paywall` composable whenever `current.hasPaywall == true`, forwarding purchase, restore, cancel, error, and dismiss callbacks to existing `PiggyAnalytics`, `BillingErrorHandler`, `ToastUtil`, and `viewModel.setPremiumStatus(true)` handlers.
  - Falls back automatically to `fallbackContent` whenever RevenueCat isn't configured, fails to load offerings, has no current offering, or has no published remote paywall attached.
- **Free-user full-screen paywall (`ui/SettingsScreen.kt`)**:
  - Wrapped `PiggyLedgerPaywall` inside `RevenueCatRemotePaywall` in the `isPro == false` branch of `PiggyLedgerProView`.
  - Left `PiggyProMembershipScreen` (`isPro == true`) and `StatefulPiggyPaywallSheet` unchanged.
