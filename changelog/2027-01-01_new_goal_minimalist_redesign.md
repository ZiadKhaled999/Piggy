# 4.4.14.2027.01.01 — New Goal Minimalist Redesign

## Summary
- **[New]** Rebuilt the **New Goal** screen (`CreateGoalScreen`) as a 100% clone of the minimalist redesign with a crisp white canvas, subtle top ambient coral glow, clean chevron header, sliding segmented goal-type toggle, quick preset chips, collapsing target amount box, and bottom-pinned CTA button.

## Changes
- **`app/src/main/java/com/oryno/piggy_ledger/ui/CreateGoalScreen.kt`**:
  - Implemented the minimalist layout: white background with top-end `#FFF1F2` radial ambient glow, compact back chevron, `"New Goal"` / `"What’s the big plan?"` hero header, and responsive `520.dp` max width.
  - Added the animated sliding pill segmented control (`Target Goal` / `Open Savings`) with dynamic helper caption.
  - Added the soft-slate goal name field with `#F43F5E` focus ring/halo and interactive quick-preset chips (`Emergency` → `Emergency Fund`, `Travel`, `New Home`, `Car`).
  - Added smooth vertical collapse/expand transition between the large currency-prefixed **Target Amount** input (`30.sp` bold) and the **Flexible Saving** info card when **Open Savings** is selected.
  - Pinned the `#F43F5E` **Let’s Get Saving!** pill button (with arrow icon and soft brand shadow) cleanly above the system navigation bar, preserving validation, analytics, and goal creation behavior.
- **`app/src/main/res/values/strings.xml`, `values-ar/strings.xml`, `values-ar-rEG/strings.xml`**:
  - Updated New Goal copy and added localized preset chip and Flexible Saving strings across English, Arabic, and Egyptian Arabic.

## Edge Cases to Test
- Open **Goals → Add goal** and toggle between **Target Goal** and **Open Savings** to confirm smooth pill sliding and amount/info card transition.
- Tap each preset chip (`Emergency`, `Travel`, `New Home`, `Car`) and confirm the name fills and focuses properly.
- Test keyboard opening (`imePadding()`), validation errors for blank name or invalid target amount, and RTL layout in Arabic.
