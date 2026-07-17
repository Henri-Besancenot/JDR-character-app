package fr.pathfinder.companion

import android.app.Application
import fr.pathfinder.companion.data.PathfinderRepository

class PathfinderApplication : Application() {
    val repository: PathfinderRepository by lazy { PathfinderRepository.create(this) }
}

