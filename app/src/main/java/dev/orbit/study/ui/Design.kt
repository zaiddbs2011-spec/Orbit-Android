package dev.orbit.study.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import dev.orbit.study.settings.Options

val Ink = Color(0xff050505)
val Panel = Color(0xff111111)
val Edge = Color(0xff262626)
val Muted = Color(0xff888888)
val Soft = Color(0xffb4b4b4)
val Accents = listOf(0xffb58aff,0xff75adff,0xffff83c5,0xffff7474,0xffffa05a,0xff66dda0).map { Color(it) }
val Hues = listOf("Purple","Blue","Pink","Red","Orange","Green")
val LocalToday = compositionLocalOf { java.time.LocalDate.now() }
val LocalOptions = staticCompositionLocalOf { Options() }
val tint: Color @Composable get() = MaterialTheme.colorScheme.primary
val Mono = FontFamily.Monospace

@Composable
fun OrbitTheme(options: Options, today: java.time.LocalDate, content: @Composable () -> Unit) {
    val a = Accents[options.accent]
    CompositionLocalProvider(LocalOptions provides options,LocalToday provides today) {
        MaterialTheme(colorScheme = darkColorScheme(
            primary = a, onPrimary = Ink, background = Ink, onBackground = Color.White,
            surface = Panel, onSurface = Color.White, onSurfaceVariant = Soft, outline = Muted,
            surfaceContainer = Panel, secondaryContainer = a.copy(.16f), onSecondaryContainer = a,
            error = Accents[3]
        ), content = content)
    }
}

@Composable
fun Eyebrow(text: String, color: Color = Soft) {
    Text(text.uppercase(), color = color, fontFamily = Mono, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, letterSpacing = 1.35.sp)
}

@Composable
fun Heading(title: String, sub: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow(sub, tint)
            Text(title, fontSize = 34.sp, lineHeight = 39.sp, letterSpacing = (-1.1).sp, fontWeight = FontWeight.Medium)
        }
        val accent = tint
        Canvas(Modifier.size(50.dp,38.dp)) {
            for (y in 0..4) for (x in 0..6) {
                val active = x == 5-y || x==6-y
                drawCircle(if (active) accent else Color(0xff363636), 1.65.dp.toPx(),
                    androidx.compose.ui.geometry.Offset((x*7+3).dp.toPx(), (y*7+4).dp.toPx()))
            }
        }
    }
}

@Composable
fun Page(body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), content = body)
}

@Composable
fun Tile(modifier: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Panel)
        .border(1.dp,Edge,RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = body)
}

@Composable
fun Info(title: String, note: String) {
    Text(title, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
    Text(note, color = Soft, fontSize = 14.sp, lineHeight = 21.sp)
}

@Composable
fun Action(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, run: () -> Unit) {
    Button(onClick = run, enabled = enabled, modifier = modifier.heightIn(min = 52.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Confirm(title: String, message: String, action: String, dismiss: () -> Unit, run: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(message) },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
        confirmButton = { TextButton(onClick = { run(); dismiss() }) { Text(action) } })
}
