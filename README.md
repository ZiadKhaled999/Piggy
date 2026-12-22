# Piggy Ledger

**Piggy Ledger** (`com.oryno.piggy_ledger`) is an offline-first, multi-currency personal finance app for Android built with Kotlin and Jetpack Compose (Material 3). It brings together accounts, spending analytics, savings goals, loans, subscriptions, precious-metal wealth tracking, automated SMS/notification transaction ingestion, AI financial coaching, biometric app lock, cloud sync, and home-screen widgets—localized in English, Arabic, and Egyptian Arabic (`en`, `ar`, `ar-rEG`).

---

## Features

- **Multi-Currency Accounts & Ledger**: Track cash, bank, wallet, and credit-card accounts with ISO currency normalization, transfer validation, and credit-card balance preservation.
- **Spending Velocity & Analytics**: Interactive spending velocity charts, scaled budget pace benchmarks, category breakdowns, and shareable insights.
- **Savings Goals & Habit Hive**: Progress tracking, deposits with commit-once latches, deadlines, and streak/achievement milestones.
- **Loans & Orbital Carousel**: Track money owed and borrowed with atomic account effects, contact linking, and quick settlements.
- **Subscriptions & Physics Bubbles**: Interactive 2D physics bubble dashboard, card list, monthly calendar projection, free-trial tracking, `QUARTERLY` billing support, collision-free reminders, and auto-debit locking.
- **Wealth & Live Precious Metals**: Track Gold, Silver, and Fixed Deposit Certificates with persisted currency/country market rates via HTTPS `ZahabClient`, plus graceful unavailable fallbacks.
- **SMS & Notification Auto-Ingestion**: Automatic transaction detection from bank SMS and app notifications with Arabic/English OTP filtering, PII log scrubbing, and atomic pending-transaction claims.
- **AI Financial Assistant**: Context-aware financial Q&A and spending summaries backed by an authenticated JWT gateway.
- **Security & Privacy Mode**: Fail-closed biometric/device-credential lock with clock-rollback protection, restricted recovery (`BIOMETRIC_ERROR_NONE_ENROLLED`), `FLAG_SECURE` screenshot blocking, global `"••••"` Privacy Mode masking (including home-screen widgets), and granular PostHog Session Replay masking.
- **Sync, Backup & Export**: Tombstone-based cloud sync (`is_deleted`) with timestamp-guarded push acks, rejection quarantine diagnostics (`sync_rejections`), atomic `@Transaction` backup restore, and filtered JSON/CSV/Excel exports with round-trip ID/epoch metadata.
- **Pro Subscriptions & Widgets**: RevenueCat paywalls, FCM silent sync, and home-screen widgets (`SummaryWidgetProvider`, `GoalsWidgetProvider`, Financial Rings) respecting Privacy Mode.

---

## Tech Stack

| Layer | Technologies |
|---|---|
| **Language & Build** | Kotlin, Gradle 9.3.1 (Kotlin DSL), JDK 17 (`minSdk 24`, `targetSdk 36`, `compileSdk 36`) |
| **UI & Charts** | Jetpack Compose, Material Design 3, Vico / custom Canvas charts, Coil, Lottie |
| **Architecture & State** | MVVM, Coroutines & Flow, Navigation Compose, Constructor Injection |
| **Local Persistence** | Room Database **v30** (`MIGRATION_1_2` … `MIGRATION_29_30`, `exportSchema = true`, corruption quarantine recovery), DataStore (`ReplaceFileCorruptionHandler` + `safeData`) |
| **Background & Networking** | WorkManager, Ktor, OkHttp, `kotlinx.serialization` |
| **Auth, Billing & Cloud** | Clerk, RevenueCat, Firebase (Messaging, Analytics, Crashlytics) |
| **Observability** | PostHog Analytics & Session Replay (centralized `piggyReplayMask` / `piggyReplayUnmask` / `piggyAutocaptureIgnore`) |
| **Testing** | JUnit 4, Robolectric (`@Config(sdk = [36])`), Room in-memory |

---

## Project Structure

```text
.
├── app/
│   └── src/
│       ├── main/java/com/oryno/piggy_ledger/
│       │   ├── ai/           # AI chat gateway, models & repository
│       │   ├── analytics/    # PostHog analytics & centralized replay masking helpers
│       │   ├── data/         # Room DB v30, DAOs, entities, ApiClient, BackupHelper
│       │   ├── service/      # SyncManager, SyncWorker, SMS/notification listeners, schedulers
│       │   ├── ui/           # Jetpack Compose screens, ViewModels, wealth/subscription/paywall UI
│       │   └── widget/       # Home-screen widgets (Summary, Goals, Financial Rings)
│       ├── main/res/         # Localized strings (en, ar, ar-rEG), drawables, backup XML rules
│       └── test/             # JUnit + Robolectric regression & unit test suite
├── changelog/                # Dated release logs, audit fix logs (fixes/), crash fixes (first_install_crash_fixes/)
├── design-conduct/           # PiggyUI design system, tokens, 37 screen docs, conduct rules & ADRs
├── gradle/                   # Version catalog & Gradle wrapper
├── AGENTS.md                 # Repository architecture rules & engineering conventions
└── .env.example              # Template for optional SDK keys (never commit secrets)
```

---

## Build & Test

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Run full unit & Robolectric test suite
./gradlew :app:testDebugUnitTest

# Run a single test class
./gradlew :app:testDebugUnitTest --tests "com.oryno.piggy_ledger.AuditPhase1To5RegressionTest"

# Run Android lint
./gradlew :app:lintDebug

# Build release bundle
./gradlew bundleRelease
```

> **Note:** In cloud build environments, `ANDROID_SDK_ROOT` is pre-configured—do not create or commit a `local.properties` file.

---

## Environment Configuration

Builds succeed cleanly without a `.env` file; missing or placeholder SDK keys cause `PiggyLedgerApplication` to disable the corresponding SDK gracefully. Configure real values via `.env` (locally) or CI / AI Studio Secrets:

- `CLERK_PUBLISHABLE_KEY`
- `REVENUECAT_API_KEY`
- `POSTHOG_API_KEY`
- `NEON_API_URL`
- `GROQ_API_KEY`
- `GOOGLE_WEB_CLIENT_ID`

No `google-services.json` is committed in the repository (`MissingGoogleServicesStrategy.WARN`).

---

## Documentation

- [`changelog/README.md`](changelog/README.md) — Index of all dated changelogs, [`fixes/02_fix_log.md`](changelog/fixes/02_fix_log.md), and [`first_install_crash_fixes/`](changelog/first_install_crash_fixes/)
- [`design-conduct/INDEX.md`](design-conduct/INDEX.md) — PiggyUI design tokens, components, 37 screens, conduct rules, and ADRs
- [`AGENTS.md`](AGENTS.md) — Build, Room migration, sync, and PostHog replay masking conventions

---

*Current app version: `4.4.6.20261210` (`versionCode = 833`).*
