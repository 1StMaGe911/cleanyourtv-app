package tv.cleanyour.core.planner

import tv.cleanyour.core.model.Component
import tv.cleanyour.core.model.PackageName
import tv.cleanyour.core.ops.HelperLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class TclAccessibilityPolicyTest {
    private val service = HelperLines.SERVICE
    private val reader = "com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService"

    @Test fun activeServiceIsAcceptedWithoutAnyMutation() {
        assertEquals(TclAccessibilityPolicy.Decision.AlreadyActive, TclAccessibilityPolicy.enable(service.flat, "1"))
    }

    @Test fun requiresManualEnablementWhenServiceIsNotListed() {
        assertEquals(
            TclAccessibilityPolicy.Decision.Refused(TclAccessibilityPolicy.Refusal.MANUAL_ACCESSIBILITY_REQUIRED),
            TclAccessibilityPolicy.enable(null, "1"),
        )
        assertEquals(
            TclAccessibilityPolicy.Decision.Refused(TclAccessibilityPolicy.Refusal.MANUAL_ACCESSIBILITY_REQUIRED),
            TclAccessibilityPolicy.enable(reader, "1"),
        )
        assertEquals(
            TclAccessibilityPolicy.Decision.Refused(TclAccessibilityPolicy.Refusal.MANUAL_ACCESSIBILITY_REQUIRED),
            TclAccessibilityPolicy.enable(null, "0"),
        )
    }

    @Test fun refusesWhenOurServiceIsListedButGlobalAccessibilityIsOff() {
        assertEquals(
            TclAccessibilityPolicy.Decision.Refused(TclAccessibilityPolicy.Refusal.OUR_SERVICE_LISTED_BUT_ACCESSIBILITY_OFF),
            TclAccessibilityPolicy.enable(service.flat, "0"),
        )
    }

    @Test fun refusesMalformedServiceList() {
        assertEquals(
            TclAccessibilityPolicy.Decision.Refused(TclAccessibilityPolicy.Refusal.MALFORMED_SERVICE_LIST),
            TclAccessibilityPolicy.enable("not-a-component", "1"),
        )
    }

    @Test fun refusesUnknownOrUnsetGlobalSettingValue() {
        for (unknown in listOf(null, "null", "", "maybe")) {
            assertEquals(
                TclAccessibilityPolicy.Decision.Refused(TclAccessibilityPolicy.Refusal.ACCESSIBILITY_STATE_UNKNOWN),
                TclAccessibilityPolicy.enable(null, unknown),
            )
        }
    }

    @Test fun refusesUnsetOrEmptyGlobalAccessibilityState() {
        for (unknown in listOf(null, "null", "")) {
            assertEquals(
                TclAccessibilityPolicy.Decision.Refused(TclAccessibilityPolicy.Refusal.ACCESSIBILITY_STATE_UNKNOWN),
                TclAccessibilityPolicy.enable(service.flat, unknown),
            )
        }
    }

    @Test fun recognizesFullClassAndShortClassForms() {
        val full = Component(PackageName("com.example.launcher"), ".HomeKeyService")
        val list = "com.example.launcher/com.example.launcher.HomeKeyService"
        assertIs<TclAccessibilityPolicy.Decision.AlreadyActive>(
            TclAccessibilityPolicy.enable(list, "1", full),
        )
    }

    @Test fun rollbackRestoresOnlyTheExactListWrittenByThisTransaction() {
        val written = reader + ":" + service.flat
        assertEquals(
            TclAccessibilityPolicy.Rollback.Ready(written, reader),
            TclAccessibilityPolicy.rollbackServiceList(reader, written, written),
        )
        assertEquals(
            TclAccessibilityPolicy.Rollback.Ready(service.flat, null),
            TclAccessibilityPolicy.rollbackServiceList(null, service.flat, service.flat),
        )
    }

    @Test fun rollbackRefusesToOverwriteAListChangedByTheUser() {
        val written = reader + ":" + service.flat
        assertEquals(
            TclAccessibilityPolicy.Rollback.Conflict,
            TclAccessibilityPolicy.rollbackServiceList(reader, written, written + ":com.vendor.voice/.Assist"),
        )
    }

    @Test fun rollbackDoesNotRemoveAServiceThatWasAlreadyPresent() {
        assertEquals(
            TclAccessibilityPolicy.Rollback.NotOwned,
            TclAccessibilityPolicy.rollbackServiceList(service.flat, service.flat, service.flat),
        )
    }

    @Test fun rollbackRejectsAWrittenListThatDoesNotMatchTheOriginalAppend() {
        assertEquals(
            TclAccessibilityPolicy.Rollback.Conflict,
            TclAccessibilityPolicy.rollbackServiceList(reader, service.flat, service.flat),
        )
    }
}
