package com.kalmarimre.naptar

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/** Egy bejegyzés. A dátum "éééé-hh-nn", az időpont "óó:pp" formátumú. */
data class Entry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val date: String,
    val time: String,
    val repeat: String,   // none, daily, weekly, monthly, quarterly, yearly
    val remind: Boolean
) {
    /** Megadja, hogy a bejegyzés az adott napra esik-e */
    fun occursOn(day: LocalDate): Boolean {
        val start = LocalDate.parse(date)
        if (day.isBefore(start)) return false
        // Rövidebb hónapban az utolsó napra esik (pl. 31. -> 30., feb. 29. -> feb. 28.)
        val sameDay = day.dayOfMonth == minOf(start.dayOfMonth, day.lengthOfMonth())
        return when (repeat) {
            "none" -> day == start
            "daily" -> true
            "weekly" -> day.dayOfWeek == start.dayOfWeek
            "monthly" -> sameDay
            "quarterly" -> {
                val months = (day.year - start.year) * 12 + (day.monthValue - start.monthValue)
                months % 3 == 0 && sameDay
            }
            "yearly" -> day.monthValue == start.monthValue && sameDay
            else -> false
        }
    }
}

/** Mentés és betöltés az alkalmazás saját tárhelyére (JSON fájl) */
object EntryStore {
    private const val FILE = "entries.json"
    private const val BROKEN = "entries.broken.json"

    fun load(ctx: Context): MutableList<Entry> {
        val f = File(ctx.filesDir, FILE)
        if (!f.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(f.readText())
            val out = mutableListOf<Entry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                val date = o.optString("date")
                if (id.isEmpty() || title.isEmpty()) continue
                if (runCatching { LocalDate.parse(date) }.isFailure) continue

                var time = o.optString("time", "")
                if (time.isNotEmpty() && runCatching { LocalTime.parse(time) }.isFailure) time = ""

                out.add(
                    Entry(
                        id = id,
                        title = title,
                        date = date,
                        time = time,
                        repeat = o.optString("repeat", "none"),
                        remind = o.optBoolean("remind", false)
                    )
                )
            }
            out
        } catch (e: Exception) {
            // A sérült fájlt félretesszük, hogy a következő mentés ne írja felül
            runCatching { f.copyTo(File(ctx.filesDir, BROKEN), overwrite = true) }
            mutableListOf()
        }
    }

    fun save(ctx: Context, entries: List<Entry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("date", e.date)
                put("time", e.time)
                put("repeat", e.repeat)
                put("remind", e.remind)
            })
        }

        // Előbb ideiglenes fájlba írunk, majd átnevezzük: megszakadt mentésnél sem sérül az adat
        val target = File(ctx.filesDir, FILE)
        val tmp = File(ctx.filesDir, "$FILE.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(target)) {
            target.writeText(arr.toString())
            tmp.delete()
        }

        // Mentés után minden emlékeztető következő időpontját újraszámoljuk
        entries.forEach { Scheduler.schedule(ctx, it) }
    }
}
