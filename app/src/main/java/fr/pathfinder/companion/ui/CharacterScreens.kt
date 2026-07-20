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
import androidx.compose.ui.text.style.TextOverflow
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
    var abilityScoresRolled by remember { mutableStateOf(persistedDraft?.abilityScoresRolled ?: false) }
    var skills by remember { mutableStateOf(persistedDraft?.skillIds ?: emptyList()) }
    var feats by remember { mutableStateOf(persistedDraft?.featIds ?: emptyList()) }
    var spells by remember { mutableStateOf(persistedDraft?.spellIds ?: emptyList()) }
    var otherChoices by remember { mutableStateOf(persistedDraft?.otherChoiceIds ?: emptyList()) }
    var equipment by remember { mutableStateOf(persistedDraft?.equipmentRuleIds ?: emptyList()) }
    var firstHitDieRoll by remember { mutableStateOf(persistedDraft?.firstHitDieRoll) }
    val races = rules.filter { it.category == RuleCategory.RACE }
    val classes = rules.filter { it.category == RuleCategory.CLASS && it.effects["classGroup"] != null }
    val selectedClass = classes.firstOrNull { it.id == classId }
    val selectedArchetype = rules.firstOrNull { it.id == archetypeId && it.category == RuleCategory.ARCHETYPE && it.effects["classId"] == classId }
    val creationClassSkillIds = resolvedClassSkillIds(selectedClass, selectedArchetype)
    val selectedRace = races.firstOrNull { it.id == raceId }
    val hitDie = selectedClass?.effects?.get("hitDie")?.toIntOrNull()?.coerceAtLeast(1) ?: 8
    val classRecommendations = remember(scores, classes) { PathfinderRulesEngine.rankClassRecommendations(scores, classes) }
    val raceRecommendations = remember(scores, selectedClass, rules) { PathfinderRulesEngine.rankRaceRecommendations(scores, selectedClass, rules) }
    val draft = remember(name, raceId, classId, archetypeId, scores, skills, feats, spells, firstHitDieRoll, rules, creationClassSkillIds) {
        val base = CharacterSheet(name = name, raceId = raceId, classId = classId, archetypeId = archetypeId, rulePackId = viewModel.activeRulePackId.value, abilityScores = Ability.entries.map { AbilityScore(it, scores[it] ?: 10) }, firstHitDieRoll = firstHitDieRoll, skillRanks = skills.map { SkillRank(it, 1, classSkill = it in creationClassSkillIds) }, featIds = feats, knownSpellIds = spells)
        selectedClass?.let { PathfinderRulesEngine.calculate(base, it.toCharacterClass(), races.firstOrNull { r -> r.id == raceId }?.toRace(), rules) } ?: base
    }
    val maxSkills = selectedClass?.toCharacterClass()?.let { (it.skillPoints + draft.abilityScores.first { s -> s.ability == Ability.INTELLIGENCE }.modifier).coerceAtLeast(1) } ?: 1
    val creationRequirements = remember(draft, rules) { PathfinderRulesEngine.creationRequirements(draft, rules) }
    val steps = listOf("Caractéristiques", "Affinités de classe", "Classe", "Affinités de race", "Race", "Identité et archétype", "Points de vie", "Compétences", "Dons", "Sorts", "Autres choix", "Équipement", "Validation")

    LaunchedEffect(creationRequirements, maxSkills) {
        val validFeats = feats.filter { it in creationRequirements.eligibleFeatIds }.take(creationRequirements.featChoices)
        val validSpells = spells.filter { it in creationRequirements.eligibleSpellIds }.take(creationRequirements.spellChoices)
        val validOtherChoices = creationRequirements.otherChoiceGroups.flatMap { group ->
            otherChoices.filter { it in group.eligibleRuleIds }.take(group.requiredCount)
        }.distinct().take(creationRequirements.otherChoiceCount)
        val validSkills = skills.take(maxSkills)
        if (validFeats != feats) feats = validFeats
        if (validSpells != spells) spells = validSpells
        if (validOtherChoices != otherChoices) otherChoices = validOtherChoices
        if (validSkills != skills) skills = validSkills
    }

    LaunchedEffect(step, name, raceId, classId, archetypeId, scores, abilityScoresRolled, skills, feats, spells, otherChoices, equipment, firstHitDieRoll) {
        viewModel.saveCreationDraft(
            CharacterCreationDraft(
                step = step,
                name = name,
                raceId = raceId,
                classId = classId,
                archetypeId = archetypeId,
                abilityScores = scores,
                abilityScoresRolled = abilityScoresRolled,
                skillIds = skills,
                featIds = feats,
                spellIds = spells,
                otherChoiceIds = otherChoices,
                equipmentRuleIds = equipment,
                firstHitDieRoll = firstHitDieRoll,
            )
        )
    }

    val creationErrors = PathfinderRulesEngine.validateCreationSelections(draft, rules, feats, spells, otherChoices)
    val finalValid = abilityScoresRolled && name.isNotBlank() && raceId.isNotBlank() && classId.isNotBlank() && firstHitDieRoll in 1..hitDie && skills.size <= maxSkills && creationErrors.isEmpty()
    val valid = when (step) { 0 -> abilityScoresRolled; 1 -> classes.isNotEmpty(); 2 -> classId.isNotBlank(); 3 -> races.isNotEmpty() && classId.isNotBlank(); 4 -> raceId.isNotBlank(); 5 -> name.isNotBlank(); 6 -> firstHitDieRoll in 1..hitDie; steps.lastIndex -> finalValid; else -> true }
    val proceed: () -> Unit = {
        if (step < steps.lastIndex) step++ else viewModel.createCharacter(name, raceId, classId, archetypeId, scores, abilityScoresRolled, skills, feats, spells, otherChoices, rules.filter { it.id in equipment }, firstHitDieRoll!!, onDone)
    }

    Box(Modifier.fillMaxSize()) {
    ScreenList(padding, bottomContentPadding = 96.dp) {
        item {
            LinearProgressIndicator(progress = { (step + 1f) / steps.size }, modifier = Modifier.fillMaxWidth())
            Text("Étape ${step + 1}/${steps.size} — ${steps[step]}", style = MaterialTheme.typography.titleMedium)
        }
        when (step) {
            0 -> {
                item {
                    Text("Méthode : lancez 4d6 et gardez les 3 meilleurs dés pour chaque caractéristique.")
                    OutlinedButton(onClick = { scores = Ability.entries.associateWith { PathfinderRulesEngine.rollAbilityScore() }; abilityScoresRolled = true }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Casino, null); Spacer(Modifier.width(8.dp)); Text("Lancer les six caractéristiques") }
                    if (!abilityScoresRolled) Text("Lancez les caractéristiques pour débloquer les recommandations.", color = MaterialTheme.colorScheme.error)
                }
                items(Ability.entries) { ability ->
                    SectionCard(ability.label()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { scores = scores + (ability to ((scores[ability] ?: 10) - 1).coerceAtLeast(3)) }) { Icon(Icons.Default.Remove, "Réduire") }
                            Text("${scores[ability]}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                            Text("Mod ${Math.floorDiv((scores[ability] ?: 10) - 10, 2).signed()}")
                            IconButton(onClick = { scores = scores + (ability to ((scores[ability] ?: 10) + 1).coerceAtMost(20)) }) { Icon(Icons.Default.Add, "Augmenter") }
                        }
                    }
                }
            }
            1 -> {
                item { Text("Ces affinités sont des conseils : elles ne sélectionnent ni ne masquent aucune classe.") }
                if (classRecommendations.isEmpty()) item { EmptyState("Classes introuvables", "Importez un pack contenant des classes pour poursuivre. Le brouillon est conservé.") }
                items(classRecommendations, key = { it.ruleId }) { recommendation -> RecommendationCard(recommendation, rules.firstOrNull { it.id == recommendation.ruleId }) }
            }
            2 -> {
                listOf(
                    "core" to "Classes de base",
                    "supplemental" to "Classes supplémentaires",
                    "hybrid" to "Classes hybrides",
                    "occult" to "Classes occultes",
                ).forEach { (group, label) ->
                    val groupedClasses = classes.filter { it.effects["classGroup"] == group }.sortedBy { it.name }
                    if (groupedClasses.isNotEmpty()) item { Text(label, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
                    items(groupedClasses, key = { it.id }) { rule ->
                        SelectableRule(rule, classId == rule.id) {
                            if (classId != rule.id) {
                                classId = rule.id
                                archetypeId = null
                                firstHitDieRoll = null
                            }
                        }
                    }
                }
            }
            3 -> {
                item { Text("Affinités raciales pour vos caractéristiques et la classe ${selectedClass?.name ?: "sélectionnée"}. Renforcement, compensation et compromis sont distingués.") }
                if (raceRecommendations.isEmpty()) item { EmptyState("Races introuvables", "Importez un pack contenant des races pour poursuivre. Le brouillon est conservé.") }
                items(raceRecommendations, key = { it.ruleId }) { recommendation -> RecommendationCard(recommendation, rules.firstOrNull { it.id == recommendation.ruleId }) }
            }
            4 -> items(races, key = { it.id }) { rule -> SelectableRule(rule, raceId == rule.id) { if (raceId != rule.id) raceId = rule.id } }
            5 -> {
                item { OutlinedTextField(name, { name = it }, label = { Text("Nom du personnage") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { Text("Archétype de ${selectedClass?.name ?: "la classe"}", style = MaterialTheme.typography.titleLarge) }
                item { SelectableBaseClass(selectedClass, archetypeId == null) { archetypeId = null } }
                val compatibleArchetypes = rules.filter { it.category == RuleCategory.ARCHETYPE && it.effects["classId"] == classId }.sortedBy { it.name }
                if (compatibleArchetypes.isEmpty()) item { Text("Aucun archétype relié à cette classe dans le pack. La classe de base reste sélectionnée.") }
                items(compatibleArchetypes, key = { it.id }) { rule -> SelectableRule(rule, archetypeId == rule.id) { archetypeId = rule.id } }
            }
            6 -> {
                item {
                    SectionCard("Premier dé de vie (d$hitDie)") {
                        Text("Lancez 1d$hitDie. Ce résultat remplace le maximum du dé de vie au niveau 1 ; le modificateur de Constitution est ajouté une seule fois.")
                        Button(onClick = { firstHitDieRoll = kotlin.random.Random.nextInt(1, hitDie + 1) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Casino, null); Spacer(Modifier.width(8.dp)); Text("Lancer 1d$hitDie") }
                        Text(firstHitDieRoll?.let { "Résultat : $it" } ?: "Aucun résultat enregistré.", style = MaterialTheme.typography.titleMedium)
                        selectedClass?.let { RuleSourceButton(it) }
                    }
                }
            }
            7 -> {
                item { Text("Choisissez jusqu'à $maxSkills compétence(s) à 1 rang.") }
                val skillRules = rules.filter { it.category == RuleCategory.SKILL }.sortedWith(compareByDescending<RuleRecord> { it.id in creationClassSkillIds }.thenBy { it.name })
                items(skillRules) { rule -> CheckRule(rule, rule.id in skills, skills.size < maxSkills || rule.id in skills, if (rule.id in creationClassSkillIds) "Compétence de classe : bonus de +3 dès le premier rang." else "Compétence hors classe.") { skills = skills.toggle(rule.id) } }
            }
            8 -> {
                item { Text("Choisissez exactement ${creationRequirements.featChoices} don(s). Seuls les dons dont les prérequis sont satisfaits sont activés.") }
                items(rules.filter { it.category == RuleCategory.FEAT }) { rule ->
                    val eligible = rule.id in creationRequirements.eligibleFeatIds
                    CheckRule(rule, rule.id in feats, eligible && (feats.size < creationRequirements.featChoices || rule.id in feats), if (eligible) "" else PathfinderRulesEngine.unmetPrerequisites(rule, draft).joinToString()) { feats = feats.toggle(rule.id) }
                }
            }
            9 -> {
                val available = rules.filter { it.id in creationRequirements.eligibleSpellIds }
                if (creationRequirements.spellChoices == 0) item { EmptyState("Pas de sorts requis", "Cette classe ne demande aucun choix de sort au niveau 1 dans le pack actuel.") }
                else item { Text("Choisissez exactement ${creationRequirements.spellChoices} sort(s).") }
                if (creationRequirements.spellChoices > 0 && available.isEmpty()) item { EmptyState("Sorts requis introuvables", "Le pack actif demande des sorts mais ne fournit aucune option éligible.") }
                items(available) { rule -> CheckRule(rule, rule.id in spells, spells.size < creationRequirements.spellChoices || rule.id in spells) { spells = spells.toggle(rule.id) } }
            }
            10 -> {
                if (creationRequirements.otherChoiceGroups.isEmpty()) item { EmptyState("Aucun autre choix requis", "Le pack actif ne déclare pas d'autre choix structurel obligatoire au niveau 1.") }
                creationRequirements.otherChoiceGroups.forEach { group ->
                    item { Text("${group.sourceRuleName} : choisissez exactement ${group.requiredCount} option(s).", style = MaterialTheme.typography.titleMedium) }
                    val groupRules = rules.filter { it.id in group.eligibleRuleIds }
                    if (group.requiredCount > 0 && groupRules.isEmpty()) item { EmptyState("Options requises introuvables", "${group.sourceRuleName} demande un choix, mais aucune option éligible n'est disponible.") }
                    items(groupRules, key = { "${group.sourceRuleId}:${it.id}" }) { rule ->
                        val selectedInGroup = otherChoices.count { it in group.eligibleRuleIds }
                        val enabled = rule.id in otherChoices || (selectedInGroup < group.requiredCount && otherChoices.size < creationRequirements.otherChoiceCount)
                        CheckRule(rule, rule.id in otherChoices, enabled) { otherChoices = otherChoices.toggle(rule.id) }
                    }
                }
            }
            11 -> items(rules.filter { it.category in setOf(RuleCategory.EQUIPMENT, RuleCategory.WEAPON, RuleCategory.ARMOR) }) { rule -> CheckRule(rule, rule.id in equipment, true) { equipment = equipment.toggle(rule.id) } }
            12 -> item {
                SectionCard("Résumé") {
                    Text("$name • ${selectedRace?.name} • ${selectedClass?.name}")
                    Text("Premier d$hitDie : ${firstHitDieRoll ?: "non lancé"} • PV ${draft.derived.maxHp} • CA ${draft.derived.armorClass} • Initiative ${draft.derived.initiative.signed()}")
                    Text("Compétences : ${skills.size} • Dons : ${feats.size}/${creationRequirements.featChoices} • Sorts : ${spells.size}/${creationRequirements.spellChoices} • Autres choix : ${otherChoices.size}/${creationRequirements.otherChoiceCount} • Objets : ${equipment.size}")
                    if (classRecommendations.firstOrNull { it.ruleId == classId }?.requiresManualReview == true || raceRecommendations.firstOrNull { it.ruleId == raceId }?.requiresManualReview == true) Text("Certaines affinités demandent une vérification manuelle de la source.", color = MaterialTheme.colorScheme.error)
                    Text("Les valeurs sont calculées par le moteur local à partir du pack actif.")
                }
            }
        }
    }
        Surface(Modifier.align(Alignment.BottomCenter).padding(padding).padding(horizontal = 16.dp, vertical = 8.dp), tonalElevation = 6.dp, shadowElevation = 6.dp, shape = MaterialTheme.shapes.large) {
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { step-- }, enabled = step > 0, modifier = Modifier.weight(1f)) { Text("Précédent") }
                Button(onClick = proceed, enabled = valid, modifier = Modifier.weight(1f)) { Text(if (step == steps.lastIndex) "Créer" else "Confirmer") }
            }
        }
    }
}

@Composable
private fun RecommendationCard(recommendation: PathfinderRulesEngine.FitRecommendation, rule: RuleRecord?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(recommendation.ruleName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                AssistChip(
                    onClick = {},
                    label = { Text(if (recommendation.requiresManualReview) "À vérifier" else "Affinité ${recommendation.score.signed()}") },
                    enabled = false,
                )
            }
            recommendation.reasons.forEach { reason ->
                val label = when (reason.type) {
                    PathfinderRulesEngine.FitReasonType.REINFORCES -> "Renforce"
                    PathfinderRulesEngine.FitReasonType.MITIGATES -> "Compense"
                    PathfinderRulesEngine.FitReasonType.TRADEOFF -> "Compromis"
                    PathfinderRulesEngine.FitReasonType.MANUAL_REVIEW -> "Vérification manuelle"
                }
                Text("• $label — ${reason.explanation}")
            }
            rule?.let { RuleSourceButton(it) }
        }
    }
}

@Composable
private fun SelectableRule(rule: RuleRecord, selected: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { Text(rule.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis); if (selected) Text("Sélectionné", color = MaterialTheme.colorScheme.primary); Text(rule.description, maxLines = 3, overflow = TextOverflow.Ellipsis); RuleSourceButton(rule) }
    }
}

@Composable
private fun SelectableBaseClass(rule: RuleRecord?, selected: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Classe de base${rule?.name?.let { " — $it" }.orEmpty()}", style = MaterialTheme.typography.titleMedium)
            Text("Ne pas appliquer d’archétype.")
            if (selected) Text("Sélectionnée", color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun CheckRule(rule: RuleRecord, checked: Boolean, enabled: Boolean, reason: String = "", onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, { onClick() }, enabled = enabled)
                Column(Modifier.weight(1f)) { Text(rule.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(rule.description, maxLines = 3, overflow = TextOverflow.Ellipsis); if (reason.isNotBlank()) Text("Prérequis : $reason", color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis) }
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
