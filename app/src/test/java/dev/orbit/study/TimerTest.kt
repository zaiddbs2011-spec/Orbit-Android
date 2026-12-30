package dev.orbit.study

import dev.orbit.study.timer.*
import dev.orbit.study.data.*
import dev.orbit.study.settings.Options
import java.time.ZoneId
import org.junit.*
import org.junit.Assert.*

class TimerTest {
    private var t = Now(1000,1767225570000,1,ZoneId.of("UTC"))
    private var state = ClockState()
    private fun act(cmd: Command, delta: Long = 0): Session? {
        t = t.copy(elapsed=t.elapsed+delta,wall=t.wall+delta)
        val change = Engine.apply(state,cmd,t,Options(focus=1,short=1))
        state = change.clock
        return change.record
    }
    @Test fun pauseResumeAcrossClockChange() {
        act(Command.START)
        act(Command.PAUSE,12001)
        assertEquals(47999L,state.left)
        t = t.copy(wall=t.wall+600000)
        assertNull(act(Command.CHECK,90000))
        act(Command.RESUME)
        assertNull(act(Command.CHECK,47998))
        assertEquals(60000L,act(Command.CHECK,1)!!.studied)
        assertEquals(Mode.FINISHED,state.mode)
        assertNull(act(Command.CHECK,120000))
        assertEquals(Mode.FINISHED,state.mode)
    }
    @Test fun skipDoesNotAdvanceCycle() {
        act(Command.START)
        assertEquals(Outcome.SKIPPED,act(Command.SKIP,1000)!!.outcome)
        assertEquals(0,state.cycle)
        act(Command.START)
        assertEquals(Outcome.INTERRUPTED,act(Command.RESET,500)!!.outcome)
        assertEquals(Mode.READY,state.mode)
    }
    @Test fun longBreakOnlyAfterFour() {
        repeat(4) {
            act(Command.START)
            act(Command.CHECK,60000)
            assertEquals(Mode.FINISHED,state.mode)
            assertEquals(if(it==3) Phase.LONG else Phase.SHORT,state.phase)
            act(Command.START)
            act(Command.SKIP)
        }
        assertEquals(0,state.cycle)
    }
    @Test fun rebootDoesNotEarnCredit() {
        act(Command.START)
        t=t.copy(boot=2)
        assertEquals(Outcome.INTERRUPTED,act(Command.CHECK,80000)!!.outcome)
        assertEquals(Phase.FOCUS,state.phase)
    }
    @Test fun lateAlarmAttributedToDeadline() {
        act(Command.START)
        val s=act(Command.PAUSE,90000000)!!
        assertEquals(1767225630000,s.ended)
        assertEquals(Outcome.COMPLETED,s.outcome)
        assertNull(act(Command.CHECK))
    }
}
