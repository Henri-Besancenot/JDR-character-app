package fr.pathfinder.importer

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

fun main(args: Array<String>) {
    require(args.size == 2) { "Usage: rules-importer <manifest.json> <output.json>" }
    val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    val manifestFile = File(args[0]).canonicalFile
    val outputFile = File(args[1]).canonicalFile
    require(manifestFile.isFile) { "Manifest not found: $manifestFile" }
    require(outputFile.parentFile?.let { it.exists() || it.mkdirs() } != false) { "Cannot create output directory" }
    val manifest = json.decodeFromString<ImportManifest>(manifestFile.readText())
    require(manifest.pages.isNotEmpty()) { "Manifest contains no pages" }
    val imported = PathfinderFrImporter().import(manifest)
    val digest = MessageDigest.getInstance("SHA-256").digest(json.encodeToString(imported.rules).toByteArray()).joinToString("") { "%02x".format(it) }
    val pack = imported.copy(contentSha256 = digest)
    outputFile.writeText(json.encodeToString(pack))
    println("Imported ${pack.rules.size}/${manifest.pages.size} pages to $outputFile (${pack.warnings.size} warning(s)).")
}
