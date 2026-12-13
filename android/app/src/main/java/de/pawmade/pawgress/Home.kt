package de.pawmade.pawgress

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val violet = Color(0xFFB7A7FF)
internal val peach = Color(0xFFFFAD87)
private val sky = Color(0xFF87D8FF)

@Composable
internal fun Heading(text: String) {
    Text(text, fontSize = 29.sp, lineHeight = 34.sp, letterSpacing = (-1).sp, fontWeight = FontWeight.ExtraBold)
}

@Composable
internal fun Badge(text: String, color: Color) {
    Box(Modifier.size(32.dp).background(color.copy(alpha = .16f), CircleShape), contentAlignment = Alignment.Center) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun Dumbbell(modifier: Modifier) {
    Canvas(modifier) {
        val scale = minOf(size.width / 245f, size.height / 190f)
        translate(center.x, center.y) {
            scale(scale, scale, Offset.Zero) {
                repeat(7) { drawCircle(ink.copy(alpha = .10f), 69f + it * 13, Offset.Zero, style = Stroke(1.3f)) }
                rotate(-32f, Offset.Zero) {
                    fun plate(x: Float, radius: Float, depth: Int) {
                        for (i in 0..depth) {
                            val cx = x + i
                            val edge = if (i == depth) Brush.linearGradient(
                                listOf(Color(0xFF56596B), ink, Color(0xFF30313F)),
                                Offset(cx-20, -radius), Offset(cx+20, radius))
                            else Brush.verticalGradient(listOf(ink, Color(0xFF64677B), ink, Color(0xFF333442), ink), -radius, radius)
                            drawOval(edge, Offset(cx-radius*.49f,-radius), Size(radius*.98f, radius*2))
                        }
                        drawOval(Color.White.copy(alpha=.22f), Offset(x+depth-radius*.49f,-radius),
                            Size(radius*.98f,radius*2), style = Stroke(1.3f))
                    }
                    plate(-113f, 35f, 16)
                    plate(-96f, 48f, 19)
                    plate(-75f, 55f, 18)
                    val steel = Brush.verticalGradient(listOf(ink, Color.White, muted, ink, muted), -10f, 10f)
                    drawRect(steel, Offset(-58f,-10f), Size(116f,20f))
                    for (x in -43..43 step 4) drawLine(ink.copy(alpha=.45f), Offset(x.toFloat(),-8f), Offset(x+4f,8f), 1.6f)
                    plate(43f, 55f, 18)
                    plate(64f, 48f, 19)
                    plate(86f, 35f, 16)
                    drawOval(lime, Offset(93f,-20f), Size(18f,40f), style = Stroke(2.4f))
                    plate(101f, 11f, 8)
                }
            }
        }
    }
}

@Composable
private fun Feature(live: List<Entry>, onClick: () -> Unit) {
    val active = live.isNotEmpty()
    val focus = live.firstOrNull { it.lift.movement == it.focus } ?: live.firstOrNull()
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
        .background(Brush.linearGradient(listOf(Color(0xFFDAFF9E), Color(0xFFA9E850))))) {
        val compact = maxWidth < 430.dp
        Dumbbell(Modifier.align(Alignment.CenterEnd).fillMaxWidth(if (compact) .40f else .46f).height(212.dp))
        Column(Modifier.fillMaxWidth(if (compact) .68f else .61f).padding(if (compact) 18.dp else 21.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (!active) "KRAFT & AUSDAUER" else if (focus?.pausedAt != null) "PAUSIERT" else "TRAINING LÄUFT",
                color = ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
            Text(focus?.exercise ?: "Freies Training", color = ink, fontSize = if (compact) 25.sp else 32.sp,
                lineHeight = 35.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (active) "${live.count { it.lift.done }} Einträge erfasst" else "Wähle deine Übungen selbst.",
                color = ink, fontSize = 14.sp, lineHeight = 18.sp)
            Button(onClick, Modifier.heightIn(min = 50.dp), contentPadding = PaddingValues(horizontal = 15.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = Color.White)) {
                Icon(Icons.Default.PlayArrow, null)
                Text(if (active) "Zum Training" else "Training planen", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun Home(name: String, live: List<Entry>, history: List<Entry>, wide: Boolean,
                  navigate: (Page) -> Unit, plans: List<Routine>, weights: List<WeighIn>,
                  delete: (Routine) -> Unit, plan: (List<String>, Routine?) -> Unit) {
    val today = LocalDate.now()
    val monday = today.minusDays(today.dayOfWeek.value - 1L)
    val sessions = history.groupBy { it.workout }.values
    fun day(row: Entry) = Instant.ofEpochMilli(row.finished!!).atZone(ZoneId.systemDefault()).toLocalDate()
    val week = sessions.filter { day(it.first()) in monday..today }
    val first = sessions.firstOrNull()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column {
            Text(today.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)), color = muted)
            Heading("Hallo, $name")
        }
        val feature: @Composable () -> Unit = {
            Feature(live) { navigate(Page.Live) }
        }
        val stats: @Composable () -> Unit = {
            Panel {
                Text("Deine Woche", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("Mo","Di","Mi","Do","Fr","Sa","So").forEachIndexed { index, label ->
                        val date = monday.plusDays(index.toLong())
                        val done = week.any { day(it.first()) == date }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, fontSize = 12.sp, color = muted)
                            Box(Modifier.size(30.dp).background(if (done) lime else ink, CircleShape)
                                .border(1.dp, if (date == today) lime else Color.Transparent, CircleShape),
                                contentAlignment = Alignment.Center) {
                                if (done) Icon(Icons.Default.Check, "Training", tint = ink, modifier = Modifier.size(18.dp))
                                else Text(date.dayOfMonth.toString(), fontSize = 12.sp)
                            }
                        }
                    }
                }
                HorizontalDivider(color = muted.copy(alpha = .18f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("Trainings" to week.size, "Sätze" to week.sumOf { group -> group.count { !it.lift.cardio } },
                        "Minuten" to week.sumOf { it.totalSeconds() } / 60).forEach { (label, n) ->
                        Column {
                            Text(n.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(label, color = muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        if (wide) Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.weight(1.22f)) { feature() }
            Box(Modifier.weight(1f)) { stats() }
        } else { feature(); stats() }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedButton({ navigate(Page.Progress) }) {
                Text(weights.firstOrNull()?.let { kg(it.grams.toLong()) + " · Trends" } ?: "Gewicht & Trends")
            }
            if (live.isEmpty()) {
                listOf("run" to "Joggen","rowing" to "Rudern","cycling" to "Radfahren").forEach { (id,title) ->
                    OutlinedButton({ plan(listOf(id),null) }) { Text(title) }
                }
            }
        }
        if (live.isEmpty()) {
            if (plans.isNotEmpty()) {
                Text("Meine Vorlagen",fontSize=20.sp,fontWeight=FontWeight.Bold)
                plans.forEach { item ->
                    key(item.id) {
                        var confirm by remember { mutableStateOf(false) }
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(panel)
                            .clickable { plan(item.exercises.split(","),item) }.padding(16.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontWeight=FontWeight.Bold)
                                Text("${item.exercises.split(",").size} Übungen · ${item.pause} s Pause",color=muted)
                                if (item.targets.isNotBlank()) Text(item.targets,color=muted)
                            }
                            IconButton({ confirm=true }) { Icon(Icons.Default.Delete,"Vorlage löschen",tint=muted) }
                        }
                        if (confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Vorlage löschen?")},
                            text={Text("Gespeicherte Trainings bleiben erhalten.")},
                            confirmButton={TextButton({delete(item);confirm=false}) {Text("Löschen")}},
                            dismissButton={TextButton({confirm=false}) {Text("Zurück")}})
                    }
                }
            }
            Text("Schnellstart", fontWeight = FontWeight.Bold, fontSize = 21.sp)
            val ideas = listOf(
                Triple("Ganzkörper", listOf("squat","pushup","row","plank"), violet),
                Triple("Oberkörper", listOf("lat","chest","press","curl"), peach),
                Triple("Beine & Po", listOf("leg-press","hip","leg-curl","leg-extension"), sky)
            )
            @Composable fun Idea(i: Int) {
                val (title, ids, accent) = ideas[i]
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(panel)
                    .clickable { plan(ids, null) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Badge("0${i+1}", accent)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(title, fontWeight = FontWeight.Bold)
                        Text("${ids.size} Übungen", color = muted, fontSize = 13.sp)
                    }
                    Icon(Icons.Default.KeyboardArrowRight, null, tint = accent)
                }
            }
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ideas.indices.forEach { Box(Modifier.weight(1f)) { Idea(it) } }
            } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { ideas.indices.forEach { Idea(it) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Letztes Training", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            TextButton({ navigate(Page.History) }) { Text("Verlauf ansehen") }
        }
        Panel {
            if (first == null) Text("Dein erstes abgeschlossenes Training erscheint hier.", color = muted)
            else {
                Text(date(first.first().finished!!) + "  ·  ${first.size} Einträge", color = muted)
                Text(first.map { it.exercise }.distinct().joinToString("  ·  "), fontWeight = FontWeight.Bold)
                if (live.isEmpty()) TextButton({ plan(first.map { it.exerciseId }.distinct(), null) }) {
                    Text("Übungen übernehmen")
                }
            }
        }
    }
}

@Composable
internal fun History(history: List<Entry>, owner: String, dao: Training, write: Write) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
        item { Heading("Trainingsverlauf") }
        if (history.isEmpty()) item { Text("Noch keine abgeschlossenen Trainings.", color = muted) }
        items(history.groupBy { it.workout }.values.toList(), key = { it.first().workout }) { entries ->
            Panel {
                val first = entries.first()
                Label(date(first.finished!!) + "  ·  " + clock(entries.totalSeconds()))
                var deleting by remember { mutableStateOf(false) }
                TextButton({ deleting=true }) { Text("Training löschen", color=peach) }
                if (deleting) AlertDialog(onDismissRequest={deleting=false},title={Text("Training löschen?")},
                    text={Text("Alle Einträge dieser Einheit werden aus deinem Profil entfernt.")},
                    confirmButton={TextButton({ write { dao.erase(owner,first.workout) }; deleting=false }) {Text("Löschen")}},
                    dismissButton={TextButton({deleting=false}) {Text("Zurück")}})
                entries.groupBy { it.lift.movement }.values.forEach { group ->
                    Text(group.first().exercise, fontWeight = FontWeight.Bold)
                    group.forEach { entry ->
                        key(entry.lift.id) { Result(entry.lift, { value -> write { dao.correct(owner, value) } }) }
                    }
                }
            }
        }
    }
}
