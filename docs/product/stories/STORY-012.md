# STORY-012 — Keep campaign and character notes

**Value:** A player can retain unstructured campaign information beside the character.  
**Scope:** Campaign notes, quests, NPC names, loot, custom reminders, and homebrew rulings.  
**Excludes:** Turning free text into authoritative rules or automatic calculations.  
**Dependencies:** STORY-003.

## Acceptance criteria

- **STORY-012/AC-1:** Given a character, when the player creates or edits a note in any supported category,
  then its text and category persist for that character after restart.
- **STORY-012/AC-2:** Given multiple notes, when the notes screen opens, then notes can be distinguished by category and opened for editing.
- **STORY-012/AC-3:** Given a note is deleted, when deletion has not been confirmed, then it remains unchanged; after confirmation only that note is removed.
- **STORY-012/AC-4:** Given a homebrew ruling or custom reminder is saved, when rule calculations run,
  then the text is not silently treated as an imported Pathfinder rule or mechanical modifier.
- **STORY-012/AC-5:** Given multiple characters, when notes are viewed, then only notes belonging to the active character are shown.

## Assumptions

- Notes are plain text in version one; attachments and rich-text collaboration are excluded.

