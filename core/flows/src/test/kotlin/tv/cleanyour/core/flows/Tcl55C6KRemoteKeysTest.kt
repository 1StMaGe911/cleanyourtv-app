package tv.cleanyour.core.flows

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.HomeClaimant
import tv.cleanyour.core.model.HomeResolution
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.spec.LauncherConfigDoc
import tv.cleanyour.core.spec.HomeHelperKeys
import tv.cleanyour.core.store.SnapshotCodec
import tv.cleanyour.testing.fixtures.Samples
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class Tcl55C6KRemoteKeysTest {
    private val launcherx = Component(PackageName("com.google.android.apps.tv.launcherx"), ".home.HomeActivity")

    private fun target(
        model: String,
        device: String,
        fingerprint: String,
    ): Pair<tv.cleanyour.core.model.DeviceFacts, tv.cleanyour.core.model.Snapshot> {
        val base = Samples.miTvSnapshot()
        val facts = base.facts.copy(
            brand = "TCL",
            manufacturer = "TCL",
            model = model,
            device = device,
            fingerprint = fingerprint,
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

    private fun g08() = target(
        model = "Smart TV Pro",
        device = "G08",
        fingerprint = "TCL/G08_4K_GB/G08:14/UTT2.250416.001 AU02",
    )

    private fun g13() = target(
        model = "Smart TV",
        device = "G13",
        fingerprint = "TCL/G13_2K_GB/G13:14/UKN2.241110.001 AU10",
    )

    @Test fun matches55C6KG08EvenThoughAndroidReportsOnlySmartTvPro() {
        val (facts, snapshot) = g08()
        val result = Tcl55C6KRemoteKeys.apply(LauncherConfigDoc(), facts, snapshot, PackageName("com.tcl.tv"))
        assertEquals(listOf(83), result.settingsKeyKeycodes)
        assertEquals(listOf("4001:com.tcl.tv"), result.appKeys)
        assertEquals(true, HomeHelperKeys.keyFilterOf(result))
    }

    @Test fun matches32S4KG13EvenThoughAndroidReportsOnlySmartTv() {
        val (facts, snapshot) = g13()
        val result = Tcl55C6KRemoteKeys.apply(LauncherConfigDoc(), facts, snapshot, PackageName("com.mediatek.wwtv.tvcenter"))
        assertEquals(listOf(83), result.settingsKeyKeycodes)
        assertEquals(listOf("4001:com.mediatek.wwtv.tvcenter"), result.appKeys)
        assertEquals(true, HomeHelperKeys.keyFilterOf(result))
    }

    @Test fun doesNotAssumeTheCodesForOtherTclBoardsOrFirmware() {
        val (g08Facts, g08Snapshot) = target("Smart TV Pro", "G08", "TCL/G08_4K_GB/G08:14/OTHER_BUILD")
        assertEquals(LauncherConfigDoc(), Tcl55C6KRemoteKeys.apply(LauncherConfigDoc(), g08Facts, g08Snapshot, PackageName("com.tcl.tv")))
        val (g09Facts, g09Snapshot) = target("Smart TV Pro", "G09", "TCL/G09_4K_GB/G09:14/UTT2.250416.001")
        assertEquals(LauncherConfigDoc(), Tcl55C6KRemoteKeys.apply(LauncherConfigDoc(), g09Facts, g09Snapshot, PackageName("com.tcl.tv")))
    }

    @Test fun doesNotOverwriteAnExistingTvButtonMapping() {
        val (facts, snapshot) = g08()
        val doc = LauncherConfigDoc(appKeys = listOf("4001:com.example.app"))
        assertEquals(doc, Tcl55C6KRemoteKeys.apply(doc, facts, snapshot, PackageName("com.tcl.tv")))
    }

    @Test fun doesNotShadowAnExistingSettingsAction() {
        val (facts, snapshot) = g08()
        val doc = LauncherConfigDoc(appKeys = listOf("83:com.example.app"))
        assertEquals(doc, Tcl55C6KRemoteKeys.apply(doc, facts, snapshot, PackageName("com.tcl.tv")))
    }

    @Test fun isIdempotentAndPreservesUnrelatedMappings() {
        val (facts, snapshot) = g08()
        val original = LauncherConfigDoc(appKeys = listOf("4062:com.netflix.ninja"))
        val once = Tcl55C6KRemoteKeys.apply(original, facts, snapshot, PackageName("com.tcl.tv"))
        val twice = Tcl55C6KRemoteKeys.apply(once, facts, snapshot, PackageName("com.tcl.tv"))
        assertEquals(once, twice)
        assertEquals(listOf("4062:com.netflix.ninja", "4001:com.tcl.tv"), twice.appKeys)
        assertNotEquals(original, once)
    }
}
