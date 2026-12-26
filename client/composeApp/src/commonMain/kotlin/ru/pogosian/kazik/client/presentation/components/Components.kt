package ru.pogosian.kazik.client.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import ru.pogosian.kazik.client.business.payments.Card
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.spin.ArcadeButton
import ru.pogosian.kazik.client.presentation.spin.INK
import ru.pogosian.kazik.client.presentation.spin.PAPER
import ru.pogosian.kazik.client.presentation.spin.PosterText
import ru.pogosian.kazik.client.presentation.spin.Sunburst
import ru.pogosian.kazik.client.presentation.spin.TANGERINE
import ru.pogosian.kazik.client.presentation.spin.sticker
import ru.pogosian.kazik.client.resources.Res
import ru.pogosian.kazik.client.resources.capy_sleep

private const val SLOW_AFTER_MS = 4_000L
private const val MIN_REFRESH_MS = 600L
private val BUTTON_SHAPE = RoundedCornerShape(16.dp)
private val CARD_SHAPE = RoundedCornerShape(20.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
    plain: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(if (plain) MaterialTheme.colorScheme.background else Color.Transparent)) {
        if (!plain) Sunburst(false, Modifier.matchParentSize())
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            val body: @Composable () -> Unit = {
                Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (onBack != null) {
                            ArcadeButton(onBack, PAPER, Modifier.size(46.dp), radius = 23.dp, label = tr("Назад", "Back")) {
                                Text("←", color = INK, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            if (plain) {
                                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            } else {
                                PosterText(title, if (title.length > 10) 28 else 36)
                            }
                        }
                        action()
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = content,
                    )
                }
            }
            if (onRefresh == null) {
                body()
            } else {
                val pulled = remember { mutableStateOf(false) }
                LaunchedEffect(pulled.value, refreshing) {
                    if (pulled.value && !refreshing) {
                        delay(MIN_REFRESH_MS)
                        pulled.value = false
                    }
                }
                val state = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = pulled.value,
                    onRefresh = {
                        pulled.value = true
                        onRefresh()
                    },
                    modifier = Modifier.fillMaxSize(),
                    state = state,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = state,
                            isRefreshing = pulled.value,
                            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
                        )
                    },
                ) { body() }
            }
        }
        StatusBarFade(MaterialTheme.colorScheme.background)
    }
}

@Composable
fun StatusBarFade(color: Color) = Box(
    Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
        .background(Brush.verticalGradient(0f to color, 0.6f to color.copy(alpha = 0.85f), 1f to color.copy(alpha = 0f))),
)

@Composable
fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)

@Composable
fun InfoCard(onClick: (() -> Unit)? = null, color: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    val fill = color ?: MaterialTheme.colorScheme.surfaceContainerHighest
    val text = if (color == null) MaterialTheme.colorScheme.onSurface else INK
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    CompositionLocalProvider(LocalContentColor provides text) {
        Column(
            Modifier.fillMaxWidth().sticker(fill, 20.dp, 5.dp).then(click).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, busy: Boolean = false, busyText: String = tr("Подождите…", "Please wait…"), enabled: Boolean = true) {
    ArcadeButton(onClick, TANGERINE, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled && !busy) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), color = INK, strokeWidth = 3.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(if (busy) busyText else text, color = INK, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    ArcadeButton(onClick, PAPER, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) {
        Text(text, color = INK, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun SlowHint(busy: Boolean) {
    val slow = remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        slow.value = false
        if (busy) {
            delay(SLOW_AFTER_MS)
            slow.value = true
        }
    }
    if (slow.value) {
        Text(
            tr("Это занимает дольше обычного, ждём ответ сервера…", "This is taking longer than usual, waiting for the server…"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun LoadingBlock() {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.size(12.dp))
        Text(tr("Загружаем…", "Loading…"))
        SlowHint(true)
    }
}

@Composable
fun ErrorBlock(message: String, onRetry: (() -> Unit)? = null, retryText: String = tr("Повторить загрузку", "Try again")) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) SecondaryButton(retryText, onRetry)
        }
    }
}

@Composable
fun EmptyBlock(text: String, image: DrawableResource = Res.drawable.capy_sleep) {
    InfoCard {
        Image(painterResource(image), null, Modifier.size(150.dp).align(Alignment.CenterHorizontally))
        Text(text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: String? = null,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            errorContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
        visualTransformation = if (keyboard == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmText: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена", "Cancel")) } },
    )
}

@Composable
fun LabeledRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
