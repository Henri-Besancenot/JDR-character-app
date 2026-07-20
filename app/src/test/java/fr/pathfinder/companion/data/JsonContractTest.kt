package fr.pathfinder.companion.data

import fr.pathfinder.companion.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class JsonContractTest {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = false }

    @Test fun `rule pack contract round trips with discriminator and hash`() {
        val rules = listOf(RuleRecord("race-test", RuleCategory.RACE, "Test", "Description", source = RuleSource(url = "https://www.pathfinder-fr.org/Wiki/test")))
        val hash = MessageDigest.getInstance("SHA-256").digest(json.encodeToString(rules).toByteArray()).joinToString("") { "%02x".format(it) }
        val pack = RulePackEnvelope("pathfinder_rule_pack", packId = "test-pack", packVersion = 1, generatedAt = 1, rules = rules, contentSha256 = hash)
        val decoded = json.decodeFromString<RulePackEnvelope>(json.encodeToString(pack))
        assertEquals("pathfinder_rule_pack", decoded.kind)
        assertEquals(rules, decoded.rules)
        assertEquals(hash, decoded.contentSha256)
    }

    @Test fun `backup requires explicit kind and payload`() {
        val backup = BackupBundle("pathfinder_backup", characters = emptyList(), rulePacks = emptyList(), activeRulePack = null)
        val decoded = json.decodeFromString<BackupBundle>(json.encodeToString(backup))
        assertEquals("pathfinder_backup", decoded.kind)
        assertEquals(2, decoded.formatVersion)
    }

    @Test fun `bundled complete Pathfinder pack satisfies the application contract`() {
        val asset = File("src/main/assets/pathfinder-fr-complete.json")
        assertTrue("Le pack Pathfinder complet doit être embarqué.", asset.isFile)
        val pack = json.decodeFromString<RulePackEnvelope>(asset.readText())
        RulePackContracts.validatePack(pack, json)
        assertEquals(4_340, pack.rules.size)
        assertEquals(1_763, pack.rules.count { it.category == RuleCategory.FEAT })
        assertEquals(1_743, pack.rules.count { it.category == RuleCategory.SPELL })
        assertEquals(25, pack.rules.count { it.category == RuleCategory.SKILL })
        assertEquals(430, pack.rules.count { it.category == RuleCategory.CLASS })
        assertEquals(310, pack.rules.count { it.category == RuleCategory.ARCHETYPE })
        assertEquals(29, pack.rules.count { it.category == RuleCategory.RACE })
        assertEquals(40, pack.rules.count { it.category == RuleCategory.CONDITION })
        assertTrue(pack.rules.count { it.category == RuleCategory.SKILL && it.effects["trainedOnly"] == "true" } >= 5)
        assertTrue(pack.rules.filter { it.category == RuleCategory.SKILL }.all { it.effects["ability"] != null && it.effects["trainedOnly"] != null })
        assertTrue(pack.rules.filter { it.category == RuleCategory.SPELL }.all { spell ->
            spell.effects.keys.any { (it.startsWith("class.") || it.startsWith("spellList.")) && it.endsWith(".level") }
        })
        assertTrue(pack.rules.filter { it.category == RuleCategory.SPELL && it.effects.keys.any { key -> key.startsWith("spellList.") } }
            .all { spell -> spell.prerequisites.none { it.type == "feat" && it.key == "feat-sahir-afiyun" } })
        val playableClasses = pack.rules.filter { it.category == RuleCategory.CLASS && it.effects["classGroup"] != null }
        assertEquals(38, playableClasses.size)
        assertEquals(11, playableClasses.count { it.effects["classGroup"] == "core" })
        assertEquals(11, playableClasses.count { it.effects["classGroup"] == "supplemental" })
        assertEquals(10, playableClasses.count { it.effects["classGroup"] == "hybrid" })
        assertEquals(6, playableClasses.count { it.effects["classGroup"] == "occult" })
        val playableClassIds = playableClasses.mapTo(mutableSetOf()) { it.id }
        assertTrue(pack.rules.filter { it.category == RuleCategory.ARCHETYPE && it.effects["classId"] in playableClassIds }.size >= 300)
        val bard = playableClasses.first { it.name.lowercase().endsWith("barde") }
        assertEquals("1", bard.effects["maxSpellLevel.1"])
        assertEquals("2", bard.effects["maxSpellLevel.4"])
        assertTrue(pack.rules.count { it.category == RuleCategory.SPELL && it.effects["class.${bard.id}.level"] != null } >= 100)
        listOf("ensorceleur", "conjurateur", "psychiste", "spirite", "arcaniste", "magus").forEach { className ->
            val caster = pack.rules.first { rule ->
                rule.category == RuleCategory.CLASS && className in rule.name.lowercase() && rule.effects["maxSpellLevel.20"] != null
            }
            assertTrue("$className doit disposer de sorts liés.", pack.rules.any { it.category == RuleCategory.SPELL && it.effects["class.${caster.id}.level"] != null })
            assertTrue("$className doit disposer de compétences de classe.", caster.effects["classSkills"].orEmpty().isNotBlank())
        }
        val human = pack.rules.first { it.category == RuleCategory.RACE && "humain" in it.name.lowercase() }
        assertFalse(human.effects.keys.any { "escamotage" in it })
        val halfElf = pack.rules.first { it.id == "race-les-demi-elfes" }
        assertEquals("2", halfElf.effects["skill.skill-perception.racialBonus"])
        val elf = pack.rules.first { it.id == "race-les-elfes" }
        assertEquals("2", elf.effects["skill.skill-art-de-la-magie.racialBonus"])
        assertEquals("2", elf.effects["skill.skill-perception.racialBonus"])
        val arcaneArcher = pack.rules.first { it.id == "archetype-archer-occulte" }
        assertEquals(RuleCategory.ARCHETYPE, arcaneArcher.category)
        assertEquals("class-le-magus", arcaneArcher.effects["classId"])
        assertTrue("skill-perception" in arcaneArcher.effects["classSkillAdds"].orEmpty().split(','))
        assertTrue("skill-utilisation-d-objets-magiques" in arcaneArcher.effects["classSkillRemoves"].orEmpty().split(','))
        val defensiveGrace = pack.rules.first { it.id == "spell-grace-defensive" }
        val investigator = pack.rules.first { it.id == "class-l-enqueteur" }
        assertEquals("5", defensiveGrace.effects["class.${investigator.id}.level"])
        assertTrue(pack.rules.filter { it.category == RuleCategory.CLASS && Regex("compétences? de classe", RegexOption.IGNORE_CASE).containsMatchIn(it.description) }
            .all { !it.effects["classSkills"].isNullOrBlank() || !it.effects["classSkillsConditional"].isNullOrBlank() })
    }
}
