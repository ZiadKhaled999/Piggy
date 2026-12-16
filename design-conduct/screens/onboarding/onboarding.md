# Screen: Onboarding Walkthrough (`OnboardingScreen` + Editorial Slides)

- **Route / Host**: `Screen.Onboarding` `[code] ui/OnboardingScreen.kt:92`
- **Source Files**: `ui/OnboardingScreen.kt` (L1–2116), `ui/FinancialStressSlide.kt` (L1–374), `ui/ScientificInsightSlides.kt` (L1–538), `ui/OnboardingFlashSaleScreen.kt` (L1–204, unwired sibling)
- **Type**: 17-step paged onboarding walkthrough (`currentPage` `0..16`)
- **Owner Tier**: Standard pre-auth conversion & setup funnel `[inferred]`

## 1. Purpose & Mental Model
Combines brand story, SMS & notification permission priming, intent/saving-intensity personalization, research-backed financial stress slides (`CNBC`, `PwC`, `Gallup`), interactive relatable check-ins, an animated 4-step roadmap builder, and a `1x` vs `7x` value proof before entering Auth `[code] ui/OnboardingScreen.kt:188-317,1035-1924`.

## 2. Layout Hierarchy
1. **Root Shell (`BoxWithConstraints`)**: Switches background between `#FFFAEE` warm cream on editorial research slides (`7, 11, 13`) and `Color.White` on all other slides, inside `widthIn(max = 560.dp)` `[code] ui/OnboardingScreen.kt:319-364`.
2. **Paged Content (`Crossfade`, `weight(1f)`) across 17 pages (`0..16`)**:
   - **Pages `0, 1, 2, 16`**: Centered mascot/logo artwork (`120..250.dp`), bold `NavyDark` + `PinkPrimary` `AnnotatedString` title, centered subtitle `[code] ui/OnboardingScreen.kt:188-219,305-316,1884-1924`.
   - **Page `3` (SMS Permission)**: Mock `Messages` phone card with sample bank SMS + 2 skeleton rows, `PinkPrimary` grant pill (`grant_sms_permission_button`), skip text CTA (`skip_sms_permission_button`) `[code] ui/OnboardingScreen.kt:377-564`.
   - **Page `4` (Notifications Permission)**: Lockscreen `"9:41"` mockup overlapped by a floating app notification card, `PinkPrimary` grant pill (`grant_notif_permission_button`), skip CTA (`skip_notif_permission_button`) `[code] ui/OnboardingScreen.kt:565-771`.
   - **Page `5` (Personalize Intent)**: 3 selectable emoji cards (`💰`, `🤝`, `⚡`) with `2.5.dp PinkPrimary` border & `#FFF1F2` selected tint `[code] ui/OnboardingScreen.kt:772-888`.
   - **Page `6` (Saving Intensity)**: 3 emoji cards (`🌱` 5–10%, `⚡` 15–20%, `🔥` 30%+) embedding horizontal speed bars (`12%`, `25%`, `50%` fill) `[code] ui/OnboardingScreen.kt:889-1033`.
   - **Pages `7, 11, 13` (Research Insights)**: Full-bleed `#FFFAEE` editorial slides with publisher badge (`ic_logo_cnbc`, `ic_logo_pwc`, `ic_logo_gallup`), right `"INSIGHT"` tag, amber `#D97706` typographic emphasis, custom visual (`TangledScribbleCanvas` bezier knot `900ms`, `52%` PwC bar, `41%` 10-segment Gallup meter), citation, and pinned `NavyDark` `Continue` pill `[code] ui/FinancialStressSlide.kt:51-373; ui/ScientificInsightSlides.kt:48-537`.
   - **Pages `8, 9, 10` (Relatable Statements)**: Top back circle (`48.dp`) + 5-dash amber progress strip, quote card with PinkPrimary `"“"`, themed illustration card (`#B38952`, `#5B78A7`, `#386851`), full-width dual bottom `No` / `Yes` pills `[code] ui/OnboardingScreen.kt:1042-1277`.
   - **Page `12` (Habit Streak)**: Localized `H A B I T` letters transitioning from bold dark glyphs (steps `0..2`) to native stroked dashed outlines, paired with `#34D399 -> #059669` green check circles vs empty rings `[code] ui/OnboardingScreen.kt:1289-1454`.
   - **Page `14` (Roadmap Generator)**: 4 sequential task cards animating `0% -> 100%` (`1100 + step*180 ms`), auto-scrolling downward and revealing a `#FFF1F5` "Ready" banner once `isPlanFinished = true` `[code] ui/OnboardingScreen.kt:1466-1725`.
   - **Page `15` (`1x` vs `7x` Supercharge)**: Side-by-side animated vertical bars (`x1` `#0F172A` vs `7x` taller `PinkPrimary -> #F43F5E` gradient card) `[code] ui/OnboardingScreen.kt:1726-1883`.
3. **Bottom Navigation Chrome (hidden on `7..11, 13` and while `14` is animating)**: Left `Back` text button (`onboarding_back_button`) + centered segmented circular `ProgressNextButton` (`onboarding_next_button`) turning `PinkPrimary` on final page `16` `[code] ui/OnboardingScreen.kt:1928-2062`.

## 3. Entry & Exit Routes
- **Entry**: `HearAboutUsScreen` `Continue` `[code] ui/HearAboutUsScreen.kt:158`.
- **Exit**: Final page `16` `ProgressNextButton` emits `onComplete(selectedIntent, selectedIntensity, selectedSavingMode, relatesToLoans, relatesToAccounts, relatesToEmergency)` -> Auth `[code] ui/OnboardingScreen.kt:1971`.
- **Back**: Only editorial slides `7, 11, 13` register `BackHandler { onBack() }` `[code] ui/FinancialStressSlide.kt:57; ui/ScientificInsightSlides.kt:54,303`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `grant_sms_permission_button` / `skip_sms_permission_button` | Tap | Requests `RECEIVE_SMS` + `READ_SMS` runtime permissions, toasts granted/denied result, advances `currentPage++`. | `[code] ui/OnboardingScreen.kt:114-126,157-172,529-563` |
| `grant_notif_permission_button` / `skip_notif_permission_button` | Tap | Requests `POST_NOTIFICATIONS` on Android 13+ (or immediately passes below 33), toasts result, advances `currentPage++`. | `[code] ui/OnboardingScreen.kt:129-138,174-186,736-770` |
| `intent_card_0..2` / `intensity_card_0..2` | Tap card or `RadioButton` | Selects personalization intent (`0..2`) or intensity (`0..2`); blocks Next with `please_select_option` toast if `-1`. | `[code] ui/OnboardingScreen.kt:808-1032,1963-1967` |
| Relate `No` / `Yes` buttons (`pages 8..10`) | Tap | Records `relatesToLoans`, `relatesToAccounts`, `relatesToEmergency` booleans and advances `currentPage++`. | `[code] ui/OnboardingScreen.kt:1223-1275` |
| `onboarding_next_button` (`ProgressNextButton`) | Tap | Validates page `5/6`, increments `currentPage` with `700ms` segmented ring fill, or invokes `onComplete` on page `16`. | `[code] ui/OnboardingScreen.kt:1955-2043` |
| `onboarding_back_button` / slide back icon buttons | Tap | Decrements `currentPage--`. | `[code] ui/OnboardingScreen.kt:1078-1082,1939-1940` |

## 5. Data Binding & Formatting
- Holds funnel answers in local Compose state (`selectedIntent`, `selectedIntensity`, `selectedSavingMode` always `"piggy"`, 3 nullable relatable booleans) and passes all 6 only on `onComplete` `[code] ui/OnboardingScreen.kt:95-111,1971`.
- Page `12` splits comma-delimited string resources `onboarding_habit_letters` and `onboarding_streak_days` per locale `[code] ui/OnboardingScreen.kt:1330-1331`.

## 6. Screen States & Child Modals
- **Loading / Building (`page 14`)**: Hides bottom `ProgressNextButton` (`showBottomControls = false`) until all 4 roadmap bars reach `100%` `[code] ui/OnboardingScreen.kt:1485-1500,1929`.
- **Unwired Flash Sale Screen (`OnboardingFlashSaleScreen`)**: Annual (`$49.99` vs `$99.99`) and monthly (`$4.99` vs `$9.99`) `50% off` card selector exists as a standalone composable, not currently routed inside `pages` `[code] ui/OnboardingFlashSaleScreen.kt:28-203`.

## 7. Tokens & Signature Components
- Signature Progress CTA: `ProgressNextButton` (`Canvas` 17-segment circular arc over rounded `innerSize` surface) `[code] ui/OnboardingScreen.kt:1983-2062`.
- Editorial & chart tokens: `#FFFAEE` editorial cream, `#D97706` amber highlight, `PinkPrimary`, `NavyDark`, `#059669` streak green `[code] ui/FinancialStressSlide.kt:64-65; ui/OnboardingScreen.kt:76-78,1410`.

## 8. Conduct Links
- Runtime permissions priming before OS dialogs -> `conduct/navigation.md`
- Segmented & multi-step progression -> `conduct/motion.md`
- Compact viewport scaling -> `conduct/responsive.md`

## 9. Known Gaps & Deltas
- **Missing root `BackHandler`**: Pressing system Back on any page outside `7, 11, 13` skips stepping backward through `currentPage` and instead exits/pops the route `[code] ui/OnboardingScreen.kt:92-105; ui/FinancialStressSlide.kt:57`.
- **Relate slide step counter mismatch**: Pages `8..10` render `totalSteps = 5` dashes and fill `step <= (pageIndex - 7) + 1`, showing `2/5` filled on the first relate question and never reaching `5/5` `[code] ui/OnboardingScreen.kt:1109-1112`.
- **Unreachable / leftover code**: `OnboardingFlashSaleScreen` is unreferenced in `OnboardingScreen`, `selectedSavingMode` (`"piggy"`) has no UI mutator, and unused imports `Clerk` (`L81`) and `TealGreen` (`L83`) remain in `OnboardingScreen.kt` `[code] ui/OnboardingScreen.kt:81-83,111; ui/OnboardingFlashSaleScreen.kt:28`.
- **Emoji & hardcoded strings**: Pages `5/6`, page `3/4` mockups (`"9:41 AM"`, `"9:41"`), page `6` rates (`"5% – 10%"`), and `OnboardingFlashSaleScreen` (`"🌿"`, `"$49.99"`) bypass `strings.xml` / vector icons `[code] ui/OnboardingScreen.kt:469,626,803,920,981; ui/OnboardingFlashSaleScreen.kt:90,111`.
