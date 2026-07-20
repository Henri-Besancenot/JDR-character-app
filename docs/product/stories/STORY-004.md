# STORY-004 — Roll abilities and choose an explainable class/race fit

**Value:** A player starts from rolled abilities and understands which classes and races
fit those results without surrendering the final choice.
**Scope:** Ordered ability roll, modifiers, explainable class fit, class selection,
explainable race fit, race selection, identity, optional archetype when supported,
navigation, validation, and resumable draft. `creation-flow.md` is authoritative.
**Excludes:** Multiclass progression and build optimization.
**Dependencies:** STORY-001, STORY-003.

## Acceptance criteria

- **STORY-004/AC-1:** Given creation starts without a resumed draft, when the first
  rules step opens, then ability-score rolling is required before class or race selection.
- **STORY-004/AC-2:** Given a rule-backed class, race, or archetype option is shown,
  then its description and Pathfinder-Fr source URL are accessible before selection.
- **STORY-004/AC-3:** Given ability scores are rolled or entered using an enabled method,
  when a score changes, then its modifier is recalculated and displayed consistently.
- **STORY-004/AC-4:** Given a choice has imported prerequisites that are not met, when
  it is inspected, then confirmation is prevented and every unmet prerequisite is explained.
- **STORY-004/AC-5:** Given the player leaves an incomplete flow, when the draft is
  reopened, then its accepted scores, current step, selections, and completed dependent choices are restored.
- **STORY-004/AC-6:** Given an earlier accepted value changes, when a downstream choice
  becomes invalid, then it is identified and requires resolution rather than being silently retained.
- **STORY-004/AC-7:** Given a complete ability roll, when class guidance opens, then
  the app identifies the strongest one or two base abilities, ranks eligible classes
  using imported primary/secondary ability metadata, and explains each recommended
  match by naming the score, value, and supported class trait.
- **STORY-004/AC-8:** Given scores or class fits tie, when recommendations are shown,
  then the tie is visible and ordering is deterministic; no tied option is called superior.
- **STORY-004/AC-9:** Given class fit metadata is missing, ambiguous, or manual-review,
  when the class is shown, then no fit score is invented and the missing information
  is explained with its source.
- **STORY-004/AC-10:** Given class recommendations are shown, when the player reviews
  them, then every rules-valid class remains selectable, nothing is preselected, and
  a non-recommended class can be chosen without an optimization warning.
- **STORY-004/AC-11:** Given a class is selected, when race guidance opens, then races
  are ranked using rolled scores, selected-class ability needs, and imported racial
  modifiers; each recommendation is labelled as reinforcing a strength, mitigating
  a class-relevant weakness, or both.
- **STORY-004/AC-12:** Given a race recommendation, when its explanation is displayed,
  then it names the affected ability, rolled value, racial modifier, resulting value,
  class relevance, source, penalties, and material trade-offs.
- **STORY-004/AC-13:** Given race metadata is missing, ambiguous, flexible, or manually
  assigned, when the race is shown, then the app does not assume a bonus placement and
  explains what the player must choose or verify.
- **STORY-004/AC-14:** Given race recommendations are shown, when the player reviews
  them, then every rules-valid race remains selectable and none is automatically chosen.
- **STORY-004/AC-15:** Given no imported classes or races are available, when the relevant
  step opens, then a blocking empty state explains that a valid rules pack is required
  and offers navigation to import settings without discarding the draft.
- **STORY-004/AC-16:** Given a draft is resumed, when dependency validation begins, then
  restoration completes first so initialization cannot erase valid downstream selections.

## Assumptions and questions

- The active rule/configuration supplies the displayed roll method; final scores and
  modifiers are retained, not only their rank.
- Recommendation strength is a fit explanation, not a prediction of character power.
- Archetype depth remains a refinement decision.
