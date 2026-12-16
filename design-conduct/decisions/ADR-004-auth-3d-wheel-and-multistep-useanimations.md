# ADR-004: Auth 3D Cylindrical Wheel, Multi-Step Clerk Flow & One-Shot Lottie Icons

- **Status**: Accepted (`OQ-12` Avatar Crop Resolved)
- **Date / Era**: 2026-12-10 (`versionCode 833`, `versionName "4.4.6.20261210"`)
- **Sources**: `[owner-doc: changelog/2026-12-10_3d_wheel_scale_and_version_bump.md]`, `[code] app/build.gradle.kts:23-24`, `[code] ui/AuthScreen.kt:90-485`, `[code] ui/auth/AuthWelcomeShowcase.kt:90-308`, `[code] ui/auth/CylindricalFeatureWheel.kt:98-324`, `[code] ui/auth/AuthMultiStepComponents.kt:106-740`, `[code] ui/auth/AuthRoutesAndState.kt:190-460`, `[code] ui/auth/AuthSignUpSteps.kt:93-907`, `[git: NOT FOUND]`

## Context
Authentication evolved from combined multi-field forms into a high-impact dark-rose showcase followed by calm single-intent steps matching minimal Pinterest-style onboarding pacing in PiggyUI colors (`[inferred]`, `[code]`). Additionally, early `CylindricalFeatureWheel` sizing felt underscaled on the Welcome canvas (`[owner-doc: changelog/2026-12-10_3d_wheel_scale_and_version_bump.md]`).

## Decision
1. **Scaled 3D Feature Wheel (`+13%`)**: Enlarge `CylindricalFeatureWheel` stage (`256/324.dp`), slot heights, center pills, radial scale, and vector icons by ~`13%` across standard and compact viewports, pairing horizontal C-arc projection (`rotationX`) with `BlendMode.DstIn` edge dissolve (`[owner-doc: changelog/2026-12-10_3d_wheel_scale_and_version_bump.md]`, `[code] ui/auth/CylindricalFeatureWheel.kt:98-324`).
2. **Nested Multi-Step `NavHost` Architecture**: Split Sign-In (`2` steps: Email -> 6-digit OTP) and Sign-Up (`7` steps: Name -> Email -> Password -> OTP -> Avatar -> Phone -> Inline Birth Date) inside `AuthMultiStepScaffold` (`maxWidth 520.dp`, `AuthSegmentedProgressBar`, `280ms` horizontal slide + fade) (`[code] ui/AuthScreen.kt:135-343`, `[code] ui/auth/AuthMultiStepComponents.kt:173-378`).
3. **One-Shot `UseAnimations` Lottie Micro-Icons**: Animate vector badges (`mail`, `lock`, `userPlus`, `camera`, `phone`, `calendar`) from frame `0` for **`1` iteration only** when their field or badge is tapped—never infinite looping (`[code] ui/auth/AuthMultiStepComponents.kt:106-169,502-544`).
4. **Separate Phone & Inline Age Wheel + Cropped Avatar Upload (`OQ-12`)**: Isolate Phone Entry (Step 6) and Birthday Selection (`AuthInlineBirthDateWheel`, 3-column `DateWheelColumn`, Step 7) into standalone screens synced to Clerk `unsafeMetadata` (`[code] ui/auth/AuthMultiStepComponents.kt:632-740`, `[code] ui/auth/AuthSignUpSteps.kt:796-907`), and flatten `suAvatarScale` / `suAvatarOffset` / `suAvatarViewportPx` via EXIF-aware `renderTransformedAvatarJpeg()` (`600x600`) before calling `setProfileImage` (`[code] ui/auth/AuthRoutesAndState.kt:190-220,360-450`).

## Evolution & Evidence
- Pre-2026-12-10 commits dividing Sign-Up from combined Name/Email/Password + combined Phone/Birthday into 7 individual steps are missing (`[git: NOT FOUND]`), though `AuthScreen.kt:209` still retains a legacy comment `6: Phone & Birth Date` (`[code]`).
- `versionCode` bumped to `833` / `versionName "4.4.6.20261210"` alongside the second `CylindricalFeatureWheel` scale increase (`[owner-doc: changelog/2026-12-10_3d_wheel_scale_and_version_bump.md]`, `[code] app/build.gradle.kts:23-24`).

## Consequences & Intent
- **Positive**: Single-intent auth screens paired with on-click Lottie feedback feel playful without overwhelming the form, and Clerk avatars accurately match interactive pan/zoom preview framing (`[owner, code]`).
- **Irreversible OTP Backstack**: Post-OTP `popUpTo(SignUpNameStepRoute) { inclusive = true }` intentionally keeps Steps 1–4 locked once verified (`[code] ui/AuthScreen.kt:264,283`).
