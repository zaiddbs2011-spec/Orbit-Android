package dev.orbit.study.timer

import android.app.Service
import android.content.*
import android.os.*
import android.provider.Settings
import androidx.room.withTransaction
import dev.orbit.study.OrbitApp
import dev.orbit.study.planner.revisions
import dev.orbit.study.settings.applyPending
import dev.orbit.study.insights.grant
import dev.orbit.study.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId

fun OrbitApp.now() = Now(SystemClock.elapsedRealtime(),System.currentTimeMillis(),
    Settings.Global.getInt(contentResolver,Settings.Global.BOOT_COUNT,-1),ZoneId.systemDefault())

// All writers share the same lock. History insert and state transition commit together.
suspend fun OrbitApp.dispatch(cmd: Command, token: String? = null): ClockState = writes.withLock {
    applyPending()
    val options = preferences.changes.first()
    val change = db.withTransaction {
        val old = dao.current() ?: ClockState()
        val next = Engine.apply(old,if(token == null || token == old.token) cmd else Command.CHECK,now(),options)
        next.record?.let { dao.record(it) }
        if (next.record?.outcome==Outcome.COMPLETED && next.record.phase==Phase.FOCUS) dao.grant(options,next.record.ended)
        val updated = if(next.record!=null) dao.refreshLink(next.clock) else next.clock
        if (old != updated) dao.save(updated)
        next.copy(clock=updated)
    }
    val c = change.clock
    schedule(BELL,c.deadline.takeIf { c.mode == Mode.RUNNING })
    if (c.mode == Mode.PAUSED && notifications.areNotificationsEnabled())
        notifications.notify(PAUSED,timerNotice(c))
    else notifications.cancel(PAUSED)
    if (c.mode == Mode.RUNNING) notifications.cancel(COMPLETE)
    if (change.record?.outcome == Outcome.COMPLETED) {
        alert(options,"${change.record.phase.title()} complete","Ready for ${c.phase.title().lowercase()}? Tap to choose.")
    }
    c
}

fun OrbitApp.launchFocus(cmd: Command, token: String? = null) {
    startForegroundService(Intent(this,FocusService::class.java).setAction(cmd.name).putExtra("token",token))
}

class FocusService : Service() {
    private val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var watcher: Job? = null
    private val app get() = application as OrbitApp
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(ACTIVE,timerNotice())
        watcher?.cancel()
        val command = intent?.action?.let { Command.valueOf(it) } ?: Command.CHECK
        watcher = scope.launch {
            try {
                app.dispatch(command,intent?.getStringExtra("token"))
                app.dao.clock().collectLatest { c ->
                    if (c == null || c.mode != Mode.RUNNING) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(startId)
                    } else {
                        startForeground(ACTIVE,timerNotice(c))
                        // One in-process deadline for awake devices. AlarmManager handles sleep.
                        delay(c.remaining(SystemClock.elapsedRealtime()))
                        app.dispatch(Command.CHECK)
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                android.util.Log.e("Orbit","Timer unavailable",e)
                android.widget.Toast.makeText(this@FocusService,"Timer unavailable. Reopen to recover.",android.widget.Toast.LENGTH_LONG).show()
                stopSelf(startId)
            }
        }
        return START_STICKY
    }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}

class WakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        val app = context.applicationContext as OrbitApp
        val ticket = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.dispatch(if(intent.action == "PAUSE") Command.PAUSE else Command.CHECK,intent.getStringExtra("token"))
                if(intent.action != BELL && intent.action != "PAUSE") app.revisions()
            } catch(e: Exception) {
                android.util.Log.e("Orbit","Background reconciliation failed",e)
            } finally { ticket.finish() }
        }
    }
}
