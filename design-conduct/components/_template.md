# Component Template (`PiggyUI`)

Every file under `design-conduct/components/` documents a signature, hero, motion, chart, or reusable (`>=3` call sites) component in platform-neutral form so another team or agent can reproduce exact geometry, colors, motion, haptics, states, and conduct.

## Required Sections per Component

1. **Identity & Provenance**: Component name, classification (`Signature` / `Hero` / `Motion` / `Chart` / `Reusable`), source file(s) & line ranges (`[code]`), and call sites (`[code]`).
2. **Purpose & Mental Model**: Why it exists and what user/system tension it solves (`[owner]`, `[owner-doc: ...]`, or `[inferred]` from code structure).
3. **Anatomy & Slots**: Structural tree, optional/required slots, and text/icon/badge hierarchy.
4. **Tokens & Dimensions**: Explicit size, padding, radius, stroke, typography, and color mappings referencing `tokens/*.json` (and flagging hardcoded drift).
5. **States**: Default, active/pressed, dragging/scrolling, disabled, loading, empty, error, and RTL behavior.
6. **Motion & Physics**: Duration, easing, spring damping/stiffness, frame loop math, or Lottie playback triggers.
7. **Haptics & Feedback**: Exact `LocalHapticFeedback` / toast / inline banner triggers (or explicit `NONE` when absent).
8. **Accessibility & Hit Targets**: `minimumInteractiveComponentSize` / `>=48dp` targets, `testTag` naming, `contentDescription`, TalkBack semantics.
9. **Conduct Cross-References & Drift Notes**: Links to `conduct/*.md` rules and known code clones or owner-vs-code gaps.
