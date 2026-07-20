package fr.pathfinder.importer

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.text.Normalizer

class PathfinderFrImporter(
    private val fetch: (String) -> Document = ::fetchPathfinderDocument,
) {
    fun import(manifest: ImportManifest): ImportedRulePack {
        val warnings = mutableListOf<String>()
        val rules = manifest.pages.flatMap { page ->
            runCatching {
                if (page.discoverRuleLinks) crawl(page, warnings) else parseAll(page, fetch(page.url))
            }.onFailure { warnings += "${page.url}: ${it.message}" }.getOrDefault(emptyList())
        }.distinctBy { it.id }
        return finalizePack(manifest, rules, warnings)
    }

    fun importWikiDirectory(root: File, packId: String = "pathfinder-fr-complet", packVersion: Int = 1): ImportedRulePack {
        val wikiRoot = File(root, "Pathfinder-RPG").canonicalFile
        require(wikiRoot.isDirectory) { "Pathfinder-RPG directory not found in $root" }
        val warnings = mutableListOf<String>()
        val rules = wikiRoot.listFiles { file -> file.isFile && file.extension.equals("txt", true) }.orEmpty()
            .sortedBy { it.name.lowercase() }
            .flatMap { file ->
                runCatching { parseRawWikiFile(file) }
                    .onFailure { warnings += "${file.name}: ${it.message}" }
                    .getOrDefault(emptyList())
            }.distinctBy { it.id }
        val categories = listOf("RACE", "CLASS", "FEAT", "SPELL", "SKILL", "CONDITION")
        return finalizePack(ImportManifest(packId, packVersion, emptyList(), strict = false), rules, warnings).let { pack ->
            val coverageWarnings = categories.mapNotNull { category ->
                val count = pack.rules.count { it.category == category }
                "$category: $count règle(s)".takeIf { count == 0 }
            }
            pack.copy(warnings = pack.warnings + coverageWarnings)
        }
    }

    private fun finalizePack(manifest: ImportManifest, rules: List<ImportedRule>, warnings: MutableList<String>): ImportedRulePack {
        val knownIds = rules.map { it.id }.toSet()
        val idBySlug = rules.associateBy({ it.id.substringAfter('-') }, { it.id })
        val skillsBySlug = rules.filter { it.category == "SKILL" }.associateBy { it.name.asciiSlug() }
        val classesByAlias = buildMap {
            rules.filter { it.category == "CLASS" }.forEach { rule ->
                val nameAlias = rule.name.classAlias()
                put(nameAlias, rule)
                if ("-aussi-appele-" in nameAlias) put(nameAlias.substringBefore("-aussi-appele-"), rule)
                put(rule.id.removePrefix("class-").classAlias(), rule)
            }
        }
        val normalizedRules = rules.map { rule ->
            val effects = rule.effects.toMutableMap()
            effects.remove("classSkillNames")?.split(',')?.map(String::trim)?.filter(String::isNotBlank)?.let { requested ->
                val matches = requested.flatMap { name ->
                    skillsBySlug.filterKeys { slug -> slug == name || (name.startsWith("connaissances") && slug.startsWith("connaissances")) }.values
                }.map { it.id }.distinct()
                if (matches.isNotEmpty()) effects["classSkills"] = matches.joinToString(",")
            }
            effects.remove("classSkillAddNames")?.split(',')?.map(String::trim)?.filter(String::isNotBlank)?.let { requested ->
                val matches = requested.flatMap { name ->
                    skillsBySlug.filterKeys { slug -> slug == name || (name.startsWith("connaissances") && slug.startsWith("connaissances")) }.values
                }.map { it.id }.distinct()
                if (matches.isNotEmpty()) effects["classSkillAdds"] = matches.joinToString(",")
            }
            effects.remove("classSkillRemoveNames")?.split(',')?.map(String::trim)?.filter(String::isNotBlank)?.let { requested ->
                val matches = requested.flatMap { name ->
                    skillsBySlug.filterKeys { slug -> slug == name || (name.startsWith("connaissances") && slug.startsWith("connaissances")) }.values
                }.map { it.id }.distinct()
                if (matches.isNotEmpty()) effects["classSkillRemoves"] = matches.joinToString(",")
            }
            effects.remove("classSkillText")?.normalized()?.let { skillText ->
                val matches = skillsBySlug.filterKeys { slug -> Regex("(?:^|[^a-z])${Regex.escape(slug.replace('-', ' '))}(?:[^a-z]|$)").containsMatchIn(skillText.replace('-', ' ')) }.values.map { it.id }.distinct()
                if (matches.isNotEmpty()) effects["classSkills"] = (effects["classSkills"].orEmpty().split(',') + matches).map(String::trim).filter(String::isNotBlank).distinct().joinToString(",")
            }
            effects.remove("classSkillAddText")?.normalized()?.let { skillText ->
                val matches = skillsBySlug.filterKeys { slug -> Regex("(?:^|[^a-z])${Regex.escape(slug.replace('-', ' '))}(?:[^a-z]|$)").containsMatchIn(skillText.replace('-', ' ')) }.values.map { it.id }.distinct()
                if (matches.isNotEmpty()) {
                    effects["classSkillAdds"] = matches.joinToString(",")
                    effects["classSkills"] = (effects["classSkills"].orEmpty().split(',') + matches).map(String::trim).filter(String::isNotBlank).distinct().joinToString(",")
                }
            }
            val classSkillRemovals = effects.remove("classSkillRemoveText")?.normalized()?.let { skillText ->
                skillsBySlug.filterKeys { slug -> Regex("(?:^|[^a-z])${Regex.escape(slug.replace('-', ' '))}(?:[^a-z]|$)").containsMatchIn(skillText.replace('-', ' ')) }
                    .values.map { it.id }.distinct()
            }.orEmpty()
            if (classSkillRemovals.isNotEmpty()) effects["classSkillRemoves"] = classSkillRemovals.joinToString(",")
            effects.keys.filter { it.startsWith("racialSkillBonus.") }.forEach { key ->
                val slug = key.substringAfter("racialSkillBonus.")
                val skill = skillsBySlug[slug]
                    ?: skillsBySlug.entries.filter { (candidate, _) -> slug.startsWith("$candidate-") }.maxByOrNull { it.key.length }?.value
                skill?.let { effects["skill.${it.id}.racialBonus"] = effects.getValue(key) }
                effects.remove(key)
            }
            effects.keys.filter { it.startsWith("class.") && it.endsWith(".level") }.forEach { key ->
                val label = key.removePrefix("class.").removeSuffix(".level")
                if (label.classAlias() == "sahir-afiyun") {
                    effects["spellList.sahir-afiyun.level"] = effects.getValue(key)
                    effects.remove(key)
                } else {
                    resolveSpellClasses(label, classesByAlias).forEach { classRule -> effects["class.${classRule.id}.level"] = effects.getValue(key) }
                }
            }
            effects.remove("parentClassAlias")?.let { parentAlias ->
                val normalizedAlias = parentAlias.classAlias()
                val parent = classesByAlias[normalizedAlias]
                    ?: classesByAlias[normalizedAlias.removeSuffix("s")]
                    ?: classesByAlias.entries.firstOrNull { (alias, _) -> alias.replace("-", "") == normalizedAlias.replace("-", "") }?.value
                parent?.let { effects["classId"] = it.id }
            }
            if (rule.category == "CLASS") {
                if (effects.remove("classSkillAll") == "true") effects["classSkills"] = skillsBySlug.values.joinToString(",") { it.id }
                if (effects["classSkills"].isNullOrBlank()) {
                    val description = rule.description.normalized()
                    val positiveSkillText = buildList {
                        rule.description.split(Regex("[.!?]")).forEach { sentence ->
                            val normalizedSentence = sentence.normalized()
                            if (!normalizedSentence.contains("competence de classe") && !normalizedSentence.contains("competences de classe")) return@forEach
                            val positive = if (normalizedSentence.contains(" mais ")) normalizedSentence.substringAfterLast(" mais ") else normalizedSentence
                            val isNegativeOnly = Regex("\\b(?:ne|n) .{0,120} (?:pas|plus)\\b").containsMatchIn(positive)
                            if (!isNegativeOnly) add(positive)
                        }
                        Regex("competence de classe (.{1,300}?)(?:sorts supplementaires|dons supplementaires|pouvoirs|arcane)").findAll(description).forEach { add(it.groupValues[1]) }
                        Regex("voici les competences de classe.{0,120}? (.{1,1600}?)(?:de plus|rangs de competence|caracteristiques de classe)").findAll(description).forEach { add(it.groupValues[1]) }
                    }.joinToString(" ")
                    val matches = skillsBySlug.filterKeys { slug ->
                        Regex("(?:^|[^a-z])${Regex.escape(slug.replace('-', ' '))}(?:[^a-z]|$)").containsMatchIn(positiveSkillText)
                    }.values.map { it.id }.distinct()
                    if (matches.isNotEmpty()) effects["classSkills"] = matches.joinToString(",")
                    else if (description.contains("competence de classe") || description.contains("competences de classe")) {
                        Regex("choisir (?:jusqu a )?(\\d+) competences").find(description)?.groupValues?.get(1)?.let { effects["classSkillChoiceCount"] = it }
                        effects["classSkillsConditional"] = positiveSkillText.ifBlank { "Voir les conditions de compétences de classe dans la description." }.take(2_000)
                    }
                }
                if (classSkillRemovals.isNotEmpty() && !effects["classSkills"].isNullOrBlank()) {
                    effects["classSkills"] = effects.getValue("classSkills").split(',').map(String::trim)
                        .filter { it.isNotBlank() && it !in classSkillRemovals }.distinct().joinToString(",")
                }
                casterProgression(rule.name.classAlias())?.let { progression ->
                    (1..20).forEach { level -> effects["maxSpellLevel.$level"] = maximumSpellLevel(progression, level).toString() }
                }
            }
            val prerequisites = rule.prerequisites.map { prerequisite ->
                if (prerequisite.type != "skill") prerequisite
                else {
                    val requested = prerequisite.key.removePrefix("skill-")
                    val resolved = skillsBySlug[requested]
                        ?: skillsBySlug.entries.firstOrNull { (slug, _) -> requested == slug || requested.startsWith("$slug-") }?.value
                    resolved?.let { prerequisite.copy(key = it.id) }
                        ?: ImportedPrerequisite(
                            type = "manual_review",
                            key = "source_text",
                            operator = "text",
                            value = prerequisite.explanation,
                            explanation = "À valider manuellement : ${prerequisite.explanation}",
                        )
                }
            }.distinct().toMutableList().also { parsed ->
                if (rule.category == "FEAT" && parsed.isEmpty() && Regex("\\bconditions?\\b|pr[ée]requis", RegexOption.IGNORE_CASE).containsMatchIn(rule.description)) {
                    parsed += ImportedPrerequisite(
                        type = "manual_review",
                        key = "source_text",
                        operator = "text",
                        value = rule.description.take(2_000),
                        explanation = "À valider manuellement dans la description complète de ${rule.name}.",
                    )
                }
            }
            rule.copy(
                prerequisites = prerequisites,
                effects = effects,
                relatedRuleIds = rule.relatedRuleIds.mapNotNull { id -> id.takeIf { it in knownIds } ?: idBySlug[id.substringAfter('-')] }.distinct(),
            )
        }
        manifest.pages.map { it.category.uppercase() }.distinct().forEach { category ->
            val count = normalizedRules.count { it.category == category }
            if (count < manifest.minimumRulesPerCategory) warnings += "$category: $count règle(s), minimum ${manifest.minimumRulesPerCategory}"
        }
        require(!manifest.strict || warnings.isEmpty()) { "Strict import failed: ${warnings.joinToString()}" }
        return ImportedRulePack(packId = manifest.packId, packVersion = manifest.packVersion, rules = normalizedRules, warnings = warnings)
    }

    private fun parseRawWikiFile(file: File): List<ImportedRule> {
        val raw = file.readText()
        val headerEnd = raw.indexOf("\n---", startIndex = 4).takeIf { it >= 0 } ?: return emptyList()
        val header = raw.substring(0, headerEnd)
        val title = Regex("(?m)^Title:\\s*(.+)$").find(header)?.groupValues?.get(1)?.trim().orEmpty().ifBlank { file.nameWithoutExtension }
        val categories = Regex("(?m)^\\s*-\\s*['\"]?(.+?)['\"]?\\s*$").findAll(header).map { it.groupValues[1].normalized() }.toSet()
        val canonicalClassAlias = file.nameWithoutExtension.classAlias().substringBefore("-aussi-appele-")
        val classGroup = canonicalClassGroup(canonicalClassAlias)
        val canonicalClassFile = classGroup != null
        val category = when {
            file.nameWithoutExtension.normalized() == "etats prejudiciables" -> "CONDITION"
            categories.any { it == "archetype" || it.startsWith("archetype ") } -> "ARCHETYPE"
            canonicalClassFile -> "CLASS"
            categories.any { it == "don" || it.startsWith("don ") } -> "FEAT"
            categories.any { it == "sort" || it.startsWith("sort ") } -> "SPELL"
            categories.any { it == "competence" } -> "SKILL"
            categories.any { it == "classe" || it.startsWith("classe ") } -> "CLASS"
            categories.any { it == "race" } -> "RACE"
            else -> return emptyList()
        }
        val body = raw.substring(headerEnd + 4).trim()
        if (body.isBlank()) return emptyList()
        val encodedTitle = URLEncoder.encode(file.nameWithoutExtension, Charsets.UTF_8).replace("+", "%20")
        val url = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.$encodedTitle.ashx"
        val page = ImportPage("${category.lowercase()}-${title.asciiSlug()}", category, url)
        val document = Jsoup.parse(rawWikiToHtml(title, body), url)
        if (category == "SKILL" && (title.normalized() in setOf("competences", "les competences") || !isDetailPage(category, document))) return emptyList()
        val parsed = parseAll(page, document).map { rule ->
            when (category) {
                "CLASS" -> {
                    val metadata = buildMap {
                        classGroup?.let { put("classGroup", it) }
                        rawClassSkillNames(body).takeIf { it.isNotEmpty() }?.let { put("classSkillNames", it.joinToString(",")) }
                    }
                    rule.copy(effects = rule.effects + metadata)
                }
                "ARCHETYPE" -> {
                    val metadata = buildMap {
                        archetypeParentAlias(file.nameWithoutExtension, body)?.let { put("parentClassAlias", it) }
                        rawClassSkillNames(body).takeIf { it.isNotEmpty() }?.let { put("classSkillAddNames", it.joinToString(",")) }
                        rawClassSkillRemovedNames(body).takeIf { it.isNotEmpty() }?.let { put("classSkillRemoveNames", it.joinToString(",")) }
                    }
                    rule.copy(effects = rule.effects + metadata)
                }
                else -> rule
            }
        }
        if (category != "SPELL") return parsed
        val levels = rawSpellLevels(body).ifEmpty { rawSpellLevelsFromCategories(categories) }
        if (levels.isEmpty()) return emptyList()
        return parsed.map { rule -> rule.copy(effects = rule.effects + levels) }
    }

    private fun rawSpellLevels(body: String): Map<String, String> {
        val prefix = body.take(3_000)
        val raw = Regex("'''\\s*Niveau\\s*[:.]?\\s*'''\\s*:?\\s*(.+?)(?:\\{br}|</?br|\\r?\\n)", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(prefix)?.groupValues?.get(1)
            ?: Regex("(?m)^\\s*Niveau\\s+(.+?)(?:\\{br}|</?br|$)", RegexOption.IGNORE_CASE).find(prefix)?.groupValues?.get(1)
            ?: Regex("\\bNiveau\\s*:?\\s*(.+?)(?:\\{br}|<br\\s*/?>|</?br|\\r?\\n)", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(prefix)?.groupValues?.get(1)
            ?: return emptyMap()
        val plain = raw
            .replace(Regex("\\[\\[([^]|#]+)(?:#[^]|]+)?\\|([^]]+)]]"), "$2")
            .replace(Regex("\\[\\[([^]]+)]]"), "$1")
        return buildMap {
            plain.split(',', ';').forEach { entry ->
                Regex("(.+?)\\s+(\\d+)\\s*$").find(entry.trim())?.let { match -> put("class.${match.groupValues[1].asciiSlug()}.level", match.groupValues[2]) }
            }
        }
    }

    private fun rawSpellLevelsFromCategories(categories: Set<String>): Map<String, String> = buildMap {
        categories.forEach { category ->
            Regex("^sort\\s+(.+?)\\s+(\\d+)$").matchEntire(category)?.let { match ->
                put("class.${match.groupValues[1].asciiSlug()}.level", match.groupValues[2])
            }
        }
    }

    private fun rawClassSkillNames(body: String): Set<String> {
        val snippets = buildList {
            Regex("(?is)=={2,6}\\s*comp[ée]tences de classe\\s*=={2,6}(.+?)(?=\\n=={2,6}|$)").findAll(body).forEach { add(it.groupValues[1]) }
            Regex("(?is)(?:ajoute|ajoutent)\\s+(.{1,600}?)\\s+à\\s+(?:sa liste de|ses)\\s+comp[ée]tences de classe").findAll(body).forEach { add(it.groupValues[1]) }
            Regex("(?is)gagne\\s+à\\s+la\\s+place\\s+(.{1,800}?)(?:\\.|\\n==|$)").findAll(body).forEach { add(it.groupValues[1]) }
            Regex("(?is)comp[ée]tences suivantes sont des comp[ée]tences de classe[^:]{0,80}:\\s*(.{1,800}?)(?:\\.|\\n==|$)").findAll(body).forEach { add(it.groupValues[1]) }
            Regex("(?im)(?:^|[.\\n])([^ .\\n][^.\\n]{0,600}?)\\s+(?:est|sont)\\s+(?:toujours\\s+)?(?:une|des)\\s+comp[ée]tences? de classe").findAll(body).forEach { add(it.groupValues[1]) }
        }
        val link = Regex("\\[\\[([^]|#]+)(?:#[^]|]+)?(?:\\|([^]]+))?]]")
        return snippets.flatMap { snippet ->
            link.findAll(snippet).map { match -> match.groupValues[2].ifBlank { match.groupValues[1] }.asciiSlug() }.toList()
        }
            .filter(String::isNotBlank)
            .toSet()
    }

    private fun rawClassSkillRemovedNames(body: String): Set<String> {
        val snippets = buildList {
            Regex("(?is)en retire\\s+(.{1,600}?)(?:\\.|\\n==|$)").findAll(body).forEach { add(it.groupValues[1]) }
            Regex("(?is)(.{1,600}?)\\s+ne (?:sont|est) (?:pas|plus) (?:une|des) comp[ée]tences? de classe").findAll(body).forEach { add(it.groupValues[1]) }
        }
        val link = Regex("\\[\\[([^]|#]+)(?:#[^]|]+)?(?:\\|([^]]+))?]]")
        return snippets.flatMap { snippet ->
            link.findAll(snippet).map { match -> match.groupValues[2].ifBlank { match.groupValues[1] }.asciiSlug() }.toList()
        }
            .filter(String::isNotBlank)
            .toSet()
    }

    private fun archetypeParentAlias(fileName: String, body: String): String? {
        Regex("\\{s:Menuarch[ée]type([^}|]+)", RegexOption.IGNORE_CASE).find(body)?.groupValues?.get(1)?.asciiSlug()?.let { return it }
        return Regex("\\(([^)]+)\\)\\s*$").find(fileName)?.groupValues?.get(1)?.asciiSlug()
    }

    private fun rawWikiToHtml(title: String, rawBody: String): String {
        var body = rawBody
            .replace(Regex("(?m)^={2,6}\\s*(.+?)\\s*={2,6}$")) { match -> "</p><h3>${match.groupValues[1].escapeHtml()}</h3><p>" }
            .replace(Regex("\\[\\[([^]|#]+)(?:#[^]|]+)?\\|([^]]+)]]"), "$2")
            .replace(Regex("\\[\\[([^]]+)]]"), "$1")
            .replace(Regex("\\{s:[^}]+}"), "")
            .replace(Regex("'''([^']+?)'''")) { match -> "<strong>${match.groupValues[1].escapeHtml()}</strong>" }
            .replace(Regex("''([^']+?)''")) { match -> "<em>${match.groupValues[1].escapeHtml()}</em>" }
            .replace(Regex("(?i)<br\\s*/?>"), "</p><p>")
            .replace(Regex("(?m)^\\{\\|.*$|^\\|-.*$|^\\|}.*$"), "")
            .replace(Regex("(?m)^\\|[+!-]?\\s*"), "")
            .replace(Regex("\\n{2,}"), "</p><p>")
        body = body.replace(Regex("<p>\\s*</p>"), "")
        return "<main><h1>${title.escapeHtml()}</h1><p>$body</p></main>"
    }

    private data class CrawlNode(val page: ImportPage, val document: Document, val depth: Int)

    private fun parseAll(page: ImportPage, document: Document): List<ImportedRule> {
        if (page.category.uppercase() != "CONDITION") return listOf(parse(page, document))
        val content = document.selectFirst("#PageContentDiv, #content, main, article") ?: document.body()
        val sections = content.select("h3").mapNotNull { heading ->
            val title = heading.text().trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val nodes = mutableListOf<Element>()
            var sibling = heading.nextElementSibling()
            while (sibling != null && sibling.tagName() !in setOf("h1", "h2", "h3")) {
                nodes.add(sibling.clone())
                sibling = sibling.nextElementSibling()
            }
            val description = nodes.joinToString(" ") { it.text() }.replace(Regex("\\s+"), " ").trim()
            if (description.isBlank()) return@mapNotNull null
            val fragment = heading.id().ifBlank { heading.selectFirst("a[id], a[name]")?.let { it.id().ifBlank { it.attr("name") } }.orEmpty() }
            val sourceUrl = page.url.substringBefore('#') + fragment.takeIf { it.isNotBlank() }?.let { "#$it" }.orEmpty()
            val sectionDocument = Jsoup.parse("<main><h1>${title.escapeHtml()}</h1>${nodes.joinToString("") { it.outerHtml() }}</main>", page.url)
            parse(ImportPage("condition-${title.asciiSlug()}", "CONDITION", sourceUrl), sectionDocument)
        }
        return sections.ifEmpty { listOf(parse(page, document)) }
    }

    private fun crawl(seed: ImportPage, warnings: MutableList<String>): List<ImportedRule> {
        require(seed.crawlDepth in 1..4) { "crawlDepth must be between 1 and 4" }
        require(seed.maxPages in 1..100_000) { "maxPages must be between 1 and 100000" }
        val queue = ArrayDeque<CrawlNode>()
        val visited = linkedSetOf(seed.url.substringBefore('#'))
        queue += CrawlNode(seed, fetch(seed.url), 0)
        val parsed = mutableListOf<ImportedRule>()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.depth > 0 && isDetailPage(seed.category.uppercase(), node.document)) {
                runCatching { parse(node.page, node.document) }
                    .onSuccess(parsed::add)
                    .onFailure { warnings += "${node.page.url}: ${it.message}" }
            }
            if (node.depth >= seed.crawlDepth) {
                if (!isDetailPage(seed.category.uppercase(), node.document) && discover(seed, node.document).isNotEmpty()) warnings += "${node.page.url}: profondeur maximale ${seed.crawlDepth} atteinte"
                continue
            }
            for (child in discover(seed, node.document)) {
                val canonical = child.url.substringBefore('#')
                if (!visited.add(canonical)) continue
                if (visited.size > seed.maxPages) {
                    warnings += "${seed.url}: limite de ${seed.maxPages} pages atteinte"
                    break
                }
                runCatching { fetch(canonical) }
                    .onSuccess { queue += CrawlNode(child.copy(crawlDepth = seed.crawlDepth, maxPages = seed.maxPages), it, node.depth + 1) }
                    .onFailure { warnings += "$canonical: ${it.message}" }
            }
        }
        if (parsed.isEmpty()) warnings += "${seed.url}: aucune page de détail ${seed.category} reconnue"
        return parsed
    }

    fun discover(index: ImportPage, document: Document): List<ImportPage> {
        val content = document.selectFirst("#PageContentDiv, #content, main, article") ?: document.body()
        return content.select("a[href]").mapNotNull { link ->
        val absolute = link.absUrl("href").substringBefore('#')
        if (!absolute.startsWith("https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG", true) || absolute.equals(index.url, true)) return@mapNotNull null
        val slug = absolute.substringAfterLast('/').substringBefore(".ashx").asciiSlug()
        if (slug.isBlank() || isInfrastructurePage(slug)) null else ImportPage("${index.category.lowercase()}-$slug", index.category, absolute)
        }.distinctBy { it.url }.take(10_000)
    }

    private fun isInfrastructurePage(slug: String): Boolean = slug in setOf(
        "pathfinder-rpg", "accueil", "faq", "livres", "glossaires", "aides-de-jeu", "creation-d-une-nouvelle-page",
    )

    private fun isDetailPage(category: String, document: Document): Boolean {
        val content = document.selectFirst("#PageContentDiv, #content, main, article") ?: document.body()
        val text = content.text().normalized()
        val fields = labelledFields(content)
        return when (category) {
            "FEAT" -> fields.keys.any { it.contains("condition") || it.contains("avantage") || it.contains("normal") } ||
                (text.contains("avantage") && !text.contains("acces rapide aux tableaux"))
            "SPELL" -> fields.keys.any { it.contains("ecole") || it.contains("temps d incantation") || it.contains("composantes") } && fields.keys.any { it.contains("niveau") }
            "SKILL" -> fields.keys.any { it.contains("caracteristique") } || Regex("\\((for|dex|con|int|sag|cha)\\b").containsMatchIn(text)
            "CLASS" -> fields.keys.any { it.contains("de de vie") || it.contains("points de competence") } || text.contains("competences de classe")
            "RACE" -> text.contains("traits raciaux") || text.contains("modificateurs raciaux")
            else -> true
        }
    }

    fun parse(page: ImportPage, document: Document): ImportedRule {
        require(page.url.startsWith("https://www.pathfinder-fr.org/", ignoreCase = true)) { "Only Pathfinder-Fr HTTPS pages are accepted." }
        document.select("script, style, nav, footer, .menu, #MenuDiv").remove()
        val title = page.nameOverride ?: document.selectFirst("h1")?.text()?.trim().orEmpty().ifBlank { document.title().substringBefore(" - ").trim() }
        require(title.isNotBlank()) { "Missing rule title" }
        val content = document.selectFirst("#PageContentDiv, #content, main, article") ?: document.body()
        val description = content.text().replace(Regex("\\s+"), " ").trim().take(60_000)
        require(description.isNotBlank()) { "Missing rule description" }
        val prerequisiteText = content.select("tr, p, li, dd").map { it.text() }
            .firstOrNull { Regex("\\bconditions?\\b|pr[ée]requis", RegexOption.IGNORE_CASE).containsMatchIn(it) }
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
            paragraph.select("strong, b").forEach { labelElement ->
                val label = labelElement.text().trim()
                val valueHtml = buildString {
                    var sibling = labelElement.nextSibling()
                    while (sibling != null && !(sibling is Element && sibling.tagName() in setOf("strong", "b"))) {
                        append(sibling.outerHtml())
                        sibling = sibling.nextSibling()
                    }
                }
                Jsoup.parse(valueHtml).text().trimStart(' ', ':', '.', ';').takeIf { it.isNotBlank() }?.let { putIfAbsent(label.normalized(), it) }
            }
            val separator = text.indexOf(':')
            if (separator in 1..80) putIfAbsent(text.take(separator).normalized(), text.drop(separator + 1).trim())
            Regex("^(Conditions?|Pr(?:e|é)requis|Avantage|Normal|Sp(?:e|é)cial|Cat(?:e|é)gorie|École|Ecole|Niveau|Durée|Duree|Caractéristique associée|Formation nécessaire|Dés? de vie|Points de compétence)\\s*[.:;]\\s*(.+)$", RegexOption.IGNORE_CASE)
                .find(text)?.let { match -> putIfAbsent(match.groupValues[1].normalized(), match.groupValues[2].trim()) }
        }
    }

    private fun parsePrerequisites(text: String): List<ImportedPrerequisite> {
        val result = mutableListOf<ImportedPrerequisite>()
        val normalized = text.normalized()
        val abilities = mapOf("for" to "STRENGTH", "dex" to "DEXTERITY", "con" to "CONSTITUTION", "int" to "INTELLIGENCE", "sag" to "WISDOM", "cha" to "CHARISMA")
        abilities.forEach { (token, key) ->
            Regex("(?:^|[^a-z])$token(?:ce|terite|stitution|elligence|esse|risme)?\\s*(\\d+)").findAll(normalized).forEach { match ->
                val value = match.groupValues[1]
                result += ImportedPrerequisite("ability", key, ">=", value, "$key $value")
            }
        }
        Regex("(?:bba|bonus de base a l.attaque)\\s*\\+?(\\d+)").find(normalized)?.groupValues?.get(1)?.let {
            result += ImportedPrerequisite("bab", "bab", ">=", it, "BBA +$it")
        }
        Regex("niveau(?: de personnage)?\\s*(\\d+)").find(normalized)?.groupValues?.get(1)?.let {
            result += ImportedPrerequisite("level", "level", ">=", it, "Niveau $it")
        }
        Regex("(?:degre de maitrise|rangs?)\\s*(?:de|en)?\\s*([a-z ]+?)\\s*(\\d+)").findAll(normalized).forEach { match ->
            result += ImportedPrerequisite("skill", "skill-${match.groupValues[1].asciiSlug()}", ">=", match.groupValues[2], "${match.groupValues[1].trim()} ${match.groupValues[2]} rang(s)")
        }
        val clauseCount = text.split(Regex("\\s*(?:,|;|\\bet\\b|\\bou\\b)\\s*", RegexOption.IGNORE_CASE)).count { it.isNotBlank() }
        if (result.isEmpty() || (clauseCount > 1 && result.size < clauseCount)) {
            result += ImportedPrerequisite(key = "source_text", value = text.take(2_000), explanation = "À valider manuellement : ${text.take(500)}")
        }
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
                contentSkillBonuses(rawText).forEach { (skill, bonus) -> effects["racialSkillBonus.$skill"] = bonus }
            }
            "CLASS" -> {
                Regex("d(?:e|es)?\\s*(\\d+)|d(\\d+)").find(field("de de vie", "des de vie", "dv")?.normalized().orEmpty())?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.let { effects["hitDie"] = it }
                integer(field("points de competence", "rangs de competence"))?.let { effects["skillPoints"] = it }
                effects["bab"] = when { text.contains("bonus de base a l attaque eleve") || text.contains("progression rapide") -> "full"; text.contains("progression moyenne") -> "three_quarter"; else -> "half" }
                val saves = buildList { if (text.contains("vigueur") && text.contains("bon")) add("fortitude"); if (text.contains("reflexes") && text.contains("bon")) add("reflex"); if (text.contains("volonte") && text.contains("bon")) add("will") }
                if (saves.isNotEmpty()) effects["goodSaves"] = saves.joinToString(",")
                when { text.contains("sorts profanes") && text.contains("intelligence") -> effects["spellcasting"] = "arcane_int"; text.contains("sorts divins") && text.contains("sagesse") -> effects["spellcasting"] = "divine_wis"; text.contains("charisme") && text.contains("lanceur de sorts") -> effects["spellcasting"] = "spontaneous_cha" }
                val identity = title.normalized()
                effects["fit.primaryAbilities"] = when {
                    effects["spellcasting"] == "arcane_int" -> "INTELLIGENCE"
                    effects["spellcasting"] == "divine_wis" -> "WISDOM"
                    effects["spellcasting"] == "spontaneous_cha" -> "CHARISMA"
                    identity.contains("guerrier") || identity.contains("barbare") || identity.contains("paladin") -> "STRENGTH"
                    identity.contains("roublard") || identity.contains("rodeur") -> "DEXTERITY"
                    else -> ""
                }
                effects["fit.secondaryAbilities"] = when {
                    identity.contains("guerrier") || identity.contains("barbare") || identity.contains("paladin") -> "CONSTITUTION"
                    effects["spellcasting"] != null -> "CONSTITUTION,DEXTERITY"
                    else -> ""
                }
                if (effects["fit.primaryAbilities"].isNullOrBlank()) effects.remove("fit.primaryAbilities")
                if (effects["fit.secondaryAbilities"].isNullOrBlank()) effects.remove("fit.secondaryAbilities")
                field("competences de classe")?.let { value ->
                    val names = value.split(',', ';').map { it.substringBefore('(').trim().asciiSlug() }.filter { it.isNotBlank() }
                    if (names.isNotEmpty()) effects["classSkillNames"] = names.joinToString(",")
                }
                val skillLists = buildList {
                    Regex("competences de classe(.{1,5000}?)(?:rangs de competence|points de competence|progression|aptitudes de classe|caracteristiques de classe)").findAll(text).forEach { add(it.groupValues[1]) }
                    Regex("(.{1,600}?) (?:est|sont|deviennent) (?:toujours )?(?:une|des) competences? de classe").findAll(text).forEach { add(it.groupValues[1]) }
                    rawText.split(Regex("[.!?]")).forEach { sentence ->
                        val normalizedSentence = sentence.normalized()
                        if (!normalizedSentence.contains("competence de classe") && !normalizedSentence.contains("competences de classe")) return@forEach
                        val positive = if (normalizedSentence.contains(" mais ")) normalizedSentence.substringAfterLast(" mais ") else normalizedSentence
                        val isNegativeOnly = Regex("\\b(?:ne|n) .{0,120} (?:pas|plus)\\b").containsMatchIn(positive)
                        val grantsSkill = listOf("ajoute", "obtient", "gagne", "recoit", "est une competence", "sont des competences", "deviennent", "considerees comme").any(positive::contains)
                        if (!isNegativeOnly && grantsSkill) add(positive)
                    }
                    Regex("competence de classe\\s*[.:]\\s*(.{1,300}?)(?:sorts supplementaires|dons supplementaires|pouvoirs|arcane|$)").findAll(text).forEach { add(it.groupValues[1]) }
                }
                if (skillLists.isNotEmpty()) effects["classSkillText"] = skillLists.joinToString(" ")
                Regex("ajoute (.{1,500}?) a (?:sa liste de|ses) competences de classe").find(text)?.groupValues?.get(1)?.let { effects["classSkillAddText"] = it }
                val removedSkillText = rawText.split(Regex("[.!?]")).mapNotNull { sentence ->
                    val normalizedSentence = sentence.normalized()
                    when {
                        " en retire " in normalizedSentence -> normalizedSentence.substringAfterLast(" en retire ")
                        Regex(" ne (?:sont|est) (?:pas|plus) (?:une|des) competences? de classe").containsMatchIn(normalizedSentence) -> normalizedSentence.split(Regex(" ne (?:sont|est) "), limit = 2).first()
                        Regex("n a pas .+ comme competences? de classe").containsMatchIn(normalizedSentence) -> normalizedSentence.substringAfter("n a pas ").substringBefore(" comme competence")
                        else -> null
                    }
                }
                if (removedSkillText.isNotEmpty()) effects["classSkillRemoveText"] = removedSkillText.joinToString(" ")
                if (text.contains("toutes les competences deviennent des competences de classe")) effects["classSkillAll"] = "true"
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
            "SKILL" -> {
                val abilityText = listOfNotNull(field("caracteristique"), title, rawText.take(300)).joinToString(" ").normalized()
                mapOf("for" to "STRENGTH", "force" to "STRENGTH", "dex" to "DEXTERITY", "dexterite" to "DEXTERITY", "con" to "CONSTITUTION", "constitution" to "CONSTITUTION", "int" to "INTELLIGENCE", "intelligence" to "INTELLIGENCE", "sag" to "WISDOM", "sagesse" to "WISDOM", "cha" to "CHARISMA", "charisme" to "CHARISMA")
                    .entries.firstOrNull { Regex("(?:^|[^a-z])${it.key}(?:[^a-z]|$)").containsMatchIn(abilityText) }?.let { effects["ability"] = it.value }
                val training = field("formation necess")?.normalized().orEmpty()
                if (training.startsWith("oui") || abilityText.contains("formation uniquement") || abilityText.contains("necessite une formation")) effects["trainedOnly"] = "true"
                else if (training.startsWith("non")) effects["trainedOnly"] = "false"
            }
            "SPELL" -> {
                field("ecole")?.let { effects["school"] = it }; field("duree")?.let { effects["duration"] = it }
                field("niveau")?.let { rawLevels ->
                    val levels = rawLevels.normalized()
                    rawLevels.split(',', ';').forEach { entry ->
                        Regex("(.+?)\\s+(\\d+)\\s*$").find(entry.trim())?.let { match ->
                            val classSlug = match.groupValues[1].trim().asciiSlug()
                            effects["class.$classSlug.level"] = match.groupValues[2]
                        }
                    }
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

    private fun contentSkillBonuses(rawText: String): Map<String, String> {
        val baseText = rawText
            .split(Regex("traits raciaux alternatifs|options raciales alternatives|bonus alternatifs de classe", RegexOption.IGNORE_CASE), limit = 2)
            .first()
        return buildMap {
            Regex("bonus racial de\\s*\\+?(\\d+)[^.]{0,160}?tests?\\s+(?:de|d['’]|à|aux?)\\s*([^.]+)", RegexOption.IGNORE_CASE).findAll(baseText).forEach { match ->
                match.groupValues[2]
                    .split(Regex("\\s+(?:et|ainsi que)\\s+|,", RegexOption.IGNORE_CASE))
                    .map { it.replace(Regex("^(?:de|d['’]|à|aux?)\\s*", RegexOption.IGNORE_CASE), "").trim().asciiSlug() }
                    .filter { it.isNotBlank() }
                    .forEach { put(it, match.groupValues[1]) }
            }
        }
    }

    private fun String.normalized(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9+%-]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    private fun String.asciiSlug(): String = normalized().replace(Regex("[^a-z0-9]+"), "-").trim('-')
    private fun String.classAlias(): String = asciiSlug().replace(Regex("^(?:le|la|les|l)-"), "").substringBefore("-aussi-appele-")
    private fun String.escapeHtml(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun resolveSpellClasses(label: String, classes: Map<String, ImportedRule>): Set<ImportedRule> {
        classes[label.classAlias()]?.let { return setOf(it) }
        val aliases = mapOf(
            "alch" to "alchimiste", "apal" to "antipaladin", "arc" to "arcaniste", "bard" to "barde", "bar" to "barde",
            "cha" to "chaman", "chas" to "chasseur", "conj" to "conjurateur", "dru" to "druide", "ens" to "ensorceleur",
            "enq" to "enqueteur", "hyp" to "hypnotiseur", "inq" to "inquisiteur", "mag" to "magicien", "occ" to "occultiste", "ora" to "oracle",
            "pal" to "paladin", "pre" to "pretre", "psy" to "psychiste", "rod" to "rodeur", "san" to "sanguin",
            "sor" to "sorciere", "spi" to "spirite",
        )
        val tokens = label.classAlias().split('-').filter(String::isNotBlank)
        return tokens.mapNotNullTo(linkedSetOf()) { token -> classes[aliases[token] ?: token] }.also { resolved ->
            if (tokens.any { it in setOf("mag", "magicien") }) classes["arcaniste"]?.let(resolved::add)
        }
    }

    private fun casterProgression(className: String): String? = when (className) {
        "arcaniste", "chaman", "conjurateur", "druide", "ensorceleur", "magicien", "oracle", "pretre", "psychiste", "sorciere", "spirite" -> "full"
        "alchimiste", "barde", "chasseur", "enqueteur", "hypnotiseur", "inquisiteur", "magus", "occultiste", "scalde", "skald" -> "six"
        "antipaladin", "paladin", "rodeur", "sanguin" -> "four"
        else -> null
    }

    private fun maximumSpellLevel(progression: String, classLevel: Int): Int = when (progression) {
        "full" -> ((classLevel + 1) / 2).coerceAtMost(9)
        "six" -> ((classLevel + 2) / 3).coerceAtMost(6)
        else -> if (classLevel < 4) 0 else ((classLevel - 1) / 3).coerceAtMost(4)
    }
}

private fun canonicalClassGroup(alias: String): String? = when (alias) {
    "barbare", "barde", "druide", "ensorceleur", "guerrier", "magicien", "moine", "paladin", "pretre", "rodeur", "roublard" -> "core"
    "alchimiste", "antipaladin", "chevalier", "conjurateur", "inquisiteur", "magus", "ninja", "oracle", "pistolier", "samourai", "sorciere" -> "supplemental"
    "arcaniste", "bretteur", "chaman", "chasseur", "enqueteur", "lutteur", "pretre-combattant", "sanguin", "scalde", "skald", "tueur" -> "hybrid"
    "cinetiste", "hypnotiseur", "medium", "occultiste", "psychiste", "spirite" -> "occult"
    else -> null
}

internal fun isAllowedPathfinderUrl(url: String): Boolean = runCatching {
    val uri = URI(url)
    uri.scheme.equals("https", true) && uri.userInfo == null && uri.port == -1 &&
        uri.host.equals("www.pathfinder-fr.org", true) && uri.path.startsWith("/Wiki/Pathfinder-RPG", true)
}.getOrDefault(false)

private fun fetchPathfinderDocument(initialUrl: String): Document {
    var current = initialUrl
    repeat(6) {
        require(isAllowedPathfinderUrl(current)) { "URL Pathfinder-Fr hors périmètre refusée: $current" }
        val response = Jsoup.connect(current)
            .userAgent("PathfinderCompanionImporter/1.0 (+local personal rules database)")
            .timeout(30_000)
            .followRedirects(false)
            .ignoreHttpErrors(true)
            .execute()
        if (response.statusCode() !in 300..399) {
            require(response.statusCode() in 200..299) { "HTTP ${response.statusCode()} for $current" }
            return response.parse()
        }
        val location = response.header("Location") ?: error("Redirection sans destination pour $current")
        current = URI(current).resolve(location).toString()
    }
    error("Trop de redirections pour $initialUrl")
}
