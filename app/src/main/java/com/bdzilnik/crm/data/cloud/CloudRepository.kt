package com.bdzilnik.crm.data.cloud

import androidx.room.withTransaction
import com.bdzilnik.crm.data.local.AppDatabase
import com.bdzilnik.crm.data.local.BlacklistEntity
import com.bdzilnik.crm.data.local.ClientEntity
import com.bdzilnik.crm.data.local.OrderEntity
import com.bdzilnik.crm.data.local.OrderItemEntity
import com.bdzilnik.crm.data.local.PresetEntity
import com.bdzilnik.crm.data.remote.Network
import com.bdzilnik.crm.data.repo.Phone
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class BackupInfo(val createdAt: Long, val orders: Int, val clients: Int, val presets: Int)

/**
 * Хмарна частина застосунку (Firebase).
 * Згідно з ТЗ у Firebase зберігаються лише резервні копії (F-04)
 * та глобальний чорний список (F-05); основне джерело даних — Room.
 *
 * Структура Firestore:
 *  backups/{uid}                      — метадані копії
 *  backups/{uid}/orders/{orderId}     — замовлення разом із позиціями
 *  backups/{uid}/clients/{phone}
 *  backups/{uid}/presets/{presetId}
 *  blacklist/{phone}                  — запис глобального чорного списку
 */
class CloudRepository(private val db: AppDatabase) {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val fs by lazy { FirebaseFirestore.getInstance() }

    /** Чи є активний обліковий запис (потрібен для резервних копій і синхронізації). */
    val signedIn: Boolean get() = auth.currentUser != null

    // ---------------- Автентифікація ----------------

    val user: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = Network.call {
        require(email.isNotBlank() && password.isNotBlank()) { "Введіть email і пароль" }
        auth.signInWithEmailAndPassword(email.trim(), password).await(); Unit
    }.mapError()

    suspend fun register(email: String, password: String): Result<Unit> = Network.call {
        require(email.isNotBlank() && password.isNotBlank()) { "Введіть email і пароль" }
        auth.createUserWithEmailAndPassword(email.trim(), password).await(); Unit
    }.mapError()

    fun signOut() = auth.signOut()

    private fun uid(): String = auth.currentUser?.uid ?: error("Спочатку увійдіть в обліковий запис")

    // ---------------- F-04: резервна копія ----------------

    suspend fun lastBackup(): Result<BackupInfo?> = Network.call {
        val snap = fs.collection("backups").document(uid()).get(Source.SERVER).await()
        if (!snap.exists()) null else BackupInfo(
            snap.getLong("createdAt") ?: 0, snap.int("orders"), snap.int("clients"), snap.int("presets"),
        )
    }.mapError()

    /** Створює (перезаписує) резервну копію локальної бази в Firestore. */
    suspend fun backup(): Result<BackupInfo> = Network.call(timeoutMs = 60_000) {
        val root = fs.collection("backups").document(uid())
        val orders = db.orderDao().allOrders()
        val itemsByOrder = db.orderDao().allItems().groupBy { it.orderId }
        val clients = db.clientDao().all()
        val presets = db.presetDao().all()

        // Попередня копія видаляється, щоб відновлення давало точний стан.
        listOf("orders", "clients", "presets").forEach { clearCollection(root.collection(it)) }

        val writes = buildList<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any?>>> {
            orders.forEach { add(root.collection("orders").document(it.id.toString()) to it.toMap(itemsByOrder[it.id].orEmpty())) }
            clients.forEach { add(root.collection("clients").document(it.phone) to it.toMap()) }
            presets.forEach { add(root.collection("presets").document(it.id.toString()) to it.toMap()) }
        }
        writes.chunked(400).forEach { chunk ->
            val batch = fs.batch()
            chunk.forEach { (ref, data) -> batch.set(ref, data) }
            batch.commit().await()
        }
        val info = BackupInfo(System.currentTimeMillis(), orders.size, clients.size, presets.size)
        root.set(
            mapOf("createdAt" to info.createdAt, "orders" to info.orders, "clients" to info.clients, "presets" to info.presets),
            SetOptions.merge(),
        ).await()
        info
    }.mapError()

    /** Повертає локальну базу до стану на момент створення копії. */
    suspend fun restore(): Result<BackupInfo> = Network.call(timeoutMs = 60_000) {
        val root = fs.collection("backups").document(uid())
        val meta = root.get(Source.SERVER).await()
        if (!meta.exists()) error("Резервної копії для цього облікового запису ще немає")

        val orderDocs = root.collection("orders").get(Source.SERVER).await().documents
        val orders = orderDocs.map { it.toOrder() }
        val items = orderDocs.flatMap { it.toItems() }
        val clients = root.collection("clients").get(Source.SERVER).await().documents.map { it.toClient() }
        val presets = root.collection("presets").get(Source.SERVER).await().documents.map { it.toPreset() }

        db.withTransaction {
            db.orderDao().clearOrders() // позиції видаляються каскадно
            db.clientDao().clear()
            db.presetDao().clear()
            db.orderDao().insertOrdersRaw(orders)
            db.orderDao().insertItemsRaw(items)
            db.clientDao().insertAll(clients)
            db.presetDao().insertAll(presets)
        }
        BackupInfo(meta.getLong("createdAt") ?: 0, orders.size, clients.size, presets.size)
    }.mapError()

    private suspend fun clearCollection(col: CollectionReference) {
        val docs = col.get(Source.SERVER).await().documents
        docs.chunked(400).forEach { chunk ->
            val batch = fs.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    // ---------------- F-05: глобальний чорний список ----------------

    /** Завантажує глобальний список із Firebase і замінює ним локальну копію. */
    suspend fun syncBlacklist(): Result<Int> = Network.call {
        uid()
        val docs = fs.collection("blacklist").get(Source.SERVER).await().documents
        val items = docs.mapNotNull { d ->
            val phone = Phone.normalize(d.id) ?: return@mapNotNull null
            BlacklistEntity(phone, d.getString("reason").orEmpty(), d.getLong("createdAt") ?: System.currentTimeMillis())
        }
        db.blacklistDao().replaceAll(items)
        items.size
    }.mapError()

    /** Додає порушника до глобального списку (і одразу до локальної копії). */
    suspend fun addToBlacklist(rawPhone: String, name: String, reason: String): Result<Unit> = Network.call {
        val phone = Phone.normalize(rawPhone) ?: error("Введіть коректний номер телефону (10 цифр)")
        require(reason.isNotBlank()) { "Обов'язково вкажіть причину" }
        val user = auth.currentUser ?: error("Спочатку увійдіть в обліковий запис")
        val now = System.currentTimeMillis()
        fs.collection("blacklist").document(phone).set(
            mapOf(
                "phone" to rawPhone.trim(), "cleanPhone" to phone, "name" to name.ifBlank { "Невідомий" },
                "reason" to reason.trim(), "addedBy" to user.uid,
                "addedByName" to (user.email?.substringBefore('@') ?: ""), "createdAt" to now,
            )
        ).await()
        db.blacklistDao().insertAll(listOf(BlacklistEntity(phone, reason.trim(), now)))
    }.mapError()

    // ---------------- Перетворення ----------------

    private fun OrderEntity.toMap(items: List<OrderItemEntity>) = mapOf(
        "id" to id, "clientPhone" to clientPhone, "customerName" to customerName,
        "deliveryMethod" to deliveryMethod, "addressType" to addressType, "city" to city,
        "postIndex" to postIndex, "branch" to branch, "comment" to comment, "isUrgent" to isUrgent,
        "totalUah" to totalUah, "totalUsd" to totalUsd, "ttn" to ttn, "status" to status,
        "trackingStatus" to trackingStatus, "createdAt" to createdAt,
        "items" to items.map { mapOf("name" to it.name, "qty" to it.qty, "price" to it.price, "currency" to it.currency) },
    )

    private fun ClientEntity.toMap() = mapOf(
        "phone" to phone, "name" to name, "knownNames" to knownNames, "lastDeliveryMethod" to lastDeliveryMethod,
        "lastCity" to lastCity, "lastBranch" to lastBranch, "createdAt" to createdAt,
    )

    private fun PresetEntity.toMap() = mapOf("id" to id, "name" to name, "price" to price, "currency" to currency)

    private fun DocumentSnapshot.int(key: String) = (getLong(key) ?: 0L).toInt()
    private fun DocumentSnapshot.str(key: String) = getString(key).orEmpty()
    private fun DocumentSnapshot.dbl(key: String) = getDouble(key) ?: 0.0

    private fun DocumentSnapshot.toOrder() = OrderEntity(
        id = getLong("id") ?: id.toLong(), clientPhone = str("clientPhone"), customerName = str("customerName"),
        deliveryMethod = str("deliveryMethod"), addressType = str("addressType").ifBlank { "branch" }, city = str("city"),
        postIndex = str("postIndex"), branch = str("branch"), comment = str("comment"),
        isUrgent = getBoolean("isUrgent") ?: false, totalUah = dbl("totalUah"), totalUsd = dbl("totalUsd"),
        ttn = str("ttn"), status = str("status").ifBlank { "active" }, trackingStatus = str("trackingStatus"),
        createdAt = getLong("createdAt") ?: 0,
    )

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toItems(): List<OrderItemEntity> {
        val orderId = getLong("id") ?: id.toLong()
        return (get("items") as? List<Map<String, Any?>>).orEmpty().map {
            OrderItemEntity(
                orderId = orderId, name = it["name"] as? String ?: "",
                qty = (it["qty"] as? Number)?.toDouble() ?: 1.0,
                price = (it["price"] as? Number)?.toDouble() ?: 0.0,
                currency = it["currency"] as? String ?: "UAH",
            )
        }
    }

    private fun DocumentSnapshot.toClient() = ClientEntity(
        phone = str("phone").ifBlank { id }, name = str("name"), knownNames = str("knownNames"),
        lastDeliveryMethod = str("lastDeliveryMethod"), lastCity = str("lastCity"), lastBranch = str("lastBranch"),
        createdAt = getLong("createdAt") ?: 0,
    )

    private fun DocumentSnapshot.toPreset() = PresetEntity(
        id = getLong("id") ?: 0, name = str("name"), price = dbl("price"), currency = str("currency").ifBlank { "UAH" },
    )
}

/** Перекладає типові помилки Firebase на зрозумілі повідомлення. */
private fun <T> Result<T>.mapError(): Result<T> = recoverCatching { e ->
    val m = e.message.orEmpty()
    throw IllegalStateException(
        when {
            "CONFIGURATION_NOT_FOUND" in m -> "У проєкті Firebase не ввімкнено вхід за email/паролем (Authentication → Sign-in method)"
            "PERMISSION_DENIED" in m && "Firestore API" in m -> "У проєкті Firebase ще не створено базу Cloud Firestore"
            "PERMISSION_DENIED" in m -> "Доступ заборонено правилами Firestore"
            "password is invalid" in m || "INVALID_LOGIN_CREDENTIALS" in m || "credential is incorrect" in m -> "Невірний email або пароль"
            "already in use" in m -> "Цей email уже зареєстровано — увійдіть"
            "empty or null" in m -> "Введіть email і пароль"
            "badly formatted" in m -> "Некоректний email"
            "at least 6" in m || "WEAK_PASSWORD" in m -> "Пароль має містити щонайменше 6 символів"
            "network" in m.lowercase() || "тайм-аут" in m || "UNAVAILABLE" in m -> "Немає з'єднання з Firebase"
            else -> m.ifBlank { "Невідома помилка" }
        }
    )
}
