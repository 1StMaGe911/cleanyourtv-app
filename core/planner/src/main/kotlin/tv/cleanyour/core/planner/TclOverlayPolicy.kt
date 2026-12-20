package tv.cleanyour.core.planner

/**
 * Pure ownership policy for a future TCL config.json transaction.
 *
 * This does not read or write TV files and is not connected to the planner. A production
 * operation must perform the digest comparison on the TV immediately before writing, persist
 * the exact backup bytes in durable transaction storage, and verify the resulting digest.
 */
internal object TclOverlayPolicy {
    sealed interface Activation {
        data class Ready(val expectedCurrentDigest: String?, val writtenDigest: String) : Activation
        data object AlreadyApplied : Activation
        data object Conflict : Activation
    }

    sealed interface Rollback {
        data class Ready(val expectedCurrentDigest: String, val restoreDigest: String?) : Rollback
        data object NotOwned : Rollback
        data object Conflict : Rollback
    }

    fun activate(currentDigest: String?, observedDigest: String?, proposedDigest: String): Activation {
        if (!validDigestOrNull(currentDigest) || !validDigestOrNull(observedDigest) || !validDigest(proposedDigest)) {
            return Activation.Conflict
        }
        if (currentDigest != observedDigest) return Activation.Conflict
        if (currentDigest == proposedDigest) return Activation.AlreadyApplied
        return Activation.Ready(expectedCurrentDigest = observedDigest, writtenDigest = proposedDigest)
    }

    /**
     * Restore only while the live file is still byte-for-byte the version this transaction wrote.
     * A null prior digest means the file did not exist and rollback should remove it.
     */
    fun rollback(priorDigest: String?, writtenDigest: String?, currentDigest: String?): Rollback {
        if (!validDigestOrNull(priorDigest) || !validDigestOrNull(writtenDigest) || !validDigestOrNull(currentDigest)) {
            return Rollback.Conflict
        }
        val written = writtenDigest ?: return Rollback.NotOwned
        if (priorDigest == written) return Rollback.NotOwned
        if (currentDigest != written) return Rollback.Conflict
        return Rollback.Ready(expectedCurrentDigest = written, restoreDigest = priorDigest)
    }

    private fun validDigestOrNull(value: String?): Boolean = value == null || validDigest(value)

    private fun validDigest(value: String): Boolean = value.matches(Regex("^[0-9a-f]{64}$"))
}
