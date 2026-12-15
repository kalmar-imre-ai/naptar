package com.kalmarimre.naptar

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/** Az utolsó mentés dátumát jegyzi meg (csak a telefonon marad) */
object BackupInfo {
    private const val PREFS = "naptar"
    private const val KEY = "last_backup"

    fun get(ctx: Context): LocalDate? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun set(ctx: Context, date: LocalDate) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, date.toString()).apply()
    }
}

object Backup {
    private const val APP = "simple-calendar"

    /** Mentési fájl szövege. A 3-as verzió az ismétlés végét és a kihagyott napokat is tárolja. */
    fun toJson(entries: List<Entry>): String {
        val arr = JSONArray()
        entries.forEach { arr.put(it.toJson()) }
        return JSONObject().apply {
            put("app", APP)
            put("version", 3)
            put("exportedAt", Instant.now().toString())
            put("entries", arr)
        }.toString(2)
    }

    /** Beolvassa a mentési fájlt (a régi 2-es verziót is). Hibás fájlnál IllegalArgumentException. */
    fun fromJson(text: String): List<Entry> {
        val root = runCatching { JSONObject(text) }.getOrNull()
            ?: throw IllegalArgumentException("Ez a fájl nem érvényes biztonsági mentés.")
        if (root.optString("app") != APP) {
            throw IllegalArgumentException("Ez nem Kalendae-biztonsági mentés.")
        }
        val arr = root.optJSONArray("entries")
            ?: throw IllegalArgumentException("A mentésből hiányoznak a bejegyzések.")

        val out = mutableListOf<Entry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            Entry.fromJson(o)?.let { out.add(it) }
        }
        return out
    }

    /** Összefésüli a meglévő bejegyzéseket a beolvasottakkal: azonos azonosító felülíródik */
    fun merge(current: List<Entry>, incoming: List<Entry>): List<Entry> {
        val byId = LinkedHashMap<String, Entry>()
        current.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return byId.values.toList()
    }
}
