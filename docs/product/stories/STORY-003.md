# STORY-003 — Manage multiple local characters

**Value:** A player can keep independent characters on one device.  
**Scope:** Character list, create record, open, rename, and explicitly delete; Room persistence.  
**Excludes:** Accounts, cloud sync, and sharing.  
**Dependencies:** None.

## Acceptance criteria

- **STORY-003/AC-1:** Given no characters, when the app opens, then it shows an empty Character List with an action to begin creation.
- **STORY-003/AC-2:** Given two saved characters, when the player reopens the app, then both appear independently with name, race, class, and level where known.
- **STORY-003/AC-3:** Given a character is selected, when the player opens it, then the matching persisted record—not another character—is loaded.
- **STORY-003/AC-4:** Given a delete action, when the player has not confirmed it, then no data is removed; after confirmation only the selected character is removed.
- **STORY-003/AC-5:** Given a saved change, when the process is terminated and restarted, then the change remains present.

## Assumptions

- Character deletion is permanent within the app unless a previously exported backup is imported.

