# STORY-006 — Complete spells, equipment, and derived values

**Value:** A player finishes creation with legal magic/equipment choices and a usable sheet.  
**Scope:** Spell selection after HP/skills/feats where applicable, remaining class/race
choices, initial equipment, and calculation of HP, AC,
initiative, attack bonuses, saves, skill bonuses, speed, damage, penalties, and spell values when data supports them.  
**Excludes:** Rules not represented sufficiently to calculate without guessing.  
**Dependencies:** STORY-004, STORY-005.

## Acceptance criteria

- **STORY-006/AC-1:** Given a spell-using class, when the spell step opens, then only spells
  on the applicable imported class list and permitted at the character's level are confirmable.
- **STORY-006/AC-2:** Given a non-spellcasting class, when creation proceeds, then no spell
  selection is required and the reason is clear.
- **STORY-006/AC-3:** Given spell or equipment options are shown, when inspected, then their
  imported effects, prerequisites where present, and source URLs are accessible.
- **STORY-006/AC-4:** Given valid creation inputs, when the summary is shown, then each supported
  derived value is calculated from the persisted inputs and applicable imported rules.
- **STORY-006/AC-5:** Given required data is insufficient for a derived value, when the summary
  is shown, then the value is marked unresolved with an explanation rather than silently estimated.
- **STORY-006/AC-6:** Given every required step is valid, when the player confirms creation,
  then the completed character is persisted and opens on its dashboard.
- **STORY-006/AC-7:** Given the selected class does not use spells at first level, when
  the spell position is reached, then an explained non-blocking “not applicable” state
  is shown before continuing to other required choices.
- **STORY-006/AC-8:** Given spell-list, slot, known/prepared count, or prerequisite
  metadata is incomplete, when spell selection opens, then unsupported choices are
  not treated as valid and a cited manual-review state identifies missing metadata.
- **STORY-006/AC-9:** Given final review opens, then it shows rolled and final ability
  scores, retained recommendation explanations, chosen class/race, first HP breakdown,
  skills, feats, spells/not-applicable state, other required choices, equipment, derived
  values, unresolved reviews, and source access.
- **STORY-006/AC-10:** Given blocking validation or required manual review remains, when
  confirmation is attempted, then completion is prevented and every blocker links to
  its responsible step; choosing a valid non-recommended class/race never blocks completion.

## Assumptions

- Starting wealth and purchase rules require later refinement; manually assigned starting equipment is acceptable if rules are cited and totals are visible.
