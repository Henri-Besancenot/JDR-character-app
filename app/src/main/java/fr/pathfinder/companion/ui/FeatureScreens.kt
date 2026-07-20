package fr.pathfinder.companion.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import fr.pathfinder.companion.model.*
import fr.pathfinder.companion.rules.PathfinderRulesEngine
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LevelUpScreen(viewModel: AppViewModel, padding: PaddingValues) {
    val sheet by viewModel.selectedCharacter.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val character = sheet ?: return ScreenList(padding) { item { EmptyState("Aucun personnage", "Sélectionnez une fiche.") } }
    val choices = PathfinderRulesEngine.levelUpChoices(character, rules)
    val requirements = remember(character, rules) { PathfinderRulesEngine.levelUpRequirements(character, rules) }
    val eligibleFeats = rules.filter { it.id in requirements.eligibleFeatIds }
    var featIds by remember(character.id, character.level) { mutableStateOf(emptyList<String>()) }
    var ability by remember(character.id, character.level) { mutableStateOf<Ability?>(null) }
    var hitDieRoll by remember(character.id, character.level) { mutableIntStateOf(1) }
    var skillAllocations by remember(character.id, character.level) { mutableStateOf(emptyMap<String, Int>()) }
    var newSpells by remember(character.id, character.level) { mutableStateOf(emptyList<String>()) }
    val classSpells = rules.filter { it.id in requirements.eligibleSpellIds }
    val selection = PathfinderRulesEngine.LevelUpSelection(character.level, hitDieRoll, skillAllocations, featIds, ability, newSpells)
    val validationErrors = PathfinderRulesEngine.validateLevelUp(character, rules, selection)
    ScreenList(padding) {
        item { Text("Niveau ${character.level} → ${character.level + 1}", style = MaterialTheme.typography.headlineSmall); Text("L'assistant présente les choix valides sans décider à votre place.") }
        items(choices) { choice -> SectionCard(choice.title) { Text(choice.description); choice.ruleIds.mapNotNull { id -> rules.firstOrNull { it.id == id } }.forEach { RuleSourceButton(it) } } }
        item { SectionCard("Dé de vie") { Text("Saisissez le résultat du d${requirements.hitDie}, hors modificateur de Constitution."); Counter("Résultat", hitDieRoll, { hitDieRoll = (hitDieRoll - 1).coerceAtLeast(1) }, { hitDieRoll = (hitDieRoll + 1).coerceAtMost(requirements.hitDie) }, "/ ${requirements.hitDie}") } }
        item { Text("Rangs de compétence (${skillAllocations.values.sum()}/${requirements.skillPoints} à répartir)", style = MaterialTheme.typography.titleMedium) }
        items(rules.filter { it.category == RuleCategory.SKILL }) { rule ->
            val currentRanks = character.skillRanks.firstOrNull { it.skillId == rule.id }?.ranks ?: 0
            val maximumAdded = (requirements.nextLevel - currentRanks).coerceAtLeast(0)
            val allocated = skillAllocations[rule.id] ?: 0
            SectionCard(rule.name) {
                Text("Rangs actuels : $currentRanks • après niveau : ${currentRanks + allocated}/${requirements.nextLevel}")
                Counter("Rangs ajoutés", allocated,
                    { skillAllocations = if (allocated <= 1) skillAllocations - rule.id else skillAllocations + (rule.id to allocated - 1) },
                    { if (skillAllocations.values.sum() < requirements.skillPoints && allocated < maximumAdded) skillAllocations = skillAllocations + (rule.id to allocated + 1) })
                RuleSourceButton(rule)
            }
        }
        if (requirements.featChoices > 0) {
            item { Text("Choisissez ${requirements.featChoices} don(s) (${featIds.size}/${requirements.featChoices})", style = MaterialTheme.typography.titleMedium) }
            items(eligibleFeats) { rule ->
                val selected = rule.id in featIds
                Card(onClick = { featIds = if (selected) featIds - rule.id else if (featIds.size < requirements.featChoices) featIds + rule.id else featIds }, colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) { Column(Modifier.padding(12.dp)) { Text(rule.name, style = MaterialTheme.typography.titleMedium); if (selected) Text("Sélectionné", color = MaterialTheme.colorScheme.primary); Text(rule.description); RuleSourceButton(rule) } }
            }
        }
        if (requirements.abilityChoiceRequired) item {
            SectionCard("Augmentation de caractéristique") {
                Ability.entries.forEach { score -> FilterChip(selected = ability == score, onClick = { ability = score }, label = { Text(score.name.lowercase().replaceFirstChar { it.uppercase() }) }) }
            }
        }
        if (requirements.spellChoices > 0) {
            item { Text("Nouveaux sorts connus ou inscrits (${newSpells.size}/${requirements.spellChoices})", style = MaterialTheme.typography.titleMedium) }
            items(classSpells) { rule -> SectionCard(rule.name) { FilterChip(selected = rule.id in newSpells, onClick = { newSpells = if (rule.id in newSpells) newSpells - rule.id else if (newSpells.size < requirements.spellChoices) newSpells + rule.id else newSpells }, label = { Text(if (rule.id in newSpells) "Sélectionné" else "Sélectionner") }); RuleSourceButton(rule) } }
        }
        item { SectionCard("Confirmation") { Text("Niveau ${character.level + 1} • dV $hitDieRoll • ${skillAllocations.values.sum()}/${requirements.skillPoints} rang(s) • ${newSpells.size}/${requirements.spellChoices} nouveau(x) sort(s)"); Text("Dons : ${featIds.mapNotNull { id -> rules.firstOrNull { it.id == id }?.name }.ifEmpty { listOf("aucun à ce niveau") }.joinToString()}"); Text("Caractéristique : ${ability?.name ?: "aucune à ce niveau"}"); if (validationErrors.isNotEmpty()) Text(validationErrors.joinToString(" "), color = MaterialTheme.colorScheme.error) } }
        item {
            Button(onClick = { viewModel.completeLevelUp(character.level, hitDieRoll, skillAllocations, featIds, ability, newSpells) }, enabled = validationErrors.isEmpty(), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.TrendingUp, null); Spacer(Modifier.width(8.dp)); Text("Valider le niveau ${character.level + 1}")
            }
        }
    }
}

@Composable
fun CombatScreen(viewModel: AppViewModel, padding: PaddingValues) {
    val sheet by viewModel.selectedCharacter.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val character = sheet ?: return ScreenList(padding) { item { EmptyState("Aucun personnage", "Sélectionnez une fiche.") } }
    val conditions = rules.filter { it.category == RuleCategory.CONDITION }
    var confirmEnd by remember { mutableStateOf(false) }
    if (confirmEnd) AlertDialog(onDismissRequest = { confirmEnd = false }, title = { Text("Terminer le combat ?") }, text = { Text("Le round et les PV temporaires seront réinitialisés. Les PV actuels seront conservés.") }, confirmButton = { TextButton(onClick = { viewModel.endCombat(); confirmEnd = false }) { Text("Terminer") } }, dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Annuler") } })
    ScreenList(padding) {
        item {
            if (!character.combat.active) Button(viewModel::startCombat, Modifier.fillMaxWidth()) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Commencer le combat") }
            else SectionCard("Round ${character.combat.round}") { Button(viewModel::nextTurn, Modifier.fillMaxWidth()) { Text("Début du tour suivant") }; FilledTonalButton(viewModel::endTurn, Modifier.fillMaxWidth()) { Text("Rappels de fin de tour") }; FilledTonalButton(viewModel::nextRound, Modifier.fillMaxWidth()) { Text("Round suivant") }; OutlinedButton({ confirmEnd = true }, Modifier.fillMaxWidth()) { Text("Terminer le combat") } }
        }
        item {
            SectionCard("Points de vie") {
                Counter("PV", character.combat.currentHp, onMinus = { viewModel.adjustHp(-1) }, onPlus = { viewModel.adjustHp(1) }, suffix = "/ ${character.derived.maxHp}")
                Counter("PV temporaires", character.combat.temporaryHp, onMinus = { viewModel.adjustTemporaryHp(-1) }, onPlus = { viewModel.adjustTemporaryHp(1) })
            }
        }
        if (character.combat.reminders.isNotEmpty()) item { SectionCard("Rappels") { character.combat.reminders.forEach { reminder -> Text("${reminder.timing} — ${reminder.text}"); reminder.sourceRuleId?.let { id -> rules.firstOrNull { it.id == id } }?.let { RuleSourceButton(it) } } } }
        item { Text("États préjudiciables", style = MaterialTheme.typography.titleMedium) }
        items(conditions) { rule -> SectionCard(rule.name) { FilterChip(selected = character.combat.conditions.any { it.ruleId == rule.id }, onClick = { viewModel.toggleCondition(rule) }, label = { Text(if (character.combat.conditions.any { it.ruleId == rule.id }) "Actif" else "Inactif") }); RuleSourceButton(rule) } }
        item { Text("Buffs et effets", style = MaterialTheme.typography.titleMedium) }
        items(rules.filter { it.category == RuleCategory.SPELL && it.id in (character.knownSpellIds + character.preparedSpellIds) }) { rule -> SectionCard(rule.name) { FilterChip(selected = character.combat.effects.any { it.sourceRuleId == rule.id }, onClick = { viewModel.toggleEffectFromRule(rule) }, label = { Text(if (character.combat.effects.any { it.sourceRuleId == rule.id }) "Effet actif" else "Activer l'effet") }); RuleSourceButton(rule) } }
        item { SectionCard("Emplacements de sorts") { (0..9).filter { (rules.firstOrNull { it.id == character.classId }?.effects?.get("slots.$it")?.toIntOrNull() ?: 0) > 0 }.forEach { level -> val max = rules.firstOrNull { it.id == character.classId }?.effects?.get("slots.$level")?.toIntOrNull() ?: 0; Counter("Niveau $level utilisé", character.spellSlotsUsed[level] ?: 0, { viewModel.useSpellSlot(level, -1) }, { viewModel.useSpellSlot(level, 1) }, "/ $max") } } }
        if (character.classAbilities.isNotEmpty()) item { SectionCard("Aptitudes quotidiennes") { character.classAbilities.forEach { ability -> Counter(ability.name, ability.used, { viewModel.useAbility(ability.id, -1) }, { viewModel.useAbility(ability.id, 1) }, "/ ${ability.maximumUses ?: "∞"} utilisée(s)") } } }
        if (character.inventory.any { it.consumable }) item { SectionCard("Consommables et munitions") { character.inventory.filter { it.consumable }.forEach { item -> Row(verticalAlignment = Alignment.CenterVertically) { Text("${item.name} : ${item.remaining}", Modifier.weight(1f)); FilledTonalButton(onClick = { viewModel.consumeItem(item.id) }, enabled = item.remaining > 0) { Text("Utiliser") } } } } }
    }
}

@Composable
private fun Counter(label: String, value: Int, onMinus: () -> Unit, onPlus: () -> Unit, suffix: String = "") {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); IconButton(onMinus) { Icon(Icons.Default.Remove, "Réduire $label") }; Text("$value $suffix", style = MaterialTheme.typography.titleMedium); IconButton(onPlus) { Icon(Icons.Default.Add, "Augmenter $label") } }
}

@Composable
fun InventoryScreen(viewModel: AppViewModel, padding: PaddingValues) {
    val sheet by viewModel.selectedCharacter.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val character = sheet ?: return ScreenList(padding) { item { EmptyState("Aucun personnage", "Sélectionnez une fiche.") } }
    var gold by remember(character.id, character.gold) { mutableStateOf(character.gold.toString()) }
    var showCatalog by remember { mutableStateOf(false) }
    ScreenList(padding) {
        item {
            SectionCard("Richesse") {
                OutlinedTextField(gold, { gold = it }, label = { Text("Pièces d'or") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { viewModel.updateGold(gold.toDoubleOrNull() ?: character.gold) }) { Text("Enregistrer") }
            }
        }
        item { FilledTonalButton(onClick = { showCatalog = !showCatalog }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text(if (showCatalog) "Fermer le catalogue" else "Ajouter depuis les règles") } }
        if (showCatalog) items(rules.filter { it.category in setOf(RuleCategory.EQUIPMENT, RuleCategory.WEAPON, RuleCategory.ARMOR) }) { rule -> Card { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(rule.name, style = MaterialTheme.typography.titleMedium); Text(rule.description); RuleSourceButton(rule) }; IconButton(onClick = { viewModel.addItem(rule) }) { Icon(Icons.Default.AddCircle, "Ajouter") } } } }
        if (character.inventory.isEmpty()) item { EmptyState("Inventaire vide", "Ajoutez des armes, armures, consommables ou objets.") }
        items(character.inventory, key = { it.id }) { item ->
            Card { Column(Modifier.padding(12.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(item.name, style = MaterialTheme.typography.titleMedium); Text("Qté ${item.quantity} • ${item.weight} kg • ${item.valueGp} po${if (item.consumable) " • ${item.remaining} restant(s)" else ""}") }; if (!item.consumable) Switch(item.equipped, { viewModel.toggleEquipped(item.id) }) else Button({ viewModel.consumeItem(item.id) }, enabled = item.remaining > 0) { Text("Utiliser") } }; Row { IconButton({ viewModel.adjustItemQuantity(item.id, -1) }) { Icon(Icons.Default.Remove, "Réduire quantité") }; IconButton({ viewModel.adjustItemQuantity(item.id, 1) }) { Icon(Icons.Default.Add, "Augmenter quantité") }; Spacer(Modifier.weight(1f)); IconButton({ viewModel.removeItem(item.id) }) { Icon(Icons.Default.Delete, "Retirer") } }; rules.firstOrNull { it.id == item.ruleId }?.let { RuleSourceButton(it) } } }
        }
    }
}

@Composable
fun SpellsAbilitiesScreen(viewModel: AppViewModel, padding: PaddingValues) {
    val sheet by viewModel.selectedCharacter.collectAsState()
    val rules by viewModel.rules.collectAsState()
    val character = sheet ?: return ScreenList(padding) { item { EmptyState("Aucun personnage", "Sélectionnez une fiche.") } }
    ScreenList(padding) {
        item { SectionCard("Magie") { Text("Niveau de lanceur : ${character.derived.casterLevel ?: "—"}"); Text("DD = ${(character.derived.spellDc ?: 10)} + niveau du sort"); (0..9).forEach { level -> val max = rules.firstOrNull { it.id == character.classId }?.effects?.get("slots.$level")?.toIntOrNull() ?: 0; if (max > 0) Counter("Emplacements niveau $level utilisés", character.spellSlotsUsed[level] ?: 0, { viewModel.useSpellSlot(level, -1) }, { viewModel.useSpellSlot(level, 1) }, "/ $max") } } }
        item { Text("Sorts", style = MaterialTheme.typography.titleMedium) }
        val characterClassRule = rules.firstOrNull { it.id == character.classId }
        val availableSpellIds = PathfinderRulesEngine.availableSpellIds(rules, characterClassRule, character)
        items(rules.filter { it.id in availableSpellIds }) { rule ->
            val known = rule.id in character.knownSpellIds
            val prepared = rule.id in character.preparedSpellIds
            Card { Column(Modifier.padding(12.dp)) { Text(rule.name, style = MaterialTheme.typography.titleMedium); Text(rule.description); Row { FilterChip(known, { viewModel.toggleKnownSpell(rule.id) }, { Text("Connu") }); Spacer(Modifier.width(8.dp)); FilterChip(prepared, { viewModel.togglePreparedSpell(rule.id) }, { Text("Préparé") }, enabled = known) }; RuleSourceButton(rule) } }
        }
        if (character.classAbilities.isNotEmpty() || character.racialAbilities.isNotEmpty()) item { SectionCard("Aptitudes de classe et raciales") { (character.classAbilities + character.racialAbilities).forEach { ability -> Text("${ability.name} — ${ability.used}/${ability.maximumUses ?: "∞"} utilisée(s)"); Row { IconButton({ viewModel.useAbility(ability.id, -1) }) { Icon(Icons.Default.Remove, "Restituer") }; IconButton({ viewModel.useAbility(ability.id, 1) }) { Icon(Icons.Default.Add, "Utiliser") } }; ability.reminder.takeIf { it.isNotBlank() }?.let { Text(it) } } } }
    }
}

@Composable
fun RulesBrowserScreen(viewModel: AppViewModel, padding: PaddingValues) {
    val rules by viewModel.rules.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<RuleCategory?>(null) }
    val filtered = rules.filter { (category == null || it.category == category) && (query.isBlank() || it.name.contains(query, true) || it.description.contains(query, true)) }
    ScreenList(padding) {
        item { OutlinedTextField(query, { query = it }, leadingIcon = { Icon(Icons.Default.Search, null) }, label = { Text("Rechercher hors ligne") }, modifier = Modifier.fillMaxWidth()) }
        item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { FilterChip(category == null, { category = null }, { Text("Tout") }); RuleCategory.entries.forEach { type -> FilterChip(category == type, { category = type }, { Text(type.french()) }) } } }
        item { Text("${filtered.size} règle(s) • disponibles hors connexion") }
        items(filtered, key = { it.id }) { rule ->
            SectionCard(rule.name, Modifier.heightIn(max = 240.dp)) {
                Text(rule.category.french(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(rule.description, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (rule.prerequisites.isNotEmpty()) Text("${rule.prerequisites.size} prérequis/condition(s)", maxLines = 1)
                if (rule.effects.isNotEmpty()) Text("${rule.effects.size} information(s) structurée(s)", maxLines = 1)
                RuleSourceButton(rule)
            }
        }
    }
}

@Composable
fun RuleDetailScreen(viewModel: AppViewModel, ruleId: String, padding: PaddingValues) {
    val rules by viewModel.rules.collectAsState()
    val rule = rules.firstOrNull { it.id == ruleId }
    val navigate = LocalRuleNavigator.current
    val uri = LocalUriHandler.current
    if (rule == null) return ScreenList(padding) { item { EmptyState("Règle introuvable", "Cette fiche n'existe pas dans le pack actif.") } }
    ScreenList(padding) {
        item {
            Text(rule.name, style = MaterialTheme.typography.headlineMedium)
            Text(rule.category.french(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        item { SectionCard("Description") { Text(rule.description) } }
        if (rule.prerequisites.isNotEmpty()) item {
            SectionCard("Conditions et prérequis") {
                rule.prerequisites.forEach { prerequisite ->
                    val manual = prerequisite.type == "manual_review"
                    Text(if (manual) "À vérifier — ${prerequisite.explanation.ifBlank { prerequisite.value }}" else prerequisite.explanation.ifBlank { "${prerequisite.key} ${prerequisite.operator} ${prerequisite.value}" }, color = if (manual) MaterialTheme.colorScheme.error else LocalContentColor.current)
                }
            }
        }
        if (rule.effects.isNotEmpty()) item {
            SectionCard("Informations structurées") {
                rule.effects.toSortedMap().forEach { (key, value) -> Text("${effectLabel(key)} : $value") }
            }
        }
        val related = rule.relatedRuleIds.mapNotNull { id -> rules.firstOrNull { it.id == id } }
        if (related.isNotEmpty()) item {
            SectionCard("Règles liées") {
                related.forEach { relatedRule -> TextButton(onClick = { navigate(relatedRule.id) }) { Text(relatedRule.name) } }
            }
        }
        item {
            SectionCard("Référence Pathfinder-Fr") {
                Text("Consultez la page d'origine pour vérifier la formulation officielle, les exceptions et le contexte complet.")
                OutlinedButton(onClick = { runCatching { uri.openUri(rule.source.url) } }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.OpenInNew, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Ouvrir ${rule.source.name}")
                }
                Text(rule.source.url, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun effectLabel(key: String): String = when {
    key == "ability" -> "Caractéristique associée"
    key == "trainedOnly" -> "Formation nécessaire"
    key == "school" -> "École"
    key == "duration" -> "Durée"
    key == "classSkills" -> "Compétences de classe"
    key == "hitDie" -> "Dé de vie"
    key == "skillPoints" -> "Points de compétence par niveau"
    key == "bab" -> "Progression du BBA"
    key.startsWith("class.") && key.endsWith(".level") -> "Niveau de sort (${key.removePrefix("class.").removeSuffix(".level")})"
    key.startsWith("skill.") && key.endsWith(".racialBonus") -> "Bonus racial de compétence"
    else -> key.replace('.', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
fun NotesScreen(viewModel: AppViewModel, padding: PaddingValues) {
    val sheet by viewModel.selectedCharacter.collectAsState()
    val character = sheet ?: return ScreenList(padding) { item { EmptyState("Aucun personnage", "Sélectionnez une fiche.") } }
    val categories = listOf("Campagne", "Quêtes", "PNJ", "Butin", "Rappels", "Règles maison")
    var category by rememberSaveable { mutableStateOf(categories.first()) }
    var notes by remember(character.id, category, character.notesByCategory) { mutableStateOf(character.notesByCategory[category].orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Supprimer les notes « $category » ?") },
        text = { Text("Le contenu de cette catégorie sera supprimé de la fiche.") },
        confirmButton = { TextButton(onClick = { viewModel.updateCategoryNote(category, ""); notes = ""; confirmDelete = false }) { Text("Supprimer") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
    )
    ScreenList(padding) {
        item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { categories.forEach { item -> FilterChip(category == item, { category = item }, { Text(item) }) } } }
        item { OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, minLines = 14, modifier = Modifier.fillMaxWidth()) }
        item { Button(onClick = { viewModel.updateCategoryNote(category, notes) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("Enregistrer dans $category") } }
        if (character.notesByCategory[category].orEmpty().isNotBlank()) item { OutlinedButton(onClick = { confirmDelete = true }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(8.dp)); Text("Supprimer cette catégorie") } }
    }
}

@Composable
fun ImportExportScreen(viewModel: AppViewModel, padding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingExport by remember { mutableStateOf("") }
    var pastedJson by remember { mutableStateOf("") }
    val pending by viewModel.pendingImport.collectAsState()
    pending?.let { candidate -> AlertDialog(onDismissRequest = viewModel::cancelImport, title = { Text("Confirmer l'import") }, text = { Text("${candidate.preview.characterCount} personnage(s), ${candidate.preview.ruleCount} règle(s). ${candidate.preview.characterCollisions} collision(s) seront importées sous un nouvel identifiant. Pack : ${candidate.preview.rulePackId}. ${candidate.preview.warnings.joinToString()}") }, confirmButton = { TextButton(onClick = viewModel::confirmImport) { Text("Importer atomiquement") } }, dismissButton = { TextButton(onClick = viewModel::cancelImport) { Text("Annuler") } }) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { runCatching { context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { writer -> writer.write(pendingExport) } } }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { scope.launch { runCatching { readBounded(context, it) }.onSuccess(viewModel::prepareImport).onFailure { error -> viewModel.message.value = "Import refusé : ${error.message}" } } }
    }
    ScreenList(padding) {
        item { SectionCard("Sauvegarde complète") { Text("Exporte tous les personnages et la base de règles en JSON lisible et portable."); Button(onClick = { scope.launch { pendingExport = viewModel.exportJson(true); exportLauncher.launch("pathfinder-companion-backup.json") } }, Modifier.fillMaxWidth()) { Icon(Icons.Default.FileUpload, null); Spacer(Modifier.width(8.dp)); Text("Exporter personnages + règles") }; OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/json", "text/plain")) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Importer un fichier JSON") } } }
        item { SectionCard("Personnages uniquement") { Button(onClick = { scope.launch { pendingExport = viewModel.exportJson(false); exportLauncher.launch("pathfinder-characters.json") } }, Modifier.fillMaxWidth()) { Text("Exporter les personnages") } } }
        item { SectionCard("Importer depuis du texte") { OutlinedTextField(pastedJson, { pastedJson = it.take(20_000_000) }, label = { Text("JSON") }, minLines = 5, modifier = Modifier.fillMaxWidth()); Button(onClick = { viewModel.prepareImport(pastedJson) }, enabled = pastedJson.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Analyser avant import") } } }
        item { Text("Sécurité : seuls les formats versionnés sont acceptés, les fichiers sont limités à 20 Mo et aucune donnée n'est envoyée sur Internet.") }
    }
}

private suspend fun readBounded(context: Context, uri: android.net.Uri): String = withContext(Dispatchers.IO) {
    context.contentResolver.openFileDescriptor(uri, "r")?.use { descriptor -> require(descriptor.statSize < 0 || descriptor.statSize <= 20_000_000) { "Fichier supérieur à 20 Mo." } }
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
        val buffer = CharArray(8192); val result = StringBuilder(); var count: Int
        while (reader.read(buffer).also { count = it } >= 0) { if (result.length + count > 20_000_000) error("Fichier supérieur à 20 Mo."); result.append(buffer, 0, count) }
        result.toString()
    } ?: error("Impossible de lire le fichier.")
}

private fun RuleCategory.french() = when (this) { RuleCategory.RACE -> "Races"; RuleCategory.CLASS -> "Classes"; RuleCategory.FEAT -> "Dons"; RuleCategory.SPELL -> "Sorts"; RuleCategory.SKILL -> "Compétences"; RuleCategory.EQUIPMENT, RuleCategory.WEAPON, RuleCategory.ARMOR -> "Équipement"; RuleCategory.CONDITION -> "États"; RuleCategory.ABILITY -> "Aptitudes"; RuleCategory.COMBAT -> "Combat"; RuleCategory.LEVEL_UP -> "Progression"; RuleCategory.ARCHETYPE -> "Archétypes"; RuleCategory.CLASS_PROGRESSION -> "Progression de classe"; RuleCategory.SPELL_LIST -> "Listes de sorts" }
