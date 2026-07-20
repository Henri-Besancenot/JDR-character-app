# STORY-014 — Encyclopédie Pathfinder-Fr complète et contextualisée

**Value:** Un joueur peut consulter hors ligne les dons, sorts et compétences utiles à son
personnage, comprendre leurs conditions, et vérifier chaque règle dans Pathfinder-Fr.
**Scope:** Exploration bornée des index Pathfinder-Fr, métadonnées structurées des dons,
sorts et compétences, liens de compétences de classe/race, et fiche de règle interne.
**Excludes:** Copie de pages hors du wiki Pathfinder-RPG, synchronisation automatique en
arrière-plan et interprétation automatique des conditions ambiguës.
**Dependencies:** STORY-003, STORY-007, STORY-008, STORY-013.

## Acceptance criteria

- **STORY-014/AC-1:** Given the Pathfinder-Fr feat index, when the importer crawls it, then
  every discovered feat detail page is emitted once with its HTTPS reference and all
  recognized prerequisites; unrecognized prerequisite text is retained for manual review.
- **STORY-014/AC-2:** Given a spell detail lists one or more class levels, when it is imported,
  then every class/level pair is retained and the rules engine exposes the spell only to a
  matching class at an allowed level.
- **STORY-014/AC-3:** Given the skills and class/race pages, when they are imported, then skills
  retain ability/training metadata and class/race records retain the resolved skill IDs in
  which they receive proficiency or bonuses.
- **STORY-014/AC-4:** Given a feat, spell, skill, class, race, or condition in the app, when the
  player selects its reference action, then an internal detailed fiche explains the rule,
  conditions and structured effects before presenting the original Pathfinder-Fr page link
  at the bottom.
- **STORY-014/AC-5:** Given a crawl is configured, when a page redirects outside the approved
  Pathfinder-RPG HTTPS scope or exceeds the configured depth/page limit, then it is not
  fetched and the import reports a warning rather than silently broadening scope.

## Assumptions and risks

- Generated packs are for controlled local use; redistribution requires a separate review of
  Pathfinder-Fr and Paizo reuse terms.
- Pathfinder-Fr markup is not a stable API. Representative parser fixtures and explicit crawl
  limits protect the application, while warnings make incomplete imports visible.
- Conditions that cannot be converted without guessing remain `manual_review` and are shown to
  the player instead of being treated as satisfied.
