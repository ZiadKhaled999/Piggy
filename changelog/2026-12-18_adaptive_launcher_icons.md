# Adaptive Launcher Icons (2026-12-18)

## Summary
Converted all six dynamic launcher icon aliases and the default launcher icon into proper Android `<adaptive-icon>` resources so every logo fills circular and shaped home-screen masks cleanly without borders or awkward clipping.

## Changes
- **Seamless full-bleed foreground art (`res/drawable-xxxhdpi/`)**:
  - Moved `ic_launcher_wow_art.png` and `ic_launcher_haa_art.png` (432×432, matching the 108dp adaptive icon canvas at xxxhdpi) into `res/drawable-xxxhdpi/` to avoid unintended density upscaling.
- **Adaptive background & foreground layers (`res/drawable/`)**:
  - Added vertical gradient backgrounds: `ic_launcher_wow_bg.xml` (`#F3C9D3` → `#DE8B97`), `ic_launcher_haa_bg.xml` (`#FDE0EF` → `#D97EB5`), and `ic_launcher_blush_bg.xml` (`#FFF4F8` → `#FBD5E5`).
  - Added safe-zone centered `<layer-list>` foregrounds preserving native aspect ratios for transparent mascot cutouts: `ic_launcher_weird_fg.xml` (`58dp × 58dp`), `ic_launcher_classic_fg.xml` (`61dp × 58dp`), `ic_launcher_search_fg.xml` (`60dp × 55dp`), and `ic_launcher_swim_fg.xml` (`59dp × 59dp`).
  - Updated default `ic_launcher_background.xml` (replacing transparent `#00000000`) and `ic_launcher_foreground.xml` (replacing squircle `lchr_logo_fit`) to match the default enabled `Wow` icon.
- **Adaptive icon definitions (`res/mipmap-anydpi-v26/`)**:
  - Added `ic_launcher_wow.xml`, `ic_launcher_haa.xml`, `ic_launcher_weird.xml`, `ic_launcher_classic.xml`, `ic_launcher_search.xml`, and `ic_launcher_swim.xml`.
  - Updated `ic_launcher.xml` and `ic_launcher_round.xml`, removing the `<monochrome>` layer that pointed to the opaque foreground.
- **Manifest (`app/src/main/AndroidManifest.xml`)**:
  - Updated `android:icon` and `android:roundIcon` on all six `<activity-alias>` entries (`.MainActivityWow`, `.MainActivityHaa`, `.MainActivityWeird`, `.MainActivityClassic`, `.MainActivitySearch`, `.MainActivitySwim`) to reference `@mipmap/ic_launcher_*` without renaming any alias classes.
- **Legacy mipmap fallbacks (`res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/`)**:
  - Regenerated square `ic_launcher.png`, circularly masked RGBA `ic_launcher_round.png`, and fallback PNGs for all six alternate icons (`ic_launcher_{wow,haa,weird,classic,search,swim}.png`) to support `minSdk 24` and non-adaptive contexts.
  - Preserved all original in-app drawables (`wow`, `haa`, `weird`, `classic`, `search_logo`, `swim_logo`, `lchr_logo_fit`).
