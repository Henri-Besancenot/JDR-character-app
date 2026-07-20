# STORY-015 — Choix de classe guidé et cartes compactes

**Value:** Un joueur distingue immédiatement les vraies classes jouables des archétypes,
choisit d'abord sa classe puis, facultativement, un archétype compatible, sans devoir parcourir
une page entière pour confirmer.
**Scope:** Classification des classes, rattachement des archétypes, sélection séquentielle,
barre de confirmation persistante et cartes de règles compactes.
**Dependencies:** STORY-004, STORY-014.

## Acceptance criteria

- **STORY-015/AC-1:** Given the class-selection step, when it is displayed, then only playable
  classes appear, ordered in sections: base, additional, hybrid, then occult.
- **STORY-015/AC-2:** Given a selected class, when the archetype step is displayed, then only
  archetypes explicitly linked to that class are proposed and the base class remains a selectable
  option.
- **STORY-015/AC-3:** Given an archetype changes class skills, when character creation completes,
  then its added and removed skill proficiencies are applied to the created sheet.
- **STORY-015/AC-4:** Given any creation step, when the content exceeds the viewport, then the
  previous/confirm actions remain directly accessible without scrolling to the end.
- **STORY-015/AC-5:** Given a rule list or creation choice, when a rule has a long description,
  then its card uses bounded preview text and the full content remains available through the
  detailed rule page.

## Risks

- Some Pathfinder-Fr creature templates also use the word “archétype”; they remain searchable in
  the rules but are not proposed during class creation unless a concrete parent class resolves.
- Archétype compatibility is derived from the official parent-class menu or filename metadata;
  unresolved pages are excluded from creation rather than offered for every class.
