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
    val weeklyAmount: Long,
    val collectionDayNumber: Int, // 1 = Monday .. 7 = Sunday
    val totalWeeks: Int = 20,
    val startDateEpochDay: Long,
    val isActive: Boolean = true
)
