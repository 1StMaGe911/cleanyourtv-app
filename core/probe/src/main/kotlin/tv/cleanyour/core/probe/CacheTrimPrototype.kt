package tv.cleanyour.core.probe

import tv.cleanyour.core.model.RawShell
import tv.cleanyour.core.model.ShellLine

/**
 * Non-wired prototype for RFC-CACHE-TRIM-1.
 *
 * This deliberately is not exposed through the planner or an Op: the model/session
 * interfaces remain frozen until the required review gate is satisfied. The target
 * is a desired free-space threshold, not a byte count to delete.
 *
 * 512M and the timeout values are provisional test parameters only. They must not
 * be enabled in a release until validated on supported TV firmware.
 */
@OptIn(RawShell::class)
internal object CacheTrimPrototype {
    const val DESIRED_FREE_SPACE = "512M"
    const val TOTAL_TIMEOUT_MS = 120_000L
    const val IDLE_TIMEOUT_MS = 120_000L

    val COMMAND = ShellLine("pm trim-caches $DESIRED_FREE_SPACE")
}
