package de.pawmade.pawgress

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class StatsTest {
    @Test fun pace() {
        val run=Lift(movement="x",position=1,method="run",distance="5000",minutes="25")
        assertTrue(run.validated()!!.pace().startsWith("05:00 / km"))
        assertTrue(run.copy(method="rowing",distance="2000",minutes="8").pace().startsWith("02:00 / 500 m"))
        assertNull(run.copy(distance="0").validated())
        assertNull(run.copy(minutes="0").validated())
        assertNull(run.copy(seconds="60").validated())
        assertNull(run.copy(pulse="bad").validated())
    }

    @Test fun dailyMeans() {
        val today=LocalDate.of(2026,1,7)
        fun weight(days: Long,hour: Int,grams: Int) = WeighIn(owner="p",grams=grams,
            timestamp=today.minusDays(days).atTime(hour,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        val old=weight(7,8,71000)
        val a=weight(6,8,80000)
        val b=weight(0,9,82000)
        val measurements=listOf(old,a,weight(0,6,83000),b)
        assertEquals(3,measurements.daily().size)
        assertTrue(measurements.daily().mean(today,7).startsWith("81"))
        assertTrue(listOf(a,b.copy(grams=84000)).daily().mean(today,7).startsWith("82"))
        assertTrue(listOf(a).daily().mean(today,7).startsWith("80"))
        assertEquals("–",listOf(old).daily().mean(today,7))
    }
}
