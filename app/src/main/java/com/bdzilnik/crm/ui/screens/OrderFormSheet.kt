package com.bdzilnik.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bdzilnik.crm.AppContainer
import com.bdzilnik.crm.data.local.ClientEntity
import com.bdzilnik.crm.data.local.DeliveryMethod
import com.bdzilnik.crm.data.local.OrderEntity
import com.bdzilnik.crm.data.local.OrderItemEntity
import com.bdzilnik.crm.data.remote.NpCity
import com.bdzilnik.crm.data.repo.Phone
import com.bdzilnik.crm.ui.components.CrmField
import com.bdzilnik.crm.ui.components.Divider
import com.bdzilnik.crm.ui.components.ModalHeader
import com.bdzilnik.crm.ui.components.PrimaryButton
import com.bdzilnik.crm.ui.components.SecondaryButton
import com.bdzilnik.crm.ui.components.ToggleBox
import com.bdzilnik.crm.ui.theme.Crm
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class ItemDraft(name: String = "", qty: String = "1", price: String = "", currency: String = "UAH") {
    var name by mutableStateOf(name)
    var qty by mutableStateOf(qty)
    var price by mutableStateOf(price)
    var currency by mutableStateOf(currency)
    val sum get() = (qty.replace(',', '.').toDoubleOrNull() ?: 0.0) * (price.replace(',', '.').toDoubleOrNull() ?: 0.0)
}

/**
 * «Шторка» нового замовлення (аналог #orderModal веб-версії) — F-01.
 * F-02: підказки населених пунктів і відділень із довідника Нової Пошти,
 * автопідстановка міста за індексом та індексу за містом.
 * Без мережі всі поля просто заповнюються вручну.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderFormSheet(container: AppContainer, req: FormRequest, onDismiss: () -> Unit) {
    val c = Crm.c
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } }

    var phone by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var delivery by remember { mutableStateOf(DeliveryMethod.UKRPOSHTA) }
    var city by remember { mutableStateOf("") }
    var postIndex by remember { mutableStateOf("") }
    var addressType by remember { mutableStateOf("branch") }
    var branch by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    var urgent by remember { mutableStateOf(false) }
    val items = remember { mutableStateListOf(ItemDraft()) }
    var blacklist by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<ClientEntity>>(emptyList()) }
    var pickedPhone by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var pickedCity by remember { mutableStateOf<NpCity?>(null) }
    var citySuggest by remember { mutableStateOf<List<NpCity>>(emptyList()) }
    var branchSuggest by remember { mutableStateOf<List<String>>(emptyList()) }
    var pickedBranch by remember { mutableStateOf<String?>(null) }
    var npHint by remember { mutableStateOf<String?>(null) }
    val np = container.novaPoshta
    val presets by container.db.presetDao().observeAll().collectAsStateWithLifecycle(emptyList())

    // Заповнення під час редагування / повтору.
    LaunchedEffect(req) {
        val src = (req.editId ?: req.copyFromId)?.let { container.orders.get(it) } ?: return@LaunchedEffect
        val o = src.order
        phone = o.clientPhone; pickedPhone = o.clientPhone; name = o.customerName
        delivery = o.deliveryMethod; city = o.city; pickedBranch = o.branch; postIndex = o.postIndex
        addressType = o.addressType; branch = o.branch; comment = o.comment; urgent = o.isUrgent
        items.clear()
        src.items.forEach { items.add(ItemDraft(it.name, it.qty.fmt(), it.price.fmt(), it.currency)) }
        if (items.isEmpty()) items.add(ItemDraft())
    }

    // Підказки клієнтів за номером і перевірка локального чорного списку (F-05).
    LaunchedEffect(phone) {
        suggestions = if (pickedPhone == phone) emptyList() else container.orders.suggestClients(phone)
        blacklist = Phone.normalize(phone)?.let { container.orders.blacklistReason(it) }
    }

    // F-02: пошук населеного пункту за назвою (≥2 символи, затримка 400 мс).
    LaunchedEffect(city) {
        if (city == pickedCity?.fullName || city.trim().length < 2) { citySuggest = emptyList(); return@LaunchedEffect }
        delay(400)
        np.searchCities(city).onSuccess { citySuggest = it; npHint = null }
            .onFailure { citySuggest = emptyList(); npHint = "📴 Довідник НП недоступний — введіть адресу вручну" }
    }

    // F-02: індекс → місто (якщо місто ще не вказане).
    LaunchedEffect(postIndex) {
        if (postIndex.length != 5 || city.isNotBlank()) return@LaunchedEffect
        delay(300)
        np.searchCities(postIndex, limit = 1).onSuccess { list ->
            list.firstOrNull()?.let { pickedCity = it; city = it.fullName }
        }
    }

    // F-02: відділення / поштомати НП в обраному місті.
    LaunchedEffect(branch, delivery, addressType, pickedCity) {
        val ref = pickedCity?.deliveryCityRef
        if (delivery != DeliveryMethod.NOVA_POSHTA || addressType != "branch" || ref.isNullOrBlank() ||
            branch == pickedBranch) { branchSuggest = emptyList(); return@LaunchedEffect }
        delay(400)
        np.warehouses(ref, branch).onSuccess { branchSuggest = it }.onFailure { branchSuggest = emptyList() }
    }

    fun pickCity(nc: NpCity) {
        pickedCity = nc; city = nc.fullName; citySuggest = emptyList()
        if (delivery == DeliveryMethod.UKRPOSHTA && postIndex.isBlank()) scope.launch {
            np.indexForCity(nc.settlementRef).onSuccess { idx -> if (idx != null && postIndex.isBlank()) postIndex = idx }
        }
    }

    val uah = items.filter { it.currency == "UAH" }.sumOf { it.sum }
    val usd = items.filter { it.currency == "USD" }.sumOf { it.sum }

    fun pick(cl: ClientEntity) {
        phone = cl.phone; pickedPhone = cl.phone; name = cl.name
        if (cl.lastDeliveryMethod.isNotBlank()) delivery = cl.lastDeliveryMethod
        if (city.isBlank()) city = cl.lastCity
        if (branch.isBlank()) branch = cl.lastBranch
        suggestions = emptyList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.border, width = 40.dp, height = 5.dp) },
    ) {
        Column(Modifier.fillMaxHeight(0.96f).imePadding().padding(horizontal = 20.dp)) {
            ModalHeader(if (req.editId != null) "Редагування замовлення" else "Нове замовлення", onClose = close)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {

                blacklist?.let { reason ->
                    Text(
                        "🚫 Увага! Клієнт у чорному списку." + if (reason.isNotBlank()) "\nПричина: $reason" else "",
                        color = c.redText, fontSize = 14.sp, lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.redSoft)
                            .border(1.dp, c.redBorder, RoundedCornerShape(8.dp)).padding(12.dp),
                    )
                }

                CrmField(phone, { phone = it }, "📞 Телефон (0671234455)", keyboardType = KeyboardType.Phone)
                if (suggestions.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(8.dp))
                    ) {
                        suggestions.forEachIndexed { i, cl ->
                            if (i > 0) Divider()
                            Column(Modifier.fillMaxWidth().clickable { pick(cl) }.padding(horizontal = 15.dp, vertical = 12.dp)) {
                                Text(cl.name, color = c.text, fontSize = 15.sp)
                                Text(cl.phone + if (cl.lastCity.isNotBlank()) " · ${cl.lastCity}" else "", color = c.textMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
                CrmField(name, { name = it }, "👤 Ім'я Прізвище")

                ToggleBox(
                    listOf(DeliveryMethod.UKRPOSHTA to "Укрпошта", DeliveryMethod.NOVA_POSHTA to "Нова Пошта"),
                    delivery,
                ) { delivery = it }
                CrmField(city, { city = it; if (it != pickedCity?.fullName) pickedCity = null }, "📍 Місто / Село")
                SuggestList(citySuggest.map { it.title to it.subtitle }) { pickCity(citySuggest[it]) }
                npHint?.let { Text(it, color = c.textMuted, fontSize = 12.sp) }
                if (delivery == DeliveryMethod.UKRPOSHTA) {
                    CrmField(postIndex, { postIndex = it.filter(Char::isDigit).take(5) }, "📮 Індекс (наприклад: 01001)", keyboardType = KeyboardType.Number)
                }
                ToggleBox(listOf("branch" to "🏢 Відділення", "street" to "🛣️ Вулиця"), addressType) { addressType = it }
                CrmField(branch, { branch = it }, if (addressType == "street") "Вулиця, будинок, квартира" else "Номер або назва відділення")
                SuggestList(branchSuggest.map { it to "" }) { i ->
                    branch = branchSuggest[i]; pickedBranch = branch; branchSuggest = emptyList()
                }

                Spacer(Modifier.height(6.dp))
                if (presets.isNotEmpty()) {
                    Text("📦 Мої товари — додати одним дотиком:", color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { p ->
                            Text(
                                "${p.name} · ${p.price.fmt()} ${currencySymbol(p.currency)}",
                                color = c.greenText, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(c.greenSoft)
                                    .clickable {
                                        val empty = items.firstOrNull { it.name.isBlank() }
                                        if (empty != null) { empty.name = p.name; empty.price = p.price.fmt(); empty.currency = p.currency }
                                        else items.add(ItemDraft(p.name, "1", p.price.fmt(), p.currency))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                items.forEachIndexed { i, it ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CrmField(it.name, { v -> it.name = v }, "Товар", Modifier.weight(2.2f))
                        CrmField(it.qty, { v -> it.qty = v }, "К-ть", Modifier.weight(0.9f), keyboardType = KeyboardType.Decimal)
                        CrmField(it.price, { v -> it.price = v }, "Ціна", Modifier.weight(1.3f), keyboardType = KeyboardType.Decimal)
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(c.surfaceAlt)
                                .border(1.dp, c.border, RoundedCornerShape(8.dp))
                                .clickable { it.currency = if (it.currency == "UAH") "USD" else "UAH" },
                            contentAlignment = Alignment.Center,
                        ) { Text(currencySymbol(it.currency), color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        Text(
                            "✕", color = c.redText, fontSize = 18.sp,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                .clickable { if (items.size > 1) items.removeAt(i) else { it.name = ""; it.price = ""; it.qty = "1" } }
                                .padding(6.dp),
                        )
                    }
                }
                SecondaryButton("+ Додати позицію", Modifier.fillMaxWidth(), fontSize = 14) { items.add(ItemDraft()) }

                Spacer(Modifier.height(4.dp))
                CrmField(comment, { comment = it }, "💬 Коментар до замовлення", singleLine = false)

                // .urgent-content
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 7.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (urgent) c.orangeSoft else c.surfaceAlt)
                        .border(2.dp, if (urgent) c.amber else c.border, RoundedCornerShape(10.dp))
                        .clickable { urgent = !urgent }.padding(15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (urgent) "✅" else "✖️", fontSize = 18.sp, modifier = Modifier.padding(end = 10.dp))
                    Text("🔥 ТЕРМІНОВЕ ЗАМОВЛЕННЯ", color = if (urgent) c.orangeText else c.textMuted, fontWeight = FontWeight.Bold)
                }

                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Разом:", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(formatTotal(uah, usd), color = c.amber, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                error?.let { Text(it, color = c.redText, fontSize = 14.sp) }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp, bottom = 30.dp)) {
                    SecondaryButton("Скасувати", Modifier.weight(1f), onClick = close)
                    PrimaryButton(if (saving) "⏳..." else "Зберегти", Modifier.weight(1f), enabled = !saving) {
                        saving = true
                        scope.launch {
                            runCatching {
                                container.orders.save(
                                    OrderEntity(
                                        clientPhone = phone, customerName = name.trim(), deliveryMethod = delivery,
                                        addressType = addressType, city = city.trim(),
                                        postIndex = if (delivery == DeliveryMethod.UKRPOSHTA) postIndex.trim() else "",
                                        branch = branch.trim(), comment = comment.trim(), isUrgent = urgent,
                                    ),
                                    items.filter { it.name.isNotBlank() }.map {
                                        OrderItemEntity(
                                            name = it.name.trim(),
                                            qty = it.qty.replace(',', '.').toDoubleOrNull() ?: 1.0,
                                            price = it.price.replace(',', '.').toDoubleOrNull() ?: 0.0,
                                            currency = it.currency,
                                        )
                                    },
                                    editingId = req.editId,
                                )
                            }.onSuccess { close() }.onFailure { error = it.message; saving = false }
                        }
                    }
                }
            }
        }
    }
}

/** Випадаючий список підказок під полем вводу (аналог .autocomplete-list веб-версії). */
@Composable
private fun SuggestList(items: List<Pair<String, String>>, onPick: (Int) -> Unit) {
    if (items.isEmpty()) return
    val c = Crm.c
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(8.dp))
    ) {
        items.take(8).forEachIndexed { i, (title, sub) ->
            if (i > 0) Divider()
            Column(Modifier.fillMaxWidth().clickable { onPick(i) }.padding(horizontal = 15.dp, vertical = 10.dp)) {
                Text(title, color = c.text, fontSize = 14.sp)
                if (sub.isNotBlank()) Text(sub, color = c.textMuted, fontSize = 12.sp)
            }
        }
    }
}
