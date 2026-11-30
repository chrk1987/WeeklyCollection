package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "finance_accounts",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("customerId"), Index("collectionDayNumber")]
)
data class FinanceAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val accountCode: String,
    val label: String,
    val principalAmount: Long,
    /** Instalment amount per period (per week, or per month for MONTHLY accounts). */
    val weeklyAmount: Long,
    val collectionDayNumber: Int, // 1 = Monday .. 7 = Sunday (weekly village day)
    /** Number of instalments (weeks, or months for MONTHLY accounts). */
    val totalWeeks: Int = 20,
    val startDateEpochDay: Long,
    val isActive: Boolean = true,
    /** "WEEKLY" or "MONTHLY" (see PaymentFrequency). */
    val frequency: String = "WEEKLY"
)
