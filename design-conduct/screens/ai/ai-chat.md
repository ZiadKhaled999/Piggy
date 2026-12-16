# Screen: AI Chat & History (`AiChatScreen`, `ChatHistoryFullScreen`)

- **Route / Host**: `Screens.AiChat.route` (`"ai_chat"`) via bottom bar tab & Dashboard/Services entry `[code] Screens.kt`, `[code] ui/AiChatScreen.kt:186`
- **Source Files**:
  - `ui/AiChatScreen.kt` (L1–4631): `AiChatScreen` (L186–952), `ChatHistoryFullScreen` (L1036–1862), `ThinkingIndicator` (L1939–1988), `ClaudeToolStepCard` (L1991–2156), `ToolCallActivityCard` (L2159–2402), `LiveAssistantStreamingItem` (L2405–2466), `EmptyChatState` (L2482–2680), `ChatMessageItem` (L2813–3197), `FormattedMarkdownText` (L3200–3444), `SwipeableLedgerTable` (L3726–4017), `ConnectionErrorCard` (L4407–4486)
  - `ui/chat/AiCollapsibleComponent.kt` (L1–408): `AiCollapsibleComponentCard` (L81–233) & `resolveAiBlockHeaderMeta` (L236–400)
  - `ui/chat/AiRichVisualBlocks.kt` (L1–1315): `LoanContactsCard` + `LoanContactDetailSheet` (L91–490), `GoalHivesCard` + `GoalHiveDetailSheet` (L630–950), `AccountLeaderboardCard` + `AccountRankDetailSheet` (L960–1270)
  - `ui/chat/AiAnalyticsAndStreakBlocks.kt` (L1–1069): `InsightsChartCard`, `ScenarioForecastCard`, `StreakHeroCard`, `StreakCalendarCard`
  - `ui/chat/AiInvestmentsAndCommodityBlocks.kt` (L1–1100): `InvestmentsTableCard`, `CommodityLivePurityChartCard`
  - `ui/chat/AiSubscriptionCardsBlock.kt` (L1–560): `SubscriptionCardsBlockView`
  - `ui/LiveActionTtsPlayerBar.kt` (L1–236): orphaned TTS waveform bar (`0` callers in `ui/`) `[code] LiveActionTtsPlayerBar.kt:61`
- **Type**: Full-screen editorial chat surface + slide-over `ChatHistoryFullScreen` + 6 `ModalBottomSheet`s + 1 `AlertDialog` `[code] ui/AiChatScreen.kt:800,913,1506,1614,1730,1779`
- **Owner Tier**: Specialty editorial AI studio (distinct from rose-on-slate ledger tabs) `[code] ui/AiChatScreen.kt:166-182`

## 1. Purpose & Mental Model
Conversational financial copilot using a warm Dot-inspired editorial canvas (`#FAF8F6` paper, `#FCE7F3` top/bottom pink mist, `FontFamily.Serif` prose) where streaming tool-calling steps appear transparently inline above structured, collapsible financial cards, interactive charts, and tables `[code] ui/AiChatScreen.kt:165-182,2405-2466,2942-3109`.

## 2. Layout Hierarchy
1. **Atmospheric Canvas (`Box`, `#FAF8F6`)**: `148.dp` top pink mist gradient (`#FCE7F3` -> transparent) and conditional `420.dp` bottom pink mist glow (`AnimatedVisibility` active ONLY on empty screen, streaming, or loading) `[code] ui/AiChatScreen.kt:279-324`.
2. **TopAppBar (transparent over mist)**:
   - Left (`48.dp` circle, white 78% + `#F3D5E5` border): 2-line hamburger opens `ChatHistoryFullScreen` (`ai_history_menu_button`) `[code] ui/AiChatScreen.kt:371-407`.
   - Title pill (`16.dp` radius): `"Pro Unlimited"` badge when `isPremium`, else free message counter pill (turns `#FEE2E2`/`#DC2626` at `aiMessagesCount >= 3`, clickable -> Paywall) `[code] ui/AiChatScreen.kt:330-368`.
   - Right capsule (`44.dp` height, `24.dp` radius): `ic_chat_new` (`ai_new_chat_button`) + `MoreVert` (`ai_more_options_button`) `[code] ui/AiChatScreen.kt:410-450`.
3. **Viewport (`weight(1f)`)**:
   - **Empty state (`EmptyChatState`)**: Centered `74.dp` `img_app_logo` (`20.dp` radius), daily rotating headline (`dayOfYear % 7`) with inline `PinkDark #DB2777` `userName`, 2 counter-scrolling `InfinitePillRow` suggestion streams (`scrollSpeed = 0.9f` & `0.7f` at `~60fps`), and `"WHAT WOULD HAPPEN IF…"` (`ai_what_if_row_section`) horizontal `LazyRow` of 4 gradient scenario cards (`#FFF5F7` -> `#F5F3FF`, `166.dp` wide, hidden when `isLimitReached`) `[code] ui/AiChatScreen.kt:2482-2716`. Note: rotating bottom inspirational notes were hidden/removed `[code] ui/AiChatScreen.kt:2560-2678`.
   - **Active Thread (`LazyColumn`, `20.dp` gaps)**: User messages right-aligned in crisp white speech bubbles (`topStart/topEnd/bottomStart = 20.dp`, `bottomEnd = 6.dp`, `#EAE7E1` border) with copy icon; assistant turns render streaming/typewriter `FormattedMarkdownText` (hero H1 totals up to `31.sp`, serif prose, code/stat/steps/progress/table collapsible cards), collapsible `21`-type `UiBlock` cards via `AiCollapsibleComponentCard` (with `"Expand all"` / `"Collapse all"` pill when `>=2` blocks), copy-response icon, and up to 2 parsed next-step CTA pills `[code] ui/AiChatScreen.kt:2834-3444,3726-4017`.
   - **Floating Scroll-to-Bottom Pill**: `42.dp` frosted circle (`ai_scroll_to_bottom_button`) appears bottom-center when `listState.canScrollForward` `[code] ui/AiChatScreen.kt:552-587`.
4. **Bottom Composer (`ime.union(navigationBars)`)**:
   - Normal mode: Left `48.dp` frosted voice mic circle (`ai_mic_button`, `ar-EG`/`en-US`) + expanding frosted pill input (`28.dp` radius, `#FDF2F8` 30% bg, `#F9A8D4` 50% border) switching right button between `#DB2777` `ArrowUpward` (`ai_send_button`) and `#202124` `Stop` (`ai_stop_button`) `[code] ui/AiChatScreen.kt:651-790`.
   - Limit-reached mode (`isLimitReached`): Full-width `56.dp` rose-magenta gradient `"Upgrade to Pro"` CTA capsule (`ai_upgrade_banner_button`) `[code] ui/AiChatScreen.kt:598-649`.

## 3. Entry & Exit Routes
- **Entry**: Bottom navigation AI tab or deep prompt handoff (`Dashboard`, `ServicesHub`, Paywall AI demo) `[code] PiggyLedgerApp.kt`, `[code] ui/AiChatScreen.kt:186`.
- **Exit**: `ChatHistoryFullScreen` intercepts system back via `BackHandler(enabled = true) { onClose() }` `[code] ui/AiChatScreen.kt:1049`; main screen relies on navigation host.
- **Child Sub-Screen**: `ChatHistoryFullScreen` (`AnimatedVisibility` `320ms` slide from left `-it` + `240ms` fade) with sticky `90%`-width translucent pink search bar (`ai_history_search_container`), timeframe groups (`Pinned`, `Today`, `7 Days`, `30 Days`, `Older`), edge-fade/scale scroll perspective (`scale 0.94..1.0`, `alpha 0.55..1.0`), long-press/3-dot per-conversation sheet (Rename, Pin/Unpin, Delete), settings sheet, and `AlertDialog` clear-all confirmation `[code] ui/AiChatScreen.kt:913-951,1036-1862`.

## 4. Interactive Actions & Controls

| Control (`testTag`) | Gesture / Trigger | Response & State Effect | Source |
|---|---|---|---|
| `ai_history_menu_button` (`48.dp`) | Tap | Opens `ChatHistoryFullScreen` via horizontal slide | `[code] ui/AiChatScreen.kt:372-380,913` |
| `ai_new_chat_button` / `ai_more_options_button` (`40.dp`) | Tap | Starts blank draft or opens 3-item `ModalBottomSheet` (History / Voice lang AR-EN / Clear Chat) | `[code] ui/AiChatScreen.kt:421-447,800-909` |
| Suggestion pills / `ai_what_if_card_0..3` | Tap | Immediately submits mapped query if `!isLimitReached` | `[code] ui/AiChatScreen.kt:2626-2713` |
| `ai_mic_button` (`48.dp`) | Tap | Launches Android `ACTION_RECOGNIZE_SPEECH` (`ar-EG`/`en-US`) | `[code] ui/AiChatScreen.kt:658-685` |
| `ai_send_button` / `ai_stop_button` (`38.dp`) | Tap | Dispatches prompt or aborts active stream | `[code] ui/AiChatScreen.kt:748-787` |
| `ai_blocks_toggle_all` / `ai_component_toggle_<key>` (`48.dp`) | Tap | Collapses/expands individual or all structured cards (`220ms`) | `[code] ui/AiChatScreen.kt:3017-3076`, `[code] AiCollapsibleComponent.kt:92-203` |
| `LoanContactsCard`, `GoalHivesCard`, `AccountLeaderboardCard` items | Tap item | Opens `LoanContactDetailSheet`, `GoalHiveDetailSheet`, or `AccountRankDetailSheet` | `[code] ui/chat/AiRichVisualBlocks.kt:327,776,1128` |

## 5. Data Binding & Formatting
- Auto-scrolls to bottom on new messages, tool-step completion, or every `80` streamed chars `[code] ui/AiChatScreen.kt:259-271`.
- Assistant replies deserialize `SovereignAiResponse` JSON (`uiBlocks`, `archetypeRationale`, `CONNECTION_ERROR`) with fallback typewriter streaming (`chunkStep = max(12, len/18)` at `16ms`) tapped-to-skip `[code] ui/AiChatScreen.kt:2887-2988`.
- Embedded visual blocks reuse core visualizations: `SpentCapsuleBarChart`, `HexagonHiveGlyph` (`GoalHivesCard`), `ProfileAvatarCircle` (`LoanContactsCard`), `streak.json` Lottie (`StreakHeroCard`), and `SwipeableLedgerTable` (`6` rows/page pagination + `"View all"`) `[code] ui/AiChatScreen.kt:3726-4014`, `[code] ui/chat/AiAnalyticsAndStreakBlocks.kt`.

## 6. Screen States
- **Empty**: Warm editorial hero + rotating daily greeting + infinite pill rows + What-If scenario strip `[code] ui/AiChatScreen.kt:2482-2679`.
- **Thinking / Streaming**: `ThinkingIndicator` (14 randomized 2-step `1.5s` or single-pulse status strings w/ pink `ContainedLoadingIndicator`) or interleaved `LiveAssistantStreamingItem` with expandable pink-gradient `ClaudeToolStepCard` timeline `[code] ui/AiChatScreen.kt:1939-2156,2405-2466`.
- **Connection Error**: Navy dark `#1E293B`/`NavyDark` error card (`ConnectionErrorCard`) with full-width `PinkPrimary` capsule `"Retry"` button `[code] ui/AiChatScreen.kt:2895-2940,4407-4486`.
- **Free Limit Reached (`>=3` free msgs)**: Hides composer & What-If strip; shows gradient `"Upgrade to Pro"` CTA `[code] ui/AiChatScreen.kt:350-367,598-649`.

## 7. Tokens & Signature Components
- **Local Palette**: `AiLightBackground #FAF8F6`, `AiTopPinkMist #FCE7F3`, `AiTextPrimary #1F1E1C`, `AiTextSecondary #6B6862`, `AiPiggyPinkDark #DB2777`, `AiGeminiBlue #1A73E8` `[code] ui/AiChatScreen.kt:166-182`.
- **Signature Surfaces**: `AiCollapsibleComponentCard` `[code] ui/chat/AiCollapsibleComponent.kt:81`, `SwipeableLedgerTable` `[code] ui/AiChatScreen.kt:3726`, `ContainedLoadingIndicator` (`components/loading-and-backgrounds.md`).

## 8. Conduct Links
- Editorial exception palette & typography -> `conduct/surface-choice.md`, `conduct/feedback.md`
- Collapsible Progressive Disclosure -> `conduct/signature-components.md`
- Streaming, error recovery & clear-all confirmation -> `conduct/empty-loading-error.md`, `conduct/confirmation-and-destructive.md`

## 9. Known Gaps & Deltas
- **Orphaned TTS Chrome**: `ttsManager` is initialized (`L218-227`) and passed to `ChatMessageItem` (`L520`), yet `LiveActionTtsPlayerBar` (`LiveActionTtsPlayerBar.kt:61`) is unreferenced anywhere in `ui/` (`0` call sites) and has `32/34/38.dp` buttons `<48.dp` `[code] ui/AiChatScreen.kt:218-227,3113-3140`, `[code] ui/LiveActionTtsPlayerBar.kt:61-158`.
- **Touch Targets `<48.dp`**: Top-bar action icons (`40.dp`), `ai_scroll_to_bottom_button` (`42.dp`), `ai_send_button` / `ai_stop_button` (`38.dp`), `ai_blocks_toggle_all` (`36.dp`), `ai_history_search_clear` (`28.dp`), and filter chips inside `ui/chat/*` (`40.dp` minHeight in several blocks) fall under `48.dp` `[code] ui/AiChatScreen.kt:423,575,750,768,1481,3028`.
- **Raw Hex Palette Bypass**: Extensive hardcoded hex colors (`#FAF8F6`, `#FCE7F3`, `#DB2777`, `#1A73E8`, `#1F1E1C`) instead of `MaterialTheme.colorScheme` `[code] ui/AiChatScreen.kt:166-182`.
- **No-Op Poll Buttons**: `ReflectivePoll` (`L4353-4377`) has an empty `onClick = { /* Option click */ }` lambda `[code] ui/AiChatScreen.kt:4365`.
