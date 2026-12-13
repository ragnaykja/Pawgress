package de.pawmade.pawgress

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CHANNEL = "rest"
private const val OPT_IN = "enabled"
private val Context.settings get() = getSharedPreferences("rest-reminders", Context.MODE_PRIVATE)

private fun Context.canNotify() = (Build.VERSION.SDK_INT < 33 ||
    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
    getSystemService(NotificationManager::class.java).areNotificationsEnabled()

private fun Context.intentFor(id: String) = PendingIntent.getBroadcast(this, 0,
    Intent(this, RestReceiver::class.java).setData(Uri.fromParts("pawgress",id,null)),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

private fun Context.sendRest(id: String, end: Long) {
    if (settings.getLong(id,0) != end || end == 0L) return
    settings.edit { remove(id) }
    if (System.currentTimeMillis()-end !in 0L..120000L || !settings.getBoolean(OPT_IN,false) || !canNotify()) return
    val notifications=getSystemService(NotificationManager::class.java)
    notifications.createNotificationChannel(NotificationChannel(CHANNEL,"Satzpausen",NotificationManager.IMPORTANCE_DEFAULT))
    val open = PendingIntent.getActivity(this,0,Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
    val notification=Notification.Builder(this,CHANNEL)
        .setSmallIcon(R.drawable.paw).setContentTitle("Satzpause beendet")
        .setContentText("Dein nächster Satz kann beginnen.").setContentIntent(open)
        .setAutoCancel(true).setTimeoutAfter(120000).setVisibility(Notification.VISIBILITY_PRIVATE).build()
    if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        notifications.notify(id,1,notification)
}

class RestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.schemeSpecificPart ?: return
        context.sendRest(id,context.settings.getLong(id,0L))
    }
}

@Composable
internal fun Reminders(roster: List<Partner>, active: Boolean) {
    val context=LocalContext.current.applicationContext
    val deadlines=roster.associate { it.workout to it.restEnd }.filterValues { it>0 }
    LaunchedEffect(deadlines,active) {
        val alarm=context.getSystemService(AlarmManager::class.java)
        val now=System.currentTimeMillis()
        val future=deadlines.filterValues { active && it>now }
        val invalid=context.settings.all.keys.filter { it != OPT_IN && it !in future }
        invalid.forEach { id ->
            alarm.cancel(context.intentFor(id))
            context.settings.edit { remove(id) }
        }
        future.forEach { (id,end) ->
            context.settings.edit { putLong(id,end) }
            // Inexact fallback if Android stops the process. No special alarm access required.
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,end,context.intentFor(id))
            launch {
                delay((end-System.currentTimeMillis()).coerceAtLeast(0))
                context.sendRest(id,end)
            }
        }
    }
}

@Composable
internal fun ReminderSwitch(enabled: Boolean, change: (Boolean) -> Unit) {
    val context=LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    fun set(on: Boolean) {
        blocked=on && !context.canNotify()
        context.settings.edit { putBoolean(OPT_IN,on && !blocked) }
        change(on && !blocked)
    }
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { set(true) }
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Pausenmeldungen",Modifier.weight(1f))
            Switch(enabled, { on ->
                if (on && Build.VERSION.SDK_INT >= 33 && !context.canNotify())
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                else set(on)
            })
        }
        Text(if (blocked) "Benachrichtigungen in den Android-Einstellungen erlauben."
             else "Für alle Profile. Android kann Meldungen im Energiesparmodus verzögern.",color=muted)
    }
}

internal fun Context.wantsReminders() = settings.getBoolean(OPT_IN,false) && canNotify()
