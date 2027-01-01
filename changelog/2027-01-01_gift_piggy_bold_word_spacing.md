# 4.4.12.2027.01.01 — Gift Piggy Bold Brand Spacing Fix

## Summary
- **[Fixed]** Restored missing spaces and added balanced visual breathing padding on both edges of the bold brand word (`Piggy` / `بيجي`) in the **Gift Piggy** card on the **About** screen.

## Root Cause
- Android's XML `<string>` compiler strips unquoted trailing and leading whitespace from `gift_piggy_lid_prefix` and `gift_piggy_lid_suffix`, causing `drawLidCardText` in `GiftPiggyCard.kt` to draw `"Gift"`, `"Piggy"`, and `"to someone you"` flush against one another with zero spacing.

## Changes
- **`app/src/main/java/com/oryno/piggy_ledger/ui/components/GiftPiggyCard.kt`**:
  - Trims `lidPrefix`, `lidBrand`, `lidSuffix`, and `lidLine2` defensively before measurement and drawing.
  - Computes an explicit `edgeGap` (`regPaint.measureText(" ") + fontSize * 0.15f`) around both sides of `lidBrand`, accounting for both gaps in `totalLine1W` auto-scaling and applying them symmetrically in both LTR and RTL layouts.

## Edge Cases to Test
- Open **About** in English (LTR) and Arabic (RTL) and verify `"Piggy"` / `"بيجي"` has clean, even spacing on both sides without crowding adjacent regular text or colliding with the pink ribbon.
