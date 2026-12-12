package de.pawmade.pawgress

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

fun uuid() = UUID.randomUUID().toString()

@Entity
data class Athlete(@PrimaryKey val id: String = uuid(), val name: String)

@Entity
data class Exercise(@PrimaryKey val id: String, val name: String)

@Entity
data class Session(@PrimaryKey val id: String = uuid(), val started: Long = System.currentTimeMillis())

@Entity(
    foreignKeys = [
        ForeignKey(Athlete::class, ["id"], ["athlete"]),
        ForeignKey(Session::class, ["id"], ["session"])
    ],
    indices = [Index("athlete"), Index("session")]
)
data class Workout(
    @PrimaryKey val id: String = uuid(), val athlete: String,
    val session: String, val finished: Long? = null
)

@Entity(
    foreignKeys = [
        ForeignKey(Workout::class, ["id"], ["workout"]),
        ForeignKey(Exercise::class, ["id"], ["exercise"])
    ],
    indices = [Index("workout"), Index("exercise")]
)
data class Movement(@PrimaryKey val id: String = uuid(), val workout: String, val exercise: String)

@Entity(
    foreignKeys = [ForeignKey(Movement::class, ["id"], ["movement"])],
    indices = [Index(value = ["movement", "position"], unique = true)]
)
data class Lift(
    @PrimaryKey val id: String = uuid(), val movement: String, val position: Int,
    val weight: String = "", val reps: String = "",
    val grams: Int? = null, val count: Int? = null,
    val method: String = "weight_reps", val basis: String = "total"
)

fun Lift.validated(): Lift? {
    val kg = weight.replace(',', '.')
    if (!kg.matches(Regex("[0-9]{1,4}([.][0-9]{1,3})?"))) return null
    val g = kg.toBigDecimal().movePointRight(3).intValueExact()
    val n = reps.toIntOrNull() ?: return null
    if (g <= 0 || n <= 0) return null
    return copy(grams = g, count = n)
}

data class Entry(val workout: String, val finished: Long?, val exercise: String, @Embedded val lift: Lift)

@Dao
abstract class Training {
    @Query("SELECT * FROM Athlete ORDER BY rowid")
    abstract fun profiles(): Flow<List<Athlete>>

    @Insert abstract suspend fun add(profile: Athlete)
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun add(exercise: Exercise)
    @Insert abstract suspend fun add(session: Session)
    @Insert abstract suspend fun add(workout: Workout)
    @Insert abstract suspend fun add(movement: Movement)
    @Insert abstract suspend fun add(lift: Lift)

    @Query("""SELECT w.id AS workout, w.finished, e.name AS exercise, l.*
        FROM Workout w JOIN Movement m ON m.workout=w.id
        JOIN Exercise e ON e.id=m.exercise JOIN Lift l ON l.movement=m.id
        WHERE w.athlete=:owner AND (w.finished IS NULL OR l.grams IS NOT NULL)
        ORDER BY w.finished DESC, w.id, l.position""")
    abstract fun entries(owner: String): Flow<List<Entry>>

    @Query("SELECT id FROM Workout WHERE athlete=:owner AND finished IS NULL LIMIT 1")
    abstract suspend fun active(owner: String): String?

    @Transaction
    open suspend fun start(owner: String) {
        if (active(owner) != null) return
        val session = Session()
        val workout = Workout(athlete = owner, session = session.id)
        val exercise = Exercise("bench-press", "Bankdrücken")
        val movement = Movement(workout = workout.id, exercise = exercise.id)
        add(session)
        add(workout)
        add(exercise)
        add(movement)
        add(Lift(movement = movement.id, position = 1))
    }

    @Query("UPDATE Lift SET weight=:weight, reps=:reps WHERE id=:id AND grams IS NULL")
    abstract suspend fun draft(id: String, weight: String, reps: String)

    @Query("""UPDATE Lift SET weight=:weight, reps=:reps, grams=:grams, count=:count
        WHERE id=:id AND grams IS NULL AND movement IN
        (SELECT m.id FROM Movement m JOIN Workout w ON w.id=m.workout
         WHERE w.athlete=:owner AND w.finished IS NULL)""")
    protected abstract suspend fun save(owner: String, id: String, weight: String, reps: String, grams: Int, count: Int): Int

    @Transaction
    open suspend fun confirm(owner: String, input: Lift) {
        val lift = requireNotNull(input.validated())
        if (save(owner, lift.id, lift.weight, lift.reps, lift.grams!!, lift.count!!) == 1) {
            add(Lift(movement = lift.movement, position = lift.position + 1))
        }
    }

    @Query("""UPDATE Workout SET finished=:time WHERE athlete=:owner AND id=:id AND finished IS NULL
        AND EXISTS (SELECT 1 FROM Movement m JOIN Lift l ON m.id=l.movement
        WHERE m.workout=:id AND l.grams IS NOT NULL)""")
    abstract suspend fun finish(owner: String, id: String, time: Long): Int
}

@Database(entities = [Athlete::class, Exercise::class, Session::class, Workout::class, Movement::class, Lift::class], version = 1)
abstract class Gym : RoomDatabase() {
    abstract fun training(): Training
}
