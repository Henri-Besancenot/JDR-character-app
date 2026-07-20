package fr.pathfinder.companion.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import fr.pathfinder.companion.model.*
import fr.pathfinder.companion.rules.PathfinderRulesEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class PathfinderRepository(
    private val database: PathfinderDatabase,
    private val bundledRulePack: RulePackEnvelope = starterPack,
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = false; encodeDefaults = true }

    val characters: Flow<List<CharacterSheet>> = database.characterDao().observeAll().map { rows -> rows.mapNotNull(::decodeCharacter) }
    val activeRulePack: Flow<RulePackRef> = database.settingDao().observeValue(ACTIVE_PACK_KEY)
        .map { parsePersistedPackRef(it) ?: bundledRulePack.ref() }
        .distinctUntilChanged()
    val activeRulePackId: Flow<String> = activeRulePack.map { it.packId }.distinctUntilChanged()
    val creationDraft: Flow<CharacterCreationDraft?> = database.settingDao().observeValue(CREATION_DRAFT_KEY)
        .map { value -> value?.let { runCatching { json.decodeFromString<CharacterCreationDraft>(it) }.getOrNull() } }
        .distinctUntilChanged()
    val rules: Flow<List<RuleRecord>> = activeRulePack.flatMapLatest(::observeRules)

    fun observeRules(ref: RulePackRef): Flow<List<RuleRecord>> =
        database.ruleDao().observePack(ref.storageKey).map { rows -> rows.mapNotNull(::decodeRule) }

    suspend fun initialize() {
        val bundledRef = bundledRulePack.ref()
        if (database.ruleDao().count(bundledRef.storageKey) == 0) importRules(bundledRulePack)
        val current = database.settingDao().observeValue(ACTIVE_PACK_KEY).first()
        val currentRef = parsePersistedPackRef(current)
        if (shouldActivateBundledPack(currentRef, bundledRef)) {
            database.settingDao().put(SettingEntity(ACTIVE_PACK_KEY, bundledRef.storageKey))
        }
    }

    suspend fun getCharacter(id: String): CharacterSheet? = database.characterDao().get(id)?.let(::decodeCharacter)

    suspend fun saveCharacter(sheet: CharacterSheet) {
        val normalized = normalizePackRef(sheet)
        val firstCalculation = recalculate(normalized)
        val calculated = if (!firstCalculation.hpInitialized) firstCalculation.copy(combat = firstCalculation.combat.copy(currentHp = firstCalculation.derived.maxHp), hpInitialized = true) else firstCalculation
        database.characterDao().upsert(CharacterEntity(calculated.id, calculated.name, json.encodeToString(calculated), calculated.updatedAt))
    }

    suspend fun deleteCharacter(sheet: CharacterSheet) {
        database.characterDao().get(sheet.id)?.let { database.characterDao().delete(it) }
    }

    suspend fun saveCreationDraft(draft: CharacterCreationDraft) {
        database.settingDao().put(SettingEntity(CREATION_DRAFT_KEY, json.encodeToString(draft)))
    }

    suspend fun clearCreationDraft() {
        database.settingDao().delete(CREATION_DRAFT_KEY)
    }

    suspend fun recalculate(sheet: CharacterSheet): CharacterSheet {
        val normalized = normalizePackRef(sheet)
        val allRules = database.ruleDao().getPackOnce(normalized.rulePackRef().storageKey).mapNotNull(::decodeRule)
        val classRule = allRules.firstOrNull { it.id == normalized.classId } ?: return normalized
        val raceRule = allRules.firstOrNull { it.id == normalized.raceId }
        val clazz = classRule.toCharacterClass()
        val race = raceRule?.toRace()
        return PathfinderRulesEngine.calculate(normalized, clazz, race, allRules)
    }

    suspend fun importRules(pack: RulePackEnvelope) {
        RulePackContracts.validatePack(pack, json)
        val ref = pack.ref()
        database.ruleDao().upsertAll(pack.rules.map { RuleEntity("${ref.storageKey}:${it.id}", it.id, ref.storageKey, ref.packId, ref.packVersion, ref.contentSha256.lowercase(), it.category.name, it.name, it.description, json.encodeToString(it), it.source.url) })
    }

    suspend fun exportBundle(includeRules: Boolean = true): String {
        val characters = database.characterDao().getAllOnce().mapNotNull(::decodeCharacter)
        val normalizedCharacters = mutableListOf<CharacterSheet>()
        for (character in characters) normalizedCharacters += normalizePackRef(character)
        val active = activeRulePack.first()
        val refs = (normalizedCharacters.map { it.rulePackRef() } + active).distinct()
        val packs = mutableListOf<RulePackEnvelope>()
        if (includeRules) for (ref in refs) packs += requireNotNull(loadPack(ref)) { "Le pack ${ref.packId} référencé par une fiche est absent." }
        return json.encodeToString(BackupBundle(kind = "pathfinder_backup", characters = normalizedCharacters, rulePacks = packs, activeRulePack = active))
    }

    suspend fun previewImport(text: String): ImportPreview {
        val payload = withContext(Dispatchers.Default) { decodeImport(text) }
        validatePayload(payload)
        val existingIds = database.characterDao().getAllOnce().map { it.id }.toSet()
        return when (payload) {
            is ImportPayload.Backup -> ImportPreview(payload.bundle.kind, payload.bundle.characters.size, payload.bundle.rulePacks.sumOf { it.rules.size }, payload.bundle.characters.count { it.id in existingIds }, payload.bundle.activeRulePack?.packId ?: "inchangé")
            is ImportPayload.RulePack -> ImportPreview(payload.pack.kind, 0, payload.pack.rules.size, 0, payload.pack.packId, payload.pack.warnings)
        }
    }

    suspend fun confirmImport(text: String) {
        val payload = withContext(Dispatchers.Default) { decodeImport(text) }
        database.withTransaction {
            validatePayload(payload)
            when (payload) {
                is ImportPayload.Backup -> {
                    val existing = database.characterDao().getAllOnce().map { it.id }.toSet()
                    payload.bundle.rulePacks.forEach { importRules(it) }
                    payload.bundle.characters.forEach { sheet ->
                        val safe = if (sheet.id in existing) sheet.copy(id = UUID.randomUUID().toString(), name = "${sheet.name} (importé)") else sheet
                        val calculated = recalculate(safe)
                        database.characterDao().upsert(CharacterEntity(calculated.id, calculated.name, json.encodeToString(calculated), calculated.updatedAt))
                    }
                    payload.bundle.activeRulePack?.let { database.settingDao().put(SettingEntity(ACTIVE_PACK_KEY, it.storageKey)) }
                }
                is ImportPayload.RulePack -> {
                    importRules(payload.pack)
                    database.settingDao().put(SettingEntity(ACTIVE_PACK_KEY, payload.pack.ref().storageKey))
                }
            }
        }
    }

    private fun decodeImport(text: String): ImportPayload {
        require(text.length in 2..20_000_000) { "Le fichier est vide ou dépasse la limite de 20 Mo." }
        val root = json.parseToJsonElement(text).jsonObject
        val kind = root["kind"]?.jsonPrimitive?.content ?: error("Type de document JSON manquant.")
        return when (kind) {
            "pathfinder_backup" -> {
                val bundle = json.decodeFromString<BackupBundle>(text)
                require(bundle.formatVersion == 2 && (bundle.characters.isNotEmpty() || bundle.rulePacks.isNotEmpty())) { "Sauvegarde vide ou version non prise en charge." }
                require(bundle.rulePacks.map { it.ref() }.distinct().size == bundle.rulePacks.size) { "La sauvegarde contient deux fois le même pack." }
                bundle.rulePacks.forEach { RulePackContracts.validatePack(it, json) }
                ImportPayload.Backup(bundle)
            }
            "pathfinder_rule_pack" -> {
                val pack = json.decodeFromString<RulePackEnvelope>(text)
                RulePackContracts.validatePack(pack, json)
                ImportPayload.RulePack(pack)
            }
            else -> error("Type de document non pris en charge : $kind")
        }
    }

    private suspend fun validatePayload(payload: ImportPayload) {
        val bundle = (payload as? ImportPayload.Backup)?.bundle ?: return
        val bundled = bundle.rulePacks.associateBy { it.ref() }
        for (sheet in bundle.characters) {
            val ref = sheet.rulePackRef()
            RulePackContracts.validateRef(ref)
            val pack = bundled[ref] ?: loadPack(ref) ?: error("Le pack ${ref.packId} v${ref.packVersion} requis par ${sheet.name} est absent.")
            RulePackContracts.validateCharacter(sheet, pack.rules, ref)
        }
        bundle.activeRulePack?.let { ref ->
            RulePackContracts.validateRef(ref)
            if (!bundled.containsKey(ref)) require(loadPack(ref) != null) { "Le pack actif annoncé est absent." }
        }
    }

    private suspend fun loadPack(ref: RulePackRef): RulePackEnvelope? {
        val rows = database.ruleDao().getPackOnce(ref.storageKey)
        if (rows.isEmpty()) return null
        val rules = rows.mapNotNull(::decodeRule)
        val pack = RulePackEnvelope("pathfinder_rule_pack", packId = ref.packId, packVersion = ref.packVersion, generatedAt = 0, rules = rules, contentSha256 = ref.contentSha256)
        RulePackContracts.validatePack(pack, json)
        return pack
    }

    private suspend fun normalizePackRef(sheet: CharacterSheet): CharacterSheet {
        if (sheet.rulePackSha256.isNotBlank()) return sheet
        val active = activeRulePack.first()
        require(sheet.rulePackId == active.packId) { "La fiche ne contient pas une identité de pack complète." }
        return sheet.copy(rulePackVersion = active.packVersion, rulePackSha256 = active.contentSha256)
    }

    private fun decodeCharacter(row: CharacterEntity): CharacterSheet? = runCatching { json.decodeFromString<CharacterSheet>(row.payloadJson) }.getOrNull()
    private fun decodeRule(row: RuleEntity): RuleRecord? = runCatching { json.decodeFromString<RuleRecord>(row.payloadJson) }.getOrNull()

    companion object {
        const val STARTER_PACK = "pathfinder-fr-starter"
        private const val ACTIVE_PACK_KEY = "active_rule_pack"
        private const val CREATION_DRAFT_KEY = "character_creation_draft"
        private val contractJson = Json { prettyPrint = true; ignoreUnknownKeys = false; encodeDefaults = true }
        val starterPack: RulePackEnvelope by lazy {
            val digest = RulePackContracts.digest(StarterRules.all, contractJson)
            RulePackEnvelope("pathfinder_rule_pack", packId = STARTER_PACK, packVersion = 1, generatedAt = 0, rules = StarterRules.all, contentSha256 = digest)
        }
        fun create(context: Context): PathfinderRepository {
            val bundled = runCatching {
                context.assets.open("pathfinder-fr-complete.json").bufferedReader().use { reader ->
                    contractJson.decodeFromString<RulePackEnvelope>(reader.readText()).also { RulePackContracts.validatePack(it, contractJson) }
                }
            }.getOrElse { starterPack }
            return PathfinderRepository(
                Room.databaseBuilder(context, PathfinderDatabase::class.java, "pathfinder-companion.db").build(),
                bundled,
            )
        }
    }

    private sealed interface ImportPayload {
        data class Backup(val bundle: BackupBundle) : ImportPayload
        data class RulePack(val pack: RulePackEnvelope) : ImportPayload
    }
}

internal fun shouldActivateBundledPack(current: RulePackRef?, bundled: RulePackRef): Boolean =
    current != bundled && (current == null || current.packId == PathfinderRepository.STARTER_PACK || current.packId == bundled.packId)

internal fun parsePersistedPackRef(value: String?): RulePackRef? =
    value?.let { runCatching { parsePackKey(it) }.getOrNull() }

private fun parsePackKey(value: String): RulePackRef {
    val at = value.lastIndexOf('@')
    val colon = value.lastIndexOf(':')
    require(at in 1 until colon) { "Identité de pack persistée invalide." }
    return RulePackRef(value.substring(0, at), value.substring(at + 1, colon).toInt(), value.substring(colon + 1)).also(RulePackContracts::validateRef)
}

fun RuleRecord.toRace(): Race {
    val bonuses = Ability.entries.mapNotNull { ability -> effects["ability.${ability.name}"]?.toIntOrNull()?.let { ability to it } }.toMap()
    return Race(this, bonuses, effects["speed"]?.toIntOrNull() ?: 9)
}

fun RuleRecord.toCharacterClass(): CharacterClass = CharacterClass(
    rule = this,
    hitDie = effects["hitDie"]?.toIntOrNull() ?: 8,
    skillPoints = effects["skillPoints"]?.toIntOrNull() ?: 2,
    babProgression = effects["bab"] ?: "three_quarter",
    goodSaves = effects["goodSaves"]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
    spellcasting = effects["spellcasting"],
)

private fun source(path: String) = RuleSource(url = "https://www.pathfinder-fr.org/Wiki/${path.replace(" ", "%20")}")

object StarterRules {
    val all: List<RuleRecord> = listOf(
        RuleRecord("race-human", RuleCategory.RACE, "Humain", "Race polyvalente : un don supplémentaire au niveau 1 et des compétences adaptables.", effects = mapOf("speed" to "9", "fit.flexibleAbilityBonus" to "2", "creation.bonusFeatChoices" to "1"), source = source("Pathfinder-RPG.Humains.ashx")),
        RuleRecord("race-elf", RuleCategory.RACE, "Elfe", "Peuple agile doté d'une affinité avec la magie.", effects = mapOf("ability.DEXTERITY" to "2", "ability.INTELLIGENCE" to "2", "ability.CONSTITUTION" to "-2", "speed" to "9"), source = source("Pathfinder-RPG.Elfes.ashx")),
        RuleRecord("race-dwarf", RuleCategory.RACE, "Nain", "Peuple robuste résistant au poison et à la magie.", effects = mapOf("ability.CONSTITUTION" to "2", "ability.WISDOM" to "2", "ability.CHARISMA" to "-2", "speed" to "6"), source = source("Pathfinder-RPG.Nains.ashx")),

        RuleRecord("class-fighter", RuleCategory.CLASS, "Guerrier", "Combattant martial maîtrisant armes, armures et dons de combat.", effects = mapOf("hitDie" to "10", "skillPoints" to "2", "bab" to "full", "goodSaves" to "fortitude", "fit.primaryAbilities" to "STRENGTH", "fit.secondaryAbilities" to "CONSTITUTION,DEXTERITY", "classSkills" to "skill-climb,skill-intimidate"), source = source("Pathfinder-RPG.guerrier.ashx")),
        RuleRecord("class-wizard", RuleCategory.CLASS, "Magicien", "Lanceur de sorts profanes préparés fondés sur l'Intelligence.", effects = mapOf("hitDie" to "6", "skillPoints" to "2", "bab" to "half", "goodSaves" to "will", "spellcasting" to "arcane_int", "spellLevelKey" to "wizardLevel", "slots.0" to "3", "slots.1" to "1", "fit.primaryAbilities" to "INTELLIGENCE", "fit.secondaryAbilities" to "DEXTERITY,CONSTITUTION", "classSkills" to "skill-spellcraft,skill-knowledge-arcana", "creation.spellChoices" to "2"), source = source("Pathfinder-RPG.magicien.ashx")),
        RuleRecord("class-cleric", RuleCategory.CLASS, "Prêtre", "Lanceur de sorts divins préparés et serviteur d'une divinité.", effects = mapOf("hitDie" to "8", "skillPoints" to "2", "bab" to "three_quarter", "goodSaves" to "fortitude,will", "spellcasting" to "divine_wis", "spellLevelKey" to "clericLevel", "slots.0" to "3", "slots.1" to "1", "fit.primaryAbilities" to "WISDOM", "fit.secondaryAbilities" to "CONSTITUTION,STRENGTH", "classSkills" to "skill-spellcraft,skill-knowledge-religion", "creation.spellChoices" to "2"), source = source("Pathfinder-RPG.prêtre.ashx")),
        RuleRecord("class-alchemist", RuleCategory.CLASS, "Alchimiste", "Expert des extraits, bombes et mutagènes.", effects = mapOf("hitDie" to "8", "skillPoints" to "4", "bab" to "three_quarter", "goodSaves" to "fortitude,reflex", "spellcasting" to "arcane_int", "spellLevelKey" to "alchemistLevel", "slots.0" to "0", "slots.1" to "1", "fit.primaryAbilities" to "INTELLIGENCE", "fit.secondaryAbilities" to "DEXTERITY,CONSTITUTION", "classSkills" to "skill-perception,skill-spellcraft,skill-knowledge-arcana", "creation.spellChoices" to "1"), source = source("Pathfinder-RPG.alchimiste.ashx")),

        RuleRecord("progress-fighter-2", RuleCategory.CLASS_PROGRESSION, "Don de combat", "Au niveau 2, le guerrier reçoit un don de combat supplémentaire.", effects = mapOf("classId" to "class-fighter", "level" to "2", "featChoices" to "1"), source = source("Pathfinder-RPG.guerrier.ashx")),
        RuleRecord("progress-wizard-2", RuleCategory.CLASS_PROGRESSION, "École de magie", "Au niveau 2, le magicien ajoute deux nouveaux sorts à son grimoire et améliore ses pouvoirs d'école.", effects = mapOf("classId" to "class-wizard", "level" to "2", "spellChoices" to "2"), source = source("Pathfinder-RPG.magicien.ashx")),
        RuleRecord("archetype-example", RuleCategory.ARCHETYPE, "Archétypes", "Les archétypes remplacent certaines aptitudes de classe. Importez un pack complet pour les options détaillées.", source = source("Pathfinder-RPG.Archétypes.ashx")),

        RuleRecord("skill-perception", RuleCategory.SKILL, "Perception", "Repérer les détails, créatures et pièges. Caractéristique associée : Sagesse.", effects = mapOf("ability" to "WISDOM"), source = source("Pathfinder-RPG.Perception.ashx")),
        RuleRecord("skill-acrobatics", RuleCategory.SKILL, "Acrobaties", "Conserver l'équilibre, sauter et se déplacer avec agilité.", effects = mapOf("ability" to "DEXTERITY"), source = source("Pathfinder-RPG.Acrobaties.ashx")),
        RuleRecord("skill-spellcraft", RuleCategory.SKILL, "Art de la magie", "Identifier les sorts et objets magiques. Formation nécessaire pour certains usages.", effects = mapOf("ability" to "INTELLIGENCE", "trainedOnly" to "true"), source = source("Pathfinder-RPG.Art de la magie.ashx")),
        RuleRecord("skill-climb", RuleCategory.SKILL, "Escalade", "Grimper sur des surfaces difficiles. Caractéristique associée : Force.", effects = mapOf("ability" to "STRENGTH"), source = source("Pathfinder-RPG.Escalade.ashx")),
        RuleRecord("skill-intimidate", RuleCategory.SKILL, "Intimidation", "Influencer une créature par la menace. Caractéristique associée : Charisme.", effects = mapOf("ability" to "CHARISMA"), source = source("Pathfinder-RPG.Intimidation.ashx")),
        RuleRecord("skill-knowledge-arcana", RuleCategory.SKILL, "Connaissances (mystères)", "Connaissances sur la magie et les créatures arcaniques.", effects = mapOf("ability" to "INTELLIGENCE", "trainedOnly" to "true"), source = source("Pathfinder-RPG.Connaissances.ashx")),
        RuleRecord("skill-knowledge-religion", RuleCategory.SKILL, "Connaissances (religion)", "Connaissances sur les divinités, morts-vivants et traditions religieuses.", effects = mapOf("ability" to "INTELLIGENCE", "trainedOnly" to "true"), source = source("Pathfinder-RPG.Connaissances.ashx")),

        RuleRecord("feat-toughness", RuleCategory.FEAT, "Robustesse", "Le personnage gagne des points de vie supplémentaires.", effects = mapOf("hp" to "3"), source = source("Pathfinder-RPG.Robustesse.ashx")),
        RuleRecord("feat-power-attack", RuleCategory.FEAT, "Attaque en puissance", "Échange une partie du bonus d'attaque contre des dégâts supplémentaires.", prerequisites = listOf(Prerequisite("ability", "STRENGTH", ">=", "13", "Force 13")), source = source("Pathfinder-RPG.Attaque en puissance.ashx")),
        RuleRecord("feat-dodge", RuleCategory.FEAT, "Esquive", "Confère un bonus d'esquive à la classe d'armure.", prerequisites = listOf(Prerequisite("ability", "DEXTERITY", ">=", "13", "Dextérité 13")), effects = mapOf("ac" to "1"), source = source("Pathfinder-RPG.Esquive.ashx")),
        RuleRecord("feat-combat-casting", RuleCategory.FEAT, "Incantation combattive", "Bonus aux tests de concentration pour lancer sur la défensive.", source = source("Pathfinder-RPG.Incantation combattive.ashx")),

        RuleRecord("spell-magic-missile", RuleCategory.SPELL, "Projectile magique", "Des projectiles d'énergie frappent automatiquement leurs cibles.", effects = mapOf("wizardLevel" to "1", "school" to "Évocation"), source = source("Pathfinder-RPG.Projectile magique.ashx")),
        RuleRecord("spell-shield", RuleCategory.SPELL, "Bouclier", "Un disque de force confère un bonus de bouclier à la CA.", effects = mapOf("wizardLevel" to "1", "ac" to "4", "duration" to "1 minute/niveau"), source = source("Pathfinder-RPG.Bouclier.ashx")),
        RuleRecord("spell-bless", RuleCategory.SPELL, "Bénédiction", "Les alliés gagnent un bonus de moral aux attaques et contre la peur.", effects = mapOf("clericLevel" to "1", "attack" to "1"), source = source("Pathfinder-RPG.Bénédiction.ashx")),
        RuleRecord("spell-cure-light", RuleCategory.SPELL, "Soins légers", "Canalise l'énergie positive pour soigner une créature.", effects = mapOf("clericLevel" to "1", "alchemistLevel" to "1"), source = source("Pathfinder-RPG.Soins légers.ashx")),
        RuleRecord("spell-list-wizard", RuleCategory.SPELL_LIST, "Sorts de magicien", "Liste des sorts disponibles pour le magicien.", relatedRuleIds = listOf("spell-magic-missile", "spell-shield"), effects = mapOf("classId" to "class-wizard"), source = source("Pathfinder-RPG.Liste des sorts de magicien.ashx")),
        RuleRecord("spell-list-cleric", RuleCategory.SPELL_LIST, "Sorts de prêtre", "Liste des sorts disponibles pour le prêtre.", relatedRuleIds = listOf("spell-bless", "spell-cure-light"), effects = mapOf("classId" to "class-cleric"), source = source("Pathfinder-RPG.Liste des sorts de prêtre.ashx")),

        RuleRecord("weapon-longsword", RuleCategory.WEAPON, "Épée longue", "Arme de guerre de corps à corps infligeant 1d8 points de dégâts.", effects = mapOf("damage" to "1d8", "weight" to "2", "priceGp" to "15"), source = source("Pathfinder-RPG.Armes.ashx")),
        RuleRecord("armor-chain-shirt", RuleCategory.ARMOR, "Chemise de mailles", "Armure légère : bonus d'armure +4, bonus de Dextérité maximal +4.", effects = mapOf("armorBonus" to "4", "maxDex" to "4", "penalty" to "-2", "spellFailure" to "20"), source = source("Pathfinder-RPG.Armures.ashx")),
        RuleRecord("equipment-rope", RuleCategory.EQUIPMENT, "Corde en chanvre", "Corde d'aventurier de 15 mètres.", effects = mapOf("weight" to "5", "priceGp" to "1"), source = source("Pathfinder-RPG.Équipement.ashx")),
        RuleRecord("equipment-potion", RuleCategory.EQUIPMENT, "Potion de soins légers", "Consommable qui reproduit le sort soins légers.", effects = mapOf("consumable" to "true", "priceGp" to "50"), relatedRuleIds = listOf("spell-cure-light"), source = source("Pathfinder-RPG.Potions.ashx")),
        RuleRecord("equipment-arrows", RuleCategory.EQUIPMENT, "Flèches", "Lot de munitions pour les arcs, suivi comme consommable.", effects = mapOf("consumable" to "true", "priceGp" to "1", "weight" to "1.5"), source = source("Pathfinder-RPG.Armes.ashx")),

        RuleRecord("condition-prone", RuleCategory.CONDITION, "À terre", "Le personnage subit des modificateurs aux attaques et à la CA contre certaines attaques.", source = source("Pathfinder-RPG.États préjudiciables.ashx")),
        RuleRecord("condition-frightened", RuleCategory.CONDITION, "Effrayé", "Le personnage fuit la source de sa peur et subit les effets de la peur.", source = source("Pathfinder-RPG.États préjudiciables.ashx")),
        RuleRecord("combat-actions", RuleCategory.COMBAT, "Actions de combat", "Rappels sur les actions simples, de mouvement, complexes, rapides, immédiates et libres.", source = source("Pathfinder-RPG.Combat.ashx")),
        RuleRecord("level-up-core", RuleCategory.LEVEL_UP, "Progression en niveau", "À chaque niveau, appliquez la progression de classe, les points de vie, compétences, dons et augmentations de caractéristiques applicables.", source = source("Pathfinder-RPG.Création d'un personnage.ashx")),
    )
}
