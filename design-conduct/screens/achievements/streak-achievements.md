# Screen: Streak & Achievements (`StreakAchievementsScreen`)

- **Route / Host**: `Screen.StreakAchievements` in `PiggyLedgerApp` navigation graph `[code] ui/Screens.kt:29`, `[code] ui/PiggyLedgerApp.kt:842-847`
- **Source Files**: `ui/StreakAchievementsScreen.kt` (L1–813), `ui/util`/`ui/StreakShareHelper.kt` (`ui/StreakShareHelper.kt:1-1378`)
- **Type**: Pushed celebration & habit-calendar screen + fullscreen share card preview `Dialog`
- **Owner Tier**: Standard gamification & social-share destination

## 1. Purpose & Mental Model
Rewards daily ledger logging by showcasing the user's active streak behind an animated Lottie flame, a month-by-month habit calendar connecting consecutive days into orange capsule pills, and a tiered Canvas-rendered share card preview modal `[code] ui/StreakAchievementsScreen.kt:78-245,465-670`.

## 2. Layout Hierarchy
1. **Root (`Box`, `#F8FAFC`)**: Fullscreen vertical scroll column (`statusBarsPadding`, `navigationBarsPadding`, `8/12.dp` horizontal padding, `40.dp` bottom padding) `[code] ui/StreakAchievementsScreen.kt:99-113`.
2. **Top Bar**: `40.dp` white circular `ArrowBack` button (`#E2E8F0` border) + centered bold `20.sp` title (offset `end = 40.dp` to visually center) `[code] ui/StreakAchievementsScreen.kt:115-146`.
3. **Hero Flame Stack (`190.dp`)**: Two concentric pulsing radial glow rings (`#FF7A00` / `#FFD54F`, `0.96f..1.05f` over `1400ms` reversing tween) behind an infinite `streak.json` Lottie composition (`180.dp`, `"🔥"` `96.sp` fallback) `[code] ui/StreakAchievementsScreen.kt:78-94,151-205`.
4. **Headline & Subtitle**: `30.sp` (`minSp = 22f`) `FontWeight.Black` day count + tier subtitle (`>=7`, `>0`, `0`) `[code] ui/StreakAchievementsScreen.kt:210-237`.
5. **Legend Bar**: White `20.dp`-radius pill card showing Active (`R.drawable.streak`), Frozen (`streak_frozen`), Missed (`streak_missed`), and a `#FFF7ED` Longest Streak chip `[code] ui/StreakAchievementsScreen.kt:242-320`.
6. **Monthly Streak Calendar (`RoundedCornerShape(24.dp)`, white)**:
   - Month switcher header (`<` always enabled, `>` disabled on current month), localized 7-column weekday initials (Arabic `ن..ح` or English `M..S`) `[code] ui/StreakAchievementsScreen.kt:325-414`.
   - 7-column row-based calendar linking contiguous completed columns into `#FFF7ED` horizontal pill tracks (`cellSize <= 38.dp`), while frozen (`#F0F9FF`), missed (`#FEF2F2`), and today (`#FFF7ED` + `2.dp` `#FF7A00` stroke) render circular day cells `[code] ui/StreakAchievementsScreen.kt:419-588`.
7. **Share CTA**: Full-width `56.dp` `#EC4899` pill button (`RoundedCornerShape(32.dp)`) generating a `1080x1280` bitmap and opening the preview modal `[code] ui/StreakAchievementsScreen.kt:593-622`.

## 3. Entry & Exit Routes
- **Entry**: Drawer menu / Dashboard streak chip (`Screen.StreakAchievements`).
- **Exit**: Top-left `onBack()` icon button pops navigation stack; share preview `Dialog` dismisses on scrim tap, hardware back, or close button `[code] ui/StreakAchievementsScreen.kt:121-127,627-708`.

## 4. Interactive Actions & Controls

| Control | Trigger | Effect | Source |
|---|---|---|---|
| Top Bar Back (`40.dp`) | Tap | Invokes `onBack()` to exit screen. | `[code] ui/StreakAchievementsScreen.kt:121-134` |
| Calendar Prev / Next Month (`36.dp`) | Tap | Shifts `displayCalendar` by `-1` / `+1` month (`+1` disabled on current month). | `[code] ui/StreakAchievementsScreen.kt:347-390` |
| Share My Streak (`56.dp`) | Tap | Builds `1080x1280` bitmap via `StreakShareHelper.createStreakImageBitmap` and sets `showShareModal = true`. | `[code] ui/StreakAchievementsScreen.kt:593-622` |
| Preview Backdrop / Close (`36.dp`) | Tap | Dismisses fullscreen share `Dialog`. | `[code] ui/StreakAchievementsScreen.kt:632-708` |
| Share -> Messages (`64.dp` green circle) | Tap | Calls `StreakShareHelper.shareToMessages` (`ACTION_SEND` + `FileProvider` PNG + `sms_body`). | `[code] ui/StreakAchievementsScreen.kt:723-738` |
| Share -> Save Image (`64.dp`) | Tap | Saves PNG to `Pictures/PiggyLedger` via `MediaStore` (Q+) or external storage and shows `Toast`. | `[code] ui/StreakAchievementsScreen.kt:750-770` |
| Share -> More (`64.dp`) | Tap | Opens native Android share chooser (`ACTION_SEND`, `image/png`). | `[code] ui/StreakAchievementsScreen.kt:782-796` |

## 5. Data Binding & Formatting
- Collects `viewModel.streakCount`, reads frozen/action dates and longest streak from `StreakManager`, and resolves share quotes randomly per category (`id = 8` active vs `10` inactive) from JSON assets (`StreakManager.getStreakMessagesAsset`) `[code] ui/StreakAchievementsScreen.kt:66-73,427`; `[code] ui/StreakShareHelper.kt:1314-1354`.
- `StreakShareHelper.createStreakImageBitmap` branches at `streakCount >= 7` (`createBalloonStreakBitmap`) vs starter (`1..6`, `createStarterStreakBitmap`), even though `drawStarfield` & `drawCosmicStatementBox` cosmic Tier 3 helpers also exist in the same helper `[code] ui/StreakShareHelper.kt:29-34,1114-1219`.

## 6. Screen States & Child Modals
- **Zero / Active / >=7 Streak Copy**: Switches subtitle copy across 3 thresholds and flips calendar cell states between completed flame, frozen badge, missed badge, today ring, and future neutral number `[code] ui/StreakAchievementsScreen.kt:228-236,521-579`.
- **Share Preview `Dialog` (`usePlatformDefaultWidth = false`)**: Dark `0.65f` scrim housing centered `0.85f` width `1080:1280` card preview above a `32.dp` top-rounded white action sheet (Messages, Save Image, More) `[code] ui/StreakAchievementsScreen.kt:627-812`.

## 7. Tokens & Signature Components
- Lottie asset `streak.json` + infinite `flameScale` pulse (`components/loading-and-backgrounds.md`, `assets/fonts-and-lottie.md`) `[code] ui/StreakAchievementsScreen.kt:78-94`.
- Uses hardcoded slate/orange/pink hexes (`#F8FAFC`, `#FF7A00`, `#FFD54F`, `#EC4899`, `#FFF7ED`) rather than `Theme.kt` `[code] ui/StreakAchievementsScreen.kt:102,163,502,603`.

## 8. Conduct Links
- Share dialog & toast feedback -> `conduct/feedback.md`, `conduct/surface-choice.md`
- Arabic weekday RTL/localization -> `conduct/responsive.md`

## 9. Known Gaps & Owner-vs-Code Deltas
- Zero `testTag(...)` modifiers exist anywhere in `StreakAchievementsScreen.kt`, hindering automated UI testing `[code] ui/StreakAchievementsScreen.kt:1-813`.
- Touch targets below `48.dp`: top back `IconButton` is `40.dp` (`L124`), month chevrons are `36.dp` (`L353, L381`), and share modal close `IconButton` is `36.dp` (`L699`); additionally month chevron `Icon`s pass `contentDescription = null` (`L357, L385`) `[code] ui/StreakAchievementsScreen.kt:124,353-387,699`.
- `StreakShareHelper` includes Tier 3 cosmic canvas helpers (`drawStarfield`, `drawCosmicStatementBox`), yet `createStreakImageBitmap` only routes between Starter (`<7`) and Balloon (`>=7`) `[code] ui/StreakShareHelper.kt:29-34,1114-1219`.
- Save-to-gallery relies on `Toast.makeText` instead of app-wide `ToastUtil`/snackbar host `[code] ui/StreakAchievementsScreen.kt:757-759`.
