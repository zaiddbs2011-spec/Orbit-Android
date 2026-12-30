package dev.orbit.study

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.provider.Settings
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.orbit.study.audio.*
import dev.orbit.study.data.*
import dev.orbit.study.planner.revisions
import dev.orbit.study.timer.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

// Run only on a clean, disposable API 34 emulator via ci/device.sh.
class DeviceTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext.applicationContext as OrbitApp
    private fun shell(command:String) {
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }
    private suspend fun until(label:String,seconds:Int=15,check:suspend ()->Boolean) {
        withTimeoutOrNull(seconds*1000L) { while(!check()) delay(150);true }
            ?: error("Timed out waiting for $label")
    }
    private fun status(id:Int) = app.notifications.activeNotifications.firstOrNull { it.id==id }?.notification
    @Test fun background() = runBlocking {
        assertEquals(1,Settings.Global.getInt(app.contentResolver,Settings.Global.AIRPLANE_MODE_ON))
        assertTrue(app.precise())
        assertTrue(app.notifications.areNotificationsEnabled())
        app.preferences.update { it.copy(focus=1,goal=1,milestone=1) }
        val sub=Subject(name="Geometry",color=-1)
        val task=Task(title="Proofs",subjectId=sub.id)
        app.dao.save(sub)
        app.dao.save(task)
        app.dao.save(ClockState(taskId=task.id,taskName=task.title,subjectId=sub.id,subjectName=sub.name))
        val activity=ActivityScenario.launch(MainActivity::class.java)
        delay(2000)
        for(track in Track.entries) {
            Sound.send(app,"play",track,8)
            until(track.title) { Sound.state.value==AudioState(track,true) }
            delay(300)
        }
        Sound.send(app,"volume",volume=12)
        delay(400)
        assertTrue(Sound.state.value.playing)
        Sound.send(app,"pause")
        until("audio pause") { !Sound.state.value.playing }
        assertTrue(Sound.state.value.position>0)
        Sound.send(app,"play",Track.PIANO,8)
        until("audio resume") { Sound.state.value.playing }
        Sound.send(app,"stop")
        until("audio stop") { Sound.state.value.track==null }
        app.launchFocus(Command.START)
        until("timer notification") { status(ACTIVE)?.actions?.isNotEmpty()==true }
        shell("input keyevent KEYCODE_HOME")
        delay(1500)
        status(ACTIVE)!!.actions.first().actionIntent.send()
        until("paused notification") { status(PAUSED)!=null }
        val left=app.dao.current()!!.left
        delay(1500)
        assertEquals(left,app.dao.current()!!.left)
        status(PAUSED)!!.actions.first().actionIntent.send()
        until("resume") { app.dao.current()?.mode==Mode.RUNNING && status(ACTIVE)!=null }
        val c=app.dao.current()!!
        assertTrue(c.remaining(app.now().elapsed) in 1..left)
        shell("input keyevent KEYCODE_SLEEP")
        val power=app.getSystemService(PowerManager::class.java)
        until("screen off") { !power.isInteractive }
        until("completion with display off",100) { status(COMPLETE)!=null }
        val result=app.dao.current()!!
        assertEquals(Mode.FINISHED,result.mode)
        assertEquals(Phase.SHORT,result.phase)
        assertEquals(60000L,app.dao.days().first().single().millis)
        assertEquals(3,app.dao.unlocks().first().size)
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        activity.close()
        val again=ActivityScenario.launch(MainActivity::class.java)
        delay(2000)
        assertEquals(result,app.dao.current())
        app.dao.save(Revision(41,sub.id,"Review","Practice",System.currentTimeMillis()+3000))
        app.revisions()
        until("revision",60) { app.notifications.activeNotifications.any { it.tag==DUE && it.id==41 } }
        app.launchFocus(Command.START)
        until("running before reboot") { app.dao.current()?.mode==Mode.RUNNING }
        again.close()
    }

    @Test fun recovered() = runBlocking {
        val session=ActivityScenario.launch(MainActivity::class.java)
        until("reboot recovery") { app.dao.current()?.result==Outcome.INTERRUPTED }
        assertEquals(1,app.dao.days().first().single().sessions)
        assertEquals("Geometry",app.dao.subjects().first().single().name)
        assertEquals("Proofs",app.dao.tasks().first().single().title)
        assertEquals(2,app.dao.sessions().first().size)
        session.close()
    }
}
