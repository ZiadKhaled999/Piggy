# Screen: Backup & Restore (`BackupSettingsView`)

- **Route / Host**: `SettingsMode.BACKUP` inside `SettingsScreen` (`Screen.Settings("BACKUP")`) `[code] ui/SettingsScreen.kt:234`
- **Source File**: `ui/BackupSettingsView.kt` (L1–931)
- **Type**: Full-bleed settings subview (`usesShellPadding = false`) `[code] ui/SettingsScreen.kt:252-261`
- **Owner Tier**: Standard data portability screen (gated to Pro on export/import execution)

## 1. Purpose & Mental Model
Provides local ledger export (JSON, CSV, Excel `.xls`) and structured import/restore states (`Idle`, `Scanning`, `Preview`, `Success`) behind an animated format-color hero banner and an **Export / Import** mode switcher (`backup_mode_export_tab` / `backup_mode_import_tab`) `[code] ui/BackupSettingsView.kt`.

## 2. Layout Hierarchy
1. **Dynamic Color Hero Header (`Box`)**: Edge-to-edge banner (`statusBarsPadding`) animating background across Yellow (`#EAB308`, JSON), Emerald (`#10B981`, EXCEL), and Royal Blue (`#2563EB`, CSV) over `400ms`, blending into `#FFFFFF` via a `48.dp` vertical gradient fade `[code] ui/BackupSettingsView.kt:149-158,170-291`. Contains top back bar + icon + oversized display title (`44.sp->32.sp` Black `"JSON"`/`"EXCEL"`/`"CSV"`) + format subtitle `[code] ui/BackupSettingsView.kt:181-271`.
2. **Format Segmented Tabs**: 3 equal tabs (`JSON`, `CSV`, `EXCEL`, `14.dp` radius); active tab inherits `headerBgColor` with white extra-bold label `[code] ui/BackupSettingsView.kt:296-332`.
3. **Scrollable Content Area**:
   - *Export Mode (`!isImportMode`)*: Centered explainer + `16.dp`-rounded card of 3 `ExportOptionRow` switches (Pending SMS, Account Balances, Savings Goals — all defaulting `true`) `[code] ui/BackupSettingsView.kt:336-365,897-930`.
   - *Import Mode (`isImportMode`)*: `ImportIdleView` -> `ImportScanningView` (infinite rotating sweep ring + `LinearProgressIndicator`) -> `ImportPreviewCategorizedView` (4 `PreviewCategoryItem` cards for Loans, Accounts, Goals, Pending/Streaks) -> `ImportSuccessView` `[code] ui/BackupSettingsView.kt:370-414,476-895`.
4. **Sticky Bottom Footer (Export Mode)**: Uppercase `"N transactions found"` counter above full-width `50.dp` pill (`RoundedCornerShape(25.dp)`) `PinkPrimary` Export button `[code] ui/BackupSettingsView.kt:419-472`.

## 3. Entry & Exit Routes
- **Entry**: `SettingsScreen` main list -> `"Backup & Export"` row (`SettingsMode.BACKUP`) or `Screen.Settings("BACKUP")`.
- **Exit**: Header Back `IconButton` (unwinds `ImportState.Preview` -> `Idle` -> Export mode -> `onBack()` `[code] ui/BackupSettingsView.kt:187-197`) or host `BackHandler`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| Format tabs (`JSON` / `CSV` / `EXCEL`) | Tap | Animates hero color & resets import preview if in import mode. | `[code] ui/BackupSettingsView.kt:302-331` |
| `ExportOptionRow` toggles (`includePending`, `includeBalances`, `includeGoals`) | Tap row or Switch | Flips UI boolean state (`SwitchDefaults` with `PinkPrimary`). | `[code] ui/BackupSettingsView.kt:358-363,898-930` |
| Export primary button (`50.dp`) | Tap | Calls `onUpgradeClick()` if `!isPremium`; else launches `CreateDocument` for `piggy_ledger_YYYY-MM-DD.{json,csv,xls}`. | `[code] ui/BackupSettingsView.kt:436-468` |
| Import select card/button (`ImportIdleView`) | Tap | Calls `onUpgradeClick()` if `!isPremium`; else launches `GetContent("*/*")`, delays `1200ms` in `Scanning`, parses via `BackupHelper.parseBackupFile`. | `[code] ui/BackupSettingsView.kt:106-146,372-383,487-554` |
| Confirm Restore (`ImportPreviewCategorizedView`) | Tap | Calls `viewModel.restoreBackup(data)` -> transitions to `ImportSuccessView` + Toast. | `[code] ui/BackupSettingsView.kt:388-399,726-741` |

## 5. Data Binding & Formatting
- Observes `viewModel.allTransactions` to display live count in footer `[code] ui/BackupSettingsView.kt:65,427`.
- JSON `CreateDocument` launcher is injected from `SettingsScreen` (`createJsonLauncher`), whereas CSV (`text/csv`) and Excel (`application/vnd.ms-excel`) launchers are registered locally `[code] ui/BackupSettingsView.kt:54,71-103`.

## 6. Screen States
- **Populated / Export Ready**: Shows dynamic transaction count and launches OS document creator `[code] ui/BackupSettingsView.kt:426-451`.
- **Free User Gated**: Tapping Export or Select File when `!isPremium` triggers `onUpgradeClick()` (opens `PiggyLedgerPaywall` / `PRO` mode) `[code] ui/BackupSettingsView.kt:376,438`.
- **Scanning / Preview / Success / Parse Error**: Timed `1200ms` spinner card; Toast on empty file or parse exception returning to `ImportState.Idle` `[code] ui/BackupSettingsView.kt:110-145`.

## 7. Tokens & Signature Components
- **Components**: Reusable `ExportOptionRow`, `PreviewCategoryItem`, `ImportScanningView`.
- **Colors**: Semantic format hues (`#EAB308`, `#10B981`, `#2563EB`) layered with `PinkPrimary`, `NavyDark`, `TextLight`, `#F1F5F9`, `#E2E8F0` `[code] ui/BackupSettingsView.kt:150-154,305-315`.

## 8. Conduct Links
- Paywall gating & feedback -> `conduct/feedback.md`, `conduct/navigation.md`
- Progress / loading cards -> `conduct/empty-loading-error.md`

## 9. Resolved Items & Known Deltas
- **Resolved — Reachable Import Mode**: `BackupSettingsView` now exposes `backup_mode_export_tab` and `backup_mode_import_tab` to switch cleanly between Export and Import flows `[code] ui/BackupSettingsView.kt`.
- **Resolved — Wired Export Filters**: `BackupExportOptions`, `applyExportFilters`, and `applyJsonExportFilters` wire `includePending`, `includeBalances`, and `includeGoals` into JSON, CSV, and Excel exports `[code] data/BackupHelper.kt`, `[code] ui/PiggyLedgerViewModel.kt`.
- **Resolved — Atomic Restore & Round-Trip Hardening**: Restores execute inside a single `@Transaction` (`PiggyLedgerDao.restoreAllInTransaction`, parents before children). CSV formula escaping (`unescapeCsvField`) preserves real apostrophes; Excel XML exports append raw ID and epoch ms columns while flagging `isLossy` / `ambiguousMatchCount` warnings on legacy imports `[code] data/BackupHelper.kt`, `[code] ui/BackupSettingsView.kt`.
- **Resolved — Sync Rejection Diagnostics**: `SettingsScreen` now surfaces `quarantinedRejectedCount` and `syncRejections` (backed by the Room v29+ `sync_rejections` table) inside sync diagnostics `[code] ui/SettingsScreen.kt`, `[code] data/PiggyLedgerDatabase.kt`.
