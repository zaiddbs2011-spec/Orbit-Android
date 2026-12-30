package dev.orbit.study.planner

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.orbit.study.*
import dev.orbit.study.data.*
import dev.orbit.study.ui.*
import java.time.*
import java.time.format.DateTimeFormatter

private fun String.label() = lowercase().replaceFirstChar { it.uppercase() }
private fun Long.local() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDateTime()
private val stamp = DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm")

@Composable
private fun <T> Choose(label: String, current: T, list: List<T>, name: (T)->String, pick: (T)->Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({open=true},Modifier.heightIn(min=48.dp),contentPadding=PaddingValues(horizontal=14.dp)) {
            Text("$label  ·  ${name(current)}  ▾",maxLines=2)
        }
        DropdownMenu(open,{open=false},Modifier.heightIn(max=320.dp)) {
            list.forEach { item -> DropdownMenuItem(text={Text(name(item))},onClick={pick(item);open=false}) }
        }
    }
}

@Composable
private fun Record(title: String, detail: String, notes: String, color: Color, done: Boolean?,
                   toggle: ()->Unit, edit: ()->Unit, delete: ()->Unit) {
    var confirm by remember { mutableStateOf(false) }
    Tile {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(color,CircleShape))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(title,fontSize=18.sp,color=if(done==true) Soft else Color.White,fontWeight=FontWeight.Medium)
                Text(detail,fontSize=13.sp,color=Soft)
            }
            if(done!=null) Checkbox(done,{ toggle() },Modifier.semantics { contentDescription="Complete $title" })
        }
        if(notes.isNotEmpty()) Text(notes,color=Soft,fontSize=14.sp)
        Row {
            TextButton(edit) { Text("Edit") }
            TextButton({confirm=true}) { Text("Delete",color=Soft) }
        }
    }
    if(confirm) Confirm("Delete $title?",if(done==null)
        "Tasks become unassigned and this subject’s revisions are deleted. Study history stays."
        else "This removes the item. Study history stays.","Delete",{confirm=false},delete)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerPage(s: Screen, vm: StudyModel, startSection: Int) {
    val today=LocalToday.current
    val p=s.plan
    val sections=listOf("Tasks","Subjects","Revisions")
    var section by rememberSaveable { mutableIntStateOf(startSection) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var subject by rememberSaveable { mutableStateOf<String?>(null) }
    var priority by rememberSaveable { mutableStateOf<Priority?>(null) }
    var status by rememberSaveable { mutableStateOf<Boolean?>(null) }
    fun sub(id: String?) = p.subjects.find { it.id==id }
    val filter = subject.takeIf { sub(it)!=null }
    val tasks = p.tasks.filter { (filter==null || filter==it.subjectId) &&
        (priority==null || it.priority==priority) && (status==null || status==it.done) }
    val noSubjects = section==2 && p.subjects.isEmpty()
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item { Heading("Planner","${p.tasks.count { !it.done }} open tasks") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                sections.forEachIndexed { i,name -> FilterChip(section==i,{section=i},{Text(name)},Modifier.heightIn(min=48.dp)) }
            }
        }
        item {
            val label=when { noSubjects -> "Create a subject first"; section==0 -> "New task"; section==1 -> "New subject";else -> "New revision" }
            Action("+  $label",Modifier.fillMaxWidth()) {
                if (noSubjects) section=1
                editing=""
            }
        }
        when(section) {
            0 -> {
                item {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Choose("Subject",filter,listOf(null)+p.subjects.map { it.id },{sub(it)?.name ?: "All"}) {subject=it}
                        Choose("Priority",priority,listOf(null)+Priority.entries,{it?.name?.label() ?: "All"}) {priority=it}
                        Choose("Status",status,listOf(null,false,true),{when(it){true->"Done";false->"Open";null->"All"}}) {status=it}
                    }
                }
                if(tasks.isEmpty()) item { Tile { Info(if(p.tasks.isEmpty()) "Make a study plan" else "No matches",
                    if(p.tasks.isEmpty()) "Create a chapter, assignment or task to link with a focus session." else "Change the filters to see more tasks.") } }
                items(tasks,key={it.id}) { t ->
                    val subjectRow=sub(t.subjectId)
                    val info=listOfNotNull(t.kind.name.label(),subjectRow?.name,t.priority.name.label(),
                        t.due?.let { if(!t.done && LocalDate.parse(it)<today) "Overdue $it" else "Due $it" }).joinToString("  ·  ")
                    Record(t.title,info,t.notes,subjectRow?.let {Color(it.color)} ?: Soft,t.done,
                        {vm.put(t.copy(done=!t.done))},{editing=t.id},{vm.drop(t)})
                }
            }
            1 -> {
                if(p.subjects.isEmpty()) item { Tile { Info("Your subjects","Give each subject a name and a colour. You can change both later.") } }
                items(p.subjects,key={it.id}) { x ->
                    Record(x.name,"${p.tasks.count { it.subjectId==x.id && !it.done }} open tasks","",Color(x.color),
                        null,{},{editing=x.id},{vm.drop(x)})
                }
            }
            2 -> {
                if(!s.prefs.revisions) item { Text("Revision notifications are off in Settings.",color=Soft) }
                if(p.revisions.isEmpty()) item { Tile { Info("Nothing scheduled","Pick a subject and choose when to revisit a chapter or topic.") } }
                items(p.revisions,key={"r${it.id}"}) { r ->
                    val subjectRow=sub(r.subjectId)
                    val statusText=when {r.done->"Done";r.sent->"Notified";r.at<System.currentTimeMillis()->"Due";else->"Scheduled"}
                    Record(r.topic,"${subjectRow?.name.orEmpty()} · $statusText\n${r.at.local().format(stamp)}",r.notes,
                        subjectRow?.let{Color(it.color)} ?: Soft,r.done,
                        {vm.put(r.copy(done=!r.done,sent=false))},{editing=r.id.toString()},{vm.drop(r)})
                }
            }
        }
    }
    editing?.let { id -> Editor(section,id,p,vm) { editing=null } }
}

@Composable
private fun Editor(section: Int, id: String, p: Planner, vm: StudyModel, close: ()->Unit) {
    val task=p.tasks.find { it.id==id }
    val subject=p.subjects.find { it.id==id }
    val revision=p.revisions.find { it.id.toString()==id }
    val time=remember { revision?.at?.local() ?: LocalDateTime.now().plusDays(1).withSecond(0).withNano(0) }
    var title by rememberSaveable { mutableStateOf(task?.title ?: subject?.name ?: revision?.topic ?: "") }
    var notes by rememberSaveable { mutableStateOf(task?.notes ?: revision?.notes ?: "") }
    var hex by rememberSaveable { mutableStateOf("%06X".format((subject?.color ?: Accents[0].toArgb()) and 0xffffff)) }
    var kind by rememberSaveable { mutableStateOf(task?.kind ?: Kind.TASK) }
    var priority by rememberSaveable { mutableStateOf(task?.priority ?: Priority.NORMAL) }
    var subId by rememberSaveable { mutableStateOf(if(section==2) revision?.subjectId ?: p.subjects.firstOrNull()?.id else task?.subjectId) }
    var date by rememberSaveable { mutableStateOf(if(section==2) time.toLocalDate().toString() else task?.due) }
    var hour by rememberSaveable { mutableIntStateOf(time.hour) }
    var minute by rememberSaveable { mutableIntStateOf(time.minute) }
    var error by rememberSaveable { mutableStateOf("") }
    val context=LocalContext.current
    val type=listOf("task","subject","revision")[section]
    Dialog(close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize(),color=Ink) {
            Column(Modifier.systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp)) {
                Heading(if(id.isEmpty()) "New $type" else "Edit $type","Planner")
                if(section!=1) {
                    val choices = p.subjects.map { it.id }
                    Choose("Subject",subId,if(section==0) listOf(null)+choices else choices,
                        { key->p.subjects.find {it.id==key}?.name ?: "Unassigned" }) {subId=it}
                }
                if(section==2) {
                    val chapters=p.tasks.filter { it.kind==Kind.CHAPTER && it.subjectId==subId }
                    if(chapters.isNotEmpty()) Choose("Chapter",title,chapters.map {it.title},{it.ifBlank{"Choose"}}) {title=it}
                }
                OutlinedTextField(title,{title=it.take(120)},Modifier.fillMaxWidth(),singleLine=true,
                    label={ Text(listOf("Title","Subject name","Chapter or topic")[section]) })
                if(section==1) {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        Accents.forEachIndexed { i, color ->
                            val code="%06X".format(color.toArgb() and 0xffffff)
                            Box(Modifier.size(50.dp).clickable { hex=code }.semantics {contentDescription=Hues[i]}.padding(6.dp)
                                .background(color,CircleShape).border(2.dp,if(hex==code) Color.White else Ink,CircleShape))
                        }
                    }
                    OutlinedTextField(hex,{hex=it.filter { ch->ch.isDigit() || ch.lowercaseChar() in 'a'..'f' }.take(6).uppercase()},
                        label={Text("Custom colour · RRGGBB")},singleLine=true)
                } else {
                    if(section==0) {
                        Choose("Type",kind,Kind.entries,{it.name.label()}) {kind=it}
                        Choose("Priority",priority,Priority.entries,{it.name.label()}) {priority=it}
                    }
                    OutlinedTextField(notes,{notes=it.take(2000)},Modifier.fillMaxWidth(),minLines=3,label={Text("Description")})
                    Row {
                        OutlinedButton({
                            val d=date?.let {LocalDate.parse(it)} ?: LocalDate.now()
                            DatePickerDialog(context,{_,y,m,day->date=LocalDate.of(y,m+1,day).toString()},d.year,d.monthValue-1,d.dayOfMonth).show()
                        }) { Text(date ?: "Add deadline") }
                        if(section==0 && date!=null) TextButton({date=null}) {Text("Clear")}
                    }
                    if(section==2) OutlinedButton({
                        TimePickerDialog(context,{_,h,m->hour=h;minute=m},hour,minute,true).show()
                    }) { Text("Remind at  %02d:%02d".format(hour,minute)) }
                }
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
                Action("Save $type",Modifier.fillMaxWidth(),title.isNotBlank()) {
                    val name=title.trim()
                    when(section) {
                        0 -> vm.put(Task(task?.id ?: newId(),name,subId,kind,priority,notes.trim(),date,task?.done ?: false))
                        1 -> {
                            val value=hex.toIntOrNull(16)
                            if(hex.length!=6 || value==null) {error="Use six hex digits.";return@Action}
                            vm.put(Subject(subject?.id ?: newId(),name,value or 0xff000000.toInt()))
                        }
                        2 -> {
                            val selected=subId ?: return@Action
                            val local=LocalDate.parse(date).atTime(hour,minute)
                            val zoned=local.atZone(ZoneId.systemDefault())
                            val at=zoned.toInstant().toEpochMilli()
                            if(zoned.toLocalDateTime()!=local || at<=System.currentTimeMillis()) {
                                error="Choose a valid future date and time.";return@Action
                            }
                            vm.put(Revision(revision?.id ?: 0,selected,name,notes.trim(),at))
                        }
                    }
                    close()
                }
                TextButton(close,Modifier.fillMaxWidth()) {Text("Cancel")}
            }
        }
    }
}
