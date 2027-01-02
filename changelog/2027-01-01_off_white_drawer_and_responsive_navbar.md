# 4.4.19.2027.01.01 — Off-White Drawer Theme & Responsive Small-Device Navbar

## Summary
- **[Improved]** Restyled the slide-out **Drawer** backdrop from dark navy/indigo to a warm off-white alabaster gradient (`#F8F7F3` → `#F0EEE8`) with crisp pure-white grouped cards (`#FFFFFF`), `NavyDark` typography, `TextLight` secondary email text, soft rose **Sign Out** button (`#FFF1F2`), and GPU-driven shadow elevation on the scaled main screen card.
- **[Improved]** Upgraded `FloatingNavBar` and `NavBarItem` responsiveness for smaller devices (`< 335dp`, `< 365dp`, `< 410dp`, compact heights `< 640dp`), scaling label font sizes (with length and system `fontScale` clamping), icon sizes, capsule corner radii, item gaps, and horizontal/vertical paddings while preserving `48.dp` touch targets.

## Files Touched
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerApp.kt`
- `app/src/test/java/com/oryno/piggy_ledger/ui/NavBarResponsiveTest.kt` (new)

## Edge Cases to Test
- Open the side drawer from the dashboard: confirm the off-white backdrop, white grouped cards, readable dark typography, and clean shadow separation behind the scaled main screen.
- Switch tabs across **Home**, **Goals**, **Loans**, **Banks**, **Insights**, and **AI** on a narrow (`320–360dp`) or short (`< 640dp`) screen and with larger system font sizes in both English and Arabic: confirm labels shrink cleanly without clipping or cramping unselected tabs.
