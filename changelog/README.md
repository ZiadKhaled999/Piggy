# Piggy Ledger — Changelog Folder Index & Test Guide

> **Public `/changelog` file:** See [`../CHANGELOG.md`](../CHANGELOG.md) for the clean public release notes published to `piggyapp.top/changelog`. This folder stores one detailed file per fix/feature plus manual test checklists.

Every entry uses three tags: **`[New]`**, **`[Improved]`**, and **`[Fixed]`**.

---

## 4.4.6.2026.12.23

- **[New]** Added a dedicated full-height note editor sheet for goal deposits with a 1,000-character limit, live character counter, Clear action, and a full-width Done button.
- **[New]** Added a **Changelog** row in the About screen right after Privacy Policy and Terms of Service that opens `piggyapp.top/changelog` inside the app.
- **[New]** Added an offline price status note in **Wealth & Assets** so you know when saved online rates are shown or when no offline rates are cached yet.
- **[New]** Added a clear note on the **Language** screen explaining that switching languages restarts the app for a clean update.
- **[Improved]** Redesigned the **Transfer** screen with From/To cards, smooth swap animation, editable cross-currency exchange rate bar (higher-value currency shown first), an Exchange Rate Math sheet, simplified account picker with auto-swap, a Cleared toast, and a clean receipt screen with an animated checkmark.
- **[Improved]** Simplified the **Licenses** screen to show one card per unique license name, linking directly to the official license text without disclosing underlying services.
- **[Improved]** Animated the **Add Note** button in the deposit sheet with a green checkmark badge once a note is saved, and trimmed long notes cleanly to two lines on the confirmation screen.
- **[Improved]** Made paywall subtitles scale smoothly to screen width and wrap cleanly so text is never cut off on smaller phones.
- **[Improved]** Clarified data export wording across the paywall and export screen to reflect export only.
- **[Improved]** Removed the search bar from the Wealth & Assets market country picker for a cleaner list.
- **[Fixed]** Stopped goal reminder notifications from firing when a goal is already completed, deleted, or has less than `0.01` remaining.
- **[Fixed]** Ensured changing the app language reliably saves and restarts the app immediately so every screen updates cleanly.
- **[Fixed]** Removed hardcoded fallback commodity prices so offline mode only displays real prices previously saved while online.

### Edge cases to test
- Goal deposit **Add Note**: test hitting the 1,000-character limit, saving (checkmark appears inside button), clearing (checkmark disappears), and long note preview on the confirmation screen.
- **About → Changelog**: verify it loads `piggyapp.top/changelog` and navigates back cleanly.
- **About → Licenses**: confirm only 4 license-name cards appear and each opens the official license page directly.
- **Transfer**: test same-currency and cross-currency transfers, invalid/zero rates, overdraft warning hiding **Log Transfer**, account auto-swap, and the animated receipt checkmark.
- **Goal reminders**: confirm no reminder fires when a goal is completed or has `0.00` remaining.
- **Language**: tap the current language (no restart), then switch to another language (app restarts cleanly into the new language).
- **Wealth & Assets (offline)**: confirm saved online prices appear with the offline note, and uncached countries show the no-saved-prices note.

---

## 4.4.6.2026.12.22

- **[Improved]** Made screen, top-bar, empty-state, and bottom-sheet titles scale smoothly to screen width and tighten gently for longer translated titles across phones and tablets.
- **[Improved]** Made the photo editor noticeably smoother with a static background, hardware-accelerated transforms, instant pinch-to-zoom, uninterrupted crop/perspective/straighten gestures, and background undo/redo processing.
- **[Improved]** Standardized session replay privacy masking so personal balances, account names, custom keywords, user inputs, and chat text remain hidden while public market prices stay visible.
- **[Improved]** Organized changelog and crash-fix notes under `/changelog/` and removed unused leftover project files.
- **[Fixed]** Resolved build issues affecting portfolio snapshots, account screens, unavailable wealth labels, and localized invalid-amount errors.
- **[Fixed]** Cleared old sync rejection notices properly after editing a previously rejected record.
- **[Fixed]** Fixed duplicate chart element identifiers on the Spending Velocity screen.

### Edge cases to test
- Switch between English and Arabic on a narrow phone (`320–360dp`) and verify headers, sheets, and lock screen titles fit cleanly without clipping.
- Upload a high-resolution photo in the photo editor and verify pinch zoom, pan, crop, perspective, straighten, and rapid undo/redo stay smooth.
- Edit a record that previously failed to sync and confirm it clears its warning state and syncs.

---

## 4.4.6.2026.12.19 — Audit & Reliability Hardening

- **[New]** Added validation for custom subscription trial periods (1–3,650 days) and full quarterly subscription support.
- **[New]** Stored country and currency alongside cached live market rates instead of defaulting to EGP when offline.
- **[Improved]** Hardened backup export and import to preserve exact IDs and timestamps, warn on older lossy files, guard exports against spreadsheet formula injection, and restore inside a single all-or-nothing transaction.
- **[Improved]** Made transfers, asset buys/sells, loans, deposits, subscription payments, and pending transaction approvals execute atomically with balance validation.
- **[Improved]** Enforced Privacy Mode masking across Home Screen summary and goal widgets, hid sensitive content in lock-screen notifications, scrubbed private details from logs, and hardened web/deep links.
- **[Improved]** Normalized mixed-currency totals in Accounts and Financial Rings widgets, matched summary currency symbols to active account filters, and scaled Spending Velocity budget pace lines accurately across Week, Month, and Year.
- **[Fixed]** Closed App Lock bypasses when backgrounding while locked or rolling the device clock backward, prevented duplicate biometric prompts, failed closed when authentication is unavailable, and restricted the **Disable App Lock** button to cases with no enrolled screen lock.
- **[Fixed]** Prevented older sync acknowledgments from overwriting newer local edits, held sync checkpoints until incoming data is saved, kept failed server records marked instead of dropping them, blocked stale background writes after logout, and stopped bad responses from triggering needless full resyncs.
- **[Fixed]** Fixed quarterly subscription billing math, calendar-month projections, withdrawal notification titles, duplicate sign-in/sign-up/payment taps, reminder slot collisions, and credit card balance resets when editing non-limit fields.
- **[Fixed]** Improved English and Arabic OTP SMS filtering and ignored ongoing or group-summary notifications so codes and noise are not logged as transactions.
- **[Fixed]** Resolved upgrade crashes with orphaned postings, switched corrupt database recovery to back up bad files separately, fixed crashes when deleting accounts linked to subscriptions, and prevented missing exchange rates from silently defaulting to 1:1.

### Edge cases to test
- Background the app while locked and reopen, or move the device clock backward → app requires unlock.
- Enable **Privacy Mode** → verify Home Screen summary and goal widgets show `••••`.
- Rapidly double-tap confirm on sign-in, transfer, deposit, loan, or subscription pay → only one action runs.
- Receive an English or Arabic bank OTP SMS → verify it is ignored.
- Edit a credit card’s name or color without changing its limit → confirm its balance stays unchanged.

---

## 4.4.6.2026.12.18 — Sync & First-Install Stability

- **[Improved]** Refined background sync to coalesce cleanly, retry temporary failures, skip runs when signed out, push account and goal deletions via tombstones, cancel pending syncs before logout wipe, sync selected currency, and compare edit timestamps reliably.
- **[Fixed]** Added corruption recovery for preferences and guarded optional startup checks when configuration keys are missing.
- **[Fixed]** Excluded temporary database WAL, cache, and background-job files from Android backups to prevent restore loops.
- **[Fixed]** Fixed database migration handling so app upgrades preserve existing user data instead of wiping it.
- **[Fixed]** Waited for onboarding completion to finish saving before navigating away so onboarding does not reappear on the next launch.
- **[Fixed]** Prevented duplicate onboarding answers during initial setup.

### Edge cases to test
- Fresh install → complete onboarding → force-close and reopen → onboarding does not reappear.
- Delete an account or goal while online → reopen after resync → stays deleted.

---

## 4.4.1.2026.12.10 — Baseline Snapshot

- **[New]** Launched the dedicated `/changelog` page to record every release starting from `4.4.1.2026.12.10`.
- **[New]** Adopted dated version stamps (`MAJOR.MINOR.PATCH.YYYY.MM.DD`) so the exact release date is visible directly in the version number.
- **[Improved]** Established this release as the baseline snapshot; earlier versions from `1.0.0` through the current release are not listed in detail here.

---

## Archive & Detailed Logs

### Sync, Audit & Hardening (`fixes/`)
- [`fixes/00_diagnosis.md`](fixes/00_diagnosis.md) — Root-cause diagnosis for cloud sync gaps and tombstone-based deletion strategy.
- [`fixes/01_issues.md`](fixes/01_issues.md) — Original issue inventory covering sync workers, transport hygiene, deletes, currency, onboarding, and streaks.
- [`fixes/02_fix_log.md`](fixes/02_fix_log.md) — Technical running fix log from F1–F7 through all subsequent batches and features.

### First-Install Crash Fixes (`first_install_crash_fixes/`)
- [`first_install_crash_fixes/00_overview.md`](first_install_crash_fixes/00_overview.md) — Overview of Play Store first-install crash root causes and mitigations.
- [`first_install_crash_fixes/01_datastore_corruption_handler.md`](first_install_crash_fixes/01_datastore_corruption_handler.md) — Preferences corruption handler.
- [`first_install_crash_fixes/02_backup_rules.md`](first_install_crash_fixes/02_backup_rules.md) — Android backup/extraction exclusions.
- [`first_install_crash_fixes/03_room_v21_and_corrupt_db.md`](first_install_crash_fixes/03_room_v21_and_corrupt_db.md) — Room migration chain and corruption-only DB recovery.
- [`first_install_crash_fixes/04_startup_guards_and_sdk_keys.md`](first_install_crash_fixes/04_startup_guards_and_sdk_keys.md) — Guarded startup initialization.
- [`first_install_crash_fixes/05_onboarding_shown_again.md`](first_install_crash_fixes/05_onboarding_shown_again.md) — Onboarding persistence before navigation.

### Dated Feature & Release Logs
- **2026-12-18:** [`2026-12-18_subscriptions_transfer_addtx_streak_startup.md`](2026-12-18_subscriptions_transfer_addtx_streak_startup.md) · [`2026-12-18_revenuecat_sdk_11_10_1.md`](2026-12-18_revenuecat_sdk_11_10_1.md) · [`2026-12-18_revenuecat_sdk_10_25_0.md`](2026-12-18_revenuecat_sdk_10_25_0.md) · [`2026-12-18_revenuecat_paywall_diagnostics.md`](2026-12-18_revenuecat_paywall_diagnostics.md) · [`2026-12-18_revenuecat_dashboard_paywalls.md`](2026-12-18_revenuecat_dashboard_paywalls.md) · [`2026-12-18_financial_rings_widget_light_preview.md`](2026-12-18_financial_rings_widget_light_preview.md) · [`2026-12-18_adaptive_launcher_icons.md`](2026-12-18_adaptive_launcher_icons.md)
- **2026-12-17:** [`2026-12-17_light_widget_tablet_nav_subscriptions_goals.md`](2026-12-17_light_widget_tablet_nav_subscriptions_goals.md) · [`2026-12-17_fcm_push_silent_sync_and_cleanup.md`](2026-12-17_fcm_push_silent_sync_and_cleanup.md)
- **2026-12-16:** [`2026-12-16_zahab_mcp_currency.md`](2026-12-16_zahab_mcp_currency.md) · [`2026-12-16_wealth_market_country_selector.md`](2026-12-16_wealth_market_country_selector.md) · [`2026-12-16_responsive_check_updates_sheet.md`](2026-12-16_responsive_check_updates_sheet.md) · [`2026-12-16_posthog_analytics_and_session_replay.md`](2026-12-16_posthog_analytics_and_session_replay.md) · [`2026-12-16_photo_upload_and_about_licenses_ui.md`](2026-12-16_photo_upload_and_about_licenses_ui.md) · [`2026-12-16_photo_editor_pink_mist_redesign.md`](2026-12-16_photo_editor_pink_mist_redesign.md) · [`2026-12-16_goals_screen_white_background.md`](2026-12-16_goals_screen_white_background.md) · [`2026-12-16_deepseek_chat_clerk_jwt_gateway.md`](2026-12-16_deepseek_chat_clerk_jwt_gateway.md) · [`2026-12-16_country_persistence_currency.md`](2026-12-16_country_persistence_currency.md) · [`2026-12-16_biometric_lock_pink_vault_canvas.md`](2026-12-16_biometric_lock_pink_vault_canvas.md)
- **2026-12-12:** [`2026-12-12_subscription_firecracker_confetti_celebration.md`](2026-12-12_subscription_firecracker_confetti_celebration.md) · [`2026-12-12_onboarding_solutions_reviews_deck.md`](2026-12-12_onboarding_solutions_reviews_deck.md)
- **2026-12-11:** [`2026-12-11_floating_top_bars_and_wow_icon_bleed.md`](2026-12-11_floating_top_bars_and_wow_icon_bleed.md) · [`2026-12-11_app_logos_parallax_wheel_redesign.md`](2026-12-11_app_logos_parallax_wheel_redesign.md) · [`2026-12-11_app_logos_back_button_and_preview_typography.md`](2026-12-11_app_logos_back_button_and_preview_typography.md)
- **2026-12-10:** [`2026-12-10_3d_wheel_scale_and_version_bump.md`](2026-12-10_3d_wheel_scale_and_version_bump.md)
- **2026-12-09:** [`2026-12-09_piggysync_upgrade_and_schema_parity.md`](2026-12-09_piggysync_upgrade_and_schema_parity.md) · [`2026-12-09_drawer_smoothness_and_security_responsive_cards.md`](2026-12-09_drawer_smoothness_and_security_responsive_cards.md)
- **2026-12-08:** [`2026-12-08_deep_audit_fixes_and_velocity_redesign.md`](2026-12-08_deep_audit_fixes_and_velocity_redesign.md)
