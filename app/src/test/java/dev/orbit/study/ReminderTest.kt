package dev.orbit.study

import androidx.test.core.app.ApplicationProvider
import dev.orbit.study.data.*
import dev.orbit.study.planner.revisions
import dev.orbit.study.timer.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class ReminderTest {
    @After fun closeDatabase() { ApplicationProvider.getApplicationContext<OrbitApp>().db.close() }
    @Test fun scheduledAndOverdue() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<OrbitApp>()
        val subject = Subject(name="Test",color=0)
        app.dao.save(subject)
        val past = Revision(1,subject.id,"Review","Notes",System.currentTimeMillis()-500)
        val later = past.copy(id=2,at=System.currentTimeMillis()+120000)
        app.dao.save(past)
        app.dao.save(later)
        app.dao.save(past.copy(id=3,done=true))
        app.revisions()
        app.revisions()
        assertEquals(listOf(later),app.dao.pending())
        assertTrue(app.dao.revisions().first().first { it.id==1 }.sent)
        assertEquals(1,app.notifications.activeNotifications.count { it.tag==DUE })
        app.dao.remove(later)
        app.revisions()
        assertTrue(app.dao.pending().isEmpty())
    }
}
