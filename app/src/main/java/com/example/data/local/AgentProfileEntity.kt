package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "agent_profile")
data class AgentProfileEntity(
    @PrimaryKey val id: Int = 1,
    val agentName: String = DEFAULT_AGENT_NAME,
    val agentCode: String = "WC-AGT-042",
    val phoneNumber: String = "9876501234",
    /** Typed by the agent; no built-in area. */
    val branchArea: String = "",
    val defaultWeeks: Int = 20,
    val defaultPaymentMethod: String = "Cash",
    val maskAadhaarInLists: Boolean = true,
    val weeklyRemindersEnabled: Boolean = true,
    val lastBackupMillis: Long = 0L
) {
    companion object {
        /** Demo placeholder; replaced by the Google account name on sign-in (see repository). */
        const val DEFAULT_AGENT_NAME = "Rajesh Verma"
    }
}
