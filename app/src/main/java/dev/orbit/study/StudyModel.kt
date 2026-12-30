package dev.orbit.study

import androidx.lifecycle.*
import dev.orbit.study.data.*
import dev.orbit.study.timer.*
import dev.orbit.study.planner.revisions
import dev.orbit.study.insights.grant
import dev.orbit.study.settings.Options
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.withLock

data class Planner(val subjects: List<Subject>, val tasks: List<Task>, val revisions: List<Revision>)
data class Metrics(val sessions: List<Session>, val days: List<Daily>, val awards: List<Unlock>)
data class Screen(val plan: Planner, val metrics: Metrics, val timer: ClockState, val prefs: Options)

class StudyModel(application: android.app.Application) : AndroidViewModel(application) {
    val app = application as OrbitApp
    private val dao = app.dao
    val messages = Channel<String>(Channel.BUFFERED)
    private val error = MutableStateFlow<String?>(null)
    val failure = error.asStateFlow()
    private val plan = combine(dao.subjects(), dao.tasks(), dao.revisions(), ::Planner)
    private val metrics = combine(dao.sessions(), dao.days(), dao.unlocks(), ::Metrics)
    val screen = combine(plan, metrics, dao.clock(), app.preferences.changes) { p, m, c, o ->
        Screen(p,m,c ?: ClockState(),o)
    }.catch { error.value = "Could not load local data. Check available storage and reopen the app." }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun perform(job: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try { job() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                android.util.Log.e("Orbit","Local operation failed",e)
                messages.send("Couldn’t save changes. Check your data and available storage.")
            }
        }
    }
    fun settings(change: (Options) -> Options) = perform {
        app.writes.withLock { app.preferences.update(change); dao.grant(app.preferences.changes.first()) }
        app.revisions()
    }

    fun control(command: Command) {
        if(command == Command.START || command == Command.RESUME) {
            runCatching { app.launchFocus(command) }.onFailure {
                messages.trySend("Open the app and check battery restrictions to start the timer.")
            }
        } else perform { app.dispatch(command) }
    }

    fun recover() = perform {
        val c = app.dispatch(Command.CHECK)
        if (c.mode == Mode.RUNNING) app.launchFocus(Command.CHECK)
        app.revisions()
    }

    fun link(task: Task?, subject: Subject?) = perform {
        app.writes.withLock {
            val c = app.dao.current() ?: ClockState()
            if (c.mode == Mode.READY || c.mode == Mode.FINISHED)
                app.dao.save(c.copy(taskId=task?.id,taskName=task?.title,
                    subjectId=subject?.id,subjectName=subject?.name))
        }
    }
}
