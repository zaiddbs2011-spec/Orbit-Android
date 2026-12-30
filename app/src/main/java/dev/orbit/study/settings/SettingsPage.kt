package dev.orbit.study.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import dev.orbit.study.*
import dev.orbit.study.data.Mode
import dev.orbit.study.ui.*
import java.time.LocalDate

@Composable
private fun NumberSetting(label:String,number:Int,limit:Int,minutes:Boolean=false,set:(Int)->Unit) {
    var edit by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable {edit=true}.heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Text(if(minutes) "$number min" else "$number",color=tint,fontFamily=Mono)
    }
    if(edit) {
        var text by rememberSaveable { mutableStateOf(number.toString()) }
        val value=text.toIntOrNull()
        AlertDialog(onDismissRequest={edit=false},title={Text(label)},text={
            OutlinedTextField(text,{ text=it.filter(Char::isDigit).take(3) },singleLine=true,label={Text("1 – $limit")},
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        },dismissButton={TextButton({edit=false}) { Text("Cancel") }},
            confirmButton={ TextButton({ value?.let {set(it)};edit=false },enabled=value!=null && value in 1..limit) {Text("Save")} })
    }
}

@Composable
private fun Toggle(label:String,on:Boolean,set:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=50.dp).toggleable(on,role=Role.Switch,onValueChange=set),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(on,null)
    }
}

@Composable
fun SettingsPage(s:Screen,vm:StudyModel) {
    val p=s.prefs
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    val create=rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(vm::backup) }
    val picker=rememberLauncherForActivityResult(OpenDocument()) {pending=it}
    val idle=s.timer.mode==Mode.READY || s.timer.mode==Mode.FINISHED
    Page {
        Heading("Settings","Personalise  /  Offline")
        Tile {
            Eyebrow("Accent  ·  ${Hues[p.accent]}",tint)
            Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup()) {
                Accents.forEachIndexed { i,a ->
                    val selected=i==p.accent
                    Box(Modifier.size(49.dp).selectable(selected,role=Role.RadioButton) {
                        vm.settings {it.copy(accent=i)}
                    }.semantics {contentDescription=Hues[i]}.padding(5.dp)
                        .border(2.dp,if(selected) Color.White else Color.Transparent,CircleShape)
                        .padding(5.dp).background(a,CircleShape))
                }
            }
            Toggle("Motion effects",p.motion) { v->vm.settings{it.copy(motion=v)} }
        }
        Tile {
            Eyebrow("Session lengths",tint)
            NumberSetting("Focus",p.focus,180,true) {v->vm.settings{it.copy(focus=v)}}
            NumberSetting("Short break",p.short,60,true) {v->vm.settings{it.copy(short=v)}}
            NumberSetting("Long break",p.long,120,true) {v->vm.settings{it.copy(long=v)}}
            Text("Applies to new sessions. A long break follows every four completed focus sessions.",color=Soft,fontSize=13.sp)
        }
        Tile {
            Eyebrow("Goals  /  sessions",tint)
            NumberSetting("Daily target",p.goal,50) {v->vm.settings{it.copy(goal=v)}}
            NumberSetting("Subject Master",p.milestone,999) {v->vm.settings{it.copy(milestone=v)}}
        }
        Tile {
            Eyebrow("Alerts",tint)
            Toggle("Completion notifications",p.notify) {v->vm.settings{it.copy(notify=v)}}
            Toggle("Revision notifications",p.revisions) {v->vm.settings{it.copy(revisions=v)}}
            Toggle("Alert sound",p.chime) {v->vm.settings{it.copy(chime=v)}}
            Toggle("Vibration",p.vibrate) {v->vm.settings{it.copy(vibrate=v)}}
            Text("Android notification channels and Do Not Disturb can override sound and vibration. The running timer keeps its controls.",color=Soft,fontSize=13.sp)
        }
        Permissions(true)
        Tile {
            Eyebrow("Local data",tint)
            Text("Backups contain your planner, history, awards, next phase and settings in plain JSON. Choose a local folder on this device. Keep the file private.",color=Soft)
            if(!idle) Text("Finish or reset your timer before managing data.",color=tint)
            Action("Export backup",Modifier.fillMaxWidth(),idle) {create.launch("Orbit-${LocalDate.now()}.json")}
            OutlinedButton({picker.launch(arrayOf("application/json","text/plain","application/octet-stream"))},
                Modifier.fillMaxWidth().heightIn(min=50.dp),enabled=idle) {Text("Restore from JSON")}
        }
    }
    pending?.let {uri->
        Confirm("Replace local data?","This will replace all planner items, sessions, awards and preferences. Export your current data first if you need a copy.",
            "Restore",{pending=null}) {vm.loadBackup(uri)}
    }
}
