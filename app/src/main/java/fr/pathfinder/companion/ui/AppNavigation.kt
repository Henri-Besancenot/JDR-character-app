package fr.pathfinder.companion.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.*

private data class TopDestination(val route: String, val label: String, val icon: ImageVector)
private val destinations = listOf(
    TopDestination("characters", "Personnages", Icons.Default.Groups),
    TopDestination("rules", "Règles", Icons.Default.MenuBook),
    TopDestination("settings", "Sauvegarde", Icons.Default.ImportExport),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(viewModel: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination
    val message by viewModel.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(titleFor(current?.route), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (current?.route !in destinations.map { it.route }) IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Default.ArrowBack, "Retour") }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                destinations.forEach { item ->
                    NavigationBarItem(
                        selected = current?.hierarchy?.any { it.route == item.route } == true,
                        onClick = { nav.navigate(item.route) { popUpTo("characters") { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = { Icon(item.icon, item.label) }, label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        CompositionLocalProvider(LocalRuleNavigator provides { ruleId -> nav.navigate("rule/$ruleId") }) {
            NavHost(nav, startDestination = "characters") {
                composable("characters") { CharacterListScreen(viewModel, padding, onCreate = { nav.navigate("create") }, onOpen = { id -> nav.navigate("dashboard/$id") }) }
                composable("create") { CharacterCreationScreen(viewModel, padding, onDone = { id -> nav.navigate("dashboard/$id") { popUpTo("characters") } }) }
                composable("dashboard/{characterId}") { entry -> val id = entry.arguments?.getString("characterId").orEmpty(); LaunchedEffect(id) { viewModel.selectCharacter(id) }; DashboardScreen(viewModel, padding, onNavigate = { route -> nav.navigate("$route/$id") }) }
                composable("levelup/{characterId}") { entry -> CharacterRoute(entry.arguments?.getString("characterId"), viewModel) { LevelUpScreen(viewModel, padding) } }
                composable("combat/{characterId}") { entry -> CharacterRoute(entry.arguments?.getString("characterId"), viewModel) { CombatScreen(viewModel, padding) } }
                composable("inventory/{characterId}") { entry -> CharacterRoute(entry.arguments?.getString("characterId"), viewModel) { InventoryScreen(viewModel, padding) } }
                composable("spells/{characterId}") { entry -> CharacterRoute(entry.arguments?.getString("characterId"), viewModel) { SpellsAbilitiesScreen(viewModel, padding) } }
                composable("notes/{characterId}") { entry -> CharacterRoute(entry.arguments?.getString("characterId"), viewModel) { NotesScreen(viewModel, padding) } }
                composable("rules") { RulesBrowserScreen(viewModel, padding) }
                composable("rule/{ruleId}") { entry -> RuleDetailScreen(viewModel, entry.arguments?.getString("ruleId").orEmpty(), padding) }
                composable("settings") { ImportExportScreen(viewModel, padding) }
            }
        }
    }
}

@Composable
private fun CharacterRoute(id: String?, viewModel: AppViewModel, content: @Composable () -> Unit) {
    LaunchedEffect(id) { id?.let(viewModel::selectCharacter) }
    content()
}

private fun titleFor(route: String?): String = when (route?.substringBefore('/')) {
    "characters" -> "Pathfinder Compagnon"
    "create" -> "Création guidée"
    "dashboard" -> "Fiche de personnage"
    "levelup" -> "Passage de niveau"
    "combat" -> "Mode combat"
    "inventory" -> "Inventaire"
    "spells" -> "Sorts et aptitudes"
    "notes" -> "Notes"
    "rules" -> "Encyclopédie des règles"
    "rule" -> "Fiche de règle"
    "settings" -> "Import et export"
    else -> "Pathfinder Compagnon"
}
