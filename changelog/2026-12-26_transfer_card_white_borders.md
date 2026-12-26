# Transfer Card White Inner Borders (2026-12-26)

## Summary
Changed the inner border color on the Transfer screen cards from soft gray to pure white so it blends seamlessly with the white core of each card while keeping the red border on overdraft errors.

## Changes
- **`ui/TransferMoneyScreen.kt`**: Updated `TransferBorderSubtle` from `Color(0xFFE5E7EB).copy(alpha = 0.75f)` to `TransferSurfaceWhite` (`Color.White`), affecting the **From**, **To**, **Exchange Rate**, and **Receipt Summary** cards.
- The overdraft warning border (`TransferRedCardBorder`) remains red when the entered amount exceeds the available balance.
