package com.example

import com.example.model.Customer
import com.example.model.PaymentStatus
import com.example.model.SaleEntry
import com.example.model.TaggedMobileNumber
import com.example.ui.ledger.ContactsSortOption
import com.example.ui.ledger.CustomerTrustTier
import com.example.ui.ledger.buildContactsSections
import com.example.ui.ledger.buildContactsVillageChips
import com.example.ui.ledger.buildCustomerLastBilledMap
import com.example.ui.ledger.filterContactsDirectory
import com.example.ui.ledger.formatContactDirectorySubLine
import com.example.ui.ledger.resolveCustomerTrustTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/**
 * Unit tests for Settings -> Contacts directory logic, Sort sheet rules,
 * and Customer account trust pill classification.
 */
class ContactsDirectoryTest {

    private fun sampleCustomers(): List<Customer> = listOf(
        Customer(
            id = "c1",
            name = "Rahul",
            fatherName = "Ramesh",
            phone = "9999454545",
            village = "Gohra",
            createdAt = 1000L
        ),
        Customer(
            id = "c2",
            name = "Ramu",
            fatherName = "Ramu",
            phone = "9811111111",
            village = "Gohra",
            createdAt = 2000L
        ),
        Customer(
            id = "c3",
            name = "Sumit Nagar",
            fatherName = "Tikam Nagar",
            phone = "9822222222",
            village = "Gohra",
            createdAt = 3000L
        ),
        Customer(
            id = "c4",
            name = "Yogesh Nagar",
            fatherName = "Tikam Nagar",
            phone = "9833333333",
            village = "Gohra",
            createdAt = 4000L
        ),
        Customer(
            id = "c5",
            name = "Anil Kumar",
            fatherName = "Mohan Lal",
            phone = "9844444444",
            village = "Gohra",
            createdAt = 5000L
        ),
        Customer(
            id = "c6",
            name = "Bharat Singh",
            fatherName = "Harish",
            phone = "9855555555",
            phonesJson = Customer.serializeCustomerMeta(
                phones = listOf(
                    TaggedMobileNumber("9855555555", "Self"),
                    TaggedMobileNumber("9900112233", "Son")
                )
            ),
            village = "Aaghapur",
            createdAt = 6000L
        ),
        Customer(
            id = "c7",
            name = "Deepak",
            fatherName = "Suresh",
            phone = "9866666666",
            village = "Aaghapur",
            createdAt = 7000L
        ),
        // Deleted customer should always be excluded
        Customer(
            id = "c_del",
            name = "Deleted Person",
            fatherName = "Nobody",
            phone = "9000000000",
            village = "Gohra",
            isDeleted = true
        )
    )

    @Test
    fun villageChips_matchCountsAndOrder() {
        val chips = buildContactsVillageChips(sampleCustomers())
        assertEquals(3, chips.size)
        assertEquals("All · 7", chips[0].displayText)
        assertNull(chips[0].key)
        assertEquals("Gohra · 5", chips[1].displayText)
        assertEquals("gohra", chips[1].key)
        assertEquals("Aaghapur · 2", chips[2].displayText)
        assertEquals("aaghapur", chips[2].key)
    }

    @Test
    fun search_coversNameFatherVillageAndTaggedPhone() {
        val all = sampleCustomers()

        assertEquals(listOf("Rahul"), filterContactsDirectory(all, "rahul", null).map { it.name })
        assertEquals(
            listOf("Sumit Nagar", "Yogesh Nagar"),
            filterContactsDirectory(all, "Tikam", null).map { it.name }
        )
        assertEquals(
            listOf("Bharat Singh", "Deepak"),
            filterContactsDirectory(all, "Aaghapur", null).map { it.name }
        )
        // Secondary tagged phone match
        assertEquals(
            listOf("Bharat Singh"),
            filterContactsDirectory(all, "9900112233", null).map { it.name }
        )
        // Village chip filter combined with query
        assertEquals(
            listOf("Deepak"),
            filterContactsDirectory(all, "Suresh", "aaghapur").map { it.name }
        )
    }

    @Test
    fun sortOptions_groupAndOrderProperlyAndToggleAlphaRail() {
        val active = filterContactsDirectory(sampleCustomers(), "", null)

        // 1. Name A–Z (default): grouped under A, B, D, R, S, Y and shows A-Z rail
        assertTrue(ContactsSortOption.NAME_AZ.showsAlphaRail)
        val az = buildContactsSections(active, ContactsSortOption.NAME_AZ)
        assertEquals(listOf("A", "B", "D", "R", "S", "Y"), az.map { it.headerTitle })
        assertEquals(listOf("Rahul", "Ramu"), az.first { it.headerTitle == "R" }.customers.map { it.name })

        // 2. Name Z–A: reverse letter headers and shows A-Z rail
        assertTrue(ContactsSortOption.NAME_ZA.showsAlphaRail)
        val za = buildContactsSections(active, ContactsSortOption.NAME_ZA)
        assertEquals(listOf("Y", "S", "R", "D", "B", "A"), za.map { it.headerTitle })
        assertEquals(listOf("Ramu", "Rahul"), za.first { it.headerTitle == "R" }.customers.map { it.name })

        // 3. Village (grouped): hides A-Z rail, groups alphabetically by village
        assertFalse(ContactsSortOption.VILLAGE.showsAlphaRail)
        val byVillage = buildContactsSections(active, ContactsSortOption.VILLAGE)
        assertEquals(listOf("Aaghapur", "Gohra"), byVillage.map { it.headerTitle })
        assertEquals(listOf("Bharat Singh", "Deepak"), byVillage[0].customers.map { it.name })

        // 4. Father's name: hides A-Z rail, flat ungrouped sorted by father's name
        assertFalse(ContactsSortOption.FATHER_NAME.showsAlphaRail)
        val byFather = buildContactsSections(active, ContactsSortOption.FATHER_NAME)
        assertEquals(1, byFather.size)
        assertNull(byFather[0].headerTitle)
        assertEquals("Bharat Singh", byFather[0].customers.first().name) // S/o Harish

        // 5. Recently added: hides A-Z rail, newest createdAt first
        assertFalse(ContactsSortOption.RECENTLY_ADDED.showsAlphaRail)
        val recentAdded = buildContactsSections(active, ContactsSortOption.RECENTLY_ADDED)
        assertEquals("Deepak", recentAdded[0].customers.first().name)
        assertEquals("Rahul", recentAdded[0].customers.last().name)

        // 6. Recently billed: hides A-Z rail, latest billed customer first, never-billed last
        assertFalse(ContactsSortOption.RECENTLY_BILLED.showsAlphaRail)
        val sales = listOf(
            SaleEntry(
                id = "s1",
                customerId = "c1",
                productId = "p1",
                quantityKg = BigDecimal("50"),
                pricePerKgAtSale = BigDecimal("40"),
                costPerKgAtSale = BigDecimal("35"),
                totalSalePrice = BigDecimal("2000"),
                paidAmount = BigDecimal("2000"),
                udhariAmount = BigDecimal.ZERO,
                paymentStatus = PaymentStatus.PAID,
                soldByUserId = "u1",
                date = 9000L
            ),
            SaleEntry(
                id = "s2",
                customerId = "c4",
                productId = "p1",
                quantityKg = BigDecimal("50"),
                pricePerKgAtSale = BigDecimal("40"),
                costPerKgAtSale = BigDecimal("35"),
                totalSalePrice = BigDecimal("2000"),
                paidAmount = BigDecimal("2000"),
                udhariAmount = BigDecimal.ZERO,
                paymentStatus = PaymentStatus.PAID,
                soldByUserId = "u1",
                date = 12000L
            ),
            // Cancelled sale must be ignored
            SaleEntry(
                id = "s3",
                customerId = "c2",
                productId = "p1",
                quantityKg = BigDecimal("50"),
                pricePerKgAtSale = BigDecimal("40"),
                costPerKgAtSale = BigDecimal("35"),
                totalSalePrice = BigDecimal("2000"),
                paidAmount = BigDecimal.ZERO,
                udhariAmount = BigDecimal("2000"),
                paymentStatus = PaymentStatus.UNPAID,
                soldByUserId = "u1",
                date = 50000L,
                billStatus = "CANCELLED"
            )
        )
        val lastBilled = buildCustomerLastBilledMap(sales)
        val recentBilled = buildContactsSections(active, ContactsSortOption.RECENTLY_BILLED, lastBilled)
        assertEquals("Yogesh Nagar", recentBilled[0].customers[0].name)
        assertEquals("Rahul", recentBilled[0].customers[1].name)
    }

    @Test
    fun contactSubLineAndTrustTier_matchSpec() {
        val rahul = Customer(id = "c1", name = "Rahul", fatherName = "Ramesh", village = "Gohra", phone = "9999454545")
        assertEquals("S/o Ramesh · Gohra", formatContactDirectorySubLine(rahul))

        val noFather = Customer(id = "c2", name = "Monu", fatherName = "", village = "Gohra")
        assertEquals("Gohra", formatContactDirectorySubLine(noFather))

        // Bug #2 check: "Trust 73 · Good" must classify as POSITIVE (green), never terracotta!
        assertEquals(CustomerTrustTier.POSITIVE, resolveCustomerTrustTier(73, "Good"))
        assertEquals(CustomerTrustTier.POSITIVE, resolveCustomerTrustTier(92, "Excellent"))
        assertEquals(CustomerTrustTier.CAUTION, resolveCustomerTrustTier(55, "Watch"))
        assertEquals(CustomerTrustTier.RISK, resolveCustomerTrustTier(30, "Defaulter"))
    }
}
