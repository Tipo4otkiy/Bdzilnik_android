package com.bdzilnik.crm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdzilnik.crm.AppContainer
import com.bdzilnik.crm.data.local.BlacklistEntity
import com.bdzilnik.crm.data.repo.Phone
import com.bdzilnik.crm.ui.components.CrmField
import com.bdzilnik.crm.ui.theme.Crm
import kotlinx.coroutines.launch

/**
 * F-05: додавання порушника до чорного списку.
 * Запис одразу зберігається в Room; якщо користувач увійшов у Firebase —
 * у фоні надсилається до спільної колекції blacklist.
 */
@Composable
fun BlacklistDialog(
    container: AppContainer,
    initialPhone: String = "",
    initialName: String = "",
    onDismiss: () -> Unit,
) {
    val c = Crm.c
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf(initialPhone) }
    var name by remember { mutableStateOf(initialName) }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("🚫 Додати в чорний список", color = c.redText, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (container.cloud.signedIn)
                        "Запис збережеться локально та в спільному списку Firebase."
                    else
                        "Запис збережеться локально. Для спільного списку Firebase увійдіть в обліковий запис у «Налаштуваннях».",
                    color = c.textMuted, fontSize = 12.sp,
                )
                CrmField(phone, { phone = it }, "📞 Телефон", keyboardType = KeyboardType.Phone)
                CrmField(name, { name = it }, "👤 Ім'я (необов'язково)")
                CrmField(reason, { reason = it }, "Причина (напр. не забрав посилку)", singleLine = false)
                error?.let { Text(it, color = c.redText, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val clean = Phone.normalize(phone)
                when {
                    clean == null -> error = "Введіть коректний номер телефону (10 цифр)"
                    reason.isBlank() -> error = "Обов'язково вкажіть причину"
                    else -> {
                        busy = true
                        scope.launch {
                            runCatching {
                                container.db.blacklistDao().insertAll(
                                    listOf(BlacklistEntity(clean, reason.trim(), System.currentTimeMillis())),
                                )
                            }.onSuccess {
                                if (container.cloud.signedIn) {
                                    container.appScope.launch {
                                        container.cloud.addToBlacklist(clean, name.trim(), reason.trim())
                                    }
                                }
                                onDismiss()
                            }.onFailure { error = it.message; busy = false }
                        }
                    }
                }
            }) { Text(if (busy) "⏳..." else "Додати", color = c.redText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Скасувати", color = c.textMuted) } },
    )
}
