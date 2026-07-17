package fr.pathfinder.companion.data

import fr.pathfinder.companion.model.*
import kotlinx.serialization.json.Json
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RulePackContractsTest {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = false; encodeDefaults = true }
    private val source = RuleSource(url = "https://www.pathfinder-fr.org/Wiki/test")
    private val baseRules = listOf(
        RuleRecord("race-human", RuleCategory.RACE, "Humain", "Race", source = source),
        RuleRecord("class-fighter", RuleCategory.CLASS, "Guerrier", "Classe", source = source),
        RuleRecord("feat-dodge", RuleCategory.FEAT, "Esquive", "Don", prerequisites = listOf(Prerequisite("ability", "DEXTERITY", ">=", "13")), source = source),
    )

    private fun pack(id: String = "pack", version: Int = 1, rules: List<RuleRecord> = baseRules): RulePackEnvelope {
        val digest = RulePackContracts.digest(rules, json)
        return RulePackEnvelope("pathfinder_rule_pack", packId = id, packVersion = version, generatedAt = 1, rules = rules, contentSha256 = digest)
    }

    @Test fun `version and digest are part of immutable storage identity`() {
        val first = pack()
        val second = pack(version = 2)
        assertNotEquals(first.ref().storageKey, second.ref().storageKey)
        RulePackContracts.validatePack(first, json)
        RulePackContracts.validatePack(second, json)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `dangling related rule is rejected`() {
        val rules = baseRules + RuleRecord("list", RuleCategory.SPELL_LIST, "Liste", "Liste", relatedRuleIds = listOf("missing"), effects = mapOf("classId" to "class-fighter"), source = source)
        RulePackContracts.validatePack(pack(rules = rules), json)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `character reference category mismatch is rejected`() {
        val candidate = pack()
        val character = CharacterSheet(
            id = "safe-id",
            name = "Test",
            raceId = "class-fighter",
            classId = "class-fighter",
            rulePackId = candidate.packId,
            rulePackVersion = candidate.packVersion,
            rulePackSha256 = candidate.contentSha256,
        )
        RulePackContracts.validateCharacter(character, candidate.rules, candidate.ref())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unsafe imported character id is rejected`() {
        val candidate = pack()
        val character = CharacterSheet(
            id = "bad/id?route",
            name = "Test",
            raceId = "race-human",
            classId = "class-fighter",
            rulePackId = candidate.packId,
            rulePackVersion = candidate.packVersion,
            rulePackSha256 = candidate.contentSha256,
        )
        RulePackContracts.validateCharacter(character, candidate.rules, candidate.ref())
    }
}
