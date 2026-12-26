# Hide Onboarding Reviews Step (2026-12-26)

## Summary
Temporarily hid the onboarding reviews/solutions deck (`SolutionsReviewSlide`, page index `14`) behind a single toggle flag so it never appears during onboarding until real user reviews are ready, while preserving all underlying code, strings, drawables, and standalone slide tests intact.

## Changes
- **`app/src/main/java/com/oryno/piggy_ledger/ui/OnboardingScreen.kt`**:
  - Added `internal const val SHOW_ONBOARDING_REVIEWS_SLIDE = false`.
  - Added a defensive guard in `LaunchedEffect(currentPage)` redirecting page `14` to `15` when hidden, and reporting `effectiveTotalSteps = 17` (or `18` when enabled) to analytics.
  - Skipped page `14` forward from page `13` (`GallupInsightSlide`) straight to page `15` (roadmap), and backward from page `15` straight to page `13`.
  - Gated the `SolutionsReviewSlide(...)` branch behind `SHOW_ONBOARDING_REVIEWS_SLIDE` without deleting or modifying the slide code.
  - Adjusted `ProgressNextButton` display step/total count (`17` visible steps while hidden) so the circular progress ring has no skipped segment.
- **`app/src/test/java/com/oryno/piggy_ledger/ui/OnboardingResponsivenessTest.kt`**:
  - Updated the full onboarding flow test to assert `onboarding_reviews_screen` does not exist when `SHOW_ONBOARDING_REVIEWS_SLIDE` is `false` (and still executes the 5-swipe path if flipped back to `true`).
  - Kept the standalone `SolutionsReviewSlide` unit tests intact so the dormant slide remains verified.

## Re-enabling Later
Flip `SHOW_ONBOARDING_REVIEWS_SLIDE` in `OnboardingScreen.kt` from `false` to `true` once real user reviews are populated in `SolutionsReviewComponents.kt` and `strings.xml`.
