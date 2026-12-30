package dev.orbit.study

import android.app.Application
import dev.orbit.study.data.StudyDatabase
import dev.orbit.study.settings.Preferences
import kotlinx.coroutines.sync.Mutex

class OrbitApp : Application() {
    val db by lazy { StudyDatabase.open(this) }
    val dao get() = db.dao()
    val preferences by lazy { Preferences(this) }
    val writes = Mutex()
}
