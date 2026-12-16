# Screen: Loans & Payoffs (`LoansScreen`, `AddLoanBottomSheet`, `LoanDetailBottomSheet`)

- **Route / Host**: `Screen.Loans` inside `MainContainer` nav bar `[code] ui/PiggyLedgerApp.kt:578-586`
- **Source Files**: `ui/LoansScreen.kt` (L1–668), `ui/loans/LoansOrbitalCarousel.kt` (L1–479), `ui/loans/LoansComponents.kt` (L1–496), `ui/AddLoanBottomSheet.kt` (L1–1891), `ui/loans/LoanDetailBottomSheet.kt` (L1–1139)
- **Type**: Top-level tab + contact drill-down + 5-step creation sheet + detail/payoff timeline sheet
- **Owner Tier**: Best-in-class signature flow `[owner]`

## 1. Purpose & Mental Model
Groups loans by counterparty name (case-insensitive trimmed key) rather than flat lists `[code] ui/LoansScreen.kt:69-92`. At top level, contacts orbit on an elliptical 3D depth arc (`OrbitalPersonCarousel`), contrasting coral-rose (`#F44356` — **Owed to Me / Lent**) against deep ink (`#111827` — **I Owe / Borrowed**). Tapping a multi-loan contact flies their `144.dp` avatar smoothly to a docked `48.dp` header (`SharedAvatarMorphOverlay`) to reveal their personal ledger cards `[code] ui/LoansScreen.kt:166-187,530-553`.

## 2. Layout Hierarchy
Single white (`Color.White`) `LazyColumn` (`statusBarsPadding`, `bottom = 100.dp` nav clearance) switching between **Top-Level Orbital View** and **Contact Drill-Down View** `[code] ui/LoansScreen.kt:201-559`:
1. **Top Bar (`top = 16.dp, bottom = 10.dp`)**: Left `48.dp` circular `HeaderCircleIconButton` (white, `3.dp` shadow, `1.dp` `#F3F4F6` border); drill-down mode adds right `"CONTACT LEDGER"` badge (`11.sp` `#9CA3AF`) `[code] ui/LoansScreen.kt:266-292,424-441`.
2. **Title & Privacy Row**: Title (`26f->19f` ExtraBold) + subtitle, or in drill-down `48.dp` `ProfileAvatarCircle` + contact name (`24f->18f`) + log count; right `48.dp` Privacy toggle button `[code] ui/LoansScreen.kt:295-352,443-479`.
3. **Summary Strip (`LoanSummaryCardsSection`)**: Triple equal-weight metric cards (`Owed to Me`, `I Owe`, `Net Ledger`) inside `26.dp` white card (`1.dp` `#E5E9F0` border), rounding to whole currency integers `[code] ui/loans/LoansComponents.kt:50-144`.
4. **Search + Primary CTA (`LoansSearchAndAddBar`)**: Borderless search field (tint `#F9FAFB` on focus) paired with coral-shadowed `48.dp` `"Add Record"` button (`#F44356`) `[code] ui/loans/LoansComponents.kt:146-244`.
5. **Filter Tabs (`LoansFilterTabs`)**: `Active` / `Paid Off` / `All` (`44.dp` pills; selected gets white fill + `2.dp` elevation + `#F3F4F6` border) `[code] ui/loans/LoansComponents.kt:246-288`.
6. **Main Stage**:
   - *Top-level*: `OrbitalPersonCarousel` (`330.dp` curved arc, `144.dp` avatars, pagination pills) or `LoansEmptyStateCard` `[code] ui/LoansScreen.kt:518-555`.
   - *Drill-down*: Staggered (`index * 55ms`) `LoanDrillDownCard` list (`24.dp` cards with strikethrough when paid + `"DETAILS"` coral micro-label) `[code] ui/LoansScreen.kt:385-409`; `[code] ui/loans/LoansComponents.kt:290-445`.
7. **Flying Overlay**: `SharedAvatarMorphOverlay` at `zIndex(100f)` interpolating bounds over `480ms` (`CubicBezierEasing(0.22f, 1f, 0.36f, 1f)`) `[code] ui/LoansScreen.kt:167-187,561-578`; `[code] ui/loans/LoansOrbitalCarousel.kt:448-478`.

## 3. Entry & Exit Routes
- **Entry**: `FloatingNavBar` Loans tab, Dashboard Payoffs card `[code] ui/DashboardScreen.kt:412`, or `"loans"` shortcut `[code] ui/PiggyLedgerApp.kt:578-585`.
- **Exit**: Top-level Back calls `onBack()`; drill-down registers `BackHandler(enabled = true)` + back button triggering reverse avatar morph `[code] ui/LoansScreen.kt:220-237`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `loans_back_button` / `contact_detail_back_button` | Tap | Exits Loans or reverses contact drill-down with flying avatar morph. | `[code] ui/LoansScreen.kt:220-237,430-440` |
| `loans_privacy_toggle_button` / `contact_privacy_toggle_button` | Tap | Toggles `isPrivacyModeEnabled` globally. | `[code] ui/LoansScreen.kt:337-351,464-478` |
| `loans_add_record_button` / `contact_add_record_button` | Tap | Checks `canAddLoan(loans.size)`: opens `AddLoanBottomSheet` (pre-filled if inside contact drill-down) or Paywall (`UNLIMITED_LOANS`). | `[code] ui/LoansScreen.kt:189-199,581-603` |
| `orbital_person_<key>` / `orbital_dot_<i>` | Drag / Tap | Dragging orbits carousel (`210.dp/idx`, velocity snap); tapping side person centers them; tapping center opens `LoanDetailBottomSheet` (`loans.size == 1`) or drills down (`loans.size > 1`). | `[code] ui/LoansScreen.kt:530-553`; `[code] ui/loans/LoansOrbitalCarousel.kt:201-271,313-333` |
| `contact_loan_card_<id>` | Tap | Opens `LoanDetailBottomSheet` for that loan. | `[code] ui/LoansScreen.kt:398-406` |

## 5. Child Modals & Multi-Step Flows

### A. `AddLoanBottomSheet` (5-Step Wizard, `ui/AddLoanBottomSheet.kt`)
Full `ModalBottomSheet` (`topStart/topEnd = 32.dp`, white, horizontal `AnimatedContent` transitions `220ms`/`180ms`, `36.dp` back button + `5` pill dots + `"X / 5"` counter) `[code] ui/AddLoanBottomSheet.kt:231-253,375-443`:
1. **Step 1 — Amount & Type**: `I Lent` (`PinkAccent`) / `I Borrowed` (`BlackAccent`) switcher (`48.dp`), hero display (`42f->27f`), `CustomNumericKeypad` (`54.dp` pill keys, `TextHandleMove` haptic), `"Next"` enabled when `amount > 0` `[code] ui/AddLoanBottomSheet.kt:576-731`.
2. **Step 2 — Contact**: Runtime `READ_CONTACTS` -> system `PickContact` autofill banner + Name, Phone, Email, Social `OutlinedTextField`s; requires `contactName.isNotBlank()` `[code] ui/AddLoanBottomSheet.kt:162-229,737-949`.
3. **Step 3 — Memo & Deadline**: Flashback note (`<= 60` chars, required), system `DatePickerDialog` row + Checkbox, 3 preset chips (`1 Week`, `1 Month`, `3 Months`) `[code] ui/AddLoanBottomSheet.kt:955-1175`.
4. **Step 4 — Link Account**: Radio list (`No Account / General Ledger` + `linkableAccounts` with `BrandLogo`) plus live green/red balance-impact pill (`loan_step4_balance_effect_pill`) `[code] ui/AddLoanBottomSheet.kt:1674-1890`.
5. **Step 5 — Review & Confirm**: Summary receipt card + `SwipeRightToConfirmBar` (tinted in active `PinkAccent`/`BlackAccent`; `LongPress` haptic) -> flips full sheet to `#10B981` green confirmation for `1700ms` (or tap to close) before committing `[code] ui/AddLoanBottomSheet.kt:142-159,261-352,1181-1383`.

### B. `LoanDetailBottomSheet` (`ui/loans/LoanDetailBottomSheet.kt`)
- **Overview Mode**: Type pill, remaining amount (`34f->24f` Black), `"of <original>"` caption, `"Logs & Timeline"` navigation card (`loan_detail_timeline_card`), `#F7F9FC` detail card (Person, copyable Phone, Email, Social, Linked Account, Due Date), `#F7F9FC` Note card, bottom row with `"Mark as Paid Off"` (`weight(2f)`) + `"Delete"` (`weight(1f)`, `#FFEBEE`/`#D32F2F`) `[code] ui/loans/LoanDetailBottomSheet.kt:118-523`.
- **Inline Confirmations**:
  - *Mark Paid Panel*: Expands inline `AnimatedVisibility` account selector strip (`LoanAccountSelectorStrip`) + balance-impact preview + `"Confirm Payoff"` CTA (or immediate settle if `remainingAmount <= 0.0001`) `[code] ui/loans/LoanDetailBottomSheet.kt:454-468,525-619`.
  - *Delete Confirm*: Expands inline `#FFEBEE` bar with red `"Yes"` and white bordered `"No"` buttons `[code] ui/loans/LoanDetailBottomSheet.kt:621-669`.
- **Timeline / Logs Mode (`showTimeline == true`)**: Back header (`40.dp` circle), `"Add Payment"` button, payment list cards (amount, note, `MMM dd, HH:mm`, red trash icon), and an in-sheet **Add Payment** sub-form with amount field, `"Full remaining"` chip, note, `LoanAccountSelectorStrip`, and green/red effect banner `[code] ui/loans/LoanDetailBottomSheet.kt:708-1049`.

## 6. Tokens & Signature Components
- **Signature Components**: [`OrbitalPersonCarousel`](../../components/wheel-and-orbital-pickers.md), [`SharedAvatarMorphOverlay`](../../components/wheel-and-orbital-pickers.md), [`SwipeRightToConfirmBar`](../../components/swipe-confirm-bars.md), [`CustomNumericKeypad`](../../components/numeric-keypad.md).
- **Local Color Palette** (`LoansOrbitalCarousel.kt:59-64`): Coral `#F44356`, Ink `#111827`, Slate `#6B7280`, Muted Slate `#64748B`, Border `#E5E9F0`, Info Surface `#F7F9FC`.

## 7. Conduct Links
- Orbital drag/snap & 480ms hero morph -> `conduct/motion.md`, `conduct/signature-components.md`
- Loan Lent vs Borrowed semantic tint (`#F44356` vs `#111827`) -> `conduct/money-display.md`
- Wizard swipe vs detail inline Yes/No delete -> `conduct/confirmation-and-destructive.md`

## 8. Known Gaps & Deltas
- Several touch targets fall below `48.dp`: `AddLoanBottomSheet` step back (`36.dp` at L388), `PresetDateChip` (`36.dp` at L1164), `LoanDetailBottomSheet` copy phone (`32.dp` at L316), timeline back button (`40.dp` at L918), and `LoansFilterTabs` (`44.dp` at `LoansComponents.kt:269`).
- `AddLoanBottomSheet.SwipeRightToConfirmBar` (L1483) keeps `ArrowForward` throughout drag (unlike `DepositBottomSheet` which morphs to `Check` at `> 0.8f`), and its `CustomNumericKeypad` keys are `54.dp` / `24.sp` vs `58.dp` / `25.sp` in Deposit `[code] ui/AddLoanBottomSheet.kt:1597,1614`.
- Validation messages in Steps 2–3 Toasts (`AddLoanBottomSheet.kt:511,527`) are hardcoded English strings outside `strings.xml`.
- `LoanSummaryCardsSection` uses `#F44356` (`LoanCoralColor`) rather than theme `PinkPrimary` (`#F43F5E`), and omits currency symbols from summary numbers (unlike `LoanDrillDownCard`) `[code] ui/loans/LoansComponents.kt:57-65,314`.
