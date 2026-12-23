package com.malfreyt.alexandre.hamigo

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class WrappedTest {
    private val date = LocalDate.of(2028,12,22)
    @Test fun decemberIsLocalButStudyDaysHaveTheirOwnBoundary() {
        val instant = Instant.parse("2028-11-30T23:30:00Z")
        val paris = ZoneId.of("Europe/Paris")
        assertNull(wrappedYear(instant.atZone(ZoneOffset.UTC).toLocalDate()))
        assertEquals(2028, wrappedYear(instant.atZone(paris).toLocalDate()))
        assertEquals(11, StudyDay.date(instant,paris).monthValue)
        assertNull(wrappedYear(LocalDate.of(2029,1,1)))
        assertEquals(2029,wrappedYear(LocalDate.of(2029,12,31)))
    }
    @Test fun quietPartialAndBusyYearsTellDifferentStories() {
        val empty = Wrapped(date,0,0,0,null,0,0,0,false)
        assertEquals("Silence radio",empty.stories().last().headline)
        assertTrue(empty.copy(incomplete=true).stories().none { it.headline=="0" })
        val single = Wrapped(date,3,1,1,date,3,1,1,false)
        assertTrue(single.stories().any { it.caption.contains("la bonne") })
        assertEquals("Émission flash",single.stories().last().headline)
        val active = single.copy(xp=312, days=30, answers=120, correct=99, run=12)
        assertEquals("Onde continue",active.stories().last().headline)
        assertTrue(active.stories().none { it.caption.contains("tournée") })
        assertEquals("Haute puissance",active.copy(days=1,run=1).stories().last().headline)
    }
}
