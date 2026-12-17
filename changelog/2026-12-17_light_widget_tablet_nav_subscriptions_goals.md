# Changelog - Light Widget, Tablet Navigation Bar, Vector Icons & Goal Navigation

## December 17, 2026
- **Financial Rings Widget Light Theme**: Converted `FinancialRingsWidgetRenderer.kt` from dark theme to a clean light theme with a pure white card background (`#FFFFFF`), slate dark text (`#0F172A`), slate subtitle text (`#64748B`), soft light tracks (`#F1F5F9`), and a refined hairline border and date circle shadow.
- **Tablet Floating Navigation Bar**: Added `isTablet` and `isExpanded` breakpoints to `ResponsiveSpec` (`width >= 600.dp`). Constrained the tablet navigation bar pill to `440.dp` width, aligned to `Alignment.BottomEnd` (anchoring to the right in LTR and to the left in RTL automatically) without stretching full-width across tablet screens.
- **Subscriptions View Vector Icons**: Replaced emoji icons (`"🫧 "` and `"📋 "`) on the Bubbles and Cards toggle buttons with Compose Material vector icons (`Icons.Default.BubbleChart` and `Icons.Default.ViewAgenda`).
- **Responsive Tabs Typography**: Updated the Active, Paused, and Archived tab bar in `SubscriptionsScreen.kt` with balanced weights and dynamic font scaling across screen sizes to prevent text clipping or overflow. Also applied responsive tab typography to `LoansFilterTabs` and `GoalDetailScreen` `TabButton`.
- **Dashboard Savings Goals Navigation**: Connected individual saving goal cards in `DashboardScreen.kt` to open the specific goal's detail screen (`onNavigateToGoal(goal.id)`).
