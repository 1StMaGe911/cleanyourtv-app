package tv.cleanyour.core.planner

import tv.cleanyour.core.model.Op
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.model.SettingKey
import tv.cleanyour.core.ops.ShellRenderer
import tv.cleanyour.core.planner.PlannerFixtures.choices
import tv.cleanyour.core.planner.PlannerFixtures.facts
import tv.cleanyour.core.planner.PlannerFixtures.snapshot
import tv.cleanyour.core.spec.ProfileResolution
import tv.cleanyour.testing.fixtures.FakeIdGen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class InputKeyServicePlanTest {
    private val service = tv.cleanyour.core.model.Component(PlannerFixtures.launcher.pkg, ".InputKeyService")
    private val reader = "com.vendor.accessibility/.Reader"

    private fun planner() = DefaultPlanner(PlannerFixtures.clock, FakeIdGen(), ShellRenderer(), OverlayTransport(), "0.4.8")
    private fun request(on: Boolean) = PlanRequest.Setup(
        ProfileResolution.Exact(PlannerFixtures.profile()),
        choices(takeover = false).copy(inputKeyService = on),
        PlannerFixtures.artifact(),
        tv.cleanyour.core.model.Level.SIMPLE,
    )
    private fun ok(result: PlanResult): Plan = assertIs<PlanResult.Ok>(result, result.toString()).plan
    private fun refused(result: PlanResult): List<String> = assertIs<PlanResult.Refused>(result, result.toString()).reasons

    @Test fun offByDefaultDoesNotAddOrEnableTheService() {
        val p = ok(planner().plan(request(on = false), snapshot(), facts, emptyList()))
        assertTrue(p.steps.none { it.op is Op.AccessibilityAdd || it.op is Op.SettingsPut && it.op.key == SettingKey.ACCESSIBILITY_ENABLED })
    }

    @Test fun optedInAddsOnlyInputKeyServiceAndTurnsAccessibilityOnWhenSafe() {
        val p = ok(planner().plan(request(on = true), snapshot(), facts, emptyList()))
        assertEquals(listOf(Op.AccessibilityAdd(null, service), Op.SettingsPut(SettingKey.ACCESSIBILITY_ENABLED, "1")),
            p.steps.map { it.op }.filter { it is Op.AccessibilityAdd || it is Op.SettingsPut && it.key == SettingKey.ACCESSIBILITY_ENABLED })
    }

    @Test fun anExistingAccessibilityReaderIsPreservedWhenAccessibilityIsAlreadyOn() {
        val tv = snapshot().withSettings(mapOf(
            SettingKey.ENABLED_ACCESSIBILITY to reader,
            SettingKey.ACCESSIBILITY_ENABLED to "1",
        ))
        val p = ok(planner().plan(request(on = true), tv, facts, emptyList()))
        assertTrue(p.steps.any { it.op == Op.AccessibilityAdd(reader, service) })
        assertTrue(p.steps.none { it.op is Op.SettingsPut && it.op.key == SettingKey.ACCESSIBILITY_ENABLED })
    }

    @Test fun doesNotEnableOtherAccessibilityServicesAsASideEffect() {
        val tv = snapshot().withSettings(mapOf(
            SettingKey.ENABLED_ACCESSIBILITY to reader,
            SettingKey.ACCESSIBILITY_ENABLED to "0",
        ))
        assertEquals(
            listOf("accessibility is off on the TV and another app's service is listed; switching it on would start that one too"),
            refused(planner().plan(request(on = true), tv, facts, emptyList())),
        )
    }

    @Test fun anAlreadyListedServiceIsNotDuplicated() {
        val tv = snapshot().withSettings(mapOf(
            SettingKey.ENABLED_ACCESSIBILITY to service.flat,
            SettingKey.ACCESSIBILITY_ENABLED to "1",
        ))
        val p = ok(planner().plan(request(on = true), tv, facts, emptyList()))
        assertTrue(p.steps.none { it.op is Op.AccessibilityAdd })
        assertTrue(p.steps.none { it.op is Op.SettingsPut && it.op.key == SettingKey.ACCESSIBILITY_ENABLED })
    }
}
