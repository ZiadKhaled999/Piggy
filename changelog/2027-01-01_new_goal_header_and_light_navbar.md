# 4.4.15.2027.01.01 — New Goal Header & Translucent Light Navigation Bar

## Summary
- **[Improved]** Placed the **"New Goal"** heading directly next to the back chevron button with the subtitle positioned cleanly underneath on the **New Goal** screen.
- **[Improved]** Switched the bottom **FloatingNavBar** from a dark pill to a light frosted translucent ice-blue glass capsule with dark icons, crisp top highlight border, and soft cool-blue backdrop gradient so it stands out cleanly against light app backgrounds without blending in.

## Changes
- **`app/src/main/java/com/oryno/piggy_ledger/ui/CreateGoalScreen.kt`**:
  - Moved the `"New Goal"` heading into the top header `Row` aligned vertically with the chevron back button, keeping the `"What’s the big plan?"` subtitle immediately below it.
- **`app/src/main/java/com/oryno/piggy_ledger/ui/PiggyLedgerApp.kt`**:
  - Replaced the `#1E1E2E` dark pill background and scrim in `FloatingNavBar` with a frosted translucent cool-blue gradient (`#F6FAFF` → `#EAF2FE` → `#DCEAFE` at ~84–88% opacity), specular white/ice-blue hairline border, soft slate-blue ambient shadow, and light mist bottom scrim.
  - Updated unselected `NavBarItem` icon tint to crisp dark navy-slate (`#0F172A` at 78% opacity) while keeping the selected `PinkPrimary` capsule high-contrast with white icon and label.

## Edge Cases to Test
- Open **Goals → Add goal** in English and Arabic (RTL) to verify the chevron + `"New Goal"` header alignment and subtitle spacing.
- Scroll Home, Goals, Loans, Banks, and Insights behind the bottom navigation bar to confirm the light translucent ice-blue bar stays distinct and legible over light surfaces with crisp dark icons.
