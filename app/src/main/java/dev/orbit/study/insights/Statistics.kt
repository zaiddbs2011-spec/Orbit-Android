package dev.orbit.study.insights

import dev.orbit.study.data.*
import dev.orbit.study.settings.Options
import java.time.LocalDate
import kotlinx.coroutines.flow.first

data class Badge(val name:String,val detail:String,val progress:Long,val total:Long) {
    val earned get() = progress>=total
}
data class SubjectTime(val key:String?,val name:String,val millis:Long,val count:Int)
data class Summary(
    val subjects:List<SubjectTime>,val badges:List<Badge>,val streak:Int,val bestStreak:Int,
    val byDate:Map<LocalDate,Daily>
) {
    fun total(from:LocalDate,to:LocalDate) = byDate.filterKeys { it in from..to }.values.sumOf { it.millis }
    val bestDay = byDate.maxByOrNull { it.value.millis }
}

fun summarize(history:List<Session>, o:Options, today:LocalDate):Summary {
    val completed = history.filter { it.phase==Phase.FOCUS && it.outcome==Outcome.COMPLETED }
    val subjects = completed.groupBy { it.subjectId }.map { (key,list) ->
        SubjectTime(key,list.maxBy { it.ended }.subjectName ?: "Open focus",list.sumOf { it.studied },list.size)
    }.sortedByDescending { it.millis }
    var reached=false
    val days = completed.groupBy { LocalDate.parse(it.day) }.toSortedMap().mapValues { (date,list) ->
        if (list.sortedBy { it.ended }.withIndex().any { (index,s)-> index+1>=s.target } ||
            (date==today && list.size>=o.goal)) reached=true
        Daily(date.toString(),list.size,list.sumOf { it.studied })
    }
    var best=0
    var latest=0
    var previous:LocalDate?=null
    for(day in days.keys) {
        latest=if(previous?.plusDays(1)==day) latest+1 else 1
        best=maxOf(best,latest)
        previous=day
    }
    val streak=if(previous==today || previous==today.minusDays(1)) latest else 0
    val n=completed.size.toLong()
    val count=subjects.filter { it.key!=null }.maxOfOrNull { it.count } ?: 0
    val badges=listOf(
        Badge("First Step","Finish a focus session",n,1),
        Badge("Getting Serious","Finish five focus sessions",n,5),
        Badge("Deep Worker","Accumulate ten hours of focus · minutes",completed.sumOf { it.studied }/60000,600),
        Badge("Consistency","Study seven days in a row",best.toLong(),7),
        Badge("Goal Achiever","Meet a daily session goal",if(reached) 1 else 0,1),
        Badge("Subject Master","Finish ${o.milestone} sessions for one subject",count.toLong(),o.milestone.toLong())
    )
    return Summary(subjects,badges,streak,best,days)
}

suspend fun StudyDao.grant(o:Options,at:Long=System.currentTimeMillis()) {
    val existing=unlocks().first().map { it.badge }.toSet()
    if(existing.size==6) return
    val earned=summarize(sessions().first(),o,LocalDate.now()).badges
        .filter { it.earned && it.name !in existing }.map { Unlock(it.name,at) }
    if(earned.isNotEmpty()) unlock(earned)
}

fun duration(ms:Long):String {
    val m=ms/60000
    return when {
        m>=60 -> "${m/60}h ${m%60}m"
        ms in 1..59999 -> "${ms/1000}s"
        else -> "${m}m"
    }
}
