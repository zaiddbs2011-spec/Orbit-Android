package dev.orbit.study

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.orbit.study.ui.*
import dev.orbit.study.timer.*
import dev.orbit.study.planner.PlannerPage
import dev.orbit.study.data.Mode
import dev.orbit.study.insights.*
import kotlinx.coroutines.flow.*

class MainActivity : ComponentActivity() {
    private val vm by viewModels<StudyModel>()
    private val day = MutableStateFlow(java.time.LocalDate.now())
    private val open = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open.tryEmit(intent.getIntExtra("tab",0))
    }
    private val dates=object: android.content.BroadcastReceiver() {
        override fun onReceive(context:android.content.Context,intent:android.content.Intent) {
            day.value=java.time.LocalDate.now()
        }
    }
    override fun onStart() {
        super.onStart()
        val filter=android.content.IntentFilter(android.content.Intent.ACTION_DATE_CHANGED).apply {
            addAction(android.content.Intent.ACTION_TIME_CHANGED)
            addAction(android.content.Intent.ACTION_TIMEZONE_CHANGED)
        }
        androidx.core.content.ContextCompat.registerReceiver(this,dates,filter,androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    override fun onStop() { unregisterReceiver(dates);super.onStop() }
    override fun onResume() { super.onResume();day.value=java.time.LocalDate.now();vm.recover() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val today by day.collectAsStateWithLifecycle()
            val data by vm.screen.collectAsStateWithLifecycle()
            val error by vm.failure.collectAsStateWithLifecycle()
            val s = data
            if (s == null) {
                Box(Modifier.fillMaxSize().background(Ink).padding(24.dp), contentAlignment = Alignment.Center) {
                    error?.let { Text(it,color = Color.White) } ?: CircularProgressIndicator(color = Accents[0])
                }
            } else OrbitTheme(s.prefs,today) {
                var tab by rememberSaveable { mutableIntStateOf(intent.getIntExtra("tab",0)) }
                val host = remember { SnackbarHostState() }
                val holder = rememberSaveableStateHolder()
                var reminderRequest by rememberSaveable { mutableIntStateOf(0) }
                LaunchedEffect(Unit) {
                    open.collect {
                        if(it==1) {
                            reminderRequest++
                            holder.removeState(1)
                        }
                        tab = it
                    }
                }
                LaunchedEffect(Unit) { vm.messages.receiveAsFlow().collect { host.showSnackbar(it) } }
                LaunchedEffect(s.timer.mode) { if(s.timer.mode == Mode.FINISHED) tab = 0 }
                BackHandler(tab != 0) { tab = 0 }
                Scaffold(snackbarHost = { SnackbarHost(host) }, bottomBar = { Dock(tab) { tab = it } }) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
                        Crossfade(tab, Modifier.widthIn(max = 640.dp).fillMaxSize(),
                            animationSpec = tween(if (s.prefs.motion) 180 else 0),label = "Page") { key ->
                            holder.SaveableStateProvider(key) {
                                when(key) {
                                    0 -> FocusPage(s,vm)
                                    1 -> androidx.compose.runtime.key(reminderRequest) { PlannerPage(s,vm,if(intent.getIntExtra("tab",0)==1) 2 else 0) }
                                    2 -> Insights(s)
                                    3 -> Awards(s)
                                    4 -> dev.orbit.study.settings.SettingsPage(s,vm)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val titles = listOf("Focus","Tasks","Insights","Achievements","Settings")
@Composable
private fun Dock(selected: Int, go: (Int) -> Unit) {
    Column(Modifier.background(Ink).navigationBarsPadding()) {
        HorizontalDivider(color = Edge)
        Row(Modifier.fillMaxWidth()) {
            titles.forEachIndexed { i, label ->
                val on = i == selected
                val a by animateFloatAsState(if (on) 1f else 0f, tween(if (LocalOptions.current.motion) 200 else 0),label = label)
                val color = androidx.compose.ui.graphics.lerp(Soft,tint,a)
                Column(Modifier.weight(1f).heightIn(min = 74.dp)
                    .selectable(on,role = Role.Tab) { go(i) }.semantics { contentDescription = label },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size((32*a).dp,3.dp).background(color,CircleShape))
                    Canvas(Modifier.size(24.dp)) {
                        val u = size.width / 24
                        val width = 1.8f*u
                        val stroke = Stroke(width,cap = StrokeCap.Round)
                        fun line(x: Int,y: Int,x2: Int,y2: Int) =
                            drawLine(color, Offset(x*u,y*u), Offset(x2*u,y2*u),width,StrokeCap.Round)
                        when(i) {
                            0 -> { drawArc(color,0f,285f,false,Offset(2*u,2*u),Size(20*u,20*u),style = stroke)
                                drawCircle(color,3*u); drawCircle(color,2*u, Offset(20*u,5*u)) }
                            1 -> { for(y in listOf(7,17)) { line(3,y,5,y+2); line(5,y+2,9,y-3); line(13,y,21,y) } }
                            2 -> { line(4,20,4,14);line(10,20,10,4);line(16,20,16,9);line(22,20,22,6) }
                            3 -> { drawCircle(color,7*u,Offset(12*u,9*u),style=stroke)
                                line(8,15,6,22); line(6,22,12,19); line(12,19,18,22);line(18,22,16,15); drawCircle(color,2*u,Offset(12*u,9*u)) }
                            4 -> { for(y in listOf(5,12,19)) { line(3,y,21,y)
                                drawCircle(color,2.8f*u,Offset((if(y==12) 16 else 8)*u,y*u)) } }
                        }
                    }
                    Text(if (i==3) "Awards" else label,fontSize = 11.sp,color = color,maxLines = 1)
                }
            }
        }
    }
}
