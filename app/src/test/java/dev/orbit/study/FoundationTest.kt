package dev.orbit.study

import dev.orbit.study.data.*
import dev.orbit.study.settings.*
import org.junit.Assert.*
import org.junit.Test

class FoundationTest {
    @Test fun defaultsAndPreferenceRoundTrip() {
        val p = Options()
        assertEquals(listOf(25L,5L,15L),Phase.entries.map { p.length(it)/60000 })
        assertEquals(p,Options.read(p.json()))
        assertTrue(runCatching { p.copy(goal = 0) }.isFailure)
    }
}
