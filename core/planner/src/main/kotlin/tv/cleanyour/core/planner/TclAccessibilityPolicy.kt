package tv.cleanyour.core.planner

import tv.cleanyour.core.model.COMPONENT_LIST_RE
import tv.cleanyour.core.model.Component
import tv.cleanyour.core.ops.HelperLines

/**
 * Pure policy for a future TCL HomeKeyService transaction.
 *
 * This deliberately does not create Ops or alter a plan. The caller must still provide
 * transactional CAS writes, journaling and ownership-aware rollback before this policy can
 * be connected to production behavior.
 */
internal object TclAccessibilityPolicy {
    enum class Refusal {
        MALFORMED_SERVICE_LIST,
        SERVICE_LIST_FULL,
        ACCESSIBILITY_STATE_UNKNOWN,
        OTHER_SERVICES_WOULD_BE_ENABLED,
        OUR_SERVICE_LISTED_BUT_ACCESSIBILITY_OFF,
    }

    sealed interface Decision {
        data object AlreadyActive : Decision
        data class Ready(
            val expectedList: String?,
            val resultingList: String,
            val addService: Boolean,
            val enableAccessibility: Boolean,
        ) : Decision
        data class Refused(val reason: Refusal) : Decision
    }

    fun enable(
        currentList: String?,
        accessibilityEnabled: String?,
        service: Component = HelperLines.SERVICE,
    ): Decision {
        val list = currentList?.takeIf { it.isNotEmpty() && it != "null" }
        if (list != null && !COMPONENT_LIST_RE.matches(list)) {
            return Decision.Refused(Refusal.MALFORMED_SERVICE_LIST)
        }

        val isOn = when (accessibilityEnabled) {
            "1" -> true
            "0", null, "null", "" -> false
            else -> return Decision.Refused(Refusal.ACCESSIBILITY_STATE_UNKNOWN)
        }

        val entries = HelperLines.entries(list)
        val listed = HelperLines.listed(list, service)
        if (listed) {
            return if (isOn) Decision.AlreadyActive
            else Decision.Refused(Refusal.OUR_SERVICE_LISTED_BUT_ACCESSIBILITY_OFF)
        }

        if (entries.size >= HelperLines.MAX_ENTRIES) {
            return Decision.Refused(Refusal.SERVICE_LIST_FULL)
        }

        if (!isOn && entries.isNotEmpty()) {
            return Decision.Refused(Refusal.OTHER_SERVICES_WOULD_BE_ENABLED)
        }

        return Decision.Ready(
            expectedList = list,
            resultingList = HelperLines.appended(list, service),
            addService = true,
            enableAccessibility = !isOn,
        )
    }


    sealed interface Rollback {
        data class Ready(val expectedCurrentList: String, val restoredList: String?) : Rollback
        data object NotOwned : Rollback
        data object Conflict : Rollback
    }

    /**
     * Computes a CAS removal only when this transaction appended the service and the TV's
     * current list is still exactly the value written by that transaction.
     */
    fun rollbackServiceList(
        priorList: String?,
        writtenList: String,
        currentList: String?,
        service: Component = HelperLines.SERVICE,
    ): Rollback {
        val prior = priorList?.takeIf { it.isNotEmpty() && it != "null" }
        val written = writtenList.takeIf { it.isNotEmpty() && it != "null" } ?: return Rollback.Conflict
        val current = currentList?.takeIf { it.isNotEmpty() && it != "null" }

        if (prior != null && !COMPONENT_LIST_RE.matches(prior)) return Rollback.Conflict
        if (!COMPONENT_LIST_RE.matches(written) || !HelperLines.listed(written, service)) return Rollback.Conflict
        if (prior?.let { HelperLines.listed(it, service) } == true) return Rollback.NotOwned
        if (HelperLines.appended(prior, service) != written) return Rollback.Conflict
        if (current != written) return Rollback.Conflict

        return Rollback.Ready(expectedCurrentList = written, restoredList = prior)
    }

    // Global accessibility restoration is deliberately absent: SettingsPut has no compare-and-set
    // contract. A future transaction needs a typed conditional operation before it can switch this off.
}
