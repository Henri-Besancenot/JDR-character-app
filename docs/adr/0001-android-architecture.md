# ADR 0001: Offline-first Android architecture and data-driven Pathfinder rules

- Status: Accepted for first-version implementation
- Date: 2026-07-17
- Work item: ARCH-001
- Decision owners: Architect / Technical Lead

## Context

The product is a native Android companion for Pathfinder RPG characters. The
first version must create and save multiple characters, browse imported
Pathfinder-Fr rules offline, validate character creation and level-up choices,
track combat resources and reminders, and import/export both characters and rule
data as JSON. Every presented rule option must retain a link to its source page.

Rules are product data, not UI constants. They are large, evolve independently
from the app, contain relationships and prerequisites, and may be partially
structured by an importer. User data has different lifecycle and backup needs.
Calculations must be explainable and deterministic; the app must never silently
treat an unparsed prerequisite as satisfied.

The mandated Android technologies are Kotlin, Jetpack Compose, Material 3,
MVVM, Room, Kotlin Serialization, and Navigation Compose. The rules extractor
must be a separate module and must not run as a web scraper on the device.

## Decision

### Application structure

Build a single-activity Compose application with unidirectional state flow:

`Compose UI -> ViewModel -> use case -> repository -> Room / rules engine`

ViewModels expose immutable screen state and receive typed user intents. Domain
and rules code is pure Kotlin and has no Android, Compose, Room, or networking
dependency. Room entities and JSON DTOs are not exposed directly to UI code;
explicit mappers isolate schema and transport changes.

Use feature modules around user journeys and a small set of reusable core
modules. The separate rules importer is a Kotlin/JVM command-line module. The
detailed dependency direction is defined in `docs/architecture.md`.

### Persistence boundaries

Use two Room databases:

1. `CharacterDatabase` owns mutable player data: characters, ability scores,
   class levels, selected feats and spells, inventory, notes, level-up drafts,
   combat sessions, effects, reminders, and resource usage.
2. `RulesDatabase` owns imported reference data and search indexes. All rule
   rows belong to a versioned rule pack. Imports stage a complete new pack,
   validate it, then activate it atomically. Characters pin the rule-pack ID
   used for validation; an active pack change does not silently reinterpret an
   existing character.

Stable string rule IDs cross the database boundary; there are no cross-database
foreign keys. Missing references are reported as data-integrity problems and
remain visible to the user. Old rule packs referenced by characters are retained
until the user explicitly migrates those characters or deletes them.

### Rules representation and evaluation

Represent supported mechanics as typed data rather than executable scripts or
free-form expressions. A prerequisite is a recursive expression (`all`, `any`,
`not`) whose leaves include ability minimum, total or class level, base attack
bonus, skill ranks, owned feat, race, spellcasting, alignment, and proficiency.
Effects use typed targets, values, conditions, duration, source, and Pathfinder
stacking category. Unsupported prose is retained with its source and marked
`UNMODELED`.

The rules engine returns an explanation with every result:

- `ELIGIBLE`: all modeled prerequisites pass;
- `INELIGIBLE`: at least one modeled prerequisite fails; or
- `MANUAL_REVIEW`: source data is missing, ambiguous, or unmodeled.

Only `ELIGIBLE` choices are offered as rule-valid. `MANUAL_REVIEW` content may be
viewed with a clear warning and source link, but is never silently accepted as a
valid automated choice. Homebrew/manual overrides are explicit user decisions
stored with a note; they do not modify imported rules.

Derived statistics are calculated from immutable character facts plus granted
abilities, equipment, active effects, and typed modifiers. Results include a
breakdown by source so HP, AC, initiative, attacks, saves, skills, spell DCs, and
resource limits can be explained in the UI and tested independently.

### Import and export

The JVM importer follows `fetch -> snapshot -> parse -> normalize -> validate ->
emit`. Page-family parsers use saved fixtures and generate deterministic JSON,
an import report, and a manifest containing source URLs, retrieval metadata,
counts, schema version, and content hash. Scraping must respect Pathfinder-Fr
terms, attribution requirements, access policy, and conservative request rates.

Android imports local JSON selected through the Storage Access Framework. It
streams and validates bounded input into a staged rule pack; schema, identifiers,
references, counts, and content hash must pass before activation. Imported text
is rendered as text or sanitized supported markup, never executable HTML or code.

Character and rule-pack exports use separate versioned Kotlin Serialization DTOs
inside a common envelope. Computed values are optional diagnostic snapshots, not
authoritative state; they are recalculated after import. Character import creates
a new identity by default and validates rule references before commit.

### First-version delivery boundary

The first version delivers the data structures and vertical journeys for local
character creation, race/class/feat/spell browsing and selection, explainable
level-up choices, combat reminders/resource tracking, and JSON transfer. It does
not implement automatic optimization, automatic upgrade selection, a complete
combat simulator, background website scraping, accounts, or cloud sync.

Archetype, equipment, skill, condition, and other rule categories share the same
model/import extension points. A category is exposed as rules-valid only after
its parser, typed mechanics, validation, and tests exist; retaining and displaying
source prose is not equivalent to implementing its mechanics.

## Consequences

### Positive

- Character data remains usable and deterministic when rule imports change.
- Pure Kotlin rules are fast to test and reusable by creation, level-up, combat,
  inventory, and dashboard features.
- Typed mechanics prevent arbitrary imported content from executing in the app.
- Staged imports and versioned envelopes provide recoverability and forward
  migration paths.
- Source provenance and calculation explanations are first-class data.

### Costs and risks

- Two databases require explicit reference-integrity checks and pack retention.
- Accurately modeling Pathfinder stacking, replacements, and prerequisites is an
  incremental domain effort; unsupported mechanics require honest manual-review
  behavior.
- The source site's structure may change. Fixture-based parsers and import
  reports are required to detect silent extraction loss.
- Rule-text redistribution, attribution, and scraping permission must be
  confirmed before shipping a populated pack. Architecture approval is not legal
  approval.

## Alternatives considered

- **One Room database:** simpler joins, but rule replacement and user backup have
  coupled migrations and failure domains. Rejected.
- **Hard-coded rules in Kotlin:** initially quick, but not maintainable,
  source-traceable, or independently importable. Rejected.
- **Generic scripting expression language:** flexible but increases security,
  debugging, and explainability risk. Rejected for the first version.
- **Scrape on the Android device:** avoids a build-time pipeline but harms
  reliability, offline behavior, and source-site governance. Rejected.
- **Store only JSON and query in memory:** simple import, but poor relational
  integrity and search/scaling behavior. Rejected; JSON is the interchange format
  and Room is the operational store.

## Follow-up decisions

- Confirm minimum/target Android API and accessibility/performance budgets.
- Approve the distributable rule-pack licensing and attribution policy.
- Record JSON schema evolution and database migration policy before the first
  public export format is declared stable.
- Specify the supported Pathfinder edition/locale and the precise first release
  rule-category completeness matrix in product requirements.
