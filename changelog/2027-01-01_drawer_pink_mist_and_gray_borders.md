# 4.4.21.2027.01.01 — Pink Mist Drawer Backdrop & Gray Outlines

## Summary
- **[Improved]** Updated the slide-out **Drawer** backdrop (`drawer_backdrop`) with a cached, RTL-aware soft pink mist over a warm off-white alabaster base (`#FCF8FA` → `#F6F0F4` with soft rose/blush radial mist blooms) that preserves smooth GPU drawer animation.
- **[Improved]** Added a crisp `1.5.dp` gray outline (`SlateSubtle`) around the scaled main content card while the drawer is open and strengthened drawer group card borders, profile avatar ring, and row dividers to clear neutral gray (`SlateSubtle` / `SlateBorder`) so borders stand out clearly.

## Files Touched
- `app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerApp.kt`

## Edge Cases to Test
- Open the side drawer in both LTR and RTL (Arabic) and on compact devices: confirm the pink mist illuminates the drawer smoothly without lag, card borders inside the drawer read clearly in gray, and the scaled dashboard card shows a clean gray outline along its border.
