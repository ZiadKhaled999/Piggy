# Screen: Feedback & Rating (`FeedbackSettingsView` + `RateAppView`)

- **Routes / Hosts**: `SettingsMode.FEEDBACK` & `SettingsMode.RATING` inside `SettingsScreen` `[code] ui/SettingsScreen.kt:235-236`
- **Source Files**: `ui/FeedbackSettingsView.kt` (L1–334), `ui/RateAppView.kt` (L1–996)
- **Type**: Full-bleed settings subviews (`usesShellPadding = false` `[code] ui/SettingsScreen.kt:252-261`)
- **Owner Tier**: Signature high-delight interactive surface (`RateAppView` morphing duo-star + mega finale curtain)

## 1. Purpose & Mental Model
`RateAppView` transforms an app rating prompt into a 6-step tactile toy (`1` star through `"5 stars • Mega"`): dragging the glossy pill slider morphs a dual-layer organic star's geometry and palette from crimson (`1★`) to radiant emerald (`Step 6`) `[code] ui/RateAppView.kt:127-213,562-757`. Low ratings (`1–3★`) route privately into `FeedbackSettingsView` (category pills + 5000-char bug/request composer -> email client), whereas `4–5★` route to Google Play Store `[code] ui/RateAppView.kt:472-524`.

## 2. Layout Hierarchy
### A. `RateAppView` (`ui/RateAppView.kt`)
1. **Canvas (`BoxWithConstraints`, `#FAF9F8` warm stone)**: Adaptive sizing (`starSize` `190.dp` `<640.dp` height, `215.dp` `<360.dp` width, `252.dp` default), `statusBarsPadding`, `navigationBarsPadding`, vertical scroll `[code] ui/RateAppView.kt:272-303`.
2. **Top Header**: `48.dp` `rate_back_button` (locked while mega finale plays), centered title (`22..26.sp` Bold), muted subtitle (`widthIn(max = 280.dp)`) `[code] ui/RateAppView.kt:305-351`.
3. **Hero (`DuoFluidStar`) + Pill**: Two counter-floating `Canvas` cosine-wave 5-point star layers + two radial blur halos (`26.dp`/`22.dp`) scaling on drag (`1.03f`) and step change (`1.038f` for `200ms`), followed by `rate_star_count_pill` (`"5 stars"` / `"1 star"`) `[code] ui/RateAppView.kt:241-257,354-386,562-757`.
4. **Bottom Controls (`widthIn(max = 420.dp)`)**: `AnimatedContent` mood headline (`rate_mood_label`), `TactilePillRatingSlider` (`48.dp` hit target around `34.dp` pill track with 6 discrete track dots & `28.dp` spring-damped white thumb `0.62f`), extreme-left/right captions, and `50..54.dp` dark charcoal (`#1C1C1C`) `"Submit"` pill CTA (`rate_submit_button`) `[code] ui/RateAppView.kt:389-545,760-968`.
5. **Finale Overlay (`zIndex(50f)`)**: Emerald (`#16A34A`) full-screen alpha curtain fading in after the Mega star spins `540°` and scales `7.5x` over `1250ms` `[code] ui/RateAppView.kt:477-513,549-557`.

### B. `FeedbackSettingsView` (`ui/FeedbackSettingsView.kt`)
1. **Header**: Back `IconButton` + `"Tell us your problem"` (`19.sp` Bold) on `#FAFAFA` `[code] ui/FeedbackSettingsView.kt:74-102`.
2. **Scrollable Form (`imePadding`)**: Horizontal scrollable pill selector (6 categories: Bug Report, Feature Request, UI / UX, Sync & Data, Billing / Pro, Others) + required (`*` Pink) `170.dp` `#F1F5F9` rounded details box with `5000`-char live counter `[code] ui/FeedbackSettingsView.kt:105-232`.
3. **Fixed Bottom Bar**: Full-width `50.dp` `CircleShape` `PinkPrimary` Submit button `[code] ui/FeedbackSettingsView.kt:235-331`.

## 3. Entry & Exit Routes
- **Entry**: `SettingsScreen` main cards -> `"Rate App"` or `"Report a Problem"`; or `RateAppView` 1–3★ submit switching `SettingsMode` to `FEEDBACK` `[code] ui/SettingsScreen.kt:235-236`.
- **Exit**: Header Back button or system `BackHandler` (disabled during `isMegaAnimating` on `RateAppView`) `[code] ui/RateAppView.kt:234-236`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `rate_tactile_slider` (`48.dp` track) | Tap or Horizontal Drag | Snaps/springs progress to step `0..5`, updates `DuoFluidStar` (`lobeRatio` `0.62f..0.695f`), triggers `TextHandleMove` haptic on step change. | `[code] ui/RateAppView.kt:418-429,805-895` |
| `rate_submit_button` (`50..54.dp`) | Tap | Logs PostHog `user_rated_app`. Steps `1–3★`: calls `onNavigateToFeedback()`. Steps `4–5★`: Toast + `openPlayStore`. Step 6 (`Mega`): `LongPress` haptic + `1250ms` spin/scale + green curtain + Play Store. | `[code] ui/RateAppView.kt:456-525` |
| Category pills (`FeedbackSettingsView`) | Tap | Selects technical category (`PinkPrimary` pill fill). | `[code] ui/FeedbackSettingsView.kt:129-155` |
| Feedback Submit (`50.dp`) | Tap | Validates non-blank (else Toast), captures PostHog `user_feedback_submitted`, opens Gmail / `ACTION_SENDTO` to `contact@piggyapp.top`, clears text. | `[code] ui/FeedbackSettingsView.kt:242-304` |

## 5. Data Binding & Telemetry
- `RateAppView`: Pure local state initialized at index `4` (`5 stars • Pleasant`); emits `PostHog.capture("user_rated_app")` `[code] ui/RateAppView.kt:225,461-468`.
- `FeedbackSettingsView`: Reads `authUserName` & `authUserEmail` to prefill email body metadata; caps message at `5000` chars `[code] ui/FeedbackSettingsView.kt:58-59,196,261-265`.

## 6. Screen States
- **Rating Idle / Dragging**: Track fill sweeps gradient `[sliderStart, sliderEnd]` with glossy top highlight; star pulses to `1.038f` for `200ms` per notch `[code] ui/RateAppView.kt:241-257,897-918`.
- **Rating Mega Finale**: Blocks back navigation & double taps for `~2050ms` while spinning `540°` and raising `#16A34A` curtain before returning from Play Store intent `[code] ui/RateAppView.kt:479-513`.
- **Feedback Validation**: Empty submit triggers `ToastUtil` error without leaving screen `[code] ui/FeedbackSettingsView.kt:244-247`.

## 7. Tokens & Signature Components
- **Signature Widgets**: `DuoFluidStar`, `TactilePillRatingSlider`.
- **Colors**: Deliberate warm off-white gallery aesthetic (`#FAF9F8`, `#1A1A1A`, `#1C1C1C`) & 6-step spectral star palette (`#E12D39` -> `#F04E23` -> `#F76B1C` -> `#F59E0B` -> `#FF8C00` -> `#16A34A`) `[code] ui/RateAppView.kt:120-212`; `FeedbackSettingsView` uses `PinkPrimary`, `NavyDark`, `#FAFAFA`.

## 8. Conduct Links
- Tactile haptic ticks & spring physics -> `conduct/haptics.md`, `conduct/motion.md`
- Feedback routing (low stars -> private feedback, high stars -> store) -> `conduct/feedback.md`, `conduct/navigation.md`

## 9. Known Gaps & Deltas
- `RateAppView` intentionally departs from the rose-on-slate background (`#FAF9F8` warm canvas, `#1C1C1C` CTA) and uses hardcoded colors outside `Color.kt` (`L120-213`).
- `FeedbackSettingsView` has `BackHandler` missing (relies on host `SettingsScreen` `modeStack` `BackHandler`) and category pills lack `48.dp` minimum height (`vertical = 7.dp` -> `~32.dp`) `[code] ui/FeedbackSettingsView.kt:132-145`.
- Gmail fallback packages hardcode `"com.google.android.gm"` and `"contact@piggyapp.top"` `[code] ui/FeedbackSettingsView.kt:266-276`.
