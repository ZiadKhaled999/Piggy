# Screen: Profile Settings (`ProfileSettingsView`)

- **Route / Host**: `SettingsMode.PROFILE` inside `SettingsScreen` (`Screen.Settings("PROFILE")`) `[code] ui/SettingsScreen.kt:233`
- **Source File**: `ui/ProfileSettingsView.kt` (L1–1072)
- **Type**: Full-bleed settings subview (`usesShellPadding = false` `[code] ui/SettingsScreen.kt:252-261`) + modal photo source & birthday sheets + crop overlay
- **Owner Tier**: Standard Clerk-backed account editor

## 1. Purpose & Mental Model
Lets the authenticated user view and update their Clerk profile (avatar photo, full name, birthday, and phone number) while keeping their primary email read-only `[code] ui/ProfileSettingsView.kt:186-251,732-745`. Sits on an animated pink-to-slate radial vapor canvas rather than the flat Settings scaffold background `[code] ui/ProfileSettingsView.kt:520-555`.

## 2. Layout Hierarchy
1. **Background (`Box`)**: Infinite reversing radial gradient (`#FCE7F3` -> `#FDF2F8` -> `#F1F5F9` -> `#E2E8F0`) drifting over `8000ms`/`12000ms` cycles `[code] ui/ProfileSettingsView.kt:520-555`.
2. **Scrollable Form (`Column`, `widthIn(max = 600.dp)`, `top = 64.dp` clearance for `SettingsScreen` back header)**:
   - **Avatar Stack (`136.dp`)**: White circular container (`shadowElevation = 10.dp`) rendering `AsyncImage` with `CachePolicy.DISABLED` (forces fresh Clerk avatar reload) or default `Person` glyph, plus anchored `48.dp` `NavyDark` edit FAB (`profile_photo_edit_button`) `[code] ui/ProfileSettingsView.kt:572-628`.
   - **Four `ProfileFieldCard` Rows (`RoundedCornerShape(16.dp)`, white fill, `10.dp` vertical gap)**:
     1. *Name (`profile_name_card`)*: Inline `BasicTextField` unlocked exclusively by its `48.dp` circular edit/check icon button `[code] ui/ProfileSettingsView.kt:637-669,997-1068`.
     2. *Birthday (`profile_birthday_card`)*: Non-text-editable row; tapping card or icon opens `BirthdayWheelPickerSheet` `[code] ui/ProfileSettingsView.kt:672-695,508-518`.
     3. *Phone (`profile_phone_card`)*: Inline `KeyboardType.Phone` editing unlocked by its pen/check icon button `[code] ui/ProfileSettingsView.kt:698-730`.
     4. *Email (`profile_email_card`)*: Strictly read-only (`isEditable = false`); no edit pen icon rendered `[code] ui/ProfileSettingsView.kt:733-745`.
   - **Status Banner (`AnimatedVisibility`, `profile_save_status`)**: Success (`#ECFDF5` / `#059669`) or error (`#FEF2F2` / `#DC2626`) callout `[code] ui/ProfileSettingsView.kt:750-783`.
   - **Save CTA (`profile_save_button`)**: Full-width `54.dp` `PinkPrimary` button (`16.dp` radius) showing inline spinner + `"Saving..."` when active `[code] ui/ProfileSettingsView.kt:785-915`.

## 3. Entry & Exit Routes
- **Entry**: `Settings` main menu -> Profile header card (`SettingsMode.PROFILE`), or deep link via `Screen.Settings("PROFILE")`.
- **Exit**: Host `SettingsScreen` floating back button / system `BackHandler` popping `modeStack` `[code] ui/SettingsScreen.kt:208-221`.

## 4. Interactive Actions & Controls

| Control / Tag | Trigger | Effect | Source |
|---|---|---|---|
| `profile_photo_edit_button` (`48.dp`) | Tap | Opens `ModalBottomSheet` photo source chooser (Gallery `PickVisualMedia` or Camera `TakePicture`). | `[code] ui/ProfileSettingsView.kt:269-445,610-627` |
| `profile_name_edit_button` / `profile_phone_edit_button` (`48.dp`) | Tap | Toggles inline `BasicTextField` + auto-requests focus; tapping check clears focus & locks field. | `[code] ui/ProfileSettingsView.kt:650-661,711-722,940-945` |
| `profile_birthday_card` / `profile_birthday_picker_button` | Tap | Clears inline edit focus & opens `BirthdayWheelPickerSheet`. | `[code] ui/ProfileSettingsView.kt:682-695` |
| `profile_save_button` (`54.dp`) | Tap | Updates Clerk `firstName`/`lastName`/`unsafeMetadata` (`phone`, `birthDate`) on IO dispatcher, reloads Clerk user, updates DataStore via `viewModel.updateAuthProfile`, shows inline banner. | `[code] ui/ProfileSettingsView.kt:785-884` |

## 5. Data Binding & Formatting
- Observes ViewModel flows (`authUserName`, `authUserEmail`, `authUserPhotoUrl`, `authUserPhone`, `authUserBirthDate`) AND `Clerk.userFlow` (`LaunchedEffect(Unit)` calls `user.reload()`) `[code] ui/ProfileSettingsView.kt:191-263`.
- Writes photo updates asynchronously via `user.setProfileImage(tempFile)` after `ImageCropEditorDialog` `[code] ui/ProfileSettingsView.kt:447-506`.
- Name splitting trims whitespace on spaces: single token sets `lastName = ""`; multi-token joins trailing words into `lastName` `[code] ui/ProfileSettingsView.kt:803-811`.

## 6. Screen States & Child Modals
- **Photo Source `ModalBottomSheet`**: Gallery option (`PinkPrimary` badge) & Camera option (`#3B82F6` badge via `FileProvider` URI) `[code] ui/ProfileSettingsView.kt:289-445`.
- **`ImageCropEditorDialog`**: Fullscreen crop confirm uploads JPEG via Clerk SDK & updates `photoUrl` immediately from local URI before remote refresh `[code] ui/ProfileSettingsView.kt:447-505`.
- **`BirthdayWheelPickerSheet`**: Shared 3D cylindrical date picker (`screens/shared/shared-modals-and-pickers.md`) `[code] ui/ProfileSettingsView.kt:508-518`.

## 7. Tokens & Signature Components
- Shared pickers/editors: [`BirthdayWheelPickerSheet` & `ImageCropEditorDialog`](../shared/shared-modals-and-pickers.md).
- Colors: `PinkPrimary`, `NavyDark`, `TextLight`, `#FCE7F3`/`#E2E8F0` gradient, inline status greens/reds `[code] ui/ProfileSettingsView.kt:545-550,751-753`.

## 8. Conduct Links
- Inputs & inline edit locks -> `conduct/inputs-and-forms.md`
- Async save feedback banner -> `conduct/feedback.md`
- Photo Picker compliance -> `conduct/navigation.md`

## 9. Known Gaps & Deltas
- Local state `isInitializedFromClerk` is declared (`L202`) and never read `[code] ui/ProfileSettingsView.kt:202`.
- `iconTint` and `iconBg` params on `ProfileFieldCard` are passed distinct theme colors at every call site (`L646, L678, L707, L739`), yet ignored inside `ProfileFieldCard` which hardcodes `#F8FAFC` background and `#64748B` icon tint `[code] ui/ProfileSettingsView.kt:972-985`.
- Image upload failures to Clerk (`L496-498`) log to Logcat without surfacing an error message to the user `[code] ui/ProfileSettingsView.kt:496-498`.
