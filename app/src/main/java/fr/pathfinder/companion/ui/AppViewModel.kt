package fr.pathfinder.companion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import fr.pathfinder.companion.data.PathfinderRepository
import fr.pathfinder.companion.model.*
import fr.pathfinder.companion.rules.PathfinderRulesEngine
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch

internal fun resolvedClassSkillIds(classRule: RuleRecord?, archetypeRule: RuleRecord?): Set<String> {
    fun RuleRecord?.skillIds(key: String) = this?.effects?.get(key).orEmpty()
        .split(',').map(String::trim).filter(String::isNotEmpty).toSet()
    return (classRule.skillIds("classSkills") + archetypeRule.skillIds("classSkillAdds")) -
        archetypeRule.skillIds("classSkillRemoves")
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(private val repository: PathfinderRepository) : ViewModel() {
    val characters = repository.characters.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeRules = repository.rules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeRulePack = repository.activeRulePack.stateIn(viewModelScope, SharingStarted.Eagerly, PathfinderRepository.starterPack.ref())
    val activeRulePackId = activeRulePack.map { it.packId }.stateIn(viewModelScope, SharingStarted.Eagerly, PathfinderRepository.STARTER_PACK)
    val creationDraft = repository.creationDraft.map { CreationDraftState(loaded = true, draft = it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CreationDraftState())
    private val selectedId = MutableStateFlow<String?>(null)
    val selectedCharacter = combine(characters, selectedId) { items, id -> id?.let { selected -> items.firstOrNull { it.id == selected } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val rules = combine(selectedCharacter, activeRulePack) { character, active ->
        character?.takeIf { it.rulePackSha256.isNotBlank() }?.rulePackRef() ?: active
    }.distinctUntilChanged().flatMapLatest(repository::observeRules)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val message = MutableStateFlow<String?>(null)
    val pendingImport = MutableStateFlow<PendingImport?>(null)
    private val levelUpsInFlight = mutableSetOf<String>()
    private val completedLevelUps = mutableSetOf<String>()

    init { viewModelScope.launch { repository.initialize() } }

    fun selectCharacter(id: String) { selectedId.value = id }
    fun clearMessage() { message.value = null }

    fun createCharacter(name: String, raceId: String, classId: String, archetypeId: String?, scores: Map<Ability, Int>, abilityScoresRolled: Boolean, skillIds: List<String>, featIds: List<String>, spellIds: List<String>, otherChoiceIds: List<String>, equipment: List<RuleRecord>, firstHitDieRoll: Int, onCreated: (String) -> Unit) = viewModelScope.launch {
        if (name.isBlank() || raceId.isBlank() || classId.isBlank() || !abilityScoresRolled) {
            message.value = "Le nom, la race, la classe et le lancer des caractéristiques sont obligatoires."
            return@launch
        }
        val hitDie = activeRules.value.firstOrNull { it.id == classId && it.category == RuleCategory.CLASS }
            ?.effects?.get("hitDie")?.toIntOrNull()?.coerceAtLeast(1) ?: 8
        val classRule = activeRules.value.firstOrNull { it.id == classId && it.category == RuleCategory.CLASS }
        val archetypeRule = archetypeId?.let { id -> activeRules.value.firstOrNull { it.id == id && it.category == RuleCategory.ARCHETYPE && it.effects["classId"] == classId } }
        val classSkillIds = resolvedClassSkillIds(classRule, archetypeRule)
        if (firstHitDieRoll !in 1..hitDie) {
            message.value = "Le dé de vie initial doit être compris entre 1 et $hitDie."
            return@launch
        }
        val selectionSheet = CharacterSheet(
            name = name.trim(), raceId = raceId, classId = classId, archetypeId = archetypeId,
            abilityScores = Ability.entries.map { AbilityScore(it, scores[it] ?: 10) }, featIds = featIds,
        )
        val creationErrors = PathfinderRulesEngine.validateCreationSelections(selectionSheet, activeRules.value, featIds, spellIds, otherChoiceIds)
        if (creationErrors.isNotEmpty()) {
            message.value = creationErrors.joinToString(" ")
            return@launch
        }
        val creationRequirements = PathfinderRulesEngine.creationRequirements(selectionSheet, activeRules.value)
        val otherResources = otherChoiceIds.mapNotNull { id -> activeRules.value.firstOrNull { it.id == id }?.let { rule ->
            val sourceId = creationRequirements.otherChoiceGroups.firstOrNull { id in it.eligibleRuleIds }?.sourceRuleId
            AbilityResource("creation-${rule.id}", rule.name, sourceRuleId = rule.id, reminder = rule.description) to sourceId
        } }
        val raceChoiceResources = otherResources.filter { (_, sourceId) -> sourceId == raceId }.map { it.first }
        val classChoiceResources = otherResources.filterNot { (_, sourceId) -> sourceId == raceId }.map { it.first }
        val items = equipment.map { rule -> Item(ruleId = rule.id, name = rule.name, weight = rule.effects["weight"]?.toDoubleOrNull() ?: 0.0, valueGp = rule.effects["priceGp"]?.toDoubleOrNull() ?: 0.0, consumable = rule.effects["consumable"] == "true") }
        val pack = activeRulePack.value
        val draft = CharacterSheet(
            name = name.trim(), raceId = raceId, classId = classId, archetypeId = archetypeId, rulePackId = pack.packId, rulePackVersion = pack.packVersion, rulePackSha256 = pack.contentSha256,
            abilityScores = Ability.entries.map { AbilityScore(it, scores[it] ?: 10) },
            firstHitDieRoll = firstHitDieRoll,
            skillRanks = skillIds.map { SkillRank(it, ranks = 1, classSkill = it in classSkillIds) }, featIds = featIds, knownSpellIds = spellIds,
            inventory = items,
            weapons = equipment.zip(items).filter { it.first.category == RuleCategory.WEAPON }.map { (rule, item) -> Weapon(item, rule.effects["damage"] ?: "—") },
            armor = equipment.zip(items).filter { it.first.category == RuleCategory.ARMOR }.map { (rule, item) -> Armor(item, rule.effects["armorBonus"]?.toIntOrNull() ?: 0, rule.effects["maxDex"]?.toIntOrNull()) },
            classAbilities = ((if (classId == "class-alchemist") listOf(AbilityResource("mutagen", "Mutagène", maximumUses = 1, reminder = "Pensez à boire votre mutagène si le combat le justifie.")) else emptyList()) + classChoiceResources).distinctBy { it.id },
            racialAbilities = raceChoiceResources.distinctBy { it.id },
        )
        repository.saveCharacter(draft)
        repository.clearCreationDraft()
        selectedId.value = draft.id
        message.value = "Personnage créé."
        onCreated(draft.id)
    }

    fun deleteCharacter(sheet: CharacterSheet) = viewModelScope.launch { repository.deleteCharacter(sheet) }

    fun renameCharacter(sheet: CharacterSheet, name: String) = viewModelScope.launch {
        val normalized = name.trim()
        if (normalized.isBlank()) message.value = "Le nom ne peut pas être vide."
        else repository.saveCharacter(sheet.copy(name = normalized))
    }

    suspend fun saveCreationDraft(draft: CharacterCreationDraft) = repository.saveCreationDraft(draft)

    fun updateNotes(notes: String) = update { it.copy(notes = notes) }
    fun updateCategoryNote(category: String, notes: String) = update { sheet ->
        val updated = if (notes.isBlank()) sheet.notesByCategory - category else sheet.notesByCategory + (category to notes)
        sheet.copy(notesByCategory = updated, notes = updated.values.filter { it.isNotBlank() }.joinToString("\n\n"))
    }
    fun updateGold(gold: Double) { if (gold < 0) message.value = "Le montant ne peut pas être négatif." else update { it.copy(gold = gold) } }

    fun addItem(rule: RuleRecord) = update { sheet ->
        val item = Item(
            ruleId = rule.id, name = rule.name,
            weight = rule.effects["weight"]?.toDoubleOrNull() ?: 0.0,
            valueGp = rule.effects["priceGp"]?.toDoubleOrNull() ?: 0.0,
            consumable = rule.effects["consumable"] == "true",
        )
        when (rule.category) {
            RuleCategory.WEAPON -> sheet.copy(inventory = sheet.inventory + item, weapons = sheet.weapons + Weapon(item, rule.effects["damage"] ?: "—"))
            RuleCategory.ARMOR -> sheet.copy(inventory = sheet.inventory + item, armor = sheet.armor + Armor(item, rule.effects["armorBonus"]?.toIntOrNull() ?: 0, rule.effects["maxDex"]?.toIntOrNull(), rule.effects["penalty"]?.toIntOrNull() ?: 0, rule.effects["spellFailure"]?.toIntOrNull() ?: 0))
            else -> sheet.copy(inventory = sheet.inventory + item)
        }
    }

    fun toggleEquipped(itemId: String) = update { sheet ->
        val equippingArmor = sheet.armor.firstOrNull { it.item.id == itemId }?.item?.equipped == false
        sheet.copy(
            inventory = sheet.inventory.map { item -> when { item.id == itemId -> item.copy(equipped = !item.equipped); equippingArmor && sheet.armor.any { it.item.id == item.id } -> item.copy(equipped = false); else -> item } },
            weapons = sheet.weapons.map { if (it.item.id == itemId) it.copy(item = it.item.copy(equipped = !it.item.equipped)) else it },
            armor = sheet.armor.map { if (it.item.id == itemId) it.copy(item = it.item.copy(equipped = !it.item.equipped)) else if (equippingArmor) it.copy(item = it.item.copy(equipped = false)) else it },
        )
    }

    fun removeItem(itemId: String) = update { sheet -> sheet.copy(inventory = sheet.inventory.filterNot { it.id == itemId }, weapons = sheet.weapons.filterNot { it.item.id == itemId }, armor = sheet.armor.filterNot { it.item.id == itemId }) }
    fun adjustItemQuantity(itemId: String, delta: Int) = update { sheet -> sheet.copy(inventory = sheet.inventory.map { if (it.id == itemId) { val q = (it.quantity + delta).coerceAtLeast(1); it.copy(quantity = q, remaining = if (it.consumable) (it.remaining + delta).coerceIn(0, q) else q) } else it }) }

    fun consumeItem(itemId: String) = update { sheet ->
        sheet.copy(inventory = sheet.inventory.map { if (it.id == itemId && it.remaining > 0) it.copy(remaining = it.remaining - 1) else it })
    }

    fun toggleKnownSpell(ruleId: String) = update { sheet ->
        sheet.copy(knownSpellIds = sheet.knownSpellIds.toggle(ruleId), preparedSpellIds = sheet.preparedSpellIds.filter { it in sheet.knownSpellIds.toggle(ruleId) })
    }

    fun togglePreparedSpell(ruleId: String) = update { sheet ->
        if (ruleId !in sheet.knownSpellIds) sheet else sheet.copy(preparedSpellIds = sheet.preparedSpellIds.toggle(ruleId))
    }

    fun useSpellSlot(level: Int, delta: Int) = update { sheet ->
        val classRule = rules.value.firstOrNull { it.id == sheet.classId }
        val maximum = classRule?.effects?.get("slots.$level")?.toIntOrNull() ?: 0
        val value = ((sheet.spellSlotsUsed[level] ?: 0) + delta).coerceIn(0, maximum)
        sheet.copy(spellSlotsUsed = sheet.spellSlotsUsed + (level to value))
    }

    fun startCombat() = update { sheet ->
        sheet.copy(combat = sheet.combat.copy(active = true, round = 1, reminders = PathfinderRulesEngine.combatReminders(sheet, rules.value, PathfinderRulesEngine.CombatEvent.COMBAT_START)))
    }

    fun endCombat() = update { it.copy(combat = it.combat.copy(active = false, round = 0, temporaryHp = 0, reminders = emptyList())) }
    fun nextRound() = update(PathfinderRulesEngine::advanceRound)
    fun nextTurn() = update { sheet -> sheet.copy(combat = sheet.combat.copy(reminders = PathfinderRulesEngine.combatReminders(sheet, rules.value, PathfinderRulesEngine.CombatEvent.TURN_START))) }
    fun endTurn() = update { sheet -> sheet.copy(combat = sheet.combat.copy(reminders = PathfinderRulesEngine.combatReminders(sheet, rules.value, PathfinderRulesEngine.CombatEvent.TURN_END))) }
    fun adjustHp(delta: Int) = update { sheet -> sheet.copy(combat = sheet.combat.copy(currentHp = (sheet.combat.currentHp + delta).coerceIn(0, sheet.derived.maxHp))) }
    fun adjustTemporaryHp(delta: Int) = update { sheet -> sheet.copy(combat = sheet.combat.copy(temporaryHp = (sheet.combat.temporaryHp + delta).coerceAtLeast(0))) }
    fun toggleCondition(rule: RuleRecord) = update { sheet ->
        val existing = sheet.combat.conditions.any { it.ruleId == rule.id }
        sheet.copy(combat = sheet.combat.copy(conditions = if (existing) sheet.combat.conditions.filterNot { it.ruleId == rule.id } else sheet.combat.conditions + Condition(rule.id, rule.name, rule.description)))
    }

    fun toggleEffectFromRule(rule: RuleRecord) = update { sheet ->
        val existing = sheet.combat.effects.any { it.sourceRuleId == rule.id }
        sheet.copy(combat = sheet.combat.copy(effects = if (existing) sheet.combat.effects.filterNot { it.sourceRuleId == rule.id } else sheet.combat.effects + PathfinderRulesEngine.activeEffectFromRule(rule)))
    }

    fun useAbility(id: String, delta: Int) = update { sheet ->
        sheet.copy(classAbilities = sheet.classAbilities.map { ability ->
            if (ability.id == id) ability.copy(used = (ability.used + delta).coerceIn(0, ability.maximumUses ?: Int.MAX_VALUE)) else ability
        })
    }

    fun completeLevelUp(expectedLevel: Int, hitDieRoll: Int, skillAllocations: Map<String, Int>, featIds: List<String>, improvedAbility: Ability?, newSpellIds: List<String>) = viewModelScope.launch {
        val sheet = selectedCharacter.value ?: return@launch
        val operationId = "${sheet.id}:${expectedLevel + 1}"
        if (operationId in levelUpsInFlight || operationId in completedLevelUps) {
            message.value = "Ce passage de niveau est déjà en cours ou terminé."
            return@launch
        }
        levelUpsInFlight += operationId
        try {
            val selection = PathfinderRulesEngine.LevelUpSelection(expectedLevel, hitDieRoll, skillAllocations, featIds, improvedAbility, newSpellIds)
            val errors = PathfinderRulesEngine.validateLevelUp(sheet, rules.value, selection)
            if (errors.isNotEmpty()) {
                message.value = errors.joinToString(" ")
                return@launch
            }
            val leveled = PathfinderRulesEngine.applyLevelUp(sheet, rules.value, selection)
            repository.saveCharacter(leveled)
            completedLevelUps += operationId
            message.value = "Niveau ${leveled.level} validé."
        } finally {
            levelUpsInFlight -= operationId
        }
    }

    suspend fun exportJson(includeRules: Boolean = true): String = repository.exportBundle(includeRules)
    fun prepareImport(text: String) = viewModelScope.launch {
        runCatching { repository.previewImport(text) }
            .onSuccess { pendingImport.value = PendingImport(it, text) }
            .onFailure { message.value = "Import refusé : ${it.message}" }
    }
    fun cancelImport() { pendingImport.value = null }
    fun confirmImport() = viewModelScope.launch {
        val pending = pendingImport.value ?: return@launch
        runCatching { repository.confirmImport(pending.text) }.onSuccess { message.value = "Import atomique terminé : ${pending.preview.characterCount} personnage(s), ${pending.preview.ruleCount} règle(s)."; pendingImport.value = null }.onFailure { message.value = "Import annulé sans modification : ${it.message}" }
    }

    private fun update(transform: (CharacterSheet) -> CharacterSheet) = viewModelScope.launch {
        val current = selectedCharacter.value ?: return@launch
        repository.saveCharacter(transform(current))
    }

    private fun List<String>.toggle(value: String): List<String> = if (value in this) this - value else this + value
}

data class PendingImport(val preview: ImportPreview, val text: String)
data class CreationDraftState(val loaded: Boolean = false, val draft: CharacterCreationDraft? = null)

class AppViewModelFactory(private val repository: PathfinderRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(repository) as T
}
