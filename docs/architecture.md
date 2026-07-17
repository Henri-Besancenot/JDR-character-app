# Android application architecture

- Work item: ARCH-001
- Scope: requested first version
- Governing decision: [ADR 0001](adr/0001-android-architecture.md)

## System context

The application is offline-first. It has no runtime dependency on
Pathfinder-Fr after a rule pack has been imported. The Android app owns user
interaction, local persistence, rule evaluation, search, and JSON transfer. A
separate JVM tool obtains Pathfinder-Fr pages, converts supported content to a
versioned rule pack, and produces validation evidence.

```text
Pathfinder-Fr
     |
     v
JVM rules importer -> versioned rules JSON + manifest + report
                                      |
                                      v (user-selected local import)
Android app -> RulesDatabase -> pure rules engine -> UI/ViewModels
           -> CharacterDatabase ------^        -> character JSON/backup
```

## Module plan

Start with the following modules. Split further only when ownership or build
cost demonstrates a need.

| Module | Responsibility | May depend on |
|---|---|---|
| `:app` | Android entry point, navigation graph, dependency wiring | feature and core modules |
| `:core:model` | Domain IDs, value objects, character facts, rules, results | Kotlin standard library |
| `:core:rules` | Prerequisites, effects, stacking, derived values, level-up and reminder evaluation | `:core:model` |
| `:core:database` | Both Room databases, entities, DAOs, migrations, mappers | `:core:model` |
| `:core:transfer` | Versioned JSON DTOs, validation, import/export orchestration | `:core:model`, `:core:database` |
| `:core:ui` | Shared Material 3 components, accessibility conventions, source-link UI | Compose, `:core:model` |
| `:feature:characters` | Character list, dashboard, notes | core modules |
| `:feature:creation` | Stepwise creation drafts and commit | core modules |
| `:feature:rules` | Offline search and rule detail | core modules |
| `:feature:levelup` | Level-up draft, eligible choices, validation and commit | core modules |
| `:feature:combat` | Combat session, counters, resources, effects, reminders | core modules |
| `:feature:transfer` | Storage Access Framework import/export screens | core modules |
| `:tools:rules-importer` | JVM CLI fetch/snapshot/parse/normalize/validate/emit pipeline | shared JSON DTO definitions, JVM libraries; never Android modules |

Dependency rules:

- Features do not depend on other features; navigation coordinates them through
  typed route arguments containing IDs, not serialized objects.
- `core:model` and `core:rules` contain no Android, Room, Compose, or network API.
- Database entities and JSON DTOs are boundary types mapped explicitly to domain
  models.
- UI never calls DAOs or parses rule expressions directly.
- Repositories expose `Flow` for observed state and suspend functions for
  commands. Multi-row user actions run in Room transactions.

## Presentation and state flow

Each screen uses a ViewModel with one immutable `UiState` and typed `UiAction`s.
Long-lived state is read from repositories; `SavedStateHandle` keeps only route
IDs and transient restoration keys. One-off navigation and document-picker
requests are explicit effects and must not be replayed as state.

Creation and level-up operate on persisted drafts. Each step can be resumed.
Finalization runs full validation and commits all resulting character facts in a
single transaction. Back navigation never partially mutates the live character.
The UI shows why an option is available, unavailable, or requires manual review,
including the originating rule and Pathfinder-Fr URL.

## Domain and persistence model

All persisted records use UUIDs for user-owned objects and deterministic,
namespaced string IDs for imported rules. Money and quantities use integer base
units; rules values use integers or explicit rational/dice value objects rather
than floating point. Dates are ISO-8601 instants where wall-clock time matters.

### CharacterDatabase

Principal aggregates and tables:

- `Character`: identity, name, pinned `rulePackId`, ancestry/race reference,
  experience, alignment, campaign metadata, creation status.
- `CharacterClassLevel`: one row per gained level, class/archetype references,
  chosen HP and level metadata. This supports multiclass history without storing
  one mutable class/level pair.
- `AbilityScore`, `SkillRank`, `CharacterFeat`, `CharacterSpell`,
  `CharacterAbility`: selected facts and their acquisition level/source.
- `InventoryEntry`, `EquipmentState`, `Currency`: quantity, equipped state,
  charges/ammunition, and optional custom item snapshot.
- `Note`: typed campaign, quest, NPC, loot, reminder, or homebrew text.
- `ActiveEffect`: source, timing, duration, typed modifiers when modeled, and
  manual description otherwise.
- `TrackedResource`: maximum rule, current uses, reset cadence, and source.
- `CombatSession`, `CombatantState`, `ReminderState`: round/turn state, current
  and temporary HP, consumed resources, acknowledged reminders.
- `CreationDraft`, `LevelUpDraft`, `DraftChoice`: resumable proposed changes;
  drafts never count as live character facts.
- `ManualRuling`: explicit override, rationale, affected rule, and timestamp.

Derived totals are not authoritative columns. They are calculated from facts and
may be cached only with a fingerprint containing character revision, rule-pack
ID, and engine version. Cache misses or mismatches recalculate.

### RulesDatabase

Every rule row contains `id`, `rulePackId`, localized name, category, source URL,
source page key, description, extraction status, and structured-mechanics status.
Category-specific tables include:

- race and racial traits;
- class, class progression, class abilities, spellcasting progression;
- archetype and replaced/altered class features;
- skill;
- feat;
- spell and class spell-list membership;
- item, weapon, armor, and equipment properties;
- condition and combat-rule reference;
- prerequisite expression nodes;
- effect/modifier definitions;
- reminder definitions and related-rule links.

`RulePack` stores schema version, ruleset/locale, content version, source snapshot
metadata, attribution, hash, import status, and activation time. Pack membership
is part of every key/index. Room FTS indexes rule names, aliases, summary, and
searchable description; filters use category and structured columns. Search
results always carry source URL and pack identity.

No character row relies on a mutable rule name. A repository resolves
`(rulePackId, ruleId)` and returns either the rule or an explicit missing-reference
result. Pack deletion is refused while referenced by a character or export draft.

## Rules engine

The engine is a set of pure functions over a `CharacterSnapshot`, a `RuleView`,
and an optional evaluation context such as proposed level or combat phase.

### Prerequisites

```text
PrerequisiteExpr
  All(children) | Any(children) | Not(child)
  AbilityAtLeast | TotalLevelAtLeast | ClassLevelAtLeast
  BaseAttackAtLeast | SkillRanksAtLeast | HasFeat | HasRace
  HasSpellcasting | HasProficiency | AlignmentMatches | ManualText
```

Each evaluation returns status plus a tree of passed, failed, and unknown reasons.
`ManualText` always produces `MANUAL_REVIEW`. The same evaluator drives creation,
feat selection, spell access, class/archetype qualification, and level-up.

### Effects and derived values

An effect identifies its source, target statistic, operation, typed bonus/penalty,
value expression, applicability condition, duration, and optional resource.
Calculation proceeds in stable phases:

1. Build base facts from scores, level history, and rules progressions.
2. Resolve granted racial/class/archetype abilities.
3. Apply equipment, feats, conditions, and active effects.
4. Apply Pathfinder stacking and replacement rules by typed source/category.
5. Produce totals and a complete contribution/exclusion explanation.

The engine must have golden tests for ability modifiers, HP, AC, initiative, base
attack, saves, skills, attacks/damage, spell DC/caster level, and non-stacking
bonuses before those values are labeled authoritative in the UI.

### Level-up

`BuildLevelUpPlan` compares the next class progression entry with the snapshot and
returns mandatory changes and choice slots: HP, skill points, ability increases,
feats, class/archetype abilities, spells known/prepared/slots, and class-specific
choices. Candidates pass through the prerequisite evaluator. The player chooses;
the engine never ranks or auto-selects options. `ValidateLevelUpDraft` reruns all
rules against the complete proposed state immediately before atomic commit.

Archetype replacements are explicit links from an archetype feature to replaced
class features and levels. If an imported replacement cannot be modeled, that
archetype/level transition is manual-review rather than guessed.

### Combat reminders

Abilities, spells, items, effects, and user reminders may define triggers such as
`COMBAT_START`, `TURN_START`, `TURN_END`, `ROUND_START`, `RESOURCE_LOW`, or
`DURATION_EXPIRING`. At a transition the engine filters definitions against the
actual character, active effects, equipped inventory, prepared spells, and
remaining resources. Dismissal/acknowledgement is session state. The first version
tracks and reminds; it does not simulate actions or automatically consume items.

## Rules acquisition and import

`:tools:rules-importer` is a reproducible pipeline:

1. **Fetch:** retrieve allowed pages with an identifiable client, throttling,
   retries, cache, and access-policy compliance.
2. **Snapshot:** save raw pages and retrieval metadata so parsing tests do not hit
   the live site.
3. **Parse:** use page-family parsers for races, classes/progression, feats,
   spells/lists, skills, conditions, and equipment.
4. **Normalize:** create deterministic IDs, normalize links and units, separate
   prose from typed prerequisites/effects, and preserve original French text.
5. **Validate:** enforce schema, unique IDs, valid internal references, source URL
   presence, expected table relationships, and plausible count/change thresholds.
6. **Emit:** write deterministic JSON, manifest, content hash, unresolved-mechanics
   report, broken-link/reference report, and category counts.

Parser selectors are isolated by page family. Saved HTML fixtures and golden JSON
detect site-layout regressions. A large count drop, missing required source URL,
duplicate ID, dangling reference, or newly unparsed required field fails the
pipeline instead of publishing a degraded pack.

The Android importer never fetches the site. It uses the system document picker,
checks a configurable file-size/record-count/depth limit, decodes strictly while
allowing documented forward-compatible fields, validates into a `STAGING` pack in
a transaction, then marks it `READY` and switches the active pack. Failure removes
only staged rows and leaves the current pack and all characters untouched.

## JSON contracts

Both transfer types use a common envelope:

```json
{
  "schemaVersion": 1,
  "type": "character|rulePack",
  "exportedAt": "2026-07-17T00:00:00Z",
  "producer": { "appVersion": "...", "engineVersion": "..." },
  "contentHash": "sha256:...",
  "payload": {}
}
```

A rule-pack payload contains its manifest, attribution, source snapshot, and typed
category arrays. Every rule includes its stable ID, source URL, source page key,
raw/normalized description, prerequisites/effects, related IDs, and modeling
status. Deterministic field/order conventions make hashes and diffs repeatable.

A character payload contains user-owned facts, level history, selections,
inventory, notes, effects, resources, rule-pack identity, manual rulings, and
optional diagnostic computed snapshots. It does not embed the entire rules pack.
On import, unresolved rule-pack references are reported before the user chooses to
cancel, import the corresponding pack, or retain an explicitly degraded copy.
Imports never overwrite an existing character unless the user explicitly chooses
replacement and a recoverable backup has been created.

Schema migrations are explicit DTO-to-DTO transformations with fixtures for every
supported historic version. Unknown major schema versions fail with a useful
message rather than partially importing.

## Security, privacy, and resilience

- Use the Storage Access Framework; do not request broad filesystem access.
- Treat imported JSON and scraped text as untrusted: bound input, reject duplicate
  keys/IDs where ambiguity matters, validate URLs and references, and never
  deserialize executable class names or expressions.
- Render imported content without script execution. External source URLs open via
  an explicit user action and allow only `https` for shipped rules.
- Character exports may contain private notes; show the destination and contents
  warning before export. No analytics or network transmission is required.
- Room imports, draft commits, and level-ups are transactional. Before destructive
  replacement, create a recoverable export and require confirmation.
- Database migrations have upgrade tests using representative prior schemas; no
  destructive fallback is enabled for character data.

## Testing and delivery gates

- `core:rules`: table-driven and golden unit tests, including boundary,
  prerequisite explanation, stacking, archetype replacement, and level-up cases.
- `tools:rules-importer`: saved-page parser tests, golden JSON, reference integrity,
  deterministic-output, and change-threshold tests.
- `core:database`: DAO, transaction, search, rule-pack activation/retention, and
  Room migration tests.
- `core:transfer`: malformed/bounded input, hash, schema migration, round-trip, and
  rollback-on-failure tests.
- Features: ViewModel state tests and Compose tests for creation, source links,
  unavailable-choice explanation, level-up resume/commit, combat triggers, and
  import errors.
- Walking-skeleton acceptance: import a small fixture pack, create and save a
  character using cited race/class data, reopen it offline, level it using one
  validated choice, start combat and acknowledge a generated reminder, then
  export/import the character without semantic loss.

Release evidence must bind review, tests, and the APK to the exact revision and
rule-pack hash. Any changed revision or pack invalidates prior approval.

## Suggested implementation order

1. App shell, navigation, theme, domain IDs, both Room databases, and fixture rule
   pack import.
2. Rules browser with FTS search, detail, source links, and offline verification.
3. Persisted character-creation draft for race, class, ability scores, and one
   prerequisite-driven feat; save and reopen dashboard.
4. Explainable derived-stat engine and dashboard integration.
5. Level-up draft/validation/atomic commit for supported progression mechanics.
6. Combat session, HP/resources, active effects, and trigger-based reminders.
7. Character/rule-pack JSON round trips, backup/replacement safeguards, and schema
   migration fixtures.
8. Expand importer categories and mechanics only behind category completeness and
   quality gates.

This order produces a thin end-to-end application before broadening Pathfinder
coverage and avoids presenting imported prose as implemented game logic.
