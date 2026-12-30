package dev.orbit.study

import androidx.test.core.app.ApplicationProvider
import dev.orbit.study.data.*
import dev.orbit.study.settings.*
import dev.orbit.study.timer.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class BackupTest {
    @After fun closeDatabase() { ApplicationProvider.getApplicationContext<OrbitApp>().db.close() }
    @Test fun restoreValidatesBeforeReplacingAndPreservesData() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<OrbitApp>()
        val sub=Subject(name="Café · विषय",color=0xff6688ff.toInt())
        val task=Task(title="Read",subjectId=sub.id,due="2027-02-01")
        val rev=Revision(42,sub.id,"Review","Notes",System.currentTimeMillis()+180000)
        val file=Archive(1,listOf(sub),listOf(task),emptyList(),listOf(rev),emptyList(),
            Options(goal=6,accent=3),Phase.SHORT,3)
        val roundTrip=Archive.parse(file.encode().byteInputStream())
        assertEquals(file,roundTrip)
        app.restore(roundTrip)
        assertEquals(file,app.snapshot())
        assertTrue(runCatching { app.restore(file.copy(subjects=emptyList())) }.isFailure)
        assertEquals(file,app.snapshot())
        assertTrue(runCatching { Archive.parse("{bad".byteInputStream()) }.isFailure)
        assertTrue(runCatching { Archive.parse(file.copy(format=7).encode().byteInputStream()) }.isFailure)
        assertTrue(runCatching { app.restore(file.copy(tasks=listOf(task,task))) }.isFailure)
        app.dispatch(Command.START)
        assertTrue(runCatching { app.restore(file) }.isFailure)
        assertEquals(Mode.RUNNING,app.dao.current()!!.mode)
        assertEquals(listOf(sub),app.dao.subjects().first())
    }

    @Test fun restoreHandoffIsIdempotent() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<OrbitApp>()
        app.dao.stage(PendingOptions(json=Options(goal=9).json().toString()))
        app.applyPending()
        app.applyPending()
        assertNull(app.dao.handoff())
        assertEquals(9,app.preferences.changes.first().goal)
    }

    @Test fun migrateFromFirstSchema() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<OrbitApp>()
        val file=app.getDatabasePath("orbit.db")
        val previous=StudyDatabase.open(app)
        val subject=Subject(name="Preserve",color=-1)
        previous.dao().save(subject)
        previous.close()
        android.database.sqlite.SQLiteDatabase.openDatabase(file.path,null,0).use { db ->
            db.execSQL("DROP TABLE PendingOptions")
            db.version=1
        }
        val current=StudyDatabase.open(app)
        assertEquals(listOf(subject),current.dao().subjects().first())
        assertNull(current.dao().handoff())
        current.close()
    }
}
