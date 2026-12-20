package tv.cleanyour.core.flows

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.HomeClaimant
import tv.cleanyour.core.model.HomeResolution
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.spec.LauncherConfigDoc
import tv.cleanyour.core.store.SnapshotCodec
import tv.cleanyour.testing.fixtures.Samples
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class Tcl55C6KRemoteKeysTest {
    private val launcherx = Component(PackageName("com.google.android.apps.tv.launcherx"), ".home.HomeActivity")

    private fun target(model: String = "55C6K", device: String = "G08"): Pair<tv.cleanyour.core.model.DeviceFacts, tv.cleanyour.core.model.Snapshot> {
        val base = Samples.miTvSnapshot()
        val facts = base.facts.copy(
            brand = "TCL",
            manufacturer = "TCL",
            model = model,
            device = device,
            hasGms = true,
            sdk = 34,
        )
        val snapshot = base.copy(
            facts = facts,
            packages = base.packages + (launcherx.pkg to base.packages.values.first()),
            home = HomeResolution(launcherx, listOf(HomeClaimant(launcherx, 2))),
        ).let { it.copy(contentHash = SnapshotCodec.hash(it)) }
        return facts to snapshot
    }

    @Test fun addsOnlyTheTwoVerified55C6KG08Mappings() {
        val (facts, snapshot) = target()
        val result = Tcl55C6KRemoteKeys.apply(LauncherConfigDoc(), facts, snapshot, PackageName("com.tcl.tv"))
        assertEquals(listOf(83), result.settingsKeyKeycodes)
        assertEquals(listOf("4001:com.tcl.tv"), result.appKeys)
    }

    @Test fun doesNotAssumeTheCodesForOtherTclModelsOrRemoteGenerations() {
        val (facts, snapshot) = target(model = "55C755")
        assertEquals(LauncherConfigDoc(), Tcl55C6KRemoteKeys.apply(LauncherConfigDoc(), facts, snapshot, PackageName("com.tcl.tv")))
        val (g09Facts, g09Snapshot) = target(device = "G09")
        assertEquals(LauncherConfigDoc(), Tcl55C6KRemoteKeys.apply(LauncherConfigDoc(), g09Facts, g09Snapshot, PackageName("com.tcl.tv")))
    }

    @Test fun doesNotOverwriteAnExistingTvButtonMapping() {
        val (facts, snapshot) = target()
        val doc = LauncherConfigDoc(appKeys = listOf("4001:com.example.app"))
        assertEquals(doc, Tcl55C6KRemoteKeys.apply(doc, facts, snapshot, PackageName("com.tcl.tv")))
    }

    @Test fun doesNotShadowAnExistingSettingsAction() {
        val (facts, snapshot) = target()
        val doc = LauncherConfigDoc(appKeys = listOf("83:com.example.app"))
        assertEquals(doc, Tcl55C6KRemoteKeys.apply(doc, facts, snapshot, PackageName("com.tcl.tv")))
    }

    @Test fun isIdempotentAndPreservesUnrelatedMappings() {
        val (facts, snapshot) = target()
        val original = LauncherConfigDoc(appKeys = listOf("4062:com.netflix.ninja"))
        val once = Tcl55C6KRemoteKeys.apply(original, facts, snapshot, PackageName("com.tcl.tv"))
        val twice = Tcl55C6KRemoteKeys.apply(once, facts, snapshot, PackageName("com.tcl.tv"))
        assertEquals(once, twice)
        assertEquals(listOf("4062:com.netflix.ninja", "4001:com.tcl.tv"), twice.appKeys)
        assertNotEquals(original, once)
    }
}
