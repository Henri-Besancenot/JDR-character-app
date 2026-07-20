# Product Brief — Pathfinder Character Companion

## Purpose

Create a native Android application that helps a player create, manage, level,
and play Pathfinder RPG characters. Unlike a passive character sheet, the app
uses an offline rules database to validate choices, calculate derived values,
explain available options, and link every rule-backed option to its source page.

## Users and outcomes

- Primary user: a Pathfinder player managing one or more characters during a campaign.
- The player can make rules-valid choices without repeatedly searching external pages.
- During play, the player can see current character state and quickly update expendable resources.
- The player remains the decision-maker: during creation the app may rank explainable
  class and race fits from rolled abilities, but it never automatically selects a choice
  or presents the ranking as an optimized build.

## First-version scope

1. Native Android application using Kotlin, Jetpack Compose, Material 3, MVVM,
   Room, Kotlin Serialization, and Navigation Compose.
2. Separate scraper/import capability producing structured JSON from Pathfinder-Fr
   for, at minimum, races, classes, feats, spells, skills, conditions, and equipment.
3. Local rules model supporting Character, Race, CharacterClass, ClassProgression,
   Archetype, AbilityScore, Skill, SkillRank, Feat, Spell, SpellList, Item, Weapon,
   Armor, Ability, Condition, ActiveEffect, CombatReminder, Prerequisite, RuleSource,
   and LevelUpChoice.
4. Multiple locally stored characters and the ordered guided creation flow defined
   in `creation-flow.md`: roll abilities first, review class fits, choose class,
   review race fits, choose race, then complete dependent HP and rule choices.
5. Rule validation and calculation of ability modifiers, HP, AC, initiative, attack
   bonuses, saves, skill bonuses, and other supported derived values.
6. Character dashboard, inventory/equipment, spells/abilities tracking, and notes.
7. Rules browser with offline search, details, related rules, and source links.
8. Rule-aware level-up assistant that presents eligible choices without choosing for the player.
9. Combat mode with rounds, HP/resources/effects, and character-derived reminders.
10. JSON import/export for characters and the rules database, plus local character backup.

## Explicit exclusions

- Build optimization, level-up recommendations, or automatic player choices. Explainable
  class/race fit guidance during initial creation is explicitly included and is not an optimization claim.
- Online accounts, cloud synchronization, multiplayer, GM campaign management, or network play.
- A general homebrew rules engine; free-text homebrew rulings remain available in notes.
- Rules content without a retained source URL.
- Automatic background scraping from the Android app.
- Automatic build optimization as a technical or product feature.

## Product principles

- Player agency: show valid choices, explanations, effects, and citations; never choose for the player.
- Explainable creation guidance: every class/race recommendation names the one or two
  rolled abilities and imported rule metadata that caused it; all valid alternatives remain visible.
- Traceability: every imported rule record and rule-backed option retains its Pathfinder-Fr URL.
- Offline-first: character play and rules browsing work without a network after data import.
- Explain invalidity: unavailable choices identify unmet prerequisites rather than silently disappearing where explanation is useful.
- Safety: imports are validated before replacing usable local data; failed imports leave existing data intact.

## Constraints and non-functional expectations

- Character and rules data are stored locally in Room.
- App navigation and screens use Jetpack Compose/Material 3.
- JSON formats are versioned so incompatible imports can be rejected with an explanation.
- Long rules lists must be searchable without network access.
- Critical creation, level-up, combat, and import controls expose accessible labels and do not rely on color alone.
- Derived values must be reproducible from persisted inputs and applicable rule/equipment/effect data.

## Assumptions

- “Pathfinder RPG” means Pathfinder First Edition because the supplied Pathfinder-Fr
  reference is labeled Pathfinder-RPG; this must be confirmed before release.
- Version one supports the rules represented by the imported Pathfinder-Fr corpus;
  unsupported or ambiguous rules are shown with their source and are not silently approximated.
- The initial scraper may require manual execution outside the Android app; the app imports its output.
- A user selects a prepared/imported rules database before all rule-aware features are available.
- Single-class progression is the minimum supported path. The model may allow future
  multiclass support, but multiclass behavior is not accepted into version one unless separately specified.
- The primary first-version path rolls ability scores before class and race selection.
  A configured manual-entry alternative may exist, but must produce the same recommendation flow.
- The user is responsible for obtaining and importing content they are permitted to use.
- French is the source-content language. Application UI localization is not yet specified.

## Material questions

1. Confirm Pathfinder edition and allowed source books/content boundaries.
2. Confirm permission, terms, attribution, and redistribution rules for scraping and packaging Pathfinder-Fr content.
3. Confirm the supported ability-score roll method and whether the active rules require
   a roll, maximum, or fixed value for first-level hit points.
4. Decide whether archetypes and multiclassing are required for the first release or only modeled for later use.
5. Define minimum Android SDK, device classes, and UI language(s).

## Success criteria for the first version

- A player can import rules, create and reopen a valid local character, inspect cited
  rules, complete a guided level-up, run a combat session, and export the character.
- All selected first-version stories meet their acceptance criteria with independent test evidence.
