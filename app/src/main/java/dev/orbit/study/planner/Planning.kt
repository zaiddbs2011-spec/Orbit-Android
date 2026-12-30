package dev.orbit.study.planner

import androidx.room.withTransaction
import dev.orbit.study.*
import dev.orbit.study.data.*
import dev.orbit.study.timer.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock

// Schedule only the nearest pending revision. Deliver every overdue row on wake.
suspend fun OrbitApp.revisions() = writes.withLock {
    val o = preferences.changes.first()
    val now = System.currentTimeMillis()
    var next: Long? = null
    if (o.revisions) {
        for (r in dao.pending()) {
            if(r.at>now) { next=r.at; break }
            if(alert(o,"Review · ${r.topic}",r.notes.ifBlank{"Time for revision"},r.id)) dao.save(r.copy(sent=true))
        }
    }
    schedule(DUE,next)
}

private fun StudyModel.mutate(change: suspend StudyDao.() -> Unit) = perform {
    app.writes.withLock {
        app.db.withTransaction {
            val dao = app.dao
            dao.change()
            // Retain active snapshots. Resolve edits for future sessions.
            val c = dao.current() ?: return@withTransaction
            val refreshed=dao.refreshLink(c)
            if(c!=refreshed) dao.save(refreshed)
        }
    }
    app.revisions()
}

fun StudyModel.put(subject: Subject) = mutate { save(subject) }
fun StudyModel.put(task: Task) = mutate { save(task) }
fun StudyModel.put(r: Revision) = mutate {
    save(r)
    if(r.id>0) app.notifications.cancel(DUE,r.id)
}
fun StudyModel.drop(subject: Subject) = mutate {
    revisions().first().filter { it.subjectId==subject.id }.forEach { app.notifications.cancel(DUE,it.id) }
    remove(subject)
}
fun StudyModel.drop(task: Task) = mutate { remove(task) }
fun StudyModel.drop(r: Revision) = mutate { remove(r); app.notifications.cancel(DUE,r.id) }
