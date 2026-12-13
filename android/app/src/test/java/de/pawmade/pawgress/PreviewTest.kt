package de.pawmade.pawgress

import androidx.compose.material3.Surface
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@org.junit.runner.RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewTest {
    @get:Rule val ui = createComposeRule()

    private fun render(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Room.inMemoryDatabaseBuilder(context, Gym::class.java).build().useDb { db ->
            val owner = Athlete(name = "Alex")
            runBlocking {
                val dao=db.training()
                dao.add(owner)
                dao.add(Athlete(name="Kim"))
                val now=System.currentTimeMillis()
                listOf(81400,81200,81500,81000,80900,80600).forEachIndexed { index, value ->
                    dao.saveWeight(WeighIn(owner=owner.id, timestamp=now-(5-index)*86400000L, grams=value))
                }
            }
            lateinit var view: android.view.View
            ui.setContent { view = androidx.compose.ui.platform.LocalView.current
                PawTheme { Surface(color = ink) { Dashboard(db.training(), owner.id) {} } } }
            fun show(label: String, stage: String) {
                ui.waitUntil(5000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
                val image = ui.runOnIdle {
                    android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
                        .also { view.draw(android.graphics.Canvas(it)) }
                }
                val dir = java.io.File("build/reports/previews").apply { mkdirs() }
                dir.resolve("$name-$stage.png").outputStream().use {
                    image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            show("Hallo, Alex","home")
            ui.onNodeWithText("Trends").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            show("80,6 kg","trends")
            ui.onNodeWithText("Heute").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            ui.onNodeWithText("Ganzkörper").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            show("Training starten (4)","plan")
            ui.onNodeWithText("+ Kim · 2").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            ui.onNodeWithText("Training starten (4)").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            show("Satz bestätigen","live")
        }
    }
    @Test @Config(qualifiers="w1200dp-h800dp-land-mdpi") fun tablet() = render("tablet")
    @Test @Config(qualifiers="w390dp-h844dp-port-mdpi") fun phone() = render("phone")
}
