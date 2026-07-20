# STORY-005 — Complete first HP, skills, feats, and dependent choices

**Value:** After choosing class and race, a player completes dependent first-level
choices in rules order with transparent validation.
**Scope:** First-level hit die/HP, available skill ranks and class skills, feats,
class/race/archetype choices, prerequisites, effects, and citations.
**Excludes:** Optimization or recommended selections after class/race choice.
**Dependencies:** STORY-004.

## Acceptance criteria

- **STORY-005/AC-1:** Given current class, race, abilities, level, and imported rules,
  when skills open, then the available allocation, class skills, limits, and resulting bonuses are displayed.
- **STORY-005/AC-2:** Given ranks are added or removed, when allocation exceeds an
  allowance or rule limit, then completion is blocked and the exceeded rule is explained.
- **STORY-005/AC-3:** Given a feat prerequisite is satisfied, when feats open, then
  the feat is selectable with effects, prerequisites, and source available.
- **STORY-005/AC-4:** Given a feat prerequisite is not satisfied, when the feat is
  inspected, then it cannot be confirmed and every unmet prerequisite is identified.
- **STORY-005/AC-5:** Given valid HP, skills, and feat choices are confirmed, when the
  character is reopened, then their inputs, results, and calculated bonuses are restored.
- **STORY-005/AC-6:** Given class and race are selected, when the dependent phase starts,
  then first-level HP precedes skills, feats, spells, and other dependent choices.
- **STORY-005/AC-7:** Given the selected class defines a hit die, when first HP is
  determined, then the UI names the die, governing class/source, Constitution contribution,
  and resulting HP components before confirmation.
- **STORY-005/AC-8:** Given the active rule specifies a first-level roll, maximum,
  fixed value, or player-entered campaign method, when HP opens, then only that method
  is used and rerolls require an explicit permitted action; no default is substituted silently.
- **STORY-005/AC-9:** Given first-level HP metadata is absent or ambiguous, when HP
  opens, then it is marked manual review, the missing/conflicting rule is cited, and
  no HP value is fabricated.
- **STORY-005/AC-10:** Given class, race, or archetype grants a required first-level
  choice, when its step opens, then the exact count, eligibility, effects, unmet
  prerequisites, and sources are shown before the dependent phase can complete.
- **STORY-005/AC-11:** Given a prior ability, class, or race changes, when HP, skills,
  feats, or other dependent choices become invalid, then affected choices require
  explicit reselection while unaffected valid choices remain intact.
- **STORY-005/AC-12:** Given no eligible option exists for a required choice, when its
  step opens, then a blocking empty state distinguishes missing data, failed prerequisites,
  and manual review; the choice is never skipped silently.

## Assumptions

- Unknown prerequisites are manual review, never implicitly satisfied.
- The dependent sequence is HP, skills, feats, spells when applicable, other required
  class/race/archetype choices, equipment, then final review.
