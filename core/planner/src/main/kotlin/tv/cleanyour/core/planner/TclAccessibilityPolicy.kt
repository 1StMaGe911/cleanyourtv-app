package tv.cleanyour.core.planner

import tv.cleanyour.core.model.COMPONENT_LIST_RE
import tv.cleanyour.core.model.Component
import tv.cleanyour.core.ops.HelperLines

/**
 * Pure gate for a future TCL HomeKeyService flow.
 *
 * The app does not mutate Android's global accessibility flag or service list: the existing
 * shell read/compare/write is not an atomic CAS against Settings UI and third-party writers.
 * Until a platform-supported transaction exists, the user must enable the service manually.
 */
internal object TclAccessibilityPolicy {
    enum class Refusal {
        MALFORMED_SERVICE_LIST,
        ACCESSIBILITY_STATE_UNKNOWN,
        OUR_SERVICE_LISTED_BUT_ACCESSIBILITY_OFF,
        MANUAL_ACCESSIBILITY_REQUIRED,
    }

    sealed interface Decision {
        data object AlreadyActive : Decision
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

        if (HelperLines.listed(list, service)) {
            return if (isOn) Decision.AlreadyActive
            else Decision.Refused(Refusal.OUR_SERVICE_LISTED_BUT_ACCESSIBILITY_OFF)
        }

        // Do not write the service list or turn on the global flag from this app.
        return Decision.Refused(Refusal.MANUAL_ACCESSIBILITY_REQUIRED)
    }

    sealed interface Rollback {
        data class Ready(val expectedCurrentList: String, val restoredList: String?) : Rollback
        data object NotOwned : Rollback
        data object Conflict : Rollback
    }

    /**
     * Historical ownership model for tests/research only. It must not be executed against Android
     * Settings until a truly atomic transaction boundary is available.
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
}
