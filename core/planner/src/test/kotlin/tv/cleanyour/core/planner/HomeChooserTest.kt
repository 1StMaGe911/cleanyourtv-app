package tv.cleanyour.core.planner

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.EnabledState
import tv.cleanyour.core.model.HomeClaimant
import tv.cleanyour.core.model.HomeResolution
import tv.cleanyour.core.model.Op
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.model.PackageState
import tv.cleanyour.core.model.Snapshot
import tv.cleanyour.core.model.TestedInfo
import tv.cleanyour.core.planner.PlannerFixtures.plan
import tv.cleanyour.core.planner.PlannerFixtures.profile
import tv.cleanyour.core.planner.PlannerFixtures.refused
import tv.cleanyour.core.planner.PlannerFixtures.snapshot
import tv.cleanyour.core.planner.PlannerFixtures.stock
import tv.cleanyour.core.spec.KnownLaunchers
import tv.cleanyour.core.store.SnapshotCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// WP4 item 3 (B5): HOME answers with the system chooser (`resolve-activity` gives
// android/com.android.internal.app.ResolverActivity when two home screens tie) or with nothing at
// all. Then every HOME claimant, and the TV's stock home too, must still be protected outside the
// home screen switch: neither SwitchOff nor Leftovers may plan one, and the engine's live check
// (the same SwitchOffRule) refuses one.
class HomeChooserTest {
    private val chooser = Component(PackageName("android"), "com.android.internal.app.ResolverActivity")
    private val launcherx = KnownLaunchers.LAUNCHERX
    private val vendorHome = Component(PackageName("com.mitv.tvhome"), ".MainActivity")
    private val persons = Component(PackageName("com.spocky.projengmenu"), ".ui.home.MainActivity")
    private fun sys(label: String) = PackageState(EnabledState.ENABLED, true, 1, null, false, false, label, false)
    private val extra = mapOf(
        launcherx.pkg to sys("Google TV Home"), vendorHome.pkg to sys("PatchWall"),
        persons.pkg to PackageState(EnabledState.ENABLED, false, 1, null, false, false, "Projectivy", false),
    )

    private fun tv(resolved: Component?, claimants: List<Component>): Snapshot = snapshot(extra = extra).let { s ->
        s.copy(home = HomeResolution(resolved, claimants.mapIndexed { i, c -> HomeClaimant(c, 10 - i) })).let { it.copy(contentHash = SnapshotCodec.hash(it)) }
    }

    @Test fun everyClaimantAndTheStockHomeAreProtectedWhileHomeIsTheChooserOrNothing() {
        val claimants = listOf(stock, launcherx, vendorHome, persons)
        for (resolved in listOf(chooser, null)) {
            val s = tv(resolved, claimants)
            for (stockLaunchers in listOf(listOf(stock), emptyList())) {
                val p = profile().copy(stockLaunchers = stockLaunchers)
                for (c in claimants) {
                    assertNotNull(SwitchOffRule.reason(c.pkg, s.packages[c.pkg], p, s, stockLaunchers), "${c.flat} with HOME ${resolved?.flat}, stock $stockLaunchers")
                    assertNotNull(SwitchOffRule.reason(c.pkg, s.packages[c.pkg], null, s, emptyList()), "${c.flat} with no profile")
                }
                assertNotNull(SwitchOffRule.reason(stock.pkg, s.packages[stock.pkg], p, s, stockLaunchers), "the stock home")
            }
            // The planner (no profile source: no stock launchers known) refuses each one.
            for (c in claimants) assertTrue(refused(PlanRequest.SwitchOff(setOf(c.pkg)), snapshot = s).single().contains("cannot be switched off"), c.flat)
            // Leftovers skips nothing silently: a home screen there is a refusal, never a step.
            val r = PlannerFixtures.planner().plan(PlanRequest.Leftovers(claimants.map { it.pkg }.toSet()), s, PlannerFixtures.facts, emptyList())
            if (r is PlanResult.Ok) assertTrue(r.plan.steps.none { it.op is Op.Disable })
        }
    }

    // Only a claimant is known to be a home screen, so a known TV home screen that HOME does not
    // list (it lost the claim, or the list read short) is protected too while HOME is undecided.
    @Test fun aKnownStockHomeThatIsNotAClaimantIsProtectedWhileHomeIsUndecided() {
        for (resolved in listOf(chooser, null, Component(PackageName("com.android.tv.settings"), ".system.FallbackHome"))) {
            val s = tv(resolved, listOf(persons))
            for (known in listOf(KnownLaunchers.TVLAUNCHER, launcherx)) {
                assertNotNull(SwitchOffRule.reason(known.pkg, s.packages[known.pkg], null, s, emptyList()), "${known.flat} with HOME ${resolved?.flat}")
            }
        }
        // With a real answer the rule is as before: a known launcher HOME does not name stays a choice
        // only where the profile does not list it as stock.
        val decided = tv(persons, listOf(persons))
        assertNull(SwitchOffRule.reason(launcherx.pkg, decided.packages[launcherx.pkg], null, decided, emptyList()))
        assertNotNull(SwitchOffRule.reason(launcherx.pkg, decided.packages[launcherx.pkg], null, decided, listOf(launcherx)))
    }

    // Inside the switch the TV's own home screen still goes off as before, the chooser answering HOME.
    // WP4 item 4: the SetHome's prior (the recorded stock Home) is the stock home, never the chooser,
    // setupwraith's RecoveryActivity, a FallbackHome or nothing.
    @Test fun theSwitchStillTakesOverFromTheChooserAndRecordsTheStockHome() {
        val placeholders = listOf(chooser, Component(PackageName("com.google.android.tungsten.setupwraith"), ".RecoveryActivity"),
            Component(PackageName("com.android.tv.settings"), ".system.FallbackHome"), null)
        for (resolved in placeholders) {
            val p = plan(PlannerFixtures.setup(), snapshot = tv(resolved, listOf(stock)))
            assertTrue(Op.Disable(stock.pkg) in p.steps.map { it.op }, "${resolved?.flat}")
            assertTrue(Op.SetHome(stock) in p.sections.single().rollback, "${resolved?.flat}")
            assertEquals(stock, p.steps.single { it.op is Op.SetHome }.prior?.home, "${resolved?.flat}")
        }
        // A real home screen answering HOME is recorded as it is.
        val p = plan(PlannerFixtures.setup(), snapshot = tv(stock, listOf(stock)))
        assertEquals(stock, p.steps.single { it.op is Op.SetHome }.prior?.home)
    }

    @Test fun leranYandexHomeIsDisabledOnlyAfterTheNewHomeIsVerified() {
        val yandex = Component(PackageName("com.yandex.tv.home"), ".HomeActivity")
        val leran = profile().copy(id = "leran-32sn4500", stockLaunchers = listOf(yandex), neverDisable = emptySet(),
            tested = TestedInfo("owner-approved test", "4324037039", null, false, candidate = true))
        val base = snapshot(home = yandex, claimants = listOf(yandex), extra = mapOf(yandex.pkg to sys("Yandex TV")))
        val leranFacts = base.facts.copy(manufacturer = "LERAN", brand = "LERAN", model = "32SN4500",
            device = "32SN4500.PT320AT02-5", sdk = 30,
            fingerprint = "LERAN/32SN4500.PT320AT02-5/32SN4500.PT320AT02-5:11/RP1A.200720.011/4324037039:user/dev-keys")
        val s = base.copy(facts = leranFacts).let { it.copy(contentHash = SnapshotCodec.hash(it)) }
        val setupPlan = plan(PlannerFixtures.setup(profile = leran), snapshot = s)
        val ops = setupPlan.steps.map { it.op }
        val setHome = ops.indexOf(Op.SetHome(PlannerFixtures.launcher))
        val verifies = ops.withIndex().filter { it.value == Op.VerifyHome(PlannerFixtures.launcher) }.map { it.index }
        val reboot = ops.indexOf(Op.Reboot)
        val watchdog = ops.indexOfFirst { it is Op.ArmHomeWatchdog }
        val disableYandex = ops.indexOf(Op.Disable(yandex.pkg))

        assertEquals(3, verifies.size, "HOME is checked before reboot, after reboot, and after Yandex is disabled")
        assertTrue(setHome < verifies[0] && verifies[0] < reboot && reboot < watchdog &&
            watchdog < verifies[1] && verifies[1] < disableYandex && disableYandex < verifies[2], ops.toString())
        assertEquals(watchdog, setupPlan.sections.single().from, "the guarded section starts after reboot")
        assertEquals(verifies[2], setupPlan.sections.single().to, "the guarded check includes the post-disable HOME verification")
        assertTrue(Op.Enable(yandex.pkg) in setupPlan.sections.single().rollback, "rollback re-enables Yandex before restoring its HOME")

        val otherProfile = leran.copy(id = "another-tv")
        val noWizard = s.copy(packages = s.packages - PlannerFixtures.wizard).let { it.copy(contentHash = SnapshotCodec.hash(it)) }
        val other = plan(PlannerFixtures.setup(profile = otherProfile), snapshot = noWizard)
        val otherOps = other.steps.map { it.op }
        assertTrue(Op.Reboot !in otherOps, "the automatic reboot check is limited to the exact LERAN profile")
        assertTrue(otherOps.indexOf(Op.Disable(yandex.pkg)) < otherOps.indexOf(Op.SetHome(PlannerFixtures.launcher)),
            "the delayed disable is limited to the exact LERAN profile")
    }

}
