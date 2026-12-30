package dev.orbit.study.timer

import android.os.SystemClock
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.orbit.study.*
import dev.orbit.study.data.*
import dev.orbit.study.ui.*
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.delay

@Composable
private fun Dial(c: ClockState) {
    val active = c.mode == Mode.RUNNING || c.mode == Mode.PAUSED
    val length = if (active) c.length else LocalOptions.current.length(c.phase)
    val owner = LocalLifecycleOwner.current
    var left by remember(c,length) { mutableLongStateOf(if(active) c.remaining(SystemClock.elapsedRealtime()) else length) }
    // Only refresh the visible text. This coroutine cannot complete a session or write state.
    LaunchedEffect(c,owner) {
        if (c.mode == Mode.RUNNING) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                left = c.remaining(SystemClock.elapsedRealtime())
                if (left>0) delay((left-1)%1000+1)
            } while(left>0)
        }
    }
    val ratio by animateFloatAsState(left.toFloat()/length,tween(if(LocalOptions.current.motion) 400 else 0),label="Ring")
    val accent = tint
    val diameter = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * .38f).coerceIn(210f,314f).dp
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        BoxWithConstraints(Modifier.widthIn(max=diameter).fillMaxWidth().aspectRatio(1f),contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension/2
                drawCircle(Brush.radialGradient(listOf(Ink,accent.copy(.07f),Ink),radius=r))
                repeat(120) { n ->
                    val angle = n*PI/60 - PI/2
                    val pos = center+Offset(cos(angle).toFloat(),sin(angle).toFloat())*(r-8.dp.toPx())
                    val dot = if(n%5==0) 2.4.dp.toPx() else 1.35.dp.toPx()
                    drawCircle(if(n<120*ratio) accent else Edge,dot,pos)
                }
                val pad = 20.dp.toPx()
                drawCircle(Edge,r-pad,style=Stroke(2.dp.toPx()))
                drawArc(accent,-90f,360f*ratio,false,Offset(pad,pad),
                    androidx.compose.ui.geometry.Size(2*(r-pad),2*(r-pad)),style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
            }
            val secs = (left+999)/1000
            val size = maxWidth.value/(if(secs>=6000) 5.8f else 4.8f)
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Eyebrow(if(c.mode==Mode.PAUSED) "Paused" else c.phase.title(),accent)
                Text(String.format(Locale.ROOT,"%02d:%02d",secs/60,secs%60),fontFamily=Mono,
                    fontSize=(size/androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)).sp,
                    letterSpacing=(-3).sp,maxLines=1)
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    repeat(4) { Box(Modifier.size(7.dp).background(if(it<c.cycle) accent else Color(0xff393939), CircleShape)) }
                }
            }
        }
    }
}

@Composable
fun FocusPage(s: Screen, vm: StudyModel) {
    val c = s.timer
    val today = LocalToday.current
    val count = s.metrics.days.firstOrNull { it.day == today.toString() }?.sessions ?: 0
    var ask by remember(c.mode) { mutableStateOf<Command?>(null) }
    val context=LocalContext.current
    var consent by rememberSaveable { mutableStateOf(false) }
    var explained by rememberSaveable { mutableStateOf(false) }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.control(Command.START)
    }
    fun start() {
        if (Build.VERSION.SDK_INT>=33 && !explained && !context.notifications.areNotificationsEnabled()) {
            consent=true
        } else vm.control(Command.START)
    }
    if(consent) AlertDialog(onDismissRequest={consent=false},
        title={Text("Use lock-screen controls?")},
        text={Text("Allow notifications for Pause, Resume and completion alerts while your phone is locked. You can also study without them.")},
        dismissButton={TextButton({consent=false; explained=true; vm.control(Command.START)}) {Text("Start without")}},
        confirmButton={TextButton({
            consent=false
            explained=true
            if(Build.VERSION.SDK_INT>=33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else vm.control(Command.START)
        }) {Text("Allow & start")}})
    var link by remember { mutableStateOf(false) }
    val active = c.mode in listOf(Mode.PAUSED,Mode.RUNNING)
    Page {
        Heading(if(c.mode==Mode.FINISHED) "Summary" else "Focus",
            today.format(DateTimeFormatter.ofPattern("EEE  ·  dd MMM")))
        if (c.mode == Mode.FINISHED) {
            Tile {
                Eyebrow("Session ${c.result?.name}",tint)
                Text(when(c.result) {
                    Outcome.COMPLETED -> "${c.previous?.title()} complete"
                    Outcome.SKIPPED -> "Session skipped"
                    else -> "Interrupted by restart"
                },fontSize=26.sp,lineHeight=32.sp)
                Text("Ready for ${c.phase.title().lowercase()}? You'll start the timer when you choose.",color=Soft)
                Action("Start ${c.phase.title().lowercase()}",Modifier.fillMaxWidth()) { start() }
                TextButton({vm.control(Command.LATER)},Modifier.fillMaxWidth()) { Text("Later") }
            }
        } else {
            Dial(c)
            if (c.phase==Phase.FOCUS) {
                if(active) {
                    Text(c.taskName ?: c.subjectName ?: "Open focus",color=Soft,modifier=Modifier.align(Alignment.CenterHorizontally))
                } else OutlinedButton({link=true},Modifier.fillMaxWidth().heightIn(min=48.dp)) {
                    Text(c.taskName ?: c.subjectName ?: "+  Link a task or subject",maxLines=2)
                }
            }
            Action(when(c.mode) {
                Mode.PAUSED -> "Resume"
                Mode.RUNNING -> "Pause"
                else -> "Start ${c.phase.title().lowercase()}"
            },Modifier.fillMaxWidth()) {
                when(c.mode) {
                    Mode.PAUSED -> vm.control(Command.RESUME)
                    Mode.RUNNING -> vm.control(Command.PAUSE)
                    else -> start()
                }
            }
            if(active) Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceEvenly) {
                TextButton({ask=Command.RESET}) { Text("Reset",color=Soft) }
                TextButton({ask=Command.SKIP}) { Text("Skip",color=Soft) }
            }
        }
        Tile {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Eyebrow("Daily goal")
                    Text(if(count>=s.prefs.goal) "Goal reached" else "${s.prefs.goal-count} remaining",color=Soft)
                }
                Text("$count / ${s.prefs.goal}",fontSize=24.sp,fontFamily=Mono)
            }
            LinearProgressIndicator(progress={ (count.toFloat()/s.prefs.goal).coerceAtMost(1f) },
                modifier=Modifier.fillMaxWidth(),trackColor=Edge)
        }
        dev.orbit.study.audio.Ambience(vm)
        dev.orbit.study.settings.Permissions()
    }

    ask?.let { action ->
        val label = if(action==Command.RESET) "Reset" else "Skip"
        Confirm("$label this session?","This attempt stays in history without focus credit.",label,{ask=null}) { vm.control(action) }
    }
    if(link) AlertDialog(onDismissRequest={link=false},title={Text("Study with")},text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TextButton({vm.link(null,null);link=false}) { Text("Open focus") }
            if (s.plan.subjects.isEmpty() && s.plan.tasks.none { !it.done }) Text("Add a subject or task in Tasks to link it here.")
            s.plan.subjects.forEach { sub ->
                TextButton({vm.link(null,sub);link=false}) { Text(sub.name) }
            }
            s.plan.tasks.filterNot { it.done }.forEach { task ->
                val subject = s.plan.subjects.find { it.id==task.subjectId }
                TextButton({vm.link(task,subject);link=false}) { Text(listOfNotNull(subject?.name,task.title).joinToString(" · ")) }
            }
        }
    },confirmButton={TextButton({link=false}) {Text("Close")}})
}
