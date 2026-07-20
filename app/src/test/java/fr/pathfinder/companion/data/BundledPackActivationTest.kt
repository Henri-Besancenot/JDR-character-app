package fr.pathfinder.companion.data

import fr.pathfinder.companion.model.RulePackRef
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledPackActivationTest {
    private val bundled = RulePackRef("pathfinder-fr-complet", 1, "b".repeat(64))

    @Test fun `updated official bundled digest replaces the older active digest`() {
        val older = RulePackRef(bundled.packId, 1, "a".repeat(64))
        assertTrue(shouldActivateBundledPack(older, bundled))
    }

    @Test fun `starter or missing active pack selects the bundled corpus`() {
        val starter = RulePackRef(PathfinderRepository.STARTER_PACK, 1, "a".repeat(64))
        assertTrue(shouldActivateBundledPack(null, bundled))
        assertTrue(shouldActivateBundledPack(starter, bundled))
    }

    @Test fun `custom selection and current bundled digest are preserved`() {
        val custom = RulePackRef("mes-regles", 3, "c".repeat(64))
        assertFalse(shouldActivateBundledPack(custom, bundled))
        assertFalse(shouldActivateBundledPack(bundled, bundled))
    }

    @Test fun `malformed persisted identity falls back without breaking the active flow`() {
        assertTrue(parsePersistedPackRef("not-a-pack-key") == null)
        assertTrue(parsePersistedPackRef(null) == null)
        assertTrue(parsePersistedPackRef(bundled.storageKey) == bundled)
    }
}
