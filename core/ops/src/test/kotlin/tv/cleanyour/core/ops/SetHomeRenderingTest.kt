package tv.cleanyour.core.ops

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.Op
import tv.cleanyour.core.model.PackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SetHomeRenderingTest {
    private val renderer = ShellRenderer()

    @Test fun enablesTargetBeforeAssigningHomeRole() {
        val op = Op.SetHome(Component(PackageName("ru.sberdevices.starlauncher"), ".ui.mainscreen.MainActivity"))
        assertEquals(
            "pm enable --user 0 ru.sberdevices.starlauncher && cmd package set-home-activity --user 0 ru.sberdevices.starlauncher",
            renderer.render(op).lines.single().text,
        )
    }

    @Test fun usesOnlyValidatedPackageNameForRoleAssignment() {
        val op = Op.SetHome(Component(PackageName("com.vendor.home"), "Home\$Nested"))
        val line = renderer.render(op).lines.single().text
        assertEquals("pm enable --user 0 com.vendor.home && cmd package set-home-activity --user 0 com.vendor.home", line)
        assertFalse("\$" in line)
    }

    @Test fun componentGrammarRejectsShellSyntax() {
        assertFailsWith<IllegalArgumentException> {
            Component(PackageName("com.vendor.home"), "Home;id")
        }
    }
}
