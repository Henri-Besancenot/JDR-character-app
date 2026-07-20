package fr.pathfinder.companion.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.pathfinder.companion.model.RuleRecord

val LocalRuleNavigator = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
fun ScreenList(padding: PaddingValues, bottomContentPadding: androidx.compose.ui.unit.Dp = 16.dp, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun RuleSourceButton(rule: RuleRecord, modifier: Modifier = Modifier) {
    val navigate = LocalRuleNavigator.current
    TextButton(onClick = { navigate(rule.id) }, modifier = modifier) {
        Icon(Icons.Default.MenuBook, null)
        Spacer(Modifier.width(6.dp))
        Text("Voir la fiche détaillée")
    }
}

@Composable
fun SectionCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun EmptyState(title: String, text: String, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(text, style = MaterialTheme.typography.bodyLarge)
        action?.invoke()
    }
}

fun Int.signed(): String = if (this >= 0) "+$this" else toString()
