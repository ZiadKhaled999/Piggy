# Piggy Ledger Changelog & Engineering Notes

This directory indexes dated feature/release changelogs alongside consolidated engineering audit and first-install crash-fix logs.

## Audit & Reliability Logs

### Sync, Audit & Hardening (`fixes/`)
- [`fixes/00_diagnosis.md`](fixes/00_diagnosis.md) — Root-cause diagnosis for cloud sync gaps and tombstone-based deletion strategy.
- [`fixes/01_issues.md`](fixes/01_issues.md) — Original issue inventory covering sync workers, transport hygiene, deletes, currency, onboarding, and streaks.
- [`fixes/02_fix_log.md`](fixes/02_fix_log.md) — Running fix log from F1–F7 through Batches 1–6, Second Audit Phases 1–5, PostHog Session Replay granular masking, and compile/test cleanup.

### First-Install Crash Fixes (`first_install_crash_fixes/`)
- [`first_install_crash_fixes/00_overview.md`](first_install_crash_fixes/00_overview.md) — Overview of Play Store first-install crash root causes and mitigations.
- [`first_install_crash_fixes/01_datastore_corruption_handler.md`](first_install_crash_fixes/01_datastore_corruption_handler.md) — `ReplaceFileCorruptionHandler` and `safeData` stream for `user_prefs`.
- [`first_install_crash_fixes/02_backup_rules.md`](first_install_crash_fixes/02_backup_rules.md) — XML backup and extraction excludes for WorkManager DB, WAL sidecars, and caches.
- [`first_install_crash_fixes/03_room_v21_and_corrupt_db.md`](first_install_crash_fixes/03_room_v21_and_corrupt_db.md) — Room migration chain fixes and corruption-only database recovery.
- [`first_install_crash_fixes/04_startup_guards_and_sdk_keys.md`](first_install_crash_fixes/04_startup_guards_and_sdk_keys.md) — Guarded initialization for missing/placeholder SDK keys in `PiggyLedgerApplication`.
- [`first_install_crash_fixes/05_onboarding_shown_again.md`](first_install_crash_fixes/05_onboarding_shown_again.md) — Awaiting DataStore persistence before exiting onboarding.

## Dated Feature & Release Logs

### 2026-12-18
- [`2026-12-18_subscriptions_transfer_addtx_streak_startup.md`](2026-12-18_subscriptions_transfer_addtx_streak_startup.md) — Subscriptions, transfer, add-transaction, streak, and startup improvements.
- [`2026-12-18_revenuecat_sdk_11_10_1.md`](2026-12-18_revenuecat_sdk_11_10_1.md) — RevenueCat SDK 11.10.1 upgrade.
- [`2026-12-18_revenuecat_sdk_10_25_0.md`](2026-12-18_revenuecat_sdk_10_25_0.md) — RevenueCat SDK 10.25.0 upgrade.
- [`2026-12-18_revenuecat_paywall_diagnostics.md`](2026-12-18_revenuecat_paywall_diagnostics.md) — RevenueCat paywall diagnostics.
- [`2026-12-18_revenuecat_dashboard_paywalls.md`](2026-12-18_revenuecat_dashboard_paywalls.md) — RevenueCat dashboard paywall integration.
- [`2026-12-18_financial_rings_widget_light_preview.md`](2026-12-18_financial_rings_widget_light_preview.md) — Financial rings widget light preview.
- [`2026-12-18_adaptive_launcher_icons.md`](2026-12-18_adaptive_launcher_icons.md) — Adaptive launcher icons update.

### 2026-12-17
- [`2026-12-17_light_widget_tablet_nav_subscriptions_goals.md`](2026-12-17_light_widget_tablet_nav_subscriptions_goals.md) — Light widget styling, tablet navigation, subscriptions, and goals refinements.
- [`2026-12-17_fcm_push_silent_sync_and_cleanup.md`](2026-12-17_fcm_push_silent_sync_and_cleanup.md) — FCM push silent sync and cleanup.

### 2026-12-16
- [`2026-12-16_zahab_mcp_currency.md`](2026-12-16_zahab_mcp_currency.md) — Zahab MCP currency handling.
- [`2026-12-16_wealth_market_country_selector.md`](2026-12-16_wealth_market_country_selector.md) — Wealth market country selector.
- [`2026-12-16_responsive_check_updates_sheet.md`](2026-12-16_responsive_check_updates_sheet.md) — Responsive check-updates sheet.
- [`2026-12-16_posthog_analytics_and_session_replay.md`](2026-12-16_posthog_analytics_and_session_replay.md) — PostHog analytics and session replay setup.
- [`2026-12-16_photo_upload_and_about_licenses_ui.md`](2026-12-16_photo_upload_and_about_licenses_ui.md) — Photo upload and About/Licenses UI.
- [`2026-12-16_photo_editor_pink_mist_redesign.md`](2026-12-16_photo_editor_pink_mist_redesign.md) — Photo editor pink mist redesign.
- [`2026-12-16_goals_screen_white_background.md`](2026-12-16_goals_screen_white_background.md) — Goals screen white background refresh.
- [`2026-12-16_deepseek_chat_clerk_jwt_gateway.md`](2026-12-16_deepseek_chat_clerk_jwt_gateway.md) — AI chat Clerk JWT gateway integration.
- [`2026-12-16_country_persistence_currency.md`](2026-12-16_country_persistence_currency.md) — Country persistence and currency sync.
- [`2026-12-16_biometric_lock_pink_vault_canvas.md`](2026-12-16_biometric_lock_pink_vault_canvas.md) — Biometric lock pink vault canvas.

### 2026-12-12
- [`2026-12-12_subscription_firecracker_confetti_celebration.md`](2026-12-12_subscription_firecracker_confetti_celebration.md) — Subscription firecracker confetti celebration.
- [`2026-12-12_onboarding_solutions_reviews_deck.md`](2026-12-12_onboarding_solutions_reviews_deck.md) — Onboarding solutions and reviews deck.

### 2026-12-11
- [`2026-12-11_floating_top_bars_and_wow_icon_bleed.md`](2026-12-11_floating_top_bars_and_wow_icon_bleed.md) — Floating top bars and icon bleed polish.
- [`2026-12-11_app_logos_parallax_wheel_redesign.md`](2026-12-11_app_logos_parallax_wheel_redesign.md) — App logos parallax wheel redesign.
- [`2026-12-11_app_logos_back_button_and_preview_typography.md`](2026-12-11_app_logos_back_button_and_preview_typography.md) — App logos back button and preview typography.

### 2026-12-10
- [`2026-12-10_3d_wheel_scale_and_version_bump.md`](2026-12-10_3d_wheel_scale_and_version_bump.md) — 3D wheel scaling and version bump.

### 2026-12-09
- [`2026-12-09_piggysync_upgrade_and_schema_parity.md`](2026-12-09_piggysync_upgrade_and_schema_parity.md) — PiggySync upgrade and schema parity.
- [`2026-12-09_drawer_smoothness_and_security_responsive_cards.md`](2026-12-09_drawer_smoothness_and_security_responsive_cards.md) — Drawer smoothness and security responsive cards.

### 2026-12-08
- [`2026-12-08_deep_audit_fixes_and_velocity_redesign.md`](2026-12-08_deep_audit_fixes_and_velocity_redesign.md) — Deep audit fixes and Spending Velocity redesign.
