# Changelog — 2026-12-10 (3D Feature Wheel Scale & App Version Bump)

## Summary
Scaled up the interactive 3D cylindrical feature wheel on the welcome showcase screen for stronger visual presence across standard and compact viewports, and incremented the Android app version.

---

## Changes

### 1. 3D Cylindrical Feature Wheel (`ui/auth/CylindricalFeatureWheel.kt`)
- Scaled up standard viewport dimensions by ~13%: `stageHeight` (`288.dp` -> `324.dp`), `iconSize` (`56.dp` -> `64.dp`), `labelSize` (`44.sp` -> `50.sp`), `radiusDp` (`150.dp` -> `170.dp`), `rowHeight` (`86.dp` -> `98.dp`), icon-to-label shift (`iconSize + 18.dp`), and drag divisor (`70.dp` -> `80.dp`).
- Scaled up compact viewport dimensions proportionally while preserving vertical breathing room on small screens: `stageHeight` (`232.dp` -> `256.dp`), `iconSize` (`46.dp` -> `52.dp`), `labelSize` (`36.sp` -> `40.sp`), `radiusDp` (`120.dp` -> `134.dp`), `rowHeight` (`74.dp` -> `84.dp`), and drag divisor (`62.dp` -> `70.dp`).
- Adjusted 3D perspective depth (`1040.dp` -> `1140.dp`) and icon entrance offset (`-14.dp` -> `-16.dp`) to match the larger wheel geometry.

### 2. App Version (`app/build.gradle.kts`)
- Incremented `versionCode` from `832` to `833`.
- Updated `versionName` from `"4.4.5.20261210"` to `"4.4.6.20261210"`.
