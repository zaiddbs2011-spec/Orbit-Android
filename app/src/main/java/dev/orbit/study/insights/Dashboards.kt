package dev.orbit.study.insights

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import dev.orbit.study.Screen
import dev.orbit.study.data.*
import dev.orbit.study.timer.title
import dev.orbit.study.ui.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlin.math.*

@Composable
private fun summary(s:Screen, today:LocalDate) = remember(s.metrics.sessions,s.prefs.goal,s.prefs.milestone,today) {
    summarize(s.metrics.sessions,s.prefs,today)
}

@Composable
fun Insights(s:Screen) {
    val today=LocalToday.current
    val stats=summary(s,today)
    val week=today.minusDays(today.dayOfWeek.value-1L)
    val day=stats.byDate[today]
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val month=YearMonth.from(today).minusMonths(monthOffset.toLong())
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Heading("Insights","Focus  /  Activity") }
        item {
            Tile {
                Eyebrow("Today",tint)
                Text(duration(day?.millis ?: 0),fontSize=44.sp,fontWeight=FontWeight.Medium,letterSpacing=(-1.4).sp)
                Text("${day?.sessions ?: 0} sessions    ·    ${stats.streak} day streak",color=Soft)
                HorizontalDivider(color=Edge)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Column { Eyebrow("This week");Text(duration(stats.total(week,today)),fontSize=20.sp) }
                    Column { Eyebrow("This month");Text(duration(stats.total(today.withDayOfMonth(1),today)),fontSize=20.sp) }
                }
            }
        }
        if(stats.byDate.isEmpty()) item { Tile { Info("Your first data point","Finish a focus session to start building a study record.") } }
        item {
            Tile {
                Eyebrow("Last seven days")
                val dates=(6 downTo 0).map { today.minusDays(it.toLong()) }
                val peak=dates.maxOf { stats.byDate[it]?.millis ?: 0 }.coerceAtLeast(1)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    dates.forEach { date ->
                        val amount=stats.byDate[date]?.millis ?: 0
                        Column(Modifier.weight(1f).semantics {contentDescription="$date, ${duration(amount)}"},
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            Text((amount/60000).toString(),fontSize=11.sp,color=Soft)
                            Box(Modifier.height(112.dp).fillMaxWidth(),contentAlignment=Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth(.65f).height((4+100*amount.toFloat()/peak).dp)
                                    .background(if(amount==0L) Edge else if(date==today) tint else tint.copy(.6f),CircleShape))
                            }
                            Text(date.dayOfWeek.name.take(1),color=if(date==today) tint else Soft,modifier=Modifier.padding(top=6.dp))
                        }
                    }
                }
                Text("Minutes of completed focus",fontSize=12.sp,color=Soft)
            }
        }
        item {
            Tile {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    TextButton({monthOffset++}) {Text("Prev")}
                    Text(month.format(DateTimeFormatter.ofPattern("MMM yyyy")),Modifier.weight(1f),
                        textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    TextButton({monthOffset--},enabled=monthOffset>0) {Text("Next")}
                }
                val start=month.atDay(1).dayOfWeek.value-1
                Row { "MTWTFSS".forEach { Text(it.toString(),Modifier.weight(1f),fontSize=11.sp,color=Soft,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center) } }
                repeat((month.lengthOfMonth()+start+6)/7) { row ->
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        repeat(7) { column ->
                            val num=7*row+column-start+1
                            val cell=Modifier.weight(1f).aspectRatio(1f)
                            if(num !in 1..month.lengthOfMonth()) Spacer(cell)
                            else {
                                val date=month.atDay(num)
                                val daily=stats.byDate[date]
                                val strength=((daily?.sessions ?: 0).toFloat()/s.prefs.goal).coerceAtMost(1f)
                                val shape=RoundedCornerShape(6.dp)
                                val bg=androidx.compose.ui.graphics.lerp(Edge,tint,strength)
                                Box(cell.background(bg,shape).border(1.dp,if(date==today) Color.White else Color.Transparent,shape)
                                    .semantics {contentDescription="$date, ${daily?.sessions ?: 0} sessions"},
                                    contentAlignment=Alignment.Center) {
                                    Text("$num",fontSize=12.sp,color=if(bg.luminance()>.22f) Ink else Color.White)
                                }
                            }
                        }
                    }
                }
                Text("${duration(stats.total(month.atDay(1),month.atEndOfMonth()))} this month · Brighter days are closer to goal.",color=Soft,fontSize=13.sp)
            }
        }
        item {
            Tile {
                Eyebrow("All-time records")
                Text("Longest streak   ${stats.bestStreak} days")
                Text(stats.bestDay?.let { "Top day   ${it.key}  ·  ${duration(it.value.millis)}" } ?: "No top day yet")
                HorizontalDivider(color=Edge)
                Eyebrow("Time by subject")
                if(stats.subjects.isEmpty()) Text("No completed sessions yet.",color=Soft)
                val total=stats.subjects.sumOf {it.millis}.coerceAtLeast(1)
                stats.subjects.forEach { sub ->
                    val subject=s.plan.subjects.find {it.id==sub.key}
                    Row { Text(subject?.name ?: sub.name,Modifier.weight(1f)); Text(duration(sub.millis),color=Soft) }
                    LinearProgressIndicator(progress={sub.millis.toFloat()/total},modifier=Modifier.fillMaxWidth(),
                        color=subject?.let {Color(it.color)} ?: tint,trackColor=Edge)
                }
            }
        }
        item { Eyebrow("Session history  /  ${s.metrics.sessions.size}") }
        if(s.metrics.sessions.isEmpty()) item { Text("Your sessions will appear here.",color=Soft) }
        items(s.metrics.sessions,key={it.id}) { row ->
            Tile {
                val end=Instant.ofEpochMilli(row.ended).atZone(ZoneId.of(row.zone))
                Eyebrow(end.format(DateTimeFormatter.ofPattern("dd MMM yyyy  ·  HH:mm")))
                Text(listOfNotNull(row.phase.title(),row.subjectName,row.taskName).joinToString("  /  "))
                Text("${row.outcome.name.lowercase().replaceFirstChar { it.uppercase() }}  ·  ${duration(row.studied)} of ${duration(row.duration)}",
                    color=if(row.outcome==Outcome.COMPLETED) tint else Soft)
            }
        }
    }
}

@Composable
fun Awards(s:Screen) {
    val badges=summary(s,LocalToday.current).badges
    val earned=s.metrics.awards.map {it.badge}.toSet()
    Page {
        Heading("Achievements","${badges.count { it.earned || it.name in earned }} / ${badges.size} unlocked")
        badges.forEachIndexed { i,b ->
            val on=b.earned || b.name in earned
            val color=if(on) tint else Soft
            Tile {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Canvas(Modifier.size(54.dp)) {
                        val r=size.minDimension/2
                        drawCircle(color.copy(.12f))
                        val points=i+3
                        val path=Path()
                        for(n in 0 until points*2) {
                            val a=n*PI/points-PI/2
                            val l=if(n%2==0) r*.74f else r*.43f
                            val p=center+Offset(cos(a).toFloat()*l,sin(a).toFloat()*l)
                            if(n==0) path.moveTo(p.x,p.y) else path.lineTo(p.x,p.y)
                        }
                        path.close()
                        drawPath(path,color,style=Stroke(1.8.dp.toPx(),join=StrokeJoin.Round))
                        drawCircle(color,3.dp.toPx())
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Eyebrow(if(on) "Unlocked" else "Locked  ·  ${b.progress} / ${b.total}",color)
                        Text(b.name,fontSize=20.sp,fontWeight=FontWeight.Medium)
                    }
                }
                Text(b.detail,color=Soft)
                LinearProgressIndicator(progress={if(on) 1f else b.progress.toFloat()/b.total},modifier=Modifier.fillMaxWidth(),trackColor=Edge)
            }
        }
    }
}
