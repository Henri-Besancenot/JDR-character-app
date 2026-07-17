# Test Strategy

- Work item: QA-001
- Status: baseline aligned to STORY-001 through STORY-013; execution pending an executable build
- Scope: first release described by the user, with full-product risks retained for design coverage
- Quality owners: QA Lead, Test Engineer, Security Reviewer, UX/Accessibility Reviewer
- Rules oracle: the approved, pinned Pathfinder-Fr rule-pack version and its retained source URLs

## Quality objectives

The application must preserve character data, calculate Pathfinder values deterministically,
show only legal choices (or clearly explain why eligibility is unknown), remain useful without
network access after a rule pack is installed, and expose every rules-derived result with enough
provenance to audit it. A passing UI demonstration is not sufficient evidence for calculations,
eligibility, persistence, import safety, or accessibility.

The first-release critical journeys are:

1. Install or import a valid rules pack and use the rules browser offline.
2. Create, save, reopen, and switch between multiple characters.
3. Complete race, class, abilities, skills, feats, spells, and equipment choices with validation.
4. Recalculate the dashboard after a choice or equipment/effect change.
5. Level up without the application choosing upgrades for the player.
6. Start and operate combat tracking, then persist its state across process recreation.
7. Export, import, and back up characters without silent loss or cross-contamination.

## Risk priorities

| Priority | Risk | Required evidence |
|---|---|---|
| P0 | Incorrect rule calculation or illegal option changes a character | Pure-engine unit, boundary, property, and pinned golden tests |
| P0 | Import corrupts or replaces valid character/rule data | Adversarial parser tests plus transactional Room integration tests |
| P0 | Level-up partially commits or applies twice | Atomicity, rollback, idempotency, and process-death tests |
| P0 | Rule-pack version changes alter an existing character silently | Version-pinning and compatibility tests with recorded pack identity |
| P1 | Offline mode depends on unavailable web content | Airplane-mode end-to-end suite after import and after restart |
| P1 | Compose controls or dynamic combat state are inaccessible | Automated semantics checks plus TalkBack, keyboard, font-scale, and contrast review |
| P1 | Scraped prose is mistaken for executable mechanics | Import diagnostics, typed-AST validation, and unknown-eligibility tests |
| P1 | Active effects, equipment, or conditions stack incorrectly | Rule-engine table tests covering typed bonuses, suppression, expiry, and recomputation |
| P2 | Search, notes, or inventory state is lost under normal lifecycle events | Repository/UI integration and process-recreation tests |

## Test layers and ownership

### Static and build checks

Run formatting, lint, Kotlin compilation, Compose lint, dependency/secret scanning, Room schema
export validation, and release build checks on every candidate revision. Warnings affecting data
safety, accessibility, or unsupported API behavior are release findings rather than informational
noise.

### Pure Kotlin rules-engine tests

Most rules evidence belongs below the UI. Use table-driven fixtures and immutable snapshots tied
to a specific rule-pack version. Cover positive, negative, boundary, and `unknown` outcomes for
every typed prerequisite/effect node. Add property tests for invariants such as deterministic
evaluation, order independence where rules declare no ordering, no mutation during preview, and
round-trip stability of supported rule expressions.

High-risk calculation partitions include:

- ability modifiers, especially scores below 10 where mathematical floor differs from truncation;
- hit points by level, hit die, Constitution changes, temporary HP, damage, healing, and zero bounds;
- armor class variants and typed/untyped stacking, touch/flat-footed applicability, shields,
  armor, size, Dexterity caps, conditions, and active effects;
- initiative, speed, attacks, damage, saving throws, spell failure, and armor-check penalties;
- base attack and save progression across levels, archetype substitutions, and any supported
  multiclass combination;
- skill-rank caps, class-skill effects, ability links, penalties, temporary modifiers, and level changes;
- feat/class/archetype/spell prerequisites using AND/OR/NOT, thresholds, dependency chains,
  missing facts, and circular or malformed references;
- spell lists, known/prepared state, slots, spell DC, caster level, limited uses, and reset behavior;
- level-granted feats, ability increases, class features, spell choices, skill points, and
  archetype replacements;
- consumables, ammunition, ability uses, effect duration, round boundaries, and removal/reversal.

For each formula, retain the source rule URL, fixture input, expected intermediate terms, expected
result, and rule-pack digest. Golden values must be reviewed independently against the cited
Pathfinder-Fr rule, not copied from the implementation.

### Importer and JSON contract tests

Test the separate importer/scraper as an untrusted-data boundary. A supported JSON document must
have a versioned envelope, declared entity type, stable identifiers, rule-pack or character
identity, schema version, and verified content hash. The final schemas remain an architecture
deliverable; tests must freeze them before release.

Cover:

- valid current, valid older/migratable, unsupported future, missing-field, extra-field, reordered,
  and empty documents;
- malformed JSON, trailing content, duplicate keys, invalid escapes/Unicode, prohibited non-finite
  numbers, numeric overflow/underflow, excessive nesting, oversized strings/arrays/files, and
  intentionally slow inputs;
- duplicate/colliding IDs, dangling/cyclic references, invalid enum/discriminator values,
  malformed prerequisite/effect ASTs, invalid source URLs, and character references to a missing
  or mismatched rule pack;
- hash mismatch, truncated files, repeated imports, interrupted reads, low storage, and database
  constraint failure;
- control characters, bidirectional text, HTML/script-like prose, SQL-like strings, and hostile
  filenames as inert data; imported content must never become executable code or an SQL fragment;
- export/import round trips for Unicode French text, notes, all character state, active combat
  state if supported, and unknown forward-compatible fields according to the approved policy.

Character and rule-pack imports must validate into staging before a single atomic commit. On any
failure, preserve the previous databases and present a non-sensitive, actionable error. Importing
a rule pack must not silently mutate existing characters. Imported source links must be displayed
as references but treated as untrusted external destinations.

### Room and repository integration tests

Test the mutable character database separately from the immutable/versioned rule-pack database.
Verify foreign keys, transactions, migrations from every supported schema version, rollback,
concurrent reads, cancellation, process recreation, and deletion isolation. Confirm that deleting
one character does not delete shared rules or another character, and changing the active rule pack
does not rewrite a character without an explicit compatible migration.

### Compose UI and navigation tests

Exercise Character List, Creation Assistant, Dashboard, Level-Up, Combat, Inventory, Spells &
Abilities, Rules Browser, Notes, and Import/Export Settings. Test loading, empty, error, success,
permission/file-picker cancellation, no-rule-pack, incompatible-data, and recovery states. Verify
back navigation, deep restoration after process death, rotation/window resizing, rapid repeated
actions, and prevention of duplicate save/level-up/import operations.

Do not assert implementation-specific Compose structure. Assert user-observable text, semantics,
state, navigation destination, persisted result, and rules-engine output.

### Accessibility and UX verification

Default acceptance target is WCAG 2.2 AA and Android accessibility conventions. For every changed
critical journey, run automated Compose accessibility/semantics checks and manual checks with
TalkBack or equivalent, keyboard/D-pad/switch-style navigation, and large font/display scaling.

Verify:

- meaningful labels for icon-only actions and no duplicate speech from decorative images;
- correct roles, selected/checked/disabled state, state descriptions, headings, collection
  information, validation errors, and traversal order;
- visible focus, logical focus restoration, dialog/sheet focus containment, and announcements for
  import results, errors, HP changes, conditions, reminders, and other important dynamic updates;
- minimum practical touch targets, sufficient contrast in all themes/states, no color-only meaning,
  and layouts that remain operable with large text, narrow windows, and long French content;
- adjustable or extendable time-dependent behavior; combat reminders must not disappear before
  assistive-technology users can inspect them;
- rule links identify their destination/purpose, and disabled rule options expose the reason they
  are unavailable rather than relying on styling alone.

### Offline, resilience, and device tests

After importing a complete supported rule pack, enable airplane mode and verify creation,
dashboard calculations, level-up, combat tracking, inventory, spells/abilities, notes, search,
save/reopen, character export, and local backup. Source links may report that a network connection
is required, but their absence must not block local rule content.

Repeat critical flows after force-stop, process death, device reboot, interrupted import/export,
low storage, and database-open failure. Confirm no hidden network dependency or telemetry is
required for core operation. Test at the minimum supported Android API, target API, one current
API, compact and expanded widths, light/dark themes, French accents, and at least one low-memory
device profile once the support matrix is approved.

## Feature-focused coverage

| Area | Minimum functional coverage |
|---|---|
| Character list | Empty state; create; rename if supported; reopen; multiple-character isolation; safe delete/undo or confirmation |
| Creation | Step order; validation; back/edit; save draft; legal/illegal/unknown choices; sourced explanations; final derived values |
| Dashboard | Every requested field; recomputation; missing optional data; long lists; active effects/conditions; persistence |
| Level-up | Only level-valid choices; manual choice; preview; cancel; atomic commit; duplicate prevention; archetype/class effects |
| Combat | Start/end; round transitions; HP/temp HP; conditions/buffs; uses, slots, consumables/ammunition; sourced reminders; persistence |
| Rules browser | All required categories; exact/partial/accent search; filters if supplied; related rules; provenance; offline content |
| Inventory | Add/remove/equip; gold and quantities; invalid/zero boundaries; stacking; derived effects; spell failure/penalties |
| Spells/abilities | Known/prepared/slots; DC/caster level; limited uses; effects and duration; reset boundaries |
| Notes | Create/edit/save; long Unicode content; lifecycle persistence; JSON round trip; inert markup/control text |
| Import/export | Character/rule-pack type separation; schema/hash validation; preview; atomicity; cancellation; round trip; backup recovery |
| Scraper/importer | Required categories; stable IDs; retained source URL; normalized references; diagnostics; deterministic repeat import |

## Regression and defect policy

Every confirmed calculation, eligibility, persistence, import, security, or accessibility defect
requires a focused regression test where practical. Run affected unit/integration/UI suites and the
seven critical journeys for every release candidate. Do not rerun flaky tests until green without
recording a defect, owner, scope, and corrective action. Use `.agents/templates/defect.yaml`; QA
owns severity and Product owns priority.

## Release gates

A release recommendation requires all repository Definition of Done and release-gate conditions,
plus the following application-specific evidence:

- every approved criterion is mapped to a passing test in `traceability.md` and the exact evidence;
- no P0 rule-engine, level-up atomicity, JSON integrity, rule-pack pinning, or offline test fails;
- golden rule fixtures were independently checked against their retained Pathfinder-Fr URLs;
- the exact immutable APK/AAB artifact and rule-pack digest tested are recorded;
- current and supported-old JSON/Room migrations pass, with failure rollback demonstrated;
- the critical-path offline device suite passes from clean install through backup/restore;
- required Compose accessibility automation and manual critical-journey review pass;
- dependency, secret, unsafe-data handling, and source-link checks pass;
- no S0/S1 defect or unaccepted critical/high security risk remains;
- post-install smoke checks and rollback/data-recovery instructions are verified.

Any code, generated data, rule-pack, schema, dependency, or criterion change invalidates affected
approval and requires a new impact analysis and verification.

## Initial blockers and required decisions

1. All 71 story criteria are mapped, but test execution evidence is still absent and stories whose
   behavior depends on the decisions below do not yet satisfy the Definition of Ready.
2. The exact Pathfinder edition/content scope, optional-rule policy, errata precedence, supported
   multiclass/archetype behavior, and French-source snapshot/version are unspecified.
3. Calculation details are not specified for ability generation, HP choices, experience progression,
   stacking, rounding, resets/rest, encumbrance, and homebrew overrides.
4. The architecture fixes unmodeled eligibility as `MANUAL_REVIEW` and permits only `ELIGIBLE`
   choices as rule-valid, but the explicit manual-override UX and its product acceptance criteria
   remain unspecified.
5. Character and rule-pack JSON envelope details are outlined, but concrete schemas, parser limits,
   signing/trust policy, compatibility window, backup
   scope, conflict behavior, and recovery UX are not approved.
6. First-run/offline behavior before any rule pack is installed, bundled seed data, and update flow
   are unspecified.
7. Android minimum/target API, device/window support matrix, locales, and performance budgets are
   missing.
8. Scraping authorization, content licensing/attribution, robots/usage constraints, and acceptable
   source-link behavior require accountable review before distributing imported data.
