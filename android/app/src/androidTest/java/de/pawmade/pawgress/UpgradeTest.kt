package de.pawmade.pawgress

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class UpgradeTest {
    @Test fun migrateAndResume() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = "migration-${uuid()}.db"
        val schema = instrumentation.context.assets.open("de.pawmade.pawgress.Gym/1.json")
            .bufferedReader().use { JSONObject(it.readText()) }.getJSONObject("database").getJSONArray("entities")
        fun open() = Room.databaseBuilder(context, Gym::class.java, file).addMigrations(upgradeGym).build()
        try {
            context.openOrCreateDatabase(file, 0, null).use { sql ->
                repeat(schema.length()) { i ->
                    val entity = schema.getJSONObject(i)
                    fun execute(def: JSONObject) {
                        sql.execSQL(def.getString("createSql").replace("${'$'}{TABLE_NAME}", entity.getString("tableName")))
                    }
                    execute(entity)
                    val indices = entity.optJSONArray("indices") ?: return@repeat
                    repeat(indices.length()) { execute(indices.getJSONObject(it)) }
                }
                sql.execSQL("INSERT INTO Athlete VALUES ('a','Test')")
                sql.execSQL("INSERT INTO Session VALUES ('s',1000)")
                sql.execSQL("INSERT INTO Workout VALUES ('w','a','s',NULL)")
                sql.execSQL("INSERT INTO Exercise VALUES ('bench-press','Bankdrücken')")
                sql.execSQL("INSERT INTO Movement VALUES ('m','w','bench-press')")
                sql.execSQL("INSERT INTO Lift VALUES ('l','m',1,'45','8',45000,8,'weight_reps','total')")
                sql.execSQL("INSERT INTO Lift VALUES ('d','m',2,'47,5','',NULL,NULL,'weight_reps','total')")
                sql.version = 1
            }
            val plank = Exercise(uuid(), "Plank", "Rumpf", "time")
            open().useDb { db ->
                val dao = db.training()
                val rows = dao.entries("a").first()
                assertTrue(rows.first().lift.done)
                assertFalse(rows.last().lift.done)
                assertEquals("47,5", rows.last().lift.weight)
                dao.append("w", plank)
                val next = dao.entries("a").first().last().lift
                dao.confirm("a", next.copy(reps = "35"))
                dao.edit(plank.copy(name = "Neu", method = "reps", archived = true))
                dao.move("w", next.movement, -1)
                dao.pause("w", 3000)
                dao.rest("w", 52000)
            }
            open().useDb { db ->
                val dao = db.training()
                val rows = dao.entries("a").first()
                val first = rows.first()
                assertEquals("Plank", first.exercise)
                assertEquals("35 s", first.lift.summary())
                assertEquals(first.lift.movement, first.focus)
                assertEquals(2L, first.duration(5000))
                assertEquals(47L, remaining(first.restEnd, 5000))
                dao.pause("w", 6000)
                dao.correct("a", first.lift.copy(reps = "40"))
                dao.remove("a", "l")
                val updated = dao.entries("a").first()
                assertEquals(1, updated.last().lift.position)
                assertEquals("47,5", updated.last().lift.weight)
                assertEquals(1, dao.finish("a", "w", 10000))
                val saved = dao.entries("a").first().single()
                assertEquals("40 s", saved.lift.summary())
                assertEquals(6L, saved.duration(12000))
            }
        } finally { context.deleteDatabase(file) }
    }
}
