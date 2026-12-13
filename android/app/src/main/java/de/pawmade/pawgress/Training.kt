package de.pawmade.pawgress

import androidx.room.*
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.Flow
import java.util.UUID

fun uuid() = UUID.randomUUID().toString()

@Serializable
@Entity
data class Athlete(@PrimaryKey val id: String = uuid(), val name: String)

@Serializable
@Entity
data class Exercise(@PrimaryKey val id: String, val name: String,
    @ColumnInfo(defaultValue = "'Brust'") val muscle: String = "Brust",
    @ColumnInfo(defaultValue = "'weight_reps'") val method: String = "weight_reps",
    @ColumnInfo(defaultValue = "''") val equipment: String = "",
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false
)

@Serializable
@Entity
data class Session(@PrimaryKey val id: String = uuid(), val started: Long = System.currentTimeMillis())

@Serializable
@Entity(
    foreignKeys = [
        ForeignKey(Athlete::class, ["id"], ["athlete"]),
        ForeignKey(Session::class, ["id"], ["session"])
    ],
    indices = [Index("athlete"), Index("session")]
)
data class Workout(
    @PrimaryKey val id: String = uuid(), val athlete: String,
    val session: String, val finished: Long? = null,
    @ColumnInfo(defaultValue = "''") val targets: String = "",
    val focus: String? = null, val pausedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val pausedMs: Long = 0,
    @ColumnInfo(defaultValue = "0") val restEnd: Long = 0,
    @ColumnInfo(defaultValue = "90") val restSeconds: Int = 90
)

@Serializable
@Entity(
    foreignKeys = [
        ForeignKey(Workout::class, ["id"], ["workout"]),
        ForeignKey(Exercise::class, ["id"], ["exercise"])
    ],
    indices = [Index("workout"), Index("exercise")]
)
data class Movement(@PrimaryKey val id: String = uuid(), val workout: String, val exercise: String,
    @ColumnInfo(defaultValue = "'Bankdrücken'") val title: String = "Bankdrücken",
    @ColumnInfo(defaultValue = "0") val rank: Int = 0
)

@Serializable
@Entity(
    foreignKeys = [ForeignKey(Movement::class, ["id"], ["movement"])],
    indices = [Index(value = ["movement", "position"], unique = true)]
)
data class Lift(
    @PrimaryKey val id: String = uuid(), val movement: String, val position: Int,
    val weight: String = "", val reps: String = "",
    val grams: Int? = null, val count: Int? = null,
    val method: String = "weight_reps", val basis: String = "total",
    @ColumnInfo(defaultValue = "''") val right: String = "",
    @ColumnInfo(defaultValue = "0") val warmup: Boolean = false,
    @ColumnInfo(defaultValue = "0") val done: Boolean = false,
    @ColumnInfo(defaultValue = "''") val note: String = "",
    @ColumnInfo(defaultValue = "''") val distance: String = "",
    @ColumnInfo(defaultValue = "''") val minutes: String = "",
    @ColumnInfo(defaultValue = "''") val seconds: String = "",
    @ColumnInfo(defaultValue = "''") val pulse: String = ""
)

@Serializable
@Entity(foreignKeys = [ForeignKey(Athlete::class, ["id"], ["owner"])], indices = [Index("owner")])
data class WeighIn(@PrimaryKey val id: String = uuid(), val owner: String, val timestamp: Long, val grams: Int)

@Serializable
@Entity(foreignKeys = [ForeignKey(Athlete::class, ["id"], ["owner"])], indices = [Index("owner")])
data class Routine(@PrimaryKey val id: String = uuid(), val owner: String, val name: String,
    val exercises: String, val targets: String = "", val pause: Int = 90)

@Serializable
@Entity(primaryKeys = ["owner","exercise"], foreignKeys = [ForeignKey(Athlete::class, ["id"], ["owner"])])
data class Memo(val owner: String, val exercise: String, val text: String)

data class Partner(val athlete: String, val workout: String, val session: String,
    val restEnd: Long, val pausedAt: Long?, val title: String, val position: Int)

data class Entry(
    val session: String, val workout: String, val finished: Long?, val exercise: String, val exerciseId: String,
    val started: Long, val targets: String, val pausedAt: Long?, val pausedMs: Long, val restEnd: Long,
    val restSeconds: Int, val focus: String?, @Embedded val lift: Lift
) {
    fun duration(now: Long) = ((finished ?: pausedAt ?: now) - started - pausedMs).coerceAtLeast(0) / 1000
}

@Dao
abstract class Training {
    @Query("SELECT * FROM WeighIn WHERE owner=:owner ORDER BY timestamp DESC, rowid DESC")
    abstract fun weights(owner: String): Flow<List<WeighIn>>
    @Upsert abstract suspend fun saveWeight(item: WeighIn)
    @Delete abstract suspend fun deleteWeight(item: WeighIn)
    @Query("SELECT * FROM Routine WHERE owner=:owner ORDER BY name")
    abstract fun routines(owner: String): Flow<List<Routine>>
    @Upsert abstract suspend fun saveRoutine(item: Routine)
    @Delete abstract suspend fun deleteRoutine(item: Routine)
    @Query("SELECT * FROM Memo WHERE owner=:owner AND exercise=:exercise")
    abstract fun memo(owner: String, exercise: String): Flow<Memo?>
    @Upsert abstract suspend fun saveMemo(item: Memo)
    @Update abstract suspend fun rename(profile: Athlete)

    @Query("""SELECT w.athlete,w.id AS workout,w.session,w.restEnd,w.pausedAt,m.title,l.position
        FROM Workout w JOIN Movement m ON m.workout=w.id JOIN Lift l ON l.movement=m.id
        WHERE w.finished IS NULL AND l.done=0 AND m.id=coalesce(w.focus,
        (SELECT id FROM Movement WHERE workout=w.id ORDER BY rank LIMIT 1)) ORDER BY w.rowid""")
    abstract fun roster(): Flow<List<Partner>>

    @Query("SELECT * FROM Athlete ORDER BY rowid")
    abstract fun profiles(): Flow<List<Athlete>>

    @Insert abstract suspend fun add(profile: Athlete)
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun add(exercise: Exercise)
    @Insert abstract suspend fun add(session: Session)
    @Insert abstract suspend fun add(workout: Workout)
    @Insert abstract suspend fun add(movement: Movement)
    @Insert abstract suspend fun add(lift: Lift)

    @Query("SELECT * FROM Exercise WHERE archived=0 ORDER BY name")
    abstract fun exercises(): Flow<List<Exercise>>

    @Update abstract suspend fun edit(exercise: Exercise)

    @Query("""SELECT w.session, w.id AS workout, w.finished, m.title AS exercise, m.exercise AS exerciseId,
        s.started, w.targets, w.pausedAt, w.pausedMs, w.restEnd, w.restSeconds, w.focus, l.*
        FROM Workout w JOIN Session s ON w.session=s.id JOIN Movement m ON m.workout=w.id
        JOIN Lift l ON l.movement=m.id
        WHERE w.athlete=:owner AND (w.finished IS NULL OR l.done=1)
        ORDER BY w.finished DESC, w.id, m.rank, l.position""")
    abstract fun entries(owner: String): Flow<List<Entry>>

    @Query("SELECT id FROM Workout WHERE athlete=:owner AND finished IS NULL LIMIT 1")
    abstract suspend fun active(owner: String): String?

    @Query("SELECT * FROM Movement WHERE workout=:id ORDER BY rank")
    protected abstract suspend fun movements(id: String): List<Movement>

    @Update protected abstract suspend fun update(movement: Movement)
    @Update protected abstract suspend fun update(lift: Lift)
    @Query("SELECT * FROM Lift WHERE movement=:id ORDER BY position")
    protected abstract suspend fun lifts(id: String): List<Lift>

    @Query("UPDATE Workout SET focus=:movement WHERE id=:id AND finished IS NULL")
    abstract suspend fun focus(id: String, movement: String)

    suspend fun start(owner: String, first: Exercise) = begin(owner, listOf(first))

    @Transaction
    open suspend fun begin(owner: String, exercises: List<Exercise>) {
        require(exercises.isNotEmpty())
        if (active(owner) != null) return
        beginGroup(listOf(owner), exercises, 90)
    }

    @Transaction
    open suspend fun beginGroup(owners: List<String>, exercises: List<Exercise>, pause: Int, goals: String = "") {
        require(owners.isNotEmpty() && owners.distinct().size == owners.size && exercises.isNotEmpty())
        require(owners.none { active(it) != null } && pause in 0..3600)
        val session = Session()
        add(session)
        owners.forEach { owner ->
            val workout = Workout(athlete = owner, session = session.id, restSeconds = pause, targets = if (owner == owners.first()) goals else "")
            add(workout)
            exercises.forEach { append(workout.id, it) }
            focus(workout.id, movements(workout.id).first().id)
        }
    }

    @Transaction
    open suspend fun append(id: String, exercise: Exercise) {
        val existing = movements(id)
        val same = existing.find { it.exercise == exercise.id }
        if (same != null) return focus(id, same.id)
        add(exercise)
        val movement = Movement(workout = id, exercise = exercise.id, title = exercise.name,
            rank = (existing.lastOrNull()?.rank ?: -1) + 1)
        add(movement)
        add(Lift(movement = movement.id, position = 1, method = exercise.method,
            basis = methodOf(exercise.method).basis))
        focus(id, movement.id)
    }

    @Transaction
    open suspend fun move(id: String, movement: String, step: Int) {
        val list = movements(id)
        val index = list.indexOfFirst { it.id == movement }
        if (index < 0) return
        val other = list.getOrNull(index + step) ?: return
        update(list[index].copy(rank = other.rank))
        update(other.copy(rank = list[index].rank))
    }

    @Query("""UPDATE Lift SET distance=:distance,minutes=:minutes,seconds=:seconds,pulse=:pulse,note=:note
        WHERE id=:id AND done=0""")
    abstract suspend fun cardioDraft(id: String, distance: String, minutes: String, seconds: String, pulse: String, note: String)

    @Query("""UPDATE Lift SET weight=:weight, reps=:reps, `right`=:side, warmup=:warm, note=:note
        WHERE id=:id AND done=0""")
    abstract suspend fun draft(id: String, weight: String, reps: String, side: String = "",
        warm: Boolean = false, note: String = "")

    @Query("""SELECT l.* FROM Lift l JOIN Movement m ON m.id=l.movement
        JOIN Workout w ON w.id=m.workout WHERE l.id=:id AND w.athlete=:owner""")
    protected abstract suspend fun owned(owner: String, id: String): Lift?

    @Query("""UPDATE Workout SET restEnd=CASE WHEN restSeconds=0 THEN 0 ELSE :now+restSeconds*1000 END
        WHERE id=(SELECT workout FROM Movement WHERE id=:movement)""")
    protected abstract suspend fun resetRest(movement: String, now: Long)

    @Transaction
    open suspend fun confirm(owner: String, input: Lift) {
        val stored = owned(owner, input.id) ?: return
        if (stored.done || stored.movement != input.movement || stored.method != input.method) return
        val id = active(owner) ?: return
        if (movements(id).none { it.id == stored.movement }) return
        val lift = requireNotNull(input.copy(position = stored.position).validated())
        update(lift)
        add(Lift(movement = lift.movement, position = lift.position + 1,
            method = lift.method, basis = lift.basis))
        if (!lift.cardio) resetRest(lift.movement, System.currentTimeMillis())
    }

    @Transaction
    open suspend fun undo(owner: String, id: String, previousRest: Long) {
        val old = owned(owner, id) ?: return
        val workout = active(owner) ?: return
        if (!old.done || movements(workout).none { it.id == old.movement }) return
        val draft = lifts(old.movement).last()
        if (draft.position != old.position + 1 || draft.done) return
        if (draft.copy(id = "", movement = "", position = 1, method = "weight_reps", basis = "total") !=
            Lift(id = "", movement = "", position = 1)) return
        delete(draft)
        update(old.copy(done = false, grams = null, count = null))
        focus(workout, old.movement)
        rest(workout, previousRest)
    }

    @Transaction
    open suspend fun correct(owner: String, input: Lift) {
        val old = owned(owner, input.id) ?: return
        if (!old.done) return
        update(requireNotNull(old.copy(weight = input.weight, reps = input.reps, right = input.right,
            note = input.note, warmup = input.warmup, minutes = input.minutes, seconds = input.seconds,
            distance = input.distance, pulse = input.pulse).validated()))
    }

    @Delete protected abstract suspend fun delete(lift: Lift)
    @Delete protected abstract suspend fun delete(movement: Movement)
    @Query("DELETE FROM Workout WHERE id=:id AND athlete=:owner AND finished IS NOT NULL")
    protected abstract suspend fun eraseFinished(owner: String, id: String)
    @Query("SELECT * FROM Workout WHERE athlete=:owner AND id=:id AND finished IS NOT NULL")
    protected abstract suspend fun completed(owner: String, id: String): Workout?
    @Transaction
    open suspend fun erase(owner: String, id: String) {
        val workout = completed(owner, id) ?: return
        movements(id).forEach { m ->
            lifts(m.id).forEach { delete(it) }
            delete(m)
        }
        eraseFinished(owner, id)
        clean(workout.session)
    }

    @Query("DELETE FROM Workout WHERE id=:id AND finished IS NULL")
    protected abstract suspend fun deleteWorkout(id: String)
    @Query("SELECT session FROM Workout WHERE id=:id")
    protected abstract suspend fun session(id: String): String
    @Query("DELETE FROM Session WHERE id=:id AND NOT EXISTS (SELECT 1 FROM Workout WHERE session=:id)")
    protected abstract suspend fun clean(id: String)

    @Transaction
    open suspend fun remove(owner: String, liftId: String) {
        val old = owned(owner, liftId) ?: return
        if (!old.done || movements(active(owner) ?: return).none { it.id == old.movement }) return
        delete(old)
        lifts(old.movement).forEachIndexed { index, lift ->
            if (lift.position != index + 1) update(lift.copy(position = index + 1))
        }
    }

    @Transaction
    open suspend fun discard(owner: String, id: String, only: String? = null) {
        if (active(owner) != id) return
        val list = movements(id)
        list.filter { only == null || it.id == only }.forEach { m ->
            lifts(m.id).forEach { delete(it) }
            delete(m)
        }
        val remaining = movements(id)
        if (remaining.isEmpty()) {
            val parent = session(id)
            deleteWorkout(id)
            clean(parent)
        } else focus(id, remaining.first().id)
    }

    @Query("UPDATE Workout SET restEnd=:end WHERE id=:id AND finished IS NULL")
    abstract suspend fun rest(id: String, end: Long)

    @Query("UPDATE Workout SET restSeconds=:seconds WHERE id=:id AND finished IS NULL")
    abstract suspend fun interval(id: String, seconds: Int)

    @Query("""UPDATE Workout SET pausedMs=pausedMs+coalesce(max(0,:now-pausedAt),0),
        pausedAt=CASE WHEN pausedAt IS NULL THEN :now ELSE NULL END WHERE id=:id AND finished IS NULL""")
    abstract suspend fun pause(id: String, now: Long)

    @Query("""UPDATE Workout SET finished=:time, restEnd=0,
        pausedMs=pausedMs+coalesce(max(0,:time-pausedAt),0), pausedAt=NULL
        WHERE athlete=:owner AND id=:id AND finished IS NULL
        AND EXISTS (SELECT 1 FROM Movement m JOIN Lift l ON m.id=l.movement
        WHERE m.workout=:id AND l.done=1)""")
    abstract suspend fun finish(owner: String, id: String, time: Long): Int
}

@Database(entities = [Athlete::class, Exercise::class, Session::class, Workout::class, Movement::class, Lift::class,
    WeighIn::class, Routine::class, Memo::class], version = 4,
    autoMigrations = [AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)])
abstract class Gym : RoomDatabase() {
    abstract fun training(): Training
    abstract fun archive(): Archive
}

val upgradeGym = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        fun columns(table: String, vararg definitions: String) {
            definitions.forEach { db.execSQL("ALTER TABLE $table ADD COLUMN $it") }
        }
        columns("Exercise", "muscle TEXT NOT NULL DEFAULT 'Brust'", "method TEXT NOT NULL DEFAULT 'weight_reps'",
            "equipment TEXT NOT NULL DEFAULT ''", "archived INTEGER NOT NULL DEFAULT 0")
        columns("Movement", "title TEXT NOT NULL DEFAULT 'Bankdrücken'", "rank INTEGER NOT NULL DEFAULT 0")
        columns("Workout", "focus TEXT", "pausedAt INTEGER", "pausedMs INTEGER NOT NULL DEFAULT 0",
            "restEnd INTEGER NOT NULL DEFAULT 0", "restSeconds INTEGER NOT NULL DEFAULT 90")
        columns("Lift", "`right` TEXT NOT NULL DEFAULT ''", "note TEXT NOT NULL DEFAULT ''",
            "warmup INTEGER NOT NULL DEFAULT 0", "done INTEGER NOT NULL DEFAULT 0")
        db.execSQL("UPDATE Lift SET done=1 WHERE grams IS NOT NULL")
        db.execSQL("UPDATE Movement SET title=(SELECT name FROM Exercise WHERE id=Movement.exercise)")
    }
}
