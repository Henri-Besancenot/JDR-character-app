# STORY-016 — Activation automatique du corpus embarqué mis à jour

**Value:** Après installation d’une nouvelle version de l’application, la création guidée utilise
immédiatement le corpus Pathfinder officiel livré avec cette version au lieu de rester bloquée sur
une ancienne empreinte en base.
**Scope:** Migration non destructive de la référence du pack actif au démarrage et test de
régression de la politique d’activation.
**Dependencies:** STORY-014, STORY-015.

## Acceptance criteria

- **STORY-016/AC-1:** Given an older active `pathfinder-fr-complet` pack, when the updated app
  initializes, then the bundled pack is imported and becomes active.
- **STORY-016/AC-2:** Given characters pinned to an older pack digest, when activation migrates,
  then the older pack rows are not deleted and existing character references remain valid.
- **STORY-016/AC-3:** Given a user-selected pack with another pack ID, when the app initializes,
  then that custom active selection is preserved.
- **STORY-016/AC-4:** Given the migrated bundled pack, when guided creation loads classes, then the
  38 playable classes with `classGroup` metadata are available.

## Risk

The official bundled pack ID is treated as application-owned. A separately imported pack reusing
that exact ID will be replaced as the active selection on the next application update, while its
stored rows remain intact.
