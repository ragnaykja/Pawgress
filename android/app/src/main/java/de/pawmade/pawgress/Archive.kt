package de.pawmade.pawgress

import androidx.room.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val format = Json { encodeDefaults = true }

@Serializable
data class Snapshot(
    val version: Int,
    val profiles: List<Athlete>, val exercises: List<Exercise>, val sessions: List<Session>,
    val workouts: List<Workout>, val movements: List<Movement>, val lifts: List<Lift>,
    val measurements: List<WeighIn>, val routines: List<Routine>, val memos: List<Memo>
) {
    fun json() = format.encodeToString(this)

    fun checkData() {
        require(version == 1 && profiles.isNotEmpty())
        fun unique(ids: List<String>) = ids.toSet().also { require(it.size == ids.size && it.none(String::isBlank)) }
        val owners = unique(profiles.map { it.id })
        val exerciseIds = unique(exercises.map { it.id })
        val sessionIds = unique(sessions.map { it.id })
        val workoutIds = unique(workouts.map { it.id })
        val movementIds = unique(movements.map { it.id })
        unique(lifts.map { it.id })
        unique(measurements.map { it.id })
        unique(routines.map { it.id })
        require(profiles.all { it.name.isNotBlank() })
        exercises.forEach { methodOf(it.method) }
        val grouped = movements.groupBy { it.workout }
        val sets = lifts.groupBy { it.movement }
        unique(workouts.filter { it.finished == null }.map { it.athlete })
        workouts.forEach { w ->
            require(w.athlete in owners && w.session in sessionIds && w.restSeconds in 0..3600)
            val group = grouped.getValue(w.id)
            require(w.focus == null || group.any { it.id == w.focus })
            require(w.finished == null || group.any { m -> sets.getValue(m.id).any { it.done } })
        }
        movements.forEach { m ->
            require(m.workout in workoutIds && m.exercise in exerciseIds)
            val rows = sets.getValue(m.id).sortedBy { it.position }
            require(rows.count { !it.done } == 1 && !rows.last().done)
            rows.forEachIndexed { index, l ->
                require(l.position == index + 1 && l.method == rows.first().method)
                require(methodOf(l.method).basis == l.basis)
                if (l.done) require(l.validated() == l)
                else require(l.grams == null && l.count == null)
            }
        }
        require(sets.keys.all { id -> id in movementIds })
        require(measurements.all { it.owner in owners && it.grams in 1..999999 })
        require(routines.all { it.owner in owners && it.pause in 0..3600 &&
            it.exercises.split(",").all { id -> id in exerciseIds || catalog.any { e -> e.id == id } } })
        require(memos.all { it.owner in owners })
    }

    companion object {
        fun read(data: String) = format.decodeFromString<Snapshot>(data).also { it.checkData() }
    }
}

@Dao
abstract class Archive {
    @Query("SELECT * FROM Athlete ORDER BY rowid") protected abstract suspend fun profiles(): List<Athlete>
    @Query("SELECT * FROM Exercise") protected abstract suspend fun exercises(): List<Exercise>
    @Query("SELECT * FROM Session") protected abstract suspend fun sessions(): List<Session>
    @Query("SELECT * FROM Workout") protected abstract suspend fun workouts(): List<Workout>
    @Query("SELECT * FROM Movement") protected abstract suspend fun movements(): List<Movement>
    @Query("SELECT * FROM Lift") protected abstract suspend fun lifts(): List<Lift>
    @Query("SELECT * FROM WeighIn") protected abstract suspend fun weights(): List<WeighIn>
    @Query("SELECT * FROM Routine") protected abstract suspend fun routines(): List<Routine>
    @Query("SELECT * FROM Memo") protected abstract suspend fun memos(): List<Memo>

    @Transaction
    open suspend fun snapshot() = Snapshot(1, profiles(), exercises(), sessions(), workouts(),
        movements(), lifts(), weights(), routines(), memos())

    @Insert protected abstract suspend fun insertProfiles(rows: List<Athlete>)
    @Insert protected abstract suspend fun insertExercises(rows: List<Exercise>)
    @Insert protected abstract suspend fun insertSessions(rows: List<Session>)
    @Insert protected abstract suspend fun insertWorkouts(rows: List<Workout>)
    @Insert protected abstract suspend fun insertMovements(rows: List<Movement>)
    @Insert protected abstract suspend fun insertLifts(rows: List<Lift>)
    @Insert protected abstract suspend fun insertWeights(rows: List<WeighIn>)
    @Insert protected abstract suspend fun insertRoutines(rows: List<Routine>)
    @Insert protected abstract suspend fun insertMemos(rows: List<Memo>)

    @Transaction
    open suspend fun restore(data: Snapshot) {
        require(profiles().isEmpty() && exercises().isEmpty() && sessions().isEmpty())
        data.checkData()
        insertProfiles(data.profiles)
        insertExercises(data.exercises)
        insertSessions(data.sessions)
        insertWorkouts(data.workouts)
        insertMovements(data.movements)
        insertLifts(data.lifts)
        insertWeights(data.measurements)
        insertRoutines(data.routines)
        insertMemos(data.memos)
    }
}
