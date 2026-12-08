package com.bdzilnik.crm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdzilnik.crm.ui.theme.Crm

/** Зелена шапка як у веб-версії: «🍯 Бджоляр» + назва розділу праворуч. */
@Composable
fun AppHeader(section: String) {
    val c = Crm.c
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.header)
            .statusBarsPadding()
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🍯 ", fontSize = 18.sp)
        Text("Бджоляр", color = c.onHeader, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(section, color = c.onHeader.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** .card: білий фон, радіус 12, рамка 2px #c4c0c0, відступ 15. */
@Composable
fun CrmCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Crm.c.cardBorder,
    borderWidth: Dp = 2.dp,
    background: Color = Crm.c.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(12.dp), clip = false)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .border(borderWidth, borderColor, RoundedCornerShape(12.dp))
            .padding(15.dp),
        content = content,
    )
}

/** .btn-small — кольорові «пігулки» дій на картці. */
@Composable
fun Pill(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    border: Color? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(6.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Основна зелена кнопка (button у CSS). */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Crm.c
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.green)
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

/** .btn-secondary */
@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    bg: Color = Crm.c.secondaryBtn,
    fg: Color = Crm.c.text,
    border: Color? = null,
    fontSize: Int = 16,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(8.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = fontSize.sp, textAlign = TextAlign.Center) }
}

/** input: рамка #ddd, радіус 8, фокус — зелений. Підказки — як placeholder із емодзі. */
@Composable
fun CrmField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    password: Boolean = false,
) {
    val c = Crm.c
    OutlinedTextField(
        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = c.textMuted, fontSize = 15.sp, maxLines = 1) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(8.dp),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = c.text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.green,
            unfocusedBorderColor = c.border,
            focusedContainerColor = c.surface,
            unfocusedContainerColor = c.surface,
            cursorColor = c.green,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** .tabs / .tab-btn — монолітні вкладки, активна залита зеленим. */
@Composable
fun SegmentTabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = Crm.c
    Row(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .shadow(2.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(c.surface),
    ) {
        titles.forEachIndexed { i, t ->
            val active = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(if (active) c.green else Color.Transparent)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(t, color = if (active) Color.White else c.textMuted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

/** .delivery-toggle — радіокнопки в рамці. */
@Composable
fun ToggleBox(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val c = Crm.c
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(8.dp))
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        options.forEach { (value, label) ->
            Row(
                Modifier.clip(RoundedCornerShape(6.dp)).clickable { onSelect(value) }.padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    colors = RadioButtonDefaults.colors(selectedColor = c.green, unselectedColor = c.textMuted),
                )
                Text(label, color = c.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color) {
    Text(
        text,
        color = fg,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(bg).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** Заголовок модалки з хрестиком і лінією знизу (як у веб-модалках). */
@Composable
fun ModalHeader(title: String, color: Color = Crm.c.text, lineColor: Color = Crm.c.border, onClose: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = color, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "✕",
                color = Crm.c.textMuted,
                fontSize = 22.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(6.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).background(lineColor))
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Crm.c.border.copy(alpha = 0.6f)))
}

@Composable
fun RowScope.Gap(w: Dp = 8.dp) = Spacer(Modifier.width(w))

@Composable
fun Fab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(60.dp)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .background(Crm.c.green)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text("+", color = Color.White, fontSize = 30.sp) }
}

@Composable
fun EmptyState(emoji: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 40.sp)
        Spacer(Modifier.height(10.dp))
        Text(text, color = Crm.c.textMuted, textAlign = TextAlign.Center)
    }
}
