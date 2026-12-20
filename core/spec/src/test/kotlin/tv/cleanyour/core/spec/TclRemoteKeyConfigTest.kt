package tv.cleanyour.core.spec

import org.junit.Test
import tv.cleanyour.core.model.PackageName
import kotlin.test.assertEquals
import kotlin.test.assertIs

class TclRemoteKeyConfigTest {
    private val liveTv = PackageName("com.tcl.tv")

    @Test fun addsOnlyVerifiedCodesAndPreservesOtherConfig() {
        val original = LauncherConfigDoc(
            settingsKeyKeycodes = listOf(17),
            appKeys = listOf("4062:com.netflix.ninja", "scan:472:com.example.app"),
            columns = 5,
        )
        val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
        assertEquals(listOf(17, 83), result.doc.settingsKeyKeycodes)
        assertEquals(
            listOf("4062:com.netflix.ninja", "scan:472:com.example.app", "4001:com.tcl.tv"),
            result.doc.appKeys,
        )
        assertEquals(5, result.doc.columns)
        assertEquals(listOf("4062:com.netflix.ninja", "scan:472:com.example.app"), original.appKeys)
    }

    @Test fun identicalExistingMappingsAreIdempotent() {
        val original = LauncherConfigDoc(
            settingsKeyKeycodes = listOf(83),
            appKeys = listOf("4001:com.tcl.tv"),
        )
        val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
        assertEquals(original, result.doc)
    }

    @Test fun refusesTvKeyAlreadyMappedToAnotherTarget() {
        val original = LauncherConfigDoc(appKeys = listOf("4001:com.netflix.ninja"))
        val result = assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
        assertEquals(listOf("4001:com.netflix.ninja"), original.appKeys)
        assertEquals("TV keycode 4001 is already mapped to com.netflix.ninja", result.reason)
    }

    @Test fun refusesSettingsKeyAlreadyMappedAsAnAppKey() {
        val original = LauncherConfigDoc(appKeys = listOf("83:com.example.app"))
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
    }

    @Test fun refusesTvKeyAlreadyAssignedToSettings() {
        val original = LauncherConfigDoc(settingsKeyKeycodes = listOf(4001))
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
    }

    @Test fun refusesAndroidSettingsKeyAsTheTvKeyEvenWhenNotExplicitlyListed() {
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(LauncherConfigDoc(), setOf(83), 176, liveTv)
        )
    }

    @Test fun refusesOverlappingOrInvalidCodes() {
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(LauncherConfigDoc(), setOf(4001), 4001, liveTv)
        )
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(LauncherConfigDoc(), setOf(0), 4001, liveTv)
        )
    }

    @Test fun knownSymbolicEntriesAreResolvedLikeAndroidKeyEvent() {
        val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(
                LauncherConfigDoc(appKeys = listOf("KEYCODE_BUTTON_3:com.example.app")),
                setOf(83), emptySet(), 4001, liveTv,
            )
        )
        assertEquals(
            listOf("KEYCODE_BUTTON_3:com.example.app", "4001:com.tcl.tv"),
            result.doc.appKeys,
        )
    }

    @Test fun symbolicSettingsConflictIsDetectedByResolvedNumericCode() {
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(
                LauncherConfigDoc(appKeys = listOf("KEYCODE_NOTIFICATION:com.example.app")),
                setOf(83), emptySet(), 4001, liveTv,
            )
        )
    }

    @Test fun unknownSymbolicEntriesFailClosed() {
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(
                LauncherConfigDoc(appKeys = listOf("KEYCODE_VENDOR_FUTURE:com.example.app")),
                setOf(83), emptySet(), 4001, liveTv,
            )
        )
    }

    @Test fun scancodeEntriesArePreservedAndDoNotCollideWithKeycodes() {
        val original = LauncherConfigDoc(appKeys = listOf("scan:561:com.example.app"))
        val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
        assertEquals(listOf("scan:561:com.example.app", "4001:com.tcl.tv"), result.doc.appKeys)
    }

    @Test fun holdAndFrontEntriesDoNotBlockAddingTheTapMapping() {
        for (entry in listOf("hold:4001:com.example.app", "front:4001:com.example.app")) {
            val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
                TclRemoteKeyConfig.merge(LauncherConfigDoc(appKeys = listOf(entry)), setOf(83), emptySet(), 4001, liveTv)
            )
            assertEquals(listOf(entry, "4001:com.tcl.tv"), result.doc.appKeys)
        }
    }

    @Test fun distinctHoldAndFrontTargetsMayShareTheTapKeycode() {
        val original = LauncherConfigDoc(
            appKeys = listOf(
                "4001:com.tcl.tv",
                "hold:4001:com.example.longpress",
                "front:4001:com.example.alternate",
            ),
        )
        val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
        assertEquals(original, result.doc)
    }

    @Test fun holdAndFrontTargetsStillConflictWithTheSettingsKey() {
        for (entry in listOf("hold:83:com.example.app", "front:83:com.example.app")) {
            assertIs<TclRemoteKeyConfig.Result.Rejected>(
                TclRemoteKeyConfig.merge(LauncherConfigDoc(appKeys = listOf(entry)), setOf(83), emptySet(), 4001, liveTv)
            )
        }
    }

    @Test fun nestedKeyPrefixesAreRejectedLikeTheLauncherParser() {
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(
                LauncherConfigDoc(appKeys = listOf("hold:front:4001:com.example.app")),
                setOf(83), emptySet(), 4001, liveTv,
            )
        )
    }

    @Test fun identicalHoldMappingDoesNotReplaceTheTapMapping() {
        val original = LauncherConfigDoc(appKeys = listOf("hold:4001:com.tcl.tv"))
        val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        )
        assertEquals(listOf("hold:4001:com.tcl.tv", "4001:com.tcl.tv"), result.doc.appKeys)
    }
    @Test fun mergedMappingsSurviveLauncherConfigEncodeDecode() {
        val original = LauncherConfigDoc(
            settingsKeyKeycodes = listOf(17),
            appKeys = listOf("scan:561:com.example.app"),
            columns = 5,
        )
        val merged = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(original, setOf(83), emptySet(), 4001, liveTv)
        ).doc

        val decoded = assertIs<DecodeResult.Ok>(LauncherConfigCodec.decode(LauncherConfigCodec.encode(merged)))
        assertEquals(listOf(17, 83), decoded.doc.settingsKeyKeycodes)
        assertEquals(listOf("scan:561:com.example.app", "4001:com.tcl.tv"), decoded.doc.appKeys)
        assertEquals(5, decoded.doc.columns)
    }

    @Test fun refusesNavigationKeysThatTheHomeScreenNeeds() {
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(LauncherConfigDoc(), setOf(19), 4001, liveTv)
        )
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(LauncherConfigDoc(), setOf(83), 23, liveTv)
        )
    }

    @Test fun rejectsSignedOrOverlongNumericAppKeySyntax() {
        for (entry in listOf("+4001:com.example.app", "scan:+561:com.example.app", "scan:0000001:com.example.app")) {
            assertIs<TclRemoteKeyConfig.Result.Rejected>(
                TclRemoteKeyConfig.merge(LauncherConfigDoc(appKeys = listOf(entry)), setOf(83), emptySet(), 4001, liveTv)
            )
        }
    }

    @Test fun refusesAppKeyCodesOutsideLaunchersSixDigitParser() {
        for (entry in listOf("1000000:com.example.app", "scan:1000000:com.example.app")) {
            assertIs<TclRemoteKeyConfig.Result.Rejected>(
                TclRemoteKeyConfig.merge(LauncherConfigDoc(appKeys = listOf(entry)), setOf(83), emptySet(), 4001, liveTv)
            )
        }
    }


    @Test fun refusesSettingsScancodeAlreadyMappedByAnyAppKeyNamespace() {
        for (entry in listOf(
            "scan:561:com.example.app",
            "hold:scan:561:com.example.app",
            "front:scan:561:com.example.app",
        )) {
            assertIs<TclRemoteKeyConfig.Result.Rejected>(
                TclRemoteKeyConfig.merge(
                    LauncherConfigDoc(appKeys = listOf(entry)),
                    setOf(83), setOf(561), 4001, liveTv,
                )
            )
        }
    }

    @Test fun unrelatedScancodesRemainAllowedWhenSettingsScancodeIsKnown() {
        val result = assertIs<TclRemoteKeyConfig.Result.Ready>(
            TclRemoteKeyConfig.merge(
                LauncherConfigDoc(appKeys = listOf("scan:562:com.example.app")),
                setOf(83), setOf(561), 4001, liveTv,
            )
        )
        assertEquals(listOf("scan:562:com.example.app", "4001:com.tcl.tv"), result.doc.appKeys)
    }

    @Test fun rejectsInvalidSettingsScancodes() {
        assertIs<TclRemoteKeyConfig.Result.Rejected>(
            TclRemoteKeyConfig.merge(LauncherConfigDoc(), setOf(83), setOf(0), 4001, liveTv)
        )
    }

}
