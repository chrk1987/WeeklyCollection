package com.example.data.local

import com.example.domain.CollectionDay
import com.example.domain.DateHelper
import com.example.domain.FinanceCalculator

object SampleDataSeeder {

    /** Phone numbers of the demo customers; recognises demo data on phones seeded before demo mode existed. */
    val DEMO_PHONE_NUMBERS = setOf(
        "9845011223", "9820134567", "9901245678", "9741156789", "9611267890",
        "9880378901", "9986489012", "9739590123", "9632601234", "9535712345"
    )

    suspend fun seedIfEmpty(dao: WeeklyCollectDao) {
        if (dao.getAllCustomersOnce().isNotEmpty()) return
        resetToSampleData(dao)
    }

    suspend fun resetToSampleData(dao: WeeklyCollectDao) {
        dao.clearPayments()
        dao.clearAccounts()
        dao.clearCustomers()

        if (dao.getAgentProfileOnce() == null) {
            dao.upsertAgentProfile(AgentProfileEntity())
        }

        val today = DateHelper.todayEpochDay()
        val weekStart = DateHelper.currentWeekStartEpochDay()
        val todayDay = DateHelper.todayCollectionDay().dayNumber

        fun dayOffset(targetDayNum: Int): Long = weekStart + (targetDayNum - 1)
        fun nextDay(offset: Int): Int = ((todayDay - 1 + offset) % 7) + 1

        val customers = listOf(
            CustomerEntity(
                id = 1L,
                firstName = "Arjun",
                lastName = "Sharma",
                phoneNumber = "9845011223",
                aadhaarNumber = "428910345612",
                placeArea = "Gandhi Nagar"
            ),
            CustomerEntity(
                id = 2L,
                firstName = "Priya",
                lastName = "Nair",
                phoneNumber = "9820134567",
                aadhaarNumber = "731290451823",
                placeArea = "MG Road Market"
            ),
            CustomerEntity(
                id = 3L,
                firstName = "Suresh",
                lastName = "Patel",
                phoneNumber = "9901245678",
                aadhaarNumber = "562189340145",
                placeArea = "Station Bazaar"
            ),
            CustomerEntity(
                id = 4L,
                firstName = "Lakshmi",
                lastName = "Reddy",
                phoneNumber = "9741156789",
                aadhaarNumber = "883412095671",
                placeArea = "Anna Colony"
            ),
            CustomerEntity(
                id = 5L,
                firstName = "Imran",
                lastName = "Khan",
                phoneNumber = "9611267890",
                aadhaarNumber = "394578120394",
                placeArea = "Nehru Chowk"
            ),
            CustomerEntity(
                id = 6L,
                firstName = "Kavita",
                lastName = "Deshmukh",
                phoneNumber = "9880378901",
                aadhaarNumber = "612345890712",
                placeArea = "Lakshmi Puram"
            ),
            CustomerEntity(
                id = 7L,
                firstName = "Vikram",
                lastName = "Joshi",
                phoneNumber = "9986489012",
                aadhaarNumber = "278934561209",
                placeArea = "Gandhi Nagar"
            ),
            CustomerEntity(
                id = 8L,
                firstName = "Meena",
                lastName = "Iyer",
                phoneNumber = "9739590123",
                aadhaarNumber = "945612308745",
                placeArea = "MG Road Market"
            ),
            CustomerEntity(
                id = 9L,
                firstName = "Ramesh",
                lastName = "Gowda",
                phoneNumber = "9632601234",
                aadhaarNumber = "519023487612",
                placeArea = "Station Bazaar"
            ),
            CustomerEntity(
                id = 10L,
                firstName = "Anitha",
                lastName = "Kumari",
                phoneNumber = "9535712345",
                aadhaarNumber = "684512390856",
                placeArea = "Anna Colony"
            )
        )
        dao.insertCustomers(customers)

        // Spread 14 finance accounts across Monday..Sunday (including multiple accounts for customers 1, 2, 4, 7)
        // Ensure Today's day has 4 accounts covering Paid, Partial, Pending, and Overdue!
        val accounts = listOf(
            // Today's accounts (4 accounts)
            FinanceAccountEntity(
                id = 1L,
                customerId = 1L,
                accountCode = "WC-101",
                label = "Kirana Store Stock",
                principalAmount = 30_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(30_000L), // ₹1,800
                collectionDayNumber = todayDay,
                totalWeeks = 20,
                startDateEpochDay = weekStart - 21L
            ),
            FinanceAccountEntity(
                id = 2L,
                customerId = 2L,
                accountCode = "WC-102",
                label = "Tailoring Boutique",
                principalAmount = 20_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(20_000L), // ₹1,200
                collectionDayNumber = todayDay,
                totalWeeks = 20,
                startDateEpochDay = weekStart - 21L
            ),
            FinanceAccountEntity(
                id = 3L,
                customerId = 3L,
                accountCode = "WC-103",
                label = "Hardware Counter",
                principalAmount = 25_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(25_000L), // ₹1,500
                collectionDayNumber = todayDay,
                totalWeeks = 20,
                startDateEpochDay = weekStart - 14L
            ),
            FinanceAccountEntity(
                id = 4L,
                customerId = 4L,
                accountCode = "WC-104",
                label = "Flower & Fruit Stall",
                principalAmount = 10_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(10_000L), // ₹600
                collectionDayNumber = todayDay,
                totalWeeks = 20,
                startDateEpochDay = weekStart - 28L
            ),

            // +1 day
            FinanceAccountEntity(
                id = 5L,
                customerId = 5L,
                accountCode = "WC-105",
                label = "Auto Spare Parts",
                principalAmount = 40_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(40_000L), // ₹2,400
                collectionDayNumber = nextDay(1),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 14L
            ),
            FinanceAccountEntity(
                id = 6L,
                customerId = 1L, // Customer 1 second account!
                accountCode = "WC-106",
                label = "Dairy Freezer Unit",
                principalAmount = 10_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(10_000L), // ₹600
                collectionDayNumber = nextDay(1),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 21L
            ),

            // +2 days
            FinanceAccountEntity(
                id = 7L,
                customerId = 6L,
                accountCode = "WC-107",
                label = "Beauty Parlour Setup",
                principalAmount = 20_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(20_000L), // ₹1,200
                collectionDayNumber = nextDay(2),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 14L
            ),
            FinanceAccountEntity(
                id = 8L,
                customerId = 7L,
                accountCode = "WC-108",
                label = "Mobile Repair Shop",
                principalAmount = 30_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(30_000L), // ₹1,800
                collectionDayNumber = nextDay(2),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 21L
            ),

            // +3 days
            FinanceAccountEntity(
                id = 9L,
                customerId = 8L,
                accountCode = "WC-109",
                label = "Tiffin Center Expansion",
                principalAmount = 15_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(15_000L), // ₹900
                collectionDayNumber = nextDay(3),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 14L
            ),

            // +4 days
            FinanceAccountEntity(
                id = 10L,
                customerId = 9L,
                accountCode = "WC-110",
                label = "Vegetable Wholesale",
                principalAmount = 50_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(50_000L), // ₹3,000
                collectionDayNumber = nextDay(4),
                totalWeeks = 24,
                startDateEpochDay = weekStart - 21L
            ),
            FinanceAccountEntity(
                id = 11L,
                customerId = 2L, // Customer 2 second account!
                accountCode = "WC-111",
                label = "Embroidery Machine",
                principalAmount = 10_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(10_000L), // ₹600
                collectionDayNumber = nextDay(4),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 14L
            ),

            // +5 days
            FinanceAccountEntity(
                id = 12L,
                customerId = 10L,
                accountCode = "WC-112",
                label = "Bakery & Snacks",
                principalAmount = 20_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(20_000L), // ₹1,200
                collectionDayNumber = nextDay(5),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 21L
            ),
            FinanceAccountEntity(
                id = 13L,
                customerId = 4L, // Customer 4 second account!
                accountCode = "WC-113",
                label = "Festival Garland Capital",
                principalAmount = 10_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(10_000L), // ₹600
                collectionDayNumber = nextDay(5),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 14L
            ),

            // +6 days
            FinanceAccountEntity(
                id = 14L,
                customerId = 7L, // Customer 7 second account!
                accountCode = "WC-114",
                label = "Accessories Inventory",
                principalAmount = 15_000L,
                weeklyAmount = FinanceCalculator.calculateWeeklyPayment(15_000L), // ₹900
                collectionDayNumber = nextDay(6),
                totalWeeks = 20,
                startDateEpochDay = weekStart - 21L
            )
        )
        dao.insertAccounts(accounts)

        val now = System.currentTimeMillis()
        val hourMillis = 3_600_000L

        val payments = mutableListOf<PaymentEntity>()
        var nextPaymentId = 1L

        fun addPayment(
            account: FinanceAccountEntity,
            amount: Long,
            epochDay: Long,
            method: String,
            notes: String,
            timeOffsetHours: Int = 0
        ) {
            val id = nextPaymentId++
            payments.add(
                PaymentEntity(
                    id = id,
                    accountId = account.id,
                    customerId = account.customerId,
                    amount = amount,
                    paymentDateEpochDay = epochDay,
                    paymentTimeMillis = DateHelper.epochDayToMillis(epochDay) + (timeOffsetHours * hourMillis),
                    method = method,
                    notes = notes,
                    receiptNumber = "RCP-${1000 + id}"
                )
            )
        }

        // Prior week historical payments for realistic balances & monthly report
        // Account 1 (Today): paid 3 past weeks + full ₹1,800 today -> PAID
        addPayment(accounts[0], 1800L, today - 21L, "UPI", "Week 1 collection")
        addPayment(accounts[0], 1800L, today - 14L, "Cash", "Week 2 collection")
        addPayment(accounts[0], 1800L, today - 7L, "UPI", "Week 3 collection")
        addPayment(accounts[0], 1800L, today, "UPI", "Week 4 settled on time", 1)

        // Account 2 (Today): paid 3 past weeks + ₹600 partial today -> PARTIAL
        addPayment(accounts[1], 1200L, today - 21L, "Cash", "Week 1 collection")
        addPayment(accounts[1], 1200L, today - 14L, "Cash", "Week 2 collection")
        addPayment(accounts[1], 1200L, today - 7L, "Bank Transfer", "Week 3 collection")
        addPayment(accounts[1], 600L, today, "Cash", "Part payment, balance evening", 2)

        // Account 3 (Today): paid 2 past weeks, 0 today -> PENDING
        addPayment(accounts[2], 1500L, today - 14L, "UPI", "Week 1 collection")
        addPayment(accounts[2], 1500L, today - 7L, "UPI", "Week 2 collection")

        // Account 4 (Today): started 4 weeks ago, paid weeks 1-2, missed week 3 -> OVERDUE
        addPayment(accounts[3], 600L, today - 28L, "Cash", "Week 1 collection")
        addPayment(accounts[3], 600L, today - 21L, "Cash", "Week 2 collection")

        // Account 5 (+1 day): up to date prior weeks
        addPayment(accounts[4], 2400L, today - 13L, "Bank Transfer", "Week 1 collection")
        addPayment(accounts[4], 2400L, today - 6L, "Bank Transfer", "Week 2 collection")
        // If nextDay(1) is earlier in current week, add this week's payment as Paid if before today
        val day5Epoch = dayOffset(accounts[4].collectionDayNumber)
        if (day5Epoch < today) {
            addPayment(accounts[4], 2400L, day5Epoch, "UPI", "Current week paid")
        }

        // Account 6 (+1 day, Customer 1's 2nd account): missed a past week -> OVERDUE if not paid
        addPayment(accounts[5], 600L, today - 20L, "Cash", "Week 1 collection")
        addPayment(accounts[5], 600L, today - 13L, "Cash", "Week 2 collection")

        // Account 7 (+2 days): paid past weeks, partial this week if earlier
        addPayment(accounts[6], 1200L, today - 12L, "UPI", "Week 1 collection")
        addPayment(accounts[6], 1200L, today - 5L, "UPI", "Week 2 collection")
        val day7Epoch = dayOffset(accounts[6].collectionDayNumber)
        if (day7Epoch < today) {
            addPayment(accounts[6], 600L, day7Epoch, "Cash", "Partial collected")
        }

        // Account 8 (+2 days): paid past 3 weeks
        addPayment(accounts[7], 1800L, today - 19L, "Cash", "Week 1 collection")
        addPayment(accounts[7], 1800L, today - 12L, "UPI", "Week 2 collection")
        addPayment(accounts[7], 1800L, today - 5L, "UPI", "Week 3 collection")
        val day8Epoch = dayOffset(accounts[7].collectionDayNumber)
        if (day8Epoch < today) {
            addPayment(accounts[7], 1800L, day8Epoch, "UPI", "Current week paid")
        }

        // Account 9 (+3 days): up to date prior weeks; unpaid if earlier this week -> OVERDUE, else PENDING
        addPayment(accounts[8], 900L, today - 11L, "Cash", "Week 1 collection")
        addPayment(accounts[8], 900L, today - 4L, "Cash", "Week 2 collection")

        // Account 10 (+4 days): ₹3,000/wk paid past 3 weeks + paid this week if earlier
        addPayment(accounts[9], 3000L, today - 17L, "Bank Transfer", "Week 1 NEFT")
        addPayment(accounts[9], 3000L, today - 10L, "Bank Transfer", "Week 2 NEFT")
        addPayment(accounts[9], 3000L, today - 3L, "Bank Transfer", "Week 3 NEFT")
        val day10Epoch = dayOffset(accounts[9].collectionDayNumber)
        if (day10Epoch < today) {
            addPayment(accounts[9], 3000L, day10Epoch, "Bank Transfer", "Current week NEFT")
        }

        // Account 11 (+4 days): paid past 2 weeks
        addPayment(accounts[10], 600L, today - 10L, "Cash", "Week 1 collection")
        addPayment(accounts[10], 600L, today - 3L, "Cash", "Week 2 collection")

        // Account 12 (+5 days): paid past 3 weeks
        addPayment(accounts[11], 1200L, today - 16L, "UPI", "Week 1 collection")
        addPayment(accounts[11], 1200L, today - 9L, "UPI", "Week 2 collection")
        addPayment(accounts[11], 1200L, today - 2L, "UPI", "Week 3 collection")
        val day12Epoch = dayOffset(accounts[11].collectionDayNumber)
        if (day12Epoch < today) {
            addPayment(accounts[11], 1200L, day12Epoch, "UPI", "Current week paid")
        }

        // Account 13 (+5 days): missed last week -> OVERDUE
        addPayment(accounts[12], 600L, today - 16L, "Cash", "Week 1 collection")

        // Account 14 (+6 days): paid 3 weeks + advance partial
        addPayment(accounts[13], 900L, today - 15L, "UPI", "Week 1 collection")
        addPayment(accounts[13], 900L, today - 8L, "UPI", "Week 2 collection")
        addPayment(accounts[13], 900L, today - 1L, "Cash", "Week 3 collection")

        dao.insertPayments(payments)
    }
}
