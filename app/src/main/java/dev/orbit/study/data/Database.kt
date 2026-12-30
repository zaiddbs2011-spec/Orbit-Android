package dev.orbit.study.data

import androidx.room.*
import android.content.Context
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM PendingOptions WHERE id=1") suspend fun handoff(): PendingOptions?
    @Upsert suspend fun stage(row: PendingOptions)
    @Query("DELETE FROM PendingOptions") suspend fun clearHandoff()
    @Query("SELECT * FROM Task WHERE id=:id") suspend fun taskById(id:String):Task?
    @Query("SELECT * FROM Subject WHERE id=:id") suspend fun subjectById(id:String):Subject?
    @Query("SELECT * FROM Subject ORDER BY name COLLATE NOCASE") fun subjects(): Flow<List<Subject>>
    @Query("SELECT * FROM Task ORDER BY done, due IS NULL, due, title COLLATE NOCASE") fun tasks(): Flow<List<Task>>
    @Query("SELECT * FROM Session ORDER BY ended DESC") fun sessions(): Flow<List<Session>>
    @Query("SELECT * FROM Revision ORDER BY done, at") fun revisions(): Flow<List<Revision>>
    @Query("SELECT * FROM Daily ORDER BY day") fun days(): Flow<List<Daily>>
    @Query("SELECT * FROM Unlock") fun unlocks(): Flow<List<Unlock>>
    @Query("SELECT * FROM ClockState WHERE slot=1") fun clock(): Flow<ClockState?>
    @Query("SELECT * FROM ClockState WHERE slot=1") suspend fun current(): ClockState?
    @Query("SELECT * FROM Revision WHERE done=0 AND sent=0 ORDER BY at") suspend fun pending(): List<Revision>
    @Upsert suspend fun save(subject: Subject)
    @Upsert suspend fun save(task: Task)
    @Upsert suspend fun save(revision: Revision)
    @Upsert suspend fun save(state: ClockState)
    @Insert suspend fun record(session: Session)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun unlock(items: List<Unlock>)
    @Delete suspend fun remove(subject: Subject)
    @Delete suspend fun remove(task: Task)
    @Delete suspend fun remove(revision: Revision)
    @Query("DELETE FROM Subject") suspend fun clearSubjects()
    @Query("DELETE FROM Task") suspend fun clearTasks()
    @Query("DELETE FROM Session") suspend fun clearHistory()
    @Query("DELETE FROM ClockState") suspend fun clearClock()
    @Query("DELETE FROM Unlock") suspend fun clearUnlocks()
}

@Database(
    entities = [Subject::class, Task::class, Revision::class, Session::class, Unlock::class, ClockState::class, PendingOptions::class],
    views = [Daily::class], version = 2, exportSchema = true
)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun dao(): StudyDao
    companion object {
        val oneToTwo = object : androidx.room.migration.Migration(1,2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS PendingOptions (id INTEGER NOT NULL, json TEXT NOT NULL, PRIMARY KEY(id))")
            }
        }
        fun open(context: Context) = Room.databaseBuilder(context, StudyDatabase::class.java, "orbit.db")
            .addMigrations(oneToTwo).build()
    }
}

// Only prepare future sessions from live records. Never rewrite a running session or its history.
suspend fun StudyDao.refreshLink(c:ClockState):ClockState {
    if(c.mode==Mode.RUNNING || c.mode==Mode.PAUSED) return c
    val task=c.taskId?.let { taskById(it) }
    val key=if(task!=null) task.subjectId else c.subjectId
    val subject=key?.let { subjectById(it) }
    return c.copy(taskId=task?.id,taskName=task?.title,subjectId=subject?.id,subjectName=subject?.name)
}
