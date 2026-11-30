package com.example.domain

/**
 * Place / Area chips in the customer form, learned from the agent's own customers: an area typed
 * once comes back as a one-tap choice for the next customer. No built-in place names.
 */
object AreaSuggestions {

    /**
     * Distinct areas from [customerAreas], most used first (then A–Z). Spellings that differ only in
     * case or spaces count as one area, shown with its most common spelling. While the agent types,
     * only areas containing [query] are kept.
     */
    fun suggest(customerAreas: List<String>, query: String = "", limit: Int = 20): List<String> {
        val groups = customerAreas
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .groupBy { it.lowercase() }
        val q = query.trim().lowercase()
        return groups.values
            .map { spellings ->
                val display = spellings.groupingBy { it }.eachCount().maxWith(
                    compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key }
                ).key
                display to spellings.size
            }
            .filter { (name, _) -> q.isEmpty() || name.lowercase().contains(q) }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() })
            .take(limit)
            .map { it.first }
    }
}
