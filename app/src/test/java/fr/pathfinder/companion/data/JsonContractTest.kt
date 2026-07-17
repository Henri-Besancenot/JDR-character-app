package fr.pathfinder.companion.data

import fr.pathfinder.companion.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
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
}
