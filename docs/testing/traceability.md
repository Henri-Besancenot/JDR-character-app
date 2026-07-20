# Requirements Traceability Baseline

- Work item: QA-001
- Status: criterion mapping complete; execution pending implementation and resolution of stated blockers
- Source: `docs/product/product-brief.md`, `docs/product/backlog.md`, STORY-001 through STORY-013,
  `docs/architecture.md`, ADR-0001, and repository quality policies

Test results are `Not run` until an exact revision, immutable artifact, rule-pack digest,
environment, and evidence link are recorded. `CAP-*` identifiers below are supplemental QA risk
groupings; the authoritative acceptance identifiers are the composite story criteria in the next table.

## Acceptance-criterion mapping

| Criterion | Planned test evidence | Status |
|---|---|---|
| STORY-001/AC-1 | SCRAPE-001 category fixture suite and golden structured JSON | Not run |
| STORY-001/AC-2 | CONTRACT-RULE-001 relationship/reference round trip | Not run |
| STORY-001/AC-3 | JSON-RULE-001 plus INT-RULE-IMPORT-001 staged import/category counts | Not run |
| STORY-001/AC-4 | JSON-002, JSON-004, and INT-RULE-ROLLBACK-001 | Not run |
| STORY-001/AC-5 | SCRAPE-URL-001 and INT-RULE-URL-001 provenance retention | Not run |
| STORY-001/AC-6 | CONTRACT-RULE-002 category-field losslessness matrix | Not run |
| STORY-002/AC-1 | OFFLINE-SEARCH-001 full/partial local FTS search | Not run |
| STORY-002/AC-2 | UI-RULE-DETAIL-001 complete imported details | Not run |
| STORY-002/AC-3 | UI-RULE-FILTER-001 category filter/clear | Not run |
| STORY-002/AC-4 | OFFLINE-RULE-LINK-001 related-rule local navigation | Not run |
| STORY-002/AC-5 | UI-RULE-EMPTY-001 empty query/no-result states | Not run |
| STORY-003/AC-1 | UI-CHAR-LIST-001 empty state/create action | Not run |
| STORY-003/AC-2 | INT-ROOM-001 and E2E-CHAR-001 multiple-character restart | Not run |
| STORY-003/AC-3 | E2E-CHAR-002 selected-character identity isolation | Not run |
| STORY-003/AC-4 | E2E-CHAR-DELETE-001 confirmation and scoped deletion | Not run |
| STORY-003/AC-5 | RES-CHAR-001 process-death persistence | Not run |
| STORY-004/AC-1 | E2E-CREATE-001 required named steps/validation | Not run |
| STORY-004/AC-2 | UI-CREATE-SOURCE-001 option detail/source before selection | Not run |
| STORY-004/AC-3 | UNIT-CALC-001 and UI-ABILITY-001 recalculation | Not run |
| STORY-004/AC-4 | UNIT-PREREQ-001 and UI-ELIG-001 unmet-reason blocking | Not run |
| STORY-004/AC-5 | INT-DRAFT-001 resumable incomplete draft | Not run |
| STORY-004/AC-6 | INT-DRAFT-002 downstream invalidation/resolution | Not run |
| STORY-005/AC-1 | UNIT-CALC-007 and UI-SKILL-001 allocation/bonus display | Not run |
| STORY-005/AC-2 | UNIT-SKILL-BOUND-001 and UI-SKILL-002 limit explanation | Not run |
| STORY-005/AC-3 | UNIT-PREREQ-002 and UI-FEAT-001 eligible feat details/source | Not run |
| STORY-005/AC-4 | UNIT-PREREQ-003 and UI-FEAT-002 all unmet reasons | Not run |
| STORY-005/AC-5 | INT-CREATE-CHOICE-001 restart persistence/recalculation | Not run |
| STORY-006/AC-1 | UNIT-MAGIC-001 and UI-SPELL-001 class-list/level filtering | Not run |
| STORY-006/AC-2 | UI-SPELL-002 non-caster bypass/explanation | Not run |
| STORY-006/AC-3 | UI-CREATE-SOURCE-002 spell/equipment provenance | Not run |
| STORY-006/AC-4 | UNIT-CALC-001..007 and GOLDEN-RULE-001..N breakdowns | Not run |
| STORY-006/AC-5 | UNIT-CALC-UNKNOWN-001 unresolved value, no approximation | Not run |
| STORY-006/AC-6 | E2E-CREATE-002 atomic finalization/dashboard open | Not run |
| STORY-007/AC-1 | UI-DASH-001 complete sections and explicit empty states | Not run |
| STORY-007/AC-2 | INT-DASH-001 reactive recomputation from persisted changes | Not run |
| STORY-007/AC-3 | UI-DASH-SOURCE-001 local details/source navigation | Not run |
| STORY-007/AC-4 | E2E-DASH-ISOLATION-001 character-switch leakage check | Not run |
| STORY-007/AC-5 | UI-DASH-NAV-001 focused-screen context retention | Not run |
| STORY-008/AC-1 | UNIT-LEVEL-001 and UI-LEVEL-001 target/automatic-change preview | Not run |
| STORY-008/AC-2 | UNIT-LEVEL-002 candidate eligibility matrix | Automated partial pass; Compose/E2E pending |
| STORY-008/AC-3 | UI-LEVEL-002 unmet reasons and source rule | Not run |
| STORY-008/AC-4 | UNIT-LEVEL-003 structured choice counts plus UI-LEVEL-003 | Automated partial pass; Compose pending |
| STORY-008/AC-5 | INT-LEVEL-001 cancel leaves committed state unchanged | Not run |
| STORY-008/AC-6 | UNIT-LEVEL-004 stale/in-flight guard plus INT-LEVEL-002, RES-LEVEL-001 | Automated partial pass; Room/restart pending |
| STORY-009/AC-1 | E2E-COMBAT-001 round-one snapshot/reminders | Not run |
| STORY-009/AC-2 | UNIT-REMIND-001 and E2E-COMBAT-002 exactly-once event reminders | Automated partial pass; E2E pending |
| STORY-009/AC-3 | UNIT-COMBAT-BOUND-001 and UI-COMBAT-001 immediate bounded updates | Not run |
| STORY-009/AC-4 | UNIT-COMBAT-001 duration/expiry/source preservation | Automated unit pass; UI persistence pending |
| STORY-009/AC-5 | INT-COMBAT-001 end-session lasting-state commit | Not run |
| STORY-009/AC-6 | UNIT-REMIND-002 no fabricated fallback reminder | Not run |
| STORY-010/AC-1 | INT-INV-001 item fields/source scoped to character | Not run |
| STORY-010/AC-2 | UNIT-INV-BOUND-001 quantity decrement/zero bound | Not run |
| STORY-010/AC-3 | UNIT-EQUIP-001 and INT-INV-002 loadout recomputation | Not run |
| STORY-010/AC-4 | UNIT-EQUIP-002 and UI-INV-001 conflict/prerequisite reason | Not run |
| STORY-010/AC-5 | UI-INV-BOUND-001 rejected negative edit/preserved value | Not run |
| STORY-011/AC-1 | UNIT-MAGIC-002 and UI-MAGIC-001 persisted tracker totals | Not run |
| STORY-011/AC-2 | INT-MAGIC-001 spell-level/character isolation | Not run |
| STORY-011/AC-3 | UNIT-RESOURCE-001 limited-use zero bound | Not run |
| STORY-011/AC-4 | UI-MAGIC-SOURCE-001 mechanics/source detail | Not run |
| STORY-011/AC-5 | UNIT-EFFECT-001 and INT-EFFECT-001 expiry/recalculation without rule deletion | Not run |
| STORY-012/AC-1 | INT-NOTE-001 category/text restart persistence | Not run |
| STORY-012/AC-2 | UI-NOTE-001 category distinction/edit navigation | Not run |
| STORY-012/AC-3 | E2E-NOTE-DELETE-001 confirmed scoped deletion | Not run |
| STORY-012/AC-4 | SEC-NOTE-001 free text remains inert/non-mechanical | Not run |
| STORY-012/AC-5 | INT-NOTE-ISOLATION-001 active-character isolation | Not run |
| STORY-013/AC-1 | JSON-CHAR-001 offline complete-state export | Not run |
| STORY-013/AC-2 | JSON-CHAR-002 validation summary/confirmed independent round trip | Not run |
| STORY-013/AC-3 | JSON-RULE-001 relationship/prerequisite/source round trip | Not run |
| STORY-013/AC-4 | JSON-002..008 and INT-TRANSFER-ROLLBACK-001 | Not run |
| STORY-013/AC-5 | INT-TRANSFER-COLLISION-001 consequence/confirmation/non-destructive option | Not run |
| STORY-013/AC-6 | E2E-BACKUP-001 absent-original full-state restore | Not run |
| STORY-014/AC-1 | IMPORT-014-001 feat extraction/prerequisite/manual-review corpus audit | Passed: automated + corpus audit |
| STORY-014/AC-2 | IMPORT-014-002 spell class/level extraction and UNIT-MAGIC-014 gating | Passed: automated + corpus audit |
| STORY-014/AC-3 | IMPORT-014-003 skill metadata and UNIT-SKILL-014 class/race effects | Passed: automated + corpus audit |
| STORY-014/AC-4 | REVIEW-UI-014 internal detail/source ordering and debug assembly | Passed in code review; manual device visual check pending |
| STORY-014/AC-5 | IMPORT-URL-014 exact scope, redirect, depth and page bounds | Passed: automated |

## Core capability coverage

| Capability ID | Required behavior | Planned tests | Primary layer | Current status |
|---|---|---|---|---|
| CAP-001 | Create and retain multiple isolated local characters | E2E-CHAR-001, INT-ROOM-001, INT-ROOM-002 | Room + device E2E | Not run |
| CAP-002 | Guide race, class, ability, skill, feat, spell, and equipment selection | E2E-CREATE-001..008, UI-CREATE-001 | Engine + Compose E2E | Blocked: generation/HP decisions |
| CAP-003 | Validate choices and explain `ELIGIBLE`, `INELIGIBLE`, and `MANUAL_REVIEW` with source | UNIT-PREREQ-001..010, UI-ELIG-001..003 | Pure engine + Compose | Not run |
| CAP-004 | Calculate modifiers, HP, AC, initiative, attacks, saves, skills, and other derived values | UNIT-CALC-001..020, GOLDEN-RULE-001..N | Pure engine/golden | Blocked: formula scope |
| CAP-005 | Show the complete current character dashboard | UI-DASH-001..006, E2E-DASH-001 | Compose + E2E | Not run |
| CAP-006 | Guide level-up choices without choosing for the player | UNIT-LEVEL-001..012, E2E-LEVEL-001..005 | Engine + Room + E2E | Partial: focused engine tests pass |
| CAP-007 | Apply level-up atomically and exactly once | UNIT-LEVEL-004, INT-LEVEL-001..005, RES-LEVEL-001 | Engine + Room/resilience | Partial: validation/guard pass; Room pending |
| CAP-008 | Track rounds, HP/temp HP, effects, conditions, uses, slots, and consumables in combat | UNIT-COMBAT-001..010, E2E-COMBAT-001..006 | Engine + Compose + Room | Partial: duration/expiry engine tests pass |
| CAP-009 | Generate combat reminders from actual sourced character rules and state | UNIT-REMIND-001..008, UI-REMIND-001..003 | Engine + Compose | Partial: event partition tests pass |
| CAP-010 | Search and browse all required rule categories with details, relations, and source URLs | INT-RULE-001..008, UI-RULE-001..007 | Rule DB + Compose | Not run |
| CAP-011 | Use imported rule content offline | OFFLINE-001..009 | Device E2E | Blocked: bootstrap/update UX |
| CAP-012 | Manage equipment, quantities, gold, consumables, ammunition, and magic items | INT-INV-001..008, UI-INV-001..006 | Engine + Room + Compose | Not run |
| CAP-013 | Equipped items affect every applicable derived value | UNIT-EQUIP-001..015, GOLDEN-RULE-EQUIP-001..N | Pure engine/golden | Blocked: stacking rules |
| CAP-014 | Track spells known/prepared, slots, DC, caster level, abilities, uses, and durations | UNIT-MAGIC-001..012, E2E-MAGIC-001..004 | Engine + Room + Compose | Not run |
| CAP-015 | Save campaign/quest/NPC/loot notes, reminders, and homebrew rulings | INT-NOTE-001..004, UI-NOTE-001..004 | Room + Compose | Blocked: homebrew semantics |
| CAP-016 | Import/export characters as JSON and back them up safely | JSON-CHAR-001..020, E2E-BACKUP-001..005 | Serialization + Room + E2E | Blocked: concrete schema/limits |
| CAP-017 | Import/export versioned rules databases as JSON without mutating pinned characters | JSON-RULE-001..025, INT-PIN-001..006 | Importer + dual Room DB | Blocked: concrete compatibility policy |
| CAP-018 | Scrape required categories into deterministic structured data with retained source URLs | SCRAPE-001..015, CONTRACT-RULE-001..010 | JVM importer/contract | Blocked: source snapshot/licensing |
| CAP-019 | Use native Kotlin, Compose Material 3, MVVM, Room, Kotlin Serialization, and Navigation Compose boundaries | ARCH-CONF-001..007 | Static/review/integration | Not run |
| CAP-020 | Make all critical flows accessible in Compose | A11Y-001..015 | Semantics automation + manual | Not run |

## Rules and calculation traceability

| Test ID | Rule risk covered | Required partitions/oracle | Release critical |
|---|---|---|---|
| UNIT-CALC-001 | Ability modifier rounding | Scores below/at/above 10, extremes; reviewed Pathfinder-Fr formula | Yes |
| UNIT-CALC-002 | HP and temporary HP | Level 1/later levels, Constitution change, damage/heal, zero, temp depletion | Yes |
| UNIT-CALC-003 | Armor class | Base, armor/shield, Dex cap, size, touch, flat-footed, typed stacking | Yes |
| UNIT-CALC-004 | Initiative and speed | Ability/equipment/effect/condition additions, caps, suppression, removal | Yes |
| UNIT-CALC-005 | Attack and damage | BAB, ability, size, proficiency/equipment/effects, multiple attacks if supported | Yes |
| UNIT-CALC-006 | Saving throws | Progression, ability, effects, equipment, class/archetype/level changes | Yes |
| UNIT-CALC-007 | Skills | Rank limits, class skill, linked ability, armor penalty, temporary modifiers | Yes |
| UNIT-PREREQ-001 | Prerequisite truth model | AND/OR/NOT, threshold boundary, missing fact, malformed/cyclic reference | Yes |
| UNIT-PREREQ-002 | Choice filtering | eligible shown; ineligible disabled/hidden per approved UX; unknown explained | Yes |
| UNIT-LEVEL-001 | Progression grants | BAB/save/skill/feat/ability/spell/class/archetype changes at adjacent levels | Yes |
| UNIT-EQUIP-001 | Equipment effects | Equip/unequip, conflicting slots, typed bonuses, spell failure, penalties | Yes |
| UNIT-MAGIC-001 | Magic values/resources | DC, caster level, known/prepared, slots, limited uses, reset behavior | Yes |
| UNIT-COMBAT-001 | Timed state | Start, round/turn boundary, duration decrement, expiry/reversal, persistence | Yes |
| GOLDEN-RULE-001..N | End-to-end character totals | Independently reviewed fixtures, source URLs, rule-pack version/digest | Yes |

Every golden fixture must record intermediate calculation terms. Differences between the current
engine and a golden value are failures until the rule source or approved requirement changes; do
not update snapshots merely to match implementation output.

## JSON, persistence, and offline traceability

| Test ID | Scenario | Expected result | Release critical |
|---|---|---|---|
| JSON-CHAR-001 | Current-schema character round trip with French Unicode and all supported state | Semantic equality; stable IDs and rule-pack reference retained | Yes |
| JSON-RULE-001 | Current-schema rule-pack round trip/import | All references resolve; source URLs and digest retained | Yes |
| JSON-002 | Invalid, truncated, or trailing-content JSON | Reject with actionable error; no database change | Yes |
| JSON-003 | Duplicate keys/IDs and dangling or cyclic references | Reject or handle exactly per frozen schema; never select ambiguously | Yes |
| JSON-004 | Unsupported future schema/entity discriminator | Safe rejection; existing data unchanged | Yes |
| JSON-005 | Excessive file/string/array/depth and numeric overflow/non-finite values | Bounded rejection without hang, crash, or partial write | Yes |
| JSON-006 | Invalid Unicode/control/bidirectional/HTML/script/SQL-like content | Treat as inert text or reject by policy; never execute | Yes |
| JSON-007 | Hash mismatch or character/rule-pack mismatch | Reject before commit and explain mismatch | Yes |
| JSON-008 | Interrupted, repeated, concurrent, low-storage import | Atomic rollback; no duplicates or previous-data loss | Yes |
| INT-ROOM-001 | Two characters with overlapping selections | Updates/deletion remain isolated; shared rules unchanged | Yes |
| INT-ROOM-002 | Every supported Room migration | Data preserved and schema validated; failed migration is recoverable | Yes |
| INT-PIN-001 | Install/update a different rule pack | Existing character remains pinned until explicit compatible action | Yes |
| OFFLINE-001 | Critical journeys after import in airplane mode | All local functions work; only opening external source URL needs network | Yes |
| OFFLINE-002 | Force-stop/reboot/process death while offline | Saved character and valid committed combat state restore correctly | Yes |
| OFFLINE-003 | First launch without a rule pack | Approved recoverable empty/import state; no crash or false rule output | Yes |

## Compose accessibility traceability

| Test ID | Check | Evidence required | Release critical |
|---|---|---|---|
| A11Y-001 | Accessible names and roles for all actionable controls | Compose semantics assertions plus screen-reader spot check | Yes |
| A11Y-002 | Selected, checked, disabled, expanded, value, and error state exposed | Semantics dump/assertions on each custom control/state | Yes |
| A11Y-003 | Logical traversal and visible focus through every critical journey | TalkBack and keyboard/D-pad recording/checklist | Yes |
| A11Y-004 | Dialog/sheet/navigation focus entry, containment, return, and restoration | Manual lifecycle/navigation evidence | Yes |
| A11Y-005 | Dynamic HP, condition, reminder, import, and error updates announced appropriately | Manual screen-reader evidence; no announcement flood | Yes |
| A11Y-006 | Touch targets and spacing remain operable | Automated scanner/manual measurement | Yes |
| A11Y-007 | Text/non-text contrast and no color-only meaning in all states/themes | Contrast evidence and visual review | Yes |
| A11Y-008 | Large font/display scale, long French text, and compact width | Screenshots plus operability checks; no clipped critical action | Yes |
| A11Y-009 | Rule links have purpose; unavailable choices expose reasons | Semantics and screen-reader evidence | Yes |
| A11Y-010 | Timed reminders remain inspectable and adjustable | Manual combat-flow evidence | Yes |

## Release-gate traceability

| Gate ID | Evidence required | Owner | Status |
|---|---|---|---|
| GATE-001 | All approved `STORY/AC` rows mapped to passing exact-revision evidence | QA Lead | Mapped; execution pending |
| GATE-002 | Static, build, unit, integration, Compose UI, and critical E2E suites pass | Engineering + QA | Partial: debug build and 21 JVM tests pass; UI/E2E/lint pending |
| GATE-003 | Pinned golden rules suite passes against independently reviewed source fixtures | QA + Rules reviewer | Blocked: rule snapshot/scope |
| GATE-004 | Current/old JSON and Room migrations, malicious input, atomic rollback, and backup restore pass | QA + Security | Blocked: schemas/version policy |
| GATE-005 | Airplane-mode critical-path suite passes on supported device matrix | QA | Blocked: support matrix |
| GATE-006 | Automated and manual Compose accessibility checks pass for critical journeys | Accessibility reviewer | Blocked: UI/build |
| GATE-007 | Exact revision, immutable APK/AAB ID, and rule-pack digest agree across evidence | Release Manager | Blocked: artifact absent |
| GATE-008 | No S0/S1 defect or unaccepted critical/high security risk remains | QA + Security + accountable human | Not assessable |
| GATE-009 | Rollback/data recovery, smoke tests, health thresholds, and release notes are ready | Release Manager + Architect | Not assessable |
| GATE-010 | Product, Engineering, QA, and required specialist approvals name the exact artifact | Named approvers | Blocked: prior gates |

## Evidence update rules

When execution begins, add result, environment, exact revision, immutable artifact ID, rule-pack
digest, date, and evidence link to each applicable test record. Link every defect to its composite
criterion and test ID using `.agents/templates/defect.yaml`. A change to code, generated rules,
schemas, dependencies, criteria, or golden oracle invalidates the affected rows until rerun.

## Automated execution evidence — 2026-07-17

| Check | Exact command scope | Result | Evidence scope |
|---|---|---|---|
| App unit tests | `:app:testDebugUnitTest --offline --no-daemon --rerun-tasks` | Pass: 18/18 | 12 rules/level-up/combat, 4 rule-pack contracts, 2 JSON contracts |
| Importer tests | `:rules-importer:test --offline --no-daemon --rerun-tasks` | Pass: 3/3 | Parser/provenance/structured importer behavior |
| Debug assembly | `:app:assembleDebug --offline --no-daemon --rerun-tasks` | Pass | Debug compilation and APK packaging only |

This evidence does not satisfy Compose UI, Room instrumentation, process-death, offline-device,
accessibility, lint, release-signing, or end-to-end gates. Those rows remain pending.

## STORY-014 execution evidence — 2026-07-20

- Verification report: `docs/testing/verification-story-014.md`
- Official source snapshot: `344fc2f1ade4ee9ee84ae5642d6451702564b1fd`
- Rule pack: 4,131 records; SHA-256 `DC128E68F40F33ED9E8635FD61E84C7D0BEFAA515F71CD20A43E7FC7D8E8B643`
- Debug APK: `artifacts/pathfinder-companion-complete-debug.apk`; SHA-256 `9A2F6279ABC7E503FE75D037EBAA569357CC9B714E09679A4E8307D7DC2A749F`
- Automated result: importer 12/12 and app 28/28 tests passed; debug APK assembled; embedded pack hash matches the validated asset.

## STORY-015 execution evidence — 2026-07-20

- Verification report: `docs/testing/verification-story-015.md`
- Rule pack: 4,340 records; 38 playable classes (11 base, 11 additional, 10 hybrid, 6 occult); SHA-256 `8796E6846E4AD4875C99967493E8E98F173900DA2702E078F6D26EDA833A341F`
- Debug APK: `artifacts/pathfinder-companion-class-flow-debug.apk`; SHA-256 `1F1B1DC2AF504EDA8AD07B508F23BB6094BEA6D9A13CCCF19025495BAF893A16`
- Automated result: importer 12/12 and app 29/29 tests passed; debug APK assembled; embedded pack hash matches the validated asset.
- Independent result: code review APPROVED; QA PASS for STORY-015/AC-1 through AC-5.

## STORY-016 execution evidence — 2026-07-20

- Verification report: `docs/testing/verification-story-016.md`
- Debug APK: `artifacts/pathfinder-companion-pack-migration-debug.apk`; SHA-256 `C0BB028E78075469E31A4AD3BCAD0438B041A382AF6F0F8293C2BF9C1EA76AE5`
- Automated result: app 33/33 tests passed and debug APK assembled.
- Migration result: older official digest and starter activate the new bundled pack; custom IDs remain active; malformed persisted identities safely fall back and are repaired.
- Corpus result: 4,340 rules and 38 playable classes with `classGroup`; embedded asset SHA-256 matches the validated source asset.
- Independent result: code review APPROVED; QA PASS for STORY-016/AC-1 through AC-4.
