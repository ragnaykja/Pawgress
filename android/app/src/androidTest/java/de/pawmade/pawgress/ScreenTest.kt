package de.pawmade.pawgress

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

class ScreenTest {
    @get:Rule val ui = createComposeRule()

    private fun find(label: String): SemanticsNodeInteraction {
        ui.waitUntil(5000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        return ui.onNodeWithText(label)
    }

    @Test fun profileToHistory() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Room.inMemoryDatabaseBuilder(context, Gym::class.java).build().useDb { db ->
            ui.setContent {
                var selected by remember { mutableStateOf<String?>(null) }
                Dashboard(db.training(), selected) { selected = it }
            }
            find("Name").performTextInput("Alex")
            find("Profil anlegen").performClick()
            find("Training starten").performClick()
            find("Gewicht (kg)").performTextInput("60")
            find("Wiederholungen").performTextInput("8")
            find("Satz bestätigen").performClick()
            find("60 kg  ×  8").assertExists()
            find("Training abschließen").performClick()
            find("Training starten").assertExists()
            find("60 kg  ×  8").assertExists()
            find("+ Profil").performClick()
            find("Name").performTextInput("Kim")
            find("Profil anlegen").performClick()
            find("HISTORIE   /   KIM").assertExists()
            ui.onNodeWithText("60 kg  ×  8").assertDoesNotExist()
        }
    }
}
