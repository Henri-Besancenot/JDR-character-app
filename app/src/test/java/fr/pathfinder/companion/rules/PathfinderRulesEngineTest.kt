package fr.pathfinder.companion.rules

import fr.pathfinder.companion.data.toCharacterClass
import fr.pathfinder.companion.data.toRace
import fr.pathfinder.companion.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class PathfinderRulesEngineTest {
    @Test fun `ability modifiers use floor division`() {
        assertEquals(-1, PathfinderRulesEngine.modifier(9))
        assertEquals(0, PathfinderRulesEngine.modifier(10))
        assertEquals(4, PathfinderRulesEngine.modifier(18))
    }

    @Test fun `4d6 generation stays in possible bounds`() {
        repeat(100) { assertTrue(PathfinderRulesEngine.rollAbilityScore(Random(it)) in 3..18) }
    }

    @Test fun `feat prerequisites reject insufficient ability`() {
        val feat = RuleRecord("power", RuleCategory.FEAT, "Attaque en puissance", "", listOf(Prerequisite("ability", "STRENGTH", ">=", "13", "Force 13")), source = RuleSource(url = "https://www.pathfinder-fr.org/test"))
        val weak = CharacterSheet(name = "A", raceId = "r", classId = "c")
        val strong = weak.copy(abilityScores = weak.abilityScores.map { if (it.ability == Ability.STRENGTH) it.copy(base = 13) else it })
        assertFalse(PathfinderRulesEngine.isEligible(feat, weak))
        assertTrue(PathfinderRulesEngine.isEligible(feat, strong))
    }

    @Test fun `derived values include race armor and class progression`() {
        val rule = RuleRecord("fighter", RuleCategory.CLASS, "Guerrier", "", source = RuleSource(url = "https://www.pathfinder-fr.org/test"))
        val clazz = CharacterClass(rule, hitDie = 10, skillPoints = 2, babProgression = "full", goodSaves = listOf("fortitude"))
        val race = Race(RuleRecord("elf", RuleCategory.RACE, "Elfe", "", source = RuleSource(url = "https://www.pathfinder-fr.org/test")), mapOf(Ability.DEXTERITY to 2))
        val armorItem = Item(name = "Armure", equipped = true)
        val result = PathfinderRulesEngine.calculate(CharacterSheet(name = "A", raceId = "elf", classId = "fighter", armor = listOf(Armor(armorItem, 4, 4))), clazz, race)
        assertEquals(1, result.derived.baseAttackBonus)
        assertEquals(15, result.derived.armorClass)
        assertEquals(10, result.derived.maxHp)
    }

    @Test fun `first level hit die roll replaces max die and constitution applies once per level`() {
        val rule = RuleRecord("fighter", RuleCategory.CLASS, "Guerrier", "", source = RuleSource(url = "https://www.pathfinder-fr.org/test"))
        val clazz = CharacterClass(rule, 10, 2, "full", listOf("fortitude"))
        val scores = Ability.entries.map { AbilityScore(it, if (it == Ability.CONSTITUTION) 14 else 10) }
        val levelOne = CharacterSheet(name = "A", raceId = "r", classId = "fighter", abilityScores = scores, firstHitDieRoll = 4)
        assertEquals(6, PathfinderRulesEngine.calculate(levelOne, clazz, null).derived.maxHp)
        val levelTwo = levelOne.copy(level = 2, hitPointGains = listOf(7))
        assertEquals(15, PathfinderRulesEngine.calculate(levelTwo, clazz, null).derived.maxHp)
    }

    @Test fun `class recommendations are deterministic explainable and imported unknowns request review`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val fighter = RuleRecord("fighter", RuleCategory.CLASS, "Guerrier", "", effects = mapOf("fit.primaryAbilities" to "STRENGTH"), source = source)
        val wizard = RuleRecord("wizard", RuleCategory.CLASS, "Magicien", "", effects = mapOf("fit.primaryAbilities" to "INTELLIGENCE"), source = source)
        val unknown = RuleRecord("unknown", RuleCategory.CLASS, "Importée", "", source = source)
        val scores = Ability.entries.associateWith { if (it == Ability.STRENGTH) 18 else 10 }
        val ranked = PathfinderRulesEngine.rankClassRecommendations(scores, listOf(unknown, wizard, fighter))
        assertEquals("fighter", ranked.first().ruleId)
        assertTrue(ranked.first().reasons.any { it.type == PathfinderRulesEngine.FitReasonType.REINFORCES && it.ability == Ability.STRENGTH })
        assertTrue(ranked.first().reasons.any { it.explanation.isNotBlank() })
        assertTrue(ranked.first { it.ruleId == "unknown" }.requiresManualReview)
    }

    @Test fun `race recommendation explains class reinforcement mitigation and tradeoffs`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val clazz = RuleRecord("wizard", RuleCategory.CLASS, "Magicien", "", effects = mapOf("fit.primaryAbilities" to "INTELLIGENCE", "fit.secondaryAbilities" to "CONSTITUTION"), source = source)
        val elf = RuleRecord("elf", RuleCategory.RACE, "Elfe", "", effects = mapOf("ability.INTELLIGENCE" to "2", "ability.CONSTITUTION" to "-2"), source = source)
        val dwarf = RuleRecord("dwarf", RuleCategory.RACE, "Nain", "", effects = mapOf("ability.CONSTITUTION" to "2"), source = source)
        val scores = Ability.entries.associateWith { if (it == Ability.CONSTITUTION) 9 else 14 }
        val ranked = PathfinderRulesEngine.rankRaceRecommendations(scores, clazz, listOf(dwarf, elf))
        val elfFit = ranked.first { it.ruleId == "elf" }
        val dwarfFit = ranked.first { it.ruleId == "dwarf" }
        assertTrue(elfFit.reasons.any { it.type == PathfinderRulesEngine.FitReasonType.REINFORCES && it.ability == Ability.INTELLIGENCE })
        assertTrue(elfFit.reasons.any { it.type == PathfinderRulesEngine.FitReasonType.TRADEOFF && it.ability == Ability.CONSTITUTION })
        assertTrue(dwarfFit.reasons.any { it.type == PathfinderRulesEngine.FitReasonType.MITIGATES && it.ability == Ability.CONSTITUTION })
    }

    @Test fun `level up offers feats on odd levels and abilities every fourth`() {
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = "c", level = 3)
        val choices = PathfinderRulesEngine.levelUpChoices(sheet, emptyList())
        assertTrue(choices.any { it.type == "ability" })
        assertFalse(choices.any { it.type == "feat" })
    }

    @Test fun `zero hp is preserved during recalculation`() {
        val rule = RuleRecord("fighter", RuleCategory.CLASS, "Guerrier", "", source = RuleSource(url = "https://www.pathfinder-fr.org/test"))
        val clazz = CharacterClass(rule, 10, 2, "full", listOf("fortitude"))
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = "fighter", hpInitialized = true, combat = CombatState(currentHp = 0))
        assertEquals(0, PathfinderRulesEngine.calculate(sheet, clazz, null).combat.currentHp)
    }

    @Test fun `unknown prerequisite requests manual review`() {
        val rule = RuleRecord("x", RuleCategory.FEAT, "X", "", prerequisites = listOf(Prerequisite("manual_review", "source", "text", "complex", "À vérifier")), source = RuleSource(url = "https://www.pathfinder-fr.org/test"))
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = "c")
        assertEquals(PathfinderRulesEngine.Eligibility.MANUAL_REVIEW, PathfinderRulesEngine.eligibility(rule, sheet))
    }

    @Test fun `alchemist can allocate four skill points across three skills`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val clazz = RuleRecord("class-alchemist", RuleCategory.CLASS, "Alchimiste", "", effects = mapOf("hitDie" to "8", "skillPoints" to "4"), source = source)
        val skills = (1..3).map { RuleRecord("skill-$it", RuleCategory.SKILL, "Compétence $it", "", source = source) }
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = clazz.id, level = 1)
        val selection = PathfinderRulesEngine.LevelUpSelection(1, 5, mapOf("skill-1" to 2, "skill-2" to 1, "skill-3" to 1), emptyList(), null, emptyList())

        assertTrue(PathfinderRulesEngine.validateLevelUp(sheet, listOf(clazz) + skills, selection).isEmpty())
        val result = PathfinderRulesEngine.applyLevelUp(sheet, listOf(clazz) + skills, selection)
        assertEquals(2, result.level)
        assertEquals(4, result.skillRanks.sumOf { it.ranks })
        assertEquals(2, result.skillRanks.first { it.skillId == "skill-1" }.ranks)
    }

    @Test fun `structured progression constrains feat and spell choices`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val clazz = RuleRecord("class-wizard", RuleCategory.CLASS, "Magicien", "", effects = mapOf("hitDie" to "6", "skillPoints" to "1", "slots.1" to "1"), source = source)
        val skill = RuleRecord("skill-magic", RuleCategory.SKILL, "Magie", "", source = source)
        val feat = RuleRecord("feat-valid", RuleCategory.FEAT, "Don", "", source = source)
        val spell = RuleRecord("spell-valid", RuleCategory.SPELL, "Sort", "", effects = mapOf("wizardLevel" to "1"), source = source)
        val progression = RuleRecord("progress-2", RuleCategory.CLASS_PROGRESSION, "Choix", "", effects = mapOf("classId" to clazz.id, "level" to "2", "featChoices" to "1", "spellChoices" to "1", "grantAbility" to "true"), source = source)
        val rules = listOf(clazz, skill, feat, spell, progression)
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = clazz.id, level = 1)
        val selection = PathfinderRulesEngine.LevelUpSelection(1, 4, mapOf(skill.id to 1), listOf(feat.id), null, listOf(spell.id))

        assertTrue(PathfinderRulesEngine.validateLevelUp(sheet, rules, selection).isEmpty())
        val result = PathfinderRulesEngine.applyLevelUp(sheet, rules, selection)
        assertTrue(feat.id in result.featIds)
        assertTrue(spell.id in result.knownSpellIds)
        assertTrue(result.classAbilities.any { it.sourceRuleId == progression.id })
    }

    @Test fun `stale level up request is rejected`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val clazz = RuleRecord("class-x", RuleCategory.CLASS, "Classe", "", effects = mapOf("skillPoints" to "1"), source = source)
        val skill = RuleRecord("skill-x", RuleCategory.SKILL, "Compétence", "", source = source)
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = clazz.id, level = 2)
        val selection = PathfinderRulesEngine.LevelUpSelection(1, 1, mapOf(skill.id to 1), listOf(), null, listOf())
        assertTrue(PathfinderRulesEngine.validateLevelUp(sheet, listOf(clazz, skill), selection).any { it.contains("niveau du personnage") })
    }

    @Test fun `combat reminders are specific to their event`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val spell = RuleRecord("spell", RuleCategory.SPELL, "Bouclier", "", source = source)
        val item = Item(ruleId = "potion", name = "Potion", consumable = true, remaining = 1)
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = "c", preparedSpellIds = listOf(spell.id), inventory = listOf(item))
        val atStart = PathfinderRulesEngine.combatReminders(sheet, listOf(spell), PathfinderRulesEngine.CombatEvent.COMBAT_START)
        val atTurn = PathfinderRulesEngine.combatReminders(sheet, listOf(spell), PathfinderRulesEngine.CombatEvent.TURN_START)
        assertTrue(atStart.any { it.sourceRuleId == spell.id })
        assertFalse(atStart.any { it.sourceRuleId == item.ruleId })
        assertTrue(atTurn.any { it.sourceRuleId == item.ruleId })
        assertFalse(atTurn.any { it.sourceRuleId == spell.id })
    }

    @Test fun `unspecified effect duration remains manual and expiry is surfaced`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val manual = RuleRecord("manual", RuleCategory.SPELL, "Durée textuelle", "", effects = mapOf("duration" to "1 minute par niveau"), source = source)
        assertNull(PathfinderRulesEngine.activeEffectFromRule(manual).roundsRemaining)

        val expiring = ActiveEffect(name = "Bref", sourceRuleId = "brief", roundsRemaining = 1)
        val ongoing = ActiveEffect(name = "Long", sourceRuleId = "long", roundsRemaining = 2)
        val sheet = CharacterSheet(name = "A", raceId = "r", classId = "c", combat = CombatState(active = true, round = 1, effects = listOf(expiring, ongoing)))
        val advanced = PathfinderRulesEngine.advanceRound(sheet)
        assertEquals(2, advanced.combat.round)
        assertFalse(advanced.combat.effects.any { it.sourceRuleId == "brief" })
        assertEquals(1, advanced.combat.effects.first { it.sourceRuleId == "long" }.roundsRemaining)
        assertTrue(advanced.combat.reminders.any { it.text.contains("Effet expiré : Bref") })
    }

    @Test fun `imported class metadata selects its spell level field without starter ids`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val importedClass = RuleRecord("remote-pack-class-42", RuleCategory.CLASS, "Arcaniste importé", "", effects = mapOf("spellLevelKey" to "wizardLevel"), source = source)
        val spell = RuleRecord("spell-imported", RuleCategory.SPELL, "Sort importé", "", effects = mapOf("wizardLevel" to "2"), source = source)
        assertEquals(2, PathfinderRulesEngine.spellLevelForClass(spell, importedClass))
        assertEquals(setOf(spell.id), PathfinderRulesEngine.availableSpellIds(listOf(importedClass, spell), importedClass))
    }

    @Test fun `creation requirements aggregate sources and expose eligible grouped choices`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val clazz = RuleRecord("class", RuleCategory.CLASS, "Classe", "", effects = mapOf("spellLevelKey" to "classLevel", "creation.spellChoices" to "1", "creation.otherChoiceCount" to "1", "creation.otherChoiceRuleIds" to "ability-good,ability-locked"), source = source)
        val race = RuleRecord("race", RuleCategory.RACE, "Race", "", effects = mapOf("creation.bonusFeatChoices" to "1"), source = source)
        val feat = RuleRecord("feat", RuleCategory.FEAT, "Don", "", source = source)
        val spell = RuleRecord("spell", RuleCategory.SPELL, "Sort", "", effects = mapOf("classLevel" to "1"), source = source)
        val good = RuleRecord("ability-good", RuleCategory.ABILITY, "Aptitude", "", source = source)
        val locked = RuleRecord("ability-locked", RuleCategory.ABILITY, "Verrouillée", "", prerequisites = listOf(Prerequisite("ability", "STRENGTH", ">=", "18")), source = source)
        val sheet = CharacterSheet(name = "A", raceId = race.id, classId = clazz.id)
        val requirements = PathfinderRulesEngine.creationRequirements(sheet, listOf(clazz, race, feat, spell, good, locked))
        assertEquals(2, requirements.featChoices)
        assertEquals(1, requirements.spellChoices)
        assertEquals(1, requirements.otherChoiceCount)
        assertEquals(setOf(good.id), requirements.eligibleOtherChoiceIds)
        assertEquals(1, requirements.otherChoiceGroups.single().requiredCount)
    }

    @Test fun `creation validation requires exact distinct eligible selections`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val clazz = RuleRecord("class", RuleCategory.CLASS, "Classe", "", source = source)
        val race = RuleRecord("race", RuleCategory.RACE, "Race", "", source = source)
        val feat = RuleRecord("feat", RuleCategory.FEAT, "Don", "", source = source)
        val wrongArchetype = RuleRecord("archetype", RuleCategory.ARCHETYPE, "Archétype", "", effects = mapOf("classId" to "other-class"), source = source)
        val sheet = CharacterSheet(name = "A", raceId = race.id, classId = clazz.id)
        val rules = listOf(clazz, race, feat, wrongArchetype)
        assertTrue(PathfinderRulesEngine.validateCreationSelections(sheet, rules, listOf(feat.id), emptyList(), emptyList()).isEmpty())
        assertTrue(PathfinderRulesEngine.validateCreationSelections(sheet, rules, emptyList(), emptyList(), emptyList()).any { it.contains("exactement 1") })
        assertTrue(PathfinderRulesEngine.validateCreationSelections(sheet, rules, listOf("missing"), emptyList(), emptyList()).any { it.contains("non disponible") })
        val incompatibleSheet = sheet.copy(archetypeId = wrongArchetype.id)
        assertTrue(PathfinderRulesEngine.validateCreationSelections(incompatibleSheet, rules, listOf(feat.id), emptyList(), emptyList()).any { it.contains("incompatible") })
    }

    @Test fun `class skill and racial skill bonus are derived from pinned rules`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val skill = RuleRecord("skill-acrobatics", RuleCategory.SKILL, "Acrobaties", "", effects = mapOf("ability" to "DEXTERITY"), source = source)
        val clazzRule = RuleRecord("class-fighter", RuleCategory.CLASS, "Guerrier", "", effects = mapOf("hitDie" to "10", "classSkills" to skill.id), source = source)
        val raceRule = RuleRecord("race-human", RuleCategory.RACE, "Humain", "", effects = mapOf("skill.${skill.id}.racialBonus" to "2"), source = source)
        val sheet = CharacterSheet(name = "A", raceId = raceRule.id, classId = clazzRule.id, abilityScores = Ability.entries.map { AbilityScore(it, base = if (it == Ability.DEXTERITY) 14 else 10) }, skillRanks = listOf(SkillRank(skill.id, ranks = 1)))
        val result = PathfinderRulesEngine.calculate(sheet, clazzRule.toCharacterClass(), raceRule.toRace(), listOf(skill, clazzRule, raceRule))
        assertEquals(8, result.derived.skillBonuses[skill.id])
    }

    @Test fun `imported spell memberships support normalized class names and level gating`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val clazz = RuleRecord("remote-magicien", RuleCategory.CLASS, "Magicien", "", effects = mapOf("maxSpellLevel.1" to "1", "maxSpellLevel.3" to "2"), source = source)
        val levelOne = RuleRecord("spell-one", RuleCategory.SPELL, "Un", "", effects = mapOf("class.magicien.level" to "1"), source = source)
        val levelTwo = RuleRecord("spell-two", RuleCategory.SPELL, "Deux", "", effects = mapOf("class.magicien.level" to "2"), source = source)
        assertEquals(setOf(levelOne.id), PathfinderRulesEngine.availableSpellIds(listOf(clazz, levelOne, levelTwo), clazz, 1))
        assertEquals(setOf(levelOne.id, levelTwo.id), PathfinderRulesEngine.availableSpellIds(listOf(clazz, levelOne, levelTwo), clazz, 3))
    }

    @Test fun `Sahir list grants an additional feat-gated route without blocking ordinary class access`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/test")
        val caster = RuleRecord("class-mage", RuleCategory.CLASS, "Mage", "", effects = mapOf("maxSpellLevel.5" to "3"), source = source)
        val ordinaryAndSahir = RuleRecord("spell-shared", RuleCategory.SPELL, "Partagé", "", effects = mapOf("class.class-mage.level" to "1", "spellList.sahir-afiyun.level" to "3"), source = source)
        val sahirOnly = RuleRecord("spell-sahir", RuleCategory.SPELL, "Sahir", "", effects = mapOf("spellList.sahir-afiyun.level" to "2"), source = source)
        val rules = listOf(caster, ordinaryAndSahir, sahirOnly)

        assertEquals(setOf(ordinaryAndSahir.id), PathfinderRulesEngine.availableSpellIds(rules, caster, 5))
        assertEquals(setOf(ordinaryAndSahir.id, sahirOnly.id), PathfinderRulesEngine.availableSpellIds(rules, caster, 5, setOf("feat-sahir-afiyun")))
        val sahirSheet = CharacterSheet(name = "Sahir", raceId = "race", classId = caster.id, level = 5, featIds = listOf("feat-sahir-afiyun"))
        assertEquals(setOf(ordinaryAndSahir.id, sahirOnly.id), PathfinderRulesEngine.availableSpellIds(rules, caster, sahirSheet))
        assertEquals(1, PathfinderRulesEngine.spellLevelForClass(ordinaryAndSahir, caster))
        assertNull(PathfinderRulesEngine.spellLevelForClass(sahirOnly, caster))
        assertEquals(2, PathfinderRulesEngine.spellLevelForClass(sahirOnly, caster, setOf("feat-sahir-afiyun")))
    }
}
