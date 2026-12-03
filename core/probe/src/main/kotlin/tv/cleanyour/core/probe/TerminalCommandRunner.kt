package tv.cleanyour.core.probe

import tv.cleanyour.core.model.RawShell
import tv.cleanyour.core.model.ShellLine
import tv.cleanyour.core.session.ExecResult
import tv.cleanyour.core.session.ExecSpec
import tv.cleanyour.core.session.TvSession

/**
 * Runs one bounded, user-entered terminal command through the TV session.
 *
 * Raw shell construction stays in the probe boundary; the session remains responsible
 * for serializing transport and applying its package-manager safety guard.
 */
@OptIn(RawShell::class)
object TerminalCommandRunner {
    suspend fun run(session: TvSession, command: String): ExecResult =
        session.exec(
            ShellLine(command),
            ExecSpec(
                timeoutMs = 30_000,
                idleTimeoutMs = 10_000,
                stdoutCap = 64 * 1024,
                stderrCap = 16 * 1024,
            ),
        )
}
