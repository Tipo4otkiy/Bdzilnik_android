package com.bdzilnik.crm.data.repo

import androidx.room.withTransaction
import com.bdzilnik.crm.data.local.AppDatabase
import com.bdzilnik.crm.data.local.ClientEntity
import com.bdzilnik.crm.data.local.OrderEntity
import com.bdzilnik.crm.data.local.OrderItemEntity
import com.bdzilnik.crm.data.local.OrderStatus
import com.bdzilnik.crm.data.local.OrderWithItems
import com.bdzilnik.crm.data.remote.NovaPoshtaRepository
import kotlinx.coroutines.flow.Flow

class OrderRepository(private val db: AppDatabase, private val np: NovaPoshtaRepository) {

    fun observe(statuses: List<String>): Flow<List<OrderWithItems>> = db.orderDao().observeByStatuses(statuses)

    suspend fun get(id: Long): OrderWithItems? = db.orderDao().getWithItems(id)

    suspend fun inPeriod(from: Long, to: Long): List<OrderWithItems> = db.orderDao().inPeriodWithItems(from, to)

    suspend fun findClient(phone: String): ClientEntity? =
        Phone.normalize(phone)?.let { db.clientDao().get(it) }

    suspend fun suggestClients(input: String): List<ClientEntity> {
        val digits = input.filter { it.isDigit() }.let { if (it.startsWith("380")) it.drop(2) else it }
        return if (digits.length < 3) emptyList() else db.clientDao().suggestByPhone(digits)
    }

    suspend fun blacklistReason(phone: String): String? =
        Phone.normalize(phone)?.let { db.blacklistDao().find(it)?.reason }

    suspend fun setStatus(id: Long, status: String) = db.orderDao().setStatus(id, status)
    suspend fun setTtn(id: Long, ttn: String) = db.orderDao().setTtn(id, ttn.replace(" ", ""))
    suspend fun delete(id: Long) = db.orderDao().delete(id)

    fun observeClients(): Flow<List<ClientEntity>> = db.clientDao().observeAll()
    fun observeByClient(phone: String): Flow<List<OrderWithItems>> = db.orderDao().observeByClient(phone)
    fun observeBlacklistPhones(): Flow<List<String>> = db.blacklistDao().observePhones()

    /**
     * F-02: оновлює статуси доставки активних замовлень із ТТН Нової Пошти.
     * Доставлені замовлення автоматично переносяться в історію.
     * Без мережі повертає помилку, а збережений раніше статус лишається в базі.
     * @return кількість оновлених замовлень
     */
    suspend fun refreshTracking(): Result<Int> = runCatching {
        val candidates = db.orderDao().activeWithTtn().filter { NovaPoshtaRepository.isNovaPoshtaTtn(it.ttn) }
        var updated = 0
        for (o in candidates) {
            val t = np.track(o.ttn).getOrThrow()
            val text = when {
                t.notFound -> "Номер не знайдено (ще не зареєстровано)"
                else -> t.status
            }
            db.orderDao().setTracking(o.id, text)
            if (t.delivered) db.orderDao().setStatus(o.id, OrderStatus.HISTORY)
            updated++
        }
        updated
    }

    /**
     * F-01: зберігає нове (editingId == null) або відредаговане замовлення в Room
     * і оновлює/створює клієнта за номером телефону (дубль неможливий — телефон є PK).
     */
    suspend fun save(order: OrderEntity, items: List<OrderItemEntity>, editingId: Long? = null): Long {
        val phone = requireNotNull(Phone.normalize(order.clientPhone)) { "Некоректний номер телефону" }
        require(order.customerName.isNotBlank()) { "Заповніть телефон та ім'я!" }
        require(items.isNotEmpty()) { "Додайте хоча б один товар" }

        val totalUah = items.filter { it.currency == "UAH" }.sumOf { it.qty * it.price }
        val totalUsd = items.filter { it.currency == "USD" }.sumOf { it.qty * it.price }
        val prepared = order.copy(clientPhone = phone, totalUah = totalUah, totalUsd = totalUsd)

        return db.withTransaction {
            val id = if (editingId == null) {
                db.orderDao().insertWithItems(prepared, items)
            } else {
                val old = requireNotNull(db.orderDao().getWithItems(editingId)) { "Замовлення не знайдено" }.order
                db.orderDao().updateOrder(
                    prepared.copy(id = editingId, createdAt = old.createdAt, status = old.status, ttn = old.ttn, trackingStatus = old.trackingStatus)
                )
                db.orderDao().deleteItems(editingId)
                db.orderDao().insertItems(items.map { it.copy(id = 0, orderId = editingId) })
                editingId
            }
            upsertClient(phone, prepared)
            id
        }
    }

    private suspend fun upsertClient(phone: String, order: OrderEntity) {
        val existing = db.clientDao().get(phone)
        val name = order.customerName.trim()
        val aliases = buildSet {
            existing?.knownNames?.split('\n')?.filter { it.isNotBlank() }?.let(::addAll)
            existing?.name?.let(::add)
            add(name)
        } - name
        db.clientDao().upsert(
            ClientEntity(
                phone = phone,
                name = name,
                knownNames = aliases.joinToString("\n"),
                lastDeliveryMethod = order.deliveryMethod,
                lastCity = order.city,
                lastBranch = order.branch,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            )
        )
    }
}
