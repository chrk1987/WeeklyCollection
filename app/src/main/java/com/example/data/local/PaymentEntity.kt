package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = FinanceAccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("accountId"), Index("customerId"), Index("paymentDateEpochDay")]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountId: Long,
    val customerId: Long,
    val amount: Long,
    val paymentDateEpochDay: Long,
    val paymentTimeMillis: Long = System.currentTimeMillis(),
    val method: String, // "Cash", "UPI", "Bank Transfer"
    val notes: String = "",
    val receiptNumber: String = ""
)
