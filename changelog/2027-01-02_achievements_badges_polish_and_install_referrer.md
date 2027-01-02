# 2027-01-02 — Achievements Precision Polish & Play Install Referrer

**Version:** `4.4.24.2027.01.02`

## Summary

- **[Improved]** Upgraded achievement badges in `AchievementBadgeMedallion.kt` to precision multi-layered metallic enamel medallions (12-point beveled flame rosette with engraved day pill, hexagonal target/sprint crests, heraldic laurel shields, milled-edge bank coins, specular glass sheen, and brushed-slate locked states).
- **[Improved]** Refined `AchievementsTabContent.kt` and the `Streaks | Achievements` tab switcher in `StreakAchievementsScreen.kt` for a cleaner minimalist aesthetic (flat pure-white cards, hairline borders, quiet progress indicators) and responsive scaling down to `320dp` and high OS `fontScale`.
- **[New]** Integrated **Google Play Install Referrer** (`com.android.installreferrer:installreferrer:2.2`) via `InstallReferrerManager` with one-time capture, Crockford/Base32 code validation (skipping `0/O/1/I`), share-link builder, deferred Clerk-authenticated claiming (`POST /api/referrals/claim`), and safe connection cleanup (`endConnection()`).
- **[New]** Added ready-to-apply PostgreSQL schema, Row Level Security policies, and atomic `claim_referral` RPC in `docs/referrals_schema.sql`.

## Verification Checklist

- Open **Streaks → Achievements** on a compact `320dp` viewport and with large system font scale: confirm the tab bar, summary card, filter chips, and 2-column badge grid render cleanly with no clipping or wrapping.
- Inspect unlocked vs. locked badges across Streaks, Goals, Payoffs, and Banks/Budget categories: confirm distinct sculpted crests, crisp enamel shine, and readable day pills (`5`, `10`, `15`, `30`, `50`).
- Apply `docs/referrals_schema.sql` to Postgres and wire `POST /api/referrals/claim` on the Neon API before rolling out invite links.
- Verify organic installs, encoded Play referrer links (`utm_source%3Dinvite%26ref%3DZY7K9P`), pre-auth deferred claiming, and transient error retry.
