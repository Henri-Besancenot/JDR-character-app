package fr.pathfinder.companion.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.pathfinder.companion.data.toCharacterClass
import fr.pathfinder.companion.data.toRace
import fr.pathfinder.companion.model.*
import fr.pathfinder.companion.rules.PathfinderRulesEngine

@Composable
fun CharacterListScreen(viewModel: AppViewModel, padding: PaddingValues, onCreate: () -> Unit, onOpen: (String) -> Unit) {
    val characters by viewModel.characters.collectAsState()
    val rules by viewModel.rules.collectAsState()
    var pendingDelete by remember { mutableStateOf<CharacterSheet?>(null) }
    var pendingRename by remember { mutableStateOf<CharacterSheet?>(null) }
    var renameText by remember { mutableStateOf("") }
    pendingDelete?.let { target -> AlertDialog(onDismissRequest = { pendingDelete = null }, title = { Text("Supprimer ${target.name} ?") }, text = { Text("Cette fiche locale sera supprimée définitivement.") }, confirmButton = { TextButton(onClick = { viewModel.deleteCharacter(target); pendingDelete = null }) { Text("Supprimer") } }, dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Annuler") } }) }
    pendingRename?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRename = null },
            title = { Text("Renommer ${target.name}") },
            text = { OutlinedTextField(renameText, { renameText = it }, label = { Text("Nouveau nom") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.renameCharacter(target, renameText); pendingRename = null }, enabled = renameText.isNotBlank()) { Text("Renommer") } },
            dismissButton = { TextButton(onClick = { pendingRename = null }) { Text("Annuler") } },
        )
    }
    ScreenList(padding) {
        item {
            Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PersonAdd, null); Spacer(Modifier.width(8.dp)); Text("Créer un personnage")
            }
        }
        if (characters.isEmpty()) item { EmptyState("Aucun personnage", "Créez votre première fiche Pathfinder. Les données resteront sur cet appareil.") }
        items(characters, key = { it.id }) { character ->
            Card(onClick = { onOpen(character.id) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(character.name, style = MaterialTheme.typography.titleLarge)
                        Text("${rules.firstOrNull { it.id == character.raceId }?.name ?: "Race inconnue"} • ${rules.firstOrNull { it.id == character.classId }?.name ?: "Classe inconnue"} niveau ${character.level}")
                        Text("PV ${character.combat.currentHp}/${character.derived.maxHp} • CA ${character.derived.armorClass}")
                    }
                    IconButton(onClick = { renameText = character.name; pendingRename = character }) { Icon(Icons.Default.Edit, "Renommer") }
                    IconButton(onClick = { pendingDelete = character }) { Icon(Icons.Default.Delete, "Supprimer") }
                    Icon(Icons.Default.ChevronRight, null)
                }
            }
        }
    }
}

@Composable
fun CharacterCreationScreen(viewModel: AppViewModel, padding: PaddingValues, onDone: (String) -> Unit) {
    val rules by viewModel.activeRules.collectAsState()
    val draftState by viewModel.creationDraft.collectAsState()
    if (!draftState.loaded) return ScreenList(padding) { item { CircularProgressIndicator(); Text("Chargement du brouillon…") } }
    val persistedDraft = draftState.draft
    var step by remember { mutableIntStateOf(persistedDraft?.step ?: 0) }
    var name by remember { mutableStateOf(persistedDraft?.name.orEmpty()) }
    var raceId by remember { mutableStateOf(persistedDraft?.raceId.orEmpty()) }
    var classId by remember { mutableStateOf(persistedDraft?.classId.orEmpty()) }
    var archetypeId by remember { mutableStateOf(persistedDraft?.archetypeId) }
    var scores by remember { mutableStateOf(persistedDraft?.abilityScores ?: Ability.entries.associateWith { 10 }) }
    var skills by remember { mutableStateOf(persistedDraft?.skillIds ?: emptyList()) }
    var feats by remember { mutableStateOf(persistedDraft?.featIds ?: emptyList()) }
    var spells by remember { mutableStateOf(persistedDraft?.spellIds ?: emptyList()) }
    var equipment by remember { mutableStateOf(persistedDraft?.equipmentRuleIds ?: emptyList()) }
    var previousAncestry by remember { mutableStateOf(raceId to classId) }
    val races = rules.filter { it.category == RuleCategory.RACE }
    val classes = rules.filter { it.category == RuleCategory.CLASS }
    val selectedClass = classes.firstOrNull { it.id == classId }
    val draft = remember(raceId, classId, archetypeId, scores, skills, feats, spells, rules) {
        val base = CharacterSheet(name = name, raceId = raceId, classId = classId, archetypeId = archetypeId, rulePackId = viewModel.activeRulePackId.value, abilityScores = Ability.entries.map { AbilityScore(it, scores[it] ?: 10) }, skillRanks = skills.map { SkillRank(it, 1) }, featIds = feats, knownSpellIds = spells)
        selectedClass?.let { PathfinderRulesEngine.calculate(base, it.toCharacterClass(), races.firstOrNull { r -> r.id == raceId }?.toRace(), rules) } ?: base
    }
    LaunchedEffect(raceId, classId) {
        val current = raceId to classId
        if (current != previousAncestry) {
            skills = emptyList(); feats = emptyList(); spells = emptyList(); equipment = emptyList(); archetypeId = null
            previousAncestry = current
        }
    }
    val maxSkills = selectedClass?.toCharacterClass()?.let { (it.skillPoints + draft.abilityScores.first { s -> s.ability == Ability.INTELLIGENCE }.modifier).coerceAtLeast(1) } ?: 1
    val maxFeats = if (raceId == "race-human") 2 else 1
    val steps = listOf("Identité", "Race", "Classe", "Archétype", "Caractéristiques", "Compétences", "Dons", "Sorts", "Équipement", "Validation")

    LaunchedEffect(step, name, raceId, classId, archetypeId, scores, skills, feats, spells, equipment) {
        viewModel.saveCreationDraft(CharacterCreationDraft(step, name, raceId, classId, archetypeId, scores, skills, feats, spells, equipment))
    }

    ScreenList(padding) {
        item {
            LinearProgressIndicator(progress = { (step + 1f) / steps.size }, modifier = Modifier.fillMaxWidth())
            Text("Étape ${step + 1}/${steps.size} — ${steps[step]}", style = MaterialTheme.typography.titleMedium)
        }
        when (step) {
            0 -> item { OutlinedTextField(name, { name = it }, label = { Text("Nom du personnage") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
            1 -> items(races) { rule -> SelectableRule(rule, raceId == rule.id) { raceId = rule.id } }
            2 -> items(classes) { rule -> SelectableRule(rule, classId == rule.id) { classId = rule.id } }
            3 -> {
                item { FilterChip(selected = archetypeId == null, onClick = { archetypeId = null }, label = { Text("Aucun archétype") }) }
                items(rules.filter { it.category == RuleCategory.ARCHETYPE && (it.effects["classId"] == null || it.effects["classId"] == classId) }) { rule -> SelectableRule(rule, archetypeId == rule.id) { archetypeId = rule.id } }
            }
            4 -> {
                item {
                    OutlinedButton(onClick = { scores = Ability.entries.associateWith { PathfinderRulesEngine.rollAbilityScore() } }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Casino, null); Spacer(Modifier.width(8.dp)); Text("Lancer 4d6, garder les 3 meilleurs") }
                }
                items(Ability.entries) { ability ->
                    val racial = races.firstOrNull { it.id == raceId }?.toRace()?.abilityBonuses?.get(ability) ?: 0
                    SectionCard(ability.label()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { scores = scores + (ability to ((scores[ability] ?: 10) - 1).coerceAtLeast(3)) }) { Icon(Icons.Default.Remove, "Réduire") }
                            Text("${scores[ability]} ${if (racial != 0) "(${racial.signed()} racial)" else ""}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                            Text("Mod ${draft.abilityScores.first { it.ability == ability }.modifier.signed()}")
                            IconButton(onClick = { scores = scores + (ability to ((scores[ability] ?: 10) + 1).coerceAtMost(20)) }) { Icon(Icons.Default.Add, "Augmenter") }
                        }
                    }
                }
            }
            5 -> {
                item { Text("Choisissez jusqu'à $maxSkills compétence(s) à 1 rang.") }
                items(rules.filter { it.category == RuleCategory.SKILL }) { rule -> CheckRule(rule, rule.id in skills, skills.size < maxSkills || rule.id in skills) { skills = skills.toggle(rule.id) } }
            }
            6 -> {
                item { Text("Choisissez jusqu'à $maxFeats don(s). Seuls les dons dont les prérequis sont satisfaits sont activés.") }
                items(rules.filter { it.category == RuleCategory.FEAT }) { rule ->
                    val eligible = PathfinderRulesEngine.isEligible(rule, draft)
                    CheckRule(rule, rule.id in feats, eligible && (feats.size < maxFeats || rule.id in feats), if (eligible) "" else PathfinderRulesEngine.unmetPrerequisites(rule, draft).joinToString()) { feats = feats.toggle(rule.id) }
                }
            }
            7 -> {
                val availableSpellIds = PathfinderRulesEngine.availableSpellIds(rules, selectedClass)
                val available = rules.filter { it.id in availableSpellIds }
                if (available.isEmpty()) item { EmptyState("Pas de sorts", "Cette classe ne lance pas de sorts au niveau 1 dans le pack actuel.") }
                items(available) { rule -> CheckRule(rule, rule.id in spells, true) { spells = spells.toggle(rule.id) } }
            }
            8 -> items(rules.filter { it.category in setOf(RuleCategory.EQUIPMENT, RuleCategory.WEAPON, RuleCategory.ARMOR) }) { rule -> CheckRule(rule, rule.id in equipment, true) { equipment = equipment.toggle(rule.id) } }
            9 -> item {
                SectionCard("Résumé") {
                    Text("$name • ${races.firstOrNull { it.id == raceId }?.name} • ${selectedClass?.name}")
                    Text("PV ${draft.derived.maxHp} • CA ${draft.derived.armorClass} • Initiative ${draft.derived.initiative.signed()}")
                    Text("Compétences : ${skills.size} • Dons : ${feats.size} • Sorts : ${spells.size} • Objets : ${equipment.size}")
                    Text("Les valeurs sont calculées par le moteur local et pourront être ajustées avec des packs de règles plus complets.")
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { step-- }, enabled = step > 0, modifier = Modifier.weight(1f)) { Text("Précédent") }
                val selectedFeatRules = rules.filter { it.id in feats }
                val selectedSpellRules = rules.filter { it.id in spells }
                val availableSpellIds = PathfinderRulesEngine.availableSpellIds(rules, selectedClass)
                val finalValid = skills.size <= maxSkills && feats.size <= maxFeats && selectedFeatRules.all { PathfinderRulesEngine.isEligible(it, draft) } && selectedSpellRules.all { it.id in availableSpellIds }
                val valid = when (step) { 0 -> name.isNotBlank(); 1 -> raceId.isNotBlank(); 2 -> classId.isNotBlank(); steps.lastIndex -> finalValid; else -> true }
                Button(
                    onClick = {
                        if (step < steps.lastIndex) step++ else {
                            viewModel.createCharacter(name, raceId, classId, archetypeId, scores, skills, feats, spells, rules.filter { it.id in equipment }, onDone)
                        }
                    }, enabled = valid, modifier = Modifier.weight(1f),
                ) { Text(if (step == steps.lastIndex) "Créer" else "Suivant") }
            }
        }
    }
}

@Composable
private fun SelectableRule(rule: RuleRecord, selected: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { Text(rule.name, style = MaterialTheme.typography.titleMedium); if (selected) Text("Sélectionné", color = MaterialTheme.colorScheme.primary); Text(rule.description); RuleSourceButton(rule) }
    }
}

@Composable
private fun CheckRule(rule: RuleRecord, checked: Boolean, enabled: Boolean, reason: String = "", onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, { onClick() }, enabled = enabled)
                Column(Modifier.weight(1f)) { Text(rule.name, style = MaterialTheme.typography.titleMedium); Text(rule.description); if (reason.isNotBlank()) Text("Prérequis : $reason", color = MaterialTheme.colorScheme.error) }
            }
            RuleSourceButton(rule)
        }
    }
}

@Composable
fun DashboardScreen(viewModel: AppViewModel, padding: PaddingValues, onNavigate: (String) -> Unit) {
    val sheet by viewModel.selectedCharacter.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val character = sheet ?: return ScreenList(padding) { item { EmptyState("Aucun personnage", "Sélectionnez d'abord un personnage.") } }
    val race = rules.firstOrNull { it.id == character.raceId }
    val clazz = rules.firstOrNull { it.id == character.classId }
    ScreenList(padding) {
        item {
            SectionCard(character.name) {
                Text("${race?.name ?: "Race inconnue"} • ${clazz?.name ?: "Classe inconnue"} niveau ${character.level}", style = MaterialTheme.typography.titleMedium)
                Text("PX ${character.experiencePoints}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { race?.let { RuleSourceButton(it, Modifier.weight(1f)) }; clazz?.let { RuleSourceButton(it, Modifier.weight(1f)) } }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("PV", "${character.combat.currentHp}/${character.derived.maxHp}", Modifier.weight(1f))
                Metric("CA", character.derived.armorClass.toString(), Modifier.weight(1f))
                Metric("Init", character.derived.initiative.signed(), Modifier.weight(1f))
            }
        }
        item {
            SectionCard("Caractéristiques") {
                character.abilityScores.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth()) { row.forEach { score -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text(score.ability.short()); Text(score.total.toString(), style = MaterialTheme.typography.titleLarge); Text(score.modifier.signed()) } } } }
            }
        }
        item { SectionCard("Combat et sauvegardes") { Text("BBA ${character.derived.baseAttackBonus.signed()} • Mêlée ${character.derived.meleeAttack.signed()} • Distance ${character.derived.rangedAttack.signed()}"); Text("Vigueur ${character.derived.fortitude.signed()} • Réflexes ${character.derived.reflex.signed()} • Volonté ${character.derived.will.signed()}"); Text("Vitesse ${character.derived.speedMeters} m • Malus d'armure ${character.derived.armorCheckPenalty} • Échec profane ${character.derived.spellFailurePercent}%") } }
        item {
            SectionCard("Outils") {
                DashboardButton("Passer au niveau ${character.level + 1}", Icons.Default.TrendingUp) { onNavigate("levelup") }
                DashboardButton("Mode combat", Icons.Default.SportsMma) { onNavigate("combat") }
                DashboardButton("Inventaire et équipement", Icons.Default.Backpack) { onNavigate("inventory") }
                DashboardButton("Sorts et aptitudes", Icons.Default.AutoFixHigh) { onNavigate("spells") }
                DashboardButton("Notes de campagne", Icons.Default.EditNote) { onNavigate("notes") }
            }
        }
        item { SectionCard("Dons") { if (character.featIds.isEmpty()) Text("Aucun don enregistré.") else character.featIds.mapNotNull { id -> rules.firstOrNull { it.id == id } }.forEach { Text("• ${it.name}"); RuleSourceButton(it) } } }
        item { SectionCard("Compétences") { if (character.skillRanks.isEmpty()) Text("Aucun rang de compétence enregistré.") else character.skillRanks.forEach { rank -> val rule = rules.firstOrNull { it.id == rank.skillId }; Text("• ${rule?.name ?: rank.skillId} : ${(character.derived.skillBonuses[rank.skillId] ?: rank.ranks).signed()}"); rule?.let { RuleSourceButton(it) } } } }
        item { SectionCard("Armes") { if (character.weapons.isEmpty()) Text("Aucune arme enregistrée.") else character.weapons.forEach { weapon -> Text("• ${weapon.item.name} ${if (weapon.item.equipped) "(équipée)" else ""} — ${character.derived.weaponAttacks[weapon.item.name] ?: weapon.damage}"); rules.firstOrNull { it.id == weapon.item.ruleId }?.let { RuleSourceButton(it) } } } }
        item { SectionCard("Armures") { if (character.armor.isEmpty()) Text("Aucune armure enregistrée.") else character.armor.forEach { armor -> Text("• ${armor.item.name} ${if (armor.item.equipped) "(équipée, CA +${armor.armorBonus})" else ""}"); rules.firstOrNull { it.id == armor.item.ruleId }?.let { RuleSourceButton(it) } } } }
        item { SectionCard("Équipement") { if (character.inventory.isEmpty()) Text("Aucun équipement enregistré.") else character.inventory.forEach { Text("• ${it.name} ×${it.quantity}${if (it.consumable) " (${it.remaining} restant)" else ""}") } } }
        item { SectionCard("Sorts") { if (character.knownSpellIds.isEmpty()) Text("Aucun sort connu.") else character.knownSpellIds.mapNotNull { id -> rules.firstOrNull { it.id == id } }.forEach { Text("• ${it.name}${if (it.id in character.preparedSpellIds) " (préparé)" else ""}"); RuleSourceButton(it) } } }
        item { SectionCard("Aptitudes") { val abilities = character.classAbilities + character.racialAbilities; if (abilities.isEmpty()) Text("Aucune aptitude enregistrée.") else abilities.forEach { ability -> Text("• ${ability.name} : ${ability.used}/${ability.maximumUses ?: "∞"} utilisée(s)"); ability.sourceRuleId?.let { id -> rules.firstOrNull { it.id == id } }?.let { RuleSourceButton(it) } } } }
        item { SectionCard("Effets actifs") { if (character.combat.conditions.isEmpty() && character.combat.effects.isEmpty()) Text("Aucun effet ou état actif.") else { character.combat.conditions.forEach { condition -> Text("• ${condition.name}"); rules.firstOrNull { it.id == condition.ruleId }?.let { RuleSourceButton(it) } }; character.combat.effects.forEach { effect -> Text("• ${effect.name} (${effect.roundsRemaining ?: "durée libre"})"); effect.sourceRuleId?.let { id -> rules.firstOrNull { it.id == id } }?.let { RuleSourceButton(it) } } } } }
        if (character.derived.unresolvedCalculations.isNotEmpty()) item { SectionCard("Calculs à vérifier") { character.derived.unresolvedCalculations.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) } } }
        item { SectionCard("Dernières notes") { if (character.notes.isBlank()) Text("Aucune note enregistrée.") else Text(character.notes.take(300)) } }
    }
}

@Composable private fun Metric(label: String, value: String, modifier: Modifier) { Card(modifier) { Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(label); Text(value, style = MaterialTheme.typography.headlineSmall) } } }
@Composable private fun DashboardButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) { FilledTonalButton(onClick, Modifier.fillMaxWidth()) { Icon(icon, null); Spacer(Modifier.width(8.dp)); Text(label, Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null) } }
private fun Ability.label() = when (this) { Ability.STRENGTH -> "Force"; Ability.DEXTERITY -> "Dextérité"; Ability.CONSTITUTION -> "Constitution"; Ability.INTELLIGENCE -> "Intelligence"; Ability.WISDOM -> "Sagesse"; Ability.CHARISMA -> "Charisme" }
private fun Ability.short() = when (this) { Ability.STRENGTH -> "FOR"; Ability.DEXTERITY -> "DEX"; Ability.CONSTITUTION -> "CON"; Ability.INTELLIGENCE -> "INT"; Ability.WISDOM -> "SAG"; Ability.CHARISMA -> "CHA" }
private fun List<String>.toggle(value: String): List<String> = if (value in this) this - value else this + value
