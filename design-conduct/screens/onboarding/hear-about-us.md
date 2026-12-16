# Screen: Hear About Us Attribution (`HearAboutUsScreen`)

- **Route / Host**: `Screen.HearAboutUs` (post-language, pre-onboarding route) `[code] ui/HearAboutUsScreen.kt:39-42`
- **Source File**: `ui/HearAboutUsScreen.kt` (L1–261)
- **Type**: Full-screen single-choice survey step
- **Owner Tier**: Standard pre-auth onboarding step `[inferred]`

## 1. Purpose & Mental Model
Captures how the user discovered Piggy Ledger from eight predefined acquisition channels on a crisp white card list, gating progression until a single option is picked `[code] ui/HearAboutUsScreen.kt:43,62-71,157-169`.

## 2. Layout Hierarchy
1. **Root Surface (`BoxWithConstraints`, `Color.White`)**: Status and navigation bar padding, responsive `scale = minOf(widthScale, heightScale)`, `widthIn(max = 560.dp)` centered column `[code] ui/HearAboutUsScreen.kt:73-120`.
2. **Header Title (`hear_about_us_title`)**: `AnnotatedString` highlighting `R.string.piggy_ledger_brand` in `PinkPrimary` inside bold `NavyDark` copy (`19..30.sp`) `[code] ui/HearAboutUsScreen.kt:45-60,124-132`.
3. **Channel List (`LazyColumn`, `weight(1f)`, `8/10/12.dp` spacing)**: Eight `HearAboutUsOption` cards (`minHeight = 52/60/70.dp`), each containing a `22/24/28.dp` channel icon, label, and trailing `RadioButton` `[code] ui/HearAboutUsScreen.kt:62-71,136-153,184-260`.
4. **Pinned Bottom CTA**: Full-width `NavyDark` `Continue` button (`hear_about_us_continue_button`, `48/52/60.dp` height, disabled `#E2E8F0` until selection) `[code] ui/HearAboutUsScreen.kt:157-178`.

## 3. Entry & Exit Routes
- **Entry**: `LanguageSelectionScreen` `Continue` CTA `[code] ui/LanguageSelectionScreen.kt:237`.
- **Exit**: `Continue` calls `onContinue(selectedSource)` -> `OnboardingScreen` `[code] ui/HearAboutUsScreen.kt:158`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `hear_about_us_option_0..7` (`52..70.dp` height) | Tap card or `RadioButton` | Sets `selectedSource`; applies `2.5.dp PinkPrimary` border and `5% PinkPrimary` background tint. | `[code] ui/HearAboutUsScreen.kt:141-151,209-259` |
| `hear_about_us_continue_button` (`48..60.dp`) | Tap (enabled when non-null) | Emits chosen source string via `onContinue(it)`. | `[code] ui/HearAboutUsScreen.kt:157-178` |

## 5. Data Binding & Formatting
- Ephemeral local `selectedSource` state; emits chosen label string to parent navigation callback `[code] ui/HearAboutUsScreen.kt:43,158`.
- Highlights app brand substring dynamically via `indexOf(brandName)` across locales `[code] ui/HearAboutUsScreen.kt:47-60`.

## 6. Screen States & Child Modals
- **Initial / Unselected**: All 8 options show `1.5.dp #CBD5E1` border on white; `Continue` renders disabled (`#E2E8F0` / `#94A3B8`) `[code] ui/HearAboutUsScreen.kt:163-169,215,222`.
- **Compact / Very Compact**: Scales typography, option card height (`52.dp`), icon size (`22.dp`), and button corner radius (`16.dp`) `[code] ui/HearAboutUsScreen.kt:85-112,194-208`.

## 7. Tokens & Signature Components
- Colors: `NavyDark`, `PinkPrimary`, `Color.White`, `#CBD5E1`, `#E2E8F0`, `#94A3B8` -> `tokens/colors.json` `[code] ui/HearAboutUsScreen.kt:31-32,167-168,215`.
- Radii: `16.dp` (very compact) / `20.dp` option cards & primary CTA `[code] ui/HearAboutUsScreen.kt:164,205`.

## 8. Conduct Links
- Radio selection card pattern -> `conduct/inputs-and-forms.md`
- Disabled-to-active CTA gating -> `conduct/feedback.md`
- Compact viewport scaling -> `conduct/responsive.md`

## 9. Known Gaps & Deltas
- Each option row nests an independently clickable `RadioButton` inside a clickable `Card` (redundant accessibility focus stop) `[code] ui/HearAboutUsScreen.kt:219,250-252`.
- Channel `Image` sets `contentDescription = title`, duplicating the adjacent `Text(text = title)` for TalkBack `[code] ui/HearAboutUsScreen.kt:232-241`.
