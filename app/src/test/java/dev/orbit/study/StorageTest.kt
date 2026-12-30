package dev.orbit.study

import androidx.test.core.app.ApplicationProvider
import dev.orbit.study.data.*
import dev.orbit.study.timer.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StorageTest {
    @After fun closeDatabase() { ApplicationProvider.getApplicationContext<OrbitApp>().db.close() }
    @Test fun persistenceAndHistory() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<OrbitApp>()
        val db = StudyDatabase.open(app)
        val dao = db.dao()
        val s = Subject(name="Subject",color=0)
        dao.save(s)
        val task = Task(title="Chapter",subjectId=s.id)
        dao.save(task)
        dao.save(s.copy(name="Updated"))
        dao.save(task.copy(title="Edited",done=true))
        dao.save(Revision(subjectId=s.id,topic="Topic",notes="",at=15000L))
        assertEquals("Updated",dao.subjects().first().single().name)
        val entry = Session("1",Phase.FOCUS,Outcome.COMPLETED,0,60000,"2026-01-01","UTC",
            60000,60000,s.id,s.name,task.id,task.title,4)
        dao.record(entry)
        dao.record(entry.copy(id="2",outcome=Outcome.SKIPPED))
        dao.record(entry.copy(id="3",phase=Phase.LONG))
        dao.record(entry.copy(id="4",outcome=Outcome.INTERRUPTED))
        assertEquals(1,dao.pending().size)
        dao.remove(s)
        db.close()
        val reopened = StudyDatabase.open(app)
        val saved = reopened.dao()
        assertTrue(saved.pending().isEmpty())
        assertEquals(task.copy(subjectId=null,done=true,title="Edited"),saved.tasks().first().single())
        assertEquals(listOf(Daily("2026-01-01",1,60000)),saved.days().first())
        assertEquals(4,saved.sessions().first().size)
        assertTrue(saved.sessions().first().all { it.subjectName == "Subject" })
        reopened.close()
    }

    @Test fun persistedControlsAndDuplicateWake() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<OrbitApp>()
        val start = app.dispatch(Command.START)
        assertEquals(Mode.RUNNING,start.mode)
        assertEquals(Mode.RUNNING,app.dispatch(Command.PAUSE,"old").mode)
        val paused = app.dispatch(Command.PAUSE,start.token)
        assertEquals(Mode.PAUSED,paused.mode)
        val active = app.dispatch(Command.RESUME,paused.token)
        app.dao.save(active.copy(deadline=app.now().elapsed-100))
        val ended = app.dispatch(Command.CHECK)
        assertEquals(Mode.FINISHED,ended.mode)
        app.dispatch(Command.CHECK)
        assertEquals(1,app.dao.sessions().first().size)
        assertEquals(1,app.dao.days().first().single().sessions)
    }

    @Test fun deletionDuringFocusKeepsOnlyTheHistoricalSnapshot() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<OrbitApp>()
        val sub=Subject(name="Original",color=-1)
        app.dao.save(sub)
        app.dao.save(ClockState(subjectId=sub.id,subjectName=sub.name))
        val clock=app.dispatch(Command.START)
        app.dao.remove(sub)
        app.dao.save(clock.copy(deadline=app.now().elapsed-1))
        val next=app.dispatch(Command.CHECK)
        assertNull(next.subjectId)
        assertEquals("Original",app.dao.sessions().first().single().subjectName)
    }
}
