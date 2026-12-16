# Expressive Loading, Animated Icons & Stromal Backgrounds

## 1. Identity & Provenance

| Component | Classification | Source | Call Sites |
|---|---|---|---|
| `ExpressiveLoadingIndicator` | Hero Loader (`13+` screens) | `ui/ExpressiveLoadingIndicator.kt:90-240` `[code]` | Auth, Dashboard, Analytics, Sync, Goals, Accounts, Pending, Settings `[code]` |
| `ContainedLoadingIndicator` | Contained Loader | `ui/ExpressiveLoadingIndicator.kt:45-72` `[code]` | `ExpressiveLoadingIndicator.kt` (wraps `ExpressiveLoadingIndicator`) `[code]` |
| `UseAnimationsLottieIcon` | Animated Icon (`6` calls) | `ui/auth/AuthMultiStepComponents.kt:106-144` `[code]` | `AuthMultiStepScaffold`, `AuthMinimalTextField`, `AuthSignInSteps`, `AuthSignUpSteps` `[code]` |
| `UseAnimationsBadge` | Tinted Lottie Badge | `ui/auth/AuthMultiStepComponents.kt:147-170` `[code]` | `AuthMultiStepScaffold` header icon slot `[code]` |
| `PinkStromalBackground` | Dark Ambient Hero Canvas | `ui/auth/AuthWelcomeShowcase.kt:318-520` `[code]` | `AuthWelcomeShowcase`, onboarding showcase `[code]` |
| `PinkLightStromalBackground` | Light Ambient Canvas (`3` calls) | `ui/SecuritySubScreens.kt:786-930` `[code]` | `BiometricLockSetupScreen`, `ScreenProtectionSetupScreen`, `LockTimeoutSetupScreen` `[code]` |

## 2. Purpose & Mental Model

Distinguishes PiggyUI from flat boilerplate apps (`[owner]`):
- Replacing stock spinners in heavy screen loads with **M3 Expressive shape-morphing** keeps waiting playful (`ExpressiveLoadingIndicator.kt:75-87` `[code]`).
- Open-source **UseAnimations Lottie icons** give tactile, **one-shot confirmation motion** strictly on user click (`playTrigger++`) rather than distracting infinite loops (`AuthMultiStepComponents.kt:117-129` `[code]`, `[owner]`).
- **Stromal organic aurora canvases** pair calm rose plumes with subtle film grain behind hero showcases and security setup (`[code]` `AuthWelcomeShowcase.kt:361-480`).

## 3. Anatomy & Slots

### `ExpressiveLoadingIndicator` / `ContainedLoadingIndicator`
- **Core (`ExpressiveLoadingIndicator`)**: `42.dp` default square `Canvas`; optional background ring (`trackColor = activeColor@16%`, `0.75 * strokeWidth`); `120`-segment polar polygon morphing smoothly across 4 canonical shapes (`0`: 4-lobed clover, `1`: circle, `2`: 8-scalloped cookie, `3`: rounded squircle/diamond) (`ExpressiveLoadingIndicator.kt:90-240`) `[code]`.
- **Contained (`ContainedLoadingIndicator`)**: `36.dp` `CircleShape` `Surface` (`#FCE7F3`) centering `20.dp` solid `#DB2777` morphing indicator (`ExpressiveLoadingIndicator.kt:45-72`) `[code]`.

### `UseAnimationsLottieIcon` & `UseAnimationsBadge`
- Loads `assets/useanimations/<assetFileName>` (`calendar.json`, `camera.json`, `checkCircle.json`, `lock.json`, `mail.json`, `phone.json`, `userPlus.json`) `[code]`.
- Dynamically tints all vector strokes via `rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, tint.toArgb(), arrayOf("**"))` (`AuthMultiStepComponents.kt:130-136`) `[code]`.
- `UseAnimationsBadge`: `46.dp` rounded squircle (`14.dp`, `PinkPrimaryContainer@42%`) holding `24.dp` icon (`38.dp` / `20.dp` inside auth header) `[code]`.

### `PinkStromalBackground` vs `PinkLightStromalBackground`
- **Dark Variant (`AuthWelcomeShowcase`)**: Deep `#030205` base + 4 rotated elliptical radial plumes (`#FF4D8D`, `#F43F5E`, `#9D174D`, `#FFB3CE`, `#FFEEF4`, `#FB7185`) dissolving down to solid white (`whiteSolidFraction = 0.68f`) + `750`-dot deterministic grain (`Random(20261202)`) `[code]`.
- **Light Variant (`SecuritySubScreens`)**: Pure `#FFFFFF` base + upper vibrant pink aurora (`#FF5C97`, `#FF9EC2`, `#FFD6E5`, `#F43F5E`, `#FFB3CE`) + `520`-dot deterministic grain (`Random(20261209)`) `[code]`.

## 4. Tokens & Dimensions

| Component | Key Values | Source |
|---|---|---|
| `ExpressiveLoadingIndicator` | `size = 42.dp`, `strokeWidth = 3.dp`, `color = PinkPrimary`, breathing `0.94..1.0f` | `ExpressiveLoadingIndicator.kt:90-159` `[code]` |
| `ContainedLoadingIndicator` | `containerSize = 36.dp`, `indicatorSize = 20.dp`, `#FCE7F3` / `#DB2777` | `ExpressiveLoadingIndicator.kt:47-51` `[code]` |
| `UseAnimationsBadge` | `46.dp` container (`14.dp` radius), `24.dp` icon, `PinkPrimaryContainer@42%` | `AuthMultiStepComponents.kt:150-160` `[code]` |

## 5. States & Conduct Rules
- **Inline Button Loading vs Screen Loading**: Inline buttons (`AuthMultiStepScaffold`, `SlideToPurchase`, `SwipeToUpgradeButton`) still render `22–26.dp` `CircularProgressIndicator`, while full-screen/card loading states prefer `ExpressiveLoadingIndicator` `[code]`. *(Full distribution mapped in `conduct/empty-loading-error.md`.)*
- **One-Shot Lottie Rule**: When `playTrigger == 0`, icon snaps static at `progress = 0f`; each field click increments `playTrigger` and plays `iterations = 1` (`AuthMultiStepComponents.kt:117-128,512-514`) `[code]`.

## 6. Motion & Timing
- **`ExpressiveLoadingIndicator`**: 4-phase morph + `360deg` rotation run on synced `infiniteRepeatable(tween(3200, LinearEasing))` with `FastOutSlowInEasing` applied per phase interpolation `[code]` (`ExpressiveLoadingIndicator.kt:102-156`).
- **`PinkStromalBackground`**: 3 drift loops (`9800ms`, `14200ms`, `17600ms` `LinearEasing`) + `5200ms` reverse breath (`FastOutSlowInEasing`) `[code]`.
- **`PinkLightStromalBackground`**: 2 drift loops (`10400ms`, `14800ms` `LinearEasing`) + `5400ms` reverse breath (`FastOutSlowInEasing`) `[code]`.

## 7. Haptics, Accessibility & Drift
- **Haptics**: **NONE** across all loading and background composables `[code]`.
- **Accessibility**: `ExpressiveLoadingIndicator` and stromal backgrounds are purely visual Canvas layers (need container semantics on loading screens); `UseAnimationsLottieIcon` omits semantics (`contentDescription` supplied by adjacent text label) `[code]`.
- **Drift**: Security subpages import light stromal canvas (`PinkLightStromalBackground`), while Auth Welcome uses dark top-half stromal canvas fading to white (`PinkStromalBackground`) `[code]`.
