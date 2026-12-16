# Changelog — 2026-12-11 (Floating Top Bars & Full-Bleed Home Screen Icon)

## Summary
Removed the solid white header bars and page titles from both the Subscriptions & Recurring Bills screen and Wealth & Asset Portfolio screen in favor of transparent floating circular capsule components (back button and privacy eye toggle), and scaled `wow.png` to full-bleed so it fills Android home screen icon masks with zero corner gaps.

---

## Changes

### 1. Subscriptions & Recurring Bills (`ui/SubscriptionsScreen.kt`)
- **Transparent Header**: Removed the opaque white container background (`containerColor = Color.Transparent`), allowing the page background to flow continuously without a white header strip.
- **Removed Page Title**: Deleted the redundant top title (`subscriptions_title`).
- **Floating Capsule Controls**: Replaced flat icon buttons with elevated floating circular capsules (`Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.90f), shadowElevation = 2.dp)`) for both the back button (`sub_back_btn`) and privacy mode toggle (`sub_privacy_toggle_button`).

### 2. Wealth & Asset Portfolio (`ui/WealthCommoditiesScreen.kt`)
- **Transparent Header**: Replaced the white top app bar background with `Color.Transparent`.
- **Removed Page Title**: Deleted the top title (`wealth_portfolio_title`).
- **Floating Capsule Controls**: Styled the back button and privacy eye toggle (`wealth_privacy_toggle_button`) as standalone elevated floating circular capsules matching the AI chat and Subscriptions pattern. (Live rates refresh continues to be available right next to the rate cards).

### 3. Full-Bleed Home Screen Icon (`res/drawable/wow.png`)
- **Full-Bleed Mask Fit**: Scaled `wow.png` by ~1.22x so the pink background fills the entire 512×512 canvas across all four corners without transparent squircle corner gaps. When Android home screens apply their circular, squircle, or rounded-rect launcher mask, the icon fits seamlessly with no gaps.
