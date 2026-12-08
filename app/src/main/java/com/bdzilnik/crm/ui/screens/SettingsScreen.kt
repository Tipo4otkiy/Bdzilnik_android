package com.bdzilnik.crm.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.bdzilnik.crm.BuildConfig
import com.bdzilnik.crm.data.local.PresetEntity
import com.bdzilnik.crm.ui.components.CrmCard
import com.bdzilnik.crm.ui.components.CrmField
import com.bdzilnik.crm.ui.components.Divider
import com.bdzilnik.crm.ui.components.PrimaryButton
import com.bdzilnik.crm.ui.components.SecondaryButton
import com.bdzilnik.crm.ui.components.ToggleBox
import com.bdzilnik.crm.ui.theme.Crm
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(container: AppContainer) {
    val c = Crm.c
    val scope = rememberCoroutineScope()
    val presets by container.db.presetDao().observeAll().collectAsStateWithLifecycle(emptyList())
    val dark by container.settings.darkTheme.collectAsStateWithLifecycle(true)
    val fbProject = remember { runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull() }

    var pName by remember { mutableStateOf("") }
    var pPrice by remember { mutableStateOf("") }
    var pCur by remember { mutableStateOf("UAH") }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CrmCard(borderWidth = 1.dp) {
            Text("📦 Мої товари (Пресет)", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Додаються в замовлення одним дотиком", color = c.textMuted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            presets.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, color = c.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text("${p.price.fmt()} ${currencySymbol(p.currency)}", color = c.greenText, fontWeight = FontWeight.Bold)
                    Text("✕", color = c.redText, fontSize = 18.sp,
                        modifier = Modifier.padding(start = 10.dp).clip(RoundedCornerShape(6.dp))
                            .clickable { scope.launch { container.db.presetDao().delete(p.id) } }.padding(6.dp))
                }
                Divider()
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                CrmField(pName, { pName = it }, "Товар", Modifier.weight(2f))
                CrmField(pPrice, { pPrice = it }, "Ціна", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(c.surfaceAlt)
                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .clickable { pCur = if (pCur == "UAH") "USD" else "UAH" },
                    contentAlignment = Alignment.Center,
                ) { Text(currencySymbol(pCur), color = c.text, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(8.dp))
            SecondaryButton("+ Додати товар", Modifier.fillMaxWidth(), fontSize = 14) {
                val price = pPrice.replace(',', '.').toDoubleOrNull()
                if (pName.isNotBlank() && price != null) {
                    scope.launch { container.db.presetDao().upsert(PresetEntity(name = pName.trim(), price = price, currency = pCur)) }
                    pName = ""; pPrice = ""
                }
            }
        }

        CrmCard(borderWidth = 1.dp) {
            Text("🎨 Оформлення", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            ToggleBox(listOf("dark" to "🌙 Темна", "light" to "☀️ Світла"), if (dark) "dark" else "light") {
                scope.launch { container.settings.setDarkTheme(it == "dark") }
            }
        }

        CloudCard(container)

        CrmCard(borderWidth = 1.dp) {
            Text("🔌 Інтеграції", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text("Firebase: ${fbProject ?: "не ініціалізовано"}", color = c.textSecondary, fontSize = 14.sp)
            Text("Нова Пошта API: ${if (BuildConfig.NP_API_KEY.isBlank()) "без ключа (довідник і трекінг доступні)" else "ключ задано"}", color = c.textSecondary, fontSize = 14.sp)
            Text("НБУ: офіційний курс валют без ключа", color = c.textSecondary, fontSize = 14.sp)
        }

        Text("Bdzilnik CRM · v${BuildConfig.VERSION_NAME}", color = c.textMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
    }
}

/** F-04 (резервна копія) і F-05 (глобальний чорний список). */
@Composable
private fun CloudCard(container: AppContainer) {
    val c = Crm.c
    val scope = rememberCoroutineScope()
    val user by container.cloud.user.collectAsStateWithLifecycle(null)
    val blacklist by container.db.blacklistDao().observeAll().collectAsStateWithLifecycle(emptyList())
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var addBl by remember { mutableStateOf(false) }
    var showAllBl by remember { mutableStateOf(false) }

    fun run(block: suspend () -> Result<String>) {
        if (busy) return
        busy = true; msg = "⏳ Зачекайте..."
        scope.launch { msg = block().fold({ it }, { "❌ ${it.message}" }); busy = false }
    }

    CrmCard(borderWidth = 1.dp) {
        Text("☁️ Хмара (Firebase)", color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Резервна копія бази та спільний чорний список", color = c.textMuted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))

        val u = user
        if (u == null) {
            CrmField(email, { email = it }, "📧 Email", keyboardType = KeyboardType.Email)
            Spacer(Modifier.height(6.dp))
            CrmField(password, { password = it }, "🔑 Пароль (від 6 символів)", keyboardType = KeyboardType.Password, password = true)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Реєстрація", Modifier.weight(1f), fontSize = 14) {
                    run { container.cloud.register(email, password).map { "✅ Обліковий запис створено" } }
                }
                PrimaryButton("Увійти", Modifier.weight(1f)) {
                    run { container.cloud.signIn(email, password).map { "✅ Вхід виконано" } }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("👤 ${u.email}", color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("Вийти", color = c.redText, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { container.cloud.signOut(); msg = null }.padding(6.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text("💾 Резервна копія (F-04)", color = c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("⬆️ Створити копію", Modifier.weight(1f), bg = c.greenSoft, fg = c.greenText, fontSize = 13) {
                    run { container.cloud.backup().map { "✅ Збережено: ${it.orders} замовл., ${it.clients} клієнтів, ${it.presets} товарів" } }
                }
                SecondaryButton("⬇️ Відновити", Modifier.weight(1f), bg = c.blueSoft, fg = c.blueText, fontSize = 13) { confirmRestore = true }
            }
            Spacer(Modifier.height(4.dp))
            Text("Остання копія: перевірити", color = c.blueText, fontSize = 12.sp,
                modifier = Modifier.clickable {
                    run { container.cloud.lastBackup().map { b -> if (b == null) "Копій ще немає" else "🗓️ ${formatDateTime(b.createdAt)} · ${b.orders} замовл." } }
                }.padding(vertical = 4.dp))
        }

        Spacer(Modifier.height(8.dp))
        Divider()
        Spacer(Modifier.height(8.dp))
        Text("🚫 Чорний список (F-05) — локально: ${blacklist.size}", color = c.textSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("🔄 Синхронізувати", Modifier.weight(1f), fontSize = 13) {
                run { container.cloud.syncBlacklist().map { "✅ Отримано записів: $it" } }
            }
            SecondaryButton("+ Додати", Modifier.weight(1f), bg = c.redSoft, fg = c.redText, border = c.redBorder, fontSize = 13) { addBl = true }
        }
        val shown = if (showAllBl) blacklist else blacklist.take(5)
        shown.forEach { b ->
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text("📞 ${b.phone}", color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (b.reason.isNotBlank()) Text(b.reason, color = c.textMuted, fontSize = 12.sp)
            }
        }
        if (blacklist.size > 5) {
            Text(if (showAllBl) "Згорнути" else "Показати всі (${blacklist.size})", color = c.blueText, fontSize = 12.sp,
                modifier = Modifier.clickable { showAllBl = !showAllBl }.padding(top = 6.dp))
        }
        msg?.let { Text(it, color = c.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)) }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            containerColor = c.surface,
            title = { Text("Відновити з копії?", color = c.text) },
            text = { Text("Поточні замовлення, клієнти та товари на телефоні буде замінено даними з хмари.", color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    run { container.cloud.restore().map { "✅ Відновлено: ${it.orders} замовл., ${it.clients} клієнтів" } }
                }) { Text("Відновити", color = c.redText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Скасувати", color = c.textMuted) } },
        )
    }
    if (addBl) BlacklistDialog(container) { addBl = false }
}
