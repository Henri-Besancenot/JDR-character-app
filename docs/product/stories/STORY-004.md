# STORY-004 — Create character identity, race, class, and abilities

**Value:** A player is guided through the foundation of a valid Pathfinder character.  
**Scope:** Name, race, class, optional archetype when supported, ability entry/generation,
modifiers, racial/class effects, navigation, validation, and resumable draft.  
**Excludes:** Multiclass progression unless separately approved.  
**Dependencies:** STORY-001, STORY-003.

## Acceptance criteria

- **STORY-004/AC-1:** Given imported race and class data, when creation starts, then the
  player is guided through named steps and cannot complete required steps with missing values.
- **STORY-004/AC-2:** Given a rule-backed race, class, or archetype option is shown, then its
  description and Pathfinder-Fr source URL are accessible before selection.
- **STORY-004/AC-3:** Given ability scores are entered or generated using an enabled method,
  when a score changes, then its Pathfinder modifier is recalculated and displayed consistently.
- **STORY-004/AC-4:** Given a choice has imported prerequisites, when the character does not
  meet them, then the app prevents confirmation and explains each unmet prerequisite.
- **STORY-004/AC-5:** Given the player leaves an incomplete creation flow, when the draft is reopened,
  then completed steps and selections are restored without marking the character complete.
- **STORY-004/AC-6:** Given the player changes an earlier selection, when downstream choices become invalid,
  then the app identifies them and requires resolution before completion rather than silently retaining them.

## Assumptions and questions

- Supported ability-generation methods and archetype depth require refinement.

