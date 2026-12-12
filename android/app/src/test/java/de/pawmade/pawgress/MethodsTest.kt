package de.pawmade.pawgress

import org.junit.Assert.*
import org.junit.Test

class MethodsTest {
    private fun lift(method: Method) = Lift(movement = "test", position = 1,
        weight = "12", reps = "10", right = "8", method = method.key, basis = method.basis)

    @Test fun volumeDependsOnBasis() {
        assertEquals(240000L, lift(Method.PAIR).validated()!!.volumeGrams())
        assertEquals(216000L, lift(Method.SIDE).validated()!!.volumeGrams())
        assertNull(lift(Method.BAR).copy(warmup = true).validated()!!.volumeGrams())
        assertNull(lift(Method.SIDE).copy(right = "").validated())
        assertNull(lift(Method.BAR).volumeGrams())
    }

    @Test fun separateMetrics() {
        for (type in listOf(Method.REPS, Method.TIME, Method.CARRY, Method.EXTRA, Method.SUPPORT)) {
            val result = lift(type).validated()!!
            assertNull(result.volumeGrams())
            if (type.kg == null) assertNull(result.grams)
        }
        assertNotNull(lift(Method.EXTRA).copy(weight = "0").validated())
        assertNull(lift(Method.SUPPORT).copy(weight = "0").validated())
    }

    @Test fun timerRoundsUpAndExpires() {
        assertEquals(1L, remaining(2001, 2000))
        assertEquals(0L, remaining(2001, 5000))
        assertEquals("01:30", clock(90))
    }
}
