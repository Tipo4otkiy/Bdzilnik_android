package com.bdzilnik.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdzilnik.crm.AppContainer
import com.bdzilnik.crm.data.remote.Network
import com.bdzilnik.crm.ui.components.CrmCard
import com.bdzilnik.crm.ui.components.Divider
import com.bdzilnik.crm.ui.components.SecondaryButton
import com.bdzilnik.crm.ui.components.ToggleBox
import com.bdzilnik.crm.ui.theme.Crm
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private data class Stats(
    val count: Int,
    val uah: Double,
    val usd: Double,
    val items: List<Triple<String, Double, Pair<Double, Double>>>,
)

private sealed interface ConvertResult {
    data class Ok(val total: Double, val symbol: String, val rate: Double, val date: String, val offline: Boolean, val uah: Double, val usd: Double) : ConvertResult
    data class Fail(val msg: String) : ConvertResult
}

private val dayFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** «📊 Статистика продажів» + конвертація за курсом НБУ (F-03). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(container: AppContainer) {
    val c = Crm.c
    val scope = rememberCoroutineScope()
    var from by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(LocalDate.now()) }
    var picking by remember { mutableStateOf<Int?>(null) } // 0 = from, 1 = to
    var stats by remember { mutableStateOf<Stats?>(null) }
    var currency by remember { mutableStateOf("UAH") }
    var convert by remember { mutableStateOf<ConvertResult?>(null) }
    var loading by remember { mutableStateOf(false) }

    suspend fun load(): Stats {
        val zone = ZoneId.systemDefault()
        val orders = container.orders.inPeriod(
            from.atStartOfDay(zone).toInstant().toEpochMilli(),
            to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1,
        )
        val map = linkedMapOf<String, Triple<Double, Double, Double>>() // qty, uah, usd
        orders.flatMap { it.items }.forEach { i ->
            val (q, u, d) = map[i.name] ?: Triple(0.0, 0.0, 0.0)
            map[i.name] = if (i.currency == "USD") Triple(q + i.qty, u, d + i.qty * i.price) else Triple(q + i.qty, u + i.qty * i.price, d)
        }
        return Stats(
            orders.size, orders.sumOf { it.order.totalUah }, orders.sumOf { it.order.totalUsd },
            map.entries.sortedByDescending { it.value.first }.map { Triple(it.key, it.value.first, it.value.second to it.value.third) },
        )
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
        CrmCard(borderWidth = 1.dp) {
            Text("📊 Статистика продажів", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("З дати:" to from, "По дату:" to to).forEachIndexed { i, (label, d) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, color = c.textSecondary, fontSize = 12.sp)
                        Text(
                            "📅 ${d.format(dayFmt)}", color = c.text, fontSize = 15.sp,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(8.dp))
                                .background(c.surface).border(1.dp, c.border, RoundedCornerShape(8.dp))
                                .clickable { picking = i }.padding(10.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton("📋 Підрахувати підсумки", Modifier.fillMaxWidth(), bg = c.yellowSoft, fg = c.yellowText, border = c.yellowText.copy(alpha = 0.4f)) {
                scope.launch { stats = load(); convert = null }
            }

            stats?.let { s ->
                Spacer(Modifier.height(12.dp))
                if (s.count == 0) {
                    Text("За цей період немає замовлень.", color = c.textMuted)
                } else {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.surfaceAlt)
                            .border(1.dp, c.border, RoundedCornerShape(8.dp)).padding(12.dp)
                    ) {
                        Text("💰 Загальний дохід (${s.count} замовл.):", color = c.textSecondary, fontSize = 13.sp)
                        Text(buildAnnotatedString {
                            if (s.uah > 0) withStyle(SpanStyle(color = c.orangeText)) { append("${s.uah.fmt()} ₴") }
                            if (s.uah > 0 && s.usd > 0) withStyle(SpanStyle(color = c.textMuted)) { append("  +  ") }
                            if (s.usd > 0) withStyle(SpanStyle(color = c.greenText)) { append("${s.usd.fmt()} $") }
                        }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("📦 Продано товарів:", color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    s.items.forEach { (name, qty, sums) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(name, color = c.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("${qty.fmt()} шт. · ${formatTotal(sums.first, sums.second)}", color = c.textSecondary, fontSize = 13.sp)
                        }
                        Divider()
                    }
                }
            }

            Divider(Modifier.padding(vertical = 12.dp))
            Text("💱 Конвертувати і підсумувати за обраний період:", color = c.textSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            ToggleBox(listOf("UAH" to "У гривнях (₴)", "USD" to "У доларах ($)"), currency) { currency = it }
            Spacer(Modifier.height(8.dp))
            SecondaryButton(if (loading) "⏳ Завантажуємо курс..." else "💱 Конвертувати", Modifier.fillMaxWidth(),
                bg = c.greenSoft, fg = c.greenText, border = c.green.copy(alpha = 0.4f), fontSize = 14) {
                if (loading) return@SecondaryButton
                loading = true
                scope.launch {
                    val s = stats ?: load().also { stats = it }
                    // Курс НБУ з мережі; без мережі — останній збережений (ТЗ F-03).
                    val online = Network.call { Network.nbu.rate("USD").first() }.getOrNull()
                    if (online != null) container.settings.saveRate(online.rate, online.exchangedate)
                    val rate = online?.let { it.rate to it.exchangedate } ?: container.settings.cachedRate()?.let { it.rate to it.date }
                    convert = if (rate == null) {
                        ConvertResult.Fail("Немає з'єднання, а збереженого курсу ще немає. Підключіться до інтернету один раз.")
                    } else {
                        val (r, date) = rate
                        val total = if (currency == "UAH") s.uah + s.usd * r else s.uah / r + s.usd
                        ConvertResult.Ok(total, currencySymbol(currency), r, date, online == null, s.uah, s.usd)
                    }
                    loading = false
                }
            }
            convert?.let { res ->
                Spacer(Modifier.height(10.dp))
                when (res) {
                    is ConvertResult.Fail -> Text(res.msg, color = c.redText, fontSize = 14.sp)
                    is ConvertResult.Ok -> Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.greenSoft)
                            .border(1.dp, c.green.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(12.dp)
                    ) {
                        Text(
                            "Курс НБУ: 1 $ = ${"%.2f".format(res.rate)} ₴" + if (res.date.isNotBlank()) " (${res.date})" else "",
                            color = c.textSecondary, fontSize = 13.sp,
                        )
                        if (res.offline) Text("📴 Немає мережі — використано останній збережений курс", color = c.orangeText, fontSize = 12.sp)
                        Text("${"%.2f".format(res.total)} ${res.symbol}", color = c.greenText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("= ${res.uah.fmt()} ₴ + ${res.usd.fmt()} $ після конвертації", color = c.textMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    picking?.let { which ->
        val initial = if (which == 0) from else to
        val st = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == 0) from = d else to = d
                    }
                    picking = null
                }) { Text("OK", color = c.green, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Скасувати", color = c.textMuted) } },
        ) { DatePicker(st) }
    }
}
