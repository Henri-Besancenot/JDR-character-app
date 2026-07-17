# STORY-007 — Use the character dashboard

**Value:** A player can see the current authoritative state of a character at a glance.  
**Scope:** Name, race, class, level, XP, abilities/modifiers, HP, AC, initiative, saves,
skills, feats, weapons, armor, equipment, spells, class/racial abilities, effects,
conditions, and notes; navigation to focused tools.  
**Dependencies:** STORY-006.

## Acceptance criteria

- **STORY-007/AC-1:** Given a completed character, when its dashboard opens, then every in-scope
  section is present and populated from that character's persisted state, or has an explicit empty state.
- **STORY-007/AC-2:** Given a persisted change to equipment, HP, effect, level, or resource use,
  when the dashboard is revisited, then affected displayed values reflect the change.
- **STORY-007/AC-3:** Given a rule-backed feat, spell, condition, item, or ability on the dashboard,
  when it is opened, then its local rule details and retained source URL are accessible.
- **STORY-007/AC-4:** Given multiple characters, when switching between them, then no dashboard value or active state leaks from the previous character.
- **STORY-007/AC-5:** Given a section has many entries, when the dashboard is used, then the player
  can navigate to the corresponding focused screen without losing character context.

## Assumptions

- The dashboard may summarize large collections; complete details live in focused screens.

