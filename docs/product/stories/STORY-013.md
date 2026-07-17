# STORY-013 — Import, export, and back up JSON data

**Value:** A player can move, restore, and safeguard local character and rules data.  
**Scope:** Versioned JSON character import/export, rules import/export, and local backup of character data.  
**Excludes:** Cloud backup and silent scheduled upload.  
**Dependencies:** STORY-001, STORY-003.

## Acceptance criteria

- **STORY-013/AC-1:** Given a saved character, when it is exported, then a versioned JSON file
  containing all first-version character state is produced without requiring network access.
- **STORY-013/AC-2:** Given a character export from a supported schema version, when it is imported,
  then the player sees a validation summary and, after confirmation, an equivalent independent character is persisted.
- **STORY-013/AC-3:** Given a current rules database, when it is exported, then the versioned JSON
  retains rule records, relationships, prerequisites, and original source URLs.
- **STORY-013/AC-4:** Given malformed, unsupported, incomplete, or internally inconsistent JSON,
  when import is attempted, then the app explains the failure and does not partially overwrite existing characters or rules.
- **STORY-013/AC-5:** Given an import would collide with an existing character identity or replace
  rules used by characters, when validation completes, then the consequence is shown and explicit confirmation or a non-destructive alternative is required.
- **STORY-013/AC-6:** Given a character backup is created and the original local character is absent,
  when the supported backup is restored, then the character's first-version state is recovered.

## Assumptions

- Files use the Android document picker or equivalent user-selected local storage.
- Exported files are not encrypted by default; any privacy/encryption requirement needs separate specification.
