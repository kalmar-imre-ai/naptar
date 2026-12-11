package com.kalmarimre.naptar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Az ismétlődő bejegyzések szabályainak ellenőrzése (nem kell hozzá telefon). */
class EntryTest {

    private fun d(s: String): LocalDate = LocalDate.parse(s)

    private fun entry(
        date: String,
        repeat: String,
        endDate: String = "",
        count: Int = 0,
        skipped: List<String> = emptyList(),
        dom: Int = 0
    ) = Entry(
        id = "t",
        title = "t",
        date = date,
        time = "10:00",
        repeat = repeat,
        remind = false,
        endDate = endDate,
        count = count,
        skipped = skipped,
        dom = dom
    )

    // ---- Alap ismétlések ----

    @Test
    fun none_occursOnlyOnItsDate() {
        val e = entry("2026-03-10", "none")
        assertTrue(e.occursOn(d("2026-03-10")))
        assertFalse(e.occursOn(d("2026-03-09")))
        assertFalse(e.occursOn(d("2026-03-11")))
    }

    @Test
    fun weekly_sameWeekdayOnly_andNeverBeforeStart() {
        val e = entry("2026-12-07", "weekly") // hétfő
        assertTrue(e.occursOn(d("2026-12-14")))
        assertFalse(e.occursOn(d("2026-12-15")))
        assertFalse(e.occursOn(d("2026-11-30")))
    }

    // ---- Rövidebb hónapok ----

    @Test
    fun monthly_31st_fallsBackToLastDayOfShortMonths() {
        val e = entry("2026-01-31", "monthly")
        assertTrue(e.occursOn(d("2026-02-28")))
        assertFalse(e.occursOn(d("2026-02-27")))
        assertTrue(e.occursOn(d("2026-03-31")))
        assertFalse(e.occursOn(d("2026-03-30")))
        assertTrue(e.occursOn(d("2026-04-30")))
        assertFalse(e.occursOn(d("2026-04-29")))
    }

    @Test
    fun quarterly_31st_fallsBackAndSkipsOtherMonths() {
        val e = entry("2026-01-31", "quarterly")
        assertFalse(e.occursOn(d("2026-02-28")))
        assertFalse(e.occursOn(d("2026-03-31")))
        assertTrue(e.occursOn(d("2026-04-30")))
        assertTrue(e.occursOn(d("2026-07-31")))
        assertTrue(e.occursOn(d("2027-01-31")))
    }

    @Test
    fun yearly_feb29_fallsBackToFeb28_inNormalYears() {
        val e = entry("2024-02-29", "yearly")
        assertTrue(e.occursOn(d("2025-02-28")))
        assertFalse(e.occursOn(d("2025-03-01")))
        assertTrue(e.occursOn(d("2028-02-29")))
        assertFalse(e.occursOn(d("2028-02-28")))
    }

    // ---- Az ismétlés vége ----

    @Test
    fun endDate_isInclusive() {
        val e = entry("2026-12-01", "daily", endDate = "2026-12-05")
        assertTrue(e.occursOn(d("2026-12-01")))
        assertTrue(e.occursOn(d("2026-12-05")))
        assertFalse(e.occursOn(d("2026-12-06")))
    }

    @Test
    fun count_weekly_stopsAfterGivenNumber() {
        val e = entry("2026-12-01", "weekly", count = 3) // dec. 1., 8., 15.
        assertTrue(e.occursOn(d("2026-12-15")))
        assertFalse(e.occursOn(d("2026-12-22")))
        assertEquals(d("2026-12-15"), e.lastDate)
    }

    @Test
    fun count_monthly_31st_endsOnCorrectDate() {
        val e = entry("2026-01-31", "monthly", count = 3) // jan. 31., feb. 28., márc. 31.
        assertTrue(e.occursOn(d("2026-02-28")))
        assertTrue(e.occursOn(d("2026-03-31")))
        assertFalse(e.occursOn(d("2026-04-30")))
    }

    // ---- Egy előfordulás törlése ----

    @Test
    fun withoutOccurrence_hidesOnlyThatDay() {
        val e = entry("2026-12-01", "weekly")
        val r = e.withoutOccurrence(d("2026-12-08"))
        assertNotNull(r)
        assertTrue(r!!.occursOn(d("2026-12-01")))
        assertFalse(r.occursOn(d("2026-12-08")))
        assertTrue(r.occursOn(d("2026-12-15")))
    }

    @Test
    fun withoutOccurrence_foreverSeries_isNeverEmpty() {
        val e = entry("2026-12-01", "daily")
        assertNotNull(e.withoutOccurrence(d("2026-12-01")))
    }

    @Test
    fun withoutOccurrence_lastRemaining_returnsNull() {
        val e = entry("2026-12-01", "weekly", count = 2) // dec. 1. és dec. 8.
        val first = e.withoutOccurrence(d("2026-12-01"))
        assertNotNull(first)
        assertNull(first!!.withoutOccurrence(d("2026-12-08")))
    }

    // ---- A korábbiak törlése ----

    @Test
    fun withoutPast_movesStart_andKeepsEndDateWhenCounted() {
        val e = entry("2026-12-01", "weekly", count = 5) // dec. 1., 8., 15., 22., 29.
        val r = e.withoutPast(d("2026-12-15"))
        assertEquals("2026-12-15", r.date)
        assertEquals(3, r.count)
        assertEquals(d("2026-12-29"), r.lastDate)
        assertFalse(r.occursOn(d("2026-12-08")))
        assertTrue(r.occursOn(d("2026-12-15")))
        assertTrue(r.occursOn(d("2026-12-29")))
    }

    @Test
    fun withoutPast_keepsEndDate() {
        val e = entry("2026-12-01", "daily", endDate = "2026-12-10")
        val r = e.withoutPast(d("2026-12-05"))
        assertEquals("2026-12-10", r.endDate)
        assertEquals(0, r.count)
        assertFalse(r.occursOn(d("2026-12-04")))
        assertTrue(r.occursOn(d("2026-12-10")))
        assertFalse(r.occursOn(d("2026-12-11")))
    }

    @Test
    fun withoutPast_dropsOldSkippedDates() {
        val e = entry("2026-12-01", "weekly", skipped = listOf("2026-12-08", "2026-12-22"))
        val r = e.withoutPast(d("2026-12-15"))
        assertEquals(listOf("2026-12-22"), r.skipped)
    }

    @Test
    fun withoutPast_fromShortMonth_keepsThe31st() {
        val e = entry("2026-01-31", "monthly")
        val r = e.withoutPast(d("2026-02-28"))
        assertEquals("2026-02-28", r.date)
        assertEquals(31, r.dom)
        assertTrue(r.occursOn(d("2026-02-28")))
        assertTrue(r.occursOn(d("2026-03-31")))
        assertFalse(r.occursOn(d("2026-03-28")))
        assertTrue(r.occursOn(d("2026-04-30")))
        assertFalse(r.occursOn(d("2026-01-31")))
    }

    @Test
    fun withoutPast_fromFeb28_keepsFeb29ForLeapYears() {
        val e = entry("2024-02-29", "yearly")
        val r = e.withoutPast(d("2025-02-28"))
        assertEquals(29, r.dom)
        assertTrue(r.occursOn(d("2026-02-28")))
        assertTrue(r.occursOn(d("2028-02-29")))
        assertFalse(r.occursOn(d("2028-02-28")))
    }

    @Test
    fun withoutPast_weekly_doesNotSetDom_soSwitchingToMonthlyFollowsNewStart() {
        val e = entry("2026-12-01", "weekly") // kedd, a hónap 1. napja
        val r = e.withoutPast(d("2026-12-15"))
        assertEquals(0, r.dom)
        // Havira váltva az új kezdő nap (15.) szerint ismétlődik
        val monthly = r.copy(repeat = "monthly")
        assertTrue(monthly.occursOn(d("2026-12-15")))
        assertTrue(monthly.occursOn(d("2027-01-15")))
        assertFalse(monthly.occursOn(d("2027-01-01")))
    }
}
