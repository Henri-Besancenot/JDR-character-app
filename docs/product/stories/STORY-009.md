# STORY-009 — Run combat reminder mode

**Value:** A player can track combat state and remember character-specific actions and resources.  
**Scope:** Start/end combat, rounds, current/temporary HP, buffs, conditions, abilities,
spell slots, consumables/ammunition, and beginning-of-combat/turn/end-of-turn reminders.  
**Dependencies:** STORY-007.

## Acceptance criteria

- **STORY-009/AC-1:** Given a character outside combat, when Start Combat is selected, then a
  combat session starts at round 1 with current persisted HP/resources and applicable beginning-of-combat reminders.
- **STORY-009/AC-2:** Given active combat, when the player advances a turn or round, then the
  correct beginning/end reminders derived from current abilities, spells, equipment, and effects are shown once for that event.
- **STORY-009/AC-3:** Given HP, temporary HP, a condition, buff, duration, daily ability,
  spell slot, consumable, or ammunition changes, when marked in combat, then its remaining/current value updates immediately and cannot pass invalid bounds without confirmation or explanation.
- **STORY-009/AC-4:** Given an effect with a tracked duration, when rounds advance, then the remaining duration updates and expiry is surfaced without deleting the historical character rule.
- **STORY-009/AC-5:** Given combat is ended and confirmed, when returning to the dashboard, then
  lasting HP, resource, consumable, condition, and effect changes are persisted while session-only round state is closed.
- **STORY-009/AC-6:** Given no applicable reminders exist, when a combat event occurs, then the app shows no fabricated generic recommendation.

## Assumptions

- Reminder timing comes from structured imported data or an explicit character reminder; ambiguous prose is not automatically inferred as fact.

