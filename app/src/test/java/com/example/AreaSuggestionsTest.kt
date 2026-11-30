package com.example

import com.example.domain.AreaSuggestions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AreaSuggestionsTest {

    private val areas = listOf("Someswaram", "Gollapudi", "someswaram ", "Someswaram", "  ", "Kondapalli", "Gollapudi", "Ibrahimpatnam")

    @Test
    fun noAgentAreasMeansNoChips() {
        assertTrue("no built-in place names", AreaSuggestions.suggest(emptyList()).isEmpty())
        assertTrue(AreaSuggestions.suggest(listOf("", "  ")).isEmpty())
    }

    @Test
    fun distinctAreasMostUsedFirstThenAlphabetical() {
        assertEquals(
            listOf("Someswaram", "Gollapudi", "Ibrahimpatnam", "Kondapalli"),
            AreaSuggestions.suggest(areas)
        )
    }

    @Test
    fun spellingsDifferingInCaseOrSpacesAreOneArea() {
        assertEquals(listOf("Gandhi Nagar"), AreaSuggestions.suggest(listOf("gandhi  nagar", "Gandhi Nagar", "Gandhi Nagar ")))
    }

    @Test
    fun typingFiltersTheChoices() {
        assertEquals(listOf("Ibrahimpatnam", "Kondapalli"), AreaSuggestions.suggest(areas, "pa"))
        assertEquals("case-insensitive", listOf("Someswaram"), AreaSuggestions.suggest(areas, "SOME"))
        assertEquals(listOf("Ibrahimpatnam"), AreaSuggestions.suggest(areas, "ibra"))
        assertTrue(AreaSuggestions.suggest(areas, "xyz").isEmpty())
    }
}
