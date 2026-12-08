package com.bdzilnik.crm.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** Клієнт унікальний за номером телефону (10 цифр, 0XXXXXXXXX). */
@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey val phone: String,
    val name: String,
    /** Інші відомі імена клієнта (аліаси), розділені '\n'. */
    val knownNames: String = "",
    val lastDeliveryMethod: String = "",
    val lastCity: String = "",
    val lastBranch: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

object OrderStatus {
    const val ACTIVE = "active"
    const val HISTORY = "history"
    const val CANCELLED = "cancelled"
}

object DeliveryMethod {
    const val NOVA_POSHTA = "novaposhta"
    const val UKRPOSHTA = "ukrposhta"
}

@Entity(
    tableName = "orders",
    indices = [Index("clientPhone"), Index("createdAt")],
)
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientPhone: String,
    val customerName: String,
    val deliveryMethod: String = DeliveryMethod.NOVA_POSHTA,
    /** "branch" — відділення/поштомат, "street" — адресна доставка. */
    val addressType: String = "branch",
    val city: String = "",
    val postIndex: String = "",
    val branch: String = "",
    val comment: String = "",
    val isUrgent: Boolean = false,
    val totalUah: Double = 0.0,
    val totalUsd: Double = 0.0,
    val ttn: String = "",
    val status: String = OrderStatus.ACTIVE,
    val trackingStatus: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "order_items",
    foreignKeys = [ForeignKey(
        entity = OrderEntity::class,
        parentColumns = ["id"],
        childColumns = ["orderId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("orderId")],
)
data class OrderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long = 0,
    val name: String,
    val qty: Double,
    val price: Double,
    /** "UAH" або "USD". */
    val currency: String,
)

data class OrderWithItems(
    @Embedded val order: OrderEntity,
    @Relation(parentColumn = "id", entityColumn = "orderId")
    val items: List<OrderItemEntity>,
)

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Double,
    val currency: String,
)

/** Локальна копія глобального чорного списку з Firebase. */
@Entity(tableName = "blacklist")
data class BlacklistEntity(
    @PrimaryKey val phone: String,
    val reason: String = "",
    val addedAt: Long = System.currentTimeMillis(),
)
