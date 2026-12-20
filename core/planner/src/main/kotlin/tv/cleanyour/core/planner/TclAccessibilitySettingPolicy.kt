package tv.cleanyour.core.planner

/**
 * Pure ownership policy for the global accessibility_enabled setting.
 *
 * A future executor must re-read both settings immediately before cleanup, apply this decision
 * on the TV, journal it, and verify the result. This policy alone is not an atomic TV-side CAS.
 */
internal object TclAccessibilitySettingPolicy {
    sealed interface Restore {
        data class Ready(val expectedCurrentValue: String, val restoreValue: String?) : Restore
        data object NotOwned : Restore
        data object KeepEnabledForOtherServices : Restore
        data object Conflict : Restore
    }

    /**
     * Decide whether this transaction may undo its global enablement.
     *
     * priorValue is the exact value captured before activation. Only an explicit prior "0" or
     * absent value can be restored. If any accessibility service remains enabled, leave the
     * global switch on so an unrelated service is not silently disabled.
     */
    fun restore(
        priorValue: String?,
        writtenValue: String?,
        currentValue: String?,
        currentServices: String?,
    ): Restore {
        if (!known(priorValue) || !known(writtenValue) || !known(currentValue)) return Restore.Conflict
        if (writtenValue != "1") return Restore.NotOwned
        if (priorValue == "1") return Restore.NotOwned
        if (currentValue != writtenValue) return Restore.Conflict

        val services = currentServices?.takeIf { it.isNotEmpty() && it != "null" }
        if (services != null) {
            if (!services.matches(Regex("^[A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+(?::[A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+)*$"))) {
                return Restore.Conflict
            }
            return Restore.KeepEnabledForOtherServices
        }
        return Restore.Ready(expectedCurrentValue = writtenValue, restoreValue = priorValue)
    }

    private fun known(value: String?): Boolean = value == null || value == "" || value == "null" || value == "0" || value == "1"
}
