# Changelog — 2026-12-16 (Biometric Lock Screen Pink Safe Vault Canvas)

## Summary
Replaced the static `img_piggy_hello` mascot image on the biometric timeout lock screen with `PinkSafeVaultCanvas`, a 1:1 Jetpack Compose `Canvas` clone of the Pink Safe Vault animation (`#0E1113` dark canvas, pink 2.5D vault body & dial, floating cream document & dashed `$` coin pull-in during the 1.3s open stage, 0.7s door-closing and `easeOutBack` cream padlock pop transition, and tap-to-replay behavior).

---

## Changes

### 1. Cloned Vault Animation Canvas (`ui/PinkSafeVaultCanvas.kt`)
- Implemented the full 2.0-second vault locking animation (`1.3s` stage 1 open vault + `0.7s` door close & padlock pop) stopping on the locked state until tapped to replay from `0s`.
- Matched the exact palette (`#0E1113`, `#FF5CA8`, `#FF8CC2`, `#D83B84`, `#FCF7EE`, `#FFF0F7`), stroke weights, `easeInOutCubic` / `easeOutBack` curves, dial rotation (`-0.52` to `-2.38 rad`), 2.5D door thickness collapse, and responsive `420 x 340` design scaling.

### 2. Biometric Lock Screen (`ui/BiometricLockScreen.kt`, `MainActivity.kt`, `res/values*/strings.xml`)
- Extracted `BiometricLockScreen` replacing the static `img_piggy_hello` `Image` with `PinkSafeVaultCanvas` framed in a `24.dp` rounded `420:340` container above the title, privacy subtitle, and biometric unlock CTA.
- Added scrollable container support for compact/landscape screens and localized accessibility descriptions (`biometric_vault_animation_desc`) in `values`, `values-ar`, and `values-ar-rEG`.

### 3. Tests (`test/.../ui/PinkSafeVaultCanvasTest.kt`)
- Added Robolectric Compose UI tests covering compact `w320dp-h580dp` layout, Arabic RTL rendering, 2.0s animation + click-to-replay, touch target sizes (`>= 48.dp`), and biometric unlock button callback.
