package tv.cleanyour.core.probe

import tv.cleanyour.core.model.RawShell
import tv.cleanyour.core.model.ShellLine
import tv.cleanyour.core.session.ExecResult
import tv.cleanyour.core.session.ExecSpec
import tv.cleanyour.core.session.RetryClass
import tv.cleanyour.core.session.TvSession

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

    data class Result(
        val freeMbBefore: Int,
        val freeMbAfter: Int,
        val commandExit: Int,
        val commandOutputTruncated: Boolean,
    ) {
        val freeMbDelta: Int get() = freeMbAfter - freeMbBefore
        val commandSucceeded: Boolean get() = commandExit == 0 && !commandOutputTruncated
    }

    /**
     * Measures /data before and after the single, non-retried PM request.
     * Exceptions are deliberately propagated: in particular, a command timeout
     * is an unknown outcome and must never trigger a second trim command.
     */
    suspend fun run(
        readFreeDataMb: suspend () -> Int,
        execute: suspend (ShellLine, ExecSpec) -> ExecResult,
    ): Result {
        val before = readFreeDataMb()
        val command = execute(
            COMMAND,
            ExecSpec(
                timeoutMs = TOTAL_TIMEOUT_MS,
                idleTimeoutMs = IDLE_TIMEOUT_MS,
                retry = RetryClass.NEVER,
            ),
        )
        val after = readFreeDataMb()
        return Result(before, after, command.exit, command.truncated)
    }

    suspend fun run(session: TvSession, prober: AdbProber): Result =
        run(
            readFreeDataMb = { prober.freeDataMb(session) },
            execute = { line, spec -> session.exec(line, spec) },
        )
}
