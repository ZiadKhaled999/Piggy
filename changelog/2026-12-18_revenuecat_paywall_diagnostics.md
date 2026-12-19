# RevenueCat Remote Paywall Diagnostics (2026-12-18)

## Summary
Added debug logging and richer PostHog fallback telemetry for `RevenueCatRemotePaywall` so fallback causes (`no_current_offering`, `no_remote_paywall`, `offerings_error`, `not_configured`) are immediately visible in Logcat and PostHog.

## Changes
- **`PiggyLedgerApplication.kt`**:
  - Switched `Purchases.logLevel` to `LogLevel.DEBUG` in debug builds (keeping `LogLevel.INFO` in release).
- **`ui/paywall/RevenueCatRemotePaywall.kt`**:
  - Added `Log.d` / `Log.w` logs under tag `RevenueCatPaywall` reporting `current`, `hasPaywall`, package count, all offering IDs, offerings with paywalls, and full error details.
  - Enriched `paywall_remote_fallback` analytics properties with `available_offerings`, `offerings_with_paywall`, `package_count`, and `error_message`.
