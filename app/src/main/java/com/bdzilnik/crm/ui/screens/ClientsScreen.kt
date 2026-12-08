package com.bdzilnik.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import com.bdzilnik.crm.data.local.ClientEntity
import com.bdzilnik.crm.data.local.OrderStatus
import com.bdzilnik.crm.ui.components.Divider
import com.bdzilnik.crm.ui.components.ModalHeader
import com.bdzilnik.crm.ui.components.SecondaryButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bdzilnik.crm.AppContainer
import com.bdzilnik.crm.data.local.DeliveryMethod
import com.bdzilnik.crm.ui.components.CrmCard
import com.bdzilnik.crm.ui.components.CrmField
import com.bdzilnik.crm.ui.components.EmptyState
import com.bdzilnik.crm.ui.components.Tag
import com.bdzilnik.crm.ui.theme.Crm

/** «👥 Моя база клієнтів» з веб-версії. */
@Composable
fun ClientsScreen(container: AppContainer) {
    val c = Crm.c
    var query by rememberSaveable { mutableStateOf("") }
    val clients by container.db.clientDao().observeAll().collectAsStateWithLifecycle(emptyList())
    val blPhones by container.db.blacklistDao().observePhones().collectAsStateWithLifecycle(emptyList())
    var opened by remember { mutableStateOf<ClientEntity?>(null) }
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) clients else clients.filter {
        it.name.lowercase().contains(q) || it.knownNames.lowercase().contains(q) ||
            (q.any(Char::isDigit) && it.phone.contains(q.filter(Char::isDigit)))
    }

    LazyColumn(contentPadding = PaddingValues(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { CrmField(query, { query = it }, "🔍 Пошук клієнта...") }
        if (filtered.isEmpty()) item { EmptyState("👥", if (clients.isEmpty()) "Клієнтів поки немає.\nВони з'являться після першого замовлення." else "Нікого не знайдено") }
        items(filtered, key = { it.phone }) { cl ->
            val bl = cl.phone in blPhones
            CrmCard(
                borderColor = if (bl) c.redBorder else c.cardBorder, borderWidth = if (bl) 2.dp else 1.dp,
                modifier = Modifier.clickable { opened = cl },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (bl) { Tag("[ЧС]", c.redSoft, c.redText); Spacer(Modifier.width(6.dp)) }
                    Text("👤 ${cl.name}", color = c.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Text("📞 ${cl.phone}", color = c.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                if (cl.knownNames.isNotBlank()) {
                    Text("Інші імена: ${cl.knownNames.replace("\n", ", ")}", color = c.textMuted, fontSize = 12.sp)
                }
                if (cl.lastCity.isNotBlank() || cl.lastBranch.isNotBlank()) {
                    val method = if (cl.lastDeliveryMethod == DeliveryMethod.UKRPOSHTA) "📫 Укрпошта" else "📦 Нова Пошта"
                    Text(
                        listOf(method, cl.lastCity, cl.lastBranch).filter { it.isNotBlank() }.joinToString(" · "),
                        color = c.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
    opened?.let { cl -> ClientSheet(container, cl, cl.phone in blPhones) { opened = null } }
}

/** Картка клієнта (ТЗ п. 2.1): контакти, псевдоніми, статистика та історія замовлень. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClientSheet(container: AppContainer, cl: ClientEntity, isBlacklisted: Boolean, onDismiss: () -> Unit) {
    val c = Crm.c
    val flow = remember(cl.phone) { container.orders.observeByClient(cl.phone) }
    val orders by flow.collectAsStateWithLifecycle(emptyList())
    var blDialog by remember { mutableStateOf(false) }
    val done = orders.filter { it.order.status != OrderStatus.CANCELLED }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.border, width = 40.dp, height = 5.dp) },
    ) {
        LazyColumn(
            Modifier.fillMaxHeight(0.9f).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 30.dp),
        ) {
            item {
                ModalHeader("👤 ${cl.name}", onClose = onDismiss)
                if (isBlacklisted) {
                    Text(
                        "🚫 Клієнт у чорному списку", color = c.redText, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.redSoft).padding(10.dp),
                    )
                    Spacer(Modifier.padding(4.dp))
                }
                Text("📞 ${cl.phone}", color = c.text, fontSize = 15.sp)
                if (cl.knownNames.isNotBlank()) Text("Також відомий як: ${cl.knownNames.replace('\n', ',')}", color = c.textMuted, fontSize = 13.sp)
                if (cl.lastCity.isNotBlank()) Text("📍 Остання адреса: ${listOf(cl.lastCity, cl.lastBranch).filter { it.isNotBlank() }.joinToString(", ")}", color = c.textSecondary, fontSize = 13.sp)
                Text("🗓️ Клієнт з ${formatDateTime(cl.createdAt).substringBefore(',')}", color = c.textSecondary, fontSize = 13.sp)
                Spacer(Modifier.padding(4.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.greenSoft).padding(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Замовлень", color = c.textMuted, fontSize = 12.sp)
                        Text("${done.size}", color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Column(Modifier.weight(2f)) {
                        Text("Сума покупок", color = c.textMuted, fontSize = 12.sp)
                        Text(formatTotal(done.sumOf { it.order.totalUah }, done.sumOf { it.order.totalUsd }), color = c.greenText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
                if (!isBlacklisted) {
                    Spacer(Modifier.padding(4.dp))
                    SecondaryButton("🚫 Додати в чорний список", Modifier.fillMaxWidth(), bg = c.redSoft, fg = c.redText, border = c.redBorder, fontSize = 14) { blDialog = true }
                }
                Spacer(Modifier.padding(4.dp))
                Text("📜 Історія замовлень", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (orders.isEmpty()) Text("Замовлень немає", color = c.textMuted, fontSize = 13.sp)
            }
            items(orders, key = { it.order.id }) { o ->
                val st = when (o.order.status) {
                    OrderStatus.ACTIVE -> "📦 Поточне"
                    OrderStatus.CANCELLED -> "🚫 Скасовано"
                    else -> "✅ Виконано"
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.surfaceAlt).padding(10.dp)
                ) {
                    Row {
                        Text(formatDateTime(o.order.createdAt), color = c.textMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(st, color = c.textSecondary, fontSize = 12.sp)
                    }
                    o.items.forEach { Text("• ${it.name} (x${it.qty.fmt()}) — ${it.price.fmt()} ${currencySymbol(it.currency)}", color = c.text, fontSize = 13.sp) }
                    Text(formatTotal(o.order.totalUah, o.order.totalUsd), color = c.amber, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (o.order.ttn.isNotBlank()) Text("ТТН: ${o.order.ttn}", color = c.blueText, fontSize = 12.sp)
                }
            }
        }
    }
    if (blDialog) BlacklistDialog(container, cl.phone, cl.name) { blDialog = false }
}
