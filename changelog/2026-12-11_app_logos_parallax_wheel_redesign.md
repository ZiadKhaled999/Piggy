# Changelog — 2026-12-11 (App Logos Parallax Wheel & Phone Preview Redesign)

## Summary
Cloned the interactive Logos Parallax Scroll & Phone Preview HTML design into `AppLogosScreen.kt`, replacing the mock vector icons with Piggy Ledger's real app logo drawables, changing the wheel header title to **App Logos**, applying the existing `PinkLightStromalBackground` top and bottom mist to the second preview screen, and preserving the native app icon save/paywall behavior.

---

## Changes

### 1. Screen 1 — Interactive Parallax Wheel (`ui/AppLogosScreen.kt`)
- **Exact Visual & Physics Clone**: Implemented the vertical gradient backdrop (`#FDFBFC` → `#FAF8FA` → `#FDF4F8`), counter-scrolling mist-pink edge circles (`row in -2..2`), inertial vertical drag/fling + tap-to-step/open physics, and top dome fade header.
- **Real App Logo Assets**: Wired `AppIconHelper.AVAILABLE_ICONS` (`haa`, `weird`, `classic`, `wow`, `search_logo`, `swim_logo`) directly into the circular white wheel cards with soft drop shadows instead of mock vector art.
- **Header Copy**: Replaced `"Icons"` with localized **App Logos** (`R.string.big_logo_logos`) paired with `R.string.app_logos_wheel_subtitle`.

### 2. Screen 2 — Liquid Oil Splash & Phone Preview (`ui/AppLogosScreen.kt`)
- **Liquid Oil Splash Transition**: Cloned the 64-lobe organic splash wave expansion, pink crest ring, and 26 density-scaled splash droplets when tapping the centered logo circle, plus `BackHandler` and top-left chevron back navigation to return to the wheel.
- **Top & Middle-Bottom Background Mist**: Clipped `PinkLightStromalBackground` inside the expanding splash path so Screen 2 features the exact same upper and lower pink thermal mist as the previous App Logos screen.
- **Phone Mockup & Native Save Behavior**: Cloned the dark phone frame, dynamic island pill, 3×4 icon grid with the selected icon highlighted at `(row=1, col=1)`, preview title/subtitle, and `#111827` pill button (`save app logo`) wired to the app's existing `onApplyIcon` flow (Piggy Pro paywall gate, `setSelectedAppIcon`, restart toast, and `AppIconHelper.applyAppIcon`).

### 3. Localization & Tests (`res/values*/strings.xml`, `test/.../ui/AppLogosScreenTest.kt`)
- Added `app_logos_wheel_subtitle` and `app_logos_preview_title` across English, Arabic (`values-ar`), and Egyptian Arabic (`values-ar-rEG`), and updated `app_logos_save_cta` to `"save app logo"`.
- Updated `AppLogosScreenTest` to verify the parallax wheel, splash transition to Screen 2, phone preview selection, save callback, back navigation, compact (`320×580dp`), and Arabic RTL layouts.
