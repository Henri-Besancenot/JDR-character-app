package fr.pathfinder.importer

import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PathfinderFrImporterTest {
    @Test
    fun `parses content and keeps source URL`() {
        val html = """<html><head><title>Esquive - Pathfinder</title></head><body><main><h1>Esquive</h1><p>Le personnage gagne un bonus.</p><p>Conditions : Dex 13</p></main></body></html>"""
        val page = ImportPage("feat-dodge", "FEAT", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Esquive.ashx")
        val rule = PathfinderFrImporter().parse(page, Jsoup.parse(html))
        assertEquals("Esquive", rule.name)
        assertEquals(page.url, rule.source.url)
        assertTrue(rule.description.contains("bonus"))
        assertTrue(rule.prerequisites.isNotEmpty())
        assertEquals("DEXTERITY", rule.prerequisites.single().key)
        assertEquals("13", rule.prerequisites.single().value)
    }

    @Test
    fun `class parser emits calculation-ready effects`() {
        val html = """<html><body><main><h1>Guerrier</h1><table>
            <tr><th>Dé de vie</th><td>d10</td></tr>
            <tr><th>Points de compétence</th><td>2 + modificateur d'Intelligence</td></tr>
            </table><p>Bonus de base à l'attaque élevé. Vigueur : bon.</p></main></body></html>"""
        val rule = PathfinderFrImporter().parse(
            ImportPage("class-fighter", "CLASS", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.guerrier.ashx"),
            Jsoup.parse(html),
        )
        assertEquals("10", rule.effects["hitDie"])
        assertEquals("2", rule.effects["skillPoints"])
        assertEquals("full", rule.effects["bab"])
        assertEquals("fortitude", rule.effects["goodSaves"])
        assertEquals("STRENGTH", rule.effects["fit.primaryAbilities"])
        assertEquals("CONSTITUTION", rule.effects["fit.secondaryAbilities"])
    }

    @Test
    fun `imported spellcasting class declares its spell level key`() {
        val html = """<main><h1>Magicien</h1><p>Le magicien lance des sorts profanes fondés sur l'Intelligence.</p></main>"""
        val rule = PathfinderFrImporter().parse(
            ImportPage("remote-class", "CLASS", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.magicien.ashx"),
            Jsoup.parse(html),
        )
        assertEquals("wizardLevel", rule.effects["spellLevelKey"])
        assertEquals("INTELLIGENCE", rule.effects["fit.primaryAbilities"])
    }

    @Test
    fun `spell and armor parsers retain structured fields`() {
        val spellHtml = """<main><h1>Bouclier</h1><p>École : Abjuration</p><p>Niveau : magicien 1, ensorceleur 1</p><p>Durée : 1 minute/niveau</p></main>"""
        val spell = PathfinderFrImporter().parse(ImportPage("spell-shield", "SPELL", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Bouclier.ashx"), Jsoup.parse(spellHtml))
        assertEquals("1", spell.effects["wizardLevel"])
        assertEquals("1", spell.effects["class.magicien.level"])
        assertEquals("1 minute/niveau", spell.effects["duration"])

        val armorHtml = """<main><h1>Chemise de mailles</h1><table><tr><th>Bonus d'armure</th><td>+4</td></tr><tr><th>Bonus de Dextérité maximal</th><td>+4</td></tr><tr><th>Malus d'armure</th><td>-2</td></tr><tr><th>Échec des sorts</th><td>20%</td></tr></table></main>"""
        val armor = PathfinderFrImporter().parse(ImportPage("armor-chain", "ARMOR", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Armures.ashx"), Jsoup.parse(armorHtml))
        assertEquals("4", armor.effects["armorBonus"])
        assertEquals("-2", armor.effects["penalty"])
        assertEquals("20", armor.effects["spellFailure"])
    }

    @Test
    fun `mixed feat conditions retain the unparsed remainder for manual review`() {
        val html = """<main><h1>Don complexe</h1><p><b>Conditions.</b> Dex 13, Esquive, 5 rangs en Acrobaties</p><p><b>Avantage.</b> Un bonus.</p></main>"""
        val rule = PathfinderFrImporter().parse(
            ImportPage("feat-complex", "FEAT", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Don-complexe.ashx"),
            Jsoup.parse(html),
        )
        assertTrue(rule.prerequisites.any { it.type == "ability" && it.key == "DEXTERITY" })
        assertTrue(rule.prerequisites.any { it.type == "manual_review" })
    }

    @Test
    fun `bounded crawl reaches feat leaves without losing successful siblings`() {
        val indexUrl = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Dons.ashx"
        val listUrl = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Tableau-des-dons.ashx"
        val leafUrl = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Esquive.ashx"
        val pages = mapOf(
            indexUrl to Jsoup.parse("<main><a href='$listUrl'>Dons généraux</a></main>", indexUrl),
            listUrl to Jsoup.parse("<main><table><tr><td><a href='$leafUrl'>Esquive</a></td></tr></table></main>", listUrl),
            leafUrl to Jsoup.parse("<main><h1>Esquive</h1><p><b>Conditions.</b> Dex 13</p><p><b>Avantage.</b> Bonus à la CA.</p></main>", leafUrl),
        )
        val importer = PathfinderFrImporter { url -> pages[url] ?: error("404") }
        val pack = importer.import(ImportManifest("test", pages = listOf(ImportPage("index", "FEAT", indexUrl, discoverRuleLinks = true, crawlDepth = 2))))
        assertEquals(listOf("Esquive"), pack.rules.map { it.name })
    }

    @Test
    fun `bounded crawl reports a non-detail branch truncated at maximum depth`() {
        val indexUrl = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Dons.ashx"
        val listUrl = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Tableau-des-dons.ashx"
        val deeperUrl = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Dons-generaux.ashx"
        val pages = mapOf(
            indexUrl to Jsoup.parse("<main><a href='$listUrl'>Index</a></main>", indexUrl),
            listUrl to Jsoup.parse("<main><a href='$deeperUrl'>Suite</a></main>", listUrl),
        )
        val pack = PathfinderFrImporter { url -> pages[url] ?: error("unexpected fetch: $url") }.import(
            ImportManifest("test", pages = listOf(ImportPage("index", "FEAT", indexUrl, discoverRuleLinks = true, crawlDepth = 1)), strict = false),
        )
        assertTrue(pack.warnings.any { "profondeur maximale 1 atteinte" in it })
    }

    @Test
    fun `condition page is split into logical records`() {
        val url = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Etats.ashx"
        val document = Jsoup.parse("<main><h1>États</h1><h3 id='aveugle'>Aveuglé</h3><p>Ne voit plus.</p><h3 id='a-terre'>À terre</h3><p>Subit des malus.</p></main>", url)
        val pack = PathfinderFrImporter { document }.import(ImportManifest("conditions", pages = listOf(ImportPage("conditions", "CONDITION", url))))
        assertEquals(setOf("Aveuglé", "À terre"), pack.rules.map { it.name }.toSet())
        assertTrue(pack.rules.all { '#' in it.source.url })
    }

    @Test
    fun `web scope rejects redirect destinations outside the exact Pathfinder host`() {
        assertTrue(isAllowedPathfinderUrl("https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Dons.ashx"))
        assertTrue(!isAllowedPathfinderUrl("http://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Dons.ashx"))
        assertTrue(!isAllowedPathfinderUrl("https://www.pathfinder-fr.org.evil.example/Wiki/Pathfinder-RPG.Dons.ashx"))
        assertTrue(!isAllowedPathfinderUrl("https://www.pathfinder-fr.org/Forum/posts/1"))
    }

    @Test
    fun `skill parser retains explicit training requirement`() {
        val html = """<main><h1>Art de la magie</h1><p><b>Caractéristique associée :</b> Intelligence</p><p><b>Formation nécessaire :</b> oui</p></main>"""
        val rule = PathfinderFrImporter().parse(ImportPage("skill-magic", "SKILL", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Art-de-la-magie.ashx"), Jsoup.parse(html))
        assertEquals("true", rule.effects["trainedOnly"])
    }

    @Test
    fun `race parser retains ordinary base racial skill bonus wording`() {
        val html = """<main><h1>Les demi-elfes</h1><p><b>Sens aiguisés.</b> Les demi-elfes reçoivent un bonus racial de +2 aux tests de Perception.</p><h3>Traits raciaux alternatifs</h3><p>Bonus racial de +4 aux tests de Natation.</p></main>"""
        val rule = PathfinderFrImporter().parse(ImportPage("race-half-elf", "RACE", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Demi-elfe.ashx"), Jsoup.parse(html))
        assertEquals("2", rule.effects["racialSkillBonus.perception"])
        assertTrue("racialSkillBonus.natation" !in rule.effects)
    }

    @Test
    fun `archetype parser retains explicitly added class skill wording`() {
        val html = """<main><h1>Archer occulte</h1><h3>Compétences</h3><p>L'archer occulte ajoute Perception à ses compétences de classe et en retire Utilisation d'objets magiques.</p></main>"""
        val rule = PathfinderFrImporter().parse(ImportPage("class-arcane-archer", "CLASS", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Archer-occulte.ashx"), Jsoup.parse(html))
        assertEquals("perception", rule.effects["classSkillAddText"])
        assertTrue("utilisation d objets magiques" in rule.effects["classSkillRemoveText"].orEmpty())
    }
}
