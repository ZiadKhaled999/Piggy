# Piggy Ledger — Changelog Folder Index & Test Guide

> **Public `/changelog` file:** See [`../CHANGELOG.md`](../CHANGELOG.md) for the clean public release notes published to `piggyapp.top/changelog`. This folder stores one detailed file per fix/feature plus manual test checklists.

Every entry uses three tags: **`[New]`**, **`[Improved]`**, and **`[Fixed]`**.

---

## 4.4.25.2027.01.02

- **[New]** Added a minimalist circular **Invited Friends** button next to the ticket **Gift** button inside `GiftPiggyCard` with RTL mirroring and accessible `48.dp` touch targets.
- **[New]** Added the minimalist, responsive, online-only **Invited Friends** screen (`InvitedUsersScreen`) showing invited users' names, profile pictures (initials fallback), loading shimmer, empty state, offline state, signed-out state, and error state.
- **[New]** Added `ApiClient.fetchInvitedUsers` (`GET /api/referrals/invited`) with `InvitedUserDto` / `InvitedUsersResponse` models and EN/AR strings.
- **[Improved]** Wired the signed-in user's cached/live `referral_code` directly into the **Gift Piggy** card's share link (`?referrer=utm_source%3Dinvite%26ref%3D<CODE>`), scoped per Clerk `userId` with clean fallback to the plain Play Store link.

### Edge cases to test
- Open **About → Gift Piggy**, drop the lid, and verify both buttons align cleanly on `320dp` phones in EN and AR; check empty, offline, signed-out, and populated states in **Invited Friends**.

See [`2027-01-02_gift_piggy_invited_friends_screen.md`](2027-01-02_gift_piggy_invited_friends_screen.md) for full details.

---

## 4.4.24.2027.01.02

- **[Improved]** Sculpted precision multi-layered enamel **Achievement Badge Medallions** (12-point flame rosettes with engraved day pills, hexagonal crests, heraldic shields, milled-edge coins, specular sheen, and monochrome locked states).
- **[Improved]** Refined the **Achievements** screen and **Streaks | Achievements** tab bar for a cleaner minimalist layout and responsive sizing down to `320dp` and high OS `fontScale`.
- **[New]** Added **Google Play Install Referrer** (`2.2`) one-time capture, Crockford/Base32 referral code parsing/generation, share-link builder, and deferred Clerk-authenticated claiming (`POST /api/referrals/claim`).
- **[New]** Added ready-to-apply Postgres schema, RLS policies, and atomic `claim_referral` RPC in `docs/referrals_schema.sql`.

### Edge cases to test
- Check **Achievements** at `320dp` width and large font scale; test organic installs, URL-encoded Play referrer strings, invalid codes containing `0/O/1/I`, pre-auth signup deferral, and `endConnection()` cleanup.

See [`2027-01-02_achievements_badges_polish_and_install_referrer.md`](2027-01-02_achievements_badges_polish_and_install_referrer.md) for full details.

---

## 4.4.23.2027.01.02

- **[New]** Added a **zero-Neon-schema** derived **Achievements & Badges** system (5/10/15/30/50-day streaks, goals, 2 goals in 5 days, payoffs, accounts, and finance-tailored spending target) with instant unlock bottom sheets.
- **[Improved]** Renamed the Streak screen header to **Streaks** and added a minimalist **Streaks | Achievements** tab switcher with category filters and responsive badge grid.
- **[New]** Replaced silent daily streak updates (and the Day-1 bottom sheet) with an adorable full-screen **Streak Celebration** featuring the animated flame, 3D numeral, 7-day momentum strip, and full-width black **Next** button.

### Edge cases to test
- Trigger a new streak day and a new badge unlock (e.g., 2nd account, 2nd payoff, 2 goals in 5 days): confirm the streak celebration opens first and tapping **Next** returns cleanly while queueing any unlocked badge sheet.

See [`2027-01-02_achievements_badges_and_fullscreen_streak.md`](2027-01-02_achievements_badges_and_fullscreen_streak.md) for full details.

---

## 4.4.22.2027.01.01

- **[Improved]** Restored a sleek obsidian-black **Drawer** backdrop (`#090A0F` → `#13151E`) with translucent dark glass grouped cards, crisp white text, and rose **Sign Out** button while preserving compact small-screen drawer sizing.

### Edge cases to test
- Open the side drawer in EN and AR across standard and compact viewports: confirm high-contrast white labels on dark glass cards and clean shadow separation behind the scaled dashboard screen.

See [`2027-01-01_drawer_black_theme_restored.md`](2027-01-01_drawer_black_theme_restored.md) for full details.

---

## 4.4.21.2027.01.01

- **[Improved]** Gave the **Drawer** backdrop a soft, RTL-aware pink mist over a warm off-white base and added crisp neutral gray outlines (`SlateSubtle`) around the drawer group cards, profile avatar, and the scaled dashboard card edge.

### Edge cases to test
- Open the side drawer in EN and AR: confirm the soft pink mist is clearly visible across the drawer without hurting card readability, and both the drawer card borders and the scaled screen border appear in crisp gray.

See [`2027-01-01_drawer_pink_mist_and_gray_borders.md`](2027-01-01_drawer_pink_mist_and_gray_borders.md) for full details.

---

## 4.4.20.2027.01.01

- **[Improved]** Removed the hero subtitle on the **Auth Welcome** screen (`AuthWelcomeShowcase`) and reduced the height of the lower white section so more of the pink aurora remains visible.

### Edge cases to test
- Open the Auth welcome screen on standard and compact (`320dp × 580dp`) phones in EN/AR to confirm no subtitle appears and the lower white area cleanly frames the hero title and **Get Started** button.

See [`2027-01-01_auth_welcome_compact_white_section.md`](2027-01-01_auth_welcome_compact_white_section.md) for full details.

---

## 4.4.19.2027.01.01

- **[Improved]** Restyled the **Drawer** backdrop to warm off-white (`#F8F7F3` → `#F0EEE8`) with pure-white grouped cards, dark slate text, soft rose **Sign Out** button, and GPU shadow separation behind the scaled screen.
- **[Improved]** Made **FloatingNavBar** fonts, icons, capsule radii, and paddings adapt fluidly on smaller devices (`320–365dp`, short `< 640dp` heights, and large system font scales) without clipping.

### Edge cases to test
- Open the drawer and verify off-white surface contrast, readable dark text, and smooth GPU shadow under the scaled main screen.
- Tap every tab (**Home**, **Goals**, **Loans**, **Banks**, **Insights**, **AI**) on narrow/short devices in EN/AR to confirm clean sizing and zero truncation.

See [`2027-01-01_off_white_drawer_and_responsive_navbar.md`](2027-01-01_off_white_drawer_and_responsive_navbar.md) for full details.

---

## 4.4.18.2027.01.01

- **[Improved]** Updated **Today** cells in the **Streak** calendar to use a dashed orange circle matching the legend, changed the **Upcoming** footer dot to a solid gray border only, and made the footer row responsive for smaller screens.
- **[Improved]** Updated the **Goals Hive** layout so uncompleted goals always appear first in the primary columns while completed target goals cluster contiguously next to each other on the right.

### Edge cases to test
- **Today** cell shows a dashed orange ring when unlogged and matches the legend icon.
- **Upcoming** dot shows a solid gray border only with no clipping on narrow screens (EN/AR).
- Mixed active and completed goals keep active goals first and group all completed goals together in one adjacent cluster.

See [`2027-01-01_streak_today_ring_and_hive_completed_grouping.md`](2027-01-01_streak_today_ring_and_hive_completed_grouping.md) for full details.

---

## 4.4.17.2027.01.01

- **[New]** Added privacy-safe PostHog telemetry (`notification_sent`, `notification_tapped`, `notification_dismissed`, `notification_converted`, `notification_permission_changed`) for local reminders, FCM pushes, and in-app inbox opens via `NotificationAnalytics` and `NotificationDismissReceiver` — zero changes to scheduling, channels, cooldowns, eligibility, or copy.
- **[Improved]** Refreshed the **Streak / Achievements** screen to fit on one viewport without scrolling, removed the `"A week of wins!"` subtitle and extra fire emoji, and arranged **Missed / Frozen / Active** across row 1 with **Longest** full-width below.
- **[New]** Added the bottom calendar dot legend (**Completed**, dashed-ring **Today**, **Upcoming**) beneath a hairline divider inside the calendar card (English & Arabic).
- **[Improved]** Anchored streak calendar missed-day calculations to the user's server-side Clerk `createdAt` sign-up date so days prior to joining show as normal days.

### Edge cases to test
- Push tap, swipe dismiss, and in-app inbox open emit `notification_tapped` / `notification_dismissed` with the right `source` and `open_surface`.
- Logging an entry or paying a loan/subscription within 2 hours emits `notification_converted` once (`tap` or `2h_window`).
- Streak calendar fits on one screen without scrolling and never marks pre-signup days as missed.

See [`2027-01-01_notif_posthog_telemetry_and_streak_screen.md`](2027-01-01_notif_posthog_telemetry_and_streak_screen.md) for full details.

---

## 4.4.16.2027.01.01

- **[Improved]** Collapsed the `18:00`, `19:00`, and `20:00` reminders into one priority-gated `20:00` **Evening Check-In** dispatcher (at most one notification per day: deadline → streak → goal → motivation) and added a **7-day inactivity pause** that keeps loan and subscription alerts active.
- **[Improved]** Switched streak warnings (`1001`) to fire **before** your streak breaks (`currentStreak >= 2`, not logged today), with one calm **"Start fresh"** nudge after 2–6 missed days.
- **[Improved]** Split **Subscriptions & Trials** into its own high-importance channel, lowered **Daily Reminders** and **Daily Motivation** to `DEFAULT`, and silenced **Account Status** sign-in/sign-out alerts (`LOW`).
- **[New]** Added a **14-day phrase recency cooldown** on motivation quotes and **2-hour conversion attribution** (`notif_type` + `phrase_index`) on notification sends, opens, and logged actions.

### Edge cases to test
- Active streak >= 2 with no entry today triggers one pre-break streak warning at 20:00 with no duplicate goal/motivation push.
- Inactive 7+ days triggers one calm pause notice while overdue loans and due/trial subscriptions still alert.
- Android Notification Settings shows separate **Subscriptions & Trials**, **Daily Reminders**, **Daily Motivation**, and **Account Status** channels.

See [`2027-01-01_notification_gating_channels_cooldowns.md`](2027-01-01_notification_gating_channels_cooldowns.md) for full details.

---

## 4.4.15.2027.01.01

- **[Improved]** Aligned the **"New Goal"** heading next to the back chevron button with the subtitle directly beneath it on the **New Goal** screen.
- **[Improved]** Switched the bottom **FloatingNavBar** to a light frosted translucent cool-blue glass capsule with dark icons and a crisp edge border so it contrasts cleanly against light app backgrounds.

### Edge cases to test
- Open **Goals → Add goal** in English and Arabic (RTL) to confirm header/chevron alignment.
- Scroll light screens behind the bottom navigation bar to confirm the frosted blue-tinted translucent pill and dark icons remain sharp and distinct.

See [`2027-01-01_new_goal_header_and_light_navbar.md`](2027-01-01_new_goal_header_and_light_navbar.md) for full details.

---

## 4.4.14.2027.01.01

- **[New]** Redesigned the **New Goal** screen to match the minimalist design with a subtle coral ambient glow, sliding **Target Goal / Open Savings** pill toggle, soft-focus inputs, quick preset chips (`Emergency`, `Travel`, `New Home`, `Car`), collapsing target amount field, **Flexible Saving** card, and bottom-pinned **Let’s Get Saving!** CTA.

### Edge cases to test
- Open **Goals → Add goal** and switch between **Target Goal** and **Open Savings** to verify smooth animations.
- Tap preset chips, test validation on empty/invalid inputs, and verify keyboard/RTL responsiveness.

See [`2027-01-01_new_goal_minimalist_redesign.md`](2027-01-01_new_goal_minimalist_redesign.md) for full details.

---

## 4.4.13.2027.01.01

- **[Improved]** Replaced **Pause** and **Cancel & Archive** on **Subscription Details** with **Archive** (or **Reactivate** when archived) and **Delete**.
- **[New]** Wired **Delete** on **Subscription Details** and subscription options to open a minimalist **Delete Subscription** bottom sheet matching the Delete Goal sheet, requiring the user to type the subscription name to confirm deletion.
- **[Improved]** Removed the **Pause** option from the subscription options sheet and hid the **Paused** tab when empty.

### Edge cases to test
- Open **Subscription Details** for an active plan and verify **Archive** and **Delete** appear instead of Pause.
- Archive a plan, open it from **Archived**, and confirm **Reactivate** restores it to **Active**.
- Tap **Delete**, type a mismatched name vs. the exact subscription name (or copy it), and verify confirmation deletes the subscription permanently.

See [`2027-01-01_subscriptions_archive_delete_flow.md`](2027-01-01_subscriptions_archive_delete_flow.md) for full details.

---

## 4.4.12.2027.01.01

- **[Fixed]** Restored word spaces and added balanced padding on both edges of the bold brand word (**"Piggy"** / **"بيجي"**) on the **Gift Piggy** card in the **About** screen across LTR and RTL layouts.

### Edge cases to test
- Open **About → Gift Piggy** in both English and Arabic to confirm the bold word sits cleanly separated from surrounding text without touching the pink bow.

See [`2027-01-01_gift_piggy_bold_word_spacing.md`](2027-01-01_gift_piggy_bold_word_spacing.md) for full details.

---

## 4.4.11.2027.01.01

- **[Fixed]** Removed the duplicate dark CTA button from the **Goals** empty state since the static pink **Add goal** button is always displayed.
- **[New]** Cloned the new fintech light **Add Transaction (Step 1)** screen with centered 5-dot header, sliding Expense/Income pill, animated hero amount with blinking caret and muted currency code, Compact/Exact & Asc/Desc rounding pills (`>= 1,000`), quick chips, borderless numpad (long-press backspace to clear), and high-contrast pill CTA — with zero demo toast alerts.
- **[Improved]** Removed the pull-down AI reveal gesture and placed the **AI** icon directly inside the full-width bottom navigation bar alongside the other 5 icons, tuned responsively for tiny phones through tablets in English and Arabic.

### Edge cases to test
- Open **Goals** with zero goals to verify only the single bottom pink **Add goal** button appears.
- Open **Add Transaction** from Banks and test Expense/Income switching, large numbers (`>= 1,000`, `1,000,000+`), Compact/Exact toggle, Asc/Desc rounding, quick chips, and long-press clear.
- Check the 6-icon bottom navbar in English and Arabic on tiny, standard, and tablet widths and tap **AI** to confirm navigation.

See [`2027-01-01_tx_step1_redesign_ai_navbar_goals_empty.md`](2027-01-01_tx_step1_redesign_ai_navbar_goals_empty.md) for full details.

---

## 4.4.10.2027.01.01

- **[Improved]** Removed all section titles from the menu drawer cards, made **Piggy Ledger Pro** match every other row with no pink highlight or dot, and tuned drawer sizing for all screen sizes.
- **[Improved]** Removed the AI button from the bottom navigation bar, gave the bar full screen width, and tuned responsive sizing for tiny phones, standard phones, tablets, and RTL/LTR.
- **[Fixed]** Rebuilt **Pull-Down AI Reveal** so Home slides completely off-screen when opened (keeping the entire AI chat & input bar unobstructed), added damped 1:1 finger tracking, native `CONFIRM` haptics at the 2/3 threshold, and replaced the floating pill with a minimalist circular progress ring in the gap above Home.
- **[Fixed]** Localized **Gift Piggy** card text into English and Arabic with full RTL mirroring, and made the **Gift** button open the native Android share sheet directly without copying or switching to `"Shared"`.
- **[Improved]** Updated the **"Nice accomplishment"** bottom sheet to use the **Check Updates** checkmark artwork paired with a light, rocket-free confetti burst on open.

### Edge cases to test
- Open the menu drawer in English and Arabic on compact phones and tablets to confirm titleless cards and uniform **Piggy Ledger Pro** styling.
- Switch tabs across tiny and wide screens to verify the full-width AI-free navbar expands labels smoothly without clipping.
- Pull down on Home past 2/3 of the top section to verify crisp haptics, unobstructed AI chat input/send, and smooth dismissal back to Home.
- Open **About → Gift Piggy** in English and Arabic, unwrap it, and tap **Gift** to confirm direct native sharing with no `"Shared"` state.
- Complete a goal or loan payoff to verify the Check Updates checkmark image and light confetti burst fire cleanly.

See [`2027-01-01_polish_drawer_navbar_ai_pull_gift_accomplishment.md`](2027-01-01_polish_drawer_navbar_ai_pull_gift_accomplishment.md) for full details.

---

## 4.4.9.2027.01.01

- **[Improved]** Made the bottom navigation bar span full screen width and animate the active tab label smoothly out from the side (`Home` / `رئيسي`, `Goals`, `Loans`, `Banks`, `Insights`).
- **[New]** Enabled the **no-zero streak** rule (always starts at `1`) and added a minimalist first-sign-up streak welcome bottom sheet with the Lottie flame next to a matching `#FF3C00` bold 3D numeral `1`.
- **[New]** Added a minimalist **"Nice accomplishment"** bottom sheet whenever you complete a goal or pay off a loan, taking you to the **Rate App** screen when tapping **Next**.
- **[New]** Added the **Pull-Down AI Reveal** gesture on the Home screen: pull down at least **two-thirds** of the top section to smoothly scale/round Home downward and reveal the AI screen; shorter pulls dismiss automatically.
- **[New]** Added an exact interactive clone of the **Gift Piggy** card on the **About** screen right before **Icons by Icons8**, with a gravity-dropping lid and ticket-style **Gift** share button.
- **[Improved]** Removed the **Icons by Icons8** subtitle and the bottom **Icons by Icons8** footer text on the **About** screen.

### Edge cases to test
- Switch tabs in English and Arabic on compact screens to verify smooth expanding navbar labels with zero overlap.
- Complete sign-up to verify the Day `1` streak welcome bottom sheet appears once.
- Complete a goal and pay off a loan to verify **"Nice accomplishment"** routes to the Rate App screen.
- Test pulling down less than and more than 2/3 of the Home top section, plus pulling while the side drawer is open or Home is scrolled down.
- Tap the **Gift Piggy** card on **About** and tap the revealed **Gift** button to confirm both sharing and clipboard copy work.

See [`2027-01-01_navbar_streak_accomplishment_ai_pull_gift.md`](2027-01-01_navbar_streak_accomplishment_ai_pull_gift.md) for full details.

---

## 4.4.8.2027.01.01

- **[Improved]** Made the Home screen greeting adapt to your local time (**Good morning**, **Good afternoon**, **Good evening**, **Good night**, **Peaceful night**) in both English and Arabic, refreshing automatically on app resume and minute boundaries.
- **[Improved]** Grouped related menu drawer items into soft, minimalist frosted-glass cards (**Activity**, **Preferences**, a subtly highlighted **Piggy Ledger Pro** card, and **More**) with hairline dividers, ripple feedback, and comfortable `48.dp` touch targets.

### Edge cases to test
- Change the device time across morning/afternoon/evening/night boundaries and resume the app to verify the Home greeting updates in English and Arabic.
- Open the menu drawer in English (LTR) and Arabic (RTL) on compact phones to verify card spacing, scrolling, Pending Transactions badge alignment, and navigation.

See [`2027-01-01_home_greeting_and_drawer_cards.md`](2027-01-01_home_greeting_and_drawer_cards.md) for full details.

---

## 4.4.7.2027.01.01

- **[Fixed]** Deeply fixed the false **"Sign In Required"** / **"سجّل دخول الأول"** error on the AI screen for signed-in users by waiting for Clerk session hydration on cold start/resume, extracting real token-fetch errors, adding a transient refresh retry, and separating network/session-verification issues from genuine sign-outs.
- **[New]** Added a dedicated full-screen **Choose card style** screen featuring a portrait mesh-gradient carousel of all your wallets, ring-selected color swatches, an expandable custom HSV color picker, per-card staged edits, and a full-width black pill **Save style** button.
- **[Improved]** Wired the Home card brush button directly to the new **Choose card style** screen instead of opening the bottom sheet (keeping background texture/contrast options deferred for later).
- **[Improved]** Redesigned empty states across Goals, Accounts, Home Goals banner, Loans, Wealth, Subscriptions, All Transactions, Pending Transactions, Notifications, and Goal Details with calm, minimalist breathing orbital emblems and encouraging copy in English and Arabic.

### Edge cases to test
- Open AI Chat right after cold start while signed in (and also try offline) to confirm it no longer flashes a false "Sign In Required" prompt.
- Tap the brush icon on a Home card, swipe between all wallets, edit multiple card colors (including the custom color picker), and tap **Save style** to verify all changes apply.
- Review empty states in both English and Arabic on compact screens.

See [`2027-01-01_ai_auth_card_style_empty_states.md`](2027-01-01_ai_auth_card_style_empty_states.md) for full details.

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
