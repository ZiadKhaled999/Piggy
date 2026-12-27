# Piggy Ledger Changelog (`piggyapp.top/changelog`)

Format: **`MAJOR.MINOR.PATCH.YYYY.MM.DD`** — strictly tagged with **`[New]`**, **`[Improved]`**, and **`[Fixed]`**, mapped to the real dates of every file inside [`changelog/`](changelog/).

---

## 4.4.7.2026.12.27

- **[New]** Added an intelligent **Add it Now** empty-state CTA in Subscription Search showing the searched platform's logo (via Logo.dev with monogram fallback) and a `+` button that opens the add flow prefilled.
- **[Improved]** Removed the duplicate static close `X` button in the Subscription Search bar, keeping only the active clear `X` while typing (with system Back exiting search).
- **[Improved]** Made all fonts, daily burn and projection pills, scrubber tooltip rows, floating chart labels, and share sheet controls on the **Spending Velocity** (orange chart) screen scale smoothly across narrow and wide screens without clipping or collisions.
- **[Improved]** Streamlined the **Image Editor** top bar into a single seamless row matching the body background with only Close, Aspect Ratio, Undo, and Redo — removing duplicated Straighten, Mirror, Rotate, and Perspective icons.
- **[Fixed]** Removed the milky default haze/blur overlay in the **Image Editor** (main, Straighten, Rotate, and Perspective), upgraded bitmap rendering to `FilterQuality.High`, and kept the circular crop guide off until you explicitly tap **Crop**.
- **[Improved]** Replaced the inline loan/payoff delete strip with a minimalist **Delete Record** bottom sheet matching Goals — featuring a copyable name and type-to-confirm validation before enabling deletion.
- **[Improved]** Truncated long account titles in the **Switch Account** bottom sheet past 20 characters with `...`; tapping a selected long account toggles its full title inline.
- **[Improved]** Compacted the top progress header and removed extra stacked subtitle spacing on both the **Select Category** and **Target Account** steps in Add Transaction so more list items fit on screen.
- **[Fixed]** Replaced raw DNS, network, timeout, SSL, server, storage, and parsing error dumps across sign-in, sign-up, profile, backup, billing, transfers, wealth, subscriptions, logout, and sync with clear, localized user-friendly messages.
- **[Fixed]** Filtered out completed goals from the Home screen **Saving Goals** section so only active, uncompleted goals appear.
- **[Fixed]** Resolved all audited **Add New Account** issues: accurate free-tier account limits (excluding seeded system accounts), Room-first save order with result callback and error handling, preserved Logo.dev URLs (plus safer URL encoding and wallet domains), decimal/Arabic-Indic/overdraft parsing with required credit limit and strict `1..31` due-day validation, clearing stale fields on type switch, single-pass app loading (no per-keystroke rescanning), `rememberSaveable` wizard state, account-scoped custom keywords, wired clear-app action and auto-suggested badge, deduplicated Alex Bank/FAB providers, and `48.dp` touch targets.
- **[Fixed]** Eliminated intermittent **white blank screens** by guarding all back-stack pops (`safePopBackStack()` / `safePopOrGoHome()`), fixing Dashboard tab navigation (removing `inclusive = true`), pre-gating Pro Velocity Chart navigation, adding reactive missing-item fallbacks on Goal, Asset, and Edit Account screens, making Settings mode routing exhaustive, passing only linkable accounts into Add Transaction, and removing the risky bottom-bar `blur(20.dp)` effect.
- **[Improved]** Updated the **Choose Service App** picker to remove the **Suggested** tab and show all launchable phone apps via Play-compliant `MAIN`/`LAUNCHER` package visibility.
- **[Improved]** Redesigned the **SMS vs App Notifications** tracking options step with a minimalist, animated card layout, live notification-access status banner, and `48.dp` touch targets.
- **[Fixed]** Improved **Notification Parser** text extraction (`EXTRA_TEXT_LINES` and `tickerText` fallbacks plus error logging), excluded system accounts from auto-matching, and matched **Account Identifiers** custom keywords canonically across both SMS and Notification parsers.
- **[New]** Added the full GitHub Actions CI test suite (`.github/workflows/test-suit.yml`) with native GitHub notifications and artifacts (`jvm-reports`, `maestro-reports`, `firebase-robo-reports`, and `piggy-ledger-report-md`), a reusable Markdown report generator, three Maestro E2E flows (savings goal, expense entry, and `ar-EG`/`en` locale toggle), and deterministic 500K-case JVM property/fuzz tests covering Egyptian bank/wallet SMS parsing, FX rounding, gold/silver/certificate valuation, loan ledger/amortization invariants, and Arabic-safe decimal parsing.
- **[New]** Added anti-reverse-engineering and anti-tamper protections: `AppIntegrityChecker` wired silently into startup using `PLAY_SIGNING_CERT_SHA256` from `.env`/GitHub Actions (`build-aab.yml`), RevenueCat `EntitlementVerificationMode.INFORMATIONAL` rejecting failed verification signatures, hardened Pro checks (no longer trusting stale/modified local `isPremium` over fresh RevenueCat responses), `AntiTamperAndHardeningTest`, and an automated CI hardening audit (`.github/scripts/check_apk_hardening.py`) outputting `anti-tamper-reports`.

---

## 4.4.7.2026.12.26

- **[Fixed]** Fixed GitHub Actions builds so each completed build now publishes a versioned GitHub Release with the `.aab` file attached (while still keeping the workflow artifact).
- **[Improved]** Temporarily hid the reviews step during onboarding so new users move smoothly from the insight step straight to their personalized roadmap, with progress rings and back navigation adjusted seamlessly.
- **[Improved]** Redesigned the **Security** screen as a smooth vertical expressive carousel featuring atmospheric pink-mist cards, one-shot animated lock/fingerprint/eye emblems, auto-advance progress bars, interactive bottom pagination pills, swipe guidance, and tap-to-focus/configure gestures.
- **[Improved]** Made the **Account Identifiers** search bar placeholder font scale dynamically to the available search bar width so text stays readable on one line across small phones, split-screen windows, and tablets.
- **[Improved]** Changed the inner border on Transfer screen cards to white to match the card background for a cleaner look.
- **[Improved]** Upgraded **Check Updates** in the About screen to compare directly against the live Google Play release, show both Google Play and installed versions, highlight when a newer build is live or already in progress, and report honestly when Google Play cannot be reached instead of claiming you are up to date.
- **[Improved]** Updated app version from `4.4.6.2026.12.10` to `4.4.7.2026.12.26`.
- **[Fixed]** Fixed dated version comparison between `MAJOR.MINOR.PATCH.YYYYMMDD` and `MAJOR.MINOR.PATCH.YYYY.MM.DD` formats so newer Play Store releases are never misread as older.

---

## 4.4.6.2026.12.23

- **[New]** Added a dedicated note editor sheet for goal deposits with a 1,000-character limit, live counter, Clear action, and a full-width Done button.
- **[New]** Added a Changelog row in the About screen right after Privacy Policy and Terms of Service that opens `piggyapp.top/changelog`.
- **[New]** Added an offline price status note in Wealth & Assets indicating when saved online rates are shown or when no offline rates are cached yet.
- **[New]** Added a note on the Language screen explaining that switching languages restarts the app for a clean update.
- **[Improved]** Redesigned the Transfer screen with From/To cards, swap animation, editable cross-currency exchange rate bar (higher-value currency first), Exchange Rate Math sheet, simplified account picker with auto-swap, Cleared toast, and receipt screen with an animated checkmark.
- **[Improved]** Simplified the Licenses screen to show one card per unique license name, linking directly to the official license text without listing underlying services.
- **[Improved]** Animated the Add Note button in the deposit sheet with a green checkmark badge when saved and trimmed long notes to two lines on the confirmation screen.
- **[Improved]** Made paywall subtitles scale smoothly to screen width and wrap cleanly on smaller phones.
- **[Improved]** Clarified data export wording across the paywall and export screen to reflect export only.
- **[Improved]** Removed the search bar from the Wealth & Assets market country picker for a cleaner list.
- **[Fixed]** Stopped goal reminder notifications from firing when a goal is completed, deleted, or has less than `0.01` remaining.
- **[Fixed]** Ensured changing the app language saves reliably and restarts the app immediately so every screen updates cleanly.
- **[Fixed]** Removed hardcoded fallback commodity prices so offline mode only displays real prices saved while online.

---

## 4.4.6.2026.12.22

- **[New]** Added validation for custom subscription trial periods (1–3,650 days) and full quarterly subscription support.
- **[New]** Stored country and currency alongside cached live market rates instead of defaulting to EGP when offline.
- **[Improved]** Made screen, top-bar, empty-state, and bottom-sheet titles scale smoothly to screen width and tighten gently for longer translated titles across phones and tablets.
- **[Improved]** Made the photo editor smoother with a static background, hardware-accelerated transforms, instant pinch-to-zoom, uninterrupted crop/perspective/straighten gestures, and background undo/redo processing.
- **[Improved]** Hardened backup export and import to preserve exact IDs and timestamps, warn on older lossy files, guard exports against spreadsheet formula injection, and restore atomically.
- **[Improved]** Made transfers, asset buys/sells, loans, deposits, subscription payments, and pending transaction approvals execute atomically with balance validation.
- **[Improved]** Enforced Privacy Mode masking across Home Screen summary and goal widgets, lock-screen notifications, and session replays while keeping public market prices visible.
- **[Improved]** Normalized mixed-currency totals in Accounts and Financial Rings widgets, matched summary currency symbols to active account filters, and scaled Spending Velocity budget pace lines accurately across Week, Month, and Year.
- **[Improved]** Organized changelog and crash-fix notes under `/changelog/` and removed unused leftover project files.
- **[Fixed]** Closed App Lock bypasses on backgrounding or rolling the device clock backward, prevented duplicate biometric prompts, and restricted the Disable App Lock button to cases with no enrolled screen lock.
- **[Fixed]** Prevented older sync acknowledgments from overwriting newer local edits, held sync checkpoints until incoming data is saved, kept failed server records marked instead of dropping them, and cleared old rejection notices after editing a record.
- **[Fixed]** Fixed quarterly subscription billing math, calendar-month projections, withdrawal notification titles, duplicate sign-in/sign-up/payment taps, reminder slot collisions, and credit card balance resets on non-limit edits.
- **[Fixed]** Improved English and Arabic OTP SMS filtering and ignored ongoing or group-summary notifications so codes and noise are not logged as transactions.
- **[Fixed]** Resolved build issues affecting portfolio snapshots, account screens, unavailable wealth labels, localized invalid-amount errors, and duplicate Spending Velocity chart identifiers.
- **[Fixed]** Resolved database upgrade crashes with orphaned postings, backed up corrupt files separately during recovery, fixed account-deletion crashes with linked subscriptions, and stopped missing exchange rates from silently defaulting to 1:1.

---

## 4.4.6.2026.12.18

- **[New]** Added adaptive launcher icon layers for all six dynamic app logos and the default icon so every logo fills shaped home-screen masks cleanly.
- **[New]** Added support for remotely managed paywalls and experiments with automatic offline fallback to the built-in paywall.
- **[Improved]** Updated the Financial Pulse Rings widget preview to match the light theme, darkened unfilled ring tracks for readability, and hid `0%` labels when no metric data is recorded yet.
- **[Improved]** Cleaned up subscription amounts to hide trailing `.00`, switched month labels to short abbreviations (e.g., `15 Dec`), and removed hardcoded currency labels from monthly expense totals.
- **[Improved]** Replaced the Transfer screen top bar with a clean floating circular back button.
- **[Improved]** Simplified the Expense & Income header to a single back button, improved step spacing, fixed the transfer-fee checkbox label, and refined Egyptian Arabic phrasing.
- **[Improved]** Optimized app launch and first-frame loading by moving heavy initialization work off the main thread.
- **[Improved]** Upgraded subscription billing support and improved paywall fallback diagnostics.
- **[Fixed]** Fixed home-screen streak counts staying out of sync after actions, cloud sync updates, or rebuilds.

---

## 4.4.6.2026.12.17

- **[New]** Added instant push notifications and silent background sync for announcements, app updates, and direct messages, plus an on-demand notifications inbox with deep-link routing.
- **[New]** Added a compact floating navigation bar layout for tablets that anchors comfortably without stretching across wide screens.
- **[Improved]** Converted the Financial Rings widget to a crisp light theme with dark slate text, soft tracks, and refined borders.
- **[Improved]** Replaced emoji toggle icons on Subscriptions with vector icons and added responsive font scaling to Subscriptions, Loans, and Goal Detail tabs.
- **[Improved]** Connected Dashboard savings goal cards directly to their individual goal detail screens.
- **[Improved]** Removed the retired streak widget, legacy polling worker, and unused remote configuration files.
- **[Fixed]** Improved push registration reliability across cold starts, sign-ins, reconnects, and resume refreshes.

---

## 4.4.6.2026.12.16

- **[New]** Added a market country selector pill in Wealth & Assets supporting 20 countries (18 Arab/MENA countries, USA, and UK) with saved country persistence and dynamic currency symbols.
- **[New]** Added an animated Pink Safe Vault graphic to the biometric lock screen.
- **[New]** Added privacy-first analytics, funnel tracking, and session replay with masking for sensitive financial screens.
- **[Improved]** Rebuilt the profile photo editor with a light Pink Mist design, bottom-sheet menus, and multi-touch gestures.
- **[Improved]** Aligned the My Goals screen and Habit Hive canvas to a pure white background matching the rest of the app.
- **[Improved]** Replaced solid top bars on About and Open Source Licenses with a floating circular back button.
- **[Improved]** Made title and subtitle sizing responsive in the Check Updates bottom sheet.
- **[Improved]** Connected live gold and silver market rate fetching across all supported countries.
- **[Improved]** Upgraded AI chat to use authenticated gateway requests with automatic token refresh.
- **[Fixed]** Fixed a photo editor issue that blocked loading and uploading images across formats and extensions.

---

## 4.4.6.2026.12.12

- **[New]** Added an interactive solutions review deck inside onboarding to highlight user feedback before the final steps.
- **[New]** Added a one-time firecracker launch and confetti celebration overlay after completing a new subscription.

---

## 4.4.6.2026.12.11

- **[New]** Redesigned the App Logos screen with an interactive parallax wheel and live phone preview featuring Piggy Ledger’s real logo icons.
- **[Improved]** Added a persistent back button on the App Logos wheel screen and refined preview subtitle placement, weight, and contrast.
- **[Improved]** Replaced solid white top bars on Subscriptions and Wealth & Assets with floating circular back and privacy toggle controls.
- **[Improved]** Scaled the home-screen app icon preview to fill the frame edge-to-edge.

---

## 4.4.6.2026.12.10

- **[Improved]** Scaled up the interactive 3D cylindrical feature wheel on the welcome showcase screen for stronger visual presence on standard and compact devices.
- **[Improved]** Updated app version from `4.4.5.2026.12.10` to `4.4.6.2026.12.10`.

---

## 4.4.1.2026.12.10

- **[New]** Launched the dedicated `/changelog` page to record every release starting from `4.4.1.2026.12.10`.
- **[New]** Adopted dated version stamps (`MAJOR.MINOR.PATCH.YYYY.MM.DD`) so the exact release date is visible directly in the version number.
- **[Improved]** Established this release as the baseline snapshot; earlier versions from `1.0.0` through the current release are not listed in detail here.
