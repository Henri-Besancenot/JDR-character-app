# STORY-011 — Track spells, abilities, and active effects

**Value:** A player can prepare and consume character resources accurately between and during encounters.  
**Scope:** Known/prepared spells, slots, spell DC/caster level, class/racial abilities,
daily uses, active effects, and duration.  
**Dependencies:** STORY-007.

## Acceptance criteria

- **STORY-011/AC-1:** Given a spellcasting character, when the tracker opens, then spells known,
  prepared status where applicable, slots by level, spell DC, and caster level are displayed from persisted state and rules.
- **STORY-011/AC-2:** Given a spell is prepared or a slot is available, when the player marks it used,
  then the corresponding prepared/slot state updates without reducing an unrelated spell level or character.
- **STORY-011/AC-3:** Given a limited-use class or racial ability, when a use is recorded, then
  remaining uses decrease but do not become negative.
- **STORY-011/AC-4:** Given a spell or ability is inspected, then its imported mechanics and source URL are accessible.
- **STORY-011/AC-5:** Given an active effect is added with a duration, when its duration changes or expires,
  then derived values and active-effect display update consistently while the underlying known spell/ability remains.

## Assumptions

- Rest/resource-reset behavior must be derived from structured rule frequency; version one may require explicit player confirmation of a reset.

