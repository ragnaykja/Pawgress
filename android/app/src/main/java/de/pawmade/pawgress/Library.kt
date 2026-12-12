package de.pawmade.pawgress

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

internal typealias Write = (suspend () -> Unit) -> Unit

@Composable
internal fun Start(dao: Training, owner: String, exercises: List<Exercise>, write: Write) {
    var choice by rememberSaveable { mutableStateOf(catalog.first().id) }
    val first = exercises.find { it.id == choice } ?: catalog.first()
    Text(first.name, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    Text(listOf(first.muscle, first.equipment, methodOf(first.method).title)
        .filter { it.isNotBlank() }.joinToString("  ·  "), color = muted)
    Library("Übung auswählen", exercises, dao, write) { choice = it.id }
    Action("Training starten") { write { dao.start(owner, first) } }
}

@Composable
internal fun Library(
    title: String, exercises: List<Exercise>, dao: Training, write: Write, choose: (Exercise) -> Unit
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Alle") }
    var editing by remember { mutableStateOf<Exercise?>(null) }
    OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text("$title · ${exercises.size}") }
    if (!open) return
    Dialog(onDismissRequest = { open = false }) {
        Panel {
            Label("ÜBUNGSBIBLIOTHEK")
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Übung oder Gerät suchen") })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("Alle") + exercises.map { it.muscle }.distinct().sorted()).forEach { group ->
                    FilterChip(filter == group, { filter = group }, { Text(group) })
                }
            }
            val visible = exercises.filter {
                (filter == "Alle" || it.muscle == filter) &&
                    "${it.name} ${it.equipment} ${it.muscle}".contains(query.trim(), true)
            }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                if (visible.isEmpty()) item { Text("Keine Treffer. Suche oder Filter ändern.") }
                items(visible, key = { it.id }) { exercise ->
                    Row {
                        Column(Modifier.weight(1f).clickable { choose(exercise); open = false }.padding(vertical = 12.dp)) {
                            Text(exercise.name, fontWeight = FontWeight.Bold)
                            Text(listOf(exercise.muscle, exercise.equipment, methodOf(exercise.method).title)
                                .filter { it.isNotBlank() }.joinToString(" · "), fontSize = 13.sp, color = muted)
                        }
                        if (catalog.none { it.id == exercise.id }) {
                            TextButton({ editing = exercise }) { Text("Ändern") }
                        }
                    }
                    HorizontalDivider()
                }
            }
            Row {
                TextButton({ editing = Exercise(uuid(), "", "") }) { Text("+ Eigene Übung") }
                TextButton({ open = false }) { Text("Zurück") }
            }
        }
    }
    editing?.let { original ->
        val fresh = original.name.isEmpty()
        var item by remember(original) { mutableStateOf(original) }
        var archive by remember { mutableStateOf(false) }
        Dialog(onDismissRequest = { editing = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Panel {
                    Label(if (fresh) "EIGENE ÜBUNG" else "ÜBUNG ÄNDERN")
                    OutlinedTextField(item.name, { item = item.copy(name = it.take(60)) }, singleLine = true, label = { Text("Übungsname") })
                    OutlinedTextField(item.muscle, { item = item.copy(muscle = it.take(30)) }, singleLine = true, label = { Text("Muskelgruppe") })
                    OutlinedTextField(item.equipment, { item = item.copy(equipment = it.take(40)) }, singleLine = true, label = { Text("Gerät (optional)") })
                    Text("Erfassung", color = muted)
                    Method.entries.forEach { m ->
                        Row(Modifier.fillMaxWidth().clickable { item = item.copy(method = m.key) }) {
                            RadioButton(m.key == item.method, null)
                            Text(m.title, Modifier.padding(start = 8.dp))
                        }
                    }
                    Action("Speichern", item.name.isNotBlank() && item.muscle.isNotBlank()) {
                        val value = item.copy(name = item.name.trim(), muscle = item.muscle.trim())
                        write {
                            if (fresh) dao.add(value) else dao.edit(value)
                            query = ""; filter = "Alle"; editing = null
                            choose(value); open = false
                        }
                    }
                    if (!fresh) TextButton({
                        if (archive) write {
                            dao.edit(original.copy(archived = true))
                            editing = null; filter = "Alle"
                        } else archive = true
                    }) { Text(if (archive) "Archivierung bestätigen" else "Archivieren") }
                    TextButton({ editing = null }) { Text("Abbrechen") }
                }
            }
        }
    }
}
