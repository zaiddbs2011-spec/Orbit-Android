package dev.orbit.study.audio

import android.app.*
import android.content.*
import android.media.*
import android.os.PowerManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import dev.orbit.study.R
import dev.orbit.study.timer.*
import kotlinx.coroutines.flow.MutableStateFlow

enum class Track(val title:String,val raw:Int) {
    RAIN("Rain",R.raw.rain), FOREST("Forest",R.raw.forest), WHITE("White noise",R.raw.white),
    FIRE("Fireplace",R.raw.fireplace), PIANO("Piano",R.raw.piano)
}
data class AudioState(val track:Track?=null,val playing:Boolean=false,val position:Int=0)
object Sound {
    val state=MutableStateFlow(AudioState())
    fun send(context:Context,command:String,track:Track?=null,volume:Int=45) {
        val i=Intent(context,SoundService::class.java).setAction(command)
            .putExtra("track",track?.name).putExtra("volume",volume)
        if(command=="play") context.startForegroundService(i) else context.startService(i)
    }
}

class SoundService:Service() {
    private val manager by lazy { getSystemService(AudioManager::class.java) }
    private var player:MediaPlayer?=null
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if(change==AudioManager.AUDIOFOCUS_LOSS || change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) halt(true)
        }.build()
    private val headphones=object:BroadcastReceiver() {
        override fun onReceive(context:Context,intent:Intent) { halt(true) }
    }
    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(this,headphones,IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val volume=(intent?.getIntExtra("volume",45) ?: 45).coerceIn(0,100)/100f
        try {
            when(intent?.action) {
                "play" -> play(Track.valueOf(requireNotNull(intent.getStringExtra("track"))),volume)
                "volume" -> player?.setVolume(volume,volume) ?: stopSelf()
                else -> halt(intent?.action=="pause")
            }
        } catch(e:Exception) {
            halt(false)
            Toast.makeText(this,"Audio unavailable. Check other audio apps.",Toast.LENGTH_SHORT).show()
        }
        return START_NOT_STICKY
    }
    private fun play(track:Track,volume:Float) {
        notifications.createNotificationChannel(NotificationChannel("ambient","Ambient sounds",NotificationManager.IMPORTANCE_LOW))
        fun button(action:String)=Notification.Action.Builder(null,action.replaceFirstChar { it.uppercase() },
            PendingIntent.getService(this,0,Intent(this,SoundService::class.java).setAction(action),FLAGS)).build()
        startForeground(81,notice("ambient",track.title,"Ambient sounds").setOngoing(true)
            .addAction(button("pause")).addAction(button("stop")).build())
        check(manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        val previous=Sound.state.value
        release()
        player=MediaPlayer().also { p ->
            player=p
            p.setAudioAttributes(attributes)
            p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK)
            resources.openRawResourceFd(track.raw).use { p.setDataSource(it.fileDescriptor,it.startOffset,it.length) }
            p.isLooping=true
            p.setVolume(volume,volume)
            p.setOnErrorListener {_,_,_->halt(false);true}
            p.prepare()
            if(previous.track==track && !previous.playing) p.seekTo(previous.position)
            p.start()
        }
        Sound.state.value=AudioState(track,true)
    }
    private fun release() { player?.release();player=null }
    private fun halt(pause:Boolean) {
        val position=runCatching { player?.currentPosition }.getOrNull() ?: 0
        Sound.state.value=if(pause) Sound.state.value.copy(playing=false,position=position) else AudioState()
        release()
        manager.abandonAudioFocusRequest(focus)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy() {
        unregisterReceiver(headphones)
        if(player!=null) { release();Sound.state.value=AudioState();manager.abandonAudioFocusRequest(focus) }
        super.onDestroy()
    }
}
