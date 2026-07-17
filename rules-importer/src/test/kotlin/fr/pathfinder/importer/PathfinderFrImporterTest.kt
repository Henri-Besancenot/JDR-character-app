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
    }

    @Test
    fun `imported spellcasting class declares its spell level key`() {
        val html = """<main><h1>Magicien</h1><p>Le magicien lance des sorts profanes fondés sur l'Intelligence.</p></main>"""
        val rule = PathfinderFrImporter().parse(
            ImportPage("remote-class", "CLASS", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.magicien.ashx"),
            Jsoup.parse(html),
        )
        assertEquals("wizardLevel", rule.effects["spellLevelKey"])
    }

    @Test
    fun `spell and armor parsers retain structured fields`() {
        val spellHtml = """<main><h1>Bouclier</h1><p>École : Abjuration</p><p>Niveau : magicien 1, ensorceleur 1</p><p>Durée : 1 minute/niveau</p></main>"""
        val spell = PathfinderFrImporter().parse(ImportPage("spell-shield", "SPELL", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Bouclier.ashx"), Jsoup.parse(spellHtml))
        assertEquals("1", spell.effects["wizardLevel"])
        assertEquals("1 minute/niveau", spell.effects["duration"])

        val armorHtml = """<main><h1>Chemise de mailles</h1><table><tr><th>Bonus d'armure</th><td>+4</td></tr><tr><th>Bonus de Dextérité maximal</th><td>+4</td></tr><tr><th>Malus d'armure</th><td>-2</td></tr><tr><th>Échec des sorts</th><td>20%</td></tr></table></main>"""
        val armor = PathfinderFrImporter().parse(ImportPage("armor-chain", "ARMOR", "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Armures.ashx"), Jsoup.parse(armorHtml))
        assertEquals("4", armor.effects["armorBonus"])
        assertEquals("-2", armor.effects["penalty"])
        assertEquals("20", armor.effects["spellFailure"])
    }
}
