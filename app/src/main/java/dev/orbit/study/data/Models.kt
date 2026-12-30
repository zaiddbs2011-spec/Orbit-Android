package dev.orbit.study.data

import androidx.room.*
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()
enum class Kind { TASK, CHAPTER, ASSIGNMENT }
enum class Priority { LOW, NORMAL, HIGH }
enum class Phase { FOCUS, SHORT, LONG }
enum class Outcome { COMPLETED, SKIPPED, INTERRUPTED }
enum class Mode { READY, RUNNING, PAUSED, FINISHED }

@Entity
@kotlinx.serialization.Serializable
data class Subject(@PrimaryKey val id: String = newId(), val name: String, val color: Int)

@Entity(indices = [Index("subjectId")], foreignKeys = [
    ForeignKey(entity = Subject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.SET_NULL)
])
@kotlinx.serialization.Serializable
data class Task(
    @PrimaryKey val id: String = newId(), val title: String, val subjectId: String? = null,
    val kind: Kind = Kind.TASK, val priority: Priority = Priority.NORMAL,
    val notes: String = "", val due: String? = null, val done: Boolean = false
)

// Keep snapshots independent of mutable planner records, including deleted subjects.
@Entity(indices = [Index("day"), Index("ended")])
@kotlinx.serialization.Serializable
data class Session(
    @PrimaryKey val id: String, val phase: Phase, val outcome: Outcome,
    val started: Long, val ended: Long, val day: String, val zone: String,
    val duration: Long, val studied: Long,
    val subjectId: String?, val subjectName: String?, val taskId: String?, val taskName: String?,
    val target: Int
)

@DatabaseView("SELECT day, COUNT(*) AS sessions, SUM(studied) AS millis FROM Session WHERE phase='FOCUS' AND outcome='COMPLETED' GROUP BY day")
@kotlinx.serialization.Serializable
data class Daily(val day: String, val sessions: Int, val millis: Long)

@Entity
@kotlinx.serialization.Serializable
data class Unlock(@PrimaryKey val badge: String, val earned: Long)

@Entity(indices = [Index("subjectId"), Index("at")], foreignKeys = [
    ForeignKey(entity = Subject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE)
])
@kotlinx.serialization.Serializable
data class Revision(
    @PrimaryKey(autoGenerate = true) val id: Int = 0, val subjectId: String, val topic: String, val notes: String,
    val at: Long, val done: Boolean = false, val sent: Boolean = false
)

@Entity
@kotlinx.serialization.Serializable
data class ClockState(
    @PrimaryKey val slot: Int = 1, val token: String = newId(), val mode: Mode = Mode.READY,
    val phase: Phase = Phase.FOCUS, val cycle: Int = 0, val start: Long = 0,
    val length: Long = 0, val left: Long = 0, val deadline: Long = 0, val boot: Int = -1,
    val taskId: String? = null, val taskName: String? = null,
    val subjectId: String? = null, val subjectName: String? = null,
    val previous: Phase? = null, val result: Outcome? = null
)

// Durable handoff between a committed Room restore and its DataStore update.
@Entity
data class PendingOptions(@PrimaryKey val id: Int=1, val json: String)
