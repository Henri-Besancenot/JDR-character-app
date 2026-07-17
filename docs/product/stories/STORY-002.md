# STORY-002 — Browse and search rules offline

**Value:** A player can inspect relevant rules without leaving the app or requiring connectivity.  
**Scope:** Search/browse races, classes, feats, spells, skills, equipment, class abilities,
conditions, and combat rules; details, prerequisites, effects, relations, and citations.  
**Excludes:** Editing imported rules.  
**Dependencies:** STORY-001.

## Acceptance criteria

- **STORY-002/AC-1:** Given imported rules and no network connection, when the player searches
  by a full or partial rule name, then matching local results appear with name and category.
- **STORY-002/AC-2:** Given a selected result, when its details open, then the app displays all
  imported description, prerequisites, mechanical effects, source URL, and related-rule links available for that record.
- **STORY-002/AC-3:** Given a category selection, when browsing, then only records in that category are listed and the player can clear the filter.
- **STORY-002/AC-4:** Given a related rule stored in the database, when its relation is selected,
  then the corresponding local rule page opens without a network request.
- **STORY-002/AC-5:** Given an empty query or no results, when the list is displayed, then a clear browse/empty state is shown without an error.

## Assumptions

- Opening the external source URL may require network connectivity, but displaying the retained URL and imported rule does not.

