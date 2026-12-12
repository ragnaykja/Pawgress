package de.pawmade.pawgress

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.Room
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter

private val lime = Color(0xFFCEFA77)
private val ink = Color(0xFF111613)
private val panel = Color(0xFF202823)
private val muted = Color(0xFFB4C1B9)

class MainActivity : ComponentActivity() {
    private val db by lazy { Room.databaseBuilder(applicationContext, Gym::class.java, "gym.db").build() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getPreferences(MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = lime, onPrimary = ink, background = ink, surface = panel)) {
                var selected by remember { mutableStateOf(preferences.getString("profile", null)) }
                Surface(Modifier.fillMaxSize(), color = ink) {
                    Dashboard(db.training(), selected) {
                        selected = it
                        preferences.edit { putString("profile", it) }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        db.close()
        super.onDestroy()
    }
}

@Composable
private fun Panel(body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(24.dp)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), content = body)
}

@Composable
private fun Label(value: String) {
    Text(value, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, color = lime)
}

@Composable
private fun Action(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().height(56.dp), enabled = enabled, shape = RoundedCornerShape(16.dp)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Dashboard(dao: Training, selected: String?, select: (String) -> Unit) {
    val profiles by remember(dao) { dao.profiles() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val current = profiles.find { it.id == selected } ?: profiles.firstOrNull()
    val write: (suspend () -> Unit) -> Unit = { operation ->
        scope.launch {
            try {
                operation()
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Speichern fehlgeschlagen. Bitte erneut versuchen."
            }
        }
    }
    Column(Modifier.safeDrawingPadding().imePadding().widthIn(max = 1060.dp)
        .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pawgress", fontWeight = FontWeight.Black, fontSize = 32.sp, modifier = Modifier.weight(1f))
            Text("●  Nur auf diesem Gerät", color = muted, fontSize = 13.sp)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (profiles.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                profiles.forEachIndexed { index, p ->
                    FilterChip(p.id == current?.id, { select(p.id); creating = false },
                        { Text("${p.name}  ·  ${index + 1}") }, modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = lime, selectedLabelColor = ink))
                }
                TextButton({ creating = !creating }) { Text(if (creating) "Abbrechen" else "+ Profil") }
            }
        }
        if (creating || current == null) {
            Panel {
                Label("PROFIL ANLEGEN")
                Text("Wer trainiert heute?", fontWeight = FontWeight.Bold, fontSize = 28.sp)
                Text("Jedes Profil hat seine eigene Historie. Auf diesem Gerät können alle zwischen Profilen wechseln.", color = muted)
                OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") })
                Action("Profil anlegen", name.isNotBlank()) {
                    val p = Athlete(name = name.trim())
                    write { dao.add(p); select(p.id); creating = false; name = "" }
                }
            }
        } else key(current.id) {
            val rows by remember(dao, current.id) { dao.entries(current.id) }.collectAsState(null)
            rows?.let { data ->
                val history = data.filter { it.finished != null }
                val live = data.filter { it.finished == null }
                val training: @Composable () -> Unit = {
                    Panel {
                        Label("TRAINING   /   ${current.name.uppercase()} · ${profiles.indexOf(current)+1}")
                        Text("Bankdrücken", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        if (live.isEmpty()) {
                            Text("Langhantel  ·  Gesamtgewicht in kg", color = muted)
                            Action("Training starten") { write { dao.start(current.id) } }
                        } else {
                            val draft = live.last().lift
                            key(draft.id) { Editor(draft, dao, current.id, write) }
                            live.dropLast(1).forEach { Result(it.lift) }
                            if (live.size > 1) {
                                OutlinedButton({ write { dao.finish(current.id, live.first().workout, System.currentTimeMillis()) } },
                                    Modifier.fillMaxWidth().height(52.dp)) { Text("Training abschließen") }
                            }
                        }
                    }
                }
                val log: @Composable () -> Unit = {
                    Panel {
                        Label("HISTORIE   /   ${current.name.uppercase()}")
                        if (history.isEmpty()) Text("Hier erscheinen deine abgeschlossenen Trainings.", color = muted)
                        history.groupBy { it.workout }.values.forEach { entries ->
                            val first = entries.first()
                            val date = Instant.ofEpochMilli(first.finished!!).atZone(ZoneId.systemDefault())
                            Text(date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm")) + "  /  " + first.exercise, color = muted)
                            entries.forEach { Result(it.lift) }
                            HorizontalDivider()
                        }
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth >= 740.dp) Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Box(Modifier.weight(1.2f)) { training() }
                        Box(Modifier.weight(1f)) { log() }
                    } else Column(verticalArrangement = Arrangement.spacedBy(20.dp)) { training(); log() }
                }
            }
        }
    }
}

@Composable
private fun Result(lift: Lift) {
    Row {
        Text("Satz ${lift.position}", Modifier.weight(1f), color = muted)
        Text("${lift.weight} kg  ×  ${lift.count}", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Editor(initial: Lift, dao: Training, owner: String, write: (suspend () -> Unit) -> Unit) {
    var input by remember { mutableStateOf(initial) }
    var invalid by remember { mutableStateOf(false) }
    fun change(value: Lift) {
        input = value
        invalid = false
        write { dao.draft(value.id, value.weight, value.reps) }
    }
    Text("Satz ${input.position}  ·  Gesamtgewicht", color = muted)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(input.weight, { change(input.copy(weight = it.take(12))) }, Modifier.weight(1f),
            singleLine = true, label = { Text("Gewicht (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(input.reps, { change(input.copy(reps = it.take(6))) }, Modifier.weight(1f),
            singleLine = true, label = { Text("Wiederholungen") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    }
    if (invalid) Text("Positives Gewicht mit maximal 3 Nachkommastellen und ganze Wiederholungen ab 1 eingeben.", color = MaterialTheme.colorScheme.error)
    Action("Satz bestätigen") {
        val value = input
        invalid = value.validated() == null
        if (!invalid) write { dao.confirm(owner, value) }
    }
}
