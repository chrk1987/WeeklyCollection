package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val firstName: String,
    val lastName: String,
    val phoneNumber: String,
    val aadhaarNumber: String,
    val placeArea: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    /** Agent's own customer number (e.g. "201") used in the paper books. Entered manually, unique. */
    val customerCode: String = ""
) {
    val fullName: String
        get() = "$firstName $lastName".trim()

    /** "201 · Ravi K" when a Customer ID is set, else just the name. */
    val displayName: String
        get() = if (customerCode.isBlank()) fullName else "$customerCode · $fullName"

    val initials: String
        get() = "${firstName.firstOrNull()?.uppercaseChar() ?: ""}${lastName.firstOrNull()?.uppercaseChar() ?: ""}"
}
