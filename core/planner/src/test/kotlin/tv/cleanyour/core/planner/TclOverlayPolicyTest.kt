package tv.cleanyour.core.planner

import kotlin.test.Test
import kotlin.test.assertEquals

class TclOverlayPolicyTest {
    private val before = "a".repeat(64)
    private val written = "b".repeat(64)
    private val proposed = "c".repeat(64)

    @Test fun activationRequiresTheLiveDigestToMatchTheObservedDigest() {
        assertEquals(
            TclOverlayPolicy.Activation.Ready(before, proposed),
            TclOverlayPolicy.activate(before, before, proposed),
        )
        assertEquals(
            TclOverlayPolicy.Activation.Conflict,
            TclOverlayPolicy.activate(written, before, proposed),
        )
    }

    @Test fun activationHandlesAnInitiallyAbsentConfig() {
        assertEquals(
            TclOverlayPolicy.Activation.Ready(null, proposed),
            TclOverlayPolicy.activate(null, null, proposed),
        )
    }

    @Test fun activationIsIdempotentWhenTheProposedConfigIsAlreadyPresent() {
        assertEquals(
            TclOverlayPolicy.Activation.AlreadyApplied,
            TclOverlayPolicy.activate(proposed, proposed, proposed),
        )
    }

    @Test fun activationRejectsMalformedDigests() {
        assertEquals(
            TclOverlayPolicy.Activation.Conflict,
            TclOverlayPolicy.activate("not-a-digest", "not-a-digest", proposed),
        )
        assertEquals(
            TclOverlayPolicy.Activation.Conflict,
            TclOverlayPolicy.activate(before, before, "ABC"),
        )
    }

    @Test fun rollbackRestoresTheExactPriorDigest() {
        assertEquals(
            TclOverlayPolicy.Rollback.Ready(written, before),
            TclOverlayPolicy.rollback(before, written, written),
        )
    }

    @Test fun rollbackRemovesOnlyAFileCreatedByThisTransaction() {
        assertEquals(
            TclOverlayPolicy.Rollback.Ready(written, null),
            TclOverlayPolicy.rollback(null, written, written),
        )
    }

    @Test fun rollbackRefusesToOverwriteAConfigChangedAfterActivation() {
        assertEquals(
            TclOverlayPolicy.Rollback.Conflict,
            TclOverlayPolicy.rollback(before, written, proposed),
        )
    }

    @Test fun rollbackDoesNotClaimOwnershipWithoutARecordedWrittenDigest() {
        assertEquals(
            TclOverlayPolicy.Rollback.NotOwned,
            TclOverlayPolicy.rollback(before, null, before),
        )
    }

    @Test fun rollbackRejectsMalformedOrInconsistentDigests() {
        assertEquals(
            TclOverlayPolicy.Rollback.Conflict,
            TclOverlayPolicy.rollback("bad", written, written),
        )
        assertEquals(
            TclOverlayPolicy.Rollback.NotOwned,
            TclOverlayPolicy.rollback(written, written, written),
        )
    }
}
