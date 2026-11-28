package com.example

import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun weeklyPaymentCalculation_matchesBusinessRule() {
        assertEquals(600L, FinanceCalculator.calculateWeeklyPayment(10_000L))
        assertEquals(1200L, FinanceCalculator.calculateWeeklyPayment(20_000L))
        assertEquals(1800L, FinanceCalculator.calculateWeeklyPayment(30_000L))
        assertEquals(1500L, FinanceCalculator.calculateWeeklyPayment(25_000L))
        assertEquals(0L, FinanceCalculator.calculateWeeklyPayment(0L))
    }

    @Test
    fun activeDateWeekCalculation_calculatesCorrectWeekNumber() {
        val today = 20_000L
        assertEquals(1, DateHelper.currentWeekNumberFromActiveDate(today, today, 20))
        assertEquals(2, DateHelper.currentWeekNumberFromActiveDate(today - 7L, today, 20))
        assertEquals(4, DateHelper.currentWeekNumberFromActiveDate(today - 21L, today, 20))
        assertEquals(20, DateHelper.currentWeekNumberFromActiveDate(today - 200L, today, 20))
    }

    @Test
    fun indianCurrencyFormatting_formatsCorrectly() {
        assertEquals("₹600", FinanceCalculator.formatInr(600L))
        assertEquals("₹1,200", FinanceCalculator.formatInr(1200L))
        assertEquals("₹30,000", FinanceCalculator.formatInr(30_000L))
        assertEquals("₹3,15,000", FinanceCalculator.formatInr(315_000L))
    }

    @Test
    fun aadhaarFormattingAndMasking_worksCorrectly() {
        assertEquals("4289 1034 5612", FinanceCalculator.formatAadhaar("428910345612"))
        assertEquals("XXXX XXXX 5612", FinanceCalculator.maskAadhaar("428910345612"))
    }
}
