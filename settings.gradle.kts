pluginManagement {
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.android.application") {
                useModule("com.android.tools.build:gradle:${requested.version ?: "8.11.1"}")
            } else if (requested.id.id == "org.jetbrains.kotlin.plugin.compose") {
                useModule("org.jetbrains.kotlin:compose-compiler-gradle-plugin:${requested.version ?: "2.1.21"}")
            } else if (requested.id.id == "org.jetbrains.kotlin.plugin.serialization") {
                useModule("org.jetbrains.kotlin:kotlin-serialization:${requested.version ?: "2.1.21"}")
            } else if (requested.id.id.startsWith("org.jetbrains.kotlin")) {
                useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:${requested.version ?: "2.1.21"}")
            }
        }
    }
    repositories {
        maven { url = uri("third_party/maven") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

gradle.beforeProject {
    buildscript.configurations.configureEach {
        resolutionStrategy.force("com.google.errorprone:error_prone_annotations:2.28.0")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("third_party/maven") }
        google()
        mavenCentral()
    }
}

rootProject.name = "PathfinderCompanion"
include(":app")
include(":rules-importer")
