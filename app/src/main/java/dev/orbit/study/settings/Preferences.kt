package dev.orbit.study.settings

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.*
import dev.orbit.study.data.Phase
import org.json.JSONObject

private val Context.store by preferencesDataStore("preferences")
private val config = stringPreferencesKey("config_v1")

@kotlinx.serialization.Serializable
data class Options(
    val focus: Int = 25, val short: Int = 5, val long: Int = 15, val goal: Int = 4,
    val milestone: Int = 20, val accent: Int = 0, val chime: Boolean = true,
    val vibrate: Boolean = true, val notify: Boolean = true, val revisions: Boolean = true,
    val motion: Boolean = true, val volume: Int = 45
) {
    init {
        require(focus in 1..180 && short in 1..60 && long in 1..120)
        require(goal in 1..50 && milestone in 1..999 && accent in 0..5 && volume in 0..100)
    }
    fun length(phase: Phase): Long = 60_000L * when (phase) {
        Phase.FOCUS -> focus
        Phase.SHORT -> short
        Phase.LONG -> long
    }

    fun json(): JSONObject = JSONObject().put("focus",focus).put("short",short).put("long",long)
        .put("goal",goal).put("milestone",milestone).put("accent",accent).put("chime",chime)
        .put("vibrate",vibrate).put("notify",notify).put("revisions",revisions)
        .put("motion",motion).put("volume",volume)

    companion object {
        fun read(j: JSONObject) = Options(
            j.getInt("focus"),j.getInt("short"),j.getInt("long"),j.getInt("goal"),
            j.getInt("milestone"),j.getInt("accent"),j.getBoolean("chime"),
            j.getBoolean("vibrate"),j.getBoolean("notify"),j.getBoolean("revisions"),
            j.getBoolean("motion"),j.getInt("volume")
        )
    }
}

class Preferences(context: Context) {
    private val store = context.store
    private fun parse(value: String?) = value?.let { Options.read(JSONObject(it)) } ?: Options()
    val changes = store.data.map { parse(it[config]) }
    suspend fun update(change: (Options) -> Options) {
        store.edit { it[config] = change(parse(it[config])).json().toString() }
    }
}
