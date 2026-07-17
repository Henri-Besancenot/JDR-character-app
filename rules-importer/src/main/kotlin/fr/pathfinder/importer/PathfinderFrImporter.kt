package fr.pathfinder.importer

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.text.Normalizer

class PathfinderFrImporter(
    private val fetch: (String) -> Document = { url ->
        Jsoup.connect(url)
            .userAgent("PathfinderCompanionImporter/1.0 (+local personal rules database)")
            .timeout(30_000)
            .get()
    },
) {
    fun import(manifest: ImportManifest): ImportedRulePack {
        val warnings = mutableListOf<String>()
        val rules = manifest.pages.flatMap { page ->
            runCatching {
                val index = fetch(page.url)
                val discovered = if (page.discoverRuleLinks) discover(page, index) else emptyList()
                if (discovered.isEmpty()) listOf(parse(page, index)) else discovered.map { child -> parse(child, fetch(child.url)) }
            }.onFailure { warnings += "${page.url}: ${it.message}" }.getOrDefault(emptyList())
        }.distinctBy { it.id }
        val knownIds = rules.map { it.id }.toSet()
        val normalizedRules = rules.map { rule -> rule.copy(relatedRuleIds = rule.relatedRuleIds.filter { it in knownIds }.distinct()) }
        manifest.pages.map { it.category.uppercase() }.distinct().forEach { category ->
            val count = normalizedRules.count { it.category == category }
            if (count < manifest.minimumRulesPerCategory) warnings += "$category: $count règle(s), minimum ${manifest.minimumRulesPerCategory}"
        }
        require(!manifest.strict || warnings.isEmpty()) { "Strict import failed: ${warnings.joinToString()}" }
        return ImportedRulePack(packId = manifest.packId, packVersion = manifest.packVersion, rules = normalizedRules, warnings = warnings)
    }

    fun discover(index: ImportPage, document: Document): List<ImportPage> {
        val content = document.selectFirst("#PageContentDiv, #content, main, article") ?: document.body()
        return content.select("a[href]").mapNotNull { link ->
        val absolute = link.absUrl("href").substringBefore('#')
        if (!absolute.startsWith("https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG", true) || absolute.equals(index.url, true)) return@mapNotNull null
        val slug = absolute.substringAfterLast('/').substringBefore(".ashx").lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        if (slug.isBlank()) null else ImportPage("${index.category.lowercase()}-$slug", index.category, absolute, link.text().trim().ifBlank { null })
        }.distinctBy { it.url }.take(10_000)
    }

    fun parse(page: ImportPage, document: Document): ImportedRule {
        require(page.url.startsWith("https://www.pathfinder-fr.org/", ignoreCase = true)) { "Only Pathfinder-Fr HTTPS pages are accepted." }
        document.select("script, style, nav, footer, .menu, #MenuDiv").remove()
        val title = page.nameOverride ?: document.selectFirst("h1")?.text()?.trim().orEmpty().ifBlank { document.title().substringBefore(" - ").trim() }
        require(title.isNotBlank()) { "Missing rule title" }
        val content = document.selectFirst("#PageContentDiv, #content, main, article") ?: document.body()
        val description = content.text().replace(Regex("\\s+"), " ").trim().take(60_000)
        require(description.isNotBlank()) { "Missing rule description" }
        val prerequisiteText = content.select("tr, p, li").map { it.text() }
            .firstOrNull { it.contains("Conditions", true) || it.contains("Prérequis", true) }
        val prerequisites = prerequisiteText?.let(::parsePrerequisites) ?: emptyList()
        val effects = parseEffects(page.category.uppercase(), title, content.text(), labelledFields(content))
        val related = content.select("a[href]").mapNotNull { link ->
            val href = link.absUrl("href").substringBefore('#')
            if (!href.startsWith("https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG", true)) null
            else href.substringAfterLast('/').substringBefore(".ashx").asciiSlug().takeIf { it.isNotBlank() }
        }
        return ImportedRule(page.id, page.category.uppercase(), title, description, prerequisites, effects, related, ImportedRuleSource(url = page.url))
    }

    private fun labelledFields(content: org.jsoup.nodes.Element): Map<String, String> = buildMap {
        content.select("tr").forEach { row ->
            val cells = row.select("th,td")
            if (cells.size >= 2) put(cells[0].text().normalized(), cells.drop(1).joinToString(" ") { it.text() }.trim())
        }
        content.select("dt").forEach { term -> term.nextElementSibling()?.takeIf { it.tagName() == "dd" }?.let { put(term.text().normalized(), it.text().trim()) } }
        content.select("p").forEach { paragraph ->
            val text = paragraph.text()
            val separator = text.indexOf(':')
            if (separator in 1..80) putIfAbsent(text.take(separator).normalized(), text.drop(separator + 1).trim())
        }
    }

    private fun parsePrerequisites(text: String): List<ImportedPrerequisite> {
        val result = mutableListOf<ImportedPrerequisite>()
        val normalized = text.normalized()
        val abilities = mapOf("for" to "STRENGTH", "dex" to "DEXTERITY", "con" to "CONSTITUTION", "int" to "INTELLIGENCE", "sag" to "WISDOM", "cha" to "CHARISMA")
        abilities.forEach { (token, key) ->
            Regex("(?:^|[^a-z])$token(?:ce|terite|stitution|elligence|esse|risme)?\\s*(\\d+)").find(normalized)?.groupValues?.get(1)?.let {
                result += ImportedPrerequisite("ability", key, ">=", it, "$key $it")
            }
        }
        Regex("(?:bba|bonus de base a l.attaque)\\s*\\+?(\\d+)").find(normalized)?.groupValues?.get(1)?.let {
            result += ImportedPrerequisite("bab", "bab", ">=", it, "BBA +$it")
        }
        Regex("niveau(?: de personnage)?\\s*(\\d+)").find(normalized)?.groupValues?.get(1)?.let {
            result += ImportedPrerequisite("level", "level", ">=", it, "Niveau $it")
        }
        if (result.isEmpty()) result += ImportedPrerequisite(key = "source_text", value = text.take(2_000), explanation = "À valider manuellement : ${text.take(500)}")
        return result
    }

    private fun parseEffects(category: String, title: String, rawText: String, fields: Map<String, String>): Map<String, String> {
        val effects = mutableMapOf<String, String>()
        val text = rawText.normalized()
        fun field(vararg labels: String) = fields.entries.firstOrNull { entry -> labels.any { entry.key.contains(it) } }?.value
        fun integer(value: String?) = value?.let { Regex("[-+]?\\d+").find(it)?.value }
        fun decimal(value: String?) = value?.let { Regex("\\d+(?:[.,]\\d+)?").find(it)?.value?.replace(',', '.') }
        when (category) {
            "RACE" -> {
                integer(field("vitesse"))?.let { effects["speed"] = it }
                mapOf("force" to "STRENGTH", "dexterite" to "DEXTERITY", "constitution" to "CONSTITUTION", "intelligence" to "INTELLIGENCE", "sagesse" to "WISDOM", "charisme" to "CHARISMA").forEach { (label, key) ->
                    Regex("([+-]\\d+)\\s+(?:en |a la )?$label|$label\\s*([+-]\\d+)").find(text)?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.let { effects["ability.$key"] = it }
                }
            }
            "CLASS" -> {
                Regex("d(?:e|es)?\\s*(\\d+)|d(\\d+)").find(field("de de vie", "des de vie", "dv")?.normalized().orEmpty())?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.let { effects["hitDie"] = it }
                integer(field("points de competence", "rangs de competence"))?.let { effects["skillPoints"] = it }
                effects["bab"] = when { text.contains("bonus de base a l attaque eleve") || text.contains("progression rapide") -> "full"; text.contains("progression moyenne") -> "three_quarter"; else -> "half" }
                val saves = buildList { if (text.contains("vigueur") && text.contains("bon")) add("fortitude"); if (text.contains("reflexes") && text.contains("bon")) add("reflex"); if (text.contains("volonte") && text.contains("bon")) add("will") }
                if (saves.isNotEmpty()) effects["goodSaves"] = saves.joinToString(",")
                when { text.contains("sorts profanes") && text.contains("intelligence") -> effects["spellcasting"] = "arcane_int"; text.contains("sorts divins") && text.contains("sagesse") -> effects["spellcasting"] = "divine_wis"; text.contains("charisme") && text.contains("lanceur de sorts") -> effects["spellcasting"] = "spontaneous_cha" }
                val identity = title.normalized()
                effects["spellLevelKey"] = when {
                    "alchimiste" in identity -> "alchemistLevel"
                    "magicien" in identity -> "wizardLevel"
                    "pretre" in identity -> "clericLevel"
                    "druide" in identity -> "druidLevel"
                    "ensorceleur" in identity -> "sorcererLevel"
                    else -> effects["spellLevelKey"] ?: ""
                }
                if (effects["spellLevelKey"].isNullOrBlank()) effects.remove("spellLevelKey")
            }
            "SKILL" -> mapOf("force" to "STRENGTH", "dexterite" to "DEXTERITY", "constitution" to "CONSTITUTION", "intelligence" to "INTELLIGENCE", "sagesse" to "WISDOM", "charisme" to "CHARISMA").entries.firstOrNull { field("caracteristique")?.normalized()?.contains(it.key) == true }?.let { effects["ability"] = it.value }
            "SPELL" -> {
                field("ecole")?.let { effects["school"] = it }; field("duree")?.let { effects["duration"] = it }
                field("niveau")?.normalized()?.let { levels ->
                    mapOf("magicien" to "wizardLevel", "ensorceleur" to "sorcererLevel", "pretre" to "clericLevel", "druide" to "druidLevel", "alchimiste" to "alchemistLevel").forEach { (name, key) -> Regex("$name\\s*(\\d+)").find(levels)?.groupValues?.get(1)?.let { effects[key] = it } }
                }
            }
            "WEAPON" -> { field("degats")?.let { Regex("\\d+d\\d+").find(it.lowercase())?.value }?.let { effects["damage"] = it }; decimal(field("prix", "cout"))?.let { effects["priceGp"] = it }; decimal(field("poids"))?.let { effects["weight"] = it } }
            "ARMOR" -> { integer(field("bonus d armure", "bonus a la ca"))?.let { effects["armorBonus"] = it.trimStart('+') }; integer(field("bonus de dexterite maximal"))?.let { effects["maxDex"] = it.trimStart('+') }; integer(field("malus d armure"))?.let { effects["penalty"] = if (it.startsWith("-")) it else "-$it" }; integer(field("echec des sorts"))?.let { effects["spellFailure"] = it }; decimal(field("prix", "cout"))?.let { effects["priceGp"] = it }; decimal(field("poids"))?.let { effects["weight"] = it } }
            "EQUIPMENT" -> { decimal(field("prix", "cout"))?.let { effects["priceGp"] = it }; decimal(field("poids"))?.let { effects["weight"] = it }; if (text.contains("usage unique") || text.contains("consommable") || title.normalized().contains("potion")) effects["consumable"] = "true" }
            "CLASS_PROGRESSION" -> { Regex("niveau\\s*(\\d+)").find(text)?.groupValues?.get(1)?.let { effects["level"] = it } }
            else -> Unit
        }
        return effects
    }

    private fun String.normalized(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9+%-]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    private fun String.asciiSlug(): String = normalized().replace(Regex("[^a-z0-9]+"), "-").trim('-')
}
