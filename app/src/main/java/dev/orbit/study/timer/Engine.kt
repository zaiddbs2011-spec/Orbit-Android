package dev.orbit.study.timer

import dev.orbit.study.data.*
import dev.orbit.study.settings.Options
import java.time.*

enum class Command { START, PAUSE, RESUME, RESET, SKIP, CHECK, LATER }
data class Now(val elapsed: Long, val wall: Long, val boot: Int, val zone: ZoneId)
data class Change(val clock: ClockState, val record: Session? = null)
fun Phase.title() = when (this) {
    Phase.FOCUS -> "Focus"
    Phase.SHORT -> "Short break"
    Phase.LONG -> "Long break"
}

fun ClockState.remaining(elapsed: Long): Long =
    if (mode == Mode.RUNNING) (deadline - elapsed).coerceIn(0,left) else left

object Engine {
    fun apply(c: ClockState, cmd: Command, now: Now, options: Options): Change {
        if (c.mode == Mode.RUNNING) {
            if (c.boot != now.boot) return finish(c,Outcome.INTERRUPTED,now,options,true)
            if (now.elapsed >= c.deadline) return finish(c,Outcome.COMPLETED,now,options)
        }
        val active = c.mode == Mode.PAUSED || c.mode == Mode.RUNNING
        return when {
            cmd == Command.START && !active -> {
                val len = options.length(c.phase)
                Change(c.copy(token=newId(),mode=Mode.RUNNING,start=now.wall,length=len,left=len,
                    deadline=now.elapsed+len,boot=now.boot,previous=null,result=null))
            }
            cmd == Command.PAUSE && c.mode == Mode.RUNNING ->
                Change(c.copy(mode=Mode.PAUSED,left=c.remaining(now.elapsed),deadline=0))
            cmd == Command.RESUME && c.mode == Mode.PAUSED ->
                Change(c.copy(mode=Mode.RUNNING,deadline=now.elapsed+c.left,boot=now.boot))
            cmd == Command.SKIP && active -> finish(c,Outcome.SKIPPED,now,options)
            cmd == Command.RESET && active -> finish(c,Outcome.INTERRUPTED,now,options)
            cmd == Command.LATER && c.mode == Mode.FINISHED ->
                Change(c.copy(mode=Mode.READY,result=null,previous=null))
            else -> Change(c)
        }
    }

    private fun finish(c: ClockState, outcome: Outcome, now: Now, o: Options, reboot: Boolean = false): Change {
        val complete = outcome == Outcome.COMPLETED
        val end = if (complete) now.wall - (now.elapsed-c.deadline) else now.wall
        val day = Instant.ofEpochMilli(end).atZone(now.zone).toLocalDate().toString()
        val focus = c.phase == Phase.FOCUS
        val spent = if (reboot) c.length-c.left else c.length-c.remaining(now.elapsed)
        val row = Session(c.token,c.phase,outcome,c.start,end,day,now.zone.id,c.length,spent,
            c.subjectId.takeIf { focus },c.subjectName.takeIf { focus },
            c.taskId.takeIf { focus },c.taskName.takeIf { focus },o.goal)
        val count = if (focus && complete) (c.cycle+1)%4 else c.cycle
        val next = when {
            outcome == Outcome.INTERRUPTED -> c.phase
            !focus -> Phase.FOCUS
            complete && count == 0 -> Phase.LONG
            else -> Phase.SHORT
        }
        val mode = if (outcome == Outcome.INTERRUPTED && !reboot) Mode.READY else Mode.FINISHED
        return Change(ClockState(mode=mode,phase=next,cycle=count,taskId=c.taskId,taskName=c.taskName,
            subjectId=c.subjectId,subjectName=c.subjectName,previous=c.phase,result=outcome),row)
    }
}
