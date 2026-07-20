package fr.pathfinder.companion.ui

import fr.pathfinder.companion.model.RuleCategory
import fr.pathfinder.companion.model.RuleRecord
import fr.pathfinder.companion.model.RuleSource
import org.junit.Assert.assertEquals
import org.junit.Test

class AppViewModelSkillTest {
    @Test fun `archetype additions and removals change the base class skills`() {
        val source = RuleSource(url = "https://www.pathfinder-fr.org/Wiki/Pathfinder-RPG.Test.ashx")
        val baseClass = RuleRecord(
            id = "class-magus",
            category = RuleCategory.CLASS,
            name = "Magus",
            description = "",
            effects = mapOf("classSkills" to "skill-arcana,skill-use-magic-device"),
            source = source,
        )
        val archetype = RuleRecord(
            id = "archetype-arcane-archer",
            category = RuleCategory.ARCHETYPE,
            name = "Archer occulte",
            description = "",
            effects = mapOf(
                "classId" to baseClass.id,
                "classSkillAdds" to "skill-perception",
                "classSkillRemoves" to "skill-use-magic-device",
            ),
            source = source,
        )

        assertEquals(
            setOf("skill-arcana", "skill-perception"),
            resolvedClassSkillIds(baseClass, archetype),
        )
    }
}
