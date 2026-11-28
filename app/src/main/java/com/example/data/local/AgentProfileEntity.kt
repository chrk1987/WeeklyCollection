package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "agent_profile")
data class AgentProfileEntity(
    @PrimaryKey val id: Int = 1,
    val agentName: String = "Rajesh Verma",
    val agentCode: String = "WC-AGT-042",
    val phoneNumber: String = "9876501234",
    val branchArea: String = "Central Market Zone",
    val defaultWeeks: Int = 20,
    val defaultPaymentMethod: String = "Cash",
    val maskAadhaarInLists: Boolean = true,
    val weeklyRemindersEnabled: Boolean = true,
    val lastBackupMillis: Long = 0L
)
