package de.pawmade.pawgress

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

@org.junit.runner.RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
class ScreenTest {
    @get:Rule val ui = createComposeRule()

    private fun find(label: String): SemanticsNodeInteraction {
        ui.waitUntil(5000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        return ui.onNodeWithText(label)
    }

    @Test fun addTimedExercise() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Room.inMemoryDatabaseBuilder(context, Gym::class.java).build().useDb { db ->
            ui.setContent { Dashboard(db.training(), null) {} }
            find("Name").performTextInput("Test")
            find("Profil anlegen").performScrollTo().performClick()
            find("Training starten").performScrollTo().performClick()
            find("+ Übung hinzufügen · 24").performScrollTo().performClick()
            find("Übung oder Gerät suchen").performTextInput("Plan")
            find("Plank").performClick()
            find("Sekunden").performScrollTo().performTextInput("35")
            find("Satz bestätigen").performScrollTo().performClick()
            find("35 s").performScrollTo().performClick()
            find("Änderung speichern").assertExists()
            find("Satz löschen").performScrollTo().performClick()
            find("Löschen bestätigen").performScrollTo().performClick()
            ui.waitUntil(5000) { ui.onAllNodesWithText("35 s").fetchSemanticsNodes().isEmpty() }
            find("1 · Bankdrücken (0)").performScrollTo().performClick()
            find("Gewicht (kg)").assertExists()
        }
    }

    @Test fun profileToHistory() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Room.inMemoryDatabaseBuilder(context, Gym::class.java).build().useDb { db ->
            ui.setContent {
                var selected by remember { mutableStateOf<String?>(null) }
                Dashboard(db.training(), selected) { selected = it }
            }
            find("Name").performTextInput("Alex")
            find("Profil anlegen").performScrollTo().performClick()
            find("Training starten").performScrollTo().performClick()
            find("Gewicht (kg)").performTextInput("60")
            find("Wiederholungen").performTextInput("8")
            find("Satz bestätigen").performScrollTo().performClick()
            find("60 kg  ×  8").assertExists()
            find("Training abschließen").performScrollTo().performClick()
            find("Training speichern").performClick()
            find("Training starten").assertExists()
            find("60 kg  ×  8").assertExists()
            find("+ Profil").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            find("Name").performTextInput("Kim")
            find("Profil anlegen").performScrollTo().performClick()
            find("HISTORIE   /   KIM").assertExists()
            ui.onNodeWithText("60 kg  ×  8").assertDoesNotExist()
        }
    }
}

inline fun Gym.useDb(block: (Gym) -> Unit) {
    try { block(this) } finally { close() }
}
