package de.pawmade.pawgress

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

internal typealias Write = (suspend () -> Unit) -> Unit

@Composable
internal fun Picker(exercises: List<Exercise>, dao: Training, write: Write, picks: List<String>,
    planning: Boolean, live: List<Entry>, set: (List<String>) -> Unit, close: () -> Unit,
    tools: @Composable (List<Exercise>) -> Unit, start: (List<Exercise>) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Alle") }
    var editing by remember { mutableStateOf<Exercise?>(null) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)>0
    val focusManager = LocalFocusManager.current
    val chosen = picks.mapNotNull { id -> exercises.find { it.id == id } }
    val used = live.map { it.exerciseId }.toSet()
    val adding = live.isNotEmpty()
    val groups = (listOf("Alle") + exercises.map { it.muscle }.distinct().sorted())
    val visible = exercises.filter {
        (filter == "Alle" || it.muscle == filter) &&
            "${it.name} ${it.equipment} ${it.muscle}".contains(query.trim(), true)
    }.sortedBy { it.name }
    fun swap(index: Int, step: Int) {
        val next = picks.toMutableList()
        next.add(index+step, next.removeAt(index))
        set(next)
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Icon(Icons.Default.KeyboardArrowLeft, "Zurück") }
            Text(if (planning) "Training planen" else "Übungen", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            TextButton({ editing = Exercise(uuid(), "", "") }) { Text("+ Eigene") }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(16.dp),
            label = { Text("Übung oder Gerät suchen") })
        if (!keyboard) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.forEach { group -> FilterChip(filter == group, { filter = group }, { Text(group) }) }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val dual = maxWidth >= 710.dp
            val order: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Label("AUSWAHL  ·  ${chosen.size}")
                    if (chosen.isEmpty()) Text("Tippe auf die Übungen, mit denen du trainieren möchtest.", color = muted)
                    chosen.forEachIndexed { i, exercise ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Badge("${i+1}", lime)
                            Text(exercise.name, Modifier.weight(1f).padding(horizontal = 8.dp))
                            if (i > 0) IconButton({ swap(i,-1) }) { Icon(Icons.Default.KeyboardArrowUp,"Nach oben") }
                            if (i < chosen.lastIndex) IconButton({ swap(i,1) }) { Icon(Icons.Default.KeyboardArrowDown,"Nach unten") }
                            IconButton({ set(picks - exercise.id) }) { Icon(Icons.Default.Close,"Entfernen") }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!dual && !keyboard && chosen.isNotEmpty()) item { Panel { order() } }
                    if (visible.isEmpty()) item { Text("Keine Treffer. Suche oder Filter ändern.") }
                    items(visible, key = { it.id }) { exercise ->
                        val index = picks.indexOf(exercise.id)
                        val included = exercise.id in used
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (index >= 0) lime.copy(alpha=.14f) else panel)
                            .clickable(enabled = !included) {
                                focusManager.clearFocus()
                                set(if (index < 0) picks + exercise.id else picks - exercise.id)
                            }.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Badge(if (included) "✓" else if (index >= 0) "${index+1}" else "+", if (index >= 0) lime else violet)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(exercise.name, fontWeight = FontWeight.Bold)
                                Text(if (included) "Bereits im Training" else listOf(exercise.muscle, exercise.equipment, methodOf(exercise.method).title)
                                    .filter { it.isNotBlank() }.joinToString(" · "), fontSize = 13.sp, color = muted)
                            }
                            if (catalog.none { it.id == exercise.id }) {
                                IconButton({ editing = exercise }) { Icon(Icons.Default.Edit, "Ändern") }
                            }
                        }
                    }
                }
                if (dual) Column(Modifier.weight(.85f).verticalScroll(rememberScrollState())) { Panel { order() } }
            }
        }
        tools(chosen)
        Action(if (adding) "Zum Training hinzufügen (${chosen.size})" else "Training starten (${chosen.size})", chosen.isNotEmpty()) {
            start(chosen)
        }
        Spacer(Modifier.height(4.dp))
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
                            if (fresh) set(picks + value.id)
                        }
                    }
                    if (!fresh) TextButton({
                        if (archive) write {
                            dao.edit(original.copy(archived = true))
                            editing = null; filter = "Alle"; set(picks - original.id)
                        } else archive = true
                    }) { Text(if (archive) "Archivierung bestätigen" else "Archivieren") }
                    TextButton({ editing = null }) { Text("Abbrechen") }
                }
            }
        }
    }
}
