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

    @Test fun assignsHomeRoleByPackageAfterPlannerEnablesTarget() {
        val op = Op.SetHome(Component(PackageName("ru.sberdevices.starlauncher"), ".ui.mainscreen.MainActivity"))
        assertEquals(
            "cmd package set-home-activity --user 0 ru.sberdevices.starlauncher",
            renderer.render(op).lines.single().text,
        )
    }

    @Test fun roleAssignmentDoesNotDependOnVendorActivityClassName() {
        val op = Op.SetHome(Component(PackageName("com.vendor.home"), "Home\$Nested"))
        assertEquals(
            "cmd package set-home-activity --user 0 com.vendor.home",
            renderer.render(op).lines.single().text,
        )
    }

    @Test fun componentGrammarRejectsShellSyntax() {
        assertFailsWith<IllegalArgumentException> {
            Component(PackageName("com.vendor.home"), "Home;id")
        }
    }
}
