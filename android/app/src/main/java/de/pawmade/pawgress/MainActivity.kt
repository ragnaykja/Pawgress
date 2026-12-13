package de.pawmade.pawgress

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.Room
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter

internal val lime = Color(0xFFC5F86E)
internal val ink = Color(0xFF101116)
internal val panel = Color(0xFF1C1E26)
internal val muted = Color(0xFFAFB2C2)

class MainActivity : ComponentActivity() {
    private val db by lazy { Room.databaseBuilder(applicationContext, Gym::class.java, "gym.db").addMigrations(upgradeGym).build() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = getPreferences(MODE_PRIVATE)
        setContent {
            PawTheme {
                var selected by remember { mutableStateOf(preferences.getString("profile", null)) }
                Surface(Modifier.fillMaxSize(), color = ink) {
                    Dashboard(db.training(), selected, db.archive()) {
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
internal fun Panel(body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(24.dp)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = body)
}

@Composable
internal fun Label(value: String) {
    Text(value, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, color = lime)
}

@Composable
internal fun Action(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().height(56.dp), enabled = enabled, shape = RoundedCornerShape(16.dp)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Dashboard(dao: Training, selected: String?, archive: Archive? = null, select: (String) -> Unit) {
    val loaded by remember(dao) { dao.profiles() }.collectAsState(null)
    val profiles = loaded ?: return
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
    val library by remember(dao) { dao.exercises() }.collectAsState(null)
    val exercises = remember(library) { catalog + library.orEmpty().filter { item -> catalog.none { it.id == item.id } } }
    var page by rememberSaveable { mutableStateOf(Page.Home) }
    var picks by rememberSaveable(current?.id) { mutableStateOf(listOf<String>()) }
    val rosterState by remember(dao) { dao.roster() }.collectAsState(null)
    val roster = rosterState.orEmpty()
    val context = LocalContext.current
    var reminders by remember { mutableStateOf(context.wantsReminders()) }
    if (archive != null && rosterState != null) Reminders(roster,reminders)
    var others by rememberSaveable(current?.id) { mutableStateOf(listOf<String>()) }
    var pause by rememberSaveable(current?.id) { mutableIntStateOf(90) }
    var goals by rememberSaveable(current?.id) { mutableStateOf("") }
    var auto by rememberSaveable { mutableStateOf(false) }
    var recent by remember { mutableStateOf<Recent?>(null) }
    var lastTap by remember { mutableLongStateOf(-1000L) }
    val entries by key(current?.id) { remember(dao) { dao.entries(current?.id.orEmpty()) }.collectAsState(null) }
    val plans by key(current?.id) { remember(dao) { dao.routines(current?.id.orEmpty()) }.collectAsState(emptyList()) }
    val weights by key(current?.id) { remember(dao) { dao.weights(current?.id.orEmpty()) }.collectAsState(emptyList()) }
    val rows = entries ?: return
    val live = rows.filter { it.finished == null }
    val group = roster.filter { it.session == live.firstOrNull()?.session }
    val history = rows.filter { it.finished != null }
    val destination = if (page == Page.Plan && live.isNotEmpty()) Page.Live else page
    LaunchedEffect(live.firstOrNull()?.workout, page) {
        if (page == Page.Plan && live.isNotEmpty()) { picks = emptyList(); page = Page.Live }
        if (page == Page.Live && live.isEmpty()) page = Page.Home
        if (live.isNotEmpty()) others = emptyList()
    }
    fun navigate(target: Page) {
        creating = false
        page = if (target == Page.Live && live.isEmpty()) Page.Plan else target
    }
    BackHandler(current != null && (creating || page != Page.Home)) {
        if (creating) creating = false else navigate(Page.Home)
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        val typing = WindowInsets.ime.getBottom(LocalDensity.current)>0
        val wide = maxWidth >= 800.dp
        val showNav = current != null && !creating
        val tabs = listOf(Page.Home, Page.Live, Page.Exercises, Page.Progress, Page.History, Page.Profiles)
        val nav: @Composable () -> Unit = {
            tabs.forEach { tab ->
                val active = tab == destination || (tab == Page.Live && destination == Page.Plan)
                val color = if (active) lime else muted
                Column(Modifier.width(if (wide) 88.dp else maxWidth / tabs.size)
                    .clip(RoundedCornerShape(16.dp)).clickable { navigate(tab) }.padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.background(if (active) lime.copy(alpha = .14f) else Color.Transparent,
                        RoundedCornerShape(16.dp)).padding(horizontal = 15.dp, vertical = 5.dp)) {
                        Icon(when (tab) {
                            Page.Home -> Icons.Default.Home
                            Page.Live -> Icons.Default.PlayArrow
                            Page.Progress -> Icons.Default.Star
                            Page.History -> Icons.Default.DateRange
                            Page.Profiles -> Icons.Default.Person
                            else -> Icons.Default.List
                        }, null, tint = color)
                    }
                    Text(tab.label, fontSize = 11.sp, color = color, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxSize()) {
            if (wide && showNav) Column(Modifier.fillMaxHeight().background(panel).verticalScroll(rememberScrollState()).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.paw), null, Modifier.size(78.dp))
                nav()
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.weight(1f).fillMaxWidth().wrapContentWidth().widthIn(max = 1250.dp)
                    .padding(horizontal = if (wide) 30.dp else 16.dp)) {
                    if (!typing) Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!wide || !showNav) Image(painterResource(R.drawable.paw), null, Modifier.size(46.dp))
                        Text("Pawgress", fontWeight = FontWeight.Black, fontSize = 23.sp, letterSpacing = (-1).sp,
                            modifier = Modifier.weight(1f).clickable { navigate(Page.Home) })
                        if (current != null) Row(Modifier.clip(RoundedCornerShape(24.dp)).background(panel)
                            .clickable { navigate(Page.Profiles) }.padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Badge(current.name.take(1).uppercase(), violet)
                            Text("${current.name} · ${profiles.indexOf(current)+1}", Modifier.widthIn(max = 116.dp).padding(horizontal = 8.dp),
                                maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                            Icon(Icons.Default.ArrowDropDown, "Profil wechseln")
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (current == null || creating) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(20.dp))
                            Panel {
                                Label("PROFIL ANLEGEN")
                                Heading("Wer trainiert heute?")
                                Text("Jedes Profil hat seine eigene Historie. Auf diesem Gerät können alle zwischen Profilen wechseln.", color = muted)
                                OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") })
                                Action("Profil anlegen", name.isNotBlank()) {
                                    val p = Athlete(name = name.trim())
                                    write { dao.add(p); select(p.id); creating = false; name = ""; page = Page.Home }
                                }
                                if (current == null && archive != null) BackupControls(archive, true)
                                if (current != null) TextButton({ creating = false }) { Text("Abbrechen") }
                            }
                        }
                    } else key(current.id, destination) {
                        val owner = current.id
                        if (!typing && live.isNotEmpty() && destination !in listOf(Page.Live, Page.Home)) {
                            Action("Zum laufenden Training") { navigate(Page.Live) }
                        }
                        when (destination) {
                            Page.Home -> Home(current.name, live, history, this@BoxWithConstraints.maxWidth >= 920.dp,
                                ::navigate, plans, weights, { routine -> write { dao.deleteRoutine(routine) } }) { ids, template ->
                                picks = ids.filter { id -> exercises.any { it.id == id } }
                                error = if (picks.size != ids.size) "Archivierte Übungen ausgelassen. Bitte Auswahl ergänzen." else null
                                others = emptyList()
                                pause = template?.pause ?: 90
                                goals = template?.targets.orEmpty()
                                navigate(Page.Plan)
                            }
                            Page.Plan, Page.Exercises -> Picker(exercises, dao, write, picks, destination == Page.Plan,
                                live, { picks = it }, { navigate(if (live.isEmpty()) Page.Home else Page.Live) },
                                tools = { chosen ->
                                    if (live.isEmpty()) PlanTools(dao, owner, profiles, roster, chosen, others, { others=it },
                                        pause, { pause=it }, goals, { goals=it }, write)
                                }) { items ->
                                write {
                                    if (live.isEmpty()) dao.beginGroup(listOf(owner) + others, items, pause, goals)
                                    else items.forEach { dao.append(live.first().workout, it) }
                                    page = if (live.isEmpty()) Page.Plan else Page.Live
                                    picks = emptyList()
                                    pause = 90
                                    goals = ""
                                }
                            }
                            Page.Progress -> Progress(owner, history, weights, dao, write)
                            Page.Live -> if (live.isNotEmpty()) {
                                if (group.size > 1) Roster(profiles, group, owner, auto, { auto = !auto }) {
                                    select(it)
                                }
                                val previous = recent
                                if (previous != null && previous.session == live.first().session &&
                                    group.any { it.athlete == previous.owner }) {
                                    val person = profiles.firstOrNull { it.id == previous.owner }
                                    TextButton({ write {
                                        dao.undo(previous.owner, previous.liftId, previous.end)
                                        recent = null
                                        select(previous.owner)
                                    } }) { Text("Rückgängig · ${person?.name}") }
                                }
                                Live(dao, owner, live, history, write, onSave = { value ->
                                    val tap = android.os.SystemClock.elapsedRealtime()
                                    if (tap - lastTap > 500) {
                                        lastTap = tap
                                        val w = live.first()
                                        write {
                                            dao.confirm(owner, value)
                                            recent = Recent(owner, value.id, w.restEnd, w.session)
                                            if (auto && page == Page.Live) group
                                                .filter { it.athlete != owner && it.pausedAt == null }
                                                .minByOrNull { it.restEnd }?.let { select(it.athlete) }
                                        }
                                    }
                                }, clearUndo = { if (recent?.owner == owner) recent = null },
                                    onFinish = {
                                        recent = null
                                        val partner = group.firstOrNull { it.athlete != owner }
                                        if (partner != null) { select(partner.athlete); page=Page.Live }
                                        else page=Page.Home
                                    }) { navigate(Page.Exercises) }
                            }
                            Page.History -> History(history, owner, dao, write)
                            Page.Profiles -> Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Heading("Profile")
                                profiles.forEachIndexed { index, p ->
                                    Button({ select(p.id); navigate(Page.Home) }, Modifier.fillMaxWidth().heightIn(min = 60.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = if (p == current) lime else panel,
                                            contentColor = if (p == current) ink else Color.White)) {
                                        Text("${p.name} · ${index+1}")
                                    }
                                }
                                OutlinedButton({ creating = true }, Modifier.fillMaxWidth()) { Text("+ Profil") }
                                Rename(current, dao, write)
                                ReminderSwitch(reminders) { reminders=it }
                                Text("Die Daten liegen nur auf diesem Gerät.", color = muted)
                                if (archive != null) BackupControls(archive, false)
                                ExportCsv(history, weights)
                            }
                        }
                    }
                }
                if (!wide && showNav && !typing) Row(Modifier.fillMaxWidth().background(panel)) { nav() }
            }
        }
    }
}

internal enum class Page(val label: String) {
    Home("Heute"), Plan("Planen"), Live("Training"), Exercises("Übungen"), Progress("Trends"), History("Verlauf"), Profiles("Profile")
}

@Composable
internal fun PawTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = lime, onPrimary = ink, background = ink, surface = panel,
        secondary = violet, onSurface = Color(0xFFF6F6FA), onSurfaceVariant = muted, outline = Color(0xFF555765),
        secondaryContainer = violet, onSecondaryContainer = ink), content = content)
}

internal fun date(time: Long): String = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm"))
