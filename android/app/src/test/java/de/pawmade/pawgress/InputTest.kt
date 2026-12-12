package de.pawmade.pawgress

import org.junit.Assert.*
import org.junit.Test

class InputTest {
    private val set = Lift(movement = "bench", position = 1, weight = "32,5", reps = "10")

    @Test fun decimalKilograms() {
        assertEquals(32500, set.validated()?.grams)
        assertEquals(10, set.validated()?.count)
        assertEquals(1, set.copy(weight = "0.001").validated()?.grams)
    }

    @Test fun invalidInput() {
        for (kg in listOf("", "0", "-2", "1.1111", "3,2,1", "NaN", "1e2"))
            assertNull(set.copy(weight = kg).validated())
        for (reps in listOf("", "0", "-1", "1.1"))
            assertNull(set.copy(reps = reps).validated())
    }
}
