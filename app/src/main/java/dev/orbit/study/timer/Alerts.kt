package dev.orbit.study.timer

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import dev.orbit.study.*
import dev.orbit.study.data.*
import dev.orbit.study.settings.Options

const val ACTIVE = 71
const val PAUSED = 72
const val COMPLETE = 73
const val DUE = "revision"
const val BELL = "timer"
const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
val Context.notifications: NotificationManager get() = getSystemService(NotificationManager::class.java)
val Context.alarms: AlarmManager get() = getSystemService(AlarmManager::class.java)
fun Context.precise() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

fun Context.schedule(tag: String, at: Long?) {
    val op = PendingIntent.getBroadcast(this,0,Intent(this,WakeReceiver::class.java).setAction(tag),FLAGS)
    if (at == null) { alarms.cancel(op); return }
    val type = if (tag == BELL) AlarmManager.ELAPSED_REALTIME_WAKEUP else AlarmManager.RTC_WAKEUP
    if (precise()) {
        try { alarms.setExactAndAllowWhileIdle(type,at,op); return }
        catch (_: SecurityException) { /* Access can change after the check. */ }
    }
    alarms.setAndAllowWhileIdle(type,at,op)
}

fun Context.notice(channel: String, title: String, body: String, tab: Int = 0): Notification.Builder {
    val intent = Intent(this,MainActivity::class.java).putExtra("tab",tab).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return Notification.Builder(this,channel).setSmallIcon(R.drawable.ic_status)
        .setContentTitle(title).setContentText(body).setShowWhen(false)
        .setContentIntent(PendingIntent.getActivity(this,tab,intent,FLAGS))
        .setVisibility(Notification.VISIBILITY_PRIVATE)
}

fun Context.timerNotice(c: ClockState? = null): Notification {
    notifications.createNotificationChannel(NotificationChannel("clock","Timer controls",NotificationManager.IMPORTANCE_LOW))
    val paused = c?.mode == Mode.PAUSED
    val title = c?.phase?.title() ?: "Study timer"
    val message = when {
        paused -> "Paused · ${(c!!.left+999)/1000} seconds left"
        c?.phase == Phase.FOCUS -> c.taskName ?: c.subjectName ?: "Focus in progress"
        else -> "Study timer"
    }
    val n = notice("clock",title,message).setOnlyAlertOnce(true).setOngoing(true)
        .setCategory("stopwatch")
    if(c!=null) {
        val action = if (paused) {
            PendingIntent.getForegroundService(this,3,
                Intent(this,FocusService::class.java).setAction("RESUME").putExtra("token",c.token),FLAGS)
        } else {
            n.setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                .setWhen(System.currentTimeMillis()+c.remaining(SystemClock.elapsedRealtime()))
            PendingIntent.getBroadcast(this,4,
                Intent(this,WakeReceiver::class.java).setAction("PAUSE").putExtra("token",c.token),FLAGS)
        }
        n.addAction(Notification.Action.Builder(null,if (paused) "Resume" else "Pause",action).build())
    }
    return n.build()
}

fun Context.alert(o: Options, title: String, body: String, revision: Int? = null): Boolean {
    val id = (if(revision==null) "done" else "review") + "-${o.chime}-${o.vibrate}"
    val label = if(revision==null) "Session complete" else "Revisions"
    val channel = NotificationChannel(id,label,NotificationManager.IMPORTANCE_HIGH).apply {
        enableVibration(o.vibrate)
        if (!o.chime) setSound(null,null)
    }
    notifications.createNotificationChannel(channel)
    if (!notifications.areNotificationsEnabled() || (revision==null && !o.notify)) {
        if (revision==null) {
            if(o.chime) runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION,65)
                tone.startTone(ToneGenerator.TONE_PROP_ACK,360)
                Handler(Looper.getMainLooper()).postDelayed({tone.release()},600)
            }
            if(o.vibrate) getSystemService(Vibrator::class.java)
                .vibrate(VibrationEffect.createOneShot(250,VibrationEffect.DEFAULT_AMPLITUDE))
        }
        return false
    }
    val n = notice(id,title,body,if(revision==null) 0 else 1)
        .setStyle(Notification.BigTextStyle().bigText(body)).setAutoCancel(true)
        .setCategory(Notification.CATEGORY_REMINDER).build()
    notifications.notify(if(revision==null) null else DUE,revision ?: COMPLETE,n)
    return true
}
