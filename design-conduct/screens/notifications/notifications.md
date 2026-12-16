# Screen: Notifications & Announcements (`NotificationsScreen`)

- **Route / Host**: `Screen.Notifications(openNotificationId)` (`PiggyLedgerApp` graph) `[code] ui/Screens.kt:34`, `[code] ui/PiggyLedgerApp.kt:866-874`
- **Source File**: `ui/NotificationsScreen.kt` (L1–348)
- **Type**: Pushed announcements inbox + detail & filter `ModalBottomSheet`s
- **Owner Tier**: Standard push/in-app announcement reader

## 1. Purpose & Mental Model
Displays synced announcements filtered by `All`, `Unread`, or `Read`, softly fading unread cards from rose-tinted `#FFF0F5` to neutral white as they are opened, and supports deep-linking straight to a push-notification detail sheet `[code] ui/NotificationsScreen.kt:61-98,170-229,280-315`.

## 2. Layout Hierarchy
1. **Top Bar (`statusBarsPadding`, `24.dp` horizontal padding)**: `44.dp` white circle Back button (`#E2E8F0` border), `"Announcements"` `24.sp` `FontWeight.ExtraBold` title, and `44.dp` white circle Filter button `[code] ui/NotificationsScreen.kt:100-133`.
2. **Filter & Action Strip**: Active filter caption (`"Showing: All/Unread/Read"`) opposite `PinkPrimary` `"Mark all read"` `TextButton` `[code] ui/NotificationsScreen.kt:135-157`.
3. **List (`LazyColumn`, `12.dp` spacing, `24.dp` bottom padding)**:
   - **`NotificationCard` (`16.dp` radius)**: `0.dp` elevation, `1.dp` border; transitions color channels smoothly (`400ms` tween) between unread (`#FFF0F5` fill, `PinkPrimary` 20% border, white icon disk, `PinkPrimary` icon) and read (white fill, `#F1F5F9` border, `#F8FAFC` icon disk, `#94A3B8` icon) `[code] ui/NotificationsScreen.kt:279-348`.
4. **Empty State**: Centered `64.dp` bell icon (`#CBD5E1`) + `"No announcements yet"` title & subtitle `[code] ui/NotificationsScreen.kt:159-168`.

## 3. Entry & Exit Routes
- **Entry**: Dashboard bell icon or Android push intent carrying `open_notification_id` `[code] ui/NotificationsScreen.kt:61-89`; `[code] MainActivity.kt:600`.
- **Exit**: Top-left Back button pops route (`onBack()`); tapping `"Got it"` or scrim closes open sheets `[code] ui/NotificationsScreen.kt:112-120,219-227`.

## 4. Interactive Actions & Controls

| Control | Trigger | Effect | Source |
|---|---|---|---|
| Back `IconButton` (`44.dp`) | Tap | Navigates back to Dashboard. | `[code] ui/NotificationsScreen.kt:112-120` |
| Filter `IconButton` (`44.dp`) | Tap | Opens Filter `ModalBottomSheet` (`All`, `Unread`, `Read`). | `[code] ui/NotificationsScreen.kt:124-132,231-275` |
| `"Mark all read"` `TextButton` | Tap | Marks every announcement ID read in `NotificationRemoteManager` and local `readIds`. | `[code] ui/NotificationsScreen.kt:148-156` |
| `NotificationCard` | Tap | Marks item read (triggering `400ms` fade) and opens announcement detail `ModalBottomSheet`. | `[code] ui/NotificationsScreen.kt:177-188` |
| Detail `"Got it"` (`56.dp`) | Tap | Closes detail `ModalBottomSheet`. | `[code] ui/NotificationsScreen.kt:219-226` |

## 5. Data Binding & Formatting
- Reacts to `NotificationRemoteManager.notificationUpdates`, loading saved announcements scoped by `(isPremium, region, userEmail, userId)` and marking inbox seen on launch `[code] ui/NotificationsScreen.kt:59-75`.
- Auto-opens matching `openNotificationId`, marks it read immediately, and clears the one-shot ID via `onConsumeOpenNotificationId()` `[code] ui/NotificationsScreen.kt:77-88`.

## 6. Screen States & Child Modals
- **Announcement Detail `ModalBottomSheet`**: `48.dp` pink notification badge, `22.sp` `FontWeight.Black` headline, scrollable-friendly `24.sp` line-height body, and full-width `56.dp` `PinkPrimary` confirmation button `[code] ui/NotificationsScreen.kt:194-229`.
- **Filter `ModalBottomSheet`**: Radio-style option rows with `HorizontalDivider`s and active `PinkPrimary` `Check` icon `[code] ui/NotificationsScreen.kt:231-275`.

## 7. Tokens & Signature Components
- Uses `NavyDark`, `PinkPrimary`, `TextLight` (`tokens/colors.json`) and `animateColorAsState` `400ms` read-fade transition (`tokens/motion.json`) `[code] ui/NotificationsScreen.kt:35-37,280-304`.

## 8. Conduct Links
- Color-fade state confirmation -> `conduct/motion.md`, `conduct/feedback.md`
- Filtered empty state -> `conduct/empty-loading-error.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- Missing `BackHandler` inside `NotificationsScreen` itself (relies on host NavController `popBackStack()`), and zero `testTag(...)` modifiers anywhere `[code] ui/NotificationsScreen.kt:41-348`.
- Top Back and Filter buttons are `44.dp` (`<48.dp` target minimum); furthermore, `AlertDialog`/`Icons.Default.Delete` + `dismissedIds` state is declared (`L50, L92`), yet no UI affordance allows dismissing individual notifications (`dead state` for delete) `[code] ui/NotificationsScreen.kt:50,92,115,127`.
- Uses hardcoded English `contentDescription = "Back"` / `"Filter"` instead of `stringResource(...)` `[code] ui/NotificationsScreen.kt:119,131`.
- Root `Column` has `.statusBarsPadding()` but no `.navigationBarsPadding()`, and background relies on host `Box` color rather than setting an explicit screen surface color `[code] ui/NotificationsScreen.kt:100-105`.
