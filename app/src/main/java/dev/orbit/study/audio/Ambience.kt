package dev.orbit.study.audio

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.orbit.study.StudyModel
import dev.orbit.study.ui.*

@Composable
fun Ambience(vm:StudyModel) {
    val context=LocalContext.current
    val state by Sound.state.collectAsStateWithLifecycle()
    var selected by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(state.track ?: Track.RAIN) }
    val saved=LocalOptions.current.volume
    var volume by remember(saved) { mutableFloatStateOf(saved.toFloat()) }
    LaunchedEffect(state.track) { state.track?.let {selected=it} }
    fun send(action:String) {
        runCatching {Sound.send(context,action,selected,volume.toInt())}.onFailure {
            vm.messages.trySend("Audio could not start. Try opening the app again.")
        }
    }
    Tile {
        Eyebrow("Ambient sounds",tint)
        Text(if(state.playing) "Playing · ${state.track?.title}" else "Choose a sound",fontSize=19.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Track.entries.forEach { t ->
                FilterChip(selected==t,{
                    if(selected!=t) {
                        selected=t
                        if(state.playing) send("play") else if(state.track!=null) send("stop")
                    }
                },{Text(t.title)},Modifier.heightIn(min=48.dp))
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Action(if(state.playing) "Pause" else if(state.track==selected) "Resume" else "Play",Modifier.weight(1f)) {
                send(if(state.playing) "pause" else "play")
            }
            TextButton({send("stop")},Modifier.weight(1f),enabled=state.track!=null) {Text("Stop")}
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Slider(volume,{volume=it;if(state.playing) send("volume")},Modifier.weight(1f)
                .semantics {contentDescription="Ambient volume"},valueRange=0f..100f,
                onValueChangeFinished={val level=volume.toInt();vm.settings{it.copy(volume=level)}})
            Text("  ${volume.toInt()}%",fontFamily=Mono,color=Soft)
        }
    }
}
