package com.bdzilnik.crm.data.local

import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Початкове наповнення локальної бази після першої інсталяції: 9 клієнтів,
 * 13 замовлень, 5 пресетів товарів і 2 записи чорного списку. Якщо в базі вже
 * є клієнти або замовлення, нічого не додається — повторний запуск не створює дублів.
 */
object InitialData {

    suspend fun populateIfEmpty(db: AppDatabase) {
        if (db.clientDao().all().isNotEmpty() || db.orderDao().allOrders().isNotEmpty()) return

        db.clientDao().insertAll(clients())
        db.presetDao().insertAll(presets())
        orders().forEach { (order, items) -> db.orderDao().insertWithItems(order, items) }
        db.blacklistDao().insertAll(blacklist())
    }

    /** Час у локальній зоні телефона, щоб дати на картках виглядали звично. */
    private fun time(month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, month, day, hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private fun clients() = listOf(
        ClientEntity(
            phone = "0671234455",
            name = "Олена Коваленко",
            knownNames = "Олена К.",
            lastDeliveryMethod = DeliveryMethod.UKRPOSHTA,
            lastCity = "м. Полтава - Полтавська обл.",
            lastBranch = "№12",
            createdAt = time(10, 6, 9, 15),
        ),
        ClientEntity(
            phone = "0509876543",
            name = "Олег Мельник",
            lastDeliveryMethod = DeliveryMethod.NOVA_POSHTA,
            lastCity = "м. Харків - Харківська обл.",
            lastBranch = "№245 (до 30 кг): вул. Сумська, 71",
            createdAt = time(12, 4, 13, 5),
        ),
        ClientEntity(
            phone = "0973334455",
            name = "Максим Лисенко",
            lastDeliveryMethod = DeliveryMethod.NOVA_POSHTA,
            lastCity = "м. Львів - Львівська обл.",
            lastBranch = "№7",
            createdAt = time(11, 18, 16, 20),
        ),
        ClientEntity(
            phone = "0935551122",
            name = "Ірина Шевчук",
            lastDeliveryMethod = DeliveryMethod.NOVA_POSHTA,
            lastCity = "м. Київ - Київська обл.",
            lastBranch = "Поштомат №3121",
            createdAt = time(11, 21, 10, 40),
        ),
        ClientEntity(
            phone = "0661112233",
            name = "Петро Бондар",
            lastDeliveryMethod = DeliveryMethod.UKRPOSHTA,
            lastCity = "с. Гончарівка - Полтавська обл.",
            lastBranch = "вул. Гончарна, 5",
            createdAt = time(11, 27, 13, 5),
        ),
        ClientEntity(
            phone = "0675558899",
            name = "Тетяна Мороз",
            lastDeliveryMethod = DeliveryMethod.NOVA_POSHTA,
            lastCity = "м. Дніпро - Дніпропетровська обл.",
            lastBranch = "№18",
            createdAt = time(10, 12, 11, 30),
        ),
        ClientEntity(
            phone = "0954447788",
            name = "Андрій Гончар",
            lastDeliveryMethod = DeliveryMethod.UKRPOSHTA,
            lastCity = "м. Одеса - Одеська обл.",
            lastBranch = "№36",
            createdAt = time(11, 2, 9, 45),
        ),
        ClientEntity(
            phone = "0682223344",
            name = "Наталія Кравець",
            lastDeliveryMethod = DeliveryMethod.NOVA_POSHTA,
            lastCity = "м. Вінниця - Вінницька обл.",
            lastBranch = "Поштомат №2043",
            createdAt = time(9, 28, 15, 10),
        ),
        ClientEntity(
            phone = "0997776655",
            name = "Сергій Павленко",
            lastDeliveryMethod = DeliveryMethod.NOVA_POSHTA,
            lastCity = "м. Запоріжжя - Запорізька обл.",
            lastBranch = "№5",
            createdAt = time(10, 19, 18, 25),
        ),
    )

    private fun presets() = listOf(
        PresetEntity(name = "Вулик дадан", price = 85.0, currency = "USD"),
        PresetEntity(name = "Мед акацієвий 1 л", price = 320.0, currency = "UAH"),
        PresetEntity(name = "Мед гречаний 1 л", price = 280.0, currency = "UAH"),
        PresetEntity(name = "Пилок 100 г", price = 120.0, currency = "UAH"),
        PresetEntity(name = "Настоянка", price = 95.0, currency = "UAH"),
    )

    private fun orders(): List<Pair<OrderEntity, List<OrderItemEntity>>> = listOf(
        // Поточні замовлення.
        OrderEntity(
            clientPhone = "0671234455",
            customerName = "Олена Коваленко",
            deliveryMethod = DeliveryMethod.UKRPOSHTA,
            addressType = "branch",
            city = "м. Полтава - Полтавська обл.",
            postIndex = "36000",
            branch = "№12",
            comment = "подзвонити перед",
            isUrgent = true,
            totalUah = 760.0,
            status = OrderStatus.ACTIVE,
            createdAt = time(12, 5, 10, 41),
        ) to listOf(
            OrderItemEntity(name = "Мед акацієвий 1 л", qty = 2.0, price = 320.0, currency = "UAH"),
            OrderItemEntity(name = "Пилок 100 г", qty = 1.0, price = 120.0, currency = "UAH"),
        ),
        OrderEntity(
            clientPhone = "0509876543",
            customerName = "Олег Мельник",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Харків - Харківська обл.",
            branch = "№245 (до 30 кг): вул. Сумська, 71",
            totalUah = 840.0,
            status = OrderStatus.ACTIVE,
            createdAt = time(12, 4, 13, 5),
        ) to listOf(
            OrderItemEntity(name = "Мед гречаний 1 л", qty = 3.0, price = 280.0, currency = "UAH"),
        ),
        OrderEntity(
            clientPhone = "0675558899",
            customerName = "Тетяна Мороз",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Дніпро - Дніпропетровська обл.",
            branch = "№18",
            totalUah = 760.0,
            status = OrderStatus.ACTIVE,
            createdAt = time(12, 7, 11, 20),
        ) to listOf(
            OrderItemEntity(name = "Мед акацієвий 1 л", qty = 2.0, price = 320.0, currency = "UAH"),
            OrderItemEntity(name = "Пилок 100 г", qty = 1.0, price = 120.0, currency = "UAH"),
        ),
        OrderEntity(
            clientPhone = "0954447788",
            customerName = "Андрій Гончар",
            deliveryMethod = DeliveryMethod.UKRPOSHTA,
            addressType = "branch",
            city = "м. Одеса - Одеська обл.",
            postIndex = "65000",
            branch = "№36",
            totalUah = 280.0,
            status = OrderStatus.ACTIVE,
            createdAt = time(12, 6, 15, 10),
        ) to listOf(
            OrderItemEntity(name = "Мед гречаний 1 л", qty = 1.0, price = 280.0, currency = "UAH"),
        ),

        // Історія: ці замовлення входять у період 01.12–05.12 для аналітики.
        OrderEntity(
            clientPhone = "0973334455",
            customerName = "Максим Лисенко",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Львів - Львівська обл.",
            branch = "№7",
            totalUah = 510.0,
            ttn = "20450000000003",
            trackingStatus = "Одержано",
            status = OrderStatus.HISTORY,
            createdAt = time(12, 3, 9, 20),
        ) to listOf(
            OrderItemEntity(name = "Мед акацієвий 1 л", qty = 1.0, price = 320.0, currency = "UAH"),
            OrderItemEntity(name = "Настоянка", qty = 2.0, price = 95.0, currency = "UAH"),
        ),
        OrderEntity(
            clientPhone = "0935551122",
            customerName = "Ірина Шевчук",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Київ - Київська обл.",
            branch = "Поштомат №3121",
            totalUsd = 85.0,
            ttn = "20450000000004",
            trackingStatus = "Одержано",
            status = OrderStatus.HISTORY,
            createdAt = time(12, 2, 18, 40),
        ) to listOf(
            OrderItemEntity(name = "Вулик дадан", qty = 1.0, price = 85.0, currency = "USD"),
        ),

        // Скасовані замовлення (в аналітиці не враховуються).
        OrderEntity(
            clientPhone = "0661112233",
            customerName = "Петро Бондар",
            deliveryMethod = DeliveryMethod.UKRPOSHTA,
            addressType = "street",
            city = "с. Гончарівка - Полтавська обл.",
            postIndex = "38164",
            branch = "вул. Гончарна, 5",
            comment = "Клієнт передумав",
            totalUsd = 85.0,
            status = OrderStatus.CANCELLED,
            createdAt = time(12, 1, 13, 5),
        ) to listOf(
            OrderItemEntity(name = "Вулик дадан", qty = 1.0, price = 85.0, currency = "USD"),
        ),
        OrderEntity(
            clientPhone = "0661112233",
            customerName = "Петро Бондар",
            deliveryMethod = DeliveryMethod.UKRPOSHTA,
            addressType = "street",
            city = "с. Гончарівка - Полтавська обл.",
            postIndex = "38164",
            branch = "вул. Гончарна, 5",
            comment = "Не вийшло на зв'язок",
            totalUsd = 170.0,
            status = OrderStatus.CANCELLED,
            createdAt = time(11, 27, 13, 5),
        ) to listOf(
            OrderItemEntity(name = "Вулик дадан", qty = 2.0, price = 85.0, currency = "USD"),
        ),
        OrderEntity(
            clientPhone = "0675558899",
            customerName = "Тетяна Мороз",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Дніпро - Дніпропетровська обл.",
            branch = "№18",
            comment = "Передумала після оформлення",
            totalUah = 320.0,
            status = OrderStatus.CANCELLED,
            createdAt = time(11, 29, 9, 40),
        ) to listOf(
            OrderItemEntity(name = "Мед акацієвий 1 л", qty = 1.0, price = 320.0, currency = "UAH"),
        ),

        // Давніші виконані замовлення.
        OrderEntity(
            clientPhone = "0671234455",
            customerName = "Олена Коваленко",
            deliveryMethod = DeliveryMethod.UKRPOSHTA,
            addressType = "branch",
            city = "м. Полтава - Полтавська обл.",
            postIndex = "36000",
            branch = "№12",
            totalUah = 560.0,
            ttn = "0503600011122",
            trackingStatus = "Одержано",
            status = OrderStatus.HISTORY,
            createdAt = time(11, 5, 13, 5),
        ) to listOf(
            OrderItemEntity(name = "Мед акацієвий 1 л", qty = 1.0, price = 320.0, currency = "UAH"),
            OrderItemEntity(name = "Пилок 100 г", qty = 2.0, price = 120.0, currency = "UAH"),
        ),
        OrderEntity(
            clientPhone = "0973334455",
            customerName = "Максим Лисенко",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Львів - Львівська обл.",
            branch = "№7",
            totalUah = 320.0,
            ttn = "20450000000008",
            trackingStatus = "Одержано",
            status = OrderStatus.HISTORY,
            createdAt = time(11, 18, 16, 20),
        ) to listOf(
            OrderItemEntity(name = "Мед акацієвий 1 л", qty = 1.0, price = 320.0, currency = "UAH"),
        ),
        OrderEntity(
            clientPhone = "0682223344",
            customerName = "Наталія Кравець",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Вінниця - Вінницька обл.",
            branch = "Поштомат №2043",
            totalUah = 190.0,
            ttn = "20450000000011",
            trackingStatus = "Одержано",
            status = OrderStatus.HISTORY,
            createdAt = time(11, 30, 12, 15),
        ) to listOf(
            OrderItemEntity(name = "Настоянка", qty = 2.0, price = 95.0, currency = "UAH"),
        ),
        OrderEntity(
            clientPhone = "0997776655",
            customerName = "Сергій Павленко",
            deliveryMethod = DeliveryMethod.NOVA_POSHTA,
            addressType = "branch",
            city = "м. Запоріжжя - Запорізька обл.",
            branch = "№5",
            totalUsd = 85.0,
            ttn = "20450000000012",
            trackingStatus = "Одержано",
            status = OrderStatus.HISTORY,
            createdAt = time(11, 28, 17, 45),
        ) to listOf(
            OrderItemEntity(name = "Вулик дадан", qty = 1.0, price = 85.0, currency = "USD"),
        ),
    )

    private fun blacklist() = listOf(
        BlacklistEntity(
            phone = "0661112233",
            reason = "не забрав посилку",
            addedAt = time(12, 2, 12, 0),
        ),
        BlacklistEntity(
            phone = "0631239876",
            reason = "шахрайство з передоплатою",
            addedAt = time(11, 29, 17, 40),
        ),
    )
}
