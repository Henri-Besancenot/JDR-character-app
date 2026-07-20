package fr.pathfinder.importer

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

fun main(args: Array<String>) {
    require(args.size == 2 || (args.size == 3 && args[0] == "--wiki-dir")) { "Usage: rules-importer <manifest.json> <output.json> | --wiki-dir <wiki-repository> <output.json>" }
    val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    val digestJson = Json { encodeDefaults = true }
    val localWiki = args.firstOrNull() == "--wiki-dir"
    val inputFile = File(args[if (localWiki) 1 else 0]).canonicalFile
    val outputFile = File(args[if (localWiki) 2 else 1]).canonicalFile
    require(outputFile.parentFile?.let { it.exists() || it.mkdirs() } != false) { "Cannot create output directory" }
    val imported = if (localWiki) {
        PathfinderFrImporter().importWikiDirectory(inputFile)
    } else {
        require(inputFile.isFile) { "Manifest not found: $inputFile" }
        val manifest = json.decodeFromString<ImportManifest>(inputFile.readText())
        require(manifest.pages.isNotEmpty()) { "Manifest contains no pages" }
        PathfinderFrImporter().import(manifest)
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(digestJson.encodeToString(imported.rules).toByteArray()).joinToString("") { "%02x".format(it) }
    val pack = imported.copy(contentSha256 = digest)
    outputFile.writeText(json.encodeToString(pack))
    println("Imported ${pack.rules.size} rules to $outputFile (${pack.warnings.size} warning(s)).")
}
