package de.pawmade.pawgress

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay

@Composable
internal fun Live(
    dao: Training, owner: String, live: List<Entry>, history: List<Entry>,
    write: Write, onSave: (Lift) -> Unit, clearUndo: () -> Unit, onFinish: () -> Unit, addExercise: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val workout = live.first()
    val id = workout.workout
    val groups = live.groupBy { it.lift.movement }.values.toList()
    val index = groups.indexOfFirst { it.first().lift.movement == workout.focus }.coerceAtLeast(0)
    val selected = groups[index]
    val current = selected.last()
    val draft = current.lift
    val completed = live.filter { it.lift.done }
    var discard by remember(id) { mutableStateOf(false) }
    var finish by remember(id) { mutableStateOf(false) }
    var remove by remember(draft.movement) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Timers(workout, dao, write, completed.isNotEmpty()) { finish = true }
        BoxWithConstraints(Modifier.weight(1f)) {
            val dual = maxWidth >= 710.dp
            val exerciseList: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label("ABLAUF  ·  ${completed.size} EINTRÄGE")
                    groups.forEachIndexed { i, group ->
                        val first = group.first()
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                            .background(if (i == index) lime.copy(alpha=.15f) else panel)
                            .clickable { write { dao.focus(id, first.lift.movement) } }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Badge("${i+1}", if (i == index) lime else muted)
                            Text(first.exercise, Modifier.weight(1f).padding(horizontal = 10.dp), fontWeight = FontWeight.Bold)
                            Text(if (first.lift.cardio) "${group.size-1} ×" else if (group.size == 2) "1 Satz" else "${group.size-1} Sätze", color = muted, fontSize = 13.sp)
                        }
                    }
                    OutlinedButton(addExercise, Modifier.fillMaxWidth()) { Text("+ Übung hinzufügen") }
                    TextButton({ discard = true }) { Text("Training verwerfen", color = peach) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (dual) Column(Modifier.weight(.75f).verticalScroll(rememberScrollState())) { exerciseList() }
                Column(Modifier.weight(1.25f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!dual) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groups.forEachIndexed { i, group ->
                            FilterChip(index == i, { write { dao.focus(id, group.first().lift.movement) } },
                                { Text(group.first().exercise) })
                        }
                    }
                    Panel {
                        Label("ÜBUNG ${index+1} VON ${groups.size}")
                        Text(current.exercise, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        if (workout.targets.isNotBlank()) Text(workout.targets,color=violet)
                        if (!draft.cardio) PersonalNote(dao, owner, current.exerciseId, write)
                        val last = history.firstOrNull {
                            it.exerciseId == current.exerciseId && it.lift.method == draft.method &&
                                it.lift.basis == draft.basis && !it.lift.warmup
                        }?.let { first ->
                            history.last { it.workout == first.workout && it.lift.movement == first.lift.movement && !it.lift.warmup }
                        }
                        if (last != null) Text("Zuletzt · ${date(last.finished!!)}\n${last.lift.summary()}", color = muted)
                        if (workout.pausedAt == null) {
                            key(draft.id) {
                                val suggestion = selected.lastOrNull { it.lift.done && !it.lift.warmup }?.lift ?: last?.lift
                                val initial = if (suggestion != null && draft.weight.isEmpty() && draft.reps.isEmpty() &&
                                    draft.right.isEmpty() && draft.note.isEmpty() && !draft.warmup)
                                    draft.copy(weight = suggestion.weight, reps = suggestion.reps, right = suggestion.right)
                                else draft
                                Fields(initial, { value ->
                                    clearUndo()
                                    write {
                                        if (value.cardio) dao.cardioDraft(value.id, value.distance, value.minutes, value.seconds, value.pulse, value.note)
                                        else dao.draft(value.id, value.weight, value.reps, value.right, value.warmup, value.note)
                                    }
                                }) { value -> focusManager.clearFocus(); onSave(value) }
                            }
                        } else Text("Training pausiert", color = lime)
                        selected.dropLast(1).forEach { entry ->
                            key(entry.lift.id) {
                                Result(entry.lift, { value -> write { dao.correct(owner, value) } },
                                    { clearUndo(); write { dao.remove(owner, entry.lift.id) } })
                            }
                        }
                        if (groups.size > 1) Row(Modifier.horizontalScroll(rememberScrollState())) {
                            if (index > 0) TextButton({ write { dao.move(id, draft.movement, -1) } }) { Text("← Vorziehen") }
                            if (index < groups.lastIndex) TextButton({ write { dao.move(id, draft.movement, 1) } }) { Text("Nach hinten →") }
                            TextButton({ remove = true }) { Text("Übung entfernen") }
                        }
                        if (index < groups.lastIndex) OutlinedButton({
                            write { dao.focus(id, groups[index+1].first().lift.movement) }
                        }, Modifier.fillMaxWidth()) { Text("Weiter zu ${groups[index+1].first().exercise} →") }
                    }
                    if (!dual) {
                        OutlinedButton(addExercise, Modifier.fillMaxWidth()) { Text("+ Übung hinzufügen") }
                        TextButton({ discard = true }) { Text("Training verwerfen", color = peach) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
    if (finish || discard || remove) {
        fun close() { finish = false; discard = false; remove = false }
        AlertDialog(onDismissRequest = { close() },
            title = { Text(when {
                finish -> "Training abschließen?"
                remove -> "${current.exercise} entfernen?"
                else -> "Training verwerfen?"
            }) },
            text = {
                if (finish) Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("${completed.size} Einträge · ${clock(completed.totalSeconds(System.currentTimeMillis()))}")
                    groups.forEach { Text("${it.first().exercise} · ${it.size-1} Einträge") }
                    Text("Nur bestätigte Einträge werden übernommen.", color = muted)
                } else Text(if (remove) "Alle Sätze dieser Übung werden entfernt." else "Alle Sätze dieses Trainings gehen verloren.")
            },
            confirmButton = {
                TextButton({
                    val save = finish
                    val only = if (remove) draft.movement else null
                    write {
                        if (save) dao.finish(owner, id, System.currentTimeMillis()) else dao.discard(owner, id, only)
                        clearUndo()
                        if (only == null) onFinish()
                        close()
                    }
                }) { Text(if (finish) "Training speichern" else "Entfernen") }
            },
            dismissButton = { TextButton({ close() }) { Text("Zurück") } })
    }
}

@Composable
private fun Timers(row: Entry, dao: Training, write: Write, canFinish: Boolean, finish: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(row.restEnd) {
        var pending = row.restEnd > System.currentTimeMillis()
        while (true) {
            now = System.currentTimeMillis()
            if (pending && now >= row.restEnd) {
                pending = false
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            delay(500)
        }
    }
    val id = row.workout
    val left = remaining(row.restEnd, now)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(clock(row.duration(now)), Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold)
        TextButton({ write { dao.pause(id, System.currentTimeMillis()) } }) {
            Text(if (row.pausedAt == null) "Pausieren" else "Fortsetzen")
        }
        OutlinedButton(finish, enabled = canFinish) { Text("Beenden") }
    }
    if (left > 0) {
        LinearProgressIndicator(progress = { (left.toFloat() / row.restSeconds.coerceAtLeast(1)).coerceAtMost(1f) },
            modifier = Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Text("Pause ${clock(left)}", color = lime)
            TextButton({ write { dao.rest(id, row.restEnd - 15000) } }) { Text("−15 s") }
            TextButton({ write { dao.rest(id, row.restEnd + 15000) } }) { Text("+15 s") }
            TextButton({ write { dao.rest(id, 0) } }) { Text("Stopp") }
        }
    } else {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Text(if (row.restEnd > 0) "Pause vorbei" else "Satzpause", color = muted)
            listOf(0, 60, 90, 120, 180).forEach { seconds ->
                TextButton({ write { dao.interval(id, seconds) } }) {
                    Text(if (seconds == 0) "Aus" else "${seconds}s", color = if (row.restSeconds == seconds) lime else muted)
                }
            }
        }
    }
}

@Composable
internal fun Result(lift: Lift, edit: (Lift) -> Unit, remove: (() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 8.dp)) {
        Row {
            Text(if (lift.cardio) "Etappe ${lift.position}" else if (lift.warmup) "Warm-up ${lift.position}" else "Satz ${lift.position}", Modifier.weight(1f), color = muted)
            Text(lift.summary(), fontWeight = FontWeight.Bold)
            Text("   ✎", color = lime)
        }
        if (lift.cardio) Text(lift.pace() + if (lift.pulse.isEmpty()) "" else " · ${lift.pulse} bpm", color=lime)
        if (lift.note.isNotBlank()) Text(lift.note, color = muted)
    }
    if (open) Dialog(onDismissRequest = { open = false; deleting = false }) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Panel {
                Fields(lift, {}) { edit(it); open = false }
                if (remove != null) TextButton({
                    if (deleting) { remove(); open = false } else deleting = true
                }) { Text(if (deleting) "Löschen bestätigen" else "Satz löschen") }
                TextButton({ open = false; deleting = false }) { Text("Abbrechen") }
            }
        }
    }
}

@Composable
private fun Fields(initial: Lift, changed: (Lift) -> Unit, save: (Lift) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    var invalid by remember { mutableStateOf(false) }
    if (initial.cardio) return CardioFields(initial, changed, save)
    val type = methodOf(initial.method)
    fun set(next: Lift) { value = next; invalid = false; changed(next) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Satz ${initial.position}", Modifier.weight(1f))
        FilterChip(value.warmup, { set(value.copy(warmup = !value.warmup)) }, { Text("Aufwärmen") })
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val short = maxWidth < 360.dp
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (type.kg != null) OutlinedTextField(value.weight, { set(value.copy(weight = it.take(12))) },
            Modifier.weight(1f), singleLine = true, label = { Text(if (short && type == Method.SIDE) "kg" else type.kg) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(value.reps, { set(value.copy(reps = it.take(6))) }, Modifier.weight(1f),
            singleLine = true, label = { Text(if (short && type.kg != null && type.quantity == "Wiederholungen") "Wdh." else type.quantity) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        if (type == Method.SIDE) OutlinedTextField(value.right, { set(value.copy(right = it.take(6))) },
            Modifier.weight(1f), singleLine = true, label = { Text("Rechts") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    }
    }
    if (type == Method.EXTRA) Text("Ohne Zusatzgewicht 0 kg eingeben.", color = muted)
    var note by remember { mutableStateOf(value.note.isNotEmpty()) }
    if (note) OutlinedTextField(value.note, { set(value.copy(note = it.take(250))) },
        Modifier.fillMaxWidth(), label = { Text("Satznotiz") })
    else TextButton({ note = true }) { Text("+ Notiz") }
    if (invalid) Text("Alle Werte prüfen. Ganze Anzahl ab 1, kg mit höchstens 3 Nachkommastellen.", color = MaterialTheme.colorScheme.error)
    Action(if (initial.done) "Änderung speichern" else "Satz bestätigen") {
        invalid = value.validated() == null
        if (!invalid) save(value)
    }
}
