package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WeeklyCollectDao {

    @Query("SELECT * FROM customers ORDER BY firstName ASC, lastName ASC")
    fun observeAllCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY firstName ASC, lastName ASC")
    suspend fun getAllCustomersOnce(): List<CustomerEntity>

    @Query("SELECT * FROM finance_accounts ORDER BY collectionDayNumber ASC, id ASC")
    fun observeAllAccounts(): Flow<List<FinanceAccountEntity>>

    @Query("SELECT * FROM finance_accounts ORDER BY id ASC")
    suspend fun getAllAccountsOnce(): List<FinanceAccountEntity>

    @Query("SELECT * FROM payments ORDER BY paymentDateEpochDay DESC, paymentTimeMillis DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY paymentDateEpochDay DESC, paymentTimeMillis DESC")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Query("SELECT * FROM agent_profile WHERE id = 1")
    fun observeAgentProfile(): Flow<AgentProfileEntity?>

    @Query("SELECT * FROM agent_profile WHERE id = 1")
    suspend fun getAgentProfileOnce(): AgentProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(customers: List<CustomerEntity>)

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomerById(customerId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: FinanceAccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<FinanceAccountEntity>)

    @Update
    suspend fun updateAccount(account: FinanceAccountEntity)

    @Query("DELETE FROM finance_accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Query("DELETE FROM payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgentProfile(profile: AgentProfileEntity)

    @Query("DELETE FROM payments")
    suspend fun clearPayments()

    @Query("DELETE FROM finance_accounts")
    suspend fun clearAccounts()

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Transaction
    suspend fun replaceAllData(
        customers: List<CustomerEntity>,
        accounts: List<FinanceAccountEntity>,
        payments: List<PaymentEntity>,
        profile: AgentProfileEntity?
    ) {
        clearPayments()
        clearAccounts()
        clearCustomers()
        if (customers.isNotEmpty()) insertCustomers(customers)
        if (accounts.isNotEmpty()) insertAccounts(accounts)
        if (payments.isNotEmpty()) insertPayments(payments)
        if (profile != null) upsertAgentProfile(profile)
    }
}
