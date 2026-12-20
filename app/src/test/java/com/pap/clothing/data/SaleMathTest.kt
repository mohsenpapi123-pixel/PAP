package com.pap.clothing.data

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class SaleMathTest {
    @Test
    fun calculatesMultipleInvoiceLines() {
        assertEquals(12500L, calculateSaleTotal(listOf(Pair(2500L, 2), Pair(2500L, 3))))
    }

    @Test
    fun rejectsNegativePrice() {
        assertThrows<IllegalArgumentException> { calculateSaleTotal(listOf(Pair(-1L, 1))) }
    }

    @Test
    fun rejectsZeroOrNegativeQuantity() {
        assertThrows<IllegalArgumentException> { calculateSaleTotal(listOf(Pair(100L, 0))) }
    }

    @Test
    fun detectsLineMultiplicationOverflow() {
        assertThrows<ArithmeticException> { calculateSaleTotal(listOf(Pair(Long.MAX_VALUE, 2))) }
    }

    @Test
    fun detectsAccumulatedTotalOverflow() {
        assertThrows<ArithmeticException> {
            calculateSaleTotal(listOf(Pair(Long.MAX_VALUE, 1), Pair(1L, 1)))
        }
    }

    private inline fun <reified T : Throwable> assertThrows(block: () -> Unit) {
        try {
            block()
            fail("Expected exception")
        } catch (error: Throwable) {
            if (error !is T) throw error
        }
    }
}
