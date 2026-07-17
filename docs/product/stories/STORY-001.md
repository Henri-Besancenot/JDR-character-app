# STORY-001 — Import a cited local rules database

**Value:** A player can load structured Pathfinder-Fr rules for offline, rule-aware features.  
**Scope:** Separate scraper/import output and Android-side validated import. The initial
extractor covers races, classes, feats, spells and spell lists, skills, conditions, and
equipment. The import model also accepts, when available, class progressions and abilities,
archetypes, weapons, armor, combat and level-up rules, prerequisites, related rules, and sources.  
**Excludes:** Automatic scraping in the Android app and distribution rights decisions.  
**Dependencies:** None.  
**Risk:** Source structure and permission to scrape or redistribute must be confirmed.

## Acceptance criteria

- **STORY-001/AC-1:** Given a supported Pathfinder-Fr page in each minimum category,
  when the separate scraper processes it, then it emits structured JSON containing the rule name,
  category, description/effects available on the page, prerequisites when present, and original URL.
- **STORY-001/AC-2:** Given records with relationships such as a class spell list or prerequisite,
  when JSON is produced and imported, then those relationships remain queryable rather than flattened into display-only text.
- **STORY-001/AC-3:** Given a valid, supported schema version, when the player imports the JSON,
  then the rules are stored locally and the app reports counts by imported category.
- **STORY-001/AC-4:** Given malformed JSON, an unsupported schema version, or a required field missing,
  when import is attempted, then the app explains the failure and retains the previously usable rules database unchanged.
- **STORY-001/AC-5:** Given a successfully imported record, when it is queried, then its original Pathfinder-Fr URL is present.
- **STORY-001/AC-6:** Given a supported in-scope record type is present in input JSON, when it
  is imported, then its category-specific fields and links are retained without requiring a lossy conversion to plain notes.

## Assumptions and questions

- Import is a deliberate local-file action. JSON schema versioning is mandatory.
- Content licensing and page parsing rules remain a blocking release question, not an implementation assumption.
