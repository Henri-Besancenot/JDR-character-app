package fr.pathfinder.importer

import kotlinx.serialization.Serializable

@Serializable
data class ImportPage(
    val id: String,
    val category: String,
    val url: String,
    val nameOverride: String? = null,
    val discoverRuleLinks: Boolean = false,
    val crawlDepth: Int = 1,
    val maxPages: Int = 10_000,
)

@Serializable
data class ImportManifest(
    val packId: String,
    val packVersion: Int = 1,
    val pages: List<ImportPage>,
    val strict: Boolean = true,
    val minimumRulesPerCategory: Int = 1,
)

@Serializable
data class ImportedPrerequisite(val type: String = "manual_review", val key: String, val operator: String = "text", val value: String, val explanation: String)

@Serializable
data class ImportedRuleSource(val name: String = "Pathfinder-Fr", val url: String)

@Serializable
data class ImportedRule(
    val id: String,
    val category: String,
    val name: String,
    val description: String,
    val prerequisites: List<ImportedPrerequisite> = emptyList(),
    val effects: Map<String, String> = emptyMap(),
    val relatedRuleIds: List<String> = emptyList(),
    val source: ImportedRuleSource,
)

@Serializable
data class ImportedRulePack(
    val kind: String = "pathfinder_rule_pack",
    val formatVersion: Int = 1,
    val packId: String,
    val packVersion: Int,
    val generatedAt: Long = System.currentTimeMillis(),
    val rules: List<ImportedRule>,
    val contentSha256: String = "",
    val warnings: List<String> = emptyList(),
)
