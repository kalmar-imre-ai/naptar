package com.kalmarimre.naptar

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Egy bejegyzés. A dátum "éééé-hh-nn", az időpont "óó:pp" formátumú.
 *
 * Ismétlődő bejegyzésnél:
 *  - endDate: az utolsó nap (üres = nincs megadva)
 *  - count: hány alkalom legyen összesen (0 = nincs megadva)
 *  - ha egyik sincs megadva, a bejegyzés örökké ismétlődik
 *  - skipped: a kihagyott (törölt) előfordulások dátumai
 *  - dom: ha nem 0, ez a hónap napja, amihez a havi/negyedéves/éves ismétlés igazodik
 *    (akkor kell, ha a sorozat eleje egy rövidebb hónap utolsó napjára esik)
 */
data class Entry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val date: String,
    val time: String,
    val repeat: String,   // none, daily, weekly, monthly, quarterly, yearly
    val remind: Boolean,
    val endDate: String = "",
    val count: Int = 0,
    val skipped: List<String> = emptyList(),
    val dom: Int = 0
) {
    private val startDate: LocalDate by lazy { LocalDate.parse(date) }

    private val anchorDay: Int
        get() = if (dom > 0) dom else startDate.dayOfMonth

    /** A sorozat utolsó napja (null = örökké tart, vagy nem ismétlődik) */
    val lastDate: LocalDate? by lazy {
        when {
            repeat == "none" -> null
            endDate.isNotEmpty() -> runCatching { LocalDate.parse(endDate) }.getOrNull()
            count > 0 -> slotDate(count - 1)
            else -> null
        }
    }

    /** Hónapokkal eltolt nap; rövidebb hónapban az utolsó napra esik (pl. 31. -> 30., feb. 29. -> 28.) */
    private fun monthSlot(months: Long): LocalDate {
        val ym = YearMonth.from(startDate).plusMonths(months)
        return ym.atDay(minOf(anchorDay, ym.lengthOfMonth()))
    }

    /** A sorozat n-edik (0-tól számolt) előfordulása, a kihagyásokat nem nézve */
    private fun slotDate(n: Int): LocalDate = when (repeat) {
        "daily" -> startDate.plusDays(n.toLong())
        "weekly" -> startDate.plusWeeks(n.toLong())
        "monthly" -> monthSlot(n.toLong())
        "quarterly" -> monthSlot(3L * n)
        "yearly" -> monthSlot(12L * n)
        else -> startDate
    }

    /** Hányadik előfordulás az adott nap (0-tól számolva). A nap a sorozat tagja kell legyen. */
    private fun slotIndex(day: LocalDate): Int {
        val months = (day.year - startDate.year) * 12 + (day.monthValue - startDate.monthValue)
        return when (repeat) {
            "daily" -> ChronoUnit.DAYS.between(startDate, day).toInt()
            "weekly" -> (ChronoUnit.DAYS.between(startDate, day) / 7).toInt()
            "monthly" -> months
            "quarterly" -> months / 3
            "yearly" -> day.year - startDate.year
            else -> 0
        }
    }

    /** Megadja, hogy a bejegyzés az adott napra esik-e */
    fun occursOn(day: LocalDate): Boolean {
        if (day.isBefore(startDate)) return false
        if (repeat != "none") {
            lastDate?.let { if (day.isAfter(it)) return false }
            if (skipped.isNotEmpty() && day.toString() in skipped) return false
        }
        val sameDay = day.dayOfMonth == minOf(anchorDay, day.lengthOfMonth())
        return when (repeat) {
            "none" -> day == startDate
            "daily" -> true
            "weekly" -> day.dayOfWeek == startDate.dayOfWeek
            "monthly" -> sameDay
            "quarterly" -> {
                val months = (day.year - startDate.year) * 12 + (day.monthValue - startDate.monthValue)
                months % 3 == 0 && sameDay
            }
            "yearly" -> day.monthValue == startDate.monthValue && sameDay
            else -> false
        }
    }

    /** Csak az adott előfordulást hagyja ki. Ha ezután nem marad előfordulás, null (törölhető az egész). */
    fun withoutOccurrence(day: LocalDate): Entry? {
        val updated = copy(skipped = (skipped + day.toString()).distinct())
        return if (updated.hasAnyOccurrence()) updated else null
    }

    /** Törli az adott előfordulás előtti összeset; az adott előfordulás megmarad és ettől indul a sorozat. */
    fun withoutPast(day: LocalDate): Entry {
        val from = day.toString()
        return copy(
            date = from,
            // Az alkalmak száma úgy csökken, hogy a sorozat vége ne mozduljon
            count = if (count > 0 && endDate.isEmpty()) maxOf(1, count - slotIndex(day)) else count,
            skipped = skipped.filter { it >= from },
            // A hónap napjához igazodás csak a havi, negyedéves és éves ismétlésnél számít
            dom = if (repeat in MONTH_BASED && anchorDay != day.dayOfMonth) anchorDay else 0
        )
    }

    private fun hasAnyOccurrence(): Boolean {
        val last = lastDate ?: return true
        var n = 0
        while (n < 20000) {
            val d = slotDate(n)
            if (d.isAfter(last)) return false
            if (d.toString() !in skipped) return true
            n++
        }
        return true
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("date", date)
        put("time", time)
        put("repeat", repeat)
        put("remind", remind)
        if (endDate.isNotEmpty()) put("endDate", endDate)
        if (count > 0) put("count", count)
        if (skipped.isNotEmpty()) put("skipped", JSONArray(skipped))
        if (dom > 0) put("dom", dom)
    }

    companion object {
        val REPEATS = setOf("none", "daily", "weekly", "monthly", "quarterly", "yearly")

        /** Az ismétlések, amelyek a hónap napjához igazodnak */
        private val MONTH_BASED = setOf("monthly", "quarterly", "yearly")

        /** JSON-ból bejegyzés. Hibás vagy hiányos adatnál null. A régi (új mezők nélküli) adatok is jók. */
        fun fromJson(o: JSONObject): Entry? {
            val id = o.optString("id")
            val title = o.optString("title")
            val date = o.optString("date")
            if (id.isEmpty() || title.isEmpty()) return null
            if (runCatching { LocalDate.parse(date) }.isFailure) return null

            var time = o.optString("time", "")
            if (time.isNotEmpty() && runCatching { LocalTime.parse(time) }.isFailure) time = ""

            val repeat = o.optString("repeat", "none").let { if (it in REPEATS) it else "none" }

            var endDate = o.optString("endDate", "")
            if (endDate.isNotEmpty() && runCatching { LocalDate.parse(endDate) }.isFailure) endDate = ""
            val count = if (endDate.isEmpty()) o.optInt("count", 0).coerceIn(0, 999) else 0

            val skipped = mutableListOf<String>()
            o.optJSONArray("skipped")?.let { a ->
                for (i in 0 until a.length()) {
                    val s = a.optString(i)
                    if (runCatching { LocalDate.parse(s) }.isSuccess) skipped.add(s)
                }
            }

            return Entry(
                id = id,
                title = title,
                date = date,
                time = time,
                repeat = repeat,
                remind = o.optBoolean("remind", false),
                endDate = endDate,
                count = count,
                skipped = skipped,
                dom = o.optInt("dom", 0).coerceIn(0, 31)
            )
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
                Entry.fromJson(o)?.let { out.add(it) }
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
        entries.forEach { arr.put(it.toJson()) }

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
