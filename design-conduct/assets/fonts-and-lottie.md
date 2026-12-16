# Assets: Fonts, Lottie Animations & Content Bundles

## 1. Typography Assets (`res/font/` & `ui/theme/Type.kt`)
- **Bundled Font File**: `app/src/main/res/font/plus_jakarta_sans.ttf` (`[code]`).
- **Actual Adoption (`2` files only)**:
  - `MyGoalsScreen.kt:63` defines `FontFamily(Font(R.font.plus_jakarta_sans))` (`[code]`).
  - `HabitHiveCanvas.kt:68` loads `ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)` onto native Canvas `TextPaint` (`[code]`).
- **Default Theme Fallback (`ui/theme/Type.kt:10-36`)**: Global `Typography` sets only `bodyLarge` with `FontFamily.Default` (`16.sp`, `24.sp` line height, `0.5.sp` tracking), leaving nearly all screens on system Roboto (`[code]`).
- **Intentional Screen-Specific Typography (`OQ-07`)**: Fonts stay deliberately scoped per surface (`Plus Jakarta Sans` for `MyGoalsScreen`/`HabitHiveCanvas`, `Serif` for `AiChatScreen`, and Roboto/system sans for standard ledger screens) `[owner, code]`.

## 2. Lottie Animations (`app/src/main/assets/`)
| Asset Path | Iterations | Dynamic Properties | Trigger Behavior | Observed At |
|---|---|---|---|---|
| `streak.json` | `LottieConstants.IterateForever` | Native JSON palette | Continuous flame ambient loop | `[code] ui/StreakAchievementsScreen.kt:78-81`, `[code] ui/chat/AiAnalyticsAndStreakBlocks.kt:540-543` |
| `useanimations/calendar.json` | **`1` (One-shot)** | `LottieProperty.STROKE_COLOR` (`PinkPrimary` / `NavyDark`) | Plays once on BirthDate field/header tap (`playTrigger++`) | `[code] ui/auth/AuthSignUpSteps.kt:860`, `[code] ui/auth/AuthMultiStepComponents.kt:106-144` |
| `useanimations/camera.json` | **`1` (One-shot)** | `LottieProperty.STROKE_COLOR` | Plays once when Avatar step / button triggers | `[code] ui/auth/AuthMultiStepComponents.kt:106-169` |
| `useanimations/checkCircle.json` | **`1` (One-shot)** | `LottieProperty.STROKE_COLOR` | Open-source Auth verification/completion badge (`useanimations.com`) | `[code] app/src/main/assets/useanimations/checkCircle.json` |
| `useanimations/lock.json` | **`1` (One-shot)** | `LottieProperty.STROKE_COLOR` | Plays once when Password / OTP header/field tapped | `[code] ui/auth/AuthSignUpSteps.kt:220` |
| `useanimations/mail.json` | **`1` (One-shot)** | `LottieProperty.STROKE_COLOR` | Plays once when Email field/badge tapped | `[code] ui/auth/AuthSignInSteps.kt:170`, `[code] ui/auth/AuthSignUpSteps.kt:145` |
| `useanimations/phone.json` | **`1` (One-shot)** | `LottieProperty.STROKE_COLOR` | Plays once when Phone field/badge tapped | `[code] ui/auth/AuthSignUpSteps.kt:793` |
| `useanimations/userPlus.json` | **`1` (One-shot)** | `LottieProperty.STROKE_COLOR` | Plays once when Name field/badge tapped | `[code] ui/auth/AuthMultiStepComponents.kt:544` |

- **Motion Contract for `UseAnimations`**: Icons remain paused at `progress = 0f` at rest (`snapTo`) and animate `1` cycle (`iterations = 1`) exclusively on user interaction (`clickPlayTrigger++`), never looping continuously (`[owner, code] ui/auth/AuthMultiStepComponents.kt:117-128`).

## 3. Localized JSON & Help Markdown Bundles (`app/src/main/assets/`)
- **Streak Messages**: `piggy_streak_messages.json` (`752` lines), `piggy_streak_messages_ar.json` (`663` lines), `piggy_streak_messages_ar_eg.json` (`662` lines) — EN, Standard Arabic, and Egyptian Arabic copy (`[code]`).
- **In-App Knowledge Hub (`72` files)**: `knowledge_hub/{account_identifiers,accounts,analytics,goals,home,language,payoffs_and_loans,pending_transactions,piggy_ledger,piggy_ledger_pro,security}/*.md` + full `ar_egy/` mirror (`[code]`).
