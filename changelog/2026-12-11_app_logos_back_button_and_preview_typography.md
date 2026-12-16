# Changelog — 2026-12-11 (App Logos Back Button & Preview Typography)

## Summary
Added the persistent back button to the main App Logos wheel screen, moved the preview title and subtitle down by ~100 physical pixels on the reviewing screen, and made the preview subtitle bolder with richer contrast.

---

## Changes

### 1. Persistent Back Button (`ui/AppLogosScreen.kt`)
- **Shared Top-Level Back Chevron**: Promoted the circular back button (`app_logos_back_button`) to the root `BoxWithConstraints`, placing it at `(x = 12.dp, y = statusBarTopDp + 20.dp)`.
- **Screen 1 Navigation**: On the App Logos wheel screen, clicking the back button navigates back out via `onBack()`.
- **Screen 2 Close Preview**: On the phone preview reviewing screen, clicking the back button closes the preview and smoothly returns to the parallax wheel (`PageTransitionState.CLOSING`).
- **Header Padding**: Added `60.dp` horizontal padding to the wheel screen's centered title/subtitle column so it maintains clear spacing with the back button.

### 2. Preview Typography & Layout (`ui/AppLogosScreen.kt`)
- **Downshifted Title & Subtitle**: Shifted the preview title and subtitle column down by `with(density) { 100f.toDp() }` (~100 physical pixels) below the phone mockup for better vertical balance and breathing room.
- **Bolder Subtitle**: Increased the subtitle weight to `FontWeight.Bold`, deepened its text color to `Color(0xFF374151)`, and adjusted sizing to `13.sp` / `17.sp` for crisp readability.
- **Adaptive Phone Mockup Sizing**: Calibrated mockup top position and width to ensure proportional framing across both standard and compact screen heights.

### 3. Verification & Tests (`AppLogosScreenTest.kt`)
- Added assertions confirming `app_logos_back_button` is rendered on Screen 1 and triggers `onBack()`.
- Verified that on Screen 2 the back button closes the preview back to the wheel without popping the route.
- Verified all unit and Robolectric tests pass (`AppLogosScreenTest`).
