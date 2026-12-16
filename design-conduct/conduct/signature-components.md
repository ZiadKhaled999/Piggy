# Conduct: Signature Components & Scarcity Policy

**Contract**: PiggyUI delivers its "enjoyable, funny, dopamine-seeking" feel (`[owner]`) through **7 curated signature mechanisms** applied strictly at high-craft moments (`[owner, inferred]`), avoiding gimmicky overuse on plain settings or bulk list rows (`[inferred]`).

## Signature Rules Table

| ID | Trigger | Response | Timing, motion, haptic | Why [tag] | Observed at | Gap or exceptions |
|---|---|---|---|---|---|---|
| `SC-01` | High-stakes commitment on minimal 2-component modals (create loan, goal deposit, Pro upgrade) | Render LTR-locked horizontal swipe track (`SwipeRightToConfirmBar`, `56.dp` capsule; `SlideToPurchase` `64.dp`) requiring drag past threshold (`0.65f`–`0.82f`) | Snap-back `spring(MediumBouncy)`; confirm `spring(StiffnessMediumLow)` + `200ms` reset; `LongPress` at `DepositBottomSheet:354` | Physical drag prevents accidental commits and pairs naturally with uncluttered 2-component sheets (`OQ-02`) `[owner, inferred]` | `[code] ui/AddLoanBottomSheet.kt:1389`, `[code] ui/DepositBottomSheet.kt:405`, `[code] ui/SettingsScreen.kt:2026` | Dense multi-field wizards (`AddTransaction`, `TransferMoney`, `CreateGoal`) intentionally keep standard `Button`s (`OQ-02`) `[owner]` |
| `SC-02` | Entering cash amounts on uncluttered 2-component modal sheets (`AddLoan`, `GoalDeposit`) | Present inline rounded-capsule `CustomNumericKeypad` (`#EFF2F6` -> `#DFE4EA`, `10/12.dp` gaps) instead of OS soft IME | Key scale `1.0f -> 0.93f` (`MediumBouncy`), color `tween(100)`, `TextHandleMove` haptic per tap | Keeps uncluttered quick sheets cool without soft keyboard resize (`OQ-02`) `[owner, inferred]` | `[code] ui/AddLoanBottomSheet.kt:1497`, `[code] ui/DepositBottomSheet.kt:515` | Multi-step/dense forms intentionally retain native soft keyboard (`OQ-02`); keypad remains screen-local `[owner]` |
| `SC-03` | Selecting category during expense/income wizard | Framework keeps **Radial Category Arc Wheel** as a signature PiggyUI concept; `AddTransactionScreen` uses a clear vertical list/wheel (`Step1CategoryArcWheelScreen` `LazyColumn`) `[owner]` | Vertical smooth scroll (`0` haptic) | Vertical scanning works faster for 22+ categories (`OQ-01`) `[owner]` | `[code] ui/AddTransactionScreen.kt:645-675` | Intentional divergence locked (`OQ-01`): vertical UI preserved on `AddTransactionScreen`; Arc Wheel retained in PiggyUI concept library `[owner]` |
| `SC-04` | Switching between the 5 primary ledger tabs or invoking Piggy AI | Float obsidian dock `#1E1E2E@85%` (`32.dp` radius, `16.dp` shadow) paired with detached `56.dp` Rose FAB over `20.dp` gradient blur | Direct tab jump (`indication = null`); drawer sits beneath 3D-scaled foreground (`spring(NoBouncy, 950f)`) | Anchors persistent navigation in dark contrast above light pages `[owner, code]` | `[code] ui/PiggyLedgerApp.kt:996-1134` | `NavBarItem` (`46.dp`) & silent drawer drag accepted as-is (`OQ-05, OQ-11`) `[owner]` |
| `SC-05` | Browsing and opening person loans on `LoansScreen` | Arrange contacts along `330.dp` 3D elliptical `OrbitalPersonCarousel`; clicking active node launches `SharedAvatarMorphOverlay` | Carousel `spring(0.82f, MediumLow)`; morph `tween(480, CubicBezier(0.22,1,0.36,1))`; zero haptic | Spatial person orbit reinforces social memory over dry ledger tables `[owner, inferred]` | `[code] ui/loans/LoansOrbitalCarousel.kt:151`, `[code] ui/LoansScreen.kt:180` | `orbital_dot` (`6.dp`) and `0` haptic accepted (`OQ-05, OQ-11`) `[owner]` |
| `SC-06` | Viewing Goals tab (`MyGoalsScreen`) | Render full-bleed `#F6F5F1` (`HiveCreamBg`) zoomable/pannable hexagonal `HabitHiveCanvas` (`650ms` hold-to-open goal ring) | Spring pan bounce (`stiffness=135f`); `TextHandleMove` on press, `LongPress` on unlock; `plus_jakarta_sans.ttf` | Gamifies savings progress into living honeycomb cells `[owner, inferred]` | `[code] ui/goals/HabitHiveCanvas.kt:53-308`, `[code] ui/MyGoalsScreen.kt` | `plus_jakarta_sans.ttf` intentionally scoped here (`OQ-07`) `[owner]` |
| `SC-07` | Hero feature intro or constrained number/date selection | Render `CylindricalFeatureWheel` (`rotationX` C-arc, RTL-safe), `AuthInlineBirthDateWheel`, or `DateWheelColumn` snap wheels | Frame-normalized lerp `0.35/0.11`; `rememberSnapFlingBehavior`; `UseAnimations` Lottie plays once per click | Tactile physical drums replace static dropdowns `[owner, inferred]` | `[code] ui/auth/CylindricalFeatureWheel.kt:98`, `[code] ui/BirthdayWheelPickerSheet.kt:266`, `[code] ui/SecuritySubScreens.kt:431` | `0` wheel haptics (`OQ-05`) and `44.dp` row height (`OQ-11`) accepted; `UseAnimations` scoped to Auth `[owner, code]` |

---

## Signature Component Coverage & Intentional Scope Matrix `[owner, code]`

| Screen / Flow | `SwipeBar` | `NumericKeypad` | `ArcWheel` | `FloatingNav` | `OrbitalCarousel` | `HabitHive` | `3D / Snap Wheel` | Architecture Ruling |
|---|---|---|---|---|---|---|---|---|
| `MainContainer` / `Dashboard` | — | — | — | Primary Host | — | — | — | Benchmark (`[owner]`) |
| `MyGoalsScreen` | — | — | — | Inside Host | — | Primary Host | — | Benchmark (`[owner]`) |
| `DepositBottomSheet` | 2-comp sheet | 2-comp sheet | — | — | — | — | — | Intentional private modal (`OQ-02`) `[owner]` |
| `LoansScreen` + `AddLoan` | 2-comp sheet | 2-comp sheet | — | Inside Host | Primary Host | — | — | Intentional private modal (`OQ-02`) `[owner]` |
| `AddTransactionScreen` | Standard CTA | Internal POS pad | Vertical List | Pushed | — | — | — | Vertical list kept (`OQ-01, OQ-02`) `[owner]` |
| `TransferMoneyScreen` | Standard CTA | Soft IME | — | Pushed | — | — | — | Soft IME kept for multi-field flow (`OQ-02`) `[owner]` |
| `AuthWelcome` / `AuthSignUp` | — | — | — | Pushed | — | — | Cylindrical + Birth Wheel | Benchmark for Wheel + 1-shot Lottie `[code]` |
| `ProfileSettings` / `Security` | — | — | — | Pushed | — | — | Birthday / Timeout Wheel | Silent snap wheels (`OQ-05`) `[owner]` |
| `WealthCommoditiesScreen` | Custom Card Stack | System IME | — | Pushed | — | — | — | Distinct 5-card deck + Privacy Mode `[code]` |
| `SubscriptionsScreen` | — | System IME | — | Pushed | — | — | Physics Bubble Canvas | 60fps orb canvas + Privacy Mode `[code]` |
| `RateAppView` | `TactilePillSlider` | — | — | Pushed | — | — | `DuoFluidStar` | Domain hero `[code]` |

