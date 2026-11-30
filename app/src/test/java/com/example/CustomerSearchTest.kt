package com.example

import com.example.data.local.CustomerEntity
import com.example.domain.CustomerSearch
import com.example.domain.CustomerSearchMode
import com.example.domain.CustomerWithAccounts
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomerSearchTest {

    private fun customer(code: String, name: String, phone: String = "9000000000", aadhaar: String = "111122223333", area: String = "Gollapudi") =
        CustomerWithAccounts(
            customer = CustomerEntity(
                id = code.hashCode().toLong(),
                firstName = name,
                lastName = "K",
                phoneNumber = phone,
                aadhaarNumber = aadhaar,
                placeArea = area,
                customerCode = code
            ),
            accounts = emptyList(),
            payments = emptyList(),
            totalPrincipal = 0,
            totalWeeklyDue = 0,
            totalCollected = 0
        )

    private val list = listOf(
        customer("2015", "Ravi"),
        customer("120", "Sita", phone = "9876520123"), // phone contains "201"
        customer("201", "Lakshmi"),
        customer("20", "Anil", area = "Vijayawada"),
        customer("A-12", "Basha"),
        customer("33", "Raju", aadhaar = "999920119999") // Aadhaar contains "201"
    )

    private fun codes(query: String, mode: CustomerSearchMode, area: String? = null) =
        CustomerSearch.filter(list, query, mode, area).map { it.customer.customerCode }

    @Test
    fun idModeShowsExactIdFirstThenIdsStartingWithIt_andIgnoresPhoneAndAadhaar() {
        assertEquals(listOf("201", "2015"), codes("201", CustomerSearchMode.ID))
        assertEquals(listOf("20", "201", "2015"), codes("20", CustomerSearchMode.ID))
    }

    @Test
    fun idModeAcceptsLeadingZerosHashAndLowercase() {
        assertEquals(listOf("201"), codes("0201", CustomerSearchMode.ID))
        assertEquals("201", codes(" #201 ", CustomerSearchMode.ID).first())
        assertEquals(listOf("A-12"), codes("a-12", CustomerSearchMode.ID))
        assertEquals(emptyList<String>(), codes("Lakshmi", CustomerSearchMode.ID))
    }

    @Test
    fun allModeStillFindsNamesPhonesAadhaar_butRanksTheIdMatchFirst() {
        assertEquals(listOf("201", "2015", "120", "33"), codes("201", CustomerSearchMode.ALL))
        assertEquals(listOf("201"), codes("laksh", CustomerSearchMode.ALL))
        assertEquals(listOf("20"), codes("vijaya", CustomerSearchMode.ALL))
    }

    @Test
    fun blankQueryKeepsListAndAreaFilterApplies() {
        assertEquals(list.map { it.customer.customerCode }, codes("", CustomerSearchMode.ID))
        assertEquals(listOf("20"), codes("2", CustomerSearchMode.ID, area = "Vijayawada"))
    }
}
