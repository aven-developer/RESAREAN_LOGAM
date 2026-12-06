package com.scrapmetal.pro.data.local.dao

import androidx.room.*
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SupplierDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(supplier: SupplierEntity)

    @Update
    suspend fun update(supplier: SupplierEntity)

    @Delete
    suspend fun delete(supplier: SupplierEntity)

    @Query("""
        SELECT 
            id, name, phone, address, createdAt, syncStatus,
            (SELECT COUNT(*) FROM transactions WHERE supplierId = suppliers.id) as totalTransactions,
            (SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE supplierId = suppliers.id) as totalValue
        FROM suppliers 
        ORDER BY name ASC
    """)
    fun getAll(): Flow<List<SupplierEntity>>

    @Query("""
        SELECT 
            id, name, phone, address, createdAt, syncStatus,
            (SELECT COUNT(*) FROM transactions WHERE supplierId = suppliers.id) as totalTransactions,
            (SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE supplierId = suppliers.id) as totalValue
        FROM suppliers 
        WHERE id = :id
    """)
    suspend fun getById(id: String): SupplierEntity?

    @Query("""
        SELECT 
            id, name, phone, address, createdAt, syncStatus,
            (SELECT COUNT(*) FROM transactions WHERE supplierId = suppliers.id) as totalTransactions,
            (SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE supplierId = suppliers.id) as totalValue
        FROM suppliers 
        WHERE name LIKE '%' || :query || '%' 
        ORDER BY name ASC
    """)
    fun searchByName(query: String): Flow<List<SupplierEntity>>

    @Query("""
        SELECT 
            id, name, phone, address, createdAt, syncStatus,
            (SELECT COUNT(*) FROM transactions WHERE supplierId = suppliers.id) as totalTransactions,
            (SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE supplierId = suppliers.id) as totalValue
        FROM suppliers 
        ORDER BY totalValue DESC 
        LIMIT :limit
    """)
    fun getTopSuppliers(limit: Int): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE syncStatus = :status")
    suspend fun getPendingSuppliers(status: String = "PENDING"): List<SupplierEntity>

    @Query("""
        SELECT 
            id, name, phone, address, createdAt, syncStatus,
            (SELECT COUNT(*) FROM transactions WHERE supplierId = suppliers.id) as totalTransactions,
            (SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE supplierId = suppliers.id) as totalValue
        FROM suppliers 
        WHERE id = :id
    """)
    fun getByIdFlow(id: String): Flow<SupplierEntity?>
}
