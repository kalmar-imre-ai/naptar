package com.kalmarimre.naptar

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Magyar nyelvi beállítás a hónapok és a napok neveihez */
val HU: Locale = Locale.forLanguageTag("hu-HU")

/** A párbeszédablakok (panelek) háttérszíne */
val PANEL = Color(0xFF141417)

/** "2026. 12. 15." */
fun fmtDate(d: LocalDate): String =
    "%04d. %02d. %02d.".format(d.year, d.monthValue, d.dayOfMonth)

/** "22 (vasárnap)", kiegészítéssel: "22 (vasárnap) – 10:00" vagy "24 (csütörtök) – Karácsony" */
fun fmtWhen(date: LocalDate, extra: String? = null): String {
    val wd = date.dayOfWeek.getDisplayName(TextStyle.FULL, HU)
    val base = "%02d (%s)".format(date.dayOfMonth, wd)
    return if (extra.isNullOrEmpty()) base else "$base – $extra"
}
