# 4.4.13.2027.01.01 — Subscription Details: Archive & Delete Confirmation Sheet

## Summary
- **[Improved]** Replaced the **Pause** and **Cancel & Archive** buttons on **Subscription Details** with **Archive** (or **Reactivate** for archived plans so users can return to them later) and **Delete**.
- **[New]** Wired **Delete** on both **Subscription Details** and the subscription options sheet to open a minimalist **Delete Subscription** confirmation bottom sheet (matching the Delete Goal bottom sheet) requiring the user to type the subscription name before confirming permanent deletion.
- **[Improved]** Removed the **Pause** action from the subscription options bottom sheet and hid the **Paused** tab when there are no paused subscriptions, keeping **Active** and **Archived** front and center.

## Changes
- **`app/src/main/java/com/oryno/piggy_ledger/ui/SubscriptionDetailScreen.kt`**:
  - Removed the Pause/Resume action buttons from the Subscription Details actions row and replaced the two-button layout with **Archive** (or **Reactivate** when already archived) alongside a destructive **Delete** button (`sub_detail_delete_button`).
  - Redesigned `SubscriptionDeleteBottomSheet` to match `GoalDetailScreen`'s Delete Goal bottom sheet: clean white sheet with drag handle, centered title, `PinkPrimary` subscription name with copy icon button, warning message, name confirmation text field (`delete_sub_confirm_input`), and full-width red delete confirmation button (`confirm_delete_sub_button`).
- **`app/src/main/java/com/oryno/piggy_ledger/ui/SubscriptionsScreen.kt`**:
  - Removed the Pause row from `SubscriptionOptionsBottomSheet` for active subscriptions and wired its Delete action to `SubscriptionDeleteBottomSheet`.
  - Hid the `Paused` capsule tab in `AccountsStyleCapsuleTabBar` whenever `pausedCount == 0` (with automatic fallback to `Active` if empty).
- **`app/src/main/res/values/strings.xml`, `values-ar/strings.xml`, `values-ar-rEG/strings.xml`**:
  - Renamed `sub_archive` to `"Archive"` / `"أرشفة"` and updated archive descriptions to reflect restoring later.
  - Added full Arabic translations for `sub_confirm_delete_title`, `sub_confirm_delete_msg`, `sub_confirm_delete_hint`, `delete_sub_confirm_placeholder`, `toast_sub_deleted`, and `toast_sub_archived`.

## Edge Cases to Test
- Open an active subscription's details screen and confirm only **Archive** and **Delete** buttons appear.
- Tap **Archive**, confirm the subscription moves to **Archived**, and confirm the detail screen flips to **Reactivate** + **Delete** so you can restore it later.
- Tap **Delete** on Subscription Details (and from the subscription options sheet), type an incorrect name (Delete stays disabled), copy/type the exact subscription name (case-insensitive), and tap **Delete** to confirm permanent deletion and navigation back.
- Verify English, Arabic (`ar`), and Egyptian Arabic (`ar-rEG`) strings in the sheet and detail buttons.
