# STORY-010 — Manage inventory and equipment effects

**Value:** A player can maintain possessions and see supported mechanical effects of equipped items.  
**Scope:** Weapons, armor, items, gold, consumables, ammunition, magic items, equip state,
quantity/use, and supported effects on AC, attacks, damage, initiative, speed, skills, saves, and spell failure.  
**Dependencies:** STORY-006.

## Acceptance criteria

- **STORY-010/AC-1:** Given a character inventory, when an imported item is added, then name,
  quantity, category, imported mechanics, and source URL are retained for that character.
- **STORY-010/AC-2:** Given a quantity-tracked consumable or ammunition item, when one is used,
  then quantity decreases by one and cannot become negative.
- **STORY-010/AC-3:** Given compatible equipment is equipped or unequipped, when the state changes,
  then every supported affected derived value is recalculated from the resulting loadout.
- **STORY-010/AC-4:** Given equipment conflicts or prerequisites are represented in the imported rules,
  when an invalid equip action is attempted, then it is blocked and the reason is displayed.
- **STORY-010/AC-5:** Given gold or item quantity is edited, when a negative unsupported value is entered,
  then it is rejected without corrupting the previous persisted value.

## Assumptions

- Unsupported encumbrance or stacking interactions are identified as unresolved instead of guessed.

