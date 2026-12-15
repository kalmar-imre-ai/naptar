package com.kalmarimre.naptar

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object Scheduler {

    /** A következő előfordulás, ami még a jövőben van (legfeljebb ~2 év előre) */
    fun nextTrigger(e: Entry, now: LocalDateTime): LocalDateTime? {
        if (e.time.isEmpty()) return null
        val t = LocalTime.parse(e.time)
        var day: LocalDate = now.toLocalDate()
        repeat(800) {
            if (e.occursOn(day)) {
                val trig = LocalDateTime.of(day, t)
                if (trig.isAfter(now)) return trig
            }
            day = day.plusDays(1)
        }
        return null
    }

    /** Beállítja az adott bejegyzés következő emlékeztetőjét */
    fun schedule(ctx: Context, e: Entry) {
        cancel(ctx, e.id)
        if (!e.remind || e.time.isEmpty()) return
        val next = nextTrigger(e, LocalDateTime.now()) ?: return
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = buildIntent(
            ctx, "naptar://entry/${e.id}", e.id, e.title, fmtWhen(next.toLocalDate(), e.time), millis
        )
        setAlarm(ctx, millis, pending(ctx, intent))
    }

    /** Minden bejegyzés emlékeztetőjét újra beállítja (indításkor) */
    fun scheduleAll(ctx: Context, entries: List<Entry>) {
        entries.forEach { schedule(ctx, it) }
    }

    /** Megszünteti a bejegyzés riasztását (a szundit nem érinti, mert mentéskor is ez fut) */
    fun cancel(ctx: Context, id: String) {
        val intent = buildIntent(ctx, "naptar://entry/$id", id, "", "")
        alarm(ctx).cancel(pending(ctx, intent))
    }

    /** Megszünteti a bejegyzés függőben lévő szundiját (törléskor kell) */
    fun cancelSnooze(ctx: Context, id: String) {
        val intent = buildIntent(ctx, "naptar://snooze/$id", id, "", "")
        alarm(ctx).cancel(pending(ctx, intent))
    }

    /** Szundi: újra szól a megadott idő múlva */
    fun snooze(ctx: Context, id: String, title: String, minutes: Int) {
        val millis = System.currentTimeMillis() + minutes * 60_000L
        val intent = buildIntent(ctx, "naptar://snooze/$id", id, title, "Szundi után", millis)
        setAlarm(ctx, millis, pending(ctx, intent))
    }

    private fun buildIntent(
        ctx: Context, uri: String, id: String, title: String, body: String, triggerMillis: Long = 0L
    ): Intent {
        return Intent(ctx, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            data = Uri.parse(uri)
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
            putExtra(EXTRA_TRIGGER, triggerMillis)
        }
    }

    private fun pending(ctx: Context, intent: Intent): PendingIntent {
        return PendingIntent.getBroadcast(
            ctx, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun alarm(ctx: Context): AlarmManager {
        return ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    }

    private fun setAlarm(ctx: Context, millis: Long, pi: PendingIntent) {
        val am = alarm(ctx)
        try {
            when {
                // Android 13+: a USE_EXACT_ALARM nem vonható vissza, ezért nincs mit ellenőrizni
                Build.VERSION.SDK_INT >= 33 ->
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                // Android 12: a felhasználó visszavonhatja, ezért ellenőrizzük
                Build.VERSION.SDK_INT >= 31 && am.canScheduleExactAlarms() ->
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                // Android 11 és régebbi: nem kell külön engedély
                Build.VERSION.SDK_INT < 31 ->
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                // Android 12 engedély nélkül: pontatlan riasztás (késhet)
                else -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        }
    }
}
