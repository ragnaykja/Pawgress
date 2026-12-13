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

    private fun tap(text: String) {
        find(text).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }

    private fun scenario(block: () -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Room.inMemoryDatabaseBuilder(context, Gym::class.java).build().useDb { db ->
            ui.setContent {
                var selected by remember { mutableStateOf<String?>(null) }
                PawTheme { Dashboard(db.training(), selected) { selected = it } }
            }
            find("Name").performTextInput("Alex")
            tap("Profil anlegen")
            find("Hallo, Alex").assertExists()
            block()
        }
    }

    @Test fun startWithoutBenchPress() = scenario {
        tap("Training planen")
        find("Training starten (0)").assertIsNotEnabled()
        find("Übung oder Gerät suchen").performTextInput("Plan")
        tap("Plank")
        tap("Training starten (1)")
        find("Sekunden").performTextInput("35")
        ui.onNodeWithText("Bankdrücken").assertDoesNotExist()
        tap("Satz bestätigen")
        find("35 s").assertExists()
        tap("Pausieren")
        find("Fortsetzen").assertExists()
        tap("Heute")
        tap("Zum Training")
        tap("Fortsetzen")
        tap("35 s")
        tap("Satz löschen")
        tap("Löschen bestätigen")
        ui.waitUntil(5000) { ui.onAllNodesWithText("35 s").fetchSemanticsNodes().isEmpty() }
        find("Beenden").assertIsNotEnabled()
    }

    @Test fun profileToHistory() = scenario {
        tap("Training planen")
        find("Übung oder Gerät suchen").performTextInput("Bank")
        tap("Bankdrücken")
        tap("Training starten (1)")
        find("Gewicht (kg)").performTextInput("60")
        ui.onNode(hasText("Wiederholungen") or hasText("Wdh.")).performTextInput("8")
        tap("Satz bestätigen")
        find("60 kg  ×  8").assertExists()
        tap("Beenden")
        tap("Training speichern")
        tap("Verlauf ansehen")
        find("60 kg  ×  8").assertExists()
        tap("Profile")
        tap("+ Profil")
        find("Name").performTextInput("Kim")
        tap("Profil anlegen")
        find("Hallo, Kim").assertExists()
        tap("Verlauf ansehen")
        find("Noch keine abgeschlossenen Trainings.").assertExists()
    }

    @Test fun cardioAndWeight() = scenario {
        tap("Trends")
        tap("Gewicht eintragen")
        find("Körpergewicht (kg)").performTextInput("82,5")
        tap("Speichern")
        find("82,5 kg").assertExists()
        tap("Heute")
        tap("Rudern")
        tap("Training starten (1)")
        find("Distanz in Metern").performTextInput("2000")
        find("Minuten").performTextInput("8")
        tap("Etappe speichern")
        find("2000 m · 08:00").assertExists()
        tap("Beenden")
        tap("Training speichern")
        find("Hallo, Alex").assertExists()
        tap("Trends")
        tap("Ausdauer")
        find("08:00").assertExists()
    }

    @Test fun pairedSession() = scenario {
        tap("Profile")
        tap("+ Profil")
        find("Name").performTextInput("Kim")
        tap("Profil anlegen")
        find("Hallo, Kim").assertExists()
        tap("Training planen")
        find("Übung oder Gerät suchen").performTextInput("Plan")
        tap("Plank")
        tap("Vorlage speichern")
        find("Name der Vorlage").performTextInput("Testplan")
        tap("Speichern")
        find("Vorlage gespeichert").assertExists()
        tap("+ Alex · 1")
        tap("Training starten (1)")
        tap("Auto-Wechsel")
        find("Sekunden").performTextInput("30")
        tap("Satz bestätigen")
        find("Rückgängig · Kim").assertExists()
        ui.waitUntil(5000) { ui.onAllNodesWithText("30 s").fetchSemanticsNodes().isEmpty() }
        tap("Rückgängig · Kim")
        find("30").assertExists()
        find("Beenden").assertIsNotEnabled()
    }

    @Test fun routineCanBeChanged() = scenario {
        tap("Ganzkörper")
        find("Training starten (4)").assertIsEnabled()
        ui.onAllNodesWithContentDescription("Entfernen")[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        tap("Training starten (3)")
        find("ÜBUNG 1 VON 3").assertExists()
        find("Wiederholungen").assertExists()
    }
}

inline fun Gym.useDb(block: (Gym) -> Unit) {
    try { block(this) } finally { close() }
}
