package fr.pathfinder.companion.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class RuleCategory { RACE, CLASS, CLASS_PROGRESSION, ARCHETYPE, SKILL, FEAT, SPELL, SPELL_LIST, EQUIPMENT, WEAPON, ARMOR, ABILITY, CONDITION, COMBAT, LEVEL_UP }

@Serializable
enum class Ability { STRENGTH, DEXTERITY, CONSTITUTION, INTELLIGENCE, WISDOM, CHARISMA }

@Serializable
data class Prerequisite(val type: String, val key: String, val operator: String = ">=", val value: String, val explanation: String = "")

@Serializable
data class RuleSource(val name: String = "Pathfinder-Fr", val url: String)

@Serializable
data class RuleRecord(
    val id: String,
    val category: RuleCategory,
    val name: String,
    val description: String,
    val prerequisites: List<Prerequisite> = emptyList(),
    val effects: Map<String, String> = emptyMap(),
    val relatedRuleIds: List<String> = emptyList(),
    val source: RuleSource,
)

@Serializable
data class RulePackRef(
    val packId: String,
    val packVersion: Int,
    val contentSha256: String,
) {
    val storageKey: String get() = "$packId@$packVersion:${contentSha256.lowercase()}"
}

@Serializable
data class Race(val rule: RuleRecord, val abilityBonuses: Map<Ability, Int> = emptyMap(), val speed: Int = 9)

@Serializable
data class CharacterClass(val rule: RuleRecord, val hitDie: Int, val skillPoints: Int, val babProgression: String, val goodSaves: List<String>, val spellcasting: String? = null)

@Serializable
data class ClassProgression(val classId: String, val level: Int, val baseAttackBonus: Int, val fortitude: Int, val reflex: Int, val will: Int, val abilities: List<String> = emptyList(), val spellSlots: Map<Int, Int> = emptyMap())

@Serializable
data class Archetype(val rule: RuleRecord, val classId: String, val replaces: List<String> = emptyList())

@Serializable
data class AbilityScore(val ability: Ability, val base: Int = 10, val racial: Int = 0, val enhancement: Int = 0, val temporary: Int = 0) {
    val total: Int get() = base + racial + enhancement + temporary
    val modifier: Int get() = Math.floorDiv(total - 10, 2)
}

@Serializable
data class Skill(val rule: RuleRecord, val ability: Ability, val trainedOnly: Boolean = false)

@Serializable
data class SkillRank(val skillId: String, val ranks: Int = 0, val classSkill: Boolean = false, val miscBonus: Int = 0)

@Serializable data class Feat(val rule: RuleRecord)
@Serializable data class Spell(val rule: RuleRecord, val levelByClass: Map<String, Int> = emptyMap(), val school: String = "", val duration: String = "")
@Serializable data class SpellList(val classId: String, val spellIdsByLevel: Map<Int, List<String>> = emptyMap())

@Serializable
data class Item(val id: String = UUID.randomUUID().toString(), val ruleId: String? = null, val name: String, val quantity: Int = 1, val weight: Double = 0.0, val valueGp: Double = 0.0, val equipped: Boolean = false, val consumable: Boolean = false, val remaining: Int = quantity, val notes: String = "")

@Serializable data class Weapon(val item: Item, val damage: String, val attackBonus: Int = 0, val damageBonus: Int = 0, val ammunition: Int? = null)
@Serializable data class Armor(val item: Item, val armorBonus: Int, val maxDexBonus: Int? = null, val armorCheckPenalty: Int = 0, val spellFailurePercent: Int = 0)

@Serializable
data class AbilityResource(val id: String, val name: String, val sourceRuleId: String? = null, val maximumUses: Int? = null, val used: Int = 0, val reminder: String = "")

@Serializable data class Condition(val ruleId: String, val name: String, val description: String = "")
@Serializable data class ActiveEffect(val id: String = UUID.randomUUID().toString(), val name: String, val sourceRuleId: String? = null, val roundsRemaining: Int? = null, val modifiers: Map<String, Int> = emptyMap())
@Serializable data class CombatReminder(val id: String = UUID.randomUUID().toString(), val timing: String, val text: String, val sourceRuleId: String? = null, val acknowledged: Boolean = false)
@Serializable data class LevelUpChoice(val id: String, val type: String, val title: String, val description: String, val ruleIds: List<String> = emptyList(), val required: Boolean = true)

@Serializable
data class CombatState(
    val active: Boolean = false,
    val round: Int = 0,
    val currentHp: Int = 0,
    val temporaryHp: Int = 0,
    val conditions: List<Condition> = emptyList(),
    val effects: List<ActiveEffect> = emptyList(),
    val reminders: List<CombatReminder> = emptyList(),
)

@Serializable
data class DerivedStats(
    val maxHp: Int = 1,
    val armorClass: Int = 10,
    val initiative: Int = 0,
    val baseAttackBonus: Int = 0,
    val fortitude: Int = 0,
    val reflex: Int = 0,
    val will: Int = 0,
    val meleeAttack: Int = 0,
    val rangedAttack: Int = 0,
    val spellDc: Int? = null,
    val casterLevel: Int? = null,
    val speedMeters: Int = 9,
    val armorCheckPenalty: Int = 0,
    val spellFailurePercent: Int = 0,
    val skillBonuses: Map<String, Int> = emptyMap(),
    val weaponAttacks: Map<String, String> = emptyMap(),
    val unresolvedCalculations: List<String> = emptyList(),
)

@Serializable
data class CharacterSheet(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val raceId: String,
    val classId: String,
    val rulePackId: String = "pathfinder-fr-starter",
    val rulePackVersion: Int = 1,
    val rulePackSha256: String = "",
    val archetypeId: String? = null,
    val level: Int = 1,
    val experiencePoints: Int = 0,
    val abilityScores: List<AbilityScore> = Ability.entries.map { AbilityScore(it) },
    val skillRanks: List<SkillRank> = emptyList(),
    val featIds: List<String> = emptyList(),
    val knownSpellIds: List<String> = emptyList(),
    val preparedSpellIds: List<String> = emptyList(),
    val spellSlotsUsed: Map<Int, Int> = emptyMap(),
    val inventory: List<Item> = emptyList(),
    val weapons: List<Weapon> = emptyList(),
    val armor: List<Armor> = emptyList(),
    val classAbilities: List<AbilityResource> = emptyList(),
    val racialAbilities: List<AbilityResource> = emptyList(),
    val gold: Double = 0.0,
    val notes: String = "",
    val notesByCategory: Map<String, String> = emptyMap(),
    val derived: DerivedStats = DerivedStats(),
    val combat: CombatState = CombatState(),
    val levelUpHistory: List<String> = emptyList(),
    val firstHitDieRoll: Int? = null,
    val hitPointGains: List<Int> = emptyList(),
    val hpInitialized: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

fun CharacterSheet.rulePackRef(): RulePackRef = RulePackRef(rulePackId, rulePackVersion, rulePackSha256)

@Serializable
data class CharacterCreationDraft(
    val step: Int = 0,
    val name: String = "",
    val raceId: String = "",
    val classId: String = "",
    val archetypeId: String? = null,
    val abilityScores: Map<Ability, Int> = Ability.entries.associateWith { 10 },
    val abilityScoresRolled: Boolean = abilityScores.values.any { it != 10 },
    val skillIds: List<String> = emptyList(),
    val featIds: List<String> = emptyList(),
    val spellIds: List<String> = emptyList(),
    val otherChoiceIds: List<String> = emptyList(),
    val equipmentRuleIds: List<String> = emptyList(),
    val firstHitDieRoll: Int? = null,
)

@Serializable
data class BackupBundle(
    val kind: String,
    val formatVersion: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val characters: List<CharacterSheet>,
    val rulePacks: List<RulePackEnvelope> = emptyList(),
    val activeRulePack: RulePackRef? = null,
)

@Serializable
data class RulePackEnvelope(val kind: String, val formatVersion: Int = 1, val packId: String, val packVersion: Int, val generatedAt: Long, val rules: List<RuleRecord>, val contentSha256: String, val warnings: List<String> = emptyList())

fun RulePackEnvelope.ref(): RulePackRef = RulePackRef(packId, packVersion, contentSha256)

data class ImportPreview(val kind: String, val characterCount: Int, val ruleCount: Int, val characterCollisions: Int, val rulePackId: String, val warnings: List<String> = emptyList())
