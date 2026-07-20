package fr.pathfinder.companion.data

import fr.pathfinder.companion.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URI
import java.security.MessageDigest

object RulePackContracts {
    private val digestJson = Json { encodeDefaults = true }
    private val safeId = Regex("[A-Za-z0-9][A-Za-z0-9._:-]{0,199}")
    private val safePackId = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,119}")
    private val sha256 = Regex("[0-9a-fA-F]{64}")
    private val referenceCategories = mapOf(
        "feat" to setOf(RuleCategory.FEAT),
        "race" to setOf(RuleCategory.RACE),
        "class" to setOf(RuleCategory.CLASS),
        "skill" to setOf(RuleCategory.SKILL),
    )

    fun digest(rules: List<RuleRecord>, json: Json): String =
        MessageDigest.getInstance("SHA-256").digest(digestJson.encodeToString(rules).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun validatePack(pack: RulePackEnvelope, json: Json) {
        require(pack.kind == "pathfinder_rule_pack" && pack.formatVersion == 1) { "Type ou version de pack non pris en charge." }
        validateRef(pack.ref())
        require(pack.rules.isNotEmpty()) { "Le pack de règles est vide." }
        require(digest(pack.rules, json).equals(pack.contentSha256, true)) { "L'intégrité SHA-256 du pack est invalide." }
        validateRules(pack.rules)
    }

    fun validateRef(ref: RulePackRef) {
        require(safePackId.matches(ref.packId) && ref.packVersion > 0 && sha256.matches(ref.contentSha256)) { "Identité de pack invalide." }
    }

    fun validateRules(records: List<RuleRecord>) {
        require(records.size <= 100_000) { "Le pack contient trop de règles." }
        require(records.map { it.id }.distinct().size == records.size) { "Le pack contient des identifiants de règles en double." }
        val byId = records.associateBy { it.id }
        records.forEach { rule ->
            val uri = runCatching { URI(rule.source.url) }.getOrNull()
            require(safeId.matches(rule.id) && rule.name.isNotBlank() && rule.description.length <= 60_000 && uri?.scheme == "https" && uri.host?.lowercase() in setOf("pathfinder-fr.org", "www.pathfinder-fr.org")) {
                "La règle ${rule.id} est invalide ou ne référence pas Pathfinder-Fr en HTTPS."
            }
            rule.relatedRuleIds.forEach { related -> require(byId.containsKey(related)) { "Relation manquante : ${rule.id} -> $related." } }
            rule.prerequisites.forEach { prerequisite ->
                referenceCategories[prerequisite.type]?.let { allowed ->
                    require(byId[prerequisite.key]?.category in allowed) { "Prérequis ${rule.id} -> ${prerequisite.key} absent ou de mauvaise catégorie." }
                }
                if (prerequisite.type == "ability") require(runCatching { Ability.valueOf(prerequisite.key) }.isSuccess) { "Caractéristique de prérequis invalide pour ${rule.id}." }
                if (prerequisite.type in setOf("level", "bab", "skill", "ability")) require(prerequisite.value.toIntOrNull() != null) { "Seuil de prérequis invalide pour ${rule.id}." }
            }
            rule.effects["classId"]?.let { classId -> require(byId[classId]?.category == RuleCategory.CLASS) { "Classe liée manquante pour ${rule.id}." } }
            if (rule.category == RuleCategory.SPELL_LIST) rule.relatedRuleIds.forEach { require(byId[it]?.category == RuleCategory.SPELL) { "Une liste de sorts référence autre chose qu'un sort : $it." } }
        }
    }

    fun validateCharacter(sheet: CharacterSheet, rules: List<RuleRecord>, expectedRef: RulePackRef) {
        require(sheet.rulePackRef() == expectedRef) { "Le personnage ${sheet.name} ne référence pas le pack annoncé." }
        require(safeId.matches(sheet.id)) { "Identifiant de personnage non sûr pour la navigation." }
        val byId = rules.associateBy { it.id }
        fun requireCategory(id: String, categories: Set<RuleCategory>, label: String) = require(byId[id]?.category in categories) { "$label '$id' absent ou de mauvaise catégorie pour ${sheet.name}." }
        requireCategory(sheet.raceId, setOf(RuleCategory.RACE), "Race")
        requireCategory(sheet.classId, setOf(RuleCategory.CLASS), "Classe")
        sheet.archetypeId?.let { requireCategory(it, setOf(RuleCategory.ARCHETYPE), "Archétype") }
        sheet.skillRanks.forEach { requireCategory(it.skillId, setOf(RuleCategory.SKILL), "Compétence") }
        sheet.featIds.forEach { requireCategory(it, setOf(RuleCategory.FEAT), "Don") }
        (sheet.knownSpellIds + sheet.preparedSpellIds).forEach { requireCategory(it, setOf(RuleCategory.SPELL), "Sort") }
        sheet.inventory.mapNotNull { it.ruleId }.forEach { requireCategory(it, setOf(RuleCategory.EQUIPMENT, RuleCategory.WEAPON, RuleCategory.ARMOR), "Objet") }
        sheet.combat.conditions.forEach { requireCategory(it.ruleId, setOf(RuleCategory.CONDITION), "État") }
        (sheet.classAbilities + sheet.racialAbilities).mapNotNull { it.sourceRuleId }.forEach { require(byId.containsKey(it)) { "Aptitude source '$it' absente." } }
    }
}
