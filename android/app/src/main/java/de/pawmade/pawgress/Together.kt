package de.pawmade.pawgress

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay

internal data class Recent(val owner: String, val liftId: String, val end: Long, val session: String)

@Composable
internal fun Roster(profiles: List<Athlete>, group: List<Partner>, owner: String,
                    auto: Boolean, toggle: () -> Unit, switch: (String) -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        group.forEach { p ->
            val idx = profiles.indexOfFirst { it.id == p.athlete }
            val left = remaining(p.restEnd, now)
            val active = p.athlete == owner
            Column(Modifier.widthIn(min = 106.dp, max = 235.dp).clip(RoundedCornerShape(15.dp))
                .background(if (active) lime.copy(alpha=.16f) else panel)
                .clickable { switch(p.athlete) }.padding(horizontal=10.dp, vertical=8.dp)) {
                Text("${profiles.getOrNull(idx)?.name} · ${idx+1}", color = if (active) lime else violet, fontWeight=FontWeight.Bold)
                Text("${p.title} · ${p.position}", maxLines=1, fontSize=13.sp)
                Text(when {
                    p.pausedAt != null -> "Pausiert"
                    left > 0 -> "Pause ${clock(left)}"
                    else -> "Bereit"
                }, fontSize=12.sp, color=muted)
            }
        }
        FilterChip(auto, toggle, { Text("Auto-Wechsel") })
    }
}

@Composable
internal fun PlanTools(dao: Training, owner: String, profiles: List<Athlete>, roster: List<Partner>,
    selected: List<Exercise>, others: List<String>, onGroup: (List<String>) -> Unit,
    pause: Int, onPause: (Int) -> Unit, goals: String, onGoals: (String) -> Unit, write: Write) {
    var dialog by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var saved by remember(selected) { mutableStateOf(false) }
    var newPartner by remember { mutableStateOf(false) }
    if (newPartner) {
        var person by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest={ newPartner=false }, title={ Text("Trainingspartner hinzufügen") },
            text={ Column {
                Text("Erstellt ein eigenes Profil auf diesem Gerät. Alle Profile sind hier zugänglich.", color=muted)
                OutlinedTextField(person,{ person=it.take(30) }, singleLine=true,label={Text("Name")})
            } },
            confirmButton={ TextButton({
                val profile=Athlete(name=person.trim())
                write { dao.add(profile); onGroup(others + profile.id); newPartner=false }
            }, enabled=person.isNotBlank()) { Text("Profil hinzufügen") } },
            dismissButton={TextButton({ newPartner=false }) { Text("Abbrechen") }})
    }
    val friends = profiles.filter { it.id != owner }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(others.isEmpty(), { onGroup(emptyList()) }, { Text("Allein") })
        friends.forEach { p ->
            val busy = roster.any { it.athlete == p.id }
            FilterChip(p.id in others, {
                onGroup(if (p.id in others) others - p.id else others + p.id)
            }, { Text("+ ${p.name} · ${profiles.indexOf(p)+1}" + if (busy) " (aktiv)" else "") }, enabled = !busy)
        }
        TextButton({newPartner=true}) { Text("+ Partner") }
        TextButton({ dialog = true }, enabled = selected.isNotEmpty()) { Text(if (saved) "Vorlage gespeichert" else "Vorlage speichern") }
    }
    if (goals.isNotBlank()) Text(goals, color = muted, maxLines=2)
    if (dialog) Dialog({ dialog = false }) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Panel {
                Heading("Neue Vorlage")
                Text(selected.joinToString(" · ") { it.name }, color=muted)
                OutlinedTextField(name, { name=it.take(45) }, singleLine=true, label={ Text("Name der Vorlage") })
                OutlinedTextField(goals, { onGoals(it.take(350)) }, label={ Text("Ziele und Notizen") },
                    placeholder={ Text("Beinpresse 3 × 8–12, danach Plank 60 s") })
                Text("Satzpause")
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(0,60,90,120,180).forEach { s ->
                        FilterChip(pause == s, { onPause(s) }, { Text("${s}s") })
                    }
                }
                Action("Speichern", name.isNotBlank()) {
                    val item = Routine(owner=owner, name=name.trim(), exercises=selected.joinToString(",") { it.id },
                        targets=goals, pause=pause)
                    write { dao.saveRoutine(item); saved=true; name=""; dialog=false }
                }
                TextButton({ dialog=false }) { Text("Zurück") }
            }
        }
    }
}

@Composable
internal fun PersonalNote(dao: Training, owner: String, exercise: String, write: Write) {
    val memo by remember(owner, exercise) { dao.memo(owner, exercise) }.collectAsState(null)
    var open by remember(owner, exercise) { mutableStateOf(false) }
    TextButton({ open=true }) { Text(if (memo == null) "+ Gerätenotiz" else "Gerätenotiz ansehen") }
    if (open) {
        var note by remember { mutableStateOf(memo?.text.orEmpty()) }
        AlertDialog(onDismissRequest={ open=false }, title={ Text("Persönliche Gerätenotiz") },
            text={ OutlinedTextField(note, { note=it.take(500) }, placeholder={ Text("Sitzhöhe, Griff, Einstellungen …") }) },
            confirmButton={ TextButton({ write { dao.saveMemo(Memo(owner, exercise, note.trim())); open=false } }) { Text("Speichern") } },
            dismissButton={ TextButton({ open=false }) { Text("Abbrechen") } })
    }
}
