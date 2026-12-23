# Piggy Ledger Changelog (`piggyapp.top/changelog`)

Format: **`MAJOR.MINOR.PATCH.YYYY.MM.DD`** — strictly tagged with **`[New]`**, **`[Improved]`**, and **`[Fixed]`**.
Detailed per-fix technical logs live separately inside the [`changelog/`](changelog/) folder.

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

- **[Improved]** Made screen, top-bar, empty-state, and bottom-sheet titles scale smoothly to screen width and tighten gently for longer translated titles across phones and tablets.
- **[Improved]** Made the photo editor noticeably smoother with a static background, hardware-accelerated transforms, instant pinch-to-zoom, uninterrupted crop/perspective/straighten gestures, and background undo/redo processing.
- **[Improved]** Standardized session replay privacy masking so personal balances, account names, keywords, inputs, and chat text stay hidden while public market prices stay visible.
- **[Improved]** Organized changelog and crash-fix notes under `/changelog/` and removed unused leftover project files.
- **[Fixed]** Resolved build issues affecting portfolio snapshots, account screens, unavailable wealth labels, and localized invalid-amount errors.
- **[Fixed]** Cleared old sync rejection notices properly after editing a previously rejected record.
- **[Fixed]** Fixed duplicate chart element identifiers on the Spending Velocity screen.

---

## 4.4.6.2026.12.19 — Audit & Reliability Hardening

- **[New]** Added validation for custom subscription trial periods (1–3,650 days) and full quarterly subscription support.
- **[New]** Stored country and currency alongside cached live market rates instead of defaulting to EGP when offline.
- **[Improved]** Hardened backup export and import to preserve exact IDs and timestamps, warn on older lossy files, guard exports against spreadsheet formula injection, and restore inside a single all-or-nothing transaction.
- **[Improved]** Made transfers, asset buys/sells, loans, deposits, subscription payments, and pending transaction approvals execute atomically with balance validation.
- **[Improved]** Enforced Privacy Mode masking across Home Screen summary and goal widgets, hid sensitive content in lock-screen notifications, scrubbed private details from logs, and hardened web/deep links.
- **[Improved]** Normalized mixed-currency totals in Accounts and Financial Rings widgets, matched summary currency symbols to active account filters, and scaled Spending Velocity budget pace lines accurately across Week, Month, and Year.
- **[Fixed]** Closed App Lock bypasses when backgrounding while locked or rolling the device clock backward, prevented duplicate biometric prompts, failed closed when authentication is unavailable, and restricted the Disable App Lock button to cases with no enrolled screen lock.
- **[Fixed]** Prevented older sync acknowledgments from overwriting newer local edits, held sync checkpoints until incoming data is saved, kept failed server records marked instead of dropping them, blocked stale background writes after logout, and stopped bad responses from triggering needless full resyncs.
- **[Fixed]** Fixed quarterly subscription billing math, calendar-month projections, withdrawal notification titles, duplicate sign-in/sign-up/payment taps, reminder slot collisions, and credit card balance resets when editing non-limit fields.
- **[Fixed]** Improved English and Arabic OTP SMS filtering and ignored ongoing or group-summary notifications so codes and noise are not logged as transactions.
- **[Fixed]** Resolved upgrade crashes with orphaned postings, switched corrupt database recovery to back up bad files separately, fixed crashes when deleting accounts linked to subscriptions, and prevented missing exchange rates from silently defaulting to 1:1.

---

## 4.4.1.2026.12.10

- **[New]** Launched the dedicated `/changelog` page to record every release starting from `4.4.1.2026.12.10`.
- **[New]** Adopted dated version stamps (`MAJOR.MINOR.PATCH.YYYY.MM.DD`) so the exact release date is visible directly in the version number.
- **[Improved]** Established this release as the baseline snapshot; earlier versions from `1.0.0` through the current release are not listed in detail here.
