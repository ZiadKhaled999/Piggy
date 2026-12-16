# Decision Record (ADR) Template

Every Architecture/Design Decision Record (ADR) in `design-conduct/decisions/` documents **WHY** PiggyUI looks and behaves as it does, reconstructing evolution from `[code]`, `[changelog]`, `[fixes]`, `[owner]`, and `[git]` (note: `.git` is absent in this snapshot, so commit diffs are marked `[git: NOT FOUND]` and pre-changelog lineage is tracked in `../OPEN_QUESTIONS.md`). Keep every ADR strictly `<400` lines.

```markdown
# ADR-XXX: <Concise Title>

- **Status**: Accepted | Superseded | Partial / Drift Detected
- **Date / Era**: <YYYY-MM-DD or Snapshot state>
- **Sources**: `[owner]`, `[code] <paths>`, `[changelog] <file>`, `[git: NOT FOUND]`

## Context
Why the previous UI/behavior failed user taste, performance, trust, or craft goals.

## Decision
What PiggyUI chose instead (tokens, components, motion, architecture, and constraints).

## Evolution & Evidence
Timeline reconstruction from available sources (explicitly flagging `[git: NOT FOUND]` where commit-level history is unavailable).

## Consequences & Drift
- Positive outcomes verified in current `[code]`.
- Remaining regressions, partial adoptions, or unresolved questions (`../OPEN_QUESTIONS.md`).
```
