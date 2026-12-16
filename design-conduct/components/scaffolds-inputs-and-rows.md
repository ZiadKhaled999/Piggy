# Scaffolds, Responsive Utilities, Inputs, Cards & List Rows

## 1. Identity & Provenance (`>=3` Call Sites)

| Component | Role | Calls | Source |
|---|---|---|---|
| `responsiveTextSize` / `rememberResponsiveSpec` | Responsive helpers | `40` / `9` | `ui/Responsive.kt:52-84` `[code]` |
| `BrandLogo` + `MonogramBadge` | Bank/Brand avatar (`SubcomposeAsyncImage` + drawables) | `22` | `ui/LogoHelper.kt:405-493` `[code]` |
| `AuthMultiStepScaffold` + `AuthSegmentedProgressBar` | Multi-step auth container | `8` | `ui/auth/AuthMultiStepComponents.kt:173-481` `[code]` |
| `AuthMinimalTextField` | Borderless editorial text field + Lottie trigger | `5` | `ui/auth/AuthMultiStepComponents.kt:484-629` `[code]` |
| `MetricTile` / `InsightsCard` / `ModernRateCard` / `SectionCard` / `AiCollapsibleComponentCard` | Card containers | `15`/`6`/`6`/`4`/`7` | `AiRichVisualBlocks.kt:1273`, `AnalyticsScreen.kt:1018`, `WealthCommoditiesScreen.kt:887`, `EditAccountScreen.kt:61`, `AiCollapsibleComponent.kt:81` `[code]` |
| `SettingsItem` / `AboutMenuRow` / `PermissionToggleRow` / `OptionSheetRow` / `BottomSheetOptionCard` / `HistorySheetActionRow` | Action & selection rows | `9`/`4`/`4`/`5`/`5`/`8` | `SettingsScreen.kt:396`, `AboutScreen.kt:640`, `PermissionHealthBottomSheet.kt:519`, `SubscriptionsScreen.kt:2298,2378`, `AiChatScreen.kt:1865` `[code]` |
| `DetailRow` family (`DetailRow`, `SubDetailRow`, `DetailItem`, `InvestmentDetailRow`, `ProBenefitRow`, `DetailInfoRow`, `GoalOverviewInfoRow`) | Label-value detail rows | `9`/`6`/`5`/`5`/`5`/`3`/`3` | `AccountsScreen.kt:1546`, `AiSubscriptionCardsBlock.kt:531`, `AssetDetailScreen.kt:528`, `AiInvestmentsAndCommodityBlocks.kt:577`, `PiggyProMembershipScreen.kt:773`, `LoanDetailBottomSheet.kt:676`, `GoalDetailScreen.kt:636` `[code]` |

## 2. Scaffolds & Responsive Primitives
- **`ResponsiveSpec`**: Computes width (`<330.dp` extraCompact, `<360.dp` compact) & height (`<640.dp` compact, `<560.dp` veryShort) buckets, scaling padding (`14/18/24.dp`), card padding (`14/16/20.dp`), and clamped text `[code]` (`Responsive.kt:1-84`). Note separate sub-feature wrapper `SubResponsiveSpec` exists in `ui/subscription/SubscriptionResponsive.kt` (`[code]`).
- **`AuthMultiStepScaffold`**:
  - Top bar: `48.dp` back arrow button + centered `AuthSegmentedProgressBar` (`24..32.dp` active `PinkPrimary` dash, `14..21.dp` inactive `#E2E8F0` / completed `PinkPrimary@42%`, `tween(240)`) + `48.dp` spacer `[code]`.
  - Body: `widthIn(max = 520.dp)`, `verticalScroll`, `22–26.sp ExtraBold` title (`letterSpacing -0.5.sp`), optional `UseAnimationsBadge` (`38.dp`), `13.5–14.5.sp TextLight` subtitle `[code]`.
  - Footer: `AnimatedVisibility` red `#FEF2F2`/`#FECACA` error banner + pinned `54.dp` `CircleShape` `PinkPrimary` CTA (`#E2E8F0` disabled) + optional `48.dp`-min secondary text action `[code]` (`AuthMultiStepComponents.kt:229-481`).

## 3. Inputs & Brand Media
- **`AuthMinimalTextField`**: Borderless `BasicTextField` (`22.sp Medium NavyDark`, `#BDC5D1` placeholder, `PinkPrimary` cursor) with optional leading `16.dp` `UseAnimationsLottieIcon` + `12.5.sp SemiBold` animated label (`tween(180)`) and optional `1.dp -> 2.dp` animated underline; increments `clickPlayTrigger` on press or container tap so Lottie plays once (`autoFocus` supported via `FocusRequester`) `[code]` (`AuthMultiStepComponents.kt:484-629`).
- **`BrandLogo`**: Prioritizes local bundled provider drawable (`getProviderDrawableRes`, 149+ logos) -> `SubcomposeAsyncImage` via Logo.dev CDN (`128px`, retina, `format=png`) -> `MonogramBadge` (`11.sp Black` uppercase initials on brand color or `iconColorHex`) `[code]` (`LogoHelper.kt:182-493`).

## 4. Card Family Comparison

| Component | Shape Radius | Surface / Border | Padding / Elev | Domain |
|---|---|---|---|---|
| `InsightsCard` | `24.dp` `[code]` | `InsightsPalette.CardBg` / `1.dp CardBorder` | `20.dp` / `0.dp` | Analytics `[code]` |
| `ModernRateCard` | `18.dp` `[code]` | `White` / `1.dp #E2E8F0` | `14.dp` / `1.5.dp`, `w=142.dp` | Wealth gold/silver `[code]` |
| `SectionCard` | `16.dp` `[code]` | `White` / `1.dp #E2E8F0` | `16.dp` / `0.dp` | Edit Account `[code]` |
| `MetricTile` | `14.dp` `[code]` | `White` / `1.dp ChatCardBorder` | `12x10.dp` / `0.dp` | AI visual KPI blocks `[code]` |
| `AiCollapsibleComponentCard` | `14.dp` `[code]` | Expanded `#F3F0EA`/`#E5E0D8`, collapsed `White`/`accent@25%` | `48.dp` minH, `tween(200)` chevron `[code]` | AI chat Markdown/blocks `[code]` |

## 5. Action Rows & Detail Rows
- **`SettingsItem`**: Card (`radius 16.dp`, `PinkPrimary@3%`, `1.5.dp PinkPrimary@20%`), `48.dp` pink squircle (`12.dp`) icon + `18.sp Bold NavyDark` + chevron `[code]`. (Used in secondary settings menus, NOT the main Hub! Hub uses custom grouped cards.)
- **`AboutMenuRow`**: Borderless list row (`minimumInteractiveComponentSize()`, `#FFEEF4` icon tile `#BE185D`, `16.sp SemiBold` title + `12.5.sp` subtitle) `[code]`.
- **`PermissionToggleRow`**: `34/40.dp` circle icon (emerald checked / blush rose required / slate idle), optional `"REQUIRED"` badge (`4.dp` radius), M3 `Switch` (`PinkPrimary` checked track) `[code]`.
- **`OptionSheetRow` vs `BottomSheetOptionCard` vs `HistorySheetActionRow`**: `OptionSheetRow` = transparent icon-tile + chevron row (`SubscriptionsScreen.kt:2298`); `BottomSheetOptionCard` = selectable radio-check card (`radius 16.dp`, `#F1F5F9` + `PinkPrimary` border when selected `[code]`); `HistorySheetActionRow` = serif warm-paper / destructive `#FFF1F2` row (`52.dp` minH `[code]`).
- **7-Clone `DetailRow` Family**: All render `Row(SpaceBetween)` with muted `TextLight` (`13–14.sp`) left label and bold `NavyDark` (`14.sp`) right value — split across 7 feature files rather than a single shared row (`DetailRow`, `SubDetailRow`, `DetailItem`, `InvestmentDetailRow`, `ProBenefitRow`, `DetailInfoRow`, `GoalOverviewInfoRow`) `[code]`.

## 6. Drift Notes
- **Proliferation of Row Clones**: 7 domain-specific key-value row composables and 4 menu-row patterns duplicate identical `SpaceBetween` layout logic with slightly different spacing (`12.dp` vs `14.dp` vs `16.dp`) and inline hex colors `[code]`.
- **Warm-Paper AI Divergence**: `AiCollapsibleComponentCard`, `MetricTile`, and `HistorySheetActionRow` swap cool Slate (`#E2E8F0`) + SansSerif for warm cream (`#F3F0EA` / `#EAE7E1`) + `FontFamily.Serif` (`HistorySheetActionRow`) `[code]`.
