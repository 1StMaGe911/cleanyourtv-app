package tv.cleanyour.core.probe

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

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
}
