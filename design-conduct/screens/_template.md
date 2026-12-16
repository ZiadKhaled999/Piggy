# Screen Documentation Template

Every document in `design-conduct/screens/` describes one top-level screen (plus any tightly coupled child modals, sheets, or dialogs owned exclusively by that screen). Keep each file under 400 lines and tag every non-trivial claim with provenance (`[code]`, `[git]`, `[owner]`, `[owner-doc: path]`, `[inferred]`).

## Required Sections

1. **Header Metadata**
   - Route(s) / Host, Source File(s) with line ranges, Screen Type (`top-level tab` / `pushed screen` / `modal flow`), Owner Tier (`best-in-class` [owner] / `standard` / `specialty`).
2. **Purpose & Mental Model**
   - One-paragraph user goal and surface posture.
3. **Layout Hierarchy**
   - Top-to-bottom structural breakdown (root surface, sticky/scrolling regions, cards, charts, floating chrome, bottom clearance).
4. **Entry & Exit Routes**
   - Incoming routes/triggers, outgoing destinations, system back handling (`BackHandler` vs `navController.popBackStack()`).
5. **Interactive Actions & Controls**
   - Table or bullet list mapping control (`testTag` if any) → gesture/trigger → immediate UI feedback + state/navigation effect + hit-target notes.
6. **Data Binding & Formatting**
   - Key observables, currency formatting, privacy masking (`isPrivacyMode`), empty/filtered edge rules.
7. **Screen States**
   - Populated, Empty, Loading, Error, Privacy-masked, Filtered/Search-zero, and Child Modals/Sheets/Dialogs.
8. **Tokens & Signature Components Used**
   - References to `tokens/*.json` and `components/*.md` (avoid copying component internals verbatim; link and note screen-specific overrides).
9. **Conduct Links**
   - Cross-references to rule IDs in `conduct/*.md`.
10. **Known Gaps & Owner-vs-Code Deltas**
    - Accessibility (`48.dp` target violations, missing `contentDescription`), hardcoded hexes outside theme tokens, pattern inconsistencies, or dead branches.
