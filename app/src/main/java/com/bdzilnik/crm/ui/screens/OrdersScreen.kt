package com.bdzilnik.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bdzilnik.crm.AppContainer
import com.bdzilnik.crm.data.local.DeliveryMethod
import com.bdzilnik.crm.data.local.OrderEntity
import com.bdzilnik.crm.data.local.OrderStatus
import com.bdzilnik.crm.data.local.OrderWithItems
import com.bdzilnik.crm.data.remote.NovaPoshtaRepository
import com.bdzilnik.crm.ui.components.CrmCard
import com.bdzilnik.crm.ui.components.CrmField
import com.bdzilnik.crm.ui.components.Divider
import com.bdzilnik.crm.ui.components.EmptyState
import com.bdzilnik.crm.ui.components.Fab
import com.bdzilnik.crm.ui.components.Pill
import com.bdzilnik.crm.ui.components.SegmentTabs
import com.bdzilnik.crm.ui.components.Tag
import com.bdzilnik.crm.ui.theme.Crm
import kotlinx.coroutines.launch

/** Запит на відкриття шторки замовлення: нове, редагування або повтор. */
data class FormRequest(val editId: Long? = null, val copyFromId: Long? = null)

@Composable
fun OrdersScreen(container: AppContainer) {
    val c = Crm.c
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val statuses = if (tab == 0) listOf(OrderStatus.ACTIVE) else listOf(OrderStatus.HISTORY, OrderStatus.CANCELLED)
    val flow = remember(tab) { container.orders.observe(statuses) }
    val orders by flow.collectAsStateWithLifecycle(emptyList())
    val blPhones by container.db.blacklistDao().observePhones().collectAsStateWithLifecycle(emptyList())

    var form by remember { mutableStateOf<FormRequest?>(null) }
    var ttnFor by remember { mutableStateOf<OrderEntity?>(null) }
    var deleteFor by remember { mutableStateOf<OrderEntity?>(null) }
    var trackMsg by remember { mutableStateOf<String?>(null) }
    var tracking by remember { mutableStateOf(false) }

    // F-02: оновлення статусів ТТН Нової Пошти; доставлені замовлення переходять в історію.
    fun refresh(silent: Boolean) {
        if (tracking) return
        tracking = true
        scope.launch {
            container.orders.refreshTracking()
                .onSuccess { n -> trackMsg = if (silent) null else if (n == 0) "Немає активних ТТН Нової Пошти" else "✅ Оновлено статусів: $n" }
                .onFailure { trackMsg = "📴 Немає з'єднання — показано останні збережені статуси" }
            tracking = false
        }
    }
    LaunchedEffect(Unit) { refresh(silent = true) }

    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) orders else orders.filter {
        it.order.customerName.lowercase().contains(q) ||
            it.order.clientPhone.contains(q.filter(Char::isDigit).ifEmpty { "\u0000" }) ||
            it.order.ttn.contains(q)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 15.dp, end = 15.dp, top = 15.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SegmentTabs(listOf("📦 Поточні", "🕰️ Історія"), tab) { tab = it }
                Spacer(Modifier.height(15.dp))
                CrmField(query, { query = it }, "🔍 Пошук (Ім'я, телефон, ТТН)...")
                if (tab == 0 && orders.any { it.order.ttn.isNotBlank() }) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(trackMsg ?: "", color = c.textMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Pill(if (tracking) "⏳ Оновлення..." else "🔄 Оновити статуси ТТН", c.blueSoft, c.blueText) { refresh(silent = false) }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        if (tab == 0) "📭" else "🕰️",
                        if (orders.isEmpty()) "Замовлень поки немає" else "Немає замовлень, які відповідають критеріям",
                    )
                }
            }
            items(filtered, key = { it.order.id }) { o ->
                OrderCard(
                    o = o,
                    isBlacklisted = o.order.clientPhone in blPhones,
                    isHistoryTab = tab == 1,
                    onComplete = { scope.launch { container.orders.setStatus(o.order.id, OrderStatus.HISTORY) } },
                    onCancel = { scope.launch { container.orders.setStatus(o.order.id, OrderStatus.CANCELLED) } },
                    onRestore = { scope.launch { container.orders.setStatus(o.order.id, OrderStatus.ACTIVE) } },
                    onRepeat = { form = FormRequest(copyFromId = o.order.id) },
                    onEdit = { form = FormRequest(editId = o.order.id) },
                    onDelete = { deleteFor = o.order },
                    onTtn = { ttnFor = o.order },
                )
            }
        }
        Fab(onClick = { form = FormRequest() }, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp))
    }

    form?.let { req -> OrderFormSheet(container, req, onDismiss = { form = null }) }

    ttnFor?.let { order ->
        var ttn by remember(order.id) { mutableStateOf(order.ttn) }
        AlertDialog(
            onDismissRequest = { ttnFor = null },
            containerColor = c.surface,
            title = { Text(if (order.ttn.isBlank()) "Додати ТТН" else "Змінити ТТН", color = c.text) },
            text = { CrmField(ttn, { ttn = it }, "Введіть номер накладної...", keyboardType = androidx.compose.ui.text.input.KeyboardType.Number) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.orders.setTtn(order.id, ttn.trim()) }
                    ttnFor = null
                }) { Text("Зберегти", color = c.green, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { ttnFor = null }) { Text("Скасувати", color = c.textMuted) } },
        )
    }

    deleteFor?.let { order ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            containerColor = c.surface,
            title = { Text("Видалити замовлення?", color = c.text) },
            text = { Text("${order.customerName}, ${formatTotal(order.totalUah, order.totalUsd)}. Дію не можна скасувати.", color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.orders.delete(order.id) }
                    deleteFor = null
                }) { Text("Видалити", color = c.redText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deleteFor = null }) { Text("Скасувати", color = c.textMuted) } },
        )
    }
}

@Composable
private fun OrderCard(
    o: OrderWithItems,
    isBlacklisted: Boolean,
    isHistoryTab: Boolean,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onRestore: () -> Unit,
    onRepeat: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTtn: () -> Unit,
) {
    val c = Crm.c
    val ord = o.order
    val cancelled = ord.status == OrderStatus.CANCELLED
    val border = when {
        cancelled -> c.border
        isBlacklisted -> c.redBorder
        ord.isUrgent -> c.urgentBorder
        else -> c.cardBorder
    }

    CrmCard(
        modifier = Modifier.alpha(if (cancelled) 0.75f else 1f),
        borderColor = border,
        background = if (cancelled) c.surfaceAlt else c.surface,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (isBlacklisted || cancelled || ord.isUrgent) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                        if (isBlacklisted) Tag("[ЧС]", c.redSoft, c.redText)
                        if (cancelled) Tag("🚫 Скасовано", c.greySoft, c.greyText)
                        if (ord.isUrgent) Tag("🔥 Терміново", c.orangeSoft, c.orangeText)
                    }
                }
                Text(ord.customerName, color = c.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Text(
                buildAnnotatedString {
                    if (ord.totalUah > 0 || ord.totalUsd == 0.0) withStyle(SpanStyle(color = c.orangeText)) { append("${ord.totalUah.fmt()} ₴") }
                    if (ord.totalUah > 0 && ord.totalUsd > 0) withStyle(SpanStyle(color = c.textMuted)) { append(" + ") }
                    if (ord.totalUsd > 0) withStyle(SpanStyle(color = c.greenText)) { append("${ord.totalUsd.fmt()} $") }
                },
                fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(start = 6.dp),
            )
        }
        Text(formatDateTime(ord.createdAt), color = c.textMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        Text(ord.clientPhone, color = c.textSecondary, fontSize = 12.sp)

        Column(Modifier.padding(vertical = 8.dp)) {
            o.items.forEach {
                Text("• ${it.name} (x${it.qty.fmt()}) — ${it.price.fmt()} ${currencySymbol(it.currency)}", color = c.text, fontSize = 13.sp, lineHeight = 20.sp)
            }
        }

        if (ord.comment.isNotBlank()) {
            Text(
                "💬 ${ord.comment}", color = c.orangeText, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp).clip(RoundedCornerShape(6.dp))
                    .background(c.orangeSoft).padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }

        Divider(Modifier.padding(top = 4.dp))
        Column(Modifier.padding(top = 8.dp)) {
            Text(if (ord.deliveryMethod == DeliveryMethod.UKRPOSHTA) "📫 Укрпошта" else "📦 Нова Пошта",
                color = c.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(ord.city.ifBlank { "Адресу не вказано" }, color = if (ord.city.isBlank()) c.textMuted else c.textSecondary, fontSize = 12.sp)
            if (ord.deliveryMethod == DeliveryMethod.UKRPOSHTA && ord.postIndex.isNotBlank()) {
                Text("Індекс: ${ord.postIndex}", color = c.textSecondary, fontSize = 12.sp)
            }
            if (ord.branch.isNotBlank()) {
                Text("${if (ord.addressType == "street") "🛣️ Вулиця:" else "🏢 Відділення:"} ${ord.branch}", color = c.textSecondary, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(10.dp))
        if (ord.ttn.isNotBlank()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.greenSoft)
                    .border(1.dp, c.green.copy(alpha = 0.35f), RoundedCornerShape(8.dp)).padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔎 ТТН: ${ord.ttn}", color = c.blueText, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Pill("✏️ Змінити", c.surface, c.text, border = c.border, onClick = onTtn)
                }
                val uri = LocalUriHandler.current
                val isNp = NovaPoshtaRepository.isNovaPoshtaTtn(ord.ttn)
                Text(
                    when {
                        ord.trackingStatus.isNotBlank() -> "🚚 ${ord.trackingStatus}"
                        isNp -> "⏳ Статус оновиться за наявності мережі"
                        else -> "📫 Відправлення Укрпошти — статус на сайті перевізника"
                    },
                    color = c.textMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    "🌐 Відкрити на сайті ${if (isNp) "Нової Пошти" else "Укрпошти"}",
                    color = c.blueText, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp).clickable { runCatching { uri.openUri(NovaPoshtaRepository.publicTrackingUrl(ord.ttn)) } },
                )
            }
        } else {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(c.surfaceAlt)
                    .border(1.dp, c.border, RoundedCornerShape(6.dp)).clickable(onClick = onTtn).padding(10.dp),
                contentAlignment = Alignment.Center,
            ) { Text("+ Додати ТТН", color = c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }

        Divider(Modifier.padding(top = 12.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            when {
                !isHistoryTab -> {
                    Pill("✅ Виконано", c.greenSoft, c.greenText, Modifier.weight(1f), onClick = onComplete)
                    Pill("🚫 Скасувати", c.greySoft, c.greyText, Modifier.weight(1f), border = c.border, onClick = onCancel)
                }
                cancelled -> Pill("↩️ Відновити", c.blueSoft, c.blueText, onClick = onRestore)
                else -> Pill("🔄 Повторити", c.blueSoft, c.blueText, onClick = onRepeat)
            }
            if (isHistoryTab) Spacer(Modifier.weight(1f))
            Pill("✏️", c.orangeSoft, c.orangeText, onClick = onEdit)
            Pill("🗑️", c.redSoft, c.redText, onClick = onDelete)
        }
    }
}
