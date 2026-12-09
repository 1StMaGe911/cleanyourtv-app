package tv.cleanyour.core.ops

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.Op
import tv.cleanyour.core.model.PackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SetHomeRenderingTest {
    private val renderer = ShellRenderer()

    @Test fun assignsHomeRoleWithOneCommandAfterPlannerEnablesTarget() {
        val op = Op.SetHome(Component(PackageName("ru.sberdevices.starlauncher"), ".ui.mainscreen.MainActivity"))
        assertEquals(
            "cmd package set-home-activity --user 0 ru.sberdevices.starlauncher/.ui.mainscreen.MainActivity",
            renderer.render(op).lines.single().text,
        )
    }

    @Test fun usesValidatedFlattenedComponentForRoleAssignment() {
        val op = Op.SetHome(Component(PackageName("com.vendor.home"), "Home\$Nested"))
        val line = renderer.render(op).lines.single().text
        assertEquals("cmd package set-home-activity --user 0 com.vendor.home/Home" + '\\' + '
    }

    @Test fun componentGrammarRejectsShellSyntax() {
        assertFailsWith<IllegalArgumentException> {
            Component(PackageName("com.vendor.home"), "Home;id")
        }
    }
}
 + "Nested", line)
        assertTrue("\\$" in line)
    }

    @Test fun componentGrammarRejectsShellSyntax() {
        assertFailsWith<IllegalArgumentException> {
            Component(PackageName("com.vendor.home"), "Home;id")
        }
    }
}
