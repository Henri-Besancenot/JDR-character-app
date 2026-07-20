# Product Backlog

The stable IDs below are authoritative for first-version traceability. Priority
reflects delivery order and dependency, not implementation estimates.

| Rank | ID | Title | Priority | Depends on | First version |
|---:|---|---|---|---|---|
| 1 | STORY-001 | Import a cited local rules database | P0 | — | Yes |
| 2 | STORY-002 | Browse and search rules offline | P0 | STORY-001 | Yes |
| 3 | STORY-003 | Manage multiple local characters | P0 | — | Yes |
| 4 | STORY-004 | Roll abilities and choose an explainable class/race fit | P0 | STORY-001, STORY-003 | Yes |
| 5 | STORY-005 | Complete first HP, skills, feats, and dependent choices | P0 | STORY-004 | Yes |
| 6 | STORY-006 | Complete spells, equipment, and derived values | P0 | STORY-004, STORY-005 | Yes |
| 7 | STORY-007 | Use the character dashboard | P0 | STORY-006 | Yes |
| 8 | STORY-008 | Complete a guided level-up | P0 | STORY-006 | Yes |
| 9 | STORY-009 | Run combat reminder mode | P0 | STORY-007 | Yes |
| 10 | STORY-010 | Manage inventory and equipment effects | P1 | STORY-006 | Yes |
| 11 | STORY-011 | Track spells, abilities, and active effects | P1 | STORY-007 | Yes |
| 12 | STORY-012 | Keep campaign and character notes | P1 | STORY-003 | Yes |
| 13 | STORY-013 | Import, export, and back up JSON data | P0 | STORY-001, STORY-003 | Yes |

## Cross-cutting acceptance expectations

- Every rule-backed option displays or exposes its retained Pathfinder-Fr source URL.
- Rule-dependent flows work offline after a valid rules database is imported.
- The app never recommends, optimizes, or automatically chooses character upgrades.
- Invalid or incompatible imported JSON does not overwrite the last usable local data.
- Persisted character changes survive process termination and app restart.
- Calculations and eligibility checks use persisted character state plus imported rules.
- Creation follows the authoritative order in `creation-flow.md`; a later step cannot
  silently run from stale class, race, ability, or prerequisite state.
- Class/race rankings are advisory, reproducible from visible inputs, and never hide
  another rules-valid option.

## Deferred backlog candidates

- Multiclass progression, pending explicit rules and UX specification.
- Full archetype replacement behavior if not included in the confirmed first-release boundary.
- Cloud sync, accounts, multiplayer, GM tools, and campaign sharing.
- General homebrew rule definitions beyond free-text notes.
- Additional source sites or automatic in-app content synchronization.

## Refinement blockers

- Content licensing/redistribution and attribution requirements must be resolved before distributing scraped data.
- Pathfinder edition/content boundary, score-generation methods, HP methods, Android SDK, and UI language require product decisions.
- QA must review each story's criteria before it is marked Ready under the repository workflow.
