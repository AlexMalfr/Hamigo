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

    @Test fun recapAndStyleExplainTheActualMilestone() {
        val single = Wrapped(date,3,1,1,date,3,1,1,false,date)
        assertEquals("3",single.recap().toMap()["XP gagnés"])
        assertEquals("22 décembre (3 XP)",single.recap().toMap()["Pic de puissance"])
        val end = single.stories().takeLast(2)
        assertEquals(listOf(Track.STYLE, Track.FINALE), end.map { it.track })
        assertEquals(end.first().headline, end.last().headline)
        assertNull(end.last().note)
        assertTrue(single.stories().last().caption.contains("10 réponses"))
        val normal=single.copy(answers=99,xp=299,days=19,run=7)
        assertEquals("Fréquence libre",normal.stories().last().headline)
        for ((data,threshold) in listOf(normal.copy(days=20) to "20 jours",
            normal.copy(answers=100) to "100 réponses",normal.copy(xp=300) to "300 XP")) {
            val award=data.stories().last()
            assertEquals("Onde continue",award.headline)
            assertTrue(award.caption.contains(threshold))
            val power=data.copy(run=6).stories().last()
            assertEquals("Haute puissance",power.headline)
            assertTrue(power.caption.contains("moins de 7 jours"))
        }
        val missing=Wrapped(date,0,0,0,null,0,0,0,true)
        assertTrue(missing.recap().all { it.second=="—" })
        assertEquals("0",missing.copy(incomplete=false).recap().toMap()["Réponses"])
    }
}
