package com.example.ui.ledger

import com.example.model.Customer
import com.example.model.SaleEntry
import java.util.Locale

/**
 * Sort options for Settings -> Contacts directory (plain contacts directory;
 * money/udhari/overdue sorting belongs in the Ledger tab).
 */
enum class ContactsSortOption(
    val title: String,
    val subtitle: String?,
    val chipLabel: String,
    val showsAlphaRail: Boolean
) {
    NAME_AZ(
        title = "Name A–Z",
        subtitle = "Default",
        chipLabel = "A–Z",
        showsAlphaRail = true
    ),
    NAME_ZA(
        title = "Name Z–A",
        subtitle = null,
        chipLabel = "Z–A",
        showsAlphaRail = true
    ),
    VILLAGE(
        title = "Village",
        subtitle = "Grouped by village",
        chipLabel = "Village",
        showsAlphaRail = false
    ),
    FATHER_NAME(
        title = "Father's name",
        subtitle = null,
        chipLabel = "Father",
        showsAlphaRail = false
    ),
    RECENTLY_ADDED(
        title = "Recently added",
        subtitle = null,
        chipLabel = "Recent",
        showsAlphaRail = false
    ),
    RECENTLY_BILLED(
        title = "Recently billed",
        subtitle = null,
        chipLabel = "Billed",
        showsAlphaRail = false
    )
}

data class ContactsVillageChip(
    val key: String?, // null represents "All"
    val label: String,
    val count: Int
) {
    val displayText: String get() = "$label · $count"
}

data class ContactsDirectorySection(
    val headerKey: String,
    val headerTitle: String?, // null when ungrouped (Father's name, Recently added, Recently billed)
    val customers: List<Customer>
)

/**
 * Standard A–Z alphabet rail entries.
 */
val ContactsAlphabetRailLetters: List<String> = ('A'..'Z').map { it.toString() }

/**
 * Extracts the A–Z section letter for a contact's name (or "#" for non-ASCII letters / digits).
 */
fun contactAlphaHeaderForName(name: String): String {
    val ch = name.trim().firstOrNull()?.uppercaseChar() ?: return "#"
    return if (ch in 'A'..'Z') ch.toString() else "#"
}

/**
 * Formats the plain directory subtitle: `"S/o father · village"` (respecting W/o, D/o, C/o prefixes and title-casing).
 */
fun formatContactDirectorySubLine(customer: Customer): String {
    val parts = mutableListOf<String>()
    val relation = com.example.ui.components.formatRelationName(customer.fatherName)
    val village = com.example.ui.components.normalizeDisplayName(customer.village)
    if (relation.isNotEmpty()) {
        parts.add(relation)
    }
    if (village.isNotEmpty()) {
        parts.add(village)
    }
    return parts.joinToString(" · ")
}

/**
 * Builds village filter chips: "All · N", followed by each non-blank village sorted by count desc then A–Z.
 */
fun buildContactsVillageChips(customers: List<Customer>): List<ContactsVillageChip> {
    val active = customers.filter { !it.isDeleted }
    val chips = mutableListOf(
        ContactsVillageChip(key = null, label = "All", count = active.size)
    )
    val groupedByNormVillage = linkedMapOf<String, MutableList<String>>()
    active.forEach { cust ->
        val raw = cust.village.trim()
        if (raw.isNotEmpty()) {
            val norm = raw.lowercase(Locale.ROOT)
            groupedByNormVillage.getOrPut(norm) { mutableListOf() }.add(raw)
        }
    }
    val villageEntries = groupedByNormVillage.entries
        .map { (norm, originals) ->
            // Prefer the most frequently used casing for display
            val display = originals.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: originals.first()
            ContactsVillageChip(key = norm, label = display, count = originals.size)
        }
        .sortedWith(compareByDescending<ContactsVillageChip> { it.count }.thenBy { it.label.lowercase(Locale.ROOT) })

    chips.addAll(villageEntries)
    return chips
}

/**
 * Filters active contacts by search query (name, father's name, village, and all phone numbers)
 * and optional selected village key (lowercased trimmed village name).
 */
fun filterContactsDirectory(
    customers: List<Customer>,
    query: String,
    selectedVillageKey: String?
): List<Customer> {
    val active = customers.filter { !it.isDeleted }
    val trimmedQuery = query.trim().lowercase(Locale.ROOT)
    val queryDigits = trimmedQuery.filter { it.isDigit() }

    return active.filter { cust ->
        val matchesVillage = selectedVillageKey == null ||
            cust.village.trim().lowercase(Locale.ROOT) == selectedVillageKey

        if (!matchesVillage) return@filter false
        if (trimmedQuery.isEmpty()) return@filter true

        val inName = cust.name.lowercase(Locale.ROOT).contains(trimmedQuery)
        val inFather = cust.fatherName.lowercase(Locale.ROOT).contains(trimmedQuery)
        val inVillage = cust.village.lowercase(Locale.ROOT).contains(trimmedQuery)
        if (inName || inFather || inVillage) return@filter true

        val allPhones = buildList {
            if (cust.phone.isNotBlank()) add(cust.phone)
            cust.getTaggedPhones().forEach { add(it.number) }
        }
        allPhones.any { rawPhone ->
            val lower = rawPhone.lowercase(Locale.ROOT)
            lower.contains(trimmedQuery) ||
                (queryDigits.isNotEmpty() && rawPhone.filter { it.isDigit() }.contains(queryDigits))
        }
    }
}

/**
 * Builds map of customerId -> latest non-deleted, non-cancelled bill timestamp.
 */
fun buildCustomerLastBilledMap(sales: List<SaleEntry>): Map<String, Long> {
    val map = HashMap<String, Long>()
    for (sale in sales) {
        if (sale.isDeleted || sale.billStatus == "CANCELLED") continue
        val cid = sale.customerId ?: continue
        val prev = map[cid]
        if (prev == null || sale.date > prev) {
            map[cid] = sale.date
        }
    }
    return map
}

/**
 * Sorts and groups filtered contacts according to [sortOption].
 * - NAME_AZ / NAME_ZA: grouped under uppercase letter headers (A..Z, #)
 * - VILLAGE: grouped under village name headers ("No village" last)
 * - FATHER_NAME / RECENTLY_ADDED / RECENTLY_BILLED: single ungrouped section
 */
fun buildContactsSections(
    filteredCustomers: List<Customer>,
    sortOption: ContactsSortOption,
    lastBilledByCustomerId: Map<String, Long> = emptyMap()
): List<ContactsDirectorySection> {
    if (filteredCustomers.isEmpty()) return emptyList()

    return when (sortOption) {
        ContactsSortOption.NAME_AZ -> {
            val sorted = filteredCustomers.sortedWith(
                compareBy<Customer> { it.name.trim().lowercase(Locale.ROOT) }
                    .thenBy { it.fatherName.trim().lowercase(Locale.ROOT) }
            )
            val grouped = linkedMapOf<String, MutableList<Customer>>()
            sorted.forEach { c ->
                val letter = contactAlphaHeaderForName(c.name)
                grouped.getOrPut(letter) { mutableListOf() }.add(c)
            }
            grouped.entries
                .sortedWith(compareBy<Map.Entry<String, MutableList<Customer>>> { it.key == "#" }.thenBy { it.key })
                .map { (letter, list) ->
                    ContactsDirectorySection(headerKey = letter, headerTitle = letter, customers = list)
                }
        }

        ContactsSortOption.NAME_ZA -> {
            val sorted = filteredCustomers.sortedWith(
                compareByDescending<Customer> { it.name.trim().lowercase(Locale.ROOT) }
                    .thenBy { it.fatherName.trim().lowercase(Locale.ROOT) }
            )
            val grouped = linkedMapOf<String, MutableList<Customer>>()
            sorted.forEach { c ->
                val letter = contactAlphaHeaderForName(c.name)
                grouped.getOrPut(letter) { mutableListOf() }.add(c)
            }
            grouped.entries
                .sortedWith(
                    compareBy<Map.Entry<String, MutableList<Customer>>> { it.key == "#" }
                        .thenByDescending { it.key }
                )
                .map { (letter, list) ->
                    ContactsDirectorySection(headerKey = letter, headerTitle = letter, customers = list)
                }
        }

        ContactsSortOption.VILLAGE -> {
            val grouped = linkedMapOf<String, MutableList<Customer>>()
            val displayByKey = HashMap<String, String>()
            filteredCustomers.forEach { c ->
                val raw = c.village.trim()
                val key = if (raw.isEmpty()) "" else raw.lowercase(Locale.ROOT)
                if (raw.isNotEmpty() && !displayByKey.containsKey(key)) {
                    displayByKey[key] = raw
                }
                grouped.getOrPut(key) { mutableListOf() }.add(c)
            }
            grouped.entries
                .sortedWith(compareBy<Map.Entry<String, MutableList<Customer>>> { it.key.isEmpty() }.thenBy { it.key })
                .map { (key, list) ->
                    val title = if (key.isEmpty()) "No village" else (displayByKey[key] ?: key)
                    val sortedInVillage = list.sortedBy { it.name.trim().lowercase(Locale.ROOT) }
                    ContactsDirectorySection(
                        headerKey = "village_${key.ifEmpty { "none" }}",
                        headerTitle = title,
                        customers = sortedInVillage
                    )
                }
        }

        ContactsSortOption.FATHER_NAME -> {
            val sorted = filteredCustomers.sortedWith(
                compareBy<Customer> { it.fatherName.trim().isEmpty() }
                    .thenBy { it.fatherName.trim().lowercase(Locale.ROOT) }
                    .thenBy { it.name.trim().lowercase(Locale.ROOT) }
            )
            listOf(
                ContactsDirectorySection(
                    headerKey = "flat_father",
                    headerTitle = null,
                    customers = sorted
                )
            )
        }

        ContactsSortOption.RECENTLY_ADDED -> {
            val sorted = filteredCustomers.sortedWith(
                compareByDescending<Customer> { it.createdAt }
                    .thenBy { it.name.trim().lowercase(Locale.ROOT) }
            )
            listOf(
                ContactsDirectorySection(
                    headerKey = "flat_recent_added",
                    headerTitle = null,
                    customers = sorted
                )
            )
        }

        ContactsSortOption.RECENTLY_BILLED -> {
            val sorted = filteredCustomers.sortedWith(
                compareBy<Customer> { lastBilledByCustomerId[it.id] == null }
                    .thenByDescending { lastBilledByCustomerId[it.id] ?: 0L }
                    .thenBy { it.name.trim().lowercase(Locale.ROOT) }
            )
            listOf(
                ContactsDirectorySection(
                    headerKey = "flat_recent_billed",
                    headerTitle = null,
                    customers = sorted
                )
            )
        }
    }
}

/**
 * Semantic trust tier for Customer account profile card.
 * - "Excellent" / "Good" (>= 65) -> POSITIVE (green!)
 * - "Watch" (45..64) -> CAUTION (terracotta)
 * - "Defaulter" (< 45) -> RISK (ruby)
 */
enum class CustomerTrustTier {
    POSITIVE,
    CAUTION,
    RISK
}

fun resolveCustomerTrustTier(trustScore: Int, trustBadge: String): CustomerTrustTier {
    val norm = trustBadge.trim().lowercase(Locale.ROOT)
    return when {
        norm == "excellent" || norm == "good" || trustScore >= 65 -> CustomerTrustTier.POSITIVE
        norm == "watch" || trustScore >= 45 -> CustomerTrustTier.CAUTION
        else -> CustomerTrustTier.RISK
    }
}
