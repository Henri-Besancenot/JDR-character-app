package fr.pathfinder.companion.rules

import fr.pathfinder.companion.model.*
import java.text.Normalizer
import kotlin.math.max
import kotlin.random.Random

object PathfinderRulesEngine {
    enum class Eligibility { ELIGIBLE, INELIGIBLE, MANUAL_REVIEW }
    enum class CombatEvent { COMBAT_START, TURN_START, TURN_END, ROUND_START }
    enum class FitReasonType { REINFORCES, MITIGATES, TRADEOFF, MANUAL_REVIEW }

    data class FitReason(
        val type: FitReasonType,
        val ability: Ability?,
        val contribution: Int,
        val explanation: String,
    )

    data class FitRecommendation(
        val ruleId: String,
        val ruleName: String,
        val score: Int,
        val reasons: List<FitReason>,
        val requiresManualReview: Boolean = false,
    )

    data class CreationChoiceGroup(
        val sourceRuleId: String,
        val sourceRuleName: String,
        val requiredCount: Int,
        val eligibleRuleIds: Set<String>,
    )

    data class CreationRequirements(
        val featChoices: Int,
        val spellChoices: Int,
        val otherChoiceCount: Int,
        val eligibleFeatIds: Set<String>,
        val eligibleSpellIds: Set<String>,
        val eligibleOtherChoiceIds: Set<String>,
        val otherChoiceGroups: List<CreationChoiceGroup>,
    )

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

    fun creationRequirements(sheet: CharacterSheet, rules: List<RuleRecord>): CreationRequirements {
        val classRule = rules.firstOrNull { it.category == RuleCategory.CLASS && it.id == sheet.classId }
        val selectedSources = listOfNotNull(
            classRule,
            rules.firstOrNull { it.category == RuleCategory.RACE && it.id == sheet.raceId },
            sheet.archetypeId?.let { id -> rules.firstOrNull { it.category == RuleCategory.ARCHETYPE && it.id == id } },
        )
        val featChoices = 1 + selectedSources.sumOf { it.nonNegativeEffect("creation.bonusFeatChoices") }
        val spellChoices = classRule?.nonNegativeEffect("creation.spellChoices") ?: 0
        val eligibleFeatIds = rules.asSequence()
            .filter { it.category == RuleCategory.FEAT && eligibility(it, sheet) == Eligibility.ELIGIBLE }
            .map { it.id }.toSet()
        val availableSpells = availableSpellIds(rules, classRule, sheet)
        val eligibleSpellIds = rules.asSequence()
            .filter { it.id in availableSpells && eligibility(it, sheet) == Eligibility.ELIGIBLE }
            .map { it.id }.toSet()
        val groups = selectedSources.mapNotNull { source ->
            val count = source.nonNegativeEffect("creation.otherChoiceCount")
            val declared = source.effects["creation.otherChoiceRuleIds"].csvIds()
            if (count == 0 && declared.isEmpty()) null else CreationChoiceGroup(
                source.id,
                source.name,
                count,
                declared.filterTo(linkedSetOf()) { id -> rules.firstOrNull { it.id == id }?.let { eligibility(it, sheet) == Eligibility.ELIGIBLE } == true },
            )
        }
        return CreationRequirements(
            featChoices = featChoices,
            spellChoices = spellChoices,
            otherChoiceCount = groups.sumOf { it.requiredCount },
            eligibleFeatIds = eligibleFeatIds,
            eligibleSpellIds = eligibleSpellIds,
            eligibleOtherChoiceIds = groups.flatMapTo(linkedSetOf()) { it.eligibleRuleIds },
            otherChoiceGroups = groups,
        )
    }

    fun validateCreationSelections(
        sheet: CharacterSheet,
        rules: List<RuleRecord>,
        featIds: List<String>,
        spellIds: List<String>,
        otherChoiceIds: List<String>,
    ): List<String> {
        val requirements = creationRequirements(sheet, rules)
        return buildList {
            if (rules.none { it.category == RuleCategory.CLASS && it.id == sheet.classId }) add("Classe inconnue dans le pack actif.")
            if (rules.none { it.category == RuleCategory.RACE && it.id == sheet.raceId }) add("Race inconnue dans le pack actif.")
            if (sheet.archetypeId != null && rules.none {
                    it.category == RuleCategory.ARCHETYPE && it.id == sheet.archetypeId && it.effects["classId"] == sheet.classId
                }) add("Archétype inconnu ou incompatible avec la classe sélectionnée.")
            validateExactSelection("don", featIds, requirements.featChoices, requirements.eligibleFeatIds, this)
            validateExactSelection("sort", spellIds, requirements.spellChoices, requirements.eligibleSpellIds, this)
            validateExactSelection("autre choix", otherChoiceIds, requirements.otherChoiceCount, requirements.eligibleOtherChoiceIds, this)
            requirements.otherChoiceGroups.forEach { group ->
                val selected = otherChoiceIds.distinct().count { it in group.eligibleRuleIds }
                if (selected != group.requiredCount) add("${group.sourceRuleName} exige exactement ${group.requiredCount} autre(s) choix.")
            }
        }
    }

    private fun validateExactSelection(label: String, ids: List<String>, count: Int, eligible: Set<String>, errors: MutableList<String>) {
        if (ids.distinct().size != ids.size) errors += "La sélection de $label contient des doublons."
        if (ids.distinct().size != count) errors += "Sélectionnez exactement $count $label(s)."
        ids.filterNot { it in eligible }.distinct().forEach { errors += "$label non disponible ou prérequis non satisfait : $it" }
    }

    private fun RuleRecord.nonNegativeEffect(key: String): Int = effects[key]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    private fun String?.csvIds(): List<String> = orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun rankClassRecommendations(scores: Map<Ability, Int>, rules: List<RuleRecord>): List<FitRecommendation> =
        rules.filter { it.category == RuleCategory.CLASS }
            .map { classRecommendation(scores, it) }
            .sortedWith(compareByDescending<FitRecommendation> { it.score }.thenBy { it.ruleName.lowercase() }.thenBy { it.ruleId })

    fun rankRaceRecommendations(scores: Map<Ability, Int>, rules: List<RuleRecord>): List<FitRecommendation> =
        rankRaceRecommendations(scores, selectedClass = null, rules = rules)

    fun rankRaceRecommendations(scores: Map<Ability, Int>, selectedClass: RuleRecord?, rules: List<RuleRecord>): List<FitRecommendation> =
        rules.filter { it.category == RuleCategory.RACE }
            .map { raceRecommendation(scores, it, selectedClass) }
            .sortedWith(compareByDescending<FitRecommendation> { it.score }.thenBy { it.ruleName.lowercase() }.thenBy { it.ruleId })

    fun classRecommendation(scores: Map<Ability, Int>, rule: RuleRecord): FitRecommendation {
        val primary = parseAbilities(rule.effects["fit.primaryAbilities"]).ifEmpty { inferredPrimaryAbilities(rule) }
        val secondary = parseAbilities(rule.effects["fit.secondaryAbilities"])
        val inferred = rule.effects["fit.primaryAbilities"].isNullOrBlank() && primary.isNotEmpty()
        if (primary.isEmpty() && secondary.isEmpty()) return manualRecommendation(rule, "Métadonnées de compatibilité de classe absentes : vérifiez manuellement la source importée.")
        val reasons = buildList {
            primary.forEach { add(classAbilityReason(it, scores[it] ?: 10, 4, "principale")) }
            secondary.filterNot { it in primary }.forEach { add(classAbilityReason(it, scores[it] ?: 10, 2, "secondaire")) }
            if (inferred) add(FitReason(FitReasonType.MANUAL_REVIEW, null, 0, "Caractéristique principale déduite des métadonnées de lancement de sorts ; confirmez avec la source."))
        }
        return FitRecommendation(rule.id, rule.name, reasons.sumOf { it.contribution }, reasons, inferred)
    }

    fun raceRecommendation(scores: Map<Ability, Int>, rule: RuleRecord, selectedClass: RuleRecord? = null): FitRecommendation {
        val classPriorities = selectedClass?.let { classPriorityAbilities(it) }.orEmpty()
        val bonuses = Ability.entries.mapNotNull { ability ->
            rule.effects["ability.${ability.name}"]?.toIntOrNull()?.takeIf { it != 0 }?.let { ability to it }
        }
        val flexibleBonus = rule.effects["fit.flexibleAbilityBonus"]?.toIntOrNull()?.takeIf { it > 0 }
        if (bonuses.isEmpty() && flexibleBonus == null) return manualRecommendation(rule, "Effets raciaux structurés absents : vérifiez manuellement la source importée.")
        val reasons = bonuses.map { (ability, bonus) -> raceAbilityReason(ability, scores[ability] ?: 10, bonus, ability in classPriorities) }.toMutableList()
        flexibleBonus?.let { bonus ->
            val best = Ability.entries.maxWithOrNull(
                compareBy<Ability> { flexibleScore(scores[it] ?: 10, bonus) + if (it in classPriorities) 2 else 0 }
                    .thenByDescending { it.ordinal },
            ) ?: Ability.STRENGTH
            val base = scores[best] ?: 10
            val contribution = flexibleScore(base, bonus)
            val classContribution = if (best in classPriorities) 2 else 0
            reasons += FitReason(
                if (base < 12) FitReasonType.MITIGATES else FitReasonType.REINFORCES,
                best,
                contribution + classContribution,
                "Bonus flexible +$bonus en ${abilityLabel(best)} : meilleur gain mécanique pour le tirage actuel (${modifier(base)} à ${modifier(base + bonus)})${if (classContribution > 0) " et priorité de ${selectedClass?.name}." else "."}",
            )
        }
        if (selectedClass != null && classPriorities.isEmpty()) reasons += FitReason(
            FitReasonType.MANUAL_REVIEW, null, 0, "Priorités de ${selectedClass.name} absentes : la relation race-classe doit être vérifiée manuellement.",
        )
        return FitRecommendation(rule.id, rule.name, reasons.sumOf { it.contribution }, reasons, selectedClass != null && classPriorities.isEmpty())
    }

    private fun parseAbilities(value: String?): List<Ability> = value.orEmpty().split(',').mapNotNull { token ->
        token.trim().takeIf { it.isNotEmpty() }?.let { runCatching { Ability.valueOf(it.uppercase()) }.getOrNull() }
    }.distinct()

    private fun inferredPrimaryAbilities(rule: RuleRecord): List<Ability> = when (rule.effects["spellcasting"]) {
        "arcane_int" -> listOf(Ability.INTELLIGENCE)
        "divine_wis" -> listOf(Ability.WISDOM)
        "spontaneous_cha" -> listOf(Ability.CHARISMA)
        else -> emptyList()
    }

    private fun classPriorityAbilities(rule: RuleRecord): Set<Ability> = (
        parseAbilities(rule.effects["fit.primaryAbilities"]) +
            parseAbilities(rule.effects["fit.secondaryAbilities"]) +
            inferredPrimaryAbilities(rule)
        ).toSet()

    private fun classAbilityReason(ability: Ability, score: Int, weight: Int, role: String): FitReason {
        val contribution = modifier(score) * weight
        val type = when {
            contribution > 0 -> FitReasonType.REINFORCES
            contribution < 0 -> FitReasonType.TRADEOFF
            else -> FitReasonType.MITIGATES
        }
        return FitReason(type, ability, contribution, "${abilityLabel(ability)} $score (${modifier(score).signed()}) est une caractéristique $role : ${contribution.signed()} au score de compatibilité.")
    }

    private fun raceAbilityReason(ability: Ability, score: Int, bonus: Int, classPriority: Boolean): FitReason {
        val modifierDelta = modifier(score + bonus) - modifier(score)
        val classContribution = when { classPriority && bonus > 0 -> 2; classPriority && bonus < 0 -> -2; else -> 0 }
        val contribution = modifierDelta * 4 + bonus + classContribution
        val type = when {
            bonus < 0 -> FitReasonType.TRADEOFF
            score < 12 -> FitReasonType.MITIGATES
            else -> FitReasonType.REINFORCES
        }
        val classNote = if (classPriority) " Cette caractéristique est prioritaire pour la classe choisie." else ""
        return FitReason(type, ability, contribution, "${abilityLabel(ability)} $score avec ${bonus.signed()} racial : modificateur ${modifier(score).signed()} à ${modifier(score + bonus).signed()}, contribution ${contribution.signed()}.$classNote")
    }

    private fun flexibleScore(score: Int, bonus: Int): Int = (modifier(score + bonus) - modifier(score)) * 4 + bonus

    private fun manualRecommendation(rule: RuleRecord, explanation: String) = FitRecommendation(
        rule.id, rule.name, 0, listOf(FitReason(FitReasonType.MANUAL_REVIEW, null, 0, explanation)), requiresManualReview = true,
    )

    private fun Int.signed(): String = if (this >= 0) "+$this" else toString()

    private fun abilityLabel(ability: Ability): String = when (ability) {
        Ability.STRENGTH -> "Force"
        Ability.DEXTERITY -> "Dextérité"
        Ability.CONSTITUTION -> "Constitution"
        Ability.INTELLIGENCE -> "Intelligence"
        Ability.WISDOM -> "Sagesse"
        Ability.CHARISMA -> "Charisme"
    }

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
        val firstLevelHp = sheet.firstHitDieRoll?.coerceIn(1, characterClass.hitDie) ?: characterClass.hitDie
        val maxHp = max(1, firstLevelHp + mod(Ability.CONSTITUTION) * sheet.level + sheet.hitPointGains.sum() + featHp)
        val castingAbility = when (characterClass.spellcasting) {
            "arcane_int" -> Ability.INTELLIGENCE
            "divine_wis" -> Ability.WISDOM
            "spontaneous_cha" -> Ability.CHARISMA
            else -> null
        }
        val classRule = rules.firstOrNull { it.id == sheet.classId }
        val classSkillIds = classRule?.effects?.get("classSkills").orEmpty().split(',').map(String::trim).filter(String::isNotBlank).toSet()
        val raceClassSkillIds = race?.rule?.effects?.get("raceClassSkills").orEmpty().split(',').map(String::trim).filter(String::isNotBlank).toSet()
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
                val isClassSkill = rank.skillId in classSkillIds || rank.skillId in raceClassSkillIds || rank.classSkill
                val racialBonus = race?.rule?.effects?.get("skill.${rank.skillId}.racialBonus")?.toIntOrNull()
                    ?: race?.rule?.effects?.get("skillBonus.${rank.skillId}")?.toIntOrNull()
                    ?: 0
                rank.skillId to (rank.ranks + (ability?.let(::mod) ?: 0) + (if (isClassSkill && rank.ranks > 0) 3 else 0) + racialBonus + rank.miscBonus + armorPenalty)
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
                spellLevelForClass(rule, classRule, sheet.featIds.toSet())?.let { it <= highestSpellLevel(classRule, next) } == true &&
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

    fun spellLevelForClass(rule: RuleRecord, classRule: RuleRecord?, selectedFeatIds: Set<String> = emptySet()): Int? {
        val clazz = classRule ?: return null
        rule.effects["class.${clazz.id}.level"]?.toIntOrNull()?.let { return it }
        val classSlug = clazz.name.asciiSlug()
        rule.effects["class.$classSlug.level"]?.toIntOrNull()?.let { return it }
        rule.effects["class.${clazz.id.removePrefix("class-")}.level"]?.toIntOrNull()?.let { return it }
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
        fallbackKeys.firstNotNullOfOrNull { rule.effects[it]?.toIntOrNull() }?.let { return it }
        val hasSpellProgression = clazz.effects.keys.any { it.startsWith("maxSpellLevel.") || it.startsWith("slots.") } || clazz.effects["spellLevelKey"] != null
        return if (hasSpellProgression && "feat-sahir-afiyun" in selectedFeatIds) rule.effects["spellList.sahir-afiyun.level"]?.toIntOrNull() else null
    }

    fun availableSpellIds(rules: List<RuleRecord>, classRule: RuleRecord?, characterLevel: Int? = null, selectedFeatIds: Set<String> = emptySet()): Set<String> =
        rules.asSequence()
            .filter { rule ->
                if (rule.category != RuleCategory.SPELL) false
                else spellLevelForClass(rule, classRule, selectedFeatIds)?.let { spellLevel ->
                    if (characterLevel == null) true else highestSpellLevel(classRule, characterLevel).let { maximum -> maximum >= 0 && spellLevel <= maximum }
                } == true
            }
            .map { it.id }
            .toSet()

    fun availableSpellIds(rules: List<RuleRecord>, classRule: RuleRecord?, sheet: CharacterSheet): Set<String> =
        availableSpellIds(rules, classRule, sheet.level, sheet.featIds.toSet())

    private fun highestSpellLevel(classRule: RuleRecord?, level: Int): Int =
        classRule?.effects?.get("maxSpellLevel.$level")?.toIntOrNull()
            ?: classRule?.effects?.keys?.mapNotNull { key -> key.removePrefix("slots.").takeIf { key.startsWith("slots.") }?.toIntOrNull() }?.maxOrNull()
            ?: -1

    private fun String.asciiSlug(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}
