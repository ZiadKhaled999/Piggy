# Security Carousel Redesign & Responsive Account Identifiers Search Placeholder (2026-12-26)

## Summary
Redesigned the Security screen as an exact, silky-smooth Jetpack Compose clone of the attached `Scooped_Vivid_Pink_Card_Mist_0f6753d7.html` vertical expressive carousel, and made the Account Identifiers search bar placeholder scale dynamically to the available field width.

## Changes
- **Account Identifiers Responsive Search Placeholder (`ui/Responsive.kt`, `ui/SettingsScreen.kt`)**:
  - Added pure `calculateSearchPlaceholderFontSize(availableWidthDp, text, ...)` accounting for leading-icon/padding chrome and glyph width factors (Latin & Arabic).
  - Wrapped the Account Identifiers `OutlinedTextField` in `BoxWithConstraints` with `maxLines = 1, overflow = TextOverflow.Ellipsis` and `testTag("account_identifiers_search_input")`.
- **Security Expressive Carousel Redesign (`ui/SecurityCarouselScreen.kt`, `ui/SettingsScreen.kt`, `strings.xml`)**:
  - Cloned the HTML palette (`#FFFFFF`, `#F8F9FB`, `#EFF1F5`, `#181A1F`, `#6E737D`, `#E4E7ED`, `#D8DCE4`, `#DC2626`, `#DB2777`, `rgba(24,26,31,0.06)`).
  - Added GPU-friendly scooped pink mist washes using multi-stop radial + vertical gradients (zero heavy blur allocations).
  - Implemented frame-driven vertical spring carousel physics (`HERO_RATIO = 0.80f`, `GAP = 10.dp`, `STIFFNESS = 148f`, `DAMPING = 22f`, `AUTO_ADVANCE_MS = 3500f`, smoothstep geometry, vertical wraparound, compressed/hero crossfade, and parallax emblem).
  - Implemented exact one-shot Canvas SVG emblem animations matching the HTML paths: Clock (ring draw + minute/hour sweep), Fingerprint (9-path staggered ridge draw + dot), and Eye (blink + pupil glance + diagonal slash).
  - Added per-card `56dp x 4dp` auto-advance progress bar, interactive bottom pagination pill, swipe guidance note (`security_carousel_swipe_hint` in `en`, `ar`, `ar-rEG`), drag velocity snapping, tap-to-focus compressed cards, and direct tap/chevron navigation.
  - Preserved exact test tags (`security_lock_timeout_card`, `security_biometric_lock_card`, `security_screen_protection_card`).
- **Tests**:
  - Updated `SecuritySubScreensTest.kt` for carousel hero/compressed geometry, pagination dot switching, and narrow `320dp` layout.
  - Added `searchPlaceholder_scalesAcrossNarrowStandardAndTabletWidths` in `ResponsiveTitleSizeTest.kt`.
