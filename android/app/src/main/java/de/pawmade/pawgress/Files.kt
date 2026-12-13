package de.pawmade.pawgress

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.time.LocalDate

@Composable
internal fun Rename(profile: Athlete, dao: Training, write: Write) {
    var open by remember { mutableStateOf(false) }
    TextButton({open=true}) { Text("Aktives Profil umbenennen") }
    if (open) {
        var name by remember { mutableStateOf(profile.name) }
        AlertDialog(onDismissRequest={open=false},title={Text("Profilname")},
            text={OutlinedTextField(name,{name=it.take(30)},singleLine=true)},
            confirmButton={TextButton({write { dao.rename(profile.copy(name=name.trim()));open=false }},
                enabled=name.isNotBlank()){Text("Speichern")}},
            dismissButton={TextButton({open=false}){Text("Zurück")}})
    }
}

private const val LIMIT = 32 * 1024 * 1024

@Composable
private fun SaveFile(label: String, mime: String, file: String, build: suspend () -> String) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    val launcher=rememberLauncherForActivityResult(CreateDocument(mime)) { uri: Uri? ->
        if (uri != null) scope.launch {
            status="Export läuft …"
            try {
                withContext(Dispatchers.IO) {
                    val bytes=build().toByteArray()
                    require(bytes.size <= LIMIT)
                    requireNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
                    requireNotNull(context.contentResolver.openInputStream(uri)).use {
                        check(it.readBytes().contentEquals(bytes))
                    }
                }
                status="Datei gespeichert und geprüft."
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status="Export nicht bestätigt. Bitte Speicherort und freien Platz prüfen." }
        }
    }
    OutlinedButton({launcher.launch(file)}, Modifier.fillMaxWidth()) { Text(label) }
    if (status.isNotEmpty()) Text(status,color=muted)
}

@Composable
internal fun BackupControls(archive: Archive, empty: Boolean) {
    if (!empty) {
        Panel {
            Label("DATENSICHERUNG")
            Text("Die JSON-Datei enthält alle Profile, Körperwerte, Notizen und laufenden Trainings im Klartext. Wähle einen geschützten Speicherort. Import nur in eine leere Installation.")
            SaveFile("Alle Profile sichern", "application/json", "Pawgress-${LocalDate.now()}.json") {
                val data=archive.snapshot()
                data.checkData()
                data.json()
            }
        }
        return
    }
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var preview by remember { mutableStateOf<Snapshot?>(null) }
    var error by remember { mutableStateOf("") }
    val launcher=rememberLauncherForActivityResult(OpenDocument()) { uri: Uri? ->
        if (uri!=null) scope.launch {
            try {
                preview=withContext(Dispatchers.IO) {
                    val input=requireNotNull(context.contentResolver.openInputStream(uri))
                    val bytes=java.io.ByteArrayOutputStream()
                    input.use {
                        val buffer=ByteArray(8192)
                        while (true) {
                            val n=it.read(buffer)
                            if (n<0) break
                            require(bytes.size()+n<=LIMIT)
                            bytes.write(buffer,0,n)
                        }
                    }
                    Snapshot.read(bytes.toString("UTF-8"))
                }
                error=""
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error="Datei ungültig, zu groß oder nicht lesbar. Keine Daten übernommen." }
        }
    }
    TextButton({launcher.launch(arrayOf("application/json","text/plain","application/octet-stream"))}) { Text("Sicherung wiederherstellen") }
    if (error.isNotBlank()) Text(error,color=peach)
    preview?.let { data ->
        AlertDialog(onDismissRequest={preview=null},title={Text("Sicherung übernehmen?")},
            text={Text("${data.profiles.size} Profile · ${data.workouts.size} Trainings · ${data.measurements.size} Messungen")},
            confirmButton={TextButton({
                preview=null
                scope.launch {
                    try { archive.restore(data) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error="Import abgebrochen. Keine Daten übernommen." }
                }
            }) {Text("Wiederherstellen")}},
            dismissButton={TextButton({preview=null}){Text("Abbrechen")}})
    }
}

internal fun csv(history: List<Entry>, weights: List<WeighIn>) = buildString {
    fun row(vararg fields: Any?) {
        appendLine(fields.joinToString(";") {
            val text=it?.toString().orEmpty().replace("\"","\"\"")
            val safe=if (text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$text" else text
            "\"$safe\""
        })
    }
    row("Zeit","Training","Übung","Methode","Satz","Aufwärmen","Gramm","Anzahl","Rechts","Meter","Sekunden","Puls","Notiz")
    history.forEach { entry ->
        val l=entry.lift
        row(date(entry.finished!!),entry.workout,entry.exercise,l.method,l.position,l.warmup,l.grams,l.count,l.right,
            l.distance,if(l.cardio) l.elapsedSeconds else if(l.method=="time") l.count else null,l.pulse,l.note)
    }
    weights.forEach { row(date(it.timestamp),"","Körpergewicht","weight","","",it.grams,"","","","","","") }
}

@Composable
internal fun ExportCsv(history: List<Entry>, weights: List<WeighIn>) {
    SaveFile("Aktives Profil als CSV", "text/csv", "Training-${LocalDate.now()}.csv") { csv(history,weights) }
}
