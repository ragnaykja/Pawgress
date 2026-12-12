package de.pawmade.pawgress

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay

@Composable
internal fun Live(
    dao: Training, owner: String, live: List<Entry>, history: List<Entry>,
    exercises: List<Exercise>, write: Write
) {
    val workout = live.first()
    val id = workout.workout
    val groups = live.groupBy { it.lift.movement }.values.toList()
    val index = groups.indexOfFirst { it.first().lift.movement == workout.focus }.coerceAtLeast(0)
    val selected = groups[index]
    val current = selected.last()
    val draft = current.lift
    val completed = live.filter { it.lift.done }
    var lastTap by remember(id) { mutableLongStateOf(-1000L) }
    var discard by remember(id) { mutableStateOf(false) }
    var finish by remember(id) { mutableStateOf(false) }
    var remove by remember(draft.movement) { mutableStateOf(false) }
    Timers(workout, dao, write)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        groups.forEachIndexed { i, group ->
            val first = group.first()
            FilterChip(i == index, { write { dao.focus(id, first.lift.movement) } },
                { Text("${i+1} · ${first.exercise} (${group.size-1})") })
        }
    }
    Library("+ Übung hinzufügen", exercises, dao, write) { write { dao.append(id, it) } }
    Text(current.exercise, fontSize = 26.sp, fontWeight = FontWeight.Bold)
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
                write { dao.draft(value.id, value.weight, value.reps, value.right, value.warmup, value.note) }
            }) { value ->
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - lastTap > 500) {
                    lastTap = now
                    write { dao.confirm(owner, value) }
                }
            }
        }
    } else Text("Training pausiert", color = lime)
    selected.dropLast(1).forEach { entry ->
        key(entry.lift.id) {
            Result(entry.lift, { value -> write { dao.correct(owner, value) } },
                { write { dao.remove(owner, entry.lift.id) } })
        }
    }
    if (groups.size > 1) Row(Modifier.horizontalScroll(rememberScrollState())) {
        if (index > 0) TextButton({ write { dao.move(id, draft.movement, -1) } }) { Text("← Früher") }
        if (index < groups.lastIndex) TextButton({ write { dao.move(id, draft.movement, 1) } }) { Text("Später →") }
        TextButton({ remove = true }) { Text("Übung entfernen") }
    }
    HorizontalDivider()
    if (completed.isNotEmpty()) {
        OutlinedButton({ finish = true }, Modifier.fillMaxWidth()) { Text("Training abschließen") }
    }
    TextButton({ discard = true }) { Text("Training verwerfen") }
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
                    Text("${completed.size} bestätigte Sätze · ${clock(workout.duration(System.currentTimeMillis()))}")
                    groups.forEach { Text("${it.first().exercise} · ${it.size-1} Sätze") }
                    Text("Nur bestätigte Sätze werden übernommen.", color = muted)
                } else Text(if (remove) "Alle Sätze dieser Übung werden entfernt." else "Alle Sätze dieses Trainings gehen verloren.")
            },
            confirmButton = {
                TextButton({
                    val save = finish
                    val only = if (remove) draft.movement else null
                    write {
                        if (save) dao.finish(owner, id, System.currentTimeMillis()) else dao.discard(owner, id, only)
                        close()
                    }
                }) { Text(if (finish) "Training speichern" else "Entfernen") }
            },
            dismissButton = { TextButton({ close() }) { Text("Zurück") } })
    }
}

@Composable
private fun Timers(row: Entry, dao: Training, write: Write) {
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
        Text(clock(row.duration(now)), Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        TextButton({ write { dao.pause(id, System.currentTimeMillis()) } }) {
            Text(if (row.pausedAt == null) "Pausieren" else "Fortsetzen")
        }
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
            Text(if (lift.warmup) "Warm-up ${lift.position}" else "Satz ${lift.position}", Modifier.weight(1f), color = muted)
            Text(lift.summary(), fontWeight = FontWeight.Bold)
            Text("   ✎", color = lime)
        }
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
    val type = methodOf(initial.method)
    fun set(next: Lift) { value = next; invalid = false; changed(next) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Satz ${initial.position}", Modifier.weight(1f))
        FilterChip(value.warmup, { set(value.copy(warmup = !value.warmup)) }, { Text("Aufwärmen") })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (type.kg != null) OutlinedTextField(value.weight, { set(value.copy(weight = it.take(12))) },
            Modifier.weight(1f), singleLine = true, label = { Text(type.kg) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(value.reps, { set(value.copy(reps = it.take(6))) }, Modifier.weight(1f),
            singleLine = true, label = { Text(type.quantity) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        if (type == Method.SIDE) OutlinedTextField(value.right, { set(value.copy(right = it.take(6))) },
            Modifier.weight(1f), singleLine = true, label = { Text("Rechts") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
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
