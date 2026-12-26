package ru.pogosian.kazik.client.presentation.wallet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.moneyOf
import ru.pogosian.kazik.client.business.parseMoney
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.Art
import ru.pogosian.kazik.client.presentation.components.LabeledRow
import ru.pogosian.kazik.client.presentation.components.Picture

private val QUICK_AMOUNTS = listOf(100, 500, 1_000, 5_000)
private val PILL = RoundedCornerShape(16.dp)
private val CARD_INK = Color(0xFF141B00)

@Composable
private fun Logo(text: String) {
    Box(
        Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp) }
}

@Composable
fun Recipient() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Logo("K")
        Column {
            Text("Kazik", style = MaterialTheme.typography.titleMedium)
            Text(tr("Пополнение кошелька", "Wallet top-up"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AmountInput(value: String, onChange: (String) -> Unit, error: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(24.dp))
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "${value.ifEmpty { "0" }} ₽",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = if (value.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                error ?: tr("Сумма от 100 до 50 000 ₽", "Amount from 100 to 50,000 ₽"),
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_AMOUNTS.forEach { amount ->
                FilterChip(
                    selected = parseMoney(value) == moneyOf(amount.toLong()),
                    onClick = { onChange(amount.toString()) },
                    label = { Text("${moneyOf(amount.toLong())} ₽") },
                    shape = PILL,
                )
            }
        }
        Keypad { key -> onChange(typeAmount(value, key)) }
    }
}

private const val BACKSPACE = "⌫"

private fun typeAmount(value: String, key: String): String {
    if (key == BACKSPACE) return value.dropLast(1)
    val next = when {
        key == "," && value.isEmpty() -> "0,"
        value == "0" && key != "," -> key
        else -> value + key
    }
    return if (Regex("\\d{0,5}([.,]\\d{0,2})?").matches(next)) next else value
}

@Composable
private fun Keypad(onKey: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("123", "456", "789", ",0$BACKSPACE").forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.forEach { key ->
                    Surface(
                        onClick = { onKey(key.toString()) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = PILL,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(key.toString(), style = MaterialTheme.typography.headlineSmall) }
                    }
                }
            }
        }
    }
}

@Composable
fun BankCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(Color(0xFFE8FF9A), Color(0xFF9BD32F))), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr("Z-банк", "Z-Bank"), color = CARD_INK, style = MaterialTheme.typography.titleMedium)
            Picture(Art.Coin, 28.dp)
        }
        content()
    }
}

@Composable
fun CardField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    transformation: VisualTransformation = VisualTransformation.None,
) {
    Column(modifier) {
        TextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label, maxLines = 1) },
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
            isError = error != null,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, autoCorrectEnabled = false),
            visualTransformation = transformation,
            colors = plainFieldColors(Color(0x99FFFFFF)),
        )
        if (error != null) Text(error, color = Color(0xFF8A1C14), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun plainFieldColors(container: Color) = TextFieldDefaults.colors(
    focusedContainerColor = container,
    unfocusedContainerColor = container,
    disabledContainerColor = container,
    errorContainerColor = container,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color(0xFF8A1C14),
    focusedTextColor = CARD_INK,
    unfocusedTextColor = CARD_INK,
    disabledTextColor = CARD_INK,
    errorTextColor = CARD_INK,
    focusedLabelColor = CARD_INK,
    unfocusedLabelColor = CARD_INK,
    disabledLabelColor = CARD_INK,
    errorLabelColor = Color(0xFF8A1C14),
    cursorColor = CARD_INK,
)

object CardNumberSpacing : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val grouped = text.text.chunked(4).joinToString(" ")
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offset + (offset - 1).coerceAtLeast(0) / 4

            override fun transformedToOriginal(offset: Int): Int = offset - offset / 5
        }
        return TransformedText(AnnotatedString(grouped), mapping)
    }
}

@Composable
fun BigButton(text: String, onClick: () -> Unit, busy: Boolean = false) {
    Button(onClick, Modifier.fillMaxWidth().height(56.dp), enabled = !busy, shape = PILL) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(if (busy) tr("Проводим оплату…", "Processing payment…") else text, style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmSheet(amount: Money?, cardTail: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr("Списать $amount ₽?", "Charge $amount ₽?"), style = MaterialTheme.typography.headlineSmall)
            LabeledRow(tr("Получатель", "Recipient"), "Kazik")
            LabeledRow(tr("Карта Z-банка", "Z-Bank card"), "**** $cardTail")
            Text(tr("Отменить оплату будет нельзя.", "A payment can't be undone."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            BigButton(tr("Списать", "Charge"), onConfirm)
            TextButton(onClick = onDismiss) { Text(tr("Отмена", "Cancel")) }
        }
    }
}

@Composable
fun PaymentSuccess(paid: Money, balance: Money?, crediting: Boolean) {
    val scale = remember { Animatable(0f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(96.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontSize = 52.sp) }
        Text(tr("Оплата прошла", "Payment successful"), style = MaterialTheme.typography.titleLarge)
        Text("$paid ₽", style = MaterialTheme.typography.displaySmall)
        LabeledRow(tr("Баланс кошелька", "Wallet balance"), balance?.let { tr("$it наеБ.", "$it NB") } ?: tr("уточняется", "updating"))
        Text(
            if (crediting) {
                tr(
                    "Зачисляем наеБАЛЛЫ…",
                    "Adding naeBALLS…",
                )
            } else {
                tr("Если баллы ещё не видны, обновите кошелёк чуть позже.", "If the points aren't there yet, refresh the wallet a bit later.")
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
