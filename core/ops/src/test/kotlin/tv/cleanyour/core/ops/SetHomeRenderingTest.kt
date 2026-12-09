package tv.cleanyour.core.ops

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.Op
import tv.cleanyour.core.model.PackageName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SetHomeRenderingTest {
    private val renderer = ShellRenderer()

    @Test fun emitsTheUnquotedSaluteCompatibleCommand() {
        val op = Op.SetHome(Component(PackageName("ru.sberdevices.starlauncher"), ".ui.mainscreen.MainActivity"))
        assertEquals(
            "cmd package set-home-activity --user 0 ru.sberdevices.starlauncher/.ui.mainscreen.MainActivity",
            renderer.render(op).lines.single().text,
        )
    }

    @Test fun escapesDollarInValidatedInnerClassNames() {
        val op = Op.SetHome(Component(PackageName("com.vendor.home"), "Home\$Nested"))
        val expected = "cmd package set-home-activity --user 0 " +
            "com.vendor.home/Home" + "\\" + "\$" + "Nested"
        assertEquals(expected, renderer.render(op).lines.single().text)
    }

    @Test fun componentGrammarRejectsShellSyntax() {
        assertFailsWith<IllegalArgumentException> {
            Component(PackageName("com.vendor.home"), "Home;id")
        }
    }
}
