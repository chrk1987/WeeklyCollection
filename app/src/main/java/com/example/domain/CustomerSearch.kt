package com.example.domain

import com.example.data.local.CustomerEntity

/** What the Customers search box looks at. */
enum class CustomerSearchMode(val label: String) {
    /** Name, Customer ID, phone, Aadhaar or area. */
    ALL("All"),

    /** Only the Customer ID (the agent's book number, e.g. "201"). */
    ID("Customer ID")
}

/**
 * Customers search. Customer IDs rank first: the exact ID ("201" → customer 201, also "0201"),
 * then IDs starting with the query ("20" → 201, 205), then other matches. In [CustomerSearchMode.ID]
 * only the first two count, so a phone or Aadhaar containing "201" no longer shows up.
 */
object CustomerSearch {

    fun filter(
        customers: List<CustomerWithAccounts>,
        query: String,
        mode: CustomerSearchMode,
        areaFilter: String? = null
    ): List<CustomerWithAccounts> {
        val inArea = customers.filter {
            areaFilter == null || it.customer.placeArea.trim().equals(areaFilter, ignoreCase = true)
        }
        val q = query.trim()
        if (q.isEmpty()) return inArea

        val idQuery = normalizeId(q)
        return inArea
            .mapNotNull { item ->
                val rank = idRank(item.customer.customerCode, idQuery)
                    ?: if (mode == CustomerSearchMode.ALL && matchesOtherFields(item.customer, q)) RANK_OTHER else null
                rank?.let { item to it }
            }
            .sortedWith(
                compareBy<Pair<CustomerWithAccounts, Int>> { it.second }
                    // ID matches in ID order; other matches keep the list's own order (stable sort)
                    .thenBy { if (it.second == RANK_OTHER) "" else idSortKey(it.first.customer.customerCode) }
            )
            .map { it.first }
    }

    /** 0 = exact ID, 1 = ID starts with the query, null = ID doesn't match. */
    private fun idRank(code: String, idQuery: String): Int? {
        if (idQuery.isEmpty()) return null
        val id = normalizeId(code)
        if (id.isEmpty()) return null
        val sameNumber = id.all(Char::isDigit) && idQuery.all(Char::isDigit) &&
            id.trimStart('0').ifEmpty { "0" } == idQuery.trimStart('0').ifEmpty { "0" }
        return when {
            id == idQuery || sameNumber -> RANK_EXACT_ID
            id.startsWith(idQuery) -> RANK_ID_PREFIX
            else -> null
        }
    }

    private fun matchesOtherFields(c: CustomerEntity, query: String): Boolean {
        val q = query.lowercase()
        val digits = query.filter(Char::isDigit)
        return c.fullName.lowercase().contains(q) ||
            c.firstName.lowercase().contains(q) ||
            c.lastName.lowercase().contains(q) ||
            c.customerCode.lowercase().contains(q) ||
            c.placeArea.lowercase().contains(q) ||
            (digits.isNotEmpty() && (c.phoneNumber.contains(digits) || c.aadhaarNumber.contains(digits)))
    }

    /** "  #201 " → "201", "a-12" → "A-12". */
    private fun normalizeId(text: String): String =
        text.trim().removePrefix("#").filterNot(Char::isWhitespace).uppercase()

    /** Numeric IDs in number order (2, 10, 201), then the rest alphabetically. */
    private fun idSortKey(code: String): String {
        val id = normalizeId(code)
        return if (id.isNotEmpty() && id.all(Char::isDigit)) "0" + id.trimStart('0').padStart(12, '0') else "1$id"
    }

    private const val RANK_EXACT_ID = 0
    private const val RANK_ID_PREFIX = 1
    private const val RANK_OTHER = 2
}
