package de.pawmade.pawgress

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class GymTest {
    @Test fun trainingOffline() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = "test-${uuid()}.db"
        fun open() = Room.databaseBuilder(context, Gym::class.java, file).build()
        val alex = Athlete(name = "Alex")
        val other = Athlete(name = "Alex")
        val owner = alex.id
        val history = open()
        try {
            val dao = history.training()
            dao.add(alex)
            dao.add(other)
            dao.start(owner)
            dao.start(owner)
            val row = dao.entries(owner).first().single()
            assertEquals(0, dao.finish(owner, row.workout, 1))
            dao.draft(row.lift.id, "32,5", "10")
            history.close()
            open().useDb { db ->
                val second = db.training()
                val draft = second.entries(owner).first().single().lift
                assertNull(draft.grams)
                assertEquals("32,5", draft.weight)
                second.confirm(other.id, draft)
                assertNull(second.entries(owner).first().single().lift.grams)
                // Force the insert of the next draft to fail after the update.
                db.openHelper.writableDatabase.execSQL("""
                    CREATE TRIGGER reject_insert BEFORE INSERT ON Lift
                    BEGIN SELECT RAISE(ABORT, 'test'); END
                """)
                assertTrue(runCatching { second.confirm(owner, draft) }.isFailure)
                assertNull(second.entries(owner).first().single().lift.grams)
                db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_insert")
                repeat(2) { second.confirm(owner, draft) }
            }
            open().useDb { db ->
                val third = db.training()
                val rows = third.entries(owner).first()
                assertEquals(2, rows.size)
                assertEquals(32500, rows.first().lift.grams)
                assertNull(rows.last().lift.grams)
                assertEquals(row.workout, third.active(owner))
                assertEquals(1, third.finish(owner, row.workout, 2))
                third.start(other.id)
                val entry = third.entries(other.id).first().single()
                third.confirm(other.id, entry.lift.copy(weight = "60", reps = "8"))
                assertEquals(1, third.finish(other.id, entry.workout, 3))
                assertEquals(60000, third.entries(other.id).first().single().lift.grams)
                assertEquals(32500, third.entries(owner).first().single().lift.grams)
            }
        } finally {
            if (history.isOpen) history.close()
            context.deleteDatabase(file)
        }
    }
}

inline fun Gym.useDb(block: (Gym) -> Unit) {
    try { block(this) } finally { close() }
}
