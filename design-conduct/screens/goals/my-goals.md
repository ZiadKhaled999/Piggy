# Screen: My Goals (`MyGoalsScreen`)

- **Route / Host**: `Screen.MyGoals` inside `MainContainer` bottom/nav-bar graph `[code] ui/PiggyLedgerApp.kt:559-565`
- **Source Files**: `ui/MyGoalsScreen.kt` (L1–274), `ui/goals/HabitHiveCanvas.kt` (canvas & honeycomb math)
- **Type**: Top-level tab screen (warm alabaster spatial canvas)
- **Owner Tier**: Best-in-class reference screen `[owner]`

## 1. Purpose & Mental Model
Replaces traditional goal card lists with a **Habit Hive** organic honeycomb of floating hexagonal savings cells on warm alabaster (`#F6F5F1`) `[code] ui/MyGoalsScreen.kt:41,87,132`. Users pan freely in 2D across goals, tap-preview, or press-and-hold a cell to charge its glowing progress ring and enter `GoalDetailScreen`.

## 2. Layout Hierarchy
Full-bleed `Box` (`#F6F5F1` `HiveWarmAlabaster`) with three stacked layers `[code] ui/MyGoalsScreen.kt:84-272`:
1. **Canvas Layer (`fillMaxSize`)**:
   - *Empty*: Centered column with `R.drawable.img_no_goals` (`sizeIn max 220.dp`), bold title (`21.sp` ExtraBold `#161B26`), subtitle (`14.sp` Medium `#6B768A`) `[code] ui/MyGoalsScreen.kt:92-130`.
   - *Populated*: `HabitHiveCanvas` receiving dynamically measured `topClearancePx` and `bottomClearancePx` via `onGloballyPositioned` so cells settle between chrome `[code] ui/MyGoalsScreen.kt:80-82,132-142,152-154,222-227`.
2. **Floating Top Chrome (`Alignment.TopCenter`, `statusBarsPadding`, `horizontal = 16.dp, vertical = 8.dp`)** `[code] ui/MyGoalsScreen.kt:146-213`:
   - Left: `44.dp` circle button (`minimumInteractiveComponentSize()`, white 85% alpha, `1.dp` `#E4E0D8` hairline border, `goals_back_button`).
   - Center: `12.sp` SemiBold hint text (`"Press & hold any hive to open"` when populated; `"My Goals"` when empty).
   - Right: `44.dp` squircle (`RoundedCornerShape(14.dp)`, `minimumInteractiveComponentSize()`, white 90%, `ic_eye_open`/`ic_eye_closed`, `goals_privacy_toggle_button`).
3. **Floating Primary CTA (`Alignment.BottomCenter`, `navigationBarsPadding`, `bottom = 92.dp`)** `[code] ui/MyGoalsScreen.kt:216-271`:
   - Positioned `92.dp` above bottom to clear `FloatingNavBar`.
   - `widthIn(max = 410.dp)`, `height = 54.dp`, pill (`RoundedCornerShape(28.dp)`), spot-colored `10.dp` shadow (`#F13B5D` @ 45%), horizontal gradient (`#F13B5D` -> `#F85776`), white `Icons.Default.Add` + `"Add goal"` (`16.sp` Bold `Plus Jakarta Sans`).

## 3. Entry & Exit Routes
- **Entry**: `FloatingNavBar` Goals tab, Dashboard `"See all"` link `[code] ui/DashboardScreen.kt:448`, or app shortcut `"savings_goals"` `[code] ui/PiggyLedgerApp.kt:558-566`.
- **Outgoing**: `onNavigateToGoal(goalId)` -> `Screen.GoalDetail(goalId)`; `onNavigateToCreateGoal()` -> `Screen.CreateGoal`; `onBack()` -> returns to prior tab / start destination.

## 4. Interactive Actions & Controls

| Control / Target | Gesture / Trigger | Response & Navigation | Source |
|---|---|---|---|
| `goals_back_button` (`44.dp` w/ min touch target) | Tap | Calls `onBack()`. | `[code] ui/MyGoalsScreen.kt:158-177` |
| `goals_privacy_toggle_button` (`44.dp` w/ min touch target) | Tap | Toggles `viewModel.togglePrivacyMode(context)`, swapping eye icon & masking hex amounts. | `[code] ui/MyGoalsScreen.kt:193-212` |
| `habit_hive_canvas` cell | Short tap | Triggers haptic bump + `"Hold to open"` Toast feedback (`holdToOpenToastText`). | `[code] ui/MyGoalsScreen.kt:68,135` |
| `habit_hive_canvas` cell | Press & hold | Charges radial ring & commits `onNavigateToGoal(goal.id)` on completion. | `[code] ui/MyGoalsScreen.kt:132-142` |
| `habit_hive_canvas` background | 2D drag pan | Free-scrolls honeycomb viewport bounded inside measured clearances. | `[code] ui/MyGoalsScreen.kt:136-137` |
| `add_goal_button` (`54.dp` height) | Tap | Calls `onNavigateToCreateGoal()`. | `[code] ui/MyGoalsScreen.kt:230-270` |

*See `components/canvases-and-charts.md` (`HabitHiveCanvas`) for hex geometry, press-hold ring timing, and haptics.*

## 5. Data Binding & Formatting
- Collects `viewModel.goals`, `allTransactions`, `isPrivacyModeEnabled`, and `appCurrency` (`collectAsState`) `[code] ui/MyGoalsScreen.kt:55-58`.
- `distributeGoalsIntoHoneycomb(...)` maps goals + summed deposits + `openSavingsLabel` / `completedDoneLabel` into column cells `[code] ui/MyGoalsScreen.kt:70-78`.
- Typography explicitly loads local `R.font.plus_jakarta_sans` for headers, hint, CTA, and empty state `[code] ui/MyGoalsScreen.kt:62-64,114,181,263`.

## 6. Screen States
- **Populated (`goals.isNotEmpty()`)**: 2D pan/hold `HabitHiveCanvas` + `"Press & hold any hive to open"` header hint `[code] ui/MyGoalsScreen.kt:132-142,180`.
- **Empty (`goals.isEmpty()`)**: Warm alabaster centered `img_no_goals` illustration + `"No goals yet"` CTA nudge `[code] ui/MyGoalsScreen.kt:92-130`.
- **Privacy Mode (`isPrivacyMode == true`)**: Swaps icon to `ic_eye_closed` and delegates currency masking to `HabitHiveCanvas` `[code] ui/MyGoalsScreen.kt:134,206`.

## 7. Tokens & Signature Components
- **Tokens**: `colors.json` -> warm alabaster `#F6F5F1`, hive ink `#161B26`, hive muted `#6B768A`, hairline `#E4E0D8`, CTA gradient `#F13B5D`..`#F85776` (screen-local private vals) `[code] ui/MyGoalsScreen.kt:41-46`.
- **Components**: [`HabitHiveCanvas`](../../components/canvases-and-charts.md), floating pill CTA `[code] ui/MyGoalsScreen.kt:230-270`.

## 8. Conduct Links
- Surface warmth exception on spatial canvas -> `conduct/surface-choice.md`
- Press-and-hold safeguard & canvas haptics -> `conduct/haptics.md`, `conduct/inputs-and-forms.md`
- Floating bottom-bar clearance (`92.dp`) -> `conduct/navigation.md`

## 9. Known Gaps & Deltas
- Palette uses screen-private constants (`HiveWarmAlabaster`, `HivePinkStart`, `HivePinkEnd`, `HiveHairline`) rather than `MaterialTheme.colorScheme` `[code] ui/MyGoalsScreen.kt:41-46`.
- Font family `FontFamily(Font(R.font.plus_jakarta_sans))` is instantiated inline per composition (`remember`) instead of shared from `Type.kt` `[code] ui/MyGoalsScreen.kt:62-64`.
- Paywall limit check (`canAddGoal`) is deferred until `CreateGoalScreen` submission rather than gating tap on `add_goal_button` `[code] ui/PiggyLedgerApp.kt:238-247`.
