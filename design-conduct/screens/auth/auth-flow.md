# Screen: Authentication Flow (`AuthScreen`, Showcase & Multi-Step Clerk Auth)

- **Route / Host**: `Screen.Auth` (nested `NavHost` starting at `AuthWelcomeRoute`) `[code] ui/AuthScreen.kt:90,135-166`
- **Source Files**: `ui/AuthScreen.kt` (L1–487), `ui/auth/AuthRoutesAndState.kt` (L1–460), `ui/auth/AuthWelcomeShowcase.kt` (L1–664), `ui/auth/CylindricalFeatureWheel.kt` (L1–571), `ui/auth/AuthMultiStepComponents.kt` (L1–767), `ui/auth/AuthSignInSteps.kt` (L1–500), `ui/auth/AuthSignUpSteps.kt` (L1–907)
- **Type**: Welcome showcase + modal chooser + nested Compose `NavHost` multi-step flows (Sign-In 2 steps, Sign-Up 7 steps)
- **Owner Tier**: Signature showcase & Clerk multi-step onboarding `[inferred]`

## 1. Purpose & Mental Model
Opens with an atmospheric diagonal luminous pink showcase housing an interactive 3D cylindrical feature wheel, funneling users via a bottom action sheet into dedicated single-question Clerk auth screens for Sign-In (Email -> 6-digit OTP) or Sign-Up (Name -> Email -> Password -> OTP -> Avatar -> Phone -> Birthday Wheel) `[code] ui/AuthScreen.kt:135-485; ui/auth/AuthSignInSteps.kt:72-499; ui/auth/AuthSignUpSteps.kt:93-903`.

## 2. Layout Hierarchy
1. **Welcome Showcase (`AuthWelcomeRoute` -> `AuthWelcomeShowcase`)**:
   - **Background (`PinkStromalBackground`)**: `#030205` dark upper canvas with 4 drifting magenta/blush radial plumes (`9800–17600ms` cycles) and 750 subtle grain points, dissolving `~4.dp` above the hero title into solid `Color.White` streaked with 5 soft rose smoke plumes `[code] ui/auth/AuthWelcomeShowcase.kt:117-127,318-657`.
   - **Header & 3D Wheel**: Top-centered app icon (`30/34.dp`) + title (`auth_brand_header`), followed by `CylindricalFeatureWheel` (`256/324.dp` stage, edge-dissolved via `BlendMode.DstIn`, `6` vector icons sliding horizontally along a C-arc every `2200ms`) `[code] ui/auth/AuthWelcomeShowcase.kt:159-194; ui/auth/CylindricalFeatureWheel.kt:109-324`.
   - **Lower Third & Action Sheet**: Animated hero title/subtitle + `#141219` pill CTA (`auth_welcome_get_started_button`) launching a `ModalBottomSheet` with `PinkPrimary` `Sign Up` pill and outlined white `Sign In` pill `[code] ui/auth/AuthWelcomeShowcase.kt:198-308; ui/AuthScreen.kt:347-485`.
2. **Multi-Step Host (`AuthMultiStepScaffold`, `widthIn(max = 520.dp)`)**:
   - **Top Chrome**: `48.dp` back `IconButton` + centered `AuthSegmentedProgressBar` (`2` dashes for Sign-In, `7` dashes for Sign-Up, active dash `PinkPrimary`, completed `42% PinkPrimary`) + `48.dp` symmetry spacer `[code] ui/auth/AuthMultiStepComponents.kt:173-303`.
   - **Editorial Body (`verticalScroll`, `imePadding`)**: Optional `UseAnimationsBadge` beside `22..26.sp` extra-bold `NavyDark` title, `TextLight` subtitle, and step-specific minimal input (`AuthMinimalTextField` at `23.sp`, 6-box OTP grid + Resend/Gmail pills, circular photo preview + sheet, or `220.dp` `AuthInlineBirthDateWheel` with `DateWheelColumn` + gradient fades) `[code] ui/auth/AuthMultiStepComponents.kt:306-378,484-766; ui/auth/AuthSignInSteps.kt:300-497; ui/auth/AuthSignUpSteps.kt:651-901`.
   - **Pinned Footer**: Animated error banner (`#FEF2F2` / `#DC2626`), full-width `54.dp` `PinkPrimary` circle pill CTA (spinner when loading), optional `48.dp` min-height `Skip` / switch-flow text target `[code] ui/auth/AuthMultiStepComponents.kt:381-478`.

## 3. Entry & Exit Routes
- **Entry**: `OnboardingScreen` completion or `LanguageSelectionScreen` `"Already have an account"` `[code] ui/LanguageSelectionScreen.kt:284; ui/OnboardingScreen.kt:1971`.
- **Internal Graph (`280ms` horizontal slide + fade)**:
  - `AuthSignInGraph`: `SignInEmailStepRoute` (1/2) -> `SignInOtpStepRoute` (2/2) <-> switches cleanly to `AuthSignUpGraph` with `popUpTo(inclusive = true)` `[code] ui/AuthScreen.kt:170-207`.
  - `AuthSignUpGraph`: `Name` (1) -> `Email` (2) -> `Password` (3) -> `Otp` (4, or direct jump to `Avatar` if `SignUp.Status.COMPLETE` while clearing `1..4` from backstack) -> `Avatar` (5) -> `Phone` (6) -> `BirthDate` (7) `[code] ui/AuthScreen.kt:210-343`.
- **Exit**: `saveAuthProfileToClerkAndComplete` or automatic `LaunchedEffect(user, authState.isCompletingProfile)` syncs Clerk profile into `PiggyLedgerViewModel`, triggers cloud sync + PostHog `"user_sign_in"`, and invokes `onAuthSuccess()` `[code] ui/AuthScreen.kt:102-128; ui/auth/AuthRoutesAndState.kt:169-286`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `auth_feature_wheel` / `auth_wheel_item_*` | Vertical drag / tap item | Rotates 6-item 3D cylinder (`Spend/Save/Budget/Track/Invest/Plan`); drag pauses auto-advance (`2200ms`); tap snaps clicked item to center. | `[code] ui/auth/CylindricalFeatureWheel.kt:164-276` |
| `auth_welcome_get_started_button` (`54/58.dp`) | Tap | Opens Sign Up / Sign In chooser `ModalBottomSheet`. | `[code] ui/AuthScreen.kt:347-485` |
| `auth_signin_continue_button` | Tap / IME Done | Calls `Clerk.auth.signIn` + `res.sendCode`; sets active session directly or advances to `SignInOtpStepRoute`. | `[code] ui/auth/AuthSignInSteps.kt:82-158` |
| `auth_signup_password_next_button` | Tap / IME Done | Sets `isCompletingProfile = true`, calls `Clerk.auth.signUp` (splits `suName` into `firstName`/`lastName`), sends email OTP or skips to Step 5. | `[code] ui/auth/AuthSignUpSteps.kt:257-327` |
| `auth_otp_input` / `auth_otp_resend_button` / `auth_otp_open_gmail_button` | Type / Tap | Verifies 6-digit OTP with Clerk, restarts 30s resend timer (`HourglassEmpty` -> `Refresh`), or launches Gmail / default email client. | `[code] ui/auth/AuthSignInSteps.kt:226-497` |
| `auth_avatar_picker_circle` / `auth_avatar_choose_button` | Tap / Pinch-Pan | Opens Gallery (`PickVisualMedia`) / Camera (`TakePicture`) sheet -> `ImageCropEditorDialog`; circle supports pinch-zoom (`1x..5x`) & pan. | `[code] ui/auth/AuthSignUpSteps.kt:435-735` |
| `auth_signup_age_finish_button` / `skip` | Tap | Uploads avatar JPEG, updates Clerk `unsafeMetadata` (`phone`, `phoneNumber`, `birthDate`, `birthday`), reloads user, calls `onAuthSuccess()`. | `[code] ui/auth/AuthRoutesAndState.kt:169-278; ui/auth/AuthSignUpSteps.kt:815-845` |

## 5. Data Binding & Formatting
- `AuthFlowState` preserves values across back navigation (`suName`, `suEmail`, `suPassword`, `suOtp`, `suAvatarUri`, `suPhone`, `suBirthDate` defaulting to `currentYear - 25` on Jan 1) `[code] ui/auth/AuthRoutesAndState.kt:77-103`.
- Password strength bar evaluates 4 criteria + length >=8 (`weak` `PinkPrimary`, `fair` `#F59E0B`, `good` `#3B82F6`, `strong` `#10B981`) `[code] ui/auth/AuthRoutesAndState.kt:158-167; ui/auth/AuthSignUpSteps.kt:366-418`.
- Mapped Clerk error codes route through `getClerkAuthErrorMessage` (`pwned`, `too_short`, `identifier_exists`, `code_incorrect`, `rate_limit`, etc.) `[code] ui/auth/AuthRoutesAndState.kt:288-335`.

## 6. Screen States & Child Modals
- **Lottie One-Shot Field Triggers**: `UseAnimationsLottieIcon` (`mail`, `lock`, `userPlus`, `camera`, `phone`, `calendar`) stays at frame `0` until its field/wheel is pressed or header icon is tapped (`iterations = 1`) `[code] ui/auth/AuthMultiStepComponents.kt:106-169,502-516,568-571; ui/auth/AuthSignUpSteps.kt:144-150`.
- **Modals**: Get Started action `ModalBottomSheet`, Photo Source `ModalBottomSheet`, and `ImageCropEditorDialog` `[code] ui/AuthScreen.kt:349; ui/auth/AuthSignUpSteps.kt:453,611`.

## 7. Tokens & Signature Components
- Signature Wheel: [`CylindricalFeatureWheel`](../../components/wheel-and-orbital-pickers.md); shared [`DateWheelColumn`](../../components/wheel-and-orbital-pickers.md) & [`ImageCropEditorDialog`](../shared/shared-modals-and-pickers.md).
- Welcome background modifies system bars via `WindowCompat` (`lightStatusBars = false`, `lightNavigationBars = true`) and restores on dispose `[code] ui/auth/AuthWelcomeShowcase.kt:90-105`.

## 8. Conduct Links
- Welcome showcase & cylindrical wheel -> `conduct/signature-components.md`, `conduct/motion.md`
- Inline single-shot Lottie icons & forms -> `conduct/inputs-and-forms.md`
- Clerk OTP & async loading states -> `conduct/empty-loading-error.md`

## 9. Resolved Items & Architectural Notes
- **Approved Showcase Dark Island (`OQ-13`)**: `AuthWelcomeShowcase` renders a near-black `#030205` atmospheric upper section with white top bar icons (`lightStatusBars = false`) as an owner-approved dark hero showcase (`conduct/surface-choice.md`) `[owner, code] ui/auth/AuthWelcomeShowcase.kt:96,379`.
- **Cropped Avatar Pan/Zoom Persistence (`OQ-12`)**: `auth_avatar_picker_circle` captures `suAvatarViewportPx`, and `saveAuthProfileToClerkAndComplete` invokes EXIF-aware `renderTransformedAvatarJpeg()` (`600x600`) so Clerk receives the exact interactive pan/zoom framing `[code] ui/auth/AuthSignUpSteps.kt:651-688; ui/auth/AuthRoutesAndState.kt:190-220,360-450`.
- **Post-OTP Backstack (`OQ-12`)**: Navigating past OTP/Password executes `popUpTo(SignUpNameStepRoute) { inclusive = true }`, keeping verified credentials locked behind irreversible progress `[code] ui/AuthScreen.kt:264,283`.
- **Legacy Comment**: `AuthScreen.kt:209` still comments `6: Phone & Birth Date` while Phone (`Step 6`) and Birth Date (`Step 7`) are separate (`SIGN_UP_TOTAL_STEPS = 7`) `[code] ui/AuthScreen.kt:209; ui/auth/AuthSignUpSteps.kt:93`.
