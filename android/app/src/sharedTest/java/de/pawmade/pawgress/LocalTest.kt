package de.pawmade.pawgress

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
class LocalTest {
    private fun open() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, Gym::class.java
    ).build()

    @Test fun partnersAndBackup() = runBlocking {
        open().useDb { db ->
            val dao=db.training()
            val alex=Athlete(name="Alex")
            val kim=Athlete(name="Kim")
            dao.add(alex)
            dao.add(kim)
            val a=alex.id
            val b=kim.id
            dao.beginGroup(listOf(a,b), listOf(catalog.first()), 90)
            val x=dao.entries(a).first().single()
            val y=dao.entries(b).first().single()
            assertEquals(x.session,y.session)
            assertNotEquals(x.workout,y.workout)
            dao.confirm(a,x.lift.copy(weight="60",reps="8"))
            val rest=dao.entries(a).first().first().restEnd
            dao.confirm(b,y.lift.copy(weight="35",reps="10"))
            dao.undo(b,y.lift.id,0L)
            assertEquals(rest,dao.entries(a).first().first().restEnd)
            assertEquals(0L,dao.entries(b).first().single().restEnd)
            dao.confirm(b,y.lift.copy(weight="32,5",reps="10"))
            dao.finish(b,y.workout,System.currentTimeMillis())
            assertEquals(a,dao.roster().first().single().athlete)
            val row=catalog.first { it.id=="rowing" }
            dao.append(x.workout,row)
            val draft=dao.entries(a).first().last().lift
            dao.cardioDraft(draft.id,"2000","8","00","142","Test")
            dao.saveWeight(WeighIn(owner=a,timestamp=1000,grams=80000))
            dao.saveRoutine(Routine(owner=a,name="Test",exercises="bench-press,rowing"))
            dao.saveMemo(Memo(a,"bench-press","Test"))
            val snapshot=db.archive().snapshot()
            val copy=Snapshot.read(snapshot.json())
            assertEquals(snapshot,copy)
            assertTrue(runCatching { Snapshot.read(snapshot.copy(version=100).json()) }.isFailure)
            assertTrue(runCatching { Snapshot.read(snapshot.copy(profiles=listOf(alex)).json()) }.isFailure)
            open().useDb { restored ->
                val backup=restored.archive()
                val duplicate=copy.copy(memos=copy.memos+copy.memos)
                assertTrue(runCatching { backup.restore(duplicate) }.isFailure)
                assertTrue(backup.snapshot().profiles.isEmpty())
                backup.restore(copy)
                assertEquals(snapshot,backup.snapshot())
                assertTrue(runCatching { backup.restore(copy) }.isFailure)
                val d=restored.training()
                assertEquals(32500,d.entries(b).first().single().lift.grams)
                assertEquals(0,d.weights(b).first().size)
                val resumed=d.entries(a).first().last()
                assertEquals("2000",resumed.lift.distance)
                d.confirm(a,resumed.lift)
                d.finish(a,x.workout,System.currentTimeMillis())
                val saved=d.entries(a).first()
                assertEquals(2,saved.size)
                assertTrue(saved.last().lift.pace().startsWith("02:00"))
                assertEquals(480L,saved.totalSeconds())
                d.erase(a,x.workout)
                assertTrue(d.entries(a).first().isEmpty())
                assertEquals(1,d.entries(b).first().size)
            }
        }
    }
}
