package fr.pathfinder.companion.rules

import fr.pathfinder.companion.model.*
import kotlin.math.max
import kotlin.random.Random

object PathfinderRulesEngine {
    enum class Eligibility { ELIGIBLE, INELIGIBLE, MANUAL_REVIEW }
    enum class CombatEvent { COMBAT_START, TURN_START, TURN_END, ROUND_START }

    data class LevelUpRequirements(
        val nextLevel: Int,
        val hitDie: Int,
        val skillPoints: Int,
        val featChoices: Int,
        val abilityChoiceRequired: Boolean,
        val spellChoices: Int,
        val eligibleFeatIds: Set<String>,
        val eligibleSpellIds: Set<String>,
        val progressionRules: List<RuleRecord>,
    )

    data class LevelUpSelection(
        val expectedCurrentLevel: Int,
        val hitDieRoll: Int,
        val skillAllocations: Map<String, Int>,
        val featIds: List<String>,
        val improvedAbility: Ability?,
        val newSpellIds: List<String>,
    )
    fun modifier(score: Int): Int = Math.floorDiv(score - 10, 2)

    fun rollAbilityScore(random: Random = Random.Default): Int =
        List(4) { random.nextInt(1, 7) }.sortedDescending().take(3).sum()

    fun baseAttack(level: Int, progression: String): Int = when (progression) {
        "full" -> level
        "three_quarter" -> level * 3 / 4
        else -> level / 2
    }

    fun saveBase(level: Int, good: Boolean): Int = if (good) 2 + level / 2 else level / 3

    fun eligibility(rule: RuleRecord, sheet: CharacterSheet): Eligibility {
        if (rule.prerequisites.any { it.type == "manual_review" || it.type !in setOf("ability", "level", "bab", "skill", "feat", "race", "class") }) return Eligibility.MANUAL_REVIEW
        return if (rule.prerequisites.all { prerequisiteMet(it, sheet) }) Eligibility.ELIGIBLE else Eligibility.INELIGIBLE
    }

    fun isEligible(rule: RuleRecord, sheet: CharacterSheet): Boolean = eligibility(rule, sheet) == Eligibility.ELIGIBLE

    fun unmetPrerequisites(rule: RuleRecord, sheet: CharacterSheet): List<String> =
        rule.prerequisites.filterNot { prerequisiteMet(it, sheet) }.map { it.explanation.ifBlank { "${it.key} ${it.operator} ${it.value}" } }

    private fun prerequisiteMet(p: Prerequisite, sheet: CharacterSheet): Boolean {
        val actual = when (p.type) {
            "ability" -> sheet.abilityScores.firstOrNull { it.ability.name == p.key }?.total ?: 0
            "level" -> sheet.level
            "bab" -> sheet.derived.baseAttackBonus
            "skill" -> sheet.skillRanks.firstOrNull { it.skillId == p.key }?.ranks ?: 0
            "feat" -> return p.key in sheet.featIds
            "race" -> return sheet.raceId == p.key
            "class" -> return sheet.classId == p.key
            else -> return false
        }
        val expected = p.value.toIntOrNull() ?: return false
        return when (p.operator) {
            ">=" -> actual >= expected
            ">" -> actual > expected
            "==" -> actual == expected
            "<=" -> actual <= expected
            else -> false
        }
    }

    fun calculate(sheet: CharacterSheet, characterClass: CharacterClass, race: Race?, rules: List<RuleRecord> = emptyList()): CharacterSheet {
        val scores = sheet.abilityScores.map { it.copy(racial = race?.abilityBonuses?.get(it.ability) ?: it.racial) }
        fun mod(ability: Ability) = scores.first { it.ability == ability }.modifier
        val bab = baseAttack(sheet.level, characterClass.babProgression)
        val equippedArmor = sheet.armor.filter { it.item.equipped }
        val activeArmor = equippedArmor.maxByOrNull { it.armorBonus }
        val maxDex = activeArmor?.maxDexBonus
        val dexForAc = maxDex?.let { mod(Ability.DEXTERITY).coerceAtMost(it) } ?: mod(Ability.DEXTERITY)
        val selectedRules = rules.filter { it.id in sheet.featIds }
        val effectAc = sheet.combat.effects.sumOf { it.modifiers["ac"] ?: 0 } + selectedRules.sumOf { it.effects["ac"]?.toIntOrNull() ?: 0 }
        val featHp = selectedRules.sumOf { it.effects["hp"]?.toIntOrNull() ?: 0 }
        val maxHp = max(1, characterClass.hitDie + mod(Ability.CONSTITUTION) * sheet.level + sheet.hitPointGains.sum() + featHp)
        val castingAbility = when (characterClass.spellcasting) {
            "arcane_int" -> Ability.INTELLIGENCE
            "divine_wis" -> Ability.WISDOM
            "spontaneous_cha" -> Ability.CHARISMA
            else -> null
        }
        val derived = DerivedStats(
            maxHp = maxHp,
            armorClass = 10 + dexForAc + (activeArmor?.armorBonus ?: 0) + effectAc,
            initiative = mod(Ability.DEXTERITY) + sheet.combat.effects.sumOf { it.modifiers["initiative"] ?: 0 },
            baseAttackBonus = bab,
            fortitude = saveBase(sheet.level, "fortitude" in characterClass.goodSaves) + mod(Ability.CONSTITUTION),
            reflex = saveBase(sheet.level, "reflex" in characterClass.goodSaves) + mod(Ability.DEXTERITY),
            will = saveBase(sheet.level, "will" in characterClass.goodSaves) + mod(Ability.WISDOM),
            meleeAttack = bab + mod(Ability.STRENGTH),
            rangedAttack = bab + mod(Ability.DEXTERITY),
            spellDc = castingAbility?.let { 10 + mod(it) },
            casterLevel = castingAbility?.let { sheet.level },
            speedMeters = race?.speed ?: 9,
            armorCheckPenalty = activeArmor?.armorCheckPenalty ?: 0,
            spellFailurePercent = activeArmor?.spellFailurePercent ?: 0,
            skillBonuses = sheet.skillRanks.associate { rank ->
                val skillRule = rules.firstOrNull { it.id == rank.skillId }
                val ability = skillRule?.effects?.get("ability")?.let { runCatching { Ability.valueOf(it) }.getOrNull() }
                val armorPenalty = if (ability in setOf(Ability.STRENGTH, Ability.DEXTERITY)) activeArmor?.armorCheckPenalty ?: 0 else 0
                rank.skillId to (rank.ranks + (ability?.let(::mod) ?: 0) + (if (rank.classSkill && rank.ranks > 0) 3 else 0) + rank.miscBonus + armorPenalty)
            },
            weaponAttacks = sheet.weapons.filter { it.item.equipped }.associate { weapon ->
                weapon.item.name to "Attaque ${(bab + mod(Ability.STRENGTH) + weapon.attackBonus).let { if (it >= 0) "+$it" else "$it" }} • ${weapon.damage}${weapon.damageBonus.takeIf { it != 0 }?.let { if (it > 0) "+$it" else "$it" } ?: ""}"
            },
            unresolvedCalculations = buildList {
                if (equippedArmor.size > 1) add("Plusieurs armures équipées : seule la meilleure armure est appliquée.")
                if (sheet.archetypeId != null) add("Les remplacements d'aptitudes de cet archétype nécessitent la table complète du pack.")
            },
        )
        return sheet.copy(abilityScores = scores, derived = derived, updatedAt = System.currentTimeMillis())
    }

    fun levelUpChoices(sheet: CharacterSheet, rules: List<RuleRecord>): List<LevelUpChoice> {
        val next = sheet.level + 1
        val choices = mutableListOf(
            LevelUpChoice("hp-$next", "hit_points", "Points de vie", "Saisissez les points de vie gagnés au niveau $next."),
            LevelUpChoice("skills-$next", "skills", "Rangs de compétence", "Répartissez les nouveaux rangs sans dépasser le niveau."),
        )
        if (next % 2 == 1) {
            val feats = rules.filter { it.category == RuleCategory.FEAT && isEligible(it, sheet.copy(level = next)) }
            choices += LevelUpChoice("feat-$next", "feat", "Nouveau don", "Choisissez un don valide.", feats.map { it.id })
        }
        if (next % 4 == 0) choices += LevelUpChoice("ability-$next", "ability", "Amélioration de caractéristique", "Augmentez une caractéristique de 1.")
        choices += rules.filter { it.category == RuleCategory.CLASS_PROGRESSION && it.effects["classId"] == sheet.classId && it.effects["level"] == next.toString() }
            .map { LevelUpChoice("class-${it.id}", "class_ability", it.name, it.description, listOf(it.id)) }
        return choices
    }

    fun levelUpRequirements(sheet: CharacterSheet, rules: List<RuleRecord>): LevelUpRequirements {
        val next = sheet.level + 1
        val classRule = rules.firstOrNull { it.category == RuleCategory.CLASS && it.id == sheet.classId }
        val hitDie = classRule?.effects?.get("hitDie")?.toIntOrNull()?.coerceAtLeast(1) ?: 8
        val intelligence = sheet.abilityScores.first { it.ability == Ability.INTELLIGENCE }.modifier
        val progression = rules.filter {
            it.category == RuleCategory.CLASS_PROGRESSION &&
                it.effects["classId"] == sheet.classId && it.effects["level"] == next.toString()
        }
        val baseSkillPoints = classRule?.effects?.get("skillPoints")?.toIntOrNull() ?: 2
        val skillPoints = progression.firstNotNullOfOrNull { it.effects["skillPoints"]?.toIntOrNull() }
            ?: (baseSkillPoints + intelligence).coerceAtLeast(1)
        val featChoices = (if (next % 2 == 1) 1 else 0) + progression.sumOf { it.effects["featChoices"]?.toIntOrNull() ?: 0 }
        val spellChoices = progression.sumOf { it.effects["spellChoices"]?.toIntOrNull() ?: 0 }
        val proposed = sheet.copy(level = next)
        val eligibleFeats = rules.filter {
            it.category == RuleCategory.FEAT && it.id !in sheet.featIds && eligibility(it, proposed) == Eligibility.ELIGIBLE
        }.map { it.id }.toSet()
        val eligibleSpells = rules.filter { rule ->
            rule.category == RuleCategory.SPELL && rule.id !in sheet.knownSpellIds &&
                spellLevelForClass(rule, classRule)?.let { it <= highestSpellLevel(classRule, next) } == true &&
                eligibility(rule, proposed) == Eligibility.ELIGIBLE
        }.map { it.id }.toSet()
        return LevelUpRequirements(next, hitDie, skillPoints, featChoices, next % 4 == 0, spellChoices, eligibleFeats, eligibleSpells, progression)
    }

    fun validateLevelUp(sheet: CharacterSheet, rules: List<RuleRecord>, selection: LevelUpSelection): List<String> {
        val requirements = levelUpRequirements(sheet, rules)
        val skillRules = rules.filter { it.category == RuleCategory.SKILL }.map { it.id }.toSet()
        return buildList {
            if (sheet.level != selection.expectedCurrentLevel) add("Le niveau du personnage a changé; rechargez le passage de niveau.")
            if (selection.hitDieRoll !in 1..requirements.hitDie) add("Le gain de points de vie doit être compris entre 1 et ${requirements.hitDie}.")
            if (selection.skillAllocations.values.any { it <= 0 } || selection.skillAllocations.values.sum() != requirements.skillPoints) add("Répartissez exactement ${requirements.skillPoints} rang(s) de compétence.")
            selection.skillAllocations.forEach { (id, added) ->
                val current = sheet.skillRanks.firstOrNull { it.skillId == id }?.ranks ?: 0
                if (id !in skillRules) add("Compétence inconnue : $id")
                if (current + added > requirements.nextLevel) add("$id dépasserait la limite de ${requirements.nextLevel} rangs.")
            }
            if (selection.featIds.distinct().size != selection.featIds.size || selection.featIds.size != requirements.featChoices) add("Choisissez exactement ${requirements.featChoices} don(s) valide(s).")
            selection.featIds.filterNot { it in requirements.eligibleFeatIds }.forEach { add("Don non disponible : $it") }
            if (requirements.abilityChoiceRequired != (selection.improvedAbility != null)) add(if (requirements.abilityChoiceRequired) "Choisissez une caractéristique à améliorer." else "Aucune amélioration de caractéristique n'est accordée à ce niveau.")
            if (selection.newSpellIds.distinct().size != selection.newSpellIds.size || selection.newSpellIds.size != requirements.spellChoices) add("Choisissez exactement ${requirements.spellChoices} nouveau(x) sort(s).")
            selection.newSpellIds.filterNot { it in requirements.eligibleSpellIds }.forEach { add("Sort non disponible : $it") }
        }
    }

    fun applyLevelUp(sheet: CharacterSheet, rules: List<RuleRecord>, selection: LevelUpSelection): CharacterSheet {
        val errors = validateLevelUp(sheet, rules, selection)
        require(errors.isEmpty()) { errors.joinToString(" ") }
        val requirements = levelUpRequirements(sheet, rules)
        val ranks = sheet.skillRanks.associateBy { it.skillId }.toMutableMap()
        selection.skillAllocations.forEach { (id, added) ->
            val current = ranks[id] ?: SkillRank(id)
            ranks[id] = current.copy(ranks = current.ranks + added)
        }
        val scores = sheet.abilityScores.map { score ->
            if (score.ability == selection.improvedAbility) score.copy(base = score.base + 1) else score
        }
        val grantedAbilities = requirements.progressionRules.filter { it.effects["grantAbility"] == "true" }.map {
            AbilityResource("level-${requirements.nextLevel}-${it.id}", it.name, it.id, reminder = it.description)
        }
        return sheet.copy(
            level = requirements.nextLevel,
            hitPointGains = sheet.hitPointGains + selection.hitDieRoll,
            skillRanks = ranks.values.toList(),
            featIds = (sheet.featIds + selection.featIds).distinct(),
            abilityScores = scores,
            knownSpellIds = (sheet.knownSpellIds + selection.newSpellIds).distinct(),
            classAbilities = (sheet.classAbilities + grantedAbilities).distinctBy { it.id },
            levelUpHistory = sheet.levelUpHistory + "Niveau ${requirements.nextLevel}",
        )
    }

    fun activeEffectFromRule(rule: RuleRecord): ActiveEffect {
        val modifiers = rule.effects.mapNotNull { (key, value) -> value.toIntOrNull()?.let { key to it } }.toMap()
        return ActiveEffect(name = rule.name, sourceRuleId = rule.id, roundsRemaining = rule.effects["durationRounds"]?.toIntOrNull()?.takeIf { it > 0 }, modifiers = modifiers)
    }

    fun combatReminders(sheet: CharacterSheet, rules: List<RuleRecord>, event: CombatEvent): List<CombatReminder> = when (event) {
        CombatEvent.COMBAT_START -> {
            val abilities = (sheet.classAbilities + sheet.racialAbilities).filter { it.reminder.isNotBlank() }
                .map { CombatReminder(timing = "Début du combat", text = it.reminder, sourceRuleId = it.sourceRuleId) }
            val spells = rules.filter { it.id in sheet.preparedSpellIds }
                .map { CombatReminder(timing = "Début du combat", text = "Sort préparé : ${it.name}", sourceRuleId = it.id) }
            abilities + spells
        }
        CombatEvent.TURN_START -> sheet.inventory.filter { it.consumable && it.remaining > 0 }
            .map { CombatReminder(timing = "Début du tour", text = "${it.name} : ${it.remaining} restant(s)", sourceRuleId = it.ruleId) }
        CombatEvent.TURN_END -> sheet.combat.effects.map {
            CombatReminder(timing = "Fin du tour", text = "Vérifiez ${it.name}${it.roundsRemaining?.let { rounds -> " : $rounds round(s) restant(s)" } ?: " : durée à suivre manuellement"}.", sourceRuleId = it.sourceRuleId)
        }
        CombatEvent.ROUND_START -> emptyList()
    }

    fun advanceRound(sheet: CharacterSheet): CharacterSheet {
        val expired = sheet.combat.effects.filter { it.roundsRemaining == 1 }
        val remaining = sheet.combat.effects.mapNotNull { effect ->
            when (val rounds = effect.roundsRemaining) {
                null -> effect
                else -> if (rounds <= 1) null else effect.copy(roundsRemaining = rounds - 1)
            }
        }
        val expiryReminders = expired.map { CombatReminder(timing = "Début du round", text = "Effet expiré : ${it.name}", sourceRuleId = it.sourceRuleId) }
        return sheet.copy(combat = sheet.combat.copy(round = sheet.combat.round + 1, effects = remaining, reminders = expiryReminders))
    }

    fun spellLevelForClass(rule: RuleRecord, classRule: RuleRecord?): Int? {
        val clazz = classRule ?: return null
        rule.effects["class.${clazz.id}.level"]?.toIntOrNull()?.let { return it }
        clazz.effects["spellLevelKey"]?.let { key -> rule.effects[key]?.toIntOrNull()?.let { return it } }
        val identity = "${clazz.id} ${clazz.name}".lowercase()
        val fallbackKeys = when {
            "alchemist" in identity || "alchimiste" in identity -> listOf("alchemistLevel", "wizardLevel")
            "wizard" in identity || "magicien" in identity -> listOf("wizardLevel")
            "cleric" in identity || "prêtre" in identity || "pretre" in identity -> listOf("clericLevel")
            "druid" in identity || "druide" in identity -> listOf("druidLevel")
            "sorcerer" in identity || "ensorceleur" in identity -> listOf("sorcererLevel")
            else -> emptyList()
        }
        return fallbackKeys.firstNotNullOfOrNull { rule.effects[it]?.toIntOrNull() }
    }

    fun availableSpellIds(rules: List<RuleRecord>, classRule: RuleRecord?): Set<String> =
        rules.asSequence()
            .filter { it.category == RuleCategory.SPELL && spellLevelForClass(it, classRule) != null }
            .map { it.id }
            .toSet()

    private fun highestSpellLevel(classRule: RuleRecord?, level: Int): Int =
        classRule?.effects?.get("maxSpellLevel.$level")?.toIntOrNull()
            ?: classRule?.effects?.keys?.mapNotNull { key -> key.removePrefix("slots.").takeIf { key.startsWith("slots.") }?.toIntOrNull() }?.maxOrNull()
            ?: -1
}
