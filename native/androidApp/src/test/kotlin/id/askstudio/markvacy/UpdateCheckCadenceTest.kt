package id.askstudio.markvacy

import org.junit.Assert.*
import org.junit.Test

class UpdateCheckCadenceTest {
    @Test fun firstForegroundAndInterval() {
        val gate=UpdateCheckCadence()
        assertTrue(gate.claim(0))
        assertFalse(gate.claim(1))
        assertFalse(gate.claim(899_999))
        assertTrue(gate.claim(900_000))
        assertFalse(gate.claim(900_001))
    }
    @Test fun manualAlwaysRetriesAndResetsCooldown() {
        val gate=UpdateCheckCadence()
        assertTrue(gate.claim(100))
        assertTrue(gate.claim(101,manual=true))
        assertFalse(gate.claim(900_100))
        assertTrue(gate.claim(900_101))
    }
}
