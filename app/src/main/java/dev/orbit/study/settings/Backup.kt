package dev.orbit.study.settings

import android.net.Uri
import androidx.room.withTransaction
import dev.orbit.study.*
import dev.orbit.study.data.*
import dev.orbit.study.insights.*
import dev.orbit.study.planner.revisions
import dev.orbit.study.timer.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.*
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.*

private const val MAX_BYTES = 16*1024*1024
private val codec = Json { encodeDefaults=true }
@Serializable
data class Archive(
    val format:Int, val subjects:List<Subject>, val tasks:List<Task>,
    val history:List<Session>, val reminders:List<Revision>, val awards:List<Unlock>,
    val options:Options, val nextPhase:Phase, val cycle:Int
) {
    fun encode() = codec.encodeToString(this)
    fun validate(): Archive {
        require(format==1 && cycle in 0..3)
        fun String.title() = isNotBlank() && length<=120
        fun List<String>.ids() = all { it.isNotBlank() && it.length<=80 } && distinct().size==size
        val ids=subjects.map {it.id}.toSet()
        require(subjects.map {it.id}.ids() && tasks.map {it.id}.ids() && history.map {it.id}.ids())
        require(subjects.all { it.name.title() && (it.color ushr 24)==255 })
        require(tasks.all { it.title.title() && (it.subjectId==null || it.subjectId in ids) &&
            it.notes.length<=2000 && (it.due==null || LocalDate.parse(it.due).year in 1..9999) })
        require(reminders.map {it.id}.distinct().size==reminders.size)
        require(reminders.all { it.id>0 && it.subjectId in ids && it.topic.title() &&
            it.notes.length<=2000 && it.at in 1..253402300799999L })
        for(s in history) {
            require(s.duration in 60000L..10800000L && s.duration%60000==0L && s.studied in 0L..s.duration)
            require(s.outcome!=Outcome.COMPLETED || s.studied==s.duration)
            require(s.target in 1..50 && s.started>0 && s.ended>0)
            require(Instant.ofEpochMilli(s.ended).atZone(ZoneId.of(s.zone)).toLocalDate().toString()==s.day)
        }
        val possible=summarize(history,options.copy(milestone=1),LocalDate.now()).badges
            .filter { it.earned }.map { it.name }.toMutableSet()
        if(history.any { it.phase==Phase.FOCUS && it.outcome==Outcome.COMPLETED }) possible.add("Goal Achiever")
        require(awards.map {it.badge}.distinct().size==awards.size && awards.all {it.badge in possible && it.earned>0})
        return this
    }
    companion object {
        fun parse(input: InputStream):Archive {
            val out=ByteArrayOutputStream()
            val chunk=ByteArray(8192)
            while(true) {
                val n=input.read(chunk)
                if(n<0) break
                require(out.size()+n<=MAX_BYTES)
                out.write(chunk,0,n)
            }
            return codec.decodeFromString<Archive>(out.toByteArray().decodeToString(throwOnInvalidSequence=true)).validate()
        }
    }
}

private suspend fun StudyDao.requireIdle(): ClockState {
    val c=current() ?: ClockState()
    check(c.mode==Mode.READY || c.mode==Mode.FINISHED) { "End your timer first" }
    return c
}

suspend fun OrbitApp.snapshot() = writes.withLock {
    val c=dao.requireIdle()
    Archive(1,dao.subjects().first(),dao.tasks().first(),dao.sessions().first(),dao.revisions().first(),
        dao.unlocks().first(),preferences.changes.first(),c.phase,c.cycle)
}

// Called with the write lock. Repeating the last DataStore write after a crash is harmless.
suspend fun OrbitApp.applyPending() {
    dao.handoff()?.let { row ->
        preferences.update { Options.read(JSONObject(row.json)) }
        dao.clearHandoff()
    }
}

suspend fun OrbitApp.restore(file:Archive) {
    file.validate()
    writes.withLock {
        dao.requireIdle()
        db.withTransaction {
            dao.clearTasks()
            dao.clearSubjects()
            dao.clearHistory()
            dao.clearUnlocks()
            dao.clearClock()
            file.subjects.forEach { dao.save(it) }
            file.tasks.forEach { dao.save(it) }
            file.reminders.forEach { dao.save(it) }
            file.history.forEach { dao.record(it) }
            dao.unlock(file.awards)
            dao.save(ClockState(phase=file.nextPhase,cycle=file.cycle))
            dao.stage(PendingOptions(json=file.options.json().toString()))
        }
        schedule(BELL,null)
        schedule(DUE,null)
        notifications.activeNotifications.filter { it.tag==DUE }.forEach {notifications.cancel(DUE,it.id)}
        notifications.cancel(COMPLETE)
        notifications.cancel(PAUSED)
        applyPending()
    }
    revisions()
}

fun StudyModel.backup(uri:Uri) = perform {
    val bytes=app.snapshot().encode().encodeToByteArray()
    if(bytes.size>MAX_BYTES) {
        messages.send("Backup exceeds the 16 MB restore limit.")
        return@perform
    }
    requireNotNull(app.contentResolver.openOutputStream(uri,"wt")).use {it.write(bytes)}
    messages.send("Backup saved.")
}

fun StudyModel.loadBackup(uri:Uri) = perform {
    val data=try {
        requireNotNull(app.contentResolver.openInputStream(uri)).use {Archive.parse(it)}
    } catch (_:Exception) {
        messages.send("Invalid, unreadable or oversized backup. Existing data is unchanged.")
        return@perform
    }
    app.restore(data)
    messages.send("Backup restored.")
}
