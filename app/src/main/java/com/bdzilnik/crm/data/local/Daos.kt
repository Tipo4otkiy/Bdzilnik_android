package com.bdzilnik.crm.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Transaction
    @Query("SELECT * FROM orders WHERE status IN (:statuses) ORDER BY createdAt DESC")
    fun observeByStatuses(statuses: List<String>): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE clientPhone = :phone ORDER BY createdAt DESC")
    fun observeByClient(phone: String): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun getWithItems(id: Long): OrderWithItems?

    @Transaction
    @Query("SELECT * FROM orders WHERE createdAt BETWEEN :from AND :to AND status != 'cancelled'")
    suspend fun inPeriodWithItems(from: Long, to: Long): List<OrderWithItems>

    @androidx.room.Update
    suspend fun updateOrder(order: OrderEntity)

    @Query("DELETE FROM order_items WHERE orderId = :orderId")
    suspend fun deleteItems(orderId: Long)

    @Query("DELETE FROM orders WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertOrder(order: OrderEntity): Long

    @Insert
    suspend fun insertItems(items: List<OrderItemEntity>)

    @Transaction
    suspend fun insertWithItems(order: OrderEntity, items: List<OrderItemEntity>): Long {
        val id = insertOrder(order)
        insertItems(items.map { it.copy(id = 0, orderId = id) })
        return id
    }

    @Query("UPDATE orders SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)

    @Query("UPDATE orders SET ttn = :ttn, trackingStatus = '' WHERE id = :id")
    suspend fun setTtn(id: Long, ttn: String)

    @Query("UPDATE orders SET trackingStatus = :tracking WHERE id = :id")
    suspend fun setTracking(id: Long, tracking: String)

    /** Активні замовлення з ТТН — кандидати на оновлення статусу доставки. */
    @Query("SELECT * FROM orders WHERE ttn != '' AND status = 'active'")
    suspend fun activeWithTtn(): List<OrderEntity>

    // --- Резервне копіювання (F-04) ---
    @Query("SELECT * FROM orders") suspend fun allOrders(): List<OrderEntity>
    @Query("SELECT * FROM order_items") suspend fun allItems(): List<OrderItemEntity>
    @Query("DELETE FROM orders") suspend fun clearOrders()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertOrdersRaw(orders: List<OrderEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertItemsRaw(items: List<OrderItemEntity>)
}

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients WHERE phone = :phone")
    suspend fun get(phone: String): ClientEntity?

    @Query("SELECT * FROM clients WHERE phone LIKE :digits || '%' ORDER BY name LIMIT 5")
    suspend fun suggestByPhone(digits: String): List<ClientEntity>

    @Upsert
    suspend fun upsert(client: ClientEntity)

    @Query("SELECT * FROM clients") suspend fun all(): List<ClientEntity>
    @Query("DELETE FROM clients") suspend fun clear()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<ClientEntity>)
}

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PresetEntity>>

    @Upsert
    suspend fun upsert(preset: PresetEntity)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM presets") suspend fun all(): List<PresetEntity>
    @Query("DELETE FROM presets") suspend fun clear()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<PresetEntity>)
}

@Dao
interface BlacklistDao {
    @Query("SELECT * FROM blacklist WHERE phone = :phone")
    suspend fun find(phone: String): BlacklistEntity?

    @Query("SELECT COUNT(*) FROM blacklist")
    fun observeCount(): Flow<Int>

    @Query("SELECT phone FROM blacklist")
    fun observePhones(): Flow<List<String>>

    @Query("SELECT * FROM blacklist ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<BlacklistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BlacklistEntity>)

    @Query("DELETE FROM blacklist")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(items: List<BlacklistEntity>) {
        clear()
        insertAll(items)
    }
}
