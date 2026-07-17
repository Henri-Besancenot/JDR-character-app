# STORY-005 — Complete rule-valid skills and feat choices

**Value:** A player can allocate skills and choose feats with transparent rule validation.  
**Scope:** Available skill ranks/points, class skills, feat availability, prerequisites, effects, and citations.  
**Excludes:** Optimization or recommended selections.  
**Dependencies:** STORY-004.

## Acceptance criteria

- **STORY-005/AC-1:** Given the current class, level, abilities, and imported rules, when the
  skills step opens, then available allocation and resulting bonuses are displayed.
- **STORY-005/AC-2:** Given skill ranks are added or removed, when the allocation exceeds the
  supported allowance or a rule limit, then completion is blocked and the exceeded rule is explained.
- **STORY-005/AC-3:** Given a feat prerequisite is satisfied, when the feat step opens, then the
  feat is selectable with its effects, prerequisites, and source URL available.
- **STORY-005/AC-4:** Given one or more feat prerequisites are not satisfied, when the feat is
  inspected, then it cannot be confirmed and each unmet prerequisite is identified.
- **STORY-005/AC-5:** Given a valid skill and feat allocation is confirmed, when the character is reopened,
  then ranks, choices, and calculated bonuses are restored.

## Assumptions

- Prerequisites that cannot yet be evaluated automatically are clearly marked for manual resolution rather than treated as satisfied.

