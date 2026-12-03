package tv.cleanyour.core.probe

import kotlinx.coroutines.runBlocking
import org.junit.Test
import tv.cleanyour.core.model.ShellLine
import tv.cleanyour.core.session.ExecResult
import tv.cleanyour.core.session.ExecSpec
import tv.cleanyour.core.session.RetryClass
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Locks the prototype to one fixed, non-user-controlled Package Manager command. */
class CacheTrimPrototypeTest {
    @Test fun commandUsesOnlyTheFixedDesiredFreeSpaceTarget() {
        assertEquals("512M", CacheTrimPrototype.DESIRED_FREE_SPACE)
        assertEquals("pm trim-caches 512M", CacheTrimPrototype.COMMAND.text)
        assertFalse(CacheTrimPrototype.COMMAND.text.contains("pm clear"))
        assertFalse(CacheTrimPrototype.COMMAND.text.contains("rm "))
    }

    @Test fun commandHasExplicitConservativeTimeoutCandidates() {
        assertEquals(120_000L, CacheTrimPrototype.TOTAL_TIMEOUT_MS)
        assertEquals(120_000L, CacheTrimPrototype.IDLE_TIMEOUT_MS)
    }

    @Test fun measuresBeforeAndAfterAndNeverRetriesTheMutation() = runBlocking {
        val events = mutableListOf<String>()
        val free = listOf(180, 640)
        var reads = 0
        val result = CacheTrimPrototype.run(
            readFreeDataMb = {
                events += "df"
                free[reads++]
            },
            execute = { line, spec ->
                events += line.text
                assertEquals(120_000L, spec.timeoutMs)
                assertEquals(120_000L, spec.idleTimeoutMs)
                assertEquals(RetryClass.NEVER, spec.retry)
                ExecResult(0, "", "", false, 500)
            },
        )

        assertEquals(listOf("df", "pm trim-caches 512M", "df"), events)
        assertEquals(180, result.freeMbBefore)
        assertEquals(640, result.freeMbAfter)
        assertEquals(460, result.freeMbDelta)
        assertTrue(result.commandSucceeded)
        assertFalse(result.commandOutputTruncated)
    }

    @Test fun truncatedCommandOutputIsNotReportedAsSuccess() = runBlocking {
        val result = CacheTrimPrototype.run(
            readFreeDataMb = { 256 },
            execute = { _, _ -> ExecResult(0, "", "", true, 100) },
        )
        assertFalse(result.commandSucceeded)
        assertTrue(result.commandOutputTruncated)
    }

    @Test fun failedCommandIsReportedAndStillMeasuresActualStorage() = runBlocking {
        var reads = 0
        val result = CacheTrimPrototype.run(
            readFreeDataMb = { if (reads++ == 0) 300 else 310 },
            execute = { _, _ -> ExecResult(1, "", "unsupported", false, 100) },
        )
        assertFalse(result.commandSucceeded)
        assertEquals(10, result.freeMbDelta)
    }

    @Test fun failedInitialMeasurementPreventsMutation() = runBlocking {
        var executed = false
        assertFailsWith<IllegalStateException> {
            CacheTrimPrototype.run(
                readFreeDataMb = { throw IllegalStateException("df unavailable") },
                execute = { _, _ ->
                    executed = true
                    ExecResult(0, "", "", false, 1)
                },
            )
        }
        assertFalse(executed)
    }

    @Test fun timeoutPropagatesWithoutASecondCommand() = runBlocking {
        var commandCalls = 0
        var reads = 0
        assertFailsWith<IllegalStateException> {
            CacheTrimPrototype.run(
                readFreeDataMb = { reads++; 100 },
                execute = { _: ShellLine, _: ExecSpec ->
                    commandCalls++
                    throw IllegalStateException("timeout")
                },
            )
        }
        assertEquals(1, commandCalls)
        assertEquals(1, reads)
    }
    @Test fun failedFinalMeasurementPropagatesWithoutRepeatingMutation() = runBlocking {
        var reads = 0
        var commandCalls = 0
        assertFailsWith<IllegalStateException> {
            CacheTrimPrototype.run(
                readFreeDataMb = {
                    if (reads++ == 0) 200 else throw IllegalStateException("df after trim unavailable")
                },
                execute = { _, _ ->
                    commandCalls++
                    ExecResult(0, "", "", false, 100)
                },
            )
        }
        assertEquals(2, reads)
        assertEquals(1, commandCalls)
    }

}
