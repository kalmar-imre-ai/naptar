package com.kalmarimre.naptar

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

const val ACTION_FIRE = "com.kalmarimre.naptar.FIRE"
const val ACTION_SNOOZE = "com.kalmarimre.naptar.SNOOZE"
const val ACTION_DISMISS = "com.kalmarimre.naptar.DISMISS"
const val EXTRA_ID = "entry_id"
const val EXTRA_TITLE = "entry_title"
const val EXTRA_BODY = "entry_body"
const val EXTRA_TRIGGER = "trigger_ms"
const val SNOOZE_MINUTES = 10

private const val CHANNEL_ID = "reminders"

/** Az értesítések csatornájának létrehozása és az értesítések megjelenítése */
object Notifier {

    /** Létrehozza a hangos, rezgős értesítési csatornát, ha még nincs (Android 8+) */
    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return

        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(
            CHANNEL_ID, "Emlékeztetők", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Bejegyzések időpontra szóló hangjelzései"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300, 150, 300)
            setSound(sound, attrs)
        }
        nm.createNotificationChannel(channel)
    }

    /** Megjeleníti az emlékeztetőt Szundi és Elvetés gombbal; a koppintás megnyitja az alkalmazást */
    fun show(ctx: Context, id: String, title: String, body: String) {
        ensureChannel(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val snoozeIntent = Intent(ctx, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE
            data = Uri.parse("naptar://notif/snooze/$id")
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
        }
        val dismissIntent = Intent(ctx, ReminderReceiver::class.java).apply {
            action = ACTION_DISMISS
            data = Uri.parse("naptar://notif/dismiss/$id")
            putExtra(EXTRA_ID, id)
        }
        // Az értesítésre koppintva megnyílik az alkalmazás
        val openIntent = Intent(ctx, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val snoozePi = PendingIntent.getBroadcast(ctx, 0, snoozeIntent, piFlags)
        val dismissPi = PendingIntent.getBroadcast(ctx, 0, dismissIntent, piFlags)
        val openPi = PendingIntent.getActivity(ctx, 0, openIntent, piFlags)

        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("⏰ $title")
            .setContentText(body)
            .setContentIntent(openPi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .addAction(0, "Szundi", snoozePi)
            .addAction(0, "Elvetés", dismissPi)
            .build()

        NotificationManagerCompat.from(ctx).notify(id.hashCode(), notification)
    }
}

/** Fogadja az időpontra ütemezett riasztást és az értesítés gombjait (Szundi, Elvetés) */
class ReminderReceiver : BroadcastReceiver() {

    /** Riasztáskor értesít és beállítja a következő előfordulást; a gombok szundiznak vagy elvetnek */
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: ""
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""

        when (intent.action) {
            ACTION_FIRE -> {
                // ÁTMENETI DIAGNOSZTIKA: mennyivel később érkezett a riasztás a tervezett időnél
                val trig = intent.getLongExtra(EXTRA_TRIGGER, 0L)
                val lateS = if (trig > 0L) (System.currentTimeMillis() - trig) / 1000 else -1L
                val exactOk = Build.VERSION.SDK_INT < 31 ||
                    (context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager).canScheduleExactAlarms()
                val diag = " | DIAG késés: ${lateS} mp, Android ${Build.VERSION.SDK_INT}, pontos: $exactOk"

                // Előbb a következő előfordulást ütemezzük, hogy egy értesítési hiba ne törje meg a láncot
                runCatching {
                    EntryStore.load(context).firstOrNull { it.id == id }?.let { Scheduler.schedule(context, it) }
                }
                runCatching { Notifier.show(context, id, title, body + diag) }
            }
            ACTION_SNOOZE -> {
                NotificationManagerCompat.from(context).cancel(id.hashCode())
                Scheduler.snooze(context, id, title, SNOOZE_MINUTES)
            }
            ACTION_DISMISS -> NotificationManagerCompat.from(context).cancel(id.hashCode())
        }
    }
}
