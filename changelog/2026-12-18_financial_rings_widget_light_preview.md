# Financial Pulse Rings Widget Light Theme & Empty State (2026-12-18)

## Summary
Updated the Android widget catalog preview to match the light theme, darkened the unfilled ring track color for clear contrast on the white card, and hid `0%` labels next to metrics that have no real data yet.

## Changes
- **Light-theme widget catalog preview (`res/drawable/ic_preview_financial_rings.xml`)**:
  - Replaced the dark obsidian background (`#111214`) and border (`#232429`) with white (`#FFFFFF`) and light slate border (`#E2E8F0`).
  - Updated placeholder bars (`#0F172A` / `#64748B`), accent colors (`#EAB308`, `#16A34A`, `#F43F5E`), and unfilled ring tracks (`#CBD5E1`) to match the live light widget.
- **Light-theme background shape (`res/drawable/bg_financial_rings_widget.xml`)**:
  - Updated from dark obsidian to `#FFFFFF` with `#E2E8F0` stroke.
- **Darker unfilled tracks & conditional percentages (`widget/FinancialRingsWidgetRenderer.kt`)**:
  - Changed `TRACK_BG` from faint `#F1F5F9` to `#CBD5E1` so unfilled/remaining ring areas are clearly visible against the white background.
  - Darkened the `0`-progress tip label color to `#334155` for legible contrast on the darker gray track.
  - Added `showPct` to `MetricRowSpec` (true only when the metric's absolute amount is greater than `0`), hiding `0%` next to Income, Savings, and Spending until a real non-zero value is recorded.
  - Updated row width measurement so amounts without a visible percentage use the full column width without shrinking unnecessarily.
