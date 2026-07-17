package fr.pathfinder.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.pathfinder.companion.ui.AppNavigation
import fr.pathfinder.companion.ui.AppViewModel
import fr.pathfinder.companion.ui.AppViewModelFactory
import fr.pathfinder.companion.ui.theme.PathfinderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PathfinderTheme {
                val app = application as PathfinderApplication
                val viewModel: AppViewModel = viewModel(factory = AppViewModelFactory(app.repository))
                AppNavigation(viewModel)
            }
        }
    }
}

