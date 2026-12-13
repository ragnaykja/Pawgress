package de.pawmade.pawgress

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.time.*
import java.time.format.DateTimeFormatter

internal fun List<Entry>.totalSeconds(now: Long = 0): Long =
    maxOf(firstOrNull()?.duration(now) ?: 0L, sumOf { if (it.lift.cardio) it.lift.elapsedSeconds else 0L })

@Composable
internal fun CardioFields(initial: Lift, changed: (Lift) -> Unit, save: (Lift) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    var invalid by remember { mutableStateOf(false) }
    fun set(next: Lift) { value=next; invalid=false; changed(next) }
    val numeric = KeyboardOptions(keyboardType=KeyboardType.Number)
    Label("AUSDAUER · ETAPPE ${initial.position}")
    OutlinedTextField(value.distance, { set(value.copy(distance=it.take(7))) }, Modifier.fillMaxWidth(),
        singleLine=true, label={ Text("Distanz in Metern") }, keyboardOptions=numeric)
    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(value.minutes, { set(value.copy(minutes=it.take(4))) }, Modifier.weight(1f),
            singleLine=true, label={ Text("Minuten") }, keyboardOptions=numeric)
        OutlinedTextField(value.seconds, { set(value.copy(seconds=it.take(2))) }, Modifier.weight(1f),
            singleLine=true, label={ Text("Sekunden") }, keyboardOptions=numeric)
    }
    if (value.validated() != null) Text(value.pace(), color=lime, fontWeight=FontWeight.Bold)
    OutlinedTextField(value.pulse, { set(value.copy(pulse=it.take(3))) }, Modifier.fillMaxWidth(),
        singleLine=true, label={ Text("Ø Puls in bpm (optional)") }, keyboardOptions=numeric)
    OutlinedTextField(value.note, { set(value.copy(note=it.take(250))) }, Modifier.fillMaxWidth(), label={ Text("Notiz") })
    if (invalid) Text("Distanz und Zeit müssen positiv sein. Sekunden von 0 bis 59, Puls optional.", color=peach)
    Action(if (initial.done) "Änderung speichern" else "Etappe speichern") {
        invalid=value.validated() == null
        if (!invalid) save(value)
    }
}

internal fun Long.localDay(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
internal fun List<WeighIn>.daily() = groupBy { it.timestamp.localDay() }.toSortedMap()
    .mapValues { (_, rows) -> rows.maxBy { it.timestamp }.grams }
internal fun Map<LocalDate,Int>.mean(end: LocalDate, days: Long) =
    filterKeys { it in end.minusDays(days-1)..end }.values.let {
        if (it.isEmpty()) "–" else "%.1f kg · %d Messtage".format(java.util.Locale.GERMANY,it.average()/1000, it.size)
    }
internal fun kg(g: Long) = java.math.BigDecimal.valueOf(g,3).stripTrailingZeros().toPlainString().replace('.', ',') + " kg"

@Composable
private fun Chart(values: List<Double>, color: Color) {
    if (values.size < 2) return
    Canvas(Modifier.fillMaxWidth().height(100.dp).padding(6.dp)) {
        val low = values.min()
        val spread = values.max()-low
        val points = values.mapIndexed { i, n ->
            Offset(size.width*i/values.lastIndex, if (spread==0.0) size.height/2 else size.height*(1-(n-low)/spread).toFloat())
        }
        repeat(3) { i -> drawLine(muted.copy(alpha=.2f), Offset(0f,size.height*i/2), Offset(size.width,size.height*i/2)) }
        points.zipWithNext { a,b -> drawLine(color,a,b,3.dp.toPx()) }
        points.forEach { drawCircle(color,4.dp.toPx(),it) }
    }
}

@Composable
internal fun Progress(owner: String, history: List<Entry>, weights: List<WeighIn>, dao: Training, write: Write) {
    val days = remember(weights) { weights.daily() }
    val today = LocalDate.now()
    var edit by remember { mutableStateOf<WeighIn?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    val work = history.filterNot { it.lift.warmup }
    val series = work.filterNot { it.lift.cardio }.groupBy { it.exerciseId to it.lift.method }.values.toList()
    val cardio = work.filter { it.lift.cardio }.groupBy { it.exerciseId to it.lift.distance.toInt() }.values.toList()
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement=Arrangement.spacedBy(14.dp),
        contentPadding=PaddingValues(vertical=14.dp)) {
        item { Heading("Fortschritt") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("Gewicht","Kraft","Ausdauer").forEachIndexed { index, label ->
                    FilterChip(tab==index, { tab=index }, { Text(label) })
                }
            }
        }
        when (tab) {
            0 -> {
                item {
                    Panel {
                        Label("KÖRPERGEWICHT")
                        val values = days.values.toList()
                        Heading(values.lastOrNull()?.let { kg(it.toLong()) } ?: "Noch kein Messwert")
                        if (values.size > 1) {
                            val diff = values.last() - values.first()
                            Text((if (diff>0) "+" else "")+kg(diff.toLong())+" seit "+days.keys.first().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),color=muted)
                            Chart(values.takeLast(30).map { it/1000.0 },violet)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                Text(kg(values.takeLast(30).first().toLong()),color=muted)
                                Text("${minOf(values.size,30)} Messtage",color=muted)
                                Text(kg(values.last().toLong()),color=muted)
                            }
                        }
                        Text("Ø 7 Tage     ${days.mean(today,7)}")
                        Text("Ø 30 Tage   ${days.mean(today,30)}")
                        Action("Gewicht eintragen") { edit=WeighIn(owner=owner,timestamp=System.currentTimeMillis(),grams=0) }
                    }
                }
                items(weights, key={it.id}) { w ->
                    Row(Modifier.fillMaxWidth().clickable { edit=w }.padding(12.dp)) {
                        Text(date(w.timestamp),Modifier.weight(1f), color=muted)
                        Text(kg(w.grams.toLong())+"   ✎", fontWeight=FontWeight.Bold)
                    }
                }
            }
            1 -> {
                if (series.isEmpty()) item { Text("Nach deinem ersten abgeschlossenen Arbeitssatz siehst du hier deine Rekorde.", color=muted) }
                items(series) { rows ->
                    val type = methodOf(rows.first().lift.method)
                    fun metric(l: Lift) = when(type) {
                        Method.SUPPORT -> -l.grams!!.toDouble()/1000
                        else -> l.grams?.let { it/1000.0 } ?: l.count!!.toDouble()
                    }
                    val best = rows.maxWith(compareBy<Entry> { metric(it.lift) }.thenBy { it.lift.count!! + (it.lift.right.toIntOrNull() ?: 0) })
                    val perSession = rows.groupBy { it.workout }.values.map { group -> group.maxOf { metric(it.lift) } }.reversed()
                    Panel {
                        Label(rows.first().exercise.uppercase())
                        Text(type.title, color=muted)
                        Heading(best.lift.summary())
                        Text(when(type) {
                            Method.SUPPORT -> "Geringste Unterstützung"
                            Method.TIME -> "Längste Dauer"
                            Method.REPS -> "Meiste Wiederholungen"
                            Method.CARRY -> "Größte Last"
                            else -> "Höchstes Gewicht"
                        } + " · " + date(best.finished!!),color=muted)
                        if (type != Method.SUPPORT && perSession.size > 1) {
                            Chart(perSession.takeLast(16),lime)
                            val unit = when (type) { Method.TIME -> "s"; Method.REPS -> "Wdh."; else -> "kg" }
                            Text("Bestwerte der letzten ${minOf(16,perSession.size)} Trainings · ${perSession.takeLast(16).first()} → ${perSession.last()} $unit",color=muted)
                        }
                        val volumes = rows.groupBy { it.workout }.values.map { group -> group.sumOf { it.lift.volumeGrams() ?: 0L } }
                        if (volumes.max() > 0) Text("Volumenrekord pro Training  ·  ${kg(volumes.max())}")
                        Text("${rows.size} Arbeitssätze in ${perSession.size} Trainings")
                    }
                }
            }
            2 -> {
                if (cardio.isEmpty()) item { Text("Wähle Joggen, Rudern oder Radfahren im Trainingsplan. Hier erscheinen Bestzeiten über gleiche Distanzen.", color=muted) }
                items(cardio) { rows ->
                    val best = rows.minBy { it.lift.elapsedSeconds }
                    Panel {
                        Label("${best.exercise.uppercase()} · ${best.lift.distance} M")
                        Heading(clock(best.lift.elapsedSeconds))
                        Text("Bestzeit · ${date(best.finished!!)}")
                        Text(best.lift.pace(), color=lime)
                        Chart(rows.reversed().takeLast(16).map { it.lift.elapsedSeconds.toDouble() },peach)
                        Text("${rows.size} Etappen · zuletzt ${clock(rows.first().lift.elapsedSeconds)}",color=muted)
                    }
                }
            }
        }
    }
    edit?.let { item ->
        val context = LocalContext.current
        var raw by remember { mutableStateOf(if(item.grams==0) "" else kg(item.grams.toLong()).removeSuffix(" kg")) }
        var whenAt by remember { mutableLongStateOf(item.timestamp) }
        var remove by remember { mutableStateOf(false) }
        Dialog({ edit=null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Panel {
                    Heading("Gewicht")
                    TextButton({
                        val day=whenAt.localDay()
                        DatePickerDialog(context, { _,y,m,d ->
                            val time=Instant.ofEpochMilli(whenAt).atZone(ZoneId.systemDefault()).toLocalTime()
                            whenAt=LocalDate.of(y,m+1,d).atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }, day.year,day.monthValue-1,day.dayOfMonth).apply { datePicker.maxDate=System.currentTimeMillis() }.show()
                    }) { Text(date(whenAt)+" · Datum ändern") }
                    OutlinedTextField(raw, { raw=it.take(7) }, label={Text("Körpergewicht (kg)")},
                        singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
                    val grams = raw.replace(',','.').takeIf { it.matches(Regex("[0-9]{1,3}([.][0-9]{1,3})?")) }
                        ?.toBigDecimal()?.movePointRight(3)?.toInt() ?: 0
                    Action("Speichern",grams>0) { write { dao.saveWeight(item.copy(grams=grams,timestamp=whenAt)); edit=null } }
                    if (item.grams>0) TextButton({ if (remove) write { dao.deleteWeight(item); edit=null } else remove=true }) {
                        Text(if(remove) "Wirklich löschen" else "Messung löschen", color=peach)
                    }
                    TextButton({edit=null}) { Text("Abbrechen") }
                }
            }
        }
    }
}
