package dev.orbit.study

import dev.orbit.study.data.*
import dev.orbit.study.insights.*
import dev.orbit.study.settings.Options
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StatsTest {
    private val today=LocalDate.of(2026,1,5)
    private val history=(0..6).map {
        Session("$it",Phase.FOCUS,Outcome.COMPLETED,0,1,today.minusDays(it.toLong()).toString(),
            "UTC",5400000,5400000,"a","Subject",null,null,1)
    }
    @Test fun realFocusOnly() {
        val mixed=history+history.map{it.copy(outcome=Outcome.INTERRUPTED)}+history.map{it.copy(phase=Phase.SHORT)}
        val stats=summarize(mixed,Options(milestone=7),today)
        assertTrue(stats.badges.all { it.earned })
        assertEquals(7,stats.streak)
        assertEquals(7,stats.subjects.single().count)
        assertEquals(27000000,stats.total(today.withDayOfMonth(1),today))
        assertEquals(0,summarize(history,Options(),today.plusDays(2)).streak)
        assertFalse(summarize(history,Options(),today).badges.last().earned)
    }
    @Test fun incompleteAndEmpty() {
        val stats=summarize(history.map{it.copy(outcome=Outcome.SKIPPED)},Options(),today)
        assertTrue(stats.badges.none { it.earned })
        assertNull(stats.bestDay)
    }
}
