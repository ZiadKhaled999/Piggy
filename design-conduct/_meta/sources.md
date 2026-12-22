# Sources & Provenance Inventory

Every claim in `design-conduct/` MUST carry one of the following provenance tags:

| Tag | Meaning | Verification Rule |
|---|---|---|
| `[code]` | Observed directly in source/resource files | Must cite `path:line` or `path:start-end` |
| `[git]` | Observed in git commit history | Marked `NOT FOUND` here — see Git Status below |
| `[owner]` | Stated directly in the Owner Brief prompt | Never contradicted; code contradictions go in **Gap** |
| `[owner-doc: path]` | Stated in an existing repository markdown doc | Must cite exact doc path and section/line |
| `[inferred]` | Synthesized from multiple code/doc facts | Must list explicit supporting evidence |

---

## Git & Owner Documentation Status

- **`.git` Repository**: **NOT FOUND** in workspace or parent directories (`git rev-parse --is-inside-work-tree` failed; only `.github/workflows/build-aab.yml` exists). Impact: Phase 5 commit timelines (`git log`, `git log --follow`, `git show --stat`) cannot be extracted and are recorded in `OPEN_QUESTIONS.md`.
- **Owner Skill / Contract / Conduct Files**: Standalone `*skill*`, `*contract*`, `*conduct*`, `*.mdc`, or `*.prompt` files were **NOT FOUND** in the repository. Only the engineering/product docs listed below exist.

---

## Primary Inputs Used

| Source | Type | Provenance Tag | Notes |
|---|---|---|---|
| `app/src/main/java/com/oryno/piggy_ledger/**` | Source (171 Kotlin files, 98,030 lines) | `[code]` | Authoritative ground truth for tokens, components, screens, conduct |
| `app/src/main/res/**` | Android resources (XML layouts, strings, colors, drawables, font) | `[code]` | Palette XML, theme XML, 3 locales (`en`, `ar`, `ar-rEG`), 1 TTF font, 261 drawables |
| `app/src/main/assets/**` | Assets (83 files) | `[code]` | `streak.json`, 7 `useanimations/*.json`, 3 `piggy_streak_messages*.json`, 72 `knowledge_hub/*.md` |
| `app/build.gradle.kts`, `gradle/libs.versions.toml` | Build config (`versionCode = 833`, `versionName = "4.4.6.20261210"`) | `[code]` | Active vs commented dependencies and build configuration |
| `AGENTS.md` | Repo rules | `[owner-doc: AGENTS.md]` | Build/test setup, Room/DataStore/backup/sync architecture conventions |
| `app/README.md`, `README.md` | Project documentation | `[owner-doc: app/README.md]` | Feature overview & explicit UI token rule (`app/README.md:81`) |
| `changelog/*.md` (28 dated files + `README.md`) | Release & design changelogs | `[owner-doc: changelog/...]` | Dated `2026-12-08` to `2026-12-18`; primary source of recorded design history |
| `changelog/fixes/*.md` (3 files), `changelog/first_install_crash_fixes/*.md` (6 files) | Engineering audits | `[owner-doc: changelog/fixes/...]` | Sync, audit phases 1–5, PostHog replay masking, onboarding gate durability, startup & recovery behavior |
| `app/src/main/assets/knowledge_hub/**/*.md` (72 files) | In-app help guides (EN & `ar_egy`) | `[owner-doc: knowledge_hub/...]` | User-facing behavior & terminology descriptions |
| `design-survey.md` | Prior automated read-only survey (896 lines) | Map only | Used strictly as navigation map; counts & symbols re-verified in code |

---

## Excluded / Forbidden Inputs (Never Read or Used)

Per owner instruction:
- All workspace media staging directories, beta imagery folders, and excluded legacy icon artwork remain unread and omitted.
- No screenshots generated, no Roborazzi execution, no builds or tests executed.
