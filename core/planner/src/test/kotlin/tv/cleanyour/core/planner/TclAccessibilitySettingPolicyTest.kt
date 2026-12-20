package tv.cleanyour.core.planner

import kotlin.test.Test
import kotlin.test.assertEquals

class TclAccessibilitySettingPolicyTest {
    @Test fun restoresExplicitOffOnlyWhenNoServicesRemain() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.Ready("1", "0"),
            TclAccessibilitySettingPolicy.restore("0", "1", "1", null),
        )
    }

    @Test fun restoresUnsetPriorValueWithoutInventingAnExplicitOff() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.Ready("1", null),
            TclAccessibilitySettingPolicy.restore(null, "1", "1", ""),
        )
    }

    @Test fun doesNotTurnOffAccessibilityThatWasAlreadyOn() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.NotOwned,
            TclAccessibilitySettingPolicy.restore("1", "1", "1", null),
        )
    }

    @Test fun doesNotTurnOffWhenAnUnrelatedServiceRemainsEnabled() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.KeepEnabledForOtherServices,
            TclAccessibilitySettingPolicy.restore("0", "1", "1", "com.example.reader/.ReaderService"),
        )
    }

    @Test fun refusesWhenTheGlobalSettingNoLongerMatchesOurWrite() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.Conflict,
            TclAccessibilitySettingPolicy.restore("0", "1", "0", null),
        )
    }

    @Test fun refusesUnknownOrMalformedState() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.Conflict,
            TclAccessibilitySettingPolicy.restore("maybe", "1", "1", null),
        )
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.Conflict,
            TclAccessibilitySettingPolicy.restore("0", "1", "1", "not-a-component"),
        )
    }

    @Test fun validatesTheFullServiceListUsingTheSharedComponentGrammar() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.KeepEnabledForOtherServices,
            TclAccessibilitySettingPolicy.restore("0", "1", "1", "com.example.reader/.ReaderService:com.vendor.assist/.AssistService"),
        )
        val tooMany = (1..17).joinToString(":") { "com.example.app$it/.Service" }
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.Conflict,
            TclAccessibilitySettingPolicy.restore("0", "1", "1", tooMany),
        )
    }

    @Test fun doesNotClaimOwnershipIfThisTransactionDidNotEnableAccessibility() {
        assertEquals(
            TclAccessibilitySettingPolicy.Restore.NotOwned,
            TclAccessibilitySettingPolicy.restore("0", "0", "0", null),
        )
    }
}
