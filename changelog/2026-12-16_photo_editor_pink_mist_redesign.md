# Changelog — 2026-12-16 (Ground-Up Profile Photo Editor Redesign)

## Summary
Completely reimplemented the profile photo editor (`ImageCropEditor.kt` and `ui/photoeditor/*`) from the ground up with a light-theme Piggy Ledger Pink Mist aesthetic (`PinkLightStromalBackground`), bottom-sheet menus, multi-touch gestures, tactile straighten framing ruler, 90° rotate, mirror flip, and 4-corner perspective warp with a live magnifying loupe.

---

## Changes

### 1. Ground-Up Unified Transform & Export Engine (`ui/photoeditor/PhotoEditorBitmapEngine.kt`, `PhotoEditorModels.kt`)
- Built a unified affine transform matrix (`buildDisplayMatrix`) shared between the live Compose preview Canvas and high-resolution JPEG export so crops, 90° rotations, horizontal mirrors, straighten angles, pan offsets, and zoom match pixel-for-pixel.
- Added memory-safe EXIF-normalized bitmap decoding (`loadOrientedBitmap`) with automatic subsampling.
- Implemented automatic straighten cover-scale math (`computeStraightenCoverScale`) so tilting `-45°..+45°` never exposes empty wedges inside the crop frame.
- Added 4-corner perspective rectification (`warpPerspectiveBitmap` via `Matrix.setPolyToPoly`).

### 2. Light Theme Pink Mist UI, Overlays & Bottom Sheets (`ui/ImageCropEditor.kt`, `ui/photoeditor/PhotoEditorControls.kt`, `PhotoEditorOverlays.kt`, `PhotoEditorBottomSheets.kt`)
- Styled over `PinkLightStromalBackground` with frosted white/rose pills, thick rounded L-shaped corner brackets, side midpoint edge bars, rule-of-thirds / 9x9 straighten alignment grid, and optional circular profile avatar guide.
- Implemented `AspectRatioBottomSheet` (`ModalBottomSheet`) featuring all 11 aspect ratios (`Freeform`, `Original`, `Square`, `5:4`, `4:3`, `3:2`, `16:9`, `4:5`, `3:4`, `2:3`, `9:16`) plus the Profile Circle Guide switch.
- Built `StraightenRulerScrubber` (tactile `-45°..+45°` tick ruler with haptic ticks and double-tap `0°` reset), `PerspectiveOverlayCanvas` with 4 draggable corners + circular `+` Magnifier Loupe, `"Tap and hold to see original"` press-compare pill, Undo/Redo history, and pinch/pan/double-tap zoom gestures.

### 3. Localization & Tests (`res/values*/strings.xml`, `test/.../ui/PhotoEditorTest.kt`)
- Added English, Arabic (`values-ar`), and Egyptian Arabic (`values-ar-rEG`) strings for all photo editor tools, aspect presets, framing controls, and bottom-sheet labels.
- Added Robolectric unit and UI tests verifying straighten cover math, perspective warp + export, aspect-locked resize, bottom sheet selection, sub-modes, undo/redo, and final image export.
