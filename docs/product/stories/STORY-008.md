# STORY-008 — Complete a guided level-up

**Value:** A player can advance a character while seeing only valid, explained choices.  
**Scope:** HP, base attack, saves, skill points, feats, ability increases, class abilities,
spells known/slots, class-specific choices, and supported archetype changes.  
**Excludes:** Automatic or optimized upgrade selection.  
**Dependencies:** STORY-006.

## Acceptance criteria

- **STORY-008/AC-1:** Given an eligible character, when level-up begins, then the target level
  and all imported automatic progression changes are shown before confirmation.
- **STORY-008/AC-2:** Given the target level and current character state, when a choice step opens,
  then only choices whose imported level/class/race/archetype and prerequisite rules are satisfied are confirmable.
- **STORY-008/AC-3:** Given an unavailable choice is inspected, when prerequisites are known,
  then each unmet prerequisite and the source rule are shown.
- **STORY-008/AC-4:** Given the level grants HP, skill points, a feat, an ability increase,
  class ability, spell known, slot, or class-specific choice, then the assistant presents the applicable step and does not select it for the player.
- **STORY-008/AC-5:** Given a partially completed level-up, when the player cancels final confirmation,
  then the character's committed level and statistics remain unchanged.
- **STORY-008/AC-6:** Given all required choices are valid, when the player confirms the summary,
  then all changes are committed atomically and persist after restart.

## Assumptions and questions

- HP increase method, archetype depth, and multiclass behavior require explicit decisions.

